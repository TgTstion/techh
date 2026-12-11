package com.example.techtech

data class WordCard(
    val word: String,
    val transcription: String,
    val meaning: String,
    val level: String, // formal / neutral / informal / slang
    val example1: String,
    val example2: String,
    val antiExample: String,
    val antiNote: String,
    val topic: String = "",
    val status: String = "new", // new / learned / repeat
    val id: Long = 0,
    val timesSeen: Int = 0
)

data class Deck(val id: Long, val topic: String, val total: Int, val learned: Int)

data class SentenceAttempt(val id: Long, val text: String, val problems: Int, val createdAt: Long)
