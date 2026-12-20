package com.example.screentranslator

import android.Manifest
import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.util.Log
import android.util.TypedValue
import android.view.View
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.common.model.RemoteModelManager
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.TranslateRemoteModel

class MainActivity : ComponentActivity() {

    private val targets = linkedMapOf(
        "ไทย" to TranslateLanguage.THAI,
        "อังกฤษ" to TranslateLanguage.ENGLISH,
        "ญี่ปุ่น" to TranslateLanguage.JAPANESE,
        "เกาหลี" to TranslateLanguage.KOREAN,
        "จีน" to TranslateLanguage.CHINESE,
        "ฝรั่งเศส" to TranslateLanguage.FRENCH,
        "เยอรมัน" to TranslateLanguage.GERMAN,
        "สเปน" to TranslateLanguage.SPANISH,
        "อิตาลี" to TranslateLanguage.ITALIAN,
        "โปรตุเกส" to TranslateLanguage.PORTUGUESE,
        "รัสเซีย" to TranslateLanguage.RUSSIAN,
        "อาหรับ" to TranslateLanguage.ARABIC,
        "ฮินดี" to TranslateLanguage.HINDI,
        "เวียดนาม" to TranslateLanguage.VIETNAMESE,
        "อินโดนีเซีย" to TranslateLanguage.INDONESIAN,
        "ตุรกี" to TranslateLanguage.TURKISH
    )

    private val scripts = linkedMapOf(
        "ทั้งหมด (All)" to "all",
        "ละติน (อังกฤษ ฝรั่งเศส สเปน ฯลฯ)" to "latin",
        "จีน" to "chinese",
        "ญี่ปุ่น" to "japanese",
        "เกาหลี" to "korean"
    )

