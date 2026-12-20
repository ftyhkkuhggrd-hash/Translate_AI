package com.example.screentranslator

import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.drawable.GradientDrawable
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.Image
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.BatteryManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock
import android.util.DisplayMetrics
import android.util.TypedValue
import android.view.Display
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.animation.LinearInterpolator
import android.widget.FrameLayout
import android.widget.TextView
import android.widget.Toast
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.nl.languageid.LanguageIdentification
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.Translator
import com.google.mlkit.nl.translate.TranslatorOptions
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.TextRecognizer
import com.google.mlkit.vision.text.chinese.ChineseTextRecognizerOptions
import com.google.mlkit.vision.text.japanese.JapaneseTextRecognizerOptions
import com.google.mlkit.vision.text.korean.KoreanTextRecognizerOptions
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

class OverlayService : Service() {

    companion object {
        const val EXTRA_CODE = "code"
        const val EXTRA_DATA = "data"
        const val EXTRA_TARGET = "target"
        const val EXTRA_SCRIPT = "script"
        private const val CHANNEL = "screen_translator"
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val handler = Handler(Looper.getMainLooper())
    private lateinit var wm: WindowManager

    private var projection: MediaProjection? = null
    private var display: VirtualDisplay? = null
    private var reader: ImageReader? = null
    private var screenW = 0
    private var screenH = 0
    private var screenDpi = 0

    private var button: TextView? = null
    private var buttonParams: WindowManager.LayoutParams? = null
    private var buttonSize = 0
    private var spinner: ObjectAnimator? = null
    private var overlay: FrameLayout? = null
    private var hideRunnable: Runnable? = null
    private var busy = false
    private var lastDone = 0L

    private var target = TranslateLanguage.THAI
    private var recognizer: TextRecognizer? = null
    private val translators = HashMap<String, Translator>()
    private val langId by lazy { LanguageIdentification.getClient() }

    private val batteryReceiver = object : BroadcastReceiver() {
        override fun onReceive(c: Context?, i: Intent?) {
            toast("แบตเตอรี่ต่ำ แอปแปลหน้าจอหยุดทำงานเพื่อประหยัดแบต")
            stopSelf()
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    @Suppress("DEPRECATION")
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent == null) { stopSelf(); return START_NOT_STICKY }
        if (projection != null) return START_NOT_STICKY
        wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager

        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.createNotificationChannel(NotificationChannel(CHANNEL, "แปลหน้าจอ", NotificationManager.IMPORTANCE_LOW))
        val notif: Notification = NotificationCompat.Builder(this, CHANNEL)
            .setContentTitle("แปลหน้าจอกำลังทำงาน")
            .setContentText("แตะปุ่มบนหน้าจอเพื่อแปล")
            .setSmallIcon(android.R.drawable.ic_menu_search)
            .setOngoing(true)
            .build()
        if (Build.VERSION.SDK_INT >= 29) {
            startForeground(1, notif, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION)
        } else {
            startForeground(1, notif)
        }

        target = intent.getStringExtra(EXTRA_TARGET) ?: TranslateLanguage.THAI
        recognizer = when (intent.getStringExtra(EXTRA_SCRIPT)) {
            "chinese" -> TextRecognition.getClient(ChineseTextRecognizerOptions.Builder().build())
            "japanese" -> TextRecognition.getClient(JapaneseTextRecognizerOptions.Builder().build())
            "korean" -> TextRecognition.getClient(KoreanTextRecognizerOptions.Builder().build())
            else -> TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        }

        val code = intent.getIntExtra(EXTRA_CODE, 0)
        val data = intent.getParcelableExtra<Intent>(EXTRA_DATA)
        if (data == null) { stopSelf(); return START_NOT_STICKY }

        val mpm = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        projection = mpm.getMediaProjection(code, data).also {
            it.registerCallback(object : MediaProjection.Callback() {
                override fun onStop() { stopSelf() }
            }, handler)
        }

        ContextCompat.registerReceiver(
            this, batteryReceiver, IntentFilter(Intent.ACTION_BATTERY_LOW),
            ContextCompat.RECEIVER_NOT_EXPORTED
        )

        setupCapture()
        showButton()
        return START_NOT_STICKY
    }

    // ---------- ขนาดหน้าจอ / จับภาพ ----------
    @Suppress("DEPRECATION")
    private fun readScreenSize() {
        val dm = getSystemService(Context.DISPLAY_SERVICE) as DisplayManager
        val m = DisplayMetrics()
        dm.getDisplay(Display.DEFAULT_DISPLAY).getRealMetrics(m)
        screenW = m.widthPixels
        screenH = m.heightPixels
        screenDpi = m.densityDpi
    }

    private fun setupCapture() {
        readScreenSize()
        reader = ImageReader.newInstance(screenW, screenH, PixelFormat.RGBA_8888, 2)
        display = projection!!.createVirtualDisplay(
            "screen-translator", screenW, screenH, screenDpi,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR, reader!!.surface, null, null
        )
    }

    // หมุนหน้าจอ (แนวตั้ง <-> แนวนอน): ปรับขนาดการจับภาพใหม่
    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        handler.postDelayed({ refreshForRotation() }, 400)
    }

