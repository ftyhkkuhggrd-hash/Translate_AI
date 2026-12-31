package com.example.screentranslator

import android.content.Context
import android.graphics.Bitmap
import android.util.Base64
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

// ที่เก็บ API key (อยู่ในเครื่องนี้เท่านั้น) พร้อมล้างอักขระที่ทำให้ key พัง
object AiStore {
    private const val PREFS = "ai"

    // ตัดช่องว่าง ขึ้นบรรทัดใหม่ อักขระล่องหน และเครื่องหมายคำพูดออก
    fun clean(raw: String): String {
        val sb = StringBuilder()
        for (ch in raw) {
            val c = ch.code
            if (ch.isWhitespace()) continue
            if (c in 0x200B..0x200F || c == 0xFEFF || c == 0x2060) continue
            if (ch == '"' || ch == '\'' || ch == '“' || ch == '”' || ch == '‘' || ch == '’') continue
            sb.append(ch)
        }
        return sb.toString()
    }

    fun key(c: Context): String =
        clean(
            c.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .getString("key", "") ?: ""
        )

    fun setKey(c: Context, k: String) {
        c.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString("key", clean(k)).apply()
    }
}

class AiItem(val original: String, val translation: String)

class AiTest(val ok: Boolean, val provider: String, val model: String, val error: String)

// ส่งภาพให้ AI อ่านข้อความและแปล รองรับ Gemini (Google) และ Claude (Anthropic)
// ดูผู้ให้บริการจากตัวอักษรหน้า key และเลือกโมเดลให้อัตโนมัติ
object AiClient {
    // เก็บไว้เพื่อให้โค้ดส่วนอื่นยังคอมไพล์ได้ (ตอนนี้ไม่ได้ใช้เลือกโมเดลแล้ว)
    val MODELS = listOf("claude-haiku-5-5", "claude-sonnet-5-5")

    private val modelCache = HashMap<String, String>()

    fun providerOf(key: String): String = if (key.startsWith("AIza")) "gemini" else "anthropic"

    fun providerName(p: String): String = if (p == "gemini") "Google Gemini" else "Anthropic Claude"

    fun englishName(code: String): String = when (code) {
        "th" -> "Thai"
        "en" -> "English"
        "ja" -> "Japanese"
        "ko" -> "Korean"
        "zh" -> "Simplified Chinese"
        "fr" -> "French"
        "de" -> "German"
        "es" -> "Spanish"
        "it" -> "Italian"
        "pt" -> "Portuguese"
        "ru" -> "Russian"
        "ar" -> "Arabic"
        "hi" -> "Hindi"
        "vi" -> "Vietnamese"
        "id" -> "Indonesian"
        "tr" -> "Turkish"
        else -> code
    }

    // ---------- ส่งคำขอ HTTP (แบบรอผล ต้องเรียกจากเธรดเบื้องหลัง) ----------
    private fun http(method: String, url: String, headers: Map<String, String>, body: String?): String {
        val conn = URL(url).openConnection() as HttpURLConnection
        try {
            conn.requestMethod = method
            conn.connectTimeout = 15000
            conn.readTimeout = 60000
            for ((k, v) in headers) conn.setRequestProperty(k, v)
            if (body != null) {
                conn.doOutput = true
                conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val resp = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() } ?: ""
            if (code !in 200..299) {
                throw Exception("HTTP " + code + " " + errorText(resp))
            }
            return resp
        } finally {
            conn.disconnect()
        }
    }

    private fun errorText(resp: String): String {
        return try {
            JSONObject(resp).getJSONObject("error").getString("message")
        } catch (e: Exception) {
            resp.take(160)
        }
    }

    // ---------- เลือกโมเดลอัตโนมัติ ----------
    private fun resolveModel(provider: String, key: String): String {
        synchronized(modelCache) {
            val c = modelCache[provider]
            if (c != null) return c
        }
        val chosen = if (provider == "gemini") pickGemini(key) else pickClaude(key)
        synchronized(modelCache) { modelCache[provider] = chosen }
        return chosen
    }

