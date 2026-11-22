package com.example.techtech

import org.json.JSONArray
import org.json.JSONException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

// two free APIs, no key needed:
// datamuse.com - finds words related to a topic
// dictionaryapi.dev - meaning, transcription and examples for a word
object WordApi {

    // returns null when the server says 404 (word not found)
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

    fun relatedWords(topic: String, max: Int): List<String> {
        val q = URLEncoder.encode(topic, "UTF-8")
        val json = get("https://api.datamuse.com/words?ml=$q&max=$max") ?: return emptyList()
        val arr = JSONArray(json)
        val words = mutableListOf<String>()
        for (i in 0 until arr.length()) {
            val w = arr.getJSONObject(i).getString("word")
            // the dictionary doesn't know most phrases so only take single words
            if (!w.contains(" ")) words.add(w)
        }
        return words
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

        // the dictionary doesn't say if a word is formal or slang, so neutral by default
        return WordCard(
            word, transcription, meaning, "neutral",
            examples.getOrElse(0) { "" }, examples.getOrElse(1) { "" },
            "", "", topic
        )
    }

    // quick topics use the hand written decks (they have the anti-examples),
    // any other topic is loaded from the internet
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
                null // some entries have a weird format, just skip them
            } ?: continue
            if (card.example1 != "") withExamples.add(card) else noExamples.add(card)
        }
        // cards with examples are more useful, only fill up with the others if needed
        return (withExamples + noExamples).take(count)
    }
}
