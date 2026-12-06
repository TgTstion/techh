package com.example.techtech

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import java.io.File

// SQLite database for decks and cards.
// all functions here hit the disk so call them from Dispatchers.IO
class DBHelper private constructor(private val context: Context) :
    SQLiteOpenHelper(context, DB_NAME, null, DB_VERSION) {

    companion object {
        const val DB_NAME = "techtech.db"
        const val DB_VERSION = 1

        private const val CARD_COLUMNS = "c.id, c.word, c.transcription, c.meaning, c.level, c.example1, " +
                "c.example2, c.anti_example, c.anti_note, c.status, d.topic"

        @Volatile
        private var instance: DBHelper? = null

        // only one helper for the whole app
        fun get(context: Context): DBHelper {
            return instance ?: synchronized(this) {
                instance ?: DBHelper(context.applicationContext).also { instance = it }
            }
        }
    }

    override fun onConfigure(db: SQLiteDatabase) {
        super.onConfigure(db)
        db.setForeignKeyConstraintsEnabled(true) // needed for ON DELETE CASCADE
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

        importOldFile(db)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
    }

    // milestone 1 saved cards in a txt file, move them into the db once and delete the file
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
        // word is UNIQUE so a duplicate just gets skipped (returns -1)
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
            topic = c.getString(10)
        )
    }

    // saves all cards in one transaction, returns how many were actually new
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

    // repeat cards first, then new ones, learned ones at the end
    fun getCards(deckId: Long? = null): List<WordCard> {
        var sql = "SELECT $CARD_COLUMNS FROM cards c JOIN decks d ON c.deck_id = d.id"
        var args: Array<String>? = null
        if (deckId != null) {
            sql += " WHERE c.deck_id = ?"
            args = arrayOf(deckId.toString())
        }
        sql += " ORDER BY CASE c.status WHEN 'repeat' THEN 0 WHEN 'new' THEN 1 ELSE 2 END, c.id"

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

    fun countCards(): Int {
        readableDatabase.rawQuery("SELECT COUNT(*) FROM cards", null).use { c ->
            c.moveToFirst()
            return c.getInt(0)
        }
    }

    fun updateStatus(cardId: Long, status: String) {
        writableDatabase.execSQL("UPDATE cards SET status = ? WHERE id = ?", arrayOf(status, cardId))
    }

    fun deleteCard(cardId: Long) {
        writableDatabase.delete("cards", "id = ?", arrayOf(cardId.toString()))
    }

    // cards of the deck get deleted too because of ON DELETE CASCADE
    fun deleteDeck(deckId: Long) {
        writableDatabase.delete("decks", "id = ?", arrayOf(deckId.toString()))
    }

    fun resetAll() {
        val db = writableDatabase
        db.beginTransaction()
        try {
            db.delete("cards", null, null)
            db.delete("decks", null, null)
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }
}
