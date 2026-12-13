# techtech

Android app for learning words and slang by topic (DevOps, Dublin slang, gaming, office English, social media slang).
Kotlin + Jetpack Compose. Final version for Milestone 3.

Open the folder in Android Studio and run on a phone or emulator (API 26+).

Screens:
- MainActivity - generate a deck from a topic and pick the words to save
- LibraryActivity - my decks, progress, delete, add own word
- CardsActivity - flashcards with sensors (tilt, shake, proximity), text to speech, share, YouGlish
- SentenceActivity - write your own sentence, basic check, history
- SettingsActivity - gestures, tilt sensitivity, voice, battery saver, delete all data

Data:
- words to generate from: app/src/main/assets/words.json
- saved decks, cards, sentences: SQLite database techtech.db (DBHelper.kt)
- settings: SharedPreferences

Sensors on the emulator: Extended controls -> Virtual sensors.

Release build: Build -> Generate Signed App Bundle / APK (minify and shrink are on for release).
