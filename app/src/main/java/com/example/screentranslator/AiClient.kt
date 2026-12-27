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

// ที่เก็บ API key (อยู่ในเครื่องนี้เท่านั้น)
object AiStore {
    private const val PREFS = "ai"

    fun key(c: Context): String =
        c.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString("key", "")?.trim() ?: ""

    fun setKey(c: Context, k: String) {
        c.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString("key", k.trim()).apply()
    }
}

class AiItem(val original: String, val translation: String)

// ส่งภาพให้ AI (Anthropic API) อ่านข้อความและแปล
object AiClient {
    // ลำดับตรงกับตัวเลือกในหน้าแรก: 0 เร็วและประหยัด, 1 แม่นกว่า
    val MODELS = listOf("claude-haiku-5-5", "claude-sonnet-5-5")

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

            val conn = URL("https://api.anthropic.com/v1/messages").openConnection() as HttpURLConnection
            conn.requestMethod = "POST"
            conn.connectTimeout = 15000
            conn.readTimeout = 60000
            conn.doOutput = true
            conn.setRequestProperty("content-type", "application/json")
            conn.setRequestProperty("x-api-key", key)
            conn.setRequestProperty("anthropic-version", "2023-06-01")
            conn.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }

            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val resp = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() } ?: ""
            conn.disconnect()
            if (code !in 200..299) {
                throw Exception("HTTP " + code + " " + errorText(resp))
            }

            val root = JSONObject(resp)
            val arr = root.optJSONArray("content") ?: JSONArray()
            val sb = StringBuilder()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                if (o.optString("type") == "text") sb.append(o.optString("text"))
            }
            parseItems(sb.toString())
        }

    private fun errorText(resp: String): String {
        return try {
            JSONObject(resp).getJSONObject("error").getString("message")
        } catch (e: Exception) {
            resp.take(160)
        }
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
