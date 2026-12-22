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

    // ชื่อภาษาแสดงเป็นชื่อของภาษานั้นเอง ทุกคนอ่านออก
    private val targetNames = listOf(
        "ไทย", "English", "日本語", "한국어", "中文", "Français", "Deutsch", "Español",
        "Italiano", "Português", "Русский", "العربية", "हिन्दी", "Tiếng Việt", "Bahasa Indonesia", "Türkçe"
    )
    private val targetCodes = listOf(
        TranslateLanguage.THAI, TranslateLanguage.ENGLISH, TranslateLanguage.JAPANESE,
        TranslateLanguage.KOREAN, TranslateLanguage.CHINESE, TranslateLanguage.FRENCH,
        TranslateLanguage.GERMAN, TranslateLanguage.SPANISH, TranslateLanguage.ITALIAN,
        TranslateLanguage.PORTUGUESE, TranslateLanguage.RUSSIAN, TranslateLanguage.ARABIC,
        TranslateLanguage.HINDI, TranslateLanguage.VIETNAMESE, TranslateLanguage.INDONESIAN,
        TranslateLanguage.TURKISH
    )
    private val scriptKeys = listOf("script_all", "script_latin", "script_zh", "script_ja", "script_ko")
    private val scriptVals = listOf("all", "latin", "chinese", "japanese", "korean")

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
            text = S.t(this@MainActivity, "err_title") + "\n" + Log.getStackTraceString(t)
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

    // เลือกภาษาของแอป เปลี่ยนแล้วสร้างหน้าใหม่ทันที
    private fun makeUiLangSpinner(): Spinner {
        val sp = Spinner(this)
        sp.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, S.LANG_NAMES)
        sp.setSelection(S.lang(this))
        sp.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, pos: Int, id: Long) {
                if (pos != S.lang(this@MainActivity)) {
                    Prefs.putInt(this@MainActivity, "uiLang", pos)
                    recreate()
                }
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
        setStatus(S.t(this, "model_checking"))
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
        val labels = Array(targetNames.size) { i ->
            if (targetCodes[i] in have) targetNames[i] + S.t(this, "model_have") else targetNames[i]
        }
        val checked = BooleanArray(targetNames.size)
        AlertDialog.Builder(this)
            .setTitle(S.t(this, "model_title"))
            .setMultiChoiceItems(labels, checked) { _, i, c -> checked[i] = c }
            .setPositiveButton(S.t(this, "btn_download")) { _, _ ->
                val picked = ArrayList<String>()
                for (i in targetCodes.indices) if (checked[i]) picked.add(targetCodes[i])
                downloadModels(picked)
            }
            .setNegativeButton(S.t(this, "btn_cancel"), null)
            .show()
    }

    private fun downloadModels(langs: List<String>) {
        if (langs.isEmpty()) {
            Toast.makeText(this, S.t(this, "model_none"), Toast.LENGTH_SHORT).show()
            return
        }
        val all = ArrayList<String>(langs)
        if (!all.contains(TranslateLanguage.ENGLISH)) all.add(TranslateLanguage.ENGLISH)
        val mgr = RemoteModelManager.getInstance()
        var done = 0

        fun next() {
            if (done >= all.size) {
                setStatus(S.t(this, "model_done"))
                return
            }
            setStatus(S.f(this, "model_progress", done + 1, all.size))
            mgr.download(TranslateRemoteModel.Builder(all[done]).build(), DownloadConditions.Builder().build())
                .addOnSuccessListener {
                    done++
                    next()
                }
                .addOnFailureListener { e ->
                    setStatus(S.f(this, "model_fail", e.message ?: ""))
                }
        }
        next()
    }

    // ---------- หน้าช่วยเหลือเมื่อเปิดสิทธิ์แสดงทับแอปอื่นไม่ได้ ----------
    private fun showPermHelp() {
        AlertDialog.Builder(this)
            .setTitle(S4.t(this, "perm_title"))
            .setMessage(S4.t(this, "perm_msg"))
            .setPositiveButton(S4.t(this, "btn_open_overlay")) { _, _ -> openOverlaySettings() }
            .setNeutralButton(S4.t(this, "btn_open_appinfo")) { _, _ -> openAppInfo() }
            .setNegativeButton(S.t(this, "btn_cancel"), null)
            .show()
    }

    private fun openOverlaySettings() {
        try {
            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
        } catch (e: Exception) {
            openAppInfo()
        }
    }

    private fun openAppInfo() {
        try {
            startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")))
        } catch (e: Exception) {
            Toast.makeText(this, e.message ?: "", Toast.LENGTH_SHORT).show()
        }
    }

    private fun buildUi() {
        projectionLauncher =
            registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
                val data = r.data
                if (r.resultCode == RESULT_OK && data != null) {
                    val tIdx = Prefs.getInt(this, "target", 0).coerceIn(0, targetCodes.size - 1)
                    val sIdx = Prefs.getInt(this, "script", 0).coerceIn(0, scriptVals.size - 1)
                    val i = Intent(this, OverlayService::class.java).apply {
                        putExtra(OverlayService.EXTRA_CODE, r.resultCode)
                        putExtra(OverlayService.EXTRA_DATA, data)
                        putExtra(OverlayService.EXTRA_TARGET, targetCodes[tIdx])
                        putExtra(OverlayService.EXTRA_SCRIPT, scriptVals[sIdx])
                    }
                    startForegroundService(i)
                    Toast.makeText(this, S.t(this, "started"), Toast.LENGTH_LONG).show()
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

        root.addView(TextView(this).apply { text = S.t(this@MainActivity, "app_title"); textSize = 26f })

        root.addView(label(S.t(this, "ui_lang")))
        root.addView(makeUiLangSpinner())

        root.addView(label(S.t(this, "target")))
        root.addView(makeSpinner(targetNames, "target"))

        root.addView(label(S.t(this, "source")))
        root.addView(makeSpinner(scriptKeys.map { S.t(this, it) }, "script"))

        root.addView(label(S.t(this, "theme")))
        root.addView(makeSpinner((0..4).map { S.t(this, "theme$it") }, "theme"))

        val unitSec = " " + S.t(this, "unit_sec")
        addSeek(root, S.t(this, "textmax"), 10, 40, "textMax", 20, " sp")
        addSeek(root, S.t(this, "opacity"), 40, 80, "opacity", 80, "%")
        addSeek(root, S.t(this, "seconds"), 2, 15, "seconds", 5, unitSec)

        root.addView(label(S.t(this, "preview")))
        preview = TextView(this).apply {
            text = S.t(this@MainActivity, "preview_text")
            setPadding(16, 12, 16, 12)
        }
        root.addView(preview)
        updatePreview()

        root.addView(Button(this).apply {
            text = S.t(this@MainActivity, "btn_start")
            setOnClickListener { try { start() } catch (t: Throwable) { showError(t) } }
        })
        root.addView(Button(this).apply {
            text = S.t(this@MainActivity, "btn_stop")
            setOnClickListener { stopService(Intent(this@MainActivity, OverlayService::class.java)) }
        })
        root.addView(Button(this).apply {
            text = S4.t(this@MainActivity, "btn_perm_help")
            setOnClickListener { showPermHelp() }
        })
        root.addView(Button(this).apply {
            text = S.t(this@MainActivity, "btn_models")
            setOnClickListener { showModelDialog() }
        })
        root.addView(Button(this).apply {
            text = S.t(this@MainActivity, "btn_history")
            setOnClickListener { startActivity(Intent(this@MainActivity, HistoryActivity::class.java)) }
        })
        root.addView(Button(this).apply {
            text = S2.t(this@MainActivity, "btn_cards")
            setOnClickListener { startActivity(Intent(this@MainActivity, CardsActivity::class.java)) }
        })
        root.addView(Button(this).apply {
            text = S3.t(this@MainActivity, "btn_speech")
            setOnClickListener { startActivity(Intent(this@MainActivity, SpeechActivity::class.java)) }
        })

        statusView = TextView(this).apply {
            textSize = 12f
            setPadding(0, pad / 2, 0, 0)
        }
        root.addView(statusView)

        root.addView(TextView(this).apply {
            text = S.t(this@MainActivity, "note")
            textSize = 12f
            setPadding(0, pad, 0, 0)
        })

        setContentView(ScrollView(this).apply { addView(root) })
    }

    private fun start() {
        if (!Settings.canDrawOverlays(this)) {
            showPermHelp()
            return
        }
        if (Build.VERSION.SDK_INT >= 33) notifLauncher?.launch(Manifest.permission.POST_NOTIFICATIONS)
        val mpm = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        projectionLauncher?.launch(mpm.createScreenCaptureIntent())
    }
}
