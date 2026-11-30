package com.example.techtech

import org.json.JSONArray
import org.json.JSONException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

// datamuse.com - words for a topic
// dictionaryapi.dev - meaning, transcription, examples
object WordApi {

    // null on 404
    fun get(url: String): String? {
        val conn = URL(url).openConnection() as HttpURLConnection
        conn.connectTimeout = 5000
        conn.readTimeout = 5000
        try {
            if (conn.responseCode == 404) return null
            if (conn.responseCode != 200) throw Exception("HTTP " + conn.responseCode)
            return conn.inputStream.bufferedReader().readText()
        } finally {
            conn.disconnect()
        }
    }

    // rel_trg = related words (shop -> bakery, grocery)
    // ml = similar meaning, only as a backup, gives weird results on its own
    fun relatedWords(topic: String, max: Int): List<String> {
        val q = URLEncoder.encode(topic.lowercase(), "UTF-8")
        val words = mutableListOf<String>()
        addWords(words, "https://api.datamuse.com/words?rel_trg=$q&max=$max", topic)
        if (words.size < max / 2) {
            addWords(words, "https://api.datamuse.com/words?ml=$q&max=$max", topic)
        }
        return words
    }

    private val badWords = listOf("shit", "fuck", "crap", "damn", "piss", "ass", "bitch")

    private fun addWords(words: MutableList<String>, url: String, topic: String) {
        val json = get(url) ?: return
        val arr = JSONArray(json)
        for (i in 0 until arr.length()) {
            val w = arr.getJSONObject(i).getString("word")
            // no phrases, short words, duplicates or plurals
            if (w.contains(" ") || w.length < 3) continue
            if (w == topic.lowercase() || w in badWords || w in words) continue
            if (w.endsWith("s") && w.dropLast(1) in words) continue
            words.add(w)
        }
    }

    fun lookUp(word: String, topic: String): WordCard? {
        val json = get("https://api.dictionaryapi.dev/api/v2/entries/en/" + URLEncoder.encode(word, "UTF-8"))
            ?: return null
        val entry = JSONArray(json).getJSONObject(0)

        var transcription = entry.optString("phonetic", "")
        val phonetics = entry.optJSONArray("phonetics")
        if (transcription == "" && phonetics != null) {
            for (i in 0 until phonetics.length()) {
                val t = phonetics.getJSONObject(i).optString("text", "")
                if (t != "") {
                    transcription = t
                    break
                }
            }
        }

        var meaning = ""
        val examples = mutableListOf<String>()
        val meanings = entry.getJSONArray("meanings")
        for (i in 0 until meanings.length()) {
            val defs = meanings.getJSONObject(i).getJSONArray("definitions")
            for (j in 0 until defs.length()) {
                val d = defs.getJSONObject(j)
                if (meaning == "") meaning = d.getString("definition")
                val ex = d.optString("example", "")
                if (ex != "" && examples.size < 2) examples.add(ex)
            }
        }
        if (meaning == "") return null

        // no level in the dictionary so neutral
        return WordCard(
            word, transcription, meaning, "neutral",
            examples.getOrElse(0) { "" }, examples.getOrElse(1) { "" },
            "", "", topic
        )
    }

    // built in deck if there is one, otherwise from the API
    fun generateDeck(topic: String, count: Int): List<WordCard> {
        val builtIn = BuiltInDecks.find(topic)
        if (builtIn != null) {
            return builtIn.shuffled().take(count).map { it.copy(topic = topic) }
        }

        val withExamples = mutableListOf<WordCard>()
        val noExamples = mutableListOf<WordCard>()
        for (w in relatedWords(topic, 20)) {
            if (withExamples.size >= count) break
            val card = try {
                lookUp(w, topic)
            } catch (e: JSONException) {
                null // skip broken entries
            } ?: continue
            if (card.example1 != "") withExamples.add(card) else noExamples.add(card)
        }
        // cards with examples first
        return (withExamples + noExamples).take(count)
    }
}
