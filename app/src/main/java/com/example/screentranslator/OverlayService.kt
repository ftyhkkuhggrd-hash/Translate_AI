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
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.RectF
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
import android.speech.tts.TextToSpeech
import android.text.StaticLayout
import android.text.TextPaint
import android.util.DisplayMetrics
import android.util.TypedValue
import android.view.Display
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.animation.LinearInterpolator
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.common.model.RemoteModelManager
import com.google.mlkit.nl.languageid.LanguageIdentification
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.TranslateRemoteModel
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.Translator
import com.google.mlkit.nl.translate.TranslatorOptions
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.Text
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.TextRecognizer
import com.google.mlkit.vision.text.chinese.ChineseTextRecognizerOptions
import com.google.mlkit.vision.text.japanese.JapaneseTextRecognizerOptions
import com.google.mlkit.vision.text.korean.KoreanTextRecognizerOptions
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.coroutineScope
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
        private const val MAX_BOXES = 40
    }

    private class Cand(val box: Rect, val text: String, val score: Float, val kind: String, val lines: Int)
    private class Item(val box: Rect, val original: String, val translated: String, val srcLang: String, val lines: Int)
    private class Tr(val text: String, val src: String)
    private class Seg(val box: Rect, val text: String, val canMerge: Boolean)
    private class Group(
        val box: Rect,
        var last: Rect,
        var lastText: String,
        val parts: ArrayList<String>,
        var lines: Int,
        val mergeable: Boolean
    )
    private class Fit(val w: Int, val h: Int, val x: Int, val y: Int, val sizePx: Float, val padH: Int, val padV: Int)
    private class OcrOut(val kind: String, val scale: Int, val variant: Boolean, val text: Text)

    // พื้นที่เลื่อนที่จำกัดความสูงสูงสุด
    private class MaxHeightScroll(ctx: Context, private val maxH: Int) : ScrollView(ctx) {
        override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
            val parentH = View.MeasureSpec.getSize(heightMeasureSpec)
            val cap = if (parentH > 0) minOf(parentH, maxH) else maxH
            super.onMeasure(
                widthMeasureSpec,
                View.MeasureSpec.makeMeasureSpec(cap, View.MeasureSpec.AT_MOST)
            )
        }
    }

    // หน้าจอลากกรอบเลือกบริเวณที่จะแปล
    private class SelectView(ctx: Context, private val onDone: (Rect?) -> Unit) : View(ctx) {
        private val dim = Paint().apply { color = Color.parseColor("#66000000") }
        private val line = Paint().apply {
            color = Color.WHITE
            style = Paint.Style.STROKE
            strokeWidth = 4f
        }
        private val fill = Paint().apply { color = Color.parseColor("#334F46E5") }
        private var x0 = 0f
        private var y0 = 0f
        private var x1 = 0f
        private var y1 = 0f
        private var dragging = false

        override fun onDraw(c: Canvas) {
            c.drawRect(0f, 0f, width.toFloat(), height.toFloat(), dim)
            if (dragging) {
                val r = RectF(minOf(x0, x1), minOf(y0, y1), maxOf(x0, x1), maxOf(y0, y1))
                c.drawRect(r, fill)
                c.drawRect(r, line)
            }
        }

        override fun onTouchEvent(e: MotionEvent): Boolean {
            when (e.action) {
                MotionEvent.ACTION_DOWN -> {
                    x0 = e.x; y0 = e.y; x1 = e.x; y1 = e.y
                    dragging = true
                    invalidate()
                }
                MotionEvent.ACTION_MOVE -> {
                    x1 = e.x; y1 = e.y
                    invalidate()
                }
                MotionEvent.ACTION_UP -> {
                    x1 = e.x; y1 = e.y
                    dragging = false
                    val r = Rect(
                        minOf(x0, x1).toInt(), minOf(y0, y1).toInt(),
                        maxOf(x0, x1).toInt(), maxOf(y0, y1).toInt()
                    )
                    onDone(if (r.width() < 60 || r.height() < 40) null else r)
                }
                MotionEvent.ACTION_CANCEL -> {
                    dragging = false
                    onDone(null)
                }
            }
            return true
        }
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
    private var langButton: TextView? = null
    private var langParams: WindowManager.LayoutParams? = null
    private var langSize = 0
    private var autoBtn: TextView? = null
    private var autoParams: WindowManager.LayoutParams? = null
    private var autoSize = 0
    private var picker: View? = null
    private var spinner: ObjectAnimator? = null

    private val overlayViews = ArrayList<View>()
    private var popup: View? = null
    private var selectView: View? = null
    private var hideRunnable: Runnable? = null
    private var shownChars = 0
    private var epoch = 0
    private var tOcr = 0L
    private var busy = false
    private var lastDone = 0L

    // โหมดอ่านบทสนทนาอัตโนมัติ
    private var autoJob: Job? = null
    private var autoRegion: Rect? = null
    private var autoPanel: View? = null
    private var autoPanelParams: WindowManager.LayoutParams? = null
    private var autoPanelH = 0
    private var autoSpeak = true
    private var lastAutoSpeech = ""
    private var panelPosSet = false
    private var panelX = 0
    private var panelY = 0
    private var lastTtsWarn = 0L

    private var target = TranslateLanguage.THAI
    private var recognizers: List<Pair<String, TextRecognizer>> = emptyList()
    private val translators = HashMap<String, Translator>()
    private val langId by lazy { LanguageIdentification.getClient() }

    private var tts: TextToSpeech? = null
    private var ttsReady = false

    private val batteryReceiver = object : BroadcastReceiver() {
        override fun onReceive(c: Context?, i: Intent?) {
            toast(s("battery_low"))
            stopSelf()
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun s(key: String): String = S.t(this, key)

    private fun sf(key: String, vararg a: Any): String = S.f(this, key, *a)

    private fun s2(key: String): String = S2.t(this, key)

    private fun sf2(key: String, vararg a: Any): String = S2.f(this, key, *a)

    private fun s5(key: String): String = S5.t(this, key)

    private fun s7(key: String): String = S7.t(this, key)

    private fun sf7(key: String, vararg a: Any): String = S7.f(this, key, *a)

    private fun aiOn(): Boolean = Prefs.getInt(this, "aiOn", 0) == 1

    private fun aiModelId(): String =
        AiClient.MODELS[Prefs.getInt(this, "aiModel", 0).coerceIn(0, AiClient.MODELS.size - 1)]

    // ชื่อภาษาจากรหัส เช่น en -> English
    private fun langName(code: String): String {
        val i = Langs.codes.indexOf(code)
        return if (i >= 0) Langs.names[i] else code.uppercase(Locale.ROOT)
    }

    private fun makeRecognizer(kind: String): TextRecognizer = when (kind) {
        "chinese" -> TextRecognition.getClient(ChineseTextRecognizerOptions.Builder().build())
        "japanese" -> TextRecognition.getClient(JapaneseTextRecognizerOptions.Builder().build())
        "korean" -> TextRecognition.getClient(KoreanTextRecognizerOptions.Builder().build())
        else -> TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    }

    @Suppress("DEPRECATION")
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent == null) { stopSelf(); return START_NOT_STICKY }
        if (projection != null) return START_NOT_STICKY
        wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager

        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.createNotificationChannel(NotificationChannel(CHANNEL, s("app_title"), NotificationManager.IMPORTANCE_LOW))
        val notif: Notification = NotificationCompat.Builder(this, CHANNEL)
            .setContentTitle(s("notif_title"))
            .setContentText(s("notif_text"))
            .setSmallIcon(android.R.drawable.ic_menu_search)
            .setOngoing(true)
            .build()
        if (Build.VERSION.SDK_INT >= 29) {
            startForeground(1, notif, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION)
        } else {
            startForeground(1, notif)
        }

        target = intent.getStringExtra(EXTRA_TARGET) ?: TranslateLanguage.THAI
        val script = intent.getStringExtra(EXTRA_SCRIPT) ?: "all"
        val kinds = if (script == "all") listOf("latin", "chinese", "japanese", "korean") else listOf(script)
        recognizers = kinds.map { it to makeRecognizer(it) }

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

        tts = TextToSpeech(this) { status -> ttsReady = (status == TextToSpeech.SUCCESS) }

        setupCapture()
        showButton()
        showLangButton()
        showAutoButton()
        warmUp()
        return START_NOT_STICKY
    }

    // วอร์มอัป: ให้ตัวอ่านภาพอ่านข้อความจริง และโหลดโมเดลแปลที่ดาวน์โหลดไว้เข้าหน่วยความจำ
    private fun warmUp() {
        scope.launch {
            try {
                val bmp = Bitmap.createBitmap(360, 100, Bitmap.Config.ARGB_8888)
                val cv = Canvas(bmp)
                cv.drawColor(Color.WHITE)
                val p = Paint()
                p.color = Color.BLACK
                p.textSize = 44f
                p.isAntiAlias = true
                cv.drawText("Hello world 123", 12f, 64f, p)
                val img = InputImage.fromBitmap(bmp, 0)
                coroutineScope {
                    val jobs = recognizers.map { (_, rec) ->
                        async {
                            try { rec.process(img).await() } catch (e: Exception) { null }
                        }
                    }
                    for (j in jobs) j.await()
                }
                try { langId.identifyLanguage("hello world").await() } catch (e: Exception) { }

                val have = HashSet<String>()
                try {
                    val models = RemoteModelManager.getInstance()
                        .getDownloadedModels(TranslateRemoteModel::class.java).await()
                    for (m in models) have.add(m.language)
                } catch (e: Exception) { }

                if (have.contains(target)) {
                    val order = listOf(
                        TranslateLanguage.ENGLISH, TranslateLanguage.JAPANESE,
                        TranslateLanguage.KOREAN, TranslateLanguage.CHINESE
                    )
                    for (src in order) {
                        if (src == target || !have.contains(src)) continue
                        try {
                            val tr = translators.getOrPut("$src>$target") {
                                Translation.getClient(
                                    TranslatorOptions.Builder()
                                        .setSourceLanguage(src).setTargetLanguage(target).build()
                                )
                            }
                            tr.translate("hello").await()
                        } catch (e: Exception) { }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // ไม่เป็นไร
            }
        }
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
        val wasAuto = autoJob != null
        stopAuto()
        removeOverlay()
        removeSelection()
        removePicker()
        try {
            val newReader = ImageReader.newInstance(screenW, screenH, PixelFormat.RGBA_8888, 2)
            display?.resize(screenW, screenH, screenDpi)
            display?.surface = newReader.surface
            reader?.close()
            reader = newReader
        } catch (e: Exception) {
            toast(sf("rotate_fail", e.message ?: ""))
        }
        val lp = buttonParams
        val b = button
        if (lp != null && b != null) {
            lp.x = lp.x.coerceIn(0, (screenW - buttonSize).coerceAtLeast(0))
            lp.y = lp.y.coerceIn(0, (screenH - buttonSize).coerceAtLeast(0))
            runCatching { wm.updateViewLayout(b, lp) }
        }
        val lp2 = langParams
        val b2 = langButton
        if (lp2 != null && b2 != null) {
            lp2.x = lp2.x.coerceIn(0, (screenW - langSize).coerceAtLeast(0))
            lp2.y = lp2.y.coerceIn(0, (screenH - langSize).coerceAtLeast(0))
            runCatching { wm.updateViewLayout(b2, lp2) }
        }
        val lp3 = autoParams
        val b3 = autoBtn
        if (lp3 != null && b3 != null) {
            lp3.x = lp3.x.coerceIn(0, (screenW - autoSize).coerceAtLeast(0))
            lp3.y = lp3.y.coerceIn(0, (screenH - autoSize).coerceAtLeast(0))
            runCatching { wm.updateViewLayout(b3, lp3) }
        }
        if (wasAuto) {
            val r = loadRegion()
            if (r != null) startAuto(r)
        }
    }

    // ---------- ปุ่มลอย (แตะ = แปลทั้งจอ, กดค้าง = เลือกกรอบ) ----------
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
        var longFired = false
        val longRun = Runnable {
            longFired = true
            startSelection(false)
        }
        tv.setOnTouchListener { _, e ->
            when (e.action) {
                MotionEvent.ACTION_DOWN -> {
                    downX = e.rawX; downY = e.rawY; startX = lp.x; startY = lp.y
                    moved = false
                    longFired = false
                    handler.postDelayed(longRun, 500)
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (e.rawX - downX).toInt()
                    val dy = (e.rawY - downY).toInt()
                    if (Math.abs(dx) > 10 || Math.abs(dy) > 10) {
                        moved = true
                        handler.removeCallbacks(longRun)
                    }
                    if (moved) {
                        lp.x = (startX + dx).coerceIn(0, (screenW - buttonSize).coerceAtLeast(0))
                        lp.y = (startY + dy).coerceIn(0, (screenH - buttonSize).coerceAtLeast(0))
                        wm.updateViewLayout(tv, lp)
                    }
                }
                MotionEvent.ACTION_UP -> {
                    handler.removeCallbacks(longRun)
                    if (!moved && !longFired) translateScreen()
                }
                MotionEvent.ACTION_CANCEL -> handler.removeCallbacks(longRun)
            }
            true
        }
        wm.addView(tv, lp)
        button = tv
        buttonParams = lp
    }

    // ---------- ปุ่มสลับภาษาด่วน (แตะเพื่อเลือกภาษาปลายทางใหม่) ----------
    @SuppressLint("ClickableViewAccessibility")
    private fun showLangButton() {
        langSize = (36 * resources.displayMetrics.density).toInt()
        val tv = TextView(this).apply {
            text = target.uppercase(Locale.ROOT)
            textSize = 12f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#CC1F2937"))
            }
        }
        val lp = WindowManager.LayoutParams(
            langSize, langSize,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 24
            y = 400 + buttonSize + 16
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
                    downX = e.rawX; downY = e.rawY; startX = lp.x; startY = lp.y
                    moved = false
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (e.rawX - downX).toInt()
                    val dy = (e.rawY - downY).toInt()
                    if (Math.abs(dx) > 10 || Math.abs(dy) > 10) moved = true
                    if (moved) {
                        lp.x = (startX + dx).coerceIn(0, (screenW - langSize).coerceAtLeast(0))
                        lp.y = (startY + dy).coerceIn(0, (screenH - langSize).coerceAtLeast(0))
                        wm.updateViewLayout(tv, lp)
                    }
                }
                MotionEvent.ACTION_UP -> {
                    if (!moved) showLangPicker()
                }
            }
            true
        }
        wm.addView(tv, lp)
        langButton = tv
        langParams = lp
    }

    // ---------- ปุ่มโหมดอ่านบทสนทนาอัตโนมัติ (แตะ = เริ่ม/หยุด, กดค้าง = เลือกกรอบใหม่) ----------
    @SuppressLint("ClickableViewAccessibility")
    private fun showAutoButton() {
        autoSize = (40 * resources.displayMetrics.density).toInt()
        val tv = TextView(this).apply {
            text = "▶"
            textSize = 16f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#CC1F2937"))
            }
        }
        val lp = WindowManager.LayoutParams(
            autoSize, autoSize,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 22
            y = 400 + buttonSize + 16 + langSize + 16
            alpha = 0.85f
        }

        var downX = 0f
        var downY = 0f
        var startX = 0
        var startY = 0
        var moved = false
        var longFired = false
        val longRun = Runnable {
            longFired = true
            startSelection(true)
        }
        tv.setOnTouchListener { _, e ->
            when (e.action) {
                MotionEvent.ACTION_DOWN -> {
                    downX = e.rawX; downY = e.rawY; startX = lp.x; startY = lp.y
                    moved = false
                    longFired = false
                    handler.postDelayed(longRun, 500)
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (e.rawX - downX).toInt()
                    val dy = (e.rawY - downY).toInt()
                    if (Math.abs(dx) > 10 || Math.abs(dy) > 10) {
                        moved = true
                        handler.removeCallbacks(longRun)
                    }
                    if (moved) {
                        lp.x = (startX + dx).coerceIn(0, (screenW - autoSize).coerceAtLeast(0))
                        lp.y = (startY + dy).coerceIn(0, (screenH - autoSize).coerceAtLeast(0))
                        wm.updateViewLayout(tv, lp)
                    }
                }
                MotionEvent.ACTION_UP -> {
                    handler.removeCallbacks(longRun)
                    if (!moved && !longFired) toggleAuto()
                }
                MotionEvent.ACTION_CANCEL -> handler.removeCallbacks(longRun)
            }
            true
        }
        wm.addView(tv, lp)
        autoBtn = tv
        autoParams = lp
    }

    private fun updateAutoButton(on: Boolean) {
        val b = autoBtn ?: return
        b.text = if (on) "⏸" else "▶"
        val g = GradientDrawable()
        g.shape = GradientDrawable.OVAL
        g.setColor(if (on) Color.parseColor("#E0C026D3") else Color.parseColor("#CC1F2937"))
        b.background = g
    }

    private fun showLangPicker() {
        removePicker()
        val d = resources.displayMetrics.density
        val bg0 = Prefs.themeBg(this)
        val bg = Color.argb(255, Color.red(bg0), Color.green(bg0), Color.blue(bg0))
        val fg = Prefs.themeFg(this)
        val p = (12 * d).toInt()

        val list = LinearLayout(this)
        list.orientation = LinearLayout.VERTICAL
        for (i in Langs.names.indices) {
            val row = TextView(this)
            row.text = (if (Langs.codes[i] == target) "✓ " else "") + Langs.names[i]
            row.textSize = 18f
            row.setTextColor(fg)
            row.setPadding(p, (10 * d).toInt(), p, (10 * d).toInt())
            val idx = i
            row.setOnClickListener { chooseLang(idx) }
            list.addView(row)
        }
        val scroll = ScrollView(this)
        scroll.addView(list)

        val titleView = TextView(this)
        titleView.text = s2("quick_lang_title")
        titleView.textSize = 13f
        titleView.setTextColor(fg)
        titleView.alpha = 0.7f
        titleView.setPadding(p, p / 2, p, p / 2)

        val closeBtn = Button(this)
        closeBtn.text = s("pop_close")
        closeBtn.setOnClickListener { removePicker() }

        val box = LinearLayout(this)
        box.orientation = LinearLayout.VERTICAL
        val bgd = GradientDrawable()
        bgd.cornerRadius = 16 * d
        bgd.setColor(bg)
        box.background = bgd
        box.setPadding(p, p, p, p)
        box.addView(titleView)
        box.addView(scroll, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))
        box.addView(closeBtn)

        val w = minOf((screenW * 0.8f).toInt(), (320 * d).toInt())
        val h = (screenH * 0.75f).toInt()
        val lp = WindowManager.LayoutParams(
            w, h,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        )
        lp.gravity = Gravity.CENTER
        try {
            wm.addView(box, lp)
            picker = box
        } catch (e: Exception) {
            toast(sf("popup_fail", e.message ?: ""))
        }
    }

    private fun chooseLang(i: Int) {
        target = Langs.codes[i]
        Prefs.putInt(this, "target", i)
        langButton?.text = target.uppercase(Locale.ROOT)
        removePicker()
        toast(sf2("quick_lang_set", Langs.names[i]))
    }

    private fun removePicker() {
        picker?.let { runCatching { wm.removeView(it) } }
        picker = null
    }

    private fun setButtonsVisibility(v: Int) {
        button?.visibility = v
        langButton?.visibility = v
        autoBtn?.visibility = v
        autoPanel?.visibility = v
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

    // ---------- เลือกกรอบ ----------
    private fun fullScreenParams(): WindowManager.LayoutParams {
        val flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
        return WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, flags, PixelFormat.TRANSLUCENT
        ).apply {
            if (Build.VERSION.SDK_INT >= 28) {
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
    }

    // forAuto = true: เลือกกรอบสำหรับโหมดอ่านบทสนทนาอัตโนมัติ
    private fun startSelection(forAuto: Boolean) {
        if (busy || selectView != null) return
        removeOverlay()
        removePicker()
        val v = SelectView(this) { rect ->
            handler.post {
                removeSelection()
                if (rect == null) {
                    toast(s("region_cancel"))
                } else if (forAuto) {
                    saveRegion(rect)
                    startAuto(rect)
                } else {
                    translateScreen(rect)
                }
            }
        }
        try {
            wm.addView(v, fullScreenParams())
            selectView = v
            toast(if (forAuto) s5("auto_select_hint") else s("region_hint"))
        } catch (e: Exception) {
            toast(sf("region_fail", e.message ?: ""))
        }
    }

    private fun removeSelection() {
        selectView?.let { runCatching { wm.removeView(it) } }
        selectView = null
    }

    // ---------- แปลหน้าจอ ----------
    private fun lowBattery(): Boolean {
        val bm = getSystemService(Context.BATTERY_SERVICE) as BatteryManager
        val level = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
        return !bm.isCharging && level in 1..10
    }

    private fun translateScreen(region: Rect? = null) {
        val tStart = SystemClock.elapsedRealtime()
        if (busy || tStart - lastDone < 500) return
        if (lowBattery()) {
            toast(s("battery_low"))
            stopSelf()
            return
        }
        busy = true
        removeOverlay()
        removePicker()
        shownChars = 0
        setButtonsVisibility(View.INVISIBLE)
        handler.postDelayed({
            scope.launch {
                try {
                    val full = grabFrame()
                    setButtonsVisibility(View.VISIBLE)
                    if (full == null) {
                        toast(s("grab_fail"))
                        return@launch
                    }
                    var work = full
                    var ox = 0
                    var oy = 0
                    if (region != null) {
                        val l = region.left.coerceIn(0, full.width - 1)
                        val t = region.top.coerceIn(0, full.height - 1)
                        val w = (region.right - l).coerceIn(1, full.width - l)
                        val h = (region.bottom - t).coerceIn(1, full.height - t)
                        work = Bitmap.createBitmap(full, l, t, w, h)
                        ox = l
                        oy = t
                    }
                    // โหมด AI: ส่งภาพให้ AI อ่านและแปล แล้วแสดงในแผง
                    if (aiOn()) {
                        if (AiStore.key(applicationContext).isBlank()) {
                            toast(s7("ai_no_key"))
                            return@launch
                        }
                        startSpin()
                        aiShow(work, region ?: Rect(0, screenH / 2, screenW, screenH))
                        return@launch
                    }
                    startSpin()
                    val shown = withTimeoutOrNull(60_000L) { recognizeAndShow(work, ox, oy) }
                    val end = SystemClock.elapsedRealtime()
                    when {
                        shown == null -> toast(s("timeout"))
                        shown == 0 -> toast(s("none_found"))
                        else -> toast(sf("done_in", (end - tStart) / 1000.0, (tOcr - tStart) / 1000.0))
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    toast(sf("error_msg", e.message ?: ""))
                } finally {
                    stopSpin()
                    setButtonsVisibility(View.VISIBLE)
                    History.flush(applicationContext)
                    scheduleHide()
                    busy = false
                    lastDone = SystemClock.elapsedRealtime()
                }
            }
        }, 150)
    }

    // ส่งภาพให้ AI อ่านและแปล แล้วแสดงผลในแผง (ต้นฉบับตัวเล็ก + คำแปลตัวใหญ่)
    private suspend fun aiShow(bmp: Bitmap, region: Rect) {
        try {
            val items = AiClient.readAndTranslate(bmp, target, aiModelId(), AiStore.key(applicationContext))
            if (items.isEmpty()) {
                toast(s7("ai_none"))
                return
            }
            val trs = ArrayList<String>()
            val ors = ArrayList<String>()
            for (x in items) {
                trs.add(x.translation)
                ors.add(x.original)
            }
            showAutoPanel(trs, region, ors)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            toast(sf7("ai_error", e.message ?: ""))
        }
    }

    private suspend fun grabFrame(): Bitmap? {
        repeat(10) {
            val img = reader?.acquireLatestImage()
            if (img != null) {
                try {
                    return withContext(Dispatchers.Default) { toBitmap(img) }
                } finally {
                    img.close()
                }
            }
            delay(40)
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

    private fun scriptScore(kind: String, text: String): Float {
        var total = 0
        var match = 0
        for (ch in text) {
            if (ch.isWhitespace()) continue
            total++
            val c = ch.code
            val ok = when (kind) {
                "chinese" -> c in 0x4E00..0x9FFF
                "japanese" -> c in 0x4E00..0x9FFF || c in 0x3040..0x30FF
                "korean" -> c in 0xAC00..0xD7AF || c in 0x1100..0x11FF || c in 0x3130..0x318F
                else -> c < 0x250 && ch.isLetterOrDigit()
            }
            if (ok) match++
        }
        return if (total == 0) 0f else match.toFloat() / total
    }

    private fun overlaps(a: Rect, b: Rect): Boolean {
        val i = Rect()
        if (!i.setIntersect(a, b)) return false
        val inter = i.width().toLong() * i.height().toLong()
        val smaller = minOf(
            a.width().toLong() * a.height().toLong(),
            b.width().toLong() * b.height().toLong()
        )
        return smaller > 0 && inter * 10 > smaller * 4
    }

    private fun hasKana(t: String): Boolean {
        for (ch in t) {
            if (ch.code in 0x3040..0x30FF) return true
        }
        return false
    }

    private fun hasHangul(t: String): Boolean {
        for (ch in t) {
            val c = ch.code
            if (c in 0xAC00..0xD7AF || c in 0x1100..0x11FF || c in 0x3130..0x318F) return true
        }
        return false
    }

    private fun hasHan(t: String): Boolean {
        for (ch in t) {
            if (ch.code in 0x4E00..0x9FFF) return true
        }
        return false
    }

    // เลือกภาษาต้นทางของแต่ละกล่อง โดยดูจากตัวอักษรและภาษาของทั้งหน้าจอ
    private fun pickSource(c: Cand, latinLang: String, screenJa: Boolean): String {
        val t = c.text
        if (hasHangul(t)) return TranslateLanguage.KOREAN
        if (hasKana(t)) return TranslateLanguage.JAPANESE
        if (hasHan(t)) {
            if (recognizers.size > 1) {
                return if (screenJa) TranslateLanguage.JAPANESE else TranslateLanguage.CHINESE
            }
            return if (c.kind == "japanese") TranslateLanguage.JAPANESE else TranslateLanguage.CHINESE
        }
        return latinLang
    }

    // ---------- แยกข้อความเป็นบรรทัด / ส่วน แล้วรวมเฉพาะที่เป็นย่อหน้าเดียวกัน ----------
    private fun joinTexts(list: List<String>, kind: String): String {
        val sep = if (kind == "chinese" || kind == "japanese") "" else " "
        return list.joinToString(sep).trim()
    }

    private fun endsSentence(t: String): Boolean {
        val c = t.trim().lastOrNull() ?: return true
        return c == '.' || c == '!' || c == '?' || c == ':' || c == ';' || c == '…' ||
            c == '。' || c == '！' || c == '？' || c == '：' || c == '」' || c == '”' || c == '"'
    }

    // แปลงพิกัดจากภาพที่ขยายแล้วกลับเป็นพิกัดหน้าจอจริง
    private fun mapRect(r: Rect, scale: Int, ox: Int, oy: Int): Rect {
        if (scale <= 1) {
            val rr = Rect(r)
            rr.offset(ox, oy)
            return rr
        }
        return Rect(
            r.left / scale + ox,
            r.top / scale + oy,
            (r.right + scale - 1) / scale + ox,
            (r.bottom + scale - 1) / scale + oy
        )
    }

    // แตกแต่ละบรรทัดเป็นส่วนๆ ถ้ามีช่องว่างกว้างคั่นกลาง (เช่นเมนูที่เรียงข้างกัน)
    private fun collectSegs(result: Text, kind: String, scale: Int, ox: Int, oy: Int): List<Seg> {
        val out = ArrayList<Seg>()
        for (block in result.textBlocks) {
            for (line in block.lines) {
                val lb = line.boundingBox ?: continue
                val lh = lb.height().coerceAtLeast(1)
                val els = ArrayList<Text.Element>()
                for (e in line.elements) {
                    if (e.boundingBox != null) els.add(e)
                }
                els.sortBy { it.boundingBox!!.left }

                val parts = ArrayList<Pair<Rect, String>>()
                if (els.size >= 2) {
                    var cur: Rect? = null
                    val texts = ArrayList<String>()
                    var prevRight = 0
                    for (e in els) {
                        val eb = e.boundingBox!!
                        val c0 = cur
                        if (c0 != null && eb.left - prevRight > lh * 1.2f) {
                            parts.add(Pair(c0, joinTexts(texts, kind)))
                            cur = null
                            texts.clear()
                        }
                        val c1 = cur
                        if (c1 == null) cur = Rect(eb) else c1.union(eb)
                        texts.add(e.text)
                        prevRight = maxOf(prevRight, eb.right)
                    }
                    val last = cur
                    if (last != null) parts.add(Pair(last, joinTexts(texts, kind)))
                }

                if (parts.size >= 2) {
                    for ((r, t) in parts) {
                        out.add(Seg(mapRect(r, scale, ox, oy), t, false))
                    }
                } else {
                    out.add(Seg(mapRect(lb, scale, ox, oy), line.text.trim(), true))
                }
            }
        }
        return out
    }

    // รวมบรรทัดที่ชิดกัน จัดแนวเดียวกัน ขนาดใกล้เคียงกัน และบรรทัดบนยังไม่จบประโยค
    private fun mergeSegs(segs: List<Seg>): List<Group> {
        val sorted = segs.sortedWith(compareBy<Seg>({ it.box.top }, { it.box.left }))
        val groups = ArrayList<Group>()
        for (sg in sorted) {
            var host: Group? = null
            if (sg.canMerge) {
                var bestGap = Int.MAX_VALUE
                for (g in groups) {
                    if (!g.mergeable) continue
                    val a = g.last
                    val h1 = a.height().coerceAtLeast(1)
                    val h2 = sg.box.height().coerceAtLeast(1)
                    val small = minOf(h1, h2)
                    val big = maxOf(h1, h2)
                    if (big > small * 1.4f) continue
                    val gap = sg.box.top - a.bottom
                    if (gap < -(small / 2) || gap > small * 0.6f) continue
                    val leftOk = Math.abs(sg.box.left - a.left) <= small * 0.8f
                    val centerOk = Math.abs(sg.box.centerX() - a.centerX()) <= small * 0.8f
                    if (!leftOk && !centerOk) continue
                    if (endsSentence(g.lastText)) continue
                    if (gap < bestGap) {
                        bestGap = gap
                        host = g
                    }
                }
            }
            if (host != null) {
                host.parts.add(sg.text)
                host.box.union(sg.box)
                host.last = sg.box
                host.lastText = sg.text
                host.lines++
            } else {
                val parts = ArrayList<String>()
                parts.add(sg.text)
                groups.add(Group(Rect(sg.box), sg.box, sg.text, parts, 1, sg.canMerge))
            }
        }
        return groups
    }

    // ---------- ปรับภาพสำหรับฟอนต์พิกเซลของเกม (เช่น Minecraft) ----------
    // ความเป็นคำอ่านรู้เรื่อง 0..1 (นับคำที่มีสระ) ใช้ตัดข้อความขยะและเลือกผลที่ดีกว่า
    private fun wordQuality(t: String): Float {
        var tokens = 0
        var good = 0
        for (tok in t.split(' ')) {
            val core = tok.trim { !it.isLetterOrDigit() }
            if (core.isEmpty() || core.none { it.isLetter() }) continue
            tokens++
            val low = core.lowercase()
            if (low == "a" || low == "i" || low == "o") {
                good++
                continue
            }
            if (core.length < 2 || !core.all { it.isLetter() }) continue
            var v = false
            for (ch in low) {
                if (ch in "aeiouyàáâäèéêëìíîïòóôöùúûü") { v = true; break }
            }
            if (v) good++
        }
        return if (tokens == 0) 0f else good.toFloat() / tokens
    }

    private fun qual(c: Cand): Float = if (c.kind == "latin") wordQuality(c.text) else 1f

    // เก็บเฉพาะพิกเซลที่เป็นตัวอักษร (bright = ตัวสว่างบนพื้นมืด, ไม่ใช่ = ตัวเข้มบนพื้นสว่าง) แล้วกลับเป็นตัวดำบนพื้นขาว
    private fun threshold(px: IntArray, w: Int, h: Int, bright: Boolean): Bitmap {
        val res = IntArray(px.size)
        for (i in px.indices) {
            val p = px[i]
            val r = (p shr 16) and 0xFF
            val g = (p shr 8) and 0xFF
            val b = p and 0xFF
            val mx = maxOf(r, maxOf(g, b))
            val isText = if (bright) mx >= 160 else mx <= 110
            res[i] = if (isText) Color.BLACK else Color.WHITE
        }
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        bmp.setPixels(res, 0, w, 0, 0, w, h)
        return bmp
    }

    // สร้างภาพที่ขยายและแยกตัวอักษรแล้ว 1-2 แบบ คืนค่า (ภาพ, อัตราขยาย)
    private suspend fun makeVariants(src: Bitmap): List<Pair<Bitmap, Int>> = withContext(Dispatchers.Default) {
        val out = ArrayList<Pair<Bitmap, Int>>()
        val area = src.width.toDouble() * src.height.toDouble()
        val scale = Math.floor(Math.sqrt(3_000_000.0 / area)).toInt().coerceIn(1, 3)
        val w = src.width * scale
        val h = src.height * scale
        val up = if (scale == 1) src else Bitmap.createScaledBitmap(src, w, h, true)
        val px = IntArray(w * h)
        up.getPixels(px, 0, w, 0, 0, w, h)

        var sum = 0L
        var n = 0
        var i = 0
        while (i < px.size) {
            val p = px[i]
            sum += ((p shr 16) and 0xFF) * 3 + ((p shr 8) and 0xFF) * 6 + (p and 0xFF)
            n++
            i += 7
        }
        val mean = if (n == 0) 128 else (sum / n / 10).toInt()

        if (mean < 150) out.add(Pair(threshold(px, w, h, true), scale))
        if (mean > 100) out.add(Pair(threshold(px, w, h, false), scale))
        out
    }

    // อ่านภาพด้วยตัวอ่านทุกตัวพร้อมกัน ได้รายการข้อความ (skipOwn = ข้ามปุ่ม/แผงของแอปเอง)
    private suspend fun ocrCands(bmp: Bitmap, ox: Int, oy: Int, skipOwn: Boolean): List<Cand> {
        val multi = recognizers.size > 1
        val cands = ArrayList<Cand>()
        val own: List<Rect> = if (skipOwn) ownRects() else emptyList()

        val variants = ArrayList<Pair<Bitmap, Int>>()
        if (Prefs.getInt(this, "pixel", 1) == 1) {
            try {
                variants.addAll(makeVariants(bmp))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // ข้ามการปรับภาพ
            }
        }

        coroutineScope {
            val jobs = ArrayList<Deferred<OcrOut?>>()
            val origImage = InputImage.fromBitmap(bmp, 0)
            for ((kind, rec) in recognizers) {
                jobs.add(
                    async {
                        try {
                            OcrOut(kind, 1, false, rec.process(origImage).await())
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            null
                        }
                    }
                )
            }
            for ((vb, sc) in variants) {
                val vi = InputImage.fromBitmap(vb, 0)
                for ((kind, rec) in recognizers) {
                    if (kind != "latin") continue
                    jobs.add(
                        async {
                            try {
                                OcrOut(kind, sc, true, rec.process(vi).await())
                            } catch (e: CancellationException) {
                                throw e
                            } catch (e: Exception) {
                                null
                            }
                        }
                    )
                }
            }
            for (j in jobs) {
                val o = j.await() ?: continue
                val segs = collectSegs(o.text, o.kind, o.scale, ox, oy)
                for (g in mergeSegs(segs)) {
                    val text = joinTexts(g.parts, o.kind)
                    if (text.length < 2) continue
                    if (text.none { it.isLetter() }) continue
                    if (o.variant && (text.length < 3 || wordQuality(text) < 0.5f)) continue
                    val score = scriptScore(o.kind, text)
                    if (multi && score < 0.3f) continue
                    var hit = false
                    for (r in own) {
                        if (Rect.intersects(r, g.box)) { hit = true; break }
                    }
                    if (hit) continue
                    cands.add(Cand(Rect(g.box), text, score, o.kind, g.lines))
                }
            }
        }

        val sorted = cands.sortedWith(
            compareByDescending<Cand> { it.score * (0.4f + 0.6f * qual(it)) }
                .thenByDescending { it.text.length }
        )
        val chosen = ArrayList<Cand>()
        for (c in sorted) {
            var clash = false
            for (o in chosen) {
                if (overlaps(o.box, c.box)) { clash = true; break }
            }
            if (!clash) chosen.add(c)
        }
        return chosen
    }

    // ตัดสินภาษาต้นทางจากทั้งหน้าจอ (แม่นกว่าเดาทีละคำสั้นๆ) คืนค่า (ภาษาละติน, มีคานะไหม)
    private suspend fun detectScreen(chosen: List<Cand>): Pair<String, Boolean> {
        var anyKana = false
        for (c in chosen) {
            if (hasKana(c.text)) { anyKana = true; break }
        }
        var detected = TranslateLanguage.ENGLISH
        val latinJoined = chosen.filter { it.kind == "latin" }.joinToString(". ") { it.text }.take(800)
        if (latinJoined.length >= 6) {
            try {
                val code = langId.identifyLanguage(latinJoined).await()
                if (code != "und") {
                    val l = TranslateLanguage.fromLanguageTag(code)
                    if (l != null) detected = l
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // ใช้ค่าเริ่มต้นเป็นอังกฤษ
            }
        }
        return Pair(detected, anyKana)
    }

    // อ่านภาพทุกตัวพร้อมกัน แล้วแปลทุกกล่องพร้อมกัน แสดงทีละกล่องทันทีที่เสร็จ
    private suspend fun recognizeAndShow(bmp: Bitmap, ox: Int, oy: Int): Int {
        val myEpoch = epoch
        val chosen = ocrCands(bmp, ox, oy, false)
        tOcr = SystemClock.elapsedRealtime()
        val det = detectScreen(chosen)
        val screenLatin: String = det.first
        val screenJa: Boolean = det.second

        var shown = 0
        coroutineScope {
            for (c in chosen.take(MAX_BOXES)) {
                launch {
                    var src = pickSource(c, screenLatin, screenJa)
                    // ข้อความยาว (เป็นประโยค) เดาภาษาของกล่องนั้นเองได้แม่นพอ
                    if (c.kind == "latin" && c.text.length >= 25) {
                        try {
                            val code = langId.identifyLanguage(c.text).await()
                            if (code != "und") {
                                val l = TranslateLanguage.fromLanguageTag(code)
                                if (l != null) src = l
                            }
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            // ใช้ภาษาของทั้งหน้าจอ
                        }
                    }
                    var tr: Tr? = null
                    try {
                        tr = translate(c.text, src)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        // ข้ามข้อความที่แปลไม่ได้
                    }
                    if (tr != null && myEpoch == epoch) {
                        addBox(Item(c.box, c.text, tr.text, tr.src, c.lines))
                        shown++
                    }
                }
            }
        }
        return shown
    }

    private suspend fun translate(text: String, src: String): Tr? {
        if (src == target) return null
        val saved = History.get(applicationContext, target, text)
        if (saved != null && (saved.edited || saved.src == src)) {
            return Tr(saved.translated, saved.src)
        }
        val key = "$src>$target"
        val tr = translators.getOrPut(key) {
            Translation.getClient(
                TranslatorOptions.Builder().setSourceLanguage(src).setTargetLanguage(target).build()
            )
        }
        tr.downloadModelIfNeeded(DownloadConditions.Builder().build()).await()
        val out: String = tr.translate(text).await()
        History.put(applicationContext, target, text, out, src)
        return Tr(out, src)
    }

    // ---------- คำนวณขนาดกล่องคำแปลให้เห็นครบ ไม่ถูกตัด ----------
    private fun fitBox(item: Item): Fit {
        val d = resources.displayMetrics.density
        val textMaxPx = Prefs.getInt(this, "textMax", 20).coerceIn(10, 40) * d
        val minPx = 10f * d
        val padH = (6 * d).toInt()
        val padV = (3 * d).toInt()
        val minW = (56 * d).toInt()
        val minH = (28 * d).toInt()
        val lineH = item.box.height().toFloat() / item.lines.coerceAtLeast(1)
        var size = (lineH * 0.62f).coerceIn(minPx, textMaxPx)
        val baseW = item.box.width().coerceAtLeast(minW).coerceAtMost(screenW)
        val maxGrowW = (baseW * 2.2f).toInt().coerceAtMost(screenW)
        val targetH = (item.box.height() * 1.5f).toInt().coerceAtLeast(minH)
        var w = baseW
        var h = minH
        val paint = TextPaint(Paint.ANTI_ALIAS_FLAG)
        val text = item.translated
        var tries = 0
        while (tries < 40) {
            paint.textSize = size
            val layout = StaticLayout.Builder
                .obtain(text, 0, text.length, paint, (w - 2 * padH).coerceAtLeast(20))
                .build()
            h = layout.height + 2 * padV
            if (h <= targetH) break
            if (w < maxGrowW) {
                w = (w * 1.25f).toInt().coerceAtMost(maxGrowW)
            } else if (size > minPx) {
                size = (size - d).coerceAtLeast(minPx)
            } else {
                break
            }
            tries++
        }
        h = h.coerceAtLeast(minH).coerceAtMost((screenH * 0.7f).toInt())
        w = w.coerceAtMost(screenW)
        val x = if (item.box.left + w > screenW) (screenW - w).coerceAtLeast(0) else item.box.left
        val y = if (item.box.top + h > screenH) (screenH - h).coerceAtLeast(0) else item.box.top
        return Fit(w, h, x, y, size, padH, padV)
    }

    // ---------- แสดงคำแปล (แต่ละกล่องเป็นหน้าต่างของตัวเอง แตะได้เฉพาะในกล่อง) ----------
    private fun addBox(item: Item) {
        if (overlayViews.size >= MAX_BOXES) return
        val bg = Prefs.themeBg(this)
        val fg = Prefs.themeFg(this)
        val winAlpha = Prefs.getInt(this, "opacity", 80).coerceIn(40, 80) / 100f
        val fit = fitBox(item)

        val tv = TextView(this).apply {
            text = item.translated
            setTextColor(fg)
            setBackgroundColor(bg)
            gravity = Gravity.CENTER_VERTICAL
            setTextSize(TypedValue.COMPLEX_UNIT_PX, fit.sizePx)
            setPadding(fit.padH, fit.padV, fit.padH, fit.padV)
            setOnClickListener { showPopup(item) }
        }
        val lp = WindowManager.LayoutParams(
            fit.w, fit.h,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = fit.x
            y = fit.y
            alpha = winAlpha
            if (Build.VERSION.SDK_INT >= 28) {
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
        try {
            wm.addView(tv, lp)
            overlayViews.add(tv)
            shownChars += item.translated.length
        } catch (e: Exception) {
            // ข้ามกล่องที่แสดงไม่ได้
        }
    }

    private fun scheduleHide() {
        if (overlayViews.isEmpty() || popup != null) return
        hideRunnable?.let { handler.removeCallbacks(it) }
        val baseMs = Prefs.getInt(this, "seconds", 5).coerceIn(2, 15) * 1000L
        val ms = (baseMs + shownChars * 70L).coerceAtMost(30000L)
        val r = Runnable { removeOverlay() }
        hideRunnable = r
        handler.postDelayed(r, ms)
    }

    // ---------- กล่องเด้งสองโซน: เลื่อนอ่านได้ ปุ่มตรึงอยู่ด้านล่าง รองรับแนวนอน ----------
    private fun showPopup(item: Item) {
        hideRunnable?.let { handler.removeCallbacks(it) }
        hideRunnable = null
        popup?.let { runCatching { wm.removeView(it) } }
        popup = null

        val d = resources.displayMetrics.density
        val bg0 = Prefs.themeBg(this)
        val bg = Color.argb(255, Color.red(bg0), Color.green(bg0), Color.blue(bg0))
        val fg = Prefs.themeFg(this)
        val p = (14 * d).toInt()
        val barH = (130 * d).toInt()
        val maxScroll = ((screenH * 0.9f).toInt() - barH - 2 * p).coerceAtLeast((90 * d).toInt())

        // ส่วนข้อความ (เลื่อนได้)
        val content = LinearLayout(this)
        content.orientation = LinearLayout.VERTICAL

        fun zone(title: String, text: String) {
            val tt = TextView(this)
            tt.text = title
            tt.textSize = 12f
            tt.setTextColor(fg)
            tt.alpha = 0.7f
            content.addView(tt)
            val body = TextView(this)
            body.text = text
            body.textSize = 18f
            body.setTextColor(fg)
            body.setPadding(0, (4 * d).toInt(), 0, (12 * d).toInt())
            content.addView(body)
        }

        zone(sf("pop_src", langName(item.srcLang)), item.original)
        zone(sf("pop_tr", langName(target)), item.translated)

        val scroll = MaxHeightScroll(this, maxScroll)
        scroll.addView(content)

        // ปุ่มด้านล่าง (ตรึงไว้ ไม่เลื่อนตามข้อความ)
        fun smallBtn(label: String, onClick: () -> Unit): Button {
            val b = Button(this)
            b.text = label
            b.textSize = 12f
            b.minHeight = 0
            b.minimumHeight = (40 * d).toInt()
            b.setOnClickListener { onClick() }
            return b
        }

        fun weightLp() = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)

        val row1 = LinearLayout(this)
        row1.orientation = LinearLayout.HORIZONTAL
        row1.addView(smallBtn("🔊 " + langName(item.srcLang)) { speak(item.original, item.srcLang) }, weightLp())
        row1.addView(smallBtn("🔊 " + langName(target)) { speak(item.translated, target) }, weightLp())

        val row2 = LinearLayout(this)
        row2.orientation = LinearLayout.HORIZONTAL
        row2.addView(
            smallBtn(s2("pop_save")) {
                Cards.add(applicationContext, item.original, item.translated, item.srcLang, target)
                toast(s2("saved_ok"))
            },
            weightLp()
        )
        row2.addView(smallBtn(s("pop_edit")) { openEdit(item) }, weightLp())
        row2.addView(smallBtn(s("pop_close")) { removeOverlay() }, weightLp())

        val bar = LinearLayout(this)
        bar.orientation = LinearLayout.VERTICAL
        bar.addView(row1, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))
        bar.addView(row2, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))

        val box = LinearLayout(this)
        box.orientation = LinearLayout.VERTICAL
        box.setPadding(p, p, p, p)
        val bgd = GradientDrawable()
        bgd.cornerRadius = 16 * d
        bgd.setColor(bg)
        box.background = bgd
        box.addView(scroll, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))
        box.addView(bar, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))

        val maxWdp = if (screenW > screenH) 560 else 460
        val w = minOf((screenW * 0.9f).toInt(), (maxWdp * d).toInt())
        val lp = WindowManager.LayoutParams(
            w, WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        )
        lp.gravity = Gravity.CENTER
        try {
            wm.addView(box, lp)
            popup = box
        } catch (e: Exception) {
            toast(sf("popup_fail", e.message ?: ""))
        }
    }

    private fun openEdit(item: Item) {
        try {
            val i = Intent(this, HistoryActivity::class.java)
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            i.putExtra("edit_text", item.original)
            i.putExtra("edit_target", target)
            startActivity(i)
            removeOverlay()
        } catch (e: Exception) {
            toast(sf("edit_fail", e.message ?: ""))
        }
    }

    private fun warnTts(key: String) {
        val now = SystemClock.elapsedRealtime()
        if (now - lastTtsWarn > 8000) {
            lastTtsWarn = now
            toast(s(key))
        }
    }

    private fun speak(text: String, langTag: String) {
        val t = tts
        if (t == null || !ttsReady) {
            warnTts("tts_notready")
            return
        }
        val res = t.setLanguage(Locale.forLanguageTag(langTag))
        if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
            warnTts("tts_nolang")
            return
        }
        t.speak(text, TextToSpeech.QUEUE_FLUSH, null, "tts")
    }

    private fun removeOverlay() {
        epoch++
        hideRunnable?.let { handler.removeCallbacks(it) }
        hideRunnable = null
        for (v in overlayViews) runCatching { wm.removeView(v) }
        overlayViews.clear()
        popup?.let { runCatching { wm.removeView(it) } }
        popup = null
        runCatching { tts?.stop() }
    }

    // ================= โหมดอ่านบทสนทนา/โจทย์อัตโนมัติ =================
    private fun orient(): String = if (screenW > screenH) "L" else "P"

    private fun saveRegion(r: Rect) {
        val o = orient()
        Prefs.putInt(this, "ar" + o + "l", r.left)
        Prefs.putInt(this, "ar" + o + "t", r.top)
        Prefs.putInt(this, "ar" + o + "r", r.right)
        Prefs.putInt(this, "ar" + o + "b", r.bottom)
    }

    private fun loadRegion(): Rect? {
        val o = orient()
        val l = Prefs.getInt(this, "ar" + o + "l", -1)
        val t = Prefs.getInt(this, "ar" + o + "t", -1)
        val r = Prefs.getInt(this, "ar" + o + "r", -1)
        val b = Prefs.getInt(this, "ar" + o + "b", -1)
        if (l < 0 || t < 0 || r <= l || b <= t) return null
        return Rect(l, t, minOf(r, screenW), minOf(b, screenH))
    }

    private fun toggleAuto() {
        if (autoJob != null) {
            stopAuto()
            toast(s5("auto_off"))
            return
        }
        val r = loadRegion()
        if (r == null) startSelection(true) else startAuto(r)
    }

    private fun startAuto(r: Rect) {
        autoJob?.cancel()
        autoRegion = Rect(r)
        autoSpeak = Prefs.getInt(this, "autoSpeak", 1) == 1
        panelPosSet = false
        removeAutoPanel()
        updateAutoButton(true)
        toast(s5("auto_on"))
        autoJob = scope.launch {
            try {
                if (aiOn() && AiStore.key(applicationContext).isNotBlank()) {
                    autoLoopAi()
                } else {
                    if (aiOn()) toast(s7("ai_no_key"))
                    autoLoop()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                toast(sf("error_msg", e.message ?: ""))
                updateAutoButton(false)
                removeAutoPanel()
                autoJob = null
            }
        }
    }

    private fun stopAuto() {
        autoJob?.cancel()
        autoJob = null
        autoRegion = null
        removeAutoPanel()
        runCatching { tts?.stop() }
        updateAutoButton(false)
    }

    // ลายนิ้วมือของภาพ ใช้เช็กว่าพิกเซลในกรอบเปลี่ยนไหม (ถ้าไม่เปลี่ยนก็ไม่ต้องอ่านภาพซ้ำ)
    private fun signature(b: Bitmap): Int {
        val s = Bitmap.createScaledBitmap(b, 32, 16, true)
        val px = IntArray(32 * 16)
        s.getPixels(px, 0, 32, 0, 0, 32, 16)
        if (s !== b) s.recycle()
        var h = 17
        for (p in px) {
            h = h * 31 + ((p shr 4) and 0x0F0F0F)
        }
        return h
    }

    private fun normalize(t: String): String {
        val sb = StringBuilder()
        for (ch in t.lowercase()) {
            if (ch.isLetterOrDigit()) sb.append(ch)
        }
        return sb.toString()
    }

    // ความคล้ายของข้อความ 0..1 (ทนต่อการอ่านภาพพลาดไม่กี่ตัวอักษร)
    private fun similarity(a0: String, b0: String): Double {
        if (a0 == b0) return 1.0
        if (a0.isEmpty() || b0.isEmpty()) return 0.0
        val a = a0.take(400)
        val b = b0.take(400)
        val n = a.length
        val m = b.length
        var prev = IntArray(m + 1) { it }
        var cur = IntArray(m + 1)
        for (i in 1..n) {
            cur[0] = i
            for (j in 1..m) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                cur[j] = minOf(prev[j] + 1, cur[j - 1] + 1, prev[j - 1] + cost)
            }
            val tmp = prev
            prev = cur
            cur = tmp
        }
        return 1.0 - prev[m].toDouble() / maxOf(n, m)
    }

    // พื้นที่ของปุ่มลอยและแผงคำแปลของแอปเอง (ไม่อ่านข้อความในบริเวณนี้)
    private fun ownRects(): List<Rect> {
        val out = ArrayList<Rect>()
        val pad = (12 * resources.displayMetrics.density).toInt()
        fun add(lp: WindowManager.LayoutParams?, v: View?, w: Int, h: Int) {
            if (lp == null || v == null) return
            val r = Rect(lp.x, lp.y, lp.x + w, lp.y + h)
            r.inset(-pad, -pad)
            out.add(r)
        }
        add(buttonParams, button, buttonSize, buttonSize)
        add(langParams, langButton, langSize, langSize)
        add(autoParams, autoBtn, autoSize, autoSize)
        val pv = autoPanel
        if (pv != null) add(autoPanelParams, pv, maxOf(pv.width, 1), maxOf(pv.height, autoPanelH))
        return out
    }

    // แปลข้อความแต่ละย่อหน้า (โจทย์/ตัวเลือก) ตามลำดับบนลงล่าง
    private suspend fun autoTranslate(chosen: List<Cand>): List<String> {
        val det = detectScreen(chosen)
        val latin: String = det.first
        val ja: Boolean = det.second
        val out = arrayOfNulls<String>(chosen.size)
        coroutineScope {
            for (i in chosen.indices) {
                val c = chosen[i]
                launch {
                    var src = pickSource(c, latin, ja)
                    if (c.kind == "latin" && c.text.length >= 25) {
                        try {
                            val code = langId.identifyLanguage(c.text).await()
                            if (code != "und") {
                                val l = TranslateLanguage.fromLanguageTag(code)
                                if (l != null) src = l
                            }
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            // ใช้ภาษาของทั้งหน้าจอ
                        }
                    }
                    try {
                        val tr = translate(c.text, src)
                        if (tr != null) out[i] = tr.text
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        // ข้ามข้อความที่แปลไม่ได้
                    }
                }
            }
        }
        val res = ArrayList<String>()
        for (x in out) {
            if (x != null) res.add(x)
        }
        return res
    }

    private suspend fun autoLoop() {
        // กระตุ้นให้เกิดเฟรมใหม่หนึ่งครั้ง กรณีหน้าจอนิ่งอยู่
        autoBtn?.visibility = View.INVISIBLE
        delay(150)
        autoBtn?.visibility = View.VISIBLE

        var curCands: List<Cand> = emptyList()
        var sample = ""
        var shownKey = ""
        var sig = 0
        var stable = 0
        var gone = 0
        while (true) {
            delay(700)
            val region = autoRegion ?: return
            if (busy || selectView != null) continue
            if (lowBattery()) {
                toast(s("battery_low"))
                stopAuto()
                return
            }
            val img = reader?.acquireLatestImage()
            if (img == null) {
                // หน้าจอไม่เปลี่ยน ถือว่าข้อความเดิมคงที่
                stable++
            } else {
                val full = try {
                    withContext(Dispatchers.Default) { toBitmap(img) }
                } finally {
                    img.close()
                }
                val l = region.left.coerceIn(0, full.width - 1)
                val t = region.top.coerceIn(0, full.height - 1)
                val w = (region.right - l).coerceIn(1, full.width - l)
                val h = (region.bottom - t).coerceIn(1, full.height - t)
                val crop = Bitmap.createBitmap(full, l, t, w, h)
                val newSig = signature(crop)
                if (newSig == sig) {
                    stable++
                } else {
                    sig = newSig
                    var cands: List<Cand>? = null
                    try {
                        cands = ocrCands(crop, l, t, true)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        // ข้ามรอบนี้
                    }
                    if (cands != null) {
                        val ordered = cands.sortedWith(compareBy<Cand>({ it.box.top }, { it.box.left }))
                        val joined = normalize(ordered.joinToString(" ") { it.text })
                        if (similarity(joined, sample) >= 0.96) {
                            stable++
                        } else {
                            sample = joined
                            curCands = ordered
                            stable = 0
                        }
                    }
                }
            }

            // ข้อความนิ่งแล้ว (ไม่เปลี่ยนอย่างน้อย 1 รอบ) ค่อยแปลและอ่าน
            if (stable >= 1) {
                if (sample.isNotEmpty()) {
                    gone = 0
                    if (similarity(sample, shownKey) < 0.9) {
                        shownKey = sample
                        val texts = autoTranslate(curCands)
                        if (texts.isNotEmpty()) showAutoPanel(texts, region)
                    }
                } else {
                    gone++
                    if (gone >= 2 && shownKey.isNotEmpty()) {
                        removeAutoPanel()
                        shownKey = ""
                    }
                }
            }
            if (stable > 1000) stable = 2
        }
    }

    // โหมดอัตโนมัติแบบใช้ AI: ส่งภาพให้ AI เมื่อภาพนิ่งแล้ว (หรือเปลี่ยนตลอดนานๆ ค่อยส่งเป็นระยะ)
    private suspend fun autoLoopAi() {
        autoBtn?.visibility = View.INVISIBLE
        delay(150)
        autoBtn?.visibility = View.VISIBLE

        var latest: Bitmap? = null
        var sig = 0
        var stable = 0
        var changing = 0
        var sentSig = 0
        var hasSent = false
        var lastCall = 0L
        var lastKey = ""
        while (true) {
            delay(700)
            val region = autoRegion ?: return
            if (busy || selectView != null) continue
            if (lowBattery()) {
                toast(s("battery_low"))
                stopAuto()
                return
            }
            val img = reader?.acquireLatestImage()
            if (img == null) {
                stable++
                changing = 0
            } else {
                val full = try {
                    withContext(Dispatchers.Default) { toBitmap(img) }
                } finally {
                    img.close()
                }
                val l = region.left.coerceIn(0, full.width - 1)
                val t = region.top.coerceIn(0, full.height - 1)
                val w = (region.right - l).coerceIn(1, full.width - l)
                val h = (region.bottom - t).coerceIn(1, full.height - t)
                val crop = Bitmap.createBitmap(full, l, t, w, h)
                latest = crop
                val newSig = signature(crop)
                if (newSig == sig) {
                    stable++
                    changing = 0
                } else {
                    sig = newSig
                    stable = 0
                    changing++
                }
            }

            val now = SystemClock.elapsedRealtime()
            val bmp = latest
            val sinceCall = now - lastCall
            val settled = stable >= 2 && (!hasSent || sig != sentSig)
            val longChanging = changing >= 8 && sinceCall >= 6000
            if (bmp != null && sinceCall >= 2500 && (settled || longChanging)) {
                lastCall = now
                sentSig = sig
                hasSent = true
                changing = 0
                try {
                    val items = AiClient.readAndTranslate(bmp, target, aiModelId(), AiStore.key(applicationContext))
                    if (items.isEmpty()) {
                        if (lastKey.isNotEmpty()) {
                            removeAutoPanel()
                            lastKey = ""
                        }
                    } else {
                        val trs = ArrayList<String>()
                        val ors = ArrayList<String>()
                        for (x in items) {
                            trs.add(x.translation)
                            ors.add(x.original)
                        }
                        var key = normalize(ors.joinToString(" "))
                        if (key.isEmpty()) key = normalize(trs.joinToString(" "))
                        if (similarity(key, lastKey) < 0.9) {
                            lastKey = key
                            showAutoPanel(trs, region, ors)
                        }
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    toast(sf7("ai_error", e.message ?: ""))
                    delay(4000)
                }
            }
            if (stable > 1000) stable = 2
        }
    }

    // แสดงแผงคำแปล (origs = ต้นฉบับของแต่ละบรรทัด ถ้ามีจะแสดงตัวเล็กเหนือคำแปล)
    @SuppressLint("ClickableViewAccessibility")
    private fun showAutoPanel(texts: List<String>, region: Rect, origs: List<String>? = null) {
        removeAutoPanel()
        val d = resources.displayMetrics.density
        val fg = Ui.TEXT
        val p = (12 * d).toInt()
        val w = minOf((screenW * 0.94f).toInt(), (640 * d).toInt())
        val above = region.top
        val below = screenH - region.bottom
        val placeTop = above >= below
        val avail = (if (placeTop) above else below) - (16 * d).toInt()
        val maxScroll = minOf((screenH * 0.38f).toInt(), avail - (48 * d).toInt()).coerceAtLeast((70 * d).toInt())

        val content = LinearLayout(this)
        content.orientation = LinearLayout.VERTICAL
        for (i in texts.indices) {
            val o = origs?.getOrNull(i)
            if (!o.isNullOrBlank()) {
                val ot = TextView(this)
                ot.text = o
                ot.textSize = 12f
                ot.setTextColor(Ui.TEXT2)
                content.addView(ot)
            }
            val tv = TextView(this)
            tv.text = texts[i]
            tv.textSize = 18f
            tv.setTextColor(fg)
            tv.setPadding(0, 0, 0, (8 * d).toInt())
            content.addView(tv)
        }
        val scroll = MaxHeightScroll(this, maxScroll)
        scroll.addView(content)

        val header = LinearLayout(this)
        header.orientation = LinearLayout.HORIZONTAL
        header.gravity = Gravity.CENTER_VERTICAL
        val title = TextView(this)
        title.text = "⠿ " + s5("auto_title")
        title.textSize = 12f
        title.setTextColor(Ui.TEXT2)
        header.addView(title, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))

        fun iconBtn(label: String): TextView {
            val b = TextView(this)
            b.text = label
            b.textSize = 18f
            b.setTextColor(fg)
            b.gravity = Gravity.CENTER
            b.setPadding((12 * d).toInt(), (6 * d).toInt(), (12 * d).toInt(), (6 * d).toInt())
            return b
        }

        val spk = iconBtn(if (autoSpeak) "🔊" else "🔇")
        spk.setOnClickListener {
            autoSpeak = !autoSpeak
            Prefs.putInt(this, "autoSpeak", if (autoSpeak) 1 else 0)
            spk.text = if (autoSpeak) "🔊" else "🔇"
            if (!autoSpeak) runCatching { tts?.stop() }
        }
        val rep = iconBtn("↻")
        rep.setOnClickListener { speak(lastAutoSpeech, target) }
        val closeBtn = iconBtn("✕")
        closeBtn.setOnClickListener {
            stopAuto()
            toast(s5("auto_off"))
        }
        header.addView(spk)
        header.addView(rep)
        header.addView(closeBtn)

        val box = LinearLayout(this)
        box.orientation = LinearLayout.VERTICAL
        box.setPadding(p, p / 2, p, p)
        box.background = Ui.rounded(this, 0xF01B1033.toInt(), 18f, 0x669F7AEA, 1f)
        box.addView(header)
        box.addView(scroll)

        val lp = WindowManager.LayoutParams(
            w, WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        )
        lp.gravity = Gravity.TOP or Gravity.START
        if (Build.VERSION.SDK_INT >= 28) {
            lp.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
        box.measure(
            View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(screenH, View.MeasureSpec.AT_MOST)
        )
        val mh = box.measuredHeight
        autoPanelH = mh
        var px = (screenW - w) / 2
        var py = if (placeTop) (16 * d).toInt() else (screenH - mh - (16 * d).toInt()).coerceAtLeast(0)
        if (panelPosSet) {
            px = panelX.coerceIn(0, (screenW - w).coerceAtLeast(0))
            py = panelY.coerceIn(0, (screenH - mh).coerceAtLeast(0))
        }
        lp.x = px
        lp.y = py

        // ลากที่แถบหัวแผงเพื่อย้ายตำแหน่ง
        var dx0 = 0f
        var dy0 = 0f
        var sx = 0
        var sy = 0
        header.setOnTouchListener { _, e ->
            when (e.action) {
                MotionEvent.ACTION_DOWN -> {
                    dx0 = e.rawX
                    dy0 = e.rawY
                    sx = lp.x
                    sy = lp.y
                }
                MotionEvent.ACTION_MOVE -> {
                    val hh = box.height.coerceAtLeast(1)
                    lp.x = (sx + (e.rawX - dx0).toInt()).coerceIn(0, (screenW - w).coerceAtLeast(0))
                    lp.y = (sy + (e.rawY - dy0).toInt()).coerceIn(0, (screenH - hh).coerceAtLeast(0))
                    runCatching { wm.updateViewLayout(box, lp) }
                    panelX = lp.x
                    panelY = lp.y
                    panelPosSet = true
                }
            }
            true
        }

        try {
            wm.addView(box, lp)
            autoPanel = box
            autoPanelParams = lp
        } catch (e: Exception) {
            toast(sf("popup_fail", e.message ?: ""))
            return
        }

        lastAutoSpeech = texts.joinToString(". ")
        if (autoSpeak) speak(lastAutoSpeech, target)
    }

    private fun removeAutoPanel() {
        autoPanel?.let { runCatching { wm.removeView(it) } }
        autoPanel = null
        autoPanelParams = null
    }

    private fun toast(msg: String) = Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()

    override fun onDestroy() {
        runCatching { unregisterReceiver(batteryReceiver) }
        stopSpin()
        stopAuto()
        removeOverlay()
        removeSelection()
        removePicker()
        button?.let { runCatching { wm.removeView(it) } }
        langButton?.let { runCatching { wm.removeView(it) } }
        autoBtn?.let { runCatching { wm.removeView(it) } }
        runCatching { tts?.shutdown() }
        History.flush(applicationContext)
        display?.release()
        reader?.close()
        projection?.stop()
        recognizers.forEach { runCatching { it.second.close() } }
        translators.values.forEach { it.close() }
        scope.cancel()
        super.onDestroy()
    }
}
