package com.example.techtech

import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

// LanguageTool public API, free without a key (limit is 20 requests a minute)
object GrammarApi {

    fun check(text: String): List<String> {
        val body = "language=en-GB&text=" + URLEncoder.encode(text, "UTF-8")

        val conn = URL("https://api.languagetool.org/v2/check").openConnection() as HttpURLConnection
        conn.requestMethod = "POST"
        conn.doOutput = true
        conn.connectTimeout = 5000
        conn.readTimeout = 5000
        conn.setRequestProperty("Content-Type", "application/x-www-form-urlencoded")

        try {
            conn.outputStream.use { it.write(body.toByteArray()) }
            if (conn.responseCode != 200) throw Exception("HTTP " + conn.responseCode)

            val json = JSONObject(conn.inputStream.bufferedReader().readText())
            val matches = json.getJSONArray("matches")
            val problems = mutableListOf<String>()
            for (i in 0 until matches.length()) {
                val m = matches.getJSONObject(i)
                var msg = m.getString("message")
                val replacements = m.getJSONArray("replacements")
                if (replacements.length() > 0) {
                    msg += " (try \"" + replacements.getJSONObject(0).getString("value") + "\")"
                }
                problems.add(msg)
            }
            return problems
        } finally {
            conn.disconnect()
        }
    }
}
