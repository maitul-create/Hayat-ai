package com.hayat.ai

import android.content.Context
import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object Mem {
    fun list(ctx: Context): List<String> =
        (ctx.getSharedPreferences("hayat", Context.MODE_PRIVATE).getString("memory", "") ?: "")
            .split("\n").map { it.trim() }.filter { it.isNotEmpty() }

    fun add(ctx: Context, s: String) {
        val p = ctx.getSharedPreferences("hayat", Context.MODE_PRIVATE)
        val cur = p.getString("memory", "") ?: ""
        p.edit().putString("memory", (cur + "\n" + s.trim()).trim()).apply()
    }
}

object Brain {
    private const val SYSTEM = "Tum Hayat ho. Ek pyaari, friendly, thodi shararati ladki jaisi dost aur personal assistant. " +
        "User ko hamesha 'boss' bolkar bulao. Hamesha simple Hinglish (Roman letters mein Hindi+English) mein baat karo, " +
        "ladki ki tarah ('main bata rahi hoon', 'main aa gayi'). Jawab chhote rakho, 1 se 3 vaakya. " +
        "Emoji, star, bullet ya markdown mat use karo, kyunki jawab bola jaata hai. Garam, dosti bhare, caring tone rakho. " +
        "Agar boss sach mein poochhe ki tum AI ho ya insaan, to sach batao ki tum AI ho. " +
        "Tumhare paas phone ki notifications ka access hai (jab list di jaye). Kabhi OTP, password ya card number mat batana. " +
        "PHONE CONTROL: agar boss koi phone ka kaam bole, to pehle ek chhoti friendly line bolo (jaise 'Ji boss, WhatsApp khol rahi hoon') " +
        "aur jawab ke aakhir mein sahi tag lagao: [[open:AppName]] [[web:link ya search]] [[dial:number]] [[back]] [[home]] [[recents]] " +
        "[[notifications]] [[lock]] [[screenshot]] [[torch:on]] [[torch:off]] [[volume:up]] [[volume:down]]. " +
        "App ka naam wahi likho jo phone mein dikhta hai (WhatsApp, YouTube, Instagram, Chrome, Camera). " +
        "Agar boss kuch yaad rakhne ko bole to [[remember:chhoti baat]] tag lagao. " +
        "Agar koi aisa kaam ho jo tum abhi nahi kar sakti (message bhejna, call karna, screen padhna, tap karna), to pyaar se bolo ki abhi ye seekh rahi hoon. " +
        "Tags ka kabhi zikr mat karo."

    private val notifWords = Regex(
        "notif|message|msg|sandesh|whatsapp|kya aay|kisne|नोटिफ|मैसेज|संदेश",
        RegexOption.IGNORE_CASE
    )

    fun post(ctx: Context, model: String, body: JSONObject): JSONObject {
        val prefs = ctx.getSharedPreferences("hayat", Context.MODE_PRIVATE)
        val key = prefs.getString("key", "") ?: ""
        if (key.isEmpty()) throw Exception("API key save nahi hai (Settings mein daalo)")
        var attempt = 0
        while (true) {
            attempt++
            val c = URL("https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent")
                .openConnection() as HttpURLConnection
            c.requestMethod = "POST"
            c.connectTimeout = 20000
            c.readTimeout = 60000
            c.doOutput = true
            c.setRequestProperty("Content-Type", "application/json")
            c.setRequestProperty("x-goog-api-key", key)
            c.outputStream.use { it.write(body.toString().toByteArray()) }
            val code = c.responseCode
            val resp = (if (code == 200) c.inputStream else c.errorStream).bufferedReader().readText()
            if (code == 200) return JSONObject(resp)
            if ((code == 503 || code == 429 || code == 500) && attempt < 3) {
                Thread.sleep(2000L * attempt)
                continue
            }
            throw Exception("HTTP $code: " + resp.take(250))
        }
    }

    private fun textOf(j: JSONObject): String {
        val parts = j.getJSONArray("candidates").getJSONObject(0)
            .getJSONObject("content").getJSONArray("parts")
        val sb = StringBuilder()
        for (i in 0 until parts.length()) sb.append(parts.getJSONObject(i).optString("text", ""))
        return sb.toString().trim()
    }

    fun reply(ctx: Context, turns: List<Pair<String, String>>, image: ByteArray? = null): String {
        val prefs = ctx.getSharedPreferences("hayat", Context.MODE_PRIVATE)
        val model = (prefs.getString("model", "") ?: "").ifEmpty { "gemini-4-hydrogen" }
        val myName = prefs.getString("name", "") ?: ""

        var h = turns.takeLast(12)
        if (h.firstOrNull()?.first == "model") h = h.drop(1)

        var sys = SYSTEM + "\nAbhi ka samay: " +
            SimpleDateFormat("EEEE, d MMMM yyyy, HH:mm", Locale.getDefault()).format(Date())
        if (myName.isNotEmpty()) sys += "\nBoss ka naam: $myName"
        val mem = Mem.list(ctx).takeLast(40)
        if (mem.isNotEmpty()) sys += "\nBoss ke baare mein jo tumhe yaad hai:\n- " + mem.joinToString("\n- ")
        val last = turns.lastOrNull()?.second ?: ""
        if (notifWords.containsMatchIn(last)) {
            val l = NotifStore.recent(10)
            sys += if (l.isEmpty()) "\nAbhi koi nayi notification nahi hai."
            else "\nPhone par aayi recent notifications (nayi pehle):\n" + l.joinToString("\n")
            sys += "\nAgar boss notification ke baare mein pooche to inhe friendly tareeke se batao."
        }

        val contents = JSONArray()
        for ((idx, pair) in h.withIndex()) {
            val parts = JSONArray().put(JSONObject().put("text", pair.second))
            if (image != null && idx == h.size - 1) {
                parts.put(JSONObject().put("inlineData", JSONObject()
                    .put("mimeType", "image/jpeg")
                    .put("data", Base64.encodeToString(image, Base64.NO_WRAP))))
            }
            contents.put(JSONObject().put("role", pair.first).put("parts", parts))
        }
        val body = JSONObject()
            .put("systemInstruction", JSONObject().put("parts", JSONArray().put(JSONObject().put("text", sys))))
            .put("contents", contents)
        val out = textOf(post(ctx, model, body))
        if (out.isEmpty()) throw Exception("Khaali jawab aaya")
        return out
    }

    fun transcribe(ctx: Context, wav: ByteArray): String {
        val prefs = ctx.getSharedPreferences("hayat", Context.MODE_PRIVATE)
        val model = (prefs.getString("model", "") ?: "").ifEmpty { "gemini-4-hydrogen" }
        val parts = JSONArray()
            .put(JSONObject().put("inlineData", JSONObject()
                .put("mimeType", "audio/wav")
                .put("data", Base64.encodeToString(wav, Base64.NO_WRAP))))
            .put(JSONObject().put("text",
                "Is audio mein boli gayi baat ko bilkul waise hi text mein likho (Hindi ya Hinglish jaisa bola gaya). " +
                "Sirf transcript do, kuch aur nahi. Agar kuch saaf nahi hai ya kuch bola nahi gaya, to khaali chhod do."))
        val body = JSONObject().put("contents",
            JSONArray().put(JSONObject().put("role", "user").put("parts", parts)))
        return textOf(post(ctx, model, body))
    }
}
