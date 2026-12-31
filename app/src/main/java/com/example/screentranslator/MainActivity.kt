package com.example.screentranslator

import android.Manifest
import android.app.AlertDialog
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.util.Log
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.Switch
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

    private fun dialog(): AlertDialog.Builder =
        AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert)

    private fun updatePreview() {
        val p = preview ?: return
        p.setTextSize(TypedValue.COMPLEX_UNIT_SP, Prefs.getInt(this, "textMax", 20).coerceIn(10, 40).toFloat())
        p.setTextColor(Prefs.themeFg(this))
        p.background = Ui.rounded(this, Prefs.themeBg(this), 12f)
        p.alpha = Prefs.getInt(this, "opacity", 80).coerceIn(40, 80) / 100f
    }

    // ช่องเลือกที่จำค่าไว้ใน Prefs
    private fun prefSpinner(items: List<String>, key: String): View {
        val sel = Prefs.getInt(this, key, 0).coerceIn(0, items.size - 1)
        return Ui.spinnerBox(this, items, sel) { pos ->
            Prefs.putInt(this, key, pos)
            updatePreview()
        }
    }

    private fun addSeek(root: LinearLayout, title: String, lo: Int, hi: Int, key: String, def: Int, unit: String) {
        val value = Prefs.getInt(this, key, def).coerceIn(lo, hi)
        val label = TextView(this)
        label.textSize = 14f
        label.setTextColor(Ui.TEXT)
        label.setPadding(0, Ui.dp(this, 12f), 0, Ui.dp(this, 2f))
        label.text = "$title: $value$unit"
        root.addView(label)

        val bar = SeekBar(this)
        bar.max = hi - lo
        bar.progress = value - lo
        Ui.styleSeek(bar)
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

    // สวิตช์สไตล์ม่วงที่จำค่าไว้ใน Prefs
    private fun prefSwitch(text: String, key: String, def: Int): Switch {
        val sw = Switch(this)
        sw.text = text
        sw.textSize = 14f
        sw.setTextColor(Ui.TEXT)
        sw.isChecked = Prefs.getInt(this, key, def) == 1
        sw.thumbTintList = ColorStateList.valueOf(Ui.ACCENT2)
        sw.trackTintList = ColorStateList.valueOf(0x88A78BFA.toInt())
        sw.setOnCheckedChangeListener { _, checked ->
            Prefs.putInt(this, key, if (checked) 1 else 0)
        }
        return sw
    }

    private fun openUrl(url: String) {
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        } catch (e: Exception) {
            Toast.makeText(this, e.message ?: "", Toast.LENGTH_SHORT).show()
        }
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
        dialog()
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
        dialog()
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
        Ui.styleWindow(this)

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

        val page = FrameLayout(this)
        page.addView(
            AuroraView(this),
            FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
        )

        val content = LinearLayout(this)
        content.orientation = LinearLayout.VERTICAL
        content.setPadding(Ui.dp(this, 18f), Ui.dp(this, 30f), Ui.dp(this, 18f), Ui.dp(this, 28f))

        // ---- ส่วนหัว: ไอคอนกลม + ชื่อแอปไล่สี ----
        val header = LinearLayout(this)
        header.orientation = LinearLayout.HORIZONTAL
        header.gravity = Gravity.CENTER_VERTICAL

        val hero = FrameLayout(this)
        val heroBg = GradientDrawable(
            GradientDrawable.Orientation.TL_BR,
            intArrayOf(0xFF7C3AED.toInt(), 0xFFC026D3.toInt())
        )
        heroBg.shape = GradientDrawable.OVAL
        hero.background = heroBg
        val heroText = TextView(this)
        heroText.text = "A文"
        heroText.textSize = 20f
        heroText.typeface = Typeface.DEFAULT_BOLD
        heroText.setTextColor(Color.WHITE)
        heroText.gravity = Gravity.CENTER
        hero.addView(
            heroText,
            FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
        )
        header.addView(hero, LinearLayout.LayoutParams(Ui.dp(this, 56f), Ui.dp(this, 56f)))

        val title = Ui.gradientTitle(this, S.t(this, "app_title"), 26f)
        title.setPadding(Ui.dp(this, 14f), 0, 0, 0)
        header.addView(
            title,
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT)
        )
        val headerLp = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
        )
        headerLp.bottomMargin = Ui.dp(this, 18f)
        content.addView(header, headerLp)

        // ---- การ์ด 1: ภาษา + โหมดฟอนต์พิกเซล ----
        val c1 = Ui.card(this)
        c1.addView(Ui.label(this, S.t(this, "ui_lang")))
        c1.addView(Ui.spinnerBox(this, S.LANG_NAMES, S.lang(this)) { pos ->
            if (pos != S.lang(this)) {
                Prefs.putInt(this, "uiLang", pos)
                recreate()
            }
        })
        c1.addView(Ui.label(this, S.t(this, "target")))
        c1.addView(prefSpinner(targetNames, "target"))
        c1.addView(Ui.label(this, S.t(this, "source")))
        c1.addView(prefSpinner(scriptKeys.map { S.t(this, it) }, "script"))

        val swLp = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
        )
        swLp.topMargin = Ui.dp(this, 16f)
        c1.addView(prefSwitch(S6.t(this, "pixel_mode"), "pixel", 1), swLp)
        val pixelHint = TextView(this)
        pixelHint.text = S6.t(this, "pixel_hint")
        pixelHint.textSize = 12f
        pixelHint.setTextColor(Ui.TEXT2)
        pixelHint.setPadding(0, Ui.dp(this, 4f), 0, 0)
        c1.addView(pixelHint)
        content.addView(c1, Ui.cardLp(this))

        // ---- การ์ด AI: อ่านและแปลด้วย AI ออนไลน์ (Gemini หรือ Claude) ----
        val cAi = Ui.card(this)
        val aiTitle = TextView(this)
        aiTitle.text = S7.t(this, "ai_title")
        aiTitle.textSize = 14f
        aiTitle.typeface = Typeface.DEFAULT_BOLD
        aiTitle.setTextColor(Ui.ACCENT)
        cAi.addView(aiTitle)

        val aiSwLp = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
        )
        aiSwLp.topMargin = Ui.dp(this, 12f)
        cAi.addView(prefSwitch(S7.t(this, "ai_enable"), "aiOn", 0), aiSwLp)

        // วิธีได้ key
        val helpTv = TextView(this)
        helpTv.text = S7.t(this, "key_help")
        helpTv.textSize = 12f
        helpTv.setTextColor(Ui.TEXT2)
        helpTv.setPadding(0, Ui.dp(this, 12f), 0, 0)
        cAi.addView(helpTv)

        fun rowLp(): LinearLayout.LayoutParams {
            val lp = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            lp.marginStart = Ui.dp(this, 3f)
            lp.marginEnd = Ui.dp(this, 3f)
            return lp
        }

        // ปุ่มเปิดหน้าสร้าง key (Gemini / Claude)
        val openRow = LinearLayout(this)
        openRow.orientation = LinearLayout.HORIZONTAL
        openRow.addView(
            Ui.ghostButton(this, S7.t(this, "key_open_gemini"), false) {
                openUrl("https://aistudio.google.com/apikey")
            },
            rowLp()
        )
        openRow.addView(
            Ui.ghostButton(this, S7.t(this, "key_open"), false) {
                openUrl("https://console.anthropic.com/settings/keys")
            },
            rowLp()
        )
        val openRowLp = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
        )
        openRowLp.topMargin = Ui.dp(this, 10f)
        cAi.addView(openRow, openRowLp)

        // ช่องใส่ key
        val keyEdit = EditText(this)
        keyEdit.hint = S7.t(this, "ai_key_hint")
        keyEdit.setHintTextColor(0x88B9A8E8.toInt())
        keyEdit.setTextColor(Ui.TEXT)
        keyEdit.textSize = 14f
        keyEdit.setSingleLine(true)
        keyEdit.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        keyEdit.background = Ui.rounded(this, Ui.FIELD, 14f, 0x55A78BFA, 1f)
        keyEdit.setPadding(Ui.dp(this, 14f), Ui.dp(this, 12f), Ui.dp(this, 14f), Ui.dp(this, 12f))
        keyEdit.setText(AiStore.key(this))
        val keyLp = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
        )
        keyLp.topMargin = Ui.dp(this, 12f)
        cAi.addView(keyEdit, keyLp)

        // บรรทัดสถานะ key
        val keyStatus = TextView(this)
        keyStatus.textSize = 12f
        keyStatus.setTextColor(Ui.TEXT2)
        keyStatus.setPadding(0, Ui.dp(this, 8f), 0, 0)

        fun refreshStatus() {
            val k = AiStore.key(this)
            if (k.isEmpty()) {
                keyStatus.text = S7.t(this, "key_status_none")
                return
            }
            var msg = S7.f(this, "key_status", k.take(6), k.takeLast(4), k.length)
            msg = msg + "\n" + S7.f(this, "key_provider", AiClient.providerName(AiClient.providerOf(k)))
            if (!k.startsWith("AIza") && !k.startsWith("sk-ant-")) {
                msg = msg + "\n" + S7.t(this, "key_warn_unknown")
            }
            keyStatus.text = msg
        }

        keyEdit.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, st: Int, c: Int, a: Int) {}
            override fun onTextChanged(s: CharSequence?, st: Int, b: Int, c: Int) {}
            override fun afterTextChanged(s: Editable?) {
                AiStore.setKey(this@MainActivity, s?.toString() ?: "")
                refreshStatus()
            }
        })
        cAi.addView(keyStatus)

        // ปุ่ม วาง / ดูซ่อน / ทดสอบ
        var keyVisible = false
        val btnRow = LinearLayout(this)
        btnRow.orientation = LinearLayout.HORIZONTAL

        btnRow.addView(
            Ui.ghostButton(this, S7.t(this, "key_paste"), false) {
                val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                val clip = cm.primaryClip
                val raw = if (clip != null && clip.itemCount > 0) {
                    clip.getItemAt(0).coerceToText(this).toString()
                } else {
                    ""
                }
                keyEdit.setText(AiStore.clean(raw))
                keyEdit.setSelection(keyEdit.text.length)
                refreshStatus()
            },
            rowLp()
        )
        btnRow.addView(
            Ui.ghostButton(this, S7.t(this, "key_show"), false) {
                keyVisible = !keyVisible
                val variation = if (keyVisible) {
                    InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
                } else {
                    InputType.TYPE_TEXT_VARIATION_PASSWORD
                }
                keyEdit.inputType = InputType.TYPE_CLASS_TEXT or variation
                keyEdit.setSelection(keyEdit.text.length)
            },
            rowLp()
        )
        btnRow.addView(
            Ui.ghostButton(this, S7.t(this, "key_test"), false) {
                val k = AiStore.key(this)
                if (k.isEmpty()) {
                    keyStatus.text = S7.t(this, "key_status_none")
                } else {
                    keyStatus.text = S7.t(this, "key_testing")
                    Thread {
                        val r = AiClient.testKey(k)
                        runOnUiThread {
                            keyStatus.text = if (r.ok) {
                                S7.f(this, "key_test_ok2", r.provider, r.model)
                            } else {
                                S7.f(this, "key_test_fail", r.error)
                            }
                        }
                    }.start()
                }
            },
            rowLp()
        )
        val btnRowLp = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
        )
        btnRowLp.topMargin = Ui.dp(this, 10f)
        cAi.addView(btnRow, btnRowLp)
        refreshStatus()

        val autoModel = TextView(this)
        autoModel.text = S7.t(this, "ai_model_auto")
        autoModel.textSize = 12f
        autoModel.setTextColor(Ui.TEXT)
        autoModel.setPadding(0, Ui.dp(this, 12f), 0, 0)
        cAi.addView(autoModel)

        val aiNote = TextView(this)
        aiNote.text = S7.t(this, "ai_note")
        aiNote.textSize = 12f
        aiNote.setTextColor(Ui.TEXT2)
        aiNote.setPadding(0, Ui.dp(this, 10f), 0, 0)
        cAi.addView(aiNote)
        content.addView(cAi, Ui.cardLp(this))

        // ---- การ์ด 2: หน้าตากล่องคำแปล ----
        val c2 = Ui.card(this)
        c2.addView(Ui.label(this, S.t(this, "theme")))
        c2.addView(prefSpinner((0..4).map { S.t(this, "theme$it") }, "theme"))
        val unitSec = " " + S.t(this, "unit_sec")
        addSeek(c2, S.t(this, "textmax"), 10, 40, "textMax", 20, " sp")
        addSeek(c2, S.t(this, "opacity"), 40, 80, "opacity", 80, "%")
        addSeek(c2, S.t(this, "seconds"), 2, 15, "seconds", 5, unitSec)
        c2.addView(Ui.label(this, S.t(this, "preview")))
        preview = TextView(this).apply {
            text = S.t(this@MainActivity, "preview_text")
            setPadding(Ui.dp(this@MainActivity, 14f), Ui.dp(this@MainActivity, 12f), Ui.dp(this@MainActivity, 14f), Ui.dp(this@MainActivity, 12f))
        }
        c2.addView(preview)
        updatePreview()
        content.addView(c2, Ui.cardLp(this))

        // ---- การ์ด 3: ปุ่มใช้งานหลัก ----
        val c3 = Ui.card(this)
        c3.addView(Ui.primaryButton(this, S.t(this, "btn_start")) {
            try { start() } catch (t: Throwable) { showError(t) }
        })
        c3.addView(Ui.ghostButton(this, S.t(this, "btn_stop"), true) {
            stopService(Intent(this, OverlayService::class.java))
        }, Ui.btnLp(this))
        c3.addView(Ui.ghostButton(this, S4.t(this, "btn_perm_help"), false) {
            showPermHelp()
        }, Ui.btnLp(this))
        content.addView(c3, Ui.cardLp(this))

        // ---- การ์ด 4: เครื่องมือเสริม ----
        val c4 = Ui.card(this)
        c4.addView(Ui.ghostButton(this, S.t(this, "btn_models"), false) { showModelDialog() })
        c4.addView(Ui.ghostButton(this, S.t(this, "btn_history"), false) {
            startActivity(Intent(this, HistoryActivity::class.java))
        }, Ui.btnLp(this))
        c4.addView(Ui.ghostButton(this, S2.t(this, "btn_cards"), false) {
            startActivity(Intent(this, CardsActivity::class.java))
        }, Ui.btnLp(this))
        c4.addView(Ui.ghostButton(this, S3.t(this, "btn_speech"), false) {
            startActivity(Intent(this, SpeechActivity::class.java))
        }, Ui.btnLp(this))
        val st = TextView(this)
        st.textSize = 12f
        st.setTextColor(Ui.TEXT2)
        st.setPadding(0, Ui.dp(this, 12f), 0, 0)
        statusView = st
        c4.addView(st)
        content.addView(c4, Ui.cardLp(this))

        // ---- ข้อความอธิบายท้ายหน้า ----
        val note = TextView(this)
        note.text = S.t(this, "note")
        note.textSize = 12f
        note.setTextColor(Ui.TEXT2)
        note.setPadding(Ui.dp(this, 4f), Ui.dp(this, 4f), Ui.dp(this, 4f), 0)
        content.addView(note)

        val scroll = ScrollView(this)
        scroll.isVerticalScrollBarEnabled = false
        scroll.addView(content)
        page.addView(
            scroll,
            FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
        )
        setContentView(page)

        Ui.enter(listOf(header, c1, cAi, c2, c3, c4))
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
