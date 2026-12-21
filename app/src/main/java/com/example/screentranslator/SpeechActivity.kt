package com.example.screentranslator

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.view.View
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.CheckBox
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.Translator
import com.google.mlkit.nl.translate.TranslatorOptions
import java.util.Locale

class SpeechActivity : ComponentActivity() {

    // รหัสภาษาสำหรับรู้จำเสียง เรียงตรงกับ Langs ใน Cards.kt
    private val speechTags = listOf(
        "th-TH", "en-US", "ja-JP", "ko-KR", "zh-CN", "fr-FR", "de-DE", "es-ES",
        "it-IT", "pt-BR", "ru-RU", "ar-SA", "hi-IN", "vi-VN", "id-ID", "tr-TR"
    )

    private var myIdx = 0
    private var otherIdx = 1
    private var statusView: TextView? = null
    private var logView: TextView? = null
    private var outer: ScrollView? = null
    private var meBtn: Button? = null
    private var otherBtn: Button? = null
    private var autoBox: CheckBox? = null
    private var recognizer: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var busy = false
    private var lastOut = ""
    private var lastTag = ""
    private var pendingFrom = -1
    private var pendingTo = -1
    private val translators = HashMap<String, Translator>()
    private val handler = Handler(Looper.getMainLooper())

    private val permLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
            val f = pendingFrom
            val t = pendingTo
            pendingFrom = -1
            pendingTo = -1
            if (ok && f >= 0) {
                listen(f, t)
            } else if (!ok) {
                toast(st("sp_perm_denied"))
            }
        }

    private fun st(key: String): String = S3.t(this, key)

    private fun stf(key: String, vararg a: Any): String = S3.f(this, key, *a)

    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_SHORT).show()

    private fun setStatus(s: String) {
        statusView?.text = s
    }

    private fun makeSpinner(sel: Int, onPick: (Int) -> Unit): Spinner {
        val sp = Spinner(this)
        sp.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, Langs.names)
        sp.setSelection(sel)
        sp.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(p: AdapterView<*>?, v: View?, pos: Int, id: Long) {
                onPick(pos)
            }

            override fun onNothingSelected(p: AdapterView<*>?) {}
        }
        return sp
    }

    private fun label(text: String): TextView {
        val tv = TextView(this)
        tv.text = text
        tv.textSize = 14f
        tv.setPadding(0, 24, 0, 4)
        return tv
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        myIdx = Prefs.getInt(this, "spMy", 0).coerceIn(0, Langs.names.size - 1)
        otherIdx = Prefs.getInt(this, "spOther", 1).coerceIn(0, Langs.names.size - 1)

        val d = resources.displayMetrics.density
        val pad = (16 * d).toInt()
        val root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        root.setPadding(pad, pad * 2, pad, pad)

        val title = TextView(this)
        title.text = st("sp_title")
        title.textSize = 24f
        root.addView(title)

        root.addView(label(st("sp_my_lang")))
        root.addView(makeSpinner(myIdx) { pos ->
            myIdx = pos
            Prefs.putInt(this, "spMy", pos)
            updateLabels()
        })

        root.addView(label(st("sp_other_lang")))
        root.addView(makeSpinner(otherIdx) { pos ->
            otherIdx = pos
            Prefs.putInt(this, "spOther", pos)
            updateLabels()
        })

        val box = CheckBox(this)
        box.text = st("sp_auto")
        box.isChecked = Prefs.getInt(this, "spAuto", 1) == 1
        box.setOnCheckedChangeListener { _, checked ->
            Prefs.putInt(this, "spAuto", if (checked) 1 else 0)
        }
        autoBox = box
        root.addView(box)

        val me = Button(this)
        me.textSize = 16f
        me.setOnClickListener { listen(myIdx, otherIdx) }
        meBtn = me
        root.addView(me)

        val other = Button(this)
        other.textSize = 16f
        other.setOnClickListener { listen(otherIdx, myIdx) }
        otherBtn = other
        root.addView(other)

        val status = TextView(this)
        status.textSize = 14f
        status.setPadding(0, 16, 0, 16)
        statusView = status
        root.addView(status)

        val log = TextView(this)
        log.textSize = 18f
        log.setTextIsSelectable(true)
        logView = log
        root.addView(log)

        val replay = Button(this)
        replay.text = st("sp_replay")
        replay.setOnClickListener {
            if (lastOut.isNotEmpty()) speak(lastOut, lastTag)
        }
        root.addView(replay)

        val clear = Button(this)
        clear.text = st("sp_clear")
        clear.setOnClickListener {
            logView?.text = ""
            lastOut = ""
        }
        root.addView(clear)

        val scroll = ScrollView(this)
        scroll.addView(root)
        outer = scroll
        setContentView(scroll)

        updateLabels()
        setStatus(st("sp_idle"))
        tts = TextToSpeech(this) { s -> ttsReady = (s == TextToSpeech.SUCCESS) }
    }

    private fun updateLabels() {
        meBtn?.text = stf("sp_me", Langs.names[myIdx], Langs.names[otherIdx])
        otherBtn?.text = stf("sp_other", Langs.names[otherIdx], Langs.names[myIdx])
    }

    private fun setButtons(enabled: Boolean) {
        meBtn?.isEnabled = enabled
        otherBtn?.isEnabled = enabled
    }

    private fun listen(fromIdx: Int, toIdx: Int) {
        if (busy) return
        if (fromIdx == toIdx) {
            toast(st("sp_same"))
            return
        }
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            toast(st("sp_unavailable"))
            setStatus(st("sp_unavailable"))
            return
        }
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO)
            != PackageManager.PERMISSION_GRANTED
        ) {
            pendingFrom = fromIdx
            pendingTo = toIdx
            permLauncher.launch(Manifest.permission.RECORD_AUDIO)
            return
        }

        busy = true
        setButtons(false)
        try { tts?.stop() } catch (e: Exception) { }
        setStatus(st("sp_listening"))

        val sr = SpeechRecognizer.createSpeechRecognizer(this)
        recognizer = sr
        sr.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {}
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {}
            override fun onEvent(eventType: Int, params: Bundle?) {}

            override fun onPartialResults(partialResults: Bundle?) {
                val t = partialResults
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                if (!t.isNullOrBlank()) setStatus("🎤 " + t)
            }

            override fun onError(error: Int) {
                val msg = when (error) {
                    SpeechRecognizer.ERROR_NO_MATCH,
                    SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> st("sp_no_speech")
                    SpeechRecognizer.ERROR_NETWORK,
                    SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> st("sp_network")
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> st("sp_perm_denied")
                    else -> stf("sp_error", error)
                }
                setStatus(msg)
                finishSession()
            }

            override fun onResults(results: Bundle?) {
                val text = results
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                if (text.isNullOrBlank()) {
                    setStatus(st("sp_no_speech"))
                    finishSession()
                    return
                }
                translateText(text, Langs.codes[fromIdx], Langs.codes[toIdx])
            }
        })

        val i = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE, speechTags[fromIdx])
        i.putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
        i.putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        i.putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, packageName)
        try {
            sr.startListening(i)
        } catch (e: Exception) {
            setStatus(stf("sp_error", -1))
            finishSession()
        }
    }

    private fun finishSession() {
        busy = false
        setButtons(true)
        val sr = recognizer
        recognizer = null
        if (sr != null) {
            handler.post {
                try { sr.destroy() } catch (e: Exception) { }
            }
        }
    }

    private fun translateText(text: String, from: String, to: String) {
        setStatus(st("sp_translating"))
        val key = "$from>$to"
        val tr = translators.getOrPut(key) {
            Translation.getClient(
                TranslatorOptions.Builder().setSourceLanguage(from).setTargetLanguage(to).build()
            )
        }
        tr.downloadModelIfNeeded(DownloadConditions.Builder().build())
            .addOnSuccessListener {
                tr.translate(text)
                    .addOnSuccessListener { out ->
                        showResult(text, out, to)
                        setStatus(st("sp_idle"))
                        finishSession()
                    }
                    .addOnFailureListener { e ->
                        setStatus(stf("sp_trans_fail", e.message ?: ""))
                        finishSession()
                    }
            }
            .addOnFailureListener { e ->
                setStatus(stf("sp_model_fail", e.message ?: ""))
                finishSession()
            }
    }

    private fun showResult(src: String, out: String, toTag: String) {
        val lv = logView ?: return
        lv.append("🗣 " + src + "\n➡ " + out + "\n\n")
        lastOut = out
        lastTag = toTag
        outer?.post { outer?.fullScroll(View.FOCUS_DOWN) }
        if (autoBox?.isChecked == true) speak(out, toTag)
    }

    private fun speak(text: String, langTag: String) {
        val t = tts
        if (t == null || !ttsReady) {
            toast(S.t(this, "tts_notready"))
            return
        }
        val res = t.setLanguage(Locale.forLanguageTag(langTag))
        if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
            toast(S.t(this, "tts_nolang"))
            return
        }
        t.speak(text, TextToSpeech.QUEUE_FLUSH, null, "speech")
    }

    override fun onDestroy() {
        try { recognizer?.destroy() } catch (e: Exception) { }
        try { tts?.shutdown() } catch (e: Exception) { }
        for (t in translators.values) {
            try { t.close() } catch (e: Exception) { }
        }
        super.onDestroy()
    }
}
