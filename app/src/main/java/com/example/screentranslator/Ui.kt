package com.example.screentranslator

import android.animation.ValueAnimator
import android.app.Activity
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.os.SystemClock
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.animation.LinearInterpolator
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.Spinner
import android.widget.TextView
import androidx.core.view.WindowCompat

// พื้นหลังเคลื่อนไหว: แสงสีม่วง/ชมพู/น้ำเงินลอยบนพื้นดำม่วง พร้อมดาวระยิบระยับ
class AuroraView(ctx: Context) : View(ctx) {
    private val base = Paint()
    private val colors = intArrayOf(0xFF7C3AED.toInt(), 0xFFC026D3.toInt(), 0xFF4F46E5.toInt())
    private val ax = floatArrayOf(0.2f, 0.85f, 0.5f)
    private val ay = floatArrayOf(0.12f, 0.45f, 0.92f)
    private val sx = doubleArrayOf(0.11, 0.08, 0.06)
    private val sy = doubleArrayOf(0.09, 0.12, 0.07)
    private val ph = doubleArrayOf(0.0, 2.1, 4.2)
    private val radii = floatArrayOf(0.75f, 0.6f, 0.7f)
    private val shaders = arrayOfNulls<RadialGradient>(3)
    private val paints = Array(3) { Paint(Paint.ANTI_ALIAS_FLAG) }
    private val m = Matrix()

    private val starPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rnd = java.util.Random(7)
    private val starX = FloatArray(48) { rnd.nextFloat() }
    private val starY = FloatArray(48) { rnd.nextFloat() }
    private val starR = FloatArray(48) { 0.6f + rnd.nextFloat() * 1.4f }
    private val starPh = DoubleArray(48) { rnd.nextDouble() * 6.2832 }

    private var anim: ValueAnimator? = null
    private var time = 0.0
    private var last = 0L

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        base.shader = LinearGradient(
            0f, 0f, 0f, h.toFloat(),
            intArrayOf(0xFF1B0B35.toInt(), 0xFF0D0619.toInt(), 0xFF05020B.toInt()),
            floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP
        )
        val big = maxOf(w, h).toFloat()
        for (i in 0 until 3) {
            val r = big * radii[i]
            val c0 = (colors[i] and 0x00FFFFFF) or (0x55 shl 24)
            val c1 = colors[i] and 0x00FFFFFF
            val sh = RadialGradient(0f, 0f, r, intArrayOf(c0, c1), floatArrayOf(0f, 1f), Shader.TileMode.CLAMP)
            shaders[i] = sh
            paints[i].shader = sh
        }
    }

    override fun onDraw(c: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        c.drawRect(0f, 0f, w, h, base)
        for (i in 0 until 3) {
            val sh = shaders[i] ?: continue
            val cx = w * (ax[i] + 0.25f * Math.cos(time * sx[i] + ph[i]).toFloat())
            val cy = h * (ay[i] + 0.22f * Math.sin(time * sy[i] + ph[i]).toFloat())
            m.setTranslate(cx, cy)
            sh.setLocalMatrix(m)
            c.drawRect(0f, 0f, w, h, paints[i])
        }
        val d = resources.displayMetrics.density
        for (i in starX.indices) {
            val a = (50 + 130 * (0.5 + 0.5 * Math.sin(time * 1.4 + starPh[i]))).toInt()
            starPaint.color = Color.argb(a, 255, 255, 255)
            c.drawCircle(starX[i] * w, starY[i] * h, starR[i] * d, starPaint)
        }
    }

    private fun start() {
        if (anim != null) return
        val a = ValueAnimator.ofFloat(0f, 1f)
        a.duration = 1000
        a.repeatCount = ValueAnimator.INFINITE
        a.interpolator = LinearInterpolator()
        a.addUpdateListener {
            val now = SystemClock.uptimeMillis()
            if (now - last >= 33) {
                last = now
                time = now / 1000.0
                invalidate()
            }
        }
        a.start()
        anim = a
    }

    private fun stop() {
        anim?.cancel()
        anim = null
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        start()
    }

    override fun onDetachedFromWindow() {
        stop()
        super.onDetachedFromWindow()
    }

    override fun onWindowVisibilityChanged(visibility: Int) {
        super.onWindowVisibilityChanged(visibility)
        if (visibility == VISIBLE) start() else stop()
    }
}