    private fun refreshForRotation() {
        if (display == null) return
        val oldW = screenW
        val oldH = screenH
        readScreenSize()
        if (oldW == screenW && oldH == screenH) return
        removeOverlay()
        try {
            val newReader = ImageReader.newInstance(screenW, screenH, PixelFormat.RGBA_8888, 2)
            display?.resize(screenW, screenH, screenDpi)
            display?.surface = newReader.surface
            reader?.close()
            reader = newReader
        } catch (e: Exception) {
            toast("ปรับหน้าจอใหม่ไม่สำเร็จ: ${e.message}")
        }
        val lp = buttonParams
        val b = button
        if (lp != null && b != null) {
            lp.x = lp.x.coerceIn(0, (screenW - buttonSize).coerceAtLeast(0))
            lp.y = lp.y.coerceIn(0, (screenH - buttonSize).coerceAtLeast(0))
            runCatching { wm.updateViewLayout(b, lp) }
        }
    }

    // ---------- ปุ่มลอย ----------
    @SuppressLint("ClickableViewAccessibility")
    private fun showButton() {
        buttonSize = (44 * resources.displayMetrics.density).toInt()
        val tv = TextView(this).apply {
            text = "🌐"
            textSize = 18f
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#CC4F46E5"))
            }
        }
        val lp = WindowManager.LayoutParams(
            buttonSize, buttonSize,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 20
            y = 400
            alpha = 0.75f
        }

