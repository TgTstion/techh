package com.example.techtech

import android.content.Context
import org.json.JSONObject

class Topic(val name: String, val keywords: List<String>, val words: List<WordCard>)

// words are in assets/words.json, loaded once
object WordBank {

    private var topics: List<Topic>? = null

    fun getTopics(context: Context): List<Topic> {
        val cached = topics
        if (cached != null) return cached

        val json = context.assets.open("words.json").bufferedReader().use { it.readText() }
        val loaded = parse(json)
        topics = loaded
        return loaded
    }

    private fun parse(json: String): List<Topic> {
        val result = mutableListOf<Topic>()
        val arr = JSONObject(json).getJSONArray("topics")
        for (i in 0 until arr.length()) {
            val t = arr.getJSONObject(i)
            val name = t.getString("name")
            val kw = t.getJSONArray("keywords")
            val w = t.getJSONArray("words")

            val keywords = List(kw.length()) { kw.getString(it) }
            val words = List(w.length()) { j ->
                val o = w.getJSONObject(j)
                WordCard(
                    word = o.getString("word"),
                    transcription = o.getString("ipa"),
                    meaning = o.getString("meaning"),
                    level = o.getString("level"),
                    example1 = o.getString("ex1"),
                    example2 = o.getString("ex2"),
                    antiExample = o.getString("anti"),
                    antiNote = o.getString("note"),
                    topic = name
                )
            }
            result.add(Topic(name, keywords, words))
        }
        return result
    }

    // most matching keywords wins
    fun findTopic(topics: List<Topic>, text: String): Topic? {
        val t = text.lowercase().trim()
        val words = t.split(Regex("[^\\p{L}0-9]+")).filter { it.isNotEmpty() }

        var best: Topic? = null
        var bestScore = 0
        for (topic in topics) {
            if (topic.name.lowercase() == t) return topic

            var score = 0
            for (k in topic.keywords) {
                if (k.contains(" ")) {
                    if (t.contains(k)) score++
                } else if (words.any { it == k || (k.length > 3 && it.startsWith(k)) }) {
                    score++
                }
            }
            if (score > bestScore) {
                bestScore = score
                best = topic
            }
        }
        return best
    }

    fun pickWords(topic: Topic, count: Int, saved: Set<String>): List<WordCard> {
        return topic.words.filter { !saved.contains(it.word.lowercase()) }.shuffled().take(count)
    }
}