// ชุดตกแต่งสำหรับธีมม่วง-ดำ
object Ui {
    val TEXT = 0xFFF5F3FF.toInt()
    val TEXT2 = 0xFFB9A8E8.toInt()
    val ACCENT = 0xFFA78BFA.toInt()
    val ACCENT2 = 0xFFE879F9.toInt()
    val CARD = 0xCC160B2B.toInt()
    val CARD_STROKE = 0x559F7AEA.toInt()
    val FIELD = 0x55000000
    val DROP = 0xFF1B1033.toInt()

    fun dp(c: Context, v: Float): Int = (v * c.resources.displayMetrics.density).toInt()

    fun rounded(c: Context, color: Int, radiusDp: Float, strokeColor: Int = 0, strokeDp: Float = 0f): GradientDrawable {
        val g = GradientDrawable()
        g.setColor(color)
        g.cornerRadius = radiusDp * c.resources.displayMetrics.density
        if (strokeDp > 0f) {
            g.setStroke(dp(c, strokeDp).coerceAtLeast(1), strokeColor)
        }
        return g
    }

    fun styleWindow(a: Activity) {
        val w = a.window
        w.statusBarColor = 0xFF0B0614.toInt()
        w.navigationBarColor = 0xFF06030D.toInt()
        val ic = WindowCompat.getInsetsController(w, w.decorView)
        ic.isAppearanceLightStatusBars = false
        ic.isAppearanceLightNavigationBars = false
    }

    fun card(c: Context): LinearLayout {
        val l = LinearLayout(c)
        l.orientation = LinearLayout.VERTICAL
        val p = dp(c, 16f)
        l.setPadding(p, p, p, p)
        l.background = rounded(c, CARD, 22f, CARD_STROKE, 1f)
        return l
    }

