package com.example.screentranslator

import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.ComponentActivity
import java.util.Locale

class CardsActivity : ComponentActivity() {

    private var deck: List<Card> = emptyList()
    private var index = 0
    private var showBack = false
    private var showAll = false
    private var counter: TextView? = null
    private var hint: TextView? = null
    private var cardView: TextView? = null
    private var badge: TextView? = null
    private var toggleBtn: Button? = null
    private var tts: TextToSpeech? = null
    private var ttsReady = false

    private fun makeButton(label: String, onClick: () -> Unit): Button {
        val b = Button(this)
        b.text = label
        b.setOnClickListener { onClick() }
        return b
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val d = resources.displayMetrics.density
        val pad = (16 * d).toInt()
        val root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        root.setPadding(pad, pad * 2, pad, pad)

        val title = TextView(this)
        title.text = S2.t(this, "cards_title")
        title.textSize = 24f
        root.addView(title)

        val cnt = TextView(this)
        cnt.textSize = 12f
        cnt.setPadding(0, 8, 0, 4)
        counter = cnt
        root.addView(cnt)

        val h = TextView(this)
        h.textSize = 12f
        h.alpha = 0.7f
        hint = h
        root.addView(h)

        val card = TextView(this)
        card.textSize = 26f
        card.gravity = Gravity.CENTER
        card.setTextColor(Color.parseColor("#202030"))
        card.setPadding(pad * 2, pad * 3, pad * 2, pad * 3)
        card.minHeight = (220 * d).toInt()
        val bg = GradientDrawable()
        bg.cornerRadius = 20 * d
        bg.setColor(Color.parseColor("#E9EBFF"))
        card.background = bg
        card.setOnClickListener {
            showBack = !showBack
            render()
        }
        cardView = card
        val cardLp = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
        )
        cardLp.topMargin = pad / 2
        cardLp.bottomMargin = pad / 2
        root.addView(card, cardLp)

        val bd = TextView(this)
        bd.textSize = 14f
        bd.gravity = Gravity.CENTER
        badge = bd
        root.addView(bd)

        root.addView(makeButton(S2.t(this, "btn_listen")) { speakCurrent() })

        val row = LinearLayout(this)
        row.orientation = LinearLayout.HORIZONTAL
        row.addView(
            makeButton(S2.t(this, "btn_notyet")) { next() },
            LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        )
        row.addView(
            makeButton(S2.t(this, "btn_known")) { markKnown() },
            LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        )
        root.addView(row)

        root.addView(makeButton(S2.t(this, "btn_remove")) { removeCurrent() })

        val tg = makeButton("") {
            showAll = !showAll
            index = 0
            refresh()
        }
        toggleBtn = tg
        root.addView(tg)

        val scroll = ScrollView(this)
        scroll.addView(root)
        setContentView(scroll)

        tts = TextToSpeech(this) { st -> ttsReady = (st == TextToSpeech.SUCCESS) }
        refresh()
    }

    private fun current(): Card? = deck.getOrNull(index)

    private fun refresh() {
        val all = Cards.all(this)
        deck = if (showAll) all else all.filter { !it.known }
        if (index >= deck.size) index = 0
        showBack = false
        toggleBtn?.text = S2.t(this, if (showAll) "btn_show_todo" else "btn_show_all")
        render()
    }

    private fun render() {
        val tv = cardView ?: return
        val c = current()
        if (c == null) {
            tv.text = S2.t(this, "cards_empty")
            hint?.text = ""
            counter?.text = ""
            badge?.text = ""
            return
        }
        tv.text = if (showBack) c.translated else c.text
        hint?.text = S2.t(this, if (showBack) "card_back_hint" else "card_front_hint")
        counter?.text = S2.f(this, "card_counter", index + 1, deck.size)
        badge?.text = if (c.known) S2.t(this, "known_badge") else ""
    }

    private fun next() {
        if (deck.isNotEmpty()) index = (index + 1) % deck.size
        showBack = false
        render()
    }

    private fun markKnown() {
        val c = current() ?: return
        Cards.setKnown(this, c, true)
        if (showAll) next() else refresh()
    }

    private fun removeCurrent() {
        val c = current() ?: return
        Cards.delete(this, c)
        refresh()
    }

    private fun speakCurrent() {
        val c = current() ?: return
        val text = if (showBack) c.translated else c.text
        val lang = if (showBack) c.target else c.src
        val t = tts
        if (t == null || !ttsReady) {
            Toast.makeText(this, S.t(this, "tts_notready"), Toast.LENGTH_SHORT).show()
            return
        }
        val res = t.setLanguage(Locale.forLanguageTag(lang))
        if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
            Toast.makeText(this, S.t(this, "tts_nolang"), Toast.LENGTH_SHORT).show()
            return
        }
        t.speak(text, TextToSpeech.QUEUE_FLUSH, null, "card")
    }

    override fun onDestroy() {
        try { tts?.shutdown() } catch (e: Exception) { }
        super.onDestroy()
    }
}
