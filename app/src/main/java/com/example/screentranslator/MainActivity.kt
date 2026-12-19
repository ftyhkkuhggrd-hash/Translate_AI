package com.example.screentranslator

import android.Manifest
import android.content.Context
import android.content.Intent
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.util.Log
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import com.google.mlkit.nl.translate.TranslateLanguage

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
        "ละติน (อังกฤษ ฝรั่งเศส สเปน ฯลฯ)" to "latin",
        "จีน" to "chinese",
        "ญี่ปุ่น" to "japanese",
        "เกาหลี" to "korean"
    )

    private var targetSpinner: Spinner? = null
    private var scriptSpinner: Spinner? = null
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

    private fun buildUi() {
        projectionLauncher =
            registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
                val data = r.data
                if (r.resultCode == RESULT_OK && data != null) {
                    val i = Intent(this, OverlayService::class.java).apply {
                        putExtra(OverlayService.EXTRA_CODE, r.resultCode)
                        putExtra(OverlayService.EXTRA_DATA, data)
                        putExtra(OverlayService.EXTRA_TARGET, targets.values.elementAt(targetSpinner!!.selectedItemPosition))
                        putExtra(OverlayService.EXTRA_SCRIPT, scripts.values.elementAt(scriptSpinner!!.selectedItemPosition))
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

        fun label(t: String) = TextView(this).apply { text = t; textSize = 14f; setPadding(0, pad / 2, 0, 4) }

        root.addView(TextView(this).apply { text = "แปลหน้าจอ"; textSize = 26f })
        root.addView(label("แปลเป็นภาษา"))
        targetSpinner = Spinner(this).apply {
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, targets.keys.toList())
        }
        root.addView(targetSpinner)

        root.addView(label("ภาษาของข้อความบนหน้าจอ (ที่ให้แอปอ่าน)"))
        scriptSpinner = Spinner(this).apply {
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, scripts.keys.toList())
        }
        root.addView(scriptSpinner)

        root.addView(Button(this).apply {
            text = "เริ่มใช้งาน"
            setOnClickListener { try { start() } catch (t: Throwable) { showError(t) } }
        })
        root.addView(Button(this).apply {
            text = "หยุด"
            setOnClickListener { stopService(Intent(this@MainActivity, OverlayService::class.java)) }
        })
        root.addView(TextView(this).apply {
            text = "ครั้งแรกแอปจะดาวน์โหลดโมเดลภาษา (ต้องมีเน็ต) หลังจากนั้นแปลแบบออฟไลน์ได้"
            textSize = 12f
            setPadding(0, pad, 0, 0)
        })
        setContentView(root)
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