    fun cardLp(c: Context): LinearLayout.LayoutParams {
        val lp = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
        )
        lp.bottomMargin = dp(c, 14f)
        return lp
    }

    fun btnLp(c: Context): LinearLayout.LayoutParams {
        val lp = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
        )
        lp.topMargin = dp(c, 10f)
        return lp
    }

    fun label(c: Context, text: String): TextView {
        val tv = TextView(c)
        tv.text = text
        tv.textSize = 13f
        tv.setTextColor(TEXT2)
        tv.setPadding(0, dp(c, 10f), 0, dp(c, 6f))
        return tv
    }

    fun gradientTitle(c: Context, text: String, sizeSp: Float): TextView {
        val tv = TextView(c)
        tv.text = text
        tv.textSize = sizeSp
        tv.typeface = Typeface.DEFAULT_BOLD
        tv.setTextColor(Color.WHITE)
        val w = tv.paint.measureText(text).coerceAtLeast(1f)
        tv.paint.shader = LinearGradient(
            0f, 0f, w, 0f,
            intArrayOf(0xFFC4B5FD.toInt(), 0xFFF0ABFC.toInt(), 0xFF818CF8.toInt()),
            null, Shader.TileMode.CLAMP
        )
        return tv
    }

    private fun rippleOf(c: Context, content: GradientDrawable, radiusDp: Float, color: Int): RippleDrawable {
        val mask = rounded(c, Color.WHITE, radiusDp)
        return RippleDrawable(ColorStateList.valueOf(color), content, mask)
    }

    private fun baseButton(c: Context, text: String): Button {
        val b = Button(c)
        b.text = text
        b.transformationMethod = null
        b.stateListAnimator = null
        b.minHeight = 0
        b.minimumHeight = dp(c, 50f)
        b.setPadding(dp(c, 16f), dp(c, 8f), dp(c, 16f), dp(c, 8f))
        return b
    }

    fun primaryButton(c: Context, text: String, onClick: () -> Unit): Button {
        val b = baseButton(c, text)
        b.textSize = 16f
        b.typeface = Typeface.DEFAULT_BOLD
        b.setTextColor(Color.WHITE)
        val g = GradientDrawable(
            GradientDrawable.Orientation.LEFT_RIGHT,
            intArrayOf(0xFF7C3AED.toInt(), 0xFFC026D3.toInt())
        )
        g.cornerRadius = 28f * c.resources.displayMetrics.density
        b.background = rippleOf(c, g, 28f, 0x55FFFFFF)
        b.setOnClickListener { onClick() }
        return b
    }

    fun ghostButton(c: Context, text: String, danger: Boolean, onClick: () -> Unit): Button {
        val b = baseButton(c, text)
        b.textSize = 14f
        if (danger) {
            b.setTextColor(0xFFFECACA.toInt())
            b.background = rippleOf(c, rounded(c, 0x22F87171, 26f, 0x88F87171.toInt(), 1f), 26f, 0x33FFFFFF)
        } else {
            b.setTextColor(0xFFE9D5FF.toInt())
            b.background = rippleOf(c, rounded(c, 0x22A78BFA, 26f, 0x66A78BFA, 1f), 26f, 0x33FFFFFF)
        }
        b.setOnClickListener { onClick() }
        return b
    }

    // ช่องเลือก (Spinner) โทนมืด พร้อมลูกศร
    fun spinnerBox(c: Context, items: List<String>, selected: Int, onPick: (Int) -> Unit): View {
        val sp = Spinner(c)
        val ad = object : ArrayAdapter<String>(c, android.R.layout.simple_spinner_item, items) {
            override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
                val v = super.getView(position, convertView, parent) as TextView
                v.setTextColor(TEXT)
                v.textSize = 16f
                v.setPadding(dp(c, 14f), dp(c, 12f), dp(c, 34f), dp(c, 12f))
                return v
            }

            override fun getDropDownView(position: Int, convertView: View?, parent: ViewGroup): View {
                val v = super.getDropDownView(position, convertView, parent) as TextView
                v.setTextColor(TEXT)
                v.textSize = 16f
                v.setBackgroundColor(DROP)
                v.setPadding(dp(c, 16f), dp(c, 12f), dp(c, 16f), dp(c, 12f))
                return v
            }
        }
        ad.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        sp.adapter = ad
        sp.background = null
        sp.setPopupBackgroundDrawable(ColorDrawable(DROP))
        sp.setSelection(selected.coerceIn(0, (items.size - 1).coerceAtLeast(0)))
        sp.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, pos: Int, id: Long) {
                onPick(pos)
            }

            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }

        val frame = FrameLayout(c)
        frame.background = rounded(c, FIELD, 14f, 0x55A78BFA, 1f)
        frame.addView(
            sp,
            FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT)
        )
        val arrow = TextView(c)
        arrow.text = "▾"
        arrow.textSize = 18f
        arrow.setTextColor(ACCENT)
        arrow.isClickable = false
        val alp = FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT
        )
        alp.gravity = Gravity.END or Gravity.CENTER_VERTICAL
        alp.marginEnd = dp(c, 14f)
        frame.addView(arrow, alp)
        return frame
    }

    fun styleSeek(b: SeekBar) {
        b.progressTintList = ColorStateList.valueOf(ACCENT)
        b.thumbTintList = ColorStateList.valueOf(ACCENT2)
        b.progressBackgroundTintList = ColorStateList.valueOf(0x44FFFFFF)
    }

    // การ์ดค่อยๆ เลื่อนขึ้นมาทีละใบ
    fun enter(views: List<View>) {
        var i = 0
        for (v in views) {
            v.alpha = 0f
            v.translationY = 36f * v.resources.displayMetrics.density
            v.animate().alpha(1f).translationY(0f).setDuration(480).setStartDelay(90L * i).start()
            i++
        }
    }
}