        var downX = 0f
        var downY = 0f
        var startX = 0
        var startY = 0
        var moved = false
        tv.setOnTouchListener { _, e ->
            when (e.action) {
                MotionEvent.ACTION_DOWN -> {
                    downX = e.rawX; downY = e.rawY; startX = lp.x; startY = lp.y; moved = false
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (e.rawX - downX).toInt()
                    val dy = (e.rawY - downY).toInt()
                    if (Math.abs(dx) > 10 || Math.abs(dy) > 10) moved = true
                    if (moved) {
                        lp.x = (startX + dx).coerceIn(0, (screenW - buttonSize).coerceAtLeast(0))
                        lp.y = (startY + dy).coerceIn(0, (screenH - buttonSize).coerceAtLeast(0))
                        wm.updateViewLayout(tv, lp)
                    }
                }
                MotionEvent.ACTION_UP -> if (!moved) translateScreen()
            }
            true
        }
        wm.addView(tv, lp)
        button = tv
        buttonParams = lp
    }

    private fun startSpin() {
        val b = button ?: return
        spinner?.cancel()
        spinner = ObjectAnimator.ofFloat(b, View.ROTATION, 0f, 360f).apply {
            duration = 900
            repeatCount = ValueAnimator.INFINITE
            interpolator = LinearInterpolator()
            start()
        }
    }

    private fun stopSpin() {
        spinner?.cancel()
        spinner = null
        button?.rotation = 0f
    }

    // ---------- แปลหน้าจอ ----------
    private fun lowBattery(): Boolean {
        val bm = getSystemService(Context.BATTERY_SERVICE) as BatteryManager
        val level = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
        return !bm.isCharging && level in 1..10
    }

    private fun translateScreen() {
        val now = SystemClock.elapsedRealtime()
        if (busy || now - lastDone < 700) return
        if (lowBattery()) {
            toast("แบตเตอรี่ต่ำ แอปแปลหน้าจอหยุดทำงานเพื่อประหยัดแบต")
            stopSelf()
            return
        }
        busy = true
        removeOverlay()
        button?.visibility = View.INVISIBLE
        handler.postDelayed({
            scope.launch {
                try {
                    val bmp = grabFrame()
                    button?.visibility = View.VISIBLE
                    if (bmp == null) {
                        toast("จับภาพหน้าจอไม่สำเร็จ ลองอีกครั้ง")
                        return@launch
                    }
                    startSpin()
                    val items = withTimeoutOrNull(60_000L) { recognizeAndTranslate(bmp) }
                    when {
                        items == null -> toast("แปลนานเกินไป ยกเลิกแล้ว ลองอีกครั้ง (ครั้งแรกต้องมีเน็ตเพื่อโหลดโมเดลภาษา)")
                        items.isEmpty() -> toast("ไม่พบข้อความที่ต้องแปล")
                        else -> showOverlay(items)
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    toast("เกิดข้อผิดพลาด: ${e.message}")
                } finally {
                    stopSpin()
                    button?.visibility = View.VISIBLE
                    busy = false
                    lastDone = SystemClock.elapsedRealtime()
                }
            }
        }, 350)
    }

    private suspend fun grabFrame(): Bitmap? {
        repeat(6) {
            val img = reader?.acquireLatestImage()
            if (img != null) {
                try {
                    return withContext(Dispatchers.Default) { toBitmap(img) }
                } finally {
                    img.close()
                }
            }
            delay(120)
        }
        return null
    }

    private fun toBitmap(img: Image): Bitmap {
        val plane = img.planes[0]
        val w = img.width
        val h = img.height
        val rowPad = plane.rowStride - plane.pixelStride * w
        val full = Bitmap.createBitmap(w + rowPad / plane.pixelStride, h, Bitmap.Config.ARGB_8888)
        full.copyPixelsFromBuffer(plane.buffer)
        return if (rowPad == 0) full else Bitmap.createBitmap(full, 0, 0, w, h)
    }

    private suspend fun recognizeAndTranslate(bmp: Bitmap): List<Pair<Rect, String>> {
        val rec = recognizer ?: return emptyList()
        val result = rec.process(InputImage.fromBitmap(bmp, 0)).await()
        val items = ArrayList<Pair<Rect, String>>()
        for (block in result.textBlocks) {
            val box = block.boundingBox ?: continue
            val text = block.text.replace("\n", " ").trim()
            if (text.length < 2) continue
            val translated = try {
                translate(text)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                null
            } ?: continue
            items.add(box to translated)
        }
        return items
    }

    private suspend fun translate(text: String): String? {
        val code = langId.identifyLanguage(text).await()
        if (code == "und") return null
        val src = TranslateLanguage.fromLanguageTag(code) ?: return null
        if (src == target) return null
        val key = "$src>$target"
        val tr = translators.getOrPut(key) {
            Translation.getClient(
                TranslatorOptions.Builder().setSourceLanguage(src).setTargetLanguage(target).build()
            )
        }
        tr.downloadModelIfNeeded(DownloadConditions.Builder().build()).await()
        return tr.translate(text).await()
    }

    // ---------- แสดงคำแปล ----------
    private fun showOverlay(items: List<Pair<Rect, String>>) {
        val root = FrameLayout(this)
        for ((box, text) in items) {
            val tv = TextView(this).apply {
                this.text = text
                setTextColor(Color.WHITE)
                setBackgroundColor(Color.parseColor("#F0202030"))
                setPadding(6, 2, 6, 2)
                setAutoSizeTextTypeUniformWithConfiguration(8, 20, 1, TypedValue.COMPLEX_UNIT_SP)
            }
            root.addView(
                tv,
                FrameLayout.LayoutParams(box.width().coerceAtLeast(40), box.height().coerceAtLeast(30)).apply {
                    leftMargin = box.left
                    topMargin = box.top
                }
            )
        }
        // หน้าต่างนี้ไม่รับการแตะ (แตะทะลุไปเล่นเกมได้) และต้องโปร่งแสงไม่เกิน 0.8 ตามกฎ Android 12+
        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            alpha = 0.8f
            if (Build.VERSION.SDK_INT >= 28) {
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
        wm.addView(root, lp)
        overlay = root

        // หายเองตามความยาวข้อความ (3 วินาที + 0.07 วินาทีต่อตัวอักษร สูงสุด 15 วินาที)
        val chars = items.sumOf { it.second.length }
        val ms = (3000L + chars * 70L).coerceAtMost(15000L)
        val r = Runnable { removeOverlay() }
        hideRunnable = r
        handler.postDelayed(r, ms)
    }

    private fun removeOverlay() {
        hideRunnable?.let { handler.removeCallbacks(it) }
        hideRunnable = null
        overlay?.let { runCatching { wm.removeView(it) } }
        overlay = null
    }

    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_SHORT).show()

    override fun onDestroy() {
        runCatching { unregisterReceiver(batteryReceiver) }
        stopSpin()
        removeOverlay()
        button?.let { runCatching { wm.removeView(it) } }
        display?.release()
        reader?.close()
        projection?.stop()
        translators.values.forEach { it.close() }
        scope.cancel()
        super.onDestroy()
    }
}
