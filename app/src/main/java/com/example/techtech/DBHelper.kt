package com.example.techtech

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import java.io.File

// call these from Dispatchers.IO not the main thread!
class DBHelper(val context: Context) : SQLiteOpenHelper(context, DB_NAME, null, DB_VERSION) {

    companion object {
        const val DB_NAME = "techtech.db"
        const val DB_VERSION = 2

        private const val CARD_COLUMNS = "c.id, c.word, c.transcription, c.meaning, c.level, c.example1, " +
                "c.example2, c.anti_example, c.anti_note, c.status, d.topic, c.times_seen"

        private var instance: DBHelper? = null

        fun get(context: Context): DBHelper {
            if (instance == null) {
                instance = DBHelper(context.applicationContext)
            }
            return instance!!
        }
    }

    override fun onConfigure(db: SQLiteDatabase) {
        super.onConfigure(db)
        db.setForeignKeyConstraintsEnabled(true) // otherwise ON DELETE CASCADE doesnt work
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE decks (" +
                    "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                    "topic TEXT NOT NULL UNIQUE, " +
                    "created_at INTEGER NOT NULL)"
        )
        db.execSQL(
            "CREATE TABLE cards (" +
                    "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                    "deck_id INTEGER NOT NULL REFERENCES decks(id) ON DELETE CASCADE, " +
                    "word TEXT NOT NULL UNIQUE, " +
                    "transcription TEXT, meaning TEXT, level TEXT, " +
                    "example1 TEXT, example2 TEXT, anti_example TEXT, anti_note TEXT, " +
                    "status TEXT NOT NULL DEFAULT 'new')"
        )
        db.execSQL("CREATE INDEX idx_cards_deck ON cards(deck_id)")

        // version 1 tables above, onUpgrade adds the version 2 stuff
        onUpgrade(db, 1, DB_VERSION)

        importOldFile(db)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) {
            db.execSQL("ALTER TABLE cards ADD COLUMN times_seen INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE cards ADD COLUMN last_seen INTEGER NOT NULL DEFAULT 0")
            db.execSQL(
                "CREATE TABLE sentences (" +
                        "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                        "card_id INTEGER NOT NULL REFERENCES cards(id) ON DELETE CASCADE, " +
                        "text TEXT NOT NULL, " +
                        "problems INTEGER NOT NULL, " +
                        "created_at INTEGER NOT NULL)"
            )
            db.execSQL("CREATE INDEX idx_sentences_card ON sentences(card_id)")
        }
    }

    // old txt file from milestone 1
    private fun importOldFile(db: SQLiteDatabase) {
        val file = File(context.filesDir, "saved_cards.txt")
        if (!file.exists()) return

        for (line in file.readLines()) {
            val p = line.split("|")
            if (p.size < 10) continue
            val card = WordCard(p[0], p[1], p[2], p[3], p[4], p[5], p[6], p[7], p[8], p[9])
            insertCard(db, deckId(db, card.topic), card)
        }
        file.delete()
    }

    private fun deckId(db: SQLiteDatabase, topic: String): Long {
        db.rawQuery("SELECT id FROM decks WHERE topic = ?", arrayOf(topic)).use { c ->
            if (c.moveToFirst()) return c.getLong(0)
        }
        val values = ContentValues()
        values.put("topic", topic)
        values.put("created_at", System.currentTimeMillis())
        return db.insert("decks", null, values)
    }

    private fun insertCard(db: SQLiteDatabase, deckId: Long, card: WordCard): Long {
        val values = ContentValues()
        values.put("deck_id", deckId)
        values.put("word", card.word)
        values.put("transcription", card.transcription)
        values.put("meaning", card.meaning)
        values.put("level", card.level)
        values.put("example1", card.example1)
        values.put("example2", card.example2)
        values.put("anti_example", card.antiExample)
        values.put("anti_note", card.antiNote)
        values.put("status", card.status)
        return db.insertWithOnConflict("cards", null, values, SQLiteDatabase.CONFLICT_IGNORE)
    }

    private fun readCard(c: Cursor): WordCard {
        return WordCard(
            id = c.getLong(0),
            word = c.getString(1),
            transcription = c.getString(2) ?: "",
            meaning = c.getString(3) ?: "",
            level = c.getString(4) ?: "neutral",
            example1 = c.getString(5) ?: "",
            example2 = c.getString(6) ?: "",
            antiExample = c.getString(7) ?: "",
            antiNote = c.getString(8) ?: "",
            status = c.getString(9),
            topic = c.getString(10),
            timesSeen = c.getInt(11)
        )
    }

    fun saveCards(topic: String, cards: List<WordCard>): Int {
        val db = writableDatabase
        var added = 0
        db.beginTransaction()
        try {
            val id = deckId(db, topic)
            for (card in cards) {
                if (insertCard(db, id, card) != -1L) added++
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
        return added
    }

    // repeat first, then new, then learned
    fun getCards(deckId: Long? = null): List<WordCard> {
        var sql = "SELECT $CARD_COLUMNS FROM cards c JOIN decks d ON c.deck_id = d.id"
        var args: Array<String>? = null
        if (deckId != null) {
            sql += " WHERE c.deck_id = ?"
            args = arrayOf(deckId.toString())
        }
        sql += " ORDER BY CASE c.status WHEN 'repeat' THEN 0 WHEN 'new' THEN 1 ELSE 2 END, c.last_seen, c.id"

        val list = mutableListOf<WordCard>()
        readableDatabase.rawQuery(sql, args).use { c ->
            while (c.moveToNext()) list.add(readCard(c))
        }
        return list
    }

    fun getDecks(): List<Deck> {
        val list = mutableListOf<Deck>()
        val sql = "SELECT d.id, d.topic, COUNT(c.id), " +
                "SUM(CASE WHEN c.status = 'learned' THEN 1 ELSE 0 END) " +
                "FROM decks d LEFT JOIN cards c ON c.deck_id = d.id " +
                "GROUP BY d.id ORDER BY d.created_at DESC"
        readableDatabase.rawQuery(sql, null).use { c ->
            while (c.moveToNext()) {
                list.add(Deck(c.getLong(0), c.getString(1), c.getInt(2), c.getInt(3)))
            }
        }
        return list
    }

    fun savedWords(): Set<String> {
        val set = mutableSetOf<String>()
        readableDatabase.rawQuery("SELECT word FROM cards", null).use { c ->
            while (c.moveToNext()) set.add(c.getString(0).lowercase())
        }
        return set
    }

    fun getStats(): Pair<Int, Int> {
        val sql = "SELECT COUNT(*), SUM(CASE WHEN status = 'learned' THEN 1 ELSE 0 END) FROM cards"
        readableDatabase.rawQuery(sql, null).use { c ->
            c.moveToFirst()
            return Pair(c.getInt(0), c.getInt(1))
        }
    }

    fun getDeckId(topic: String): Long {
        return deckId(writableDatabase, topic)
    }

    fun updateStatus(cardId: Long, status: String) {
        writableDatabase.execSQL(
            "UPDATE cards SET status = ?, times_seen = times_seen + 1, last_seen = ? WHERE id = ?",
            arrayOf(status, System.currentTimeMillis(), cardId)
        )
    }

    fun addSentence(cardId: Long, text: String, problems: Int) {
        val values = ContentValues()
        values.put("card_id", cardId)
        values.put("text", text)
        values.put("problems", problems)
        values.put("created_at", System.currentTimeMillis())
        writableDatabase.insert("sentences", null, values)
    }

    fun getSentences(cardId: Long): List<SentenceAttempt> {
        val list = mutableListOf<SentenceAttempt>()
        readableDatabase.rawQuery(
            "SELECT id, text, problems, created_at FROM sentences WHERE card_id = ? ORDER BY created_at DESC LIMIT 20",
            arrayOf(cardId.toString())
        ).use { c ->
            while (c.moveToNext()) {
                list.add(SentenceAttempt(c.getLong(0), c.getString(1), c.getInt(2), c.getLong(3)))
            }
        }
        return list
    }

    fun deleteCard(cardId: Long) {
        writableDatabase.delete("cards", "id = ?", arrayOf(cardId.toString()))
    }

    fun deleteDeck(deckId: Long) {
        writableDatabase.delete("decks", "id = ?", arrayOf(deckId.toString()))
    }

    fun resetAll() {
        val db = writableDatabase
        db.beginTransaction()
        try {
            db.delete("sentences", null, null)
            db.delete("cards", null, null)
            db.delete("decks", null, null)
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }
}
