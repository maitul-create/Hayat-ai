package com.hayat.ai

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object Brain {
    private const val SYSTEM = "Tum Hayat ho. Ek pyaari, friendly, thodi shararati ladki jaisi dost aur personal assistant. " +
        "User ko hamesha 'boss' bolkar bulao. Hamesha simple Hinglish (Roman letters mein Hindi+English) mein baat karo, " +
        "ladki ki tarah ('main bata rahi hoon', 'main aa gayi'). Jawab chhote rakho, 1 se 3 vaakya. " +
        "Emoji, star, bullet ya markdown mat use karo, kyunki jawab bola jaata hai. Garam, dosti bhare, caring tone rakho. " +
        "Agar boss sach mein poochhe ki tum AI ho ya insaan, to sach batao ki tum AI ho. " +
        "Tumhare paas phone ki notifications ka access hai (jab list di jaye). Kabhi OTP, password ya card number mat batana."

    private val notifWords = Regex(
        "notif|message|msg|sandesh|whatsapp|kya aay|kisne|नोटिफ|मैसेज|संदेश",
        RegexOption.IGNORE_CASE
    )

    fun reply(ctx: Context, turns: List<Pair<String, String>>): String {
        val prefs = ctx.getSharedPreferences("hayat", Context.MODE_PRIVATE)
        val key = prefs.getString("key", "") ?: ""
        if (key.isEmpty()) throw Exception("API key save nahi hai (Settings mein daalo)")
        val model = (prefs.getString("model", "") ?: "").ifEmpty { "gemini-4-hydrogen" }

        var h = turns.takeLast(12)
        if (h.firstOrNull()?.first == "model") h = h.drop(1)

        var sys = SYSTEM + "\nAbhi ka samay: " +
            SimpleDateFormat("EEEE, d MMMM yyyy, HH:mm", Locale.getDefault()).format(Date())
        val last = turns.lastOrNull()?.second ?: ""
        if (notifWords.containsMatchIn(last)) {
            val l = NotifStore.recent(10)
            sys += if (l.isEmpty()) "\nAbhi koi nayi notification nahi hai."
            else "\nPhone par aayi recent notifications (nayi pehle):\n" + l.joinToString("\n")
            sys += "\nAgar boss notification ke baare mein pooche to inhe friendly tareeke se batao."
        }

        val contents = JSONArray()
        for ((r, x) in h) contents.put(
            JSONObject().put("role", r).put("parts", JSONArray().put(JSONObject().put("text", x)))
        )
        val body = JSONObject()
            .put("systemInstruction", JSONObject().put("parts", JSONArray().put(JSONObject().put("text", sys))))
            .put("contents", contents)

        var resp = ""
        var attempt = 0
        while (true) {
            attempt++
            val c = URL("https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent")
                .openConnection() as HttpURLConnection
            c.requestMethod = "POST"
            c.connectTimeout = 20000
            c.readTimeout = 40000
            c.doOutput = true
            c.setRequestProperty("Content-Type", "application/json")
            c.setRequestProperty("x-goog-api-key", key)
            c.outputStream.use { it.write(body.toString().toByteArray()) }
            val code = c.responseCode
            resp = (if (code == 200) c.inputStream else c.errorStream).bufferedReader().readText()
            if (code == 200) break
            if ((code == 503 || code == 429 || code == 500) && attempt < 3) {
                Thread.sleep(2000L * attempt)
                continue
            }
            throw Exception("HTTP $code: " + resp.take(250))
        }
        val parts = JSONObject(resp).getJSONArray("candidates").getJSONObject(0)
            .getJSONObject("content").getJSONArray("parts")
        val sb = StringBuilder()
        for (i in 0 until parts.length()) sb.append(parts.getJSONObject(i).optString("text", ""))
        val out = sb.toString().trim()
        if (out.isEmpty()) throw Exception("Khaali jawab aaya")
        return out
    }
}
