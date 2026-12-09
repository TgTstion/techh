package com.example.techtech

import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

// real spelling + grammar check with the free LanguageTool api (no key needed)
// returns null when there is no internet, then only the basic rules are used
object GrammarCheck {

    fun check(text: String): List<String>? {
        var conn: HttpURLConnection? = null
        try {
            conn = URL("https://api.languagetool.org/v2/check").openConnection() as HttpURLConnection
            conn.requestMethod = "POST"
            conn.doOutput = true
            conn.connectTimeout = 5000
            conn.readTimeout = 8000
            conn.setRequestProperty("Content-Type", "application/x-www-form-urlencoded")

            val body = "language=en-GB&text=" + URLEncoder.encode(text, "UTF-8")
            conn.outputStream.use { it.write(body.toByteArray()) }

            if (conn.responseCode != 200) return null
            val json = conn.inputStream.bufferedReader().use { it.readText() }

            val list = mutableListOf<String>()
            val matches = JSONObject(json).getJSONArray("matches")
            for (i in 0 until matches.length()) {
                val m = matches.getJSONObject(i)
                val start = m.getInt("offset")
                val end = start + m.getInt("length")
                var msg = m.getString("message")
                if (start >= 0 && end <= text.length && end > start) {
                    msg = "\"" + text.substring(start, end) + "\": " + msg
                }
                val rep = m.getJSONArray("replacements")
                if (rep.length() > 0) {
                    msg += " (try \"" + rep.getJSONObject(0).getString("value") + "\")"
                }
                list.add(msg)
            }
            return list
        } catch (e: Exception) {
            return null
        } finally {
            conn?.disconnect()
        }
    }
}
