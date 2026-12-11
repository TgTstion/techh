package com.example.techtech

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

// for topics that are not in words.json
// datamuse.com gives words related to the topic, dictionaryapi.dev gives ipa + meaning + examples
// both are free and dont need an api key
object OnlineWords {

    private fun download(url: String): String? {
        var conn: HttpURLConnection? = null
        try {
            conn = URL(url).openConnection() as HttpURLConnection
            conn.connectTimeout = 5000
            conn.readTimeout = 5000
            if (conn.responseCode != 200) return null
            return conn.inputStream.bufferedReader().use { it.readText() }
        } catch (e: Exception) {
            return null // no internet, timeout etc
        } finally {
            conn?.disconnect()
        }
    }

    fun relatedWords(topic: String): List<String> {
        val json = download("https://api.datamuse.com/words?max=40&ml=" + URLEncoder.encode(topic, "UTF-8"))
            ?: return emptyList()
        val list = mutableListOf<String>()
        try {
            val arr = JSONArray(json)
            for (i in 0 until arr.length()) {
                val w = arr.getJSONObject(i).getString("word")
                if (w.matches(Regex("[a-z]{3,15}"))) list.add(w) // only normal single words
            }
        } catch (e: Exception) {
        }
        return list
    }

    fun lookup(word: String, topic: String): WordCard? {
        val json = download("https://api.dictionaryapi.dev/api/v2/entries/en/$word") ?: return null
        try {
            val entry = JSONArray(json).getJSONObject(0)

            var ipa = entry.optString("phonetic", "")
            val phonetics = entry.optJSONArray("phonetics")
            if (ipa == "" && phonetics != null) {
                for (i in 0 until phonetics.length()) {
                    val t = phonetics.getJSONObject(i).optString("text", "")
                    if (t != "") {
                        ipa = t
                        break
                    }
                }
            }

            var meaning = ""
            var ex1 = ""
            var ex2 = ""
            val meanings = entry.getJSONArray("meanings")
            for (i in 0 until meanings.length()) {
                val defs = meanings.getJSONObject(i).getJSONArray("definitions")
                for (j in 0 until defs.length()) {
                    val d = defs.getJSONObject(j)
                    if (meaning == "") meaning = d.getString("definition")
                    val ex = d.optString("example", "")
                    if (ex != "" && ex1 == "") ex1 = ex
                    else if (ex != "" && ex2 == "" && ex != ex1) ex2 = ex
                }
            }
            if (meaning == "") return null
            return WordCard(word, ipa, meaning, "neutral", ex1, ex2, "", "", topic)
        } catch (e: Exception) {
            return null
        }
    }

    // runs on IO (network on the main thread crashes), looks up a few words at the same time
    suspend fun generate(topic: String, count: Int, saved: Set<String>): List<WordCard> = withContext(Dispatchers.IO) {
        val candidates = relatedWords(topic).filter { !saved.contains(it) }.shuffled().take(count * 2)
        val cards = candidates.map { w -> async(Dispatchers.IO) { lookup(w, topic) } }.awaitAll()
        cards.filterNotNull().take(count)
    }
}
