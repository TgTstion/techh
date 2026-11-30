package com.example.techtech

import android.content.Context
import java.io.File

// one card per line in a txt file
object CardStorage {

    const val FILE_NAME = "saved_cards.txt"

    fun load(context: Context): MutableList<WordCard> {
        val list = mutableListOf<WordCard>()
        val file = File(context.filesDir, FILE_NAME)
        if (!file.exists()) return list

        for (line in file.readLines()) {
            val p = line.split("|")
            if (p.size < 10) continue
            list.add(WordCard(p[0], p[1], p[2], p[3], p[4], p[5], p[6], p[7], p[8], p[9]))
        }
        return list
    }

    fun saveAll(context: Context, cards: List<WordCard>) {
        var text = ""
        for (c in cards) {
            val fields = listOf(c.word, c.transcription, c.meaning, c.level, c.example1, c.example2,
                c.antiExample, c.antiNote, c.topic, c.status)
            // | and \n would break the format
            text += fields.joinToString("|") { it.replace("|", "/").replace("\n", " ") } + "\n"
        }
        File(context.filesDir, FILE_NAME).writeText(text)
    }

    fun addCards(context: Context, newCards: List<WordCard>): Int {
        val all = load(context)
        var added = 0
        for (c in newCards) {
            if (all.none { it.word == c.word }) {
                all.add(c)
                added++
            }
        }
        saveAll(context, all)
        return added
    }

    fun updateStatus(context: Context, word: String, status: String) {
        val all = load(context)
        for (i in all.indices) {
            if (all[i].word == word) {
                all[i] = all[i].copy(status = status)
            }
        }
        saveAll(context, all)
    }
}