    private var preview: TextView? = null
    private var statusView: TextView? = null
    private var projectionLauncher: ActivityResultLauncher<Intent>? = null
    private var notifLauncher: ActivityResultLauncher<String>? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        try {
            buildUi()
        } catch (t: Throwable) {
            showError(t)
        }
    }

    private fun showError(t: Throwable) {
        val tv = TextView(this).apply {
            text = "เกิดข้อผิดพลาด:\n" + Log.getStackTraceString(t)
            textSize = 12f
            setTextIsSelectable(true)
            setPadding(30, 90, 30, 30)
        }
        setContentView(ScrollView(this).apply { addView(tv) })
    }

    private fun updatePreview() {
        val p = preview ?: return
        p.setTextSize(TypedValue.COMPLEX_UNIT_SP, Prefs.getInt(this, "textMax", 20).coerceIn(10, 40).toFloat())
        p.setTextColor(Prefs.themeFg(this))
        p.setBackgroundColor(Prefs.themeBg(this))
        p.alpha = Prefs.getInt(this, "opacity", 80).coerceIn(40, 80) / 100f
    }

    private fun makeSpinner(items: List<String>, key: String): Spinner {
        val sp = Spinner(this)
        sp.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, items)
        sp.setSelection(Prefs.getInt(this, key, 0).coerceIn(0, items.size - 1))
        sp.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, pos: Int, id: Long) {
                Prefs.putInt(this@MainActivity, key, pos)
                updatePreview()
            }

            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }
        return sp
    }

    private fun addSeek(root: LinearLayout, title: String, lo: Int, hi: Int, key: String, def: Int, unit: String) {
        val value = Prefs.getInt(this, key, def).coerceIn(lo, hi)
        val label = TextView(this)
        label.textSize = 14f
        label.setPadding(0, 24, 0, 4)
        label.text = "$title: $value$unit"
        root.addView(label)

        val bar = SeekBar(this)
        bar.max = hi - lo
        bar.progress = value - lo
        bar.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(sb: SeekBar?, p: Int, fromUser: Boolean) {
                val v = lo + p
                label.text = "$title: $v$unit"
                Prefs.putInt(this@MainActivity, key, v)
                updatePreview()
            }

            override fun onStartTrackingTouch(sb: SeekBar?) {}
            override fun onStopTrackingTouch(sb: SeekBar?) {}
        })
        root.addView(bar)
    }

    private fun setStatus(s: String) {
        statusView?.text = s
    }

    // ---------- โหลดโมเดลภาษาล่วงหน้า ----------
    private fun showModelDialog() {
        setStatus("กำลังเช็กโมเดลที่โหลดไว้แล้ว...")
        RemoteModelManager.getInstance()
            .getDownloadedModels(TranslateRemoteModel::class.java)
            .addOnSuccessListener { models ->
                val have = HashSet<String>()
                for (m in models) have.add(m.language)
                openModelDialog(have)
            }
            .addOnFailureListener {
                openModelDialog(HashSet())
            }
    }

    private fun openModelDialog(have: Set<String>) {
        setStatus("")
        val names = targets.keys.toList()
        val codes = targets.values.toList()
        val labels = Array(names.size) { i ->
            if (codes[i] in have) names[i] + " ✓ (โหลดแล้ว)" else names[i]
        }
        val checked = BooleanArray(names.size)
        AlertDialog.Builder(this)
            .setTitle("เลือกภาษาที่จะโหลดไว้ใช้ออฟไลน์")
            .setMultiChoiceItems(labels, checked) { _, i, c -> checked[i] = c }
            .setPositiveButton("โหลด") { _, _ ->
                val picked = ArrayList<String>()
                for (i in codes.indices) if (checked[i]) picked.add(codes[i])
                downloadModels(picked)
            }
            .setNegativeButton("ยกเลิก", null)
            .show()
    }

    private fun downloadModels(langs: List<String>) {
        if (langs.isEmpty()) {
            Toast.makeText(this, "ยังไม่ได้เลือกภาษา", Toast.LENGTH_SHORT).show()
            return
        }
        val all = ArrayList<String>(langs)
        if (!all.contains(TranslateLanguage.ENGLISH)) all.add(TranslateLanguage.ENGLISH)
        val mgr = RemoteModelManager.getInstance()
        var done = 0

        fun next() {
            if (done >= all.size) {
                setStatus("โหลดโมเดลเสร็จแล้ว ใช้แปลออฟไลน์ได้")
                return
            }
            setStatus("กำลังโหลดโมเดล ${done + 1}/${all.size} (ประมาณ 30 MB ต่อภาษา)...")
            mgr.download(TranslateRemoteModel.Builder(all[done]).build(), DownloadConditions.Builder().build())
                .addOnSuccessListener {
                    done++
                    next()
                }
                .addOnFailureListener { e ->
                    setStatus("โหลดไม่สำเร็จ (${e.message}) ตรวจสอบอินเทอร์เน็ตแล้วลองใหม่")
                }
        }
        next()
    }

    private fun buildUi() {
        projectionLauncher =
            registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
                val data = r.data
                if (r.resultCode == RESULT_OK && data != null) {
                    val tIdx = Prefs.getInt(this, "target", 0).coerceIn(0, targets.size - 1)
                    val sIdx = Prefs.getInt(this, "script", 0).coerceIn(0, scripts.size - 1)
                    val i = Intent(this, OverlayService::class.java).apply {
                        putExtra(OverlayService.EXTRA_CODE, r.resultCode)
                        putExtra(OverlayService.EXTRA_DATA, data)
                        putExtra(OverlayService.EXTRA_TARGET, targets.values.elementAt(tIdx))
                        putExtra(OverlayService.EXTRA_SCRIPT, scripts.values.elementAt(sIdx))
                    }
                    startForegroundService(i)
                    Toast.makeText(this, "เริ่มแล้ว ไปเปิดแอปที่ต้องการแล้วแตะปุ่ม 🌐", Toast.LENGTH_LONG).show()
                    moveTaskToBack(true)
                }
            }
        notifLauncher =
            registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

        val pad = (20 * resources.displayMetrics.density).toInt()
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad * 2, pad, pad)
        }

        fun label(t: String) = TextView(this).apply {
            text = t
            textSize = 14f
            setPadding(0, pad / 2, 0, 4)
        }

        root.addView(TextView(this).apply { text = "แปลหน้าจอ"; textSize = 26f })

        root.addView(label("แปลเป็นภาษา"))
        root.addView(makeSpinner(targets.keys.toList(), "target"))

        root.addView(label("ภาษาของข้อความบนหน้าจอ (ที่ให้แอปอ่าน)"))
        root.addView(makeSpinner(scripts.keys.toList(), "script"))

        root.addView(label("ธีมสีกล่องคำแปล"))
        root.addView(makeSpinner(Prefs.THEME_NAMES, "theme"))

        addSeek(root, "ขนาดตัวอักษรสูงสุด", 10, 40, "textMax", 20, " sp")
        addSeek(root, "ความทึบของกล่องคำแปล", 40, 80, "opacity", 80, "%")
        addSeek(root, "เวลาที่คำแปลค้างบนจอ", 2, 15, "seconds", 5, " วินาที")

        root.addView(label("ตัวอย่าง"))
        preview = TextView(this).apply {
            text = "ตัวอย่างคำแปล: สวัสดี (Hello)"
            setPadding(16, 12, 16, 12)
        }
        root.addView(preview)
        updatePreview()

        root.addView(Button(this).apply {
            text = "เริ่มใช้งาน"
            setOnClickListener { try { start() } catch (t: Throwable) { showError(t) } }
        })
        root.addView(Button(this).apply {
            text = "หยุด"
            setOnClickListener { stopService(Intent(this@MainActivity, OverlayService::class.java)) }
        })
        root.addView(Button(this).apply {
            text = "โหลดโมเดลภาษาล่วงหน้า (ใช้ออฟไลน์)"
            setOnClickListener { showModelDialog() }
        })
        root.addView(Button(this).apply {
            text = "ประวัติการแปล / แก้คำแปล"
            setOnClickListener { startActivity(Intent(this@MainActivity, HistoryActivity::class.java)) }
        })

        statusView = TextView(this).apply {
            textSize = 12f
            setPadding(0, pad / 2, 0, 0)
        }
        root.addView(statusView)

        root.addView(TextView(this).apply {
            text = "ครั้งแรกแอปจะดาวน์โหลดโมเดลภาษา (ต้องมีเน็ต) หลังจากนั้นแปลแบบออฟไลน์ได้ ค่าที่ตั้งและประวัติการแปลถูกจำไว้ในเครื่อง แตะปุ่มลอย 🌐 เพื่อแปลทั้งจอ กดค้างเพื่อเลือกกรอบ"
            textSize = 12f
            setPadding(0, pad, 0, 0)
        })

        setContentView(ScrollView(this).apply { addView(root) })
    }

    private fun start() {
        if (!Settings.canDrawOverlays(this)) {
            Toast.makeText(this, "อนุญาตให้แสดงทับแอปอื่นก่อน แล้วกลับมากดเริ่มอีกครั้ง", Toast.LENGTH_LONG).show()
            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
            return
        }
        if (Build.VERSION.SDK_INT >= 33) notifLauncher?.launch(Manifest.permission.POST_NOTIFICATIONS)
        val mpm = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        projectionLauncher?.launch(mpm.createScreenCaptureIntent())
    }
}