    // Gemini: เอารุ่น Flash ที่เสถียรและเลขรุ่นสูงสุดที่รองรับ generateContent
    private fun pickGemini(key: String): String {
        val resp = http(
            "GET",
            "https://generativelanguage.googleapis.com/v1beta/models?pageSize=200",
            mapOf("x-goog-api-key" to key),
            null
        )
        val arr = JSONObject(resp).optJSONArray("models") ?: JSONArray()
        val verRegex = Regex("gemini-(\\d+(?:\\.\\d+)?)")
        var best = ""
        var bestScore = -1.0
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val name = o.optString("name").removePrefix("models/")
            val low = name.lowercase()
            if (!low.startsWith("gemini-") || !low.contains("flash")) continue
            if (low.contains("lite") || low.contains("image") || low.contains("tts") ||
                low.contains("live") || low.contains("audio") || low.contains("thinking") ||
                low.contains("exp") || low.contains("embedding")
            ) continue
            val methods = o.optJSONArray("supportedGenerationMethods")
            var ok = false
            if (methods != null) {
                for (j in 0 until methods.length()) {
                    if (methods.optString(j) == "generateContent") ok = true
                }
            }
            if (!ok) continue
            val ver = verRegex.find(low)?.groupValues?.get(1)?.toDoubleOrNull() ?: 0.0
            val stable = !(low.contains("preview") || low.contains("latest"))
            val score = (if (stable) 1000.0 else 0.0) + ver * 10.0
            if (score > bestScore) {
                bestScore = score
                best = name
            }
        }
        return if (best.isEmpty()) "gemini-2.5-flash" else best
    }

    // Claude: เอารุ่น Haiku ล่าสุด (ไม่มีก็ใช้ Sonnet ล่าสุด)
    private fun pickClaude(key: String): String {
        val resp = http(
            "GET",
            "https://api.anthropic.com/v1/models?limit=100",
            mapOf("x-api-key" to key, "anthropic-version" to "2023-06-01"),
            null
        )
        val arr = JSONObject(resp).optJSONArray("data") ?: JSONArray()
        var bestHaiku = ""
        var bestHaikuAt = ""
        var bestSonnet = ""
        var bestSonnetAt = ""
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val id = o.optString("id")
            val at = o.optString("created_at")
            val low = id.lowercase()
            if (low.contains("haiku") && at >= bestHaikuAt) {
                bestHaiku = id
                bestHaikuAt = at
            }
            if (low.contains("sonnet") && at >= bestSonnetAt) {
                bestSonnet = id
                bestSonnetAt = at
            }
        }
        return when {
            bestHaiku.isNotEmpty() -> bestHaiku
            bestSonnet.isNotEmpty() -> bestSonnet
            else -> MODELS[0]
        }
    }

    // ทดสอบ key: ตรวจว่าใช้ได้ไหมและโมเดลที่เลือกให้คืออะไร (เรียกจากเธรดเบื้องหลัง)
    fun testKey(key: String): AiTest {
        val p = providerOf(key)
        return try {
            synchronized(modelCache) { modelCache.remove(p) }
            val m = resolveModel(p, key)
            AiTest(true, providerName(p), m, "")
        } catch (e: Exception) {
            AiTest(false, providerName(p), "", e.message ?: "error")
        }
    }

    // ---------- เรียก Claude ----------
    private fun callClaude(b64: String, prompt: String, key: String): String {
        for (attempt in 0..1) {
            val model = resolveModel("anthropic", key)
            val image = JSONObject()
                .put("type", "image")
                .put(
                    "source",
                    JSONObject()
                        .put("type", "base64")
                        .put("media_type", "image/jpeg")
                        .put("data", b64)
                )
            val textPart = JSONObject().put("type", "text").put("text", prompt)
            val content = JSONArray().put(image).put(textPart)
            val message = JSONObject().put("role", "user").put("content", content)
            val body = JSONObject()
                .put("model", model)
                .put("max_tokens", 1500)
                .put("messages", JSONArray().put(message))
            try {
                val resp = http(
                    "POST",
                    "https://api.anthropic.com/v1/messages",
                    mapOf(
                        "content-type" to "application/json",
                        "x-api-key" to key,
                        "anthropic-version" to "2023-06-01"
                    ),
                    body.toString()
                )
                val arr = JSONObject(resp).optJSONArray("content") ?: JSONArray()
                val sb = StringBuilder()
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    if (o.optString("type") == "text") sb.append(o.optString("text"))
                }
                return sb.toString()
            } catch (e: Exception) {
                val msg = e.message ?: ""
                if (attempt == 0 && msg.startsWith("HTTP 404")) {
                    synchronized(modelCache) { modelCache.remove("anthropic") }
                    continue
                }
                throw e
            }
        }
        throw Exception("no response")
    }

    // ---------- เรียก Gemini ----------
    private fun callGemini(b64: String, prompt: String, key: String): String {
        for (attempt in 0..1) {
            val model = resolveModel("gemini", key)
            val parts = JSONArray()
            parts.put(
                JSONObject().put(
                    "inline_data",
                    JSONObject().put("mime_type", "image/jpeg").put("data", b64)
                )
            )
            parts.put(JSONObject().put("text", prompt))
            val gen = JSONObject()
                .put("temperature", 0.2)
                .put("maxOutputTokens", 4096)
                .put("responseMimeType", "application/json")
            // รุ่น 2.5 ปิดการคิดนาน ๆ เพื่อให้ตอบเร็ว
            if (model.contains("2.5")) {
                gen.put("thinkingConfig", JSONObject().put("thinkingBudget", 0))
            }
            val body = JSONObject()
                .put("contents", JSONArray().put(JSONObject().put("role", "user").put("parts", parts)))
                .put("generationConfig", gen)
            try {
                val resp = http(
                    "POST",
                    "https://generativelanguage.googleapis.com/v1beta/models/" + model + ":generateContent",
                    mapOf("content-type" to "application/json", "x-goog-api-key" to key),
                    body.toString()
                )
                val root = JSONObject(resp)
                val sb = StringBuilder()
                val cands = root.optJSONArray("candidates")
                if (cands != null && cands.length() > 0) {
                    val ps = cands.getJSONObject(0).optJSONObject("content")?.optJSONArray("parts")
                    if (ps != null) {
                        for (i in 0 until ps.length()) {
                            sb.append(ps.getJSONObject(i).optString("text"))
                        }
                    }
                }
                if (sb.isEmpty()) {
                    val br = root.optJSONObject("promptFeedback")?.optString("blockReason") ?: ""
                    throw Exception(if (br.isNotEmpty()) "blocked: $br" else "empty response")
                }
                return sb.toString()
            } catch (e: Exception) {
                val msg = e.message ?: ""
                if (attempt == 0 && msg.startsWith("HTTP 404")) {
                    synchronized(modelCache) { modelCache.remove("gemini") }
                    continue
                }
                throw e
            }
        }
        throw Exception("no response")
    }

    // พารามิเตอร์ model ไม่ได้ใช้แล้ว (แอปเลือกให้เอง) เก็บไว้เพื่อให้โค้ดเดิมเรียกได้
    suspend fun readAndTranslate(src: Bitmap, targetCode: String, model: String, key: String): List<AiItem> =
        withContext(Dispatchers.IO) {
            // ปรับขนาดภาพ: ใหญ่เกินย่อลง เล็กมากขยายแบบคมชัดให้เห็นตัวอักษรพิกเซลชัดขึ้น
            var b = src
            val big = maxOf(src.width, src.height)
            if (big > 1600) {
                val f = 1600f / big
                b = Bitmap.createScaledBitmap(
                    src,
                    (src.width * f).toInt().coerceAtLeast(1),
                    (src.height * f).toInt().coerceAtLeast(1),
                    true
                )
            } else if (big < 500) {
                val f = (800f / big).coerceAtMost(4f)
                b = Bitmap.createScaledBitmap(
                    src,
                    (src.width * f).toInt().coerceAtLeast(1),
                    (src.height * f).toInt().coerceAtLeast(1),
                    false
                )
            }
            val bos = ByteArrayOutputStream()
            b.compress(Bitmap.CompressFormat.JPEG, 88, bos)
            val b64 = Base64.encodeToString(bos.toByteArray(), Base64.NO_WRAP)

            val target = englishName(targetCode)
            val prompt = "You are the text reader and translator inside a game screen-translation overlay app. " +
                "The image is a screenshot (or a crop) from a video game, possibly Minecraft with its pixel font. " +
                "Read ALL visible text in reading order (top to bottom, left to right): chat messages, item names, " +
                "tooltips, menu labels, signs, dialogue lines and quiz questions or answer choices. " +
                "Ignore pure numbers, icons and decorative symbols. " +
                "Translate each text into $target naturally. For game terms use the commonly used translation " +
                "in that language, and keep player names unchanged. " +
                "Reply with ONLY a JSON array and no markdown, in this exact form: " +
                "[{\"original\":\"...\",\"translation\":\"...\"}]. " +
                "If there is no readable text, reply []."

            val text = if (providerOf(key) == "gemini") {
                callGemini(b64, prompt, key)
            } else {
                callClaude(b64, prompt, key)
            }
            parseItems(text)
        }

    private fun parseItems(raw: String): List<AiItem> {
        val out = ArrayList<AiItem>()
        val s = raw.indexOf('[')
        val e = raw.lastIndexOf(']')
        if (s >= 0 && e > s) {
            try {
                val arr = JSONArray(raw.substring(s, e + 1))
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val t = o.optString("translation", "").trim()
                    if (t.isEmpty()) continue
                    out.add(AiItem(o.optString("original", "").trim(), t))
                }
                return out
            } catch (ex: Exception) {
                // ถ้าแปลง JSON ไม่ได้ ใช้ข้อความดิบแทน
            }
        }
        val plain = raw.trim()
        if (plain.isNotEmpty() && plain != "[]") out.add(AiItem("", plain))
        return out
    }
}
