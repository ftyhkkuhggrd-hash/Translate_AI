package com.example.screentranslator

import android.content.Context
import com.google.mlkit.nl.translate.TranslateLanguage
import org.json.JSONArray
import org.json.JSONObject

// รายชื่อภาษาปลายทาง (ลำดับต้องตรงกับในหน้าแรกของแอป)
object Langs {
    val names = listOf(
        "ไทย", "English", "日本語", "한국어", "中文", "Français", "Deutsch", "Español",
        "Italiano", "Português", "Русский", "العربية", "हिन्दी", "Tiếng Việt", "Bahasa Indonesia", "Türkçe"
    )
    val codes = listOf(
        TranslateLanguage.THAI, TranslateLanguage.ENGLISH, TranslateLanguage.JAPANESE,
        TranslateLanguage.KOREAN, TranslateLanguage.CHINESE, TranslateLanguage.FRENCH,
        TranslateLanguage.GERMAN, TranslateLanguage.SPANISH, TranslateLanguage.ITALIAN,
        TranslateLanguage.PORTUGUESE, TranslateLanguage.RUSSIAN, TranslateLanguage.ARABIC,
        TranslateLanguage.HINDI, TranslateLanguage.VIETNAMESE, TranslateLanguage.INDONESIAN,
        TranslateLanguage.TURKISH
    )
}

class Card(
    val text: String,
    val translated: String,
    val src: String,
    val target: String,
    var known: Boolean,
    val ts: Long
)

object Cards {
    private const val PREFS = "cards"
    private val list = ArrayList<Card>()
    private var loaded = false

    @Synchronized
    private fun ensure(c: Context) {
        if (loaded) return
        loaded = true
        try {
            val s = c.applicationContext
                .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .getString("data", null) ?: return
            val arr = JSONArray(s)
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                list.add(
                    Card(
                        o.getString("t"), o.getString("r"), o.getString("s"), o.getString("g"),
                        o.optBoolean("k", false), o.optLong("ts", 0L)
                    )
                )
            }
        } catch (e: Exception) {
            // ข้อมูลเสียก็เริ่มใหม่
        }
    }

    @Synchronized
    private fun save(c: Context) {
        try {
            val arr = JSONArray()
            for (x in list) {
                arr.put(
                    JSONObject()
                        .put("t", x.text)
                        .put("r", x.translated)
                        .put("s", x.src)
                        .put("g", x.target)
                        .put("k", x.known)
                        .put("ts", x.ts)
                )
            }
            c.applicationContext
                .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit().putString("data", arr.toString()).apply()
        } catch (e: Exception) {
            // ไม่เป็นไร
        }
    }

    @Synchronized
    fun add(c: Context, text: String, translated: String, src: String, target: String) {
        ensure(c)
        list.removeAll { it.text == text && it.target == target }
        list.add(Card(text, translated, src, target, false, System.currentTimeMillis()))
        save(c)
    }

    @Synchronized
    fun all(c: Context): List<Card> {
        ensure(c)
        return list.toList().reversed()
    }

    @Synchronized
    fun setKnown(c: Context, card: Card, known: Boolean) {
        ensure(c)
        card.known = known
        save(c)
    }

    @Synchronized
    fun delete(c: Context, card: Card) {
        ensure(c)
        list.remove(card)
        save(c)
    }
}
