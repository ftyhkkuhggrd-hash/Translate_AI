package com.example.screentranslator

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.drawable.GradientDrawable
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.TextView
import android.widget.Toast
import androidx.core.app.NotificationCompat
import com.google.android.gms.tasks.Task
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
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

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

    private var button: TextView? = null
    private var overlay: FrameLayout? = null
    private var busy = false

    private var target = TranslateLanguage.THAI
    private lateinit var recognizer: TextRecognizer
    private val translators = HashMap<String, Translator>()
    private val langId by lazy { LanguageIdentification.getClient() }

    override fun onBind(intent: Intent?): IBinder? = null

    @Suppress("DEPRECATION")
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent == null) { stopSelf(); return START_NOT_STICKY }
        wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager

        // ต้องเรียก startForeground ก่อนสร้าง MediaProjection (Android 14+)
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.createNotificationChannel(NotificationChannel(CHANNEL, "แปลหน้าจอ", NotificationManager.IMPORTANCE_LOW))
        val notif: Notification = NotificationCompat.Builder(this, CHANNEL)
            .setContentTitle("แปลหน้าจอกำลังทำงาน")
            .setContentText("แตะปุ่ม 🌐 บนหน้าจอเพื่อแปล")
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
        setupCapture()
        showButton()
        return START_NOT_STICKY
    }

    private fun setupCapture() {
        if (Build.VERSION.SDK_INT >= 30) {
            val b = wm.currentWindowMetrics.bounds
            screenW = b.width(); screenH = b.height()
        } else {
            val m = android.util.DisplayMetrics()
            @Suppress("DEPRECATION") wm.defaultDisplay.getRealMetrics(m)
            screenW = m.widthPixels; screenH = m.heightPixels
        }
        val dpi = resources.displayMetrics.densityDpi
        reader = ImageReader.newInstance(screenW, screenH, PixelFormat.RGBA_8888, 2)
        display = projection!!.createVirtualDisplay(
            "screen-translator", screenW, screenH, dpi,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR, reader!!.surface, null, null
        )
    }

    // ---------- ปุ่มลอย ----------
    @SuppressLint("ClickableViewAccessibility")
    private fun showButton() {
        val size = (56 * resources.displayMetrics.density).toInt()
        val tv = TextView(this).apply {
            text = "🌐"
            textSize = 24f
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#CC4F46E5"))
            }
        }
        val lp = WindowManager.LayoutParams(
            size, size,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply { gravity = Gravity.TOP or Gravity.START; x = 20; y = 400 }

        var downX = 0f; var downY = 0f; var startX = 0; var startY = 0; var moved = false
        tv.setOnTouchListener { _, e ->
            when (e.action) {
                MotionEvent.ACTION_DOWN -> { downX = e.rawX; downY = e.rawY; startX = lp.x; startY = lp.y; moved = false }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (e.rawX - downX).toInt(); val dy = (e.rawY - downY).toInt()
                    if (Math.abs(dx) > 10 || Math.abs(dy) > 10) moved = true
                    if (moved) { lp.x = startX + dx; lp.y = startY + dy; wm.updateViewLayout(tv, lp) }
                }
                MotionEvent.ACTION_UP -> if (!moved) translateScreen()
            }
            true
        }
        wm.addView(tv, lp)
        button = tv
    }

    // ---------- แปลหน้าจอ ----------
    private fun translateScreen() {
        if (busy) return
        busy = true
        removeOverlay()
        button?.visibility = View.INVISIBLE
        // รอให้ปุ่ม/คำแปลเก่าหายไปจากภาพก่อนจับภาพ
        handler.postDelayed({
            scope.launch {
                try {
                    val bmp = grabFrame()
                    if (bmp == null) { toast("จับภาพหน้าจอไม่สำเร็จ ลองอีกครั้ง"); return@launch }
                    button?.visibility = View.VISIBLE
                    val result = recognizer.process(InputImage.fromBitmap(bmp, 0)).await()
                    if (result.textBlocks.isEmpty()) { toast("ไม่พบข้อความบนหน้าจอ"); return@launch }
                    val items = ArrayList<Pair<Rect, String>>()
                    for (block in result.textBlocks) {
                        val box = block.boundingBox ?: continue
                        val text = block.text.replace("\n", " ").trim()
                        if (text.length < 2) continue
                        val translated = translate(text) ?: continue
                        items.add(box to translated)
                    }
                    if (items.isEmpty()) toast("ไม่มีข้อความที่ต้องแปล") else showOverlay(items)
                } catch (e: Exception) {
                    toast("เกิดข้อผิดพลาด: ${e.message}")
                } finally {
                    button?.visibility = View.VISIBLE
                    busy = false
                }
            }
        }, 350)
    }

    private fun grabFrame(): Bitmap? {
        repeat(5) {
            val img = reader?.acquireLatestImage()
            if (img != null) {
                try {
                    val plane = img.planes[0]
                    val rowPad = plane.rowStride - plane.pixelStride * screenW
                    val full = Bitmap.createBitmap(screenW + rowPad / plane.pixelStride, screenH, Bitmap.Config.ARGB_8888)
                    full.copyPixelsFromBuffer(plane.buffer)
                    return Bitmap.createBitmap(full, 0, 0, screenW, screenH)
                } finally { img.close() }
            }
            Thread.sleep(120)
        }
        return null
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

    private fun showOverlay(items: List<Pair<Rect, String>>) {
        val root = FrameLayout(this)
        for ((box, text) in items) {
            val tv = TextView(this).apply {
                this.text = text
                setTextColor(Color.WHITE)
                setBackgroundColor(Color.parseColor("#E6202030"))
                setPadding(6, 2, 6, 2)
                setAutoSizeTextTypeUniformWithConfiguration(8, 20, 1, TypedValue.COMPLEX_UNIT_SP)
            }
            root.addView(tv, FrameLayout.LayoutParams(box.width().coerceAtLeast(40), box.height().coerceAtLeast(30)).apply {
                leftMargin = box.left; topMargin = box.top
            })
        }
        // แตะที่ไหนก็ได้เพื่อปิดคำแปล
        root.setOnClickListener { removeOverlay() }
        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        )
        wm.addView(root, lp)
        overlay = root
        // ดึงปุ่มขึ้นมาอยู่บนสุด
        button?.let { b -> val l = b.layoutParams; wm.removeView(b); wm.addView(b, l) }
    }

    private fun removeOverlay() {
        overlay?.let { runCatching { wm.removeView(it) } }
        overlay = null
    }

    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_SHORT).show()

    override fun onDestroy() {
        removeOverlay()
        button?.let { runCatching { wm.removeView(it) } }
        display?.release(); reader?.close(); projection?.stop()
        translators.values.forEach { it.close() }
        scope.cancel()
        super.onDestroy()
    }
}
