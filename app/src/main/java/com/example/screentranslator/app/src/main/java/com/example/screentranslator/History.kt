package com.example.screentranslator

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

class Entry(
    val text: String,
    var translated: String,
    val src: String,
    val target: String,
    var edited: Boolean,
    var ts: Long
) {
    override fun toString(): String =
        text + "\n→ " + translated + (if (edited) "  ✏️" else "")
}

object History {
    private const val PREFS = "history"
    private const val MAX = 1000
    private val map = LinkedHashMap<String, Entry>()
    private var loaded = false
    private var dirty = false

    private fun key(target: String, text: String) = "$target|$text"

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
                val e = Entry(
                    o.getString("t"), o.getString("r"), o.getString("s"), o.getString("g"),
                    o.optBoolean("e", false), o.optLong("ts", 0L)
                )
                map[key(e.target, e.text)] = e
            }
        } catch (e: Exception) {
            // ข้อมูลเสียก็เริ่มใหม่
        }
    }

    @Synchronized
    private fun save(c: Context) {
        try {
            val arr = JSONArray()
            for (e in map.values) {
                arr.put(
                    JSONObject()
                        .put("t", e.text)
                        .put("r", e.translated)
                        .put("s", e.src)
                        .put("g", e.target)
                        .put("e", e.edited)
                        .put("ts", e.ts)
                )
            }
            c.applicationContext
                .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit().putString("data", arr.toString()).apply()
            dirty = false
        } catch (e: Exception) {
            // ไม่เป็นไร
        }
    }

    @Synchronized
    fun get(c: Context, target: String, text: String): Entry? {
        ensure(c)
        return map[key(target, text)]
    }

    @Synchronized
    fun put(c: Context, target: String, text: String, translated: String, src: String) {
        ensure(c)
        val k = key(target, text)
        val old = map[k]
        if (old != null && old.edited) return
        map.remove(k)
        map[k] = Entry(text, translated, src, target, false, System.currentTimeMillis())
        while (map.size > MAX) {
            var victim: String? = null
            for ((kk, v) in map) {
                if (!v.edited) { victim = kk; break }
            }
            if (victim == null) break
            map.remove(victim)
        }
        dirty = true
    }

    @Synchronized
    fun flush(c: Context) {
        if (dirty) save(c)
    }

    @Synchronized
    fun all(c: Context): List<Entry> {
        ensure(c)
        return map.values.toList().reversed()
    }

    @Synchronized
    fun edit(c: Context, e: Entry, newText: String) {
        ensure(c)
        e.translated = newText
        e.edited = true
        e.ts = System.currentTimeMillis()
        save(c)
    }

    @Synchronized
    fun delete(c: Context, e: Entry) {
        ensure(c)
        map.remove(key(e.target, e.text))
        save(c)
    }

    @Synchronized
    fun clear(c: Context) {
        ensure(c)
        map.clear()
        save(c)
    }
}
