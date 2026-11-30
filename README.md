# techtech

Android app for learning words and slang by topic. You pick a topic (for example DevOps terms, Dublin pub slang or gaming chat), get a small deck of words and practise them as flashcards. Every card shows how formal the word is, two examples and one wrong example ("don't say it like this"), because knowing when not to use a word is half the problem.

The three quick topics have hand written decks (with the wrong examples). Any other topic is loaded from free online APIs, and the sentence check uses a real grammar checker. Without internet the app still works with the built-in decks and a basic offline check.

## How to run

Open the folder in Android Studio and run it on a phone or emulator (API 26+).
To try the sensors on the emulator go to Extended controls -> Virtual sensors.
To try Near me on the emulator set a point in Extended controls -> Location (for example Dublin, then London) and press the chip again.

## Screens

**1. Main screen (MainActivity)**
- type a topic or open the dropdown under the text field: Near me, "Your topics" (topics you already saved cards from) and "Popular". The list is filtered while you type, picking a topic generates the deck straight away
- Near me: asks for the location permission, finds the city with `LocationManager` + `Geocoder` and makes a deck for it (in Ireland you get the Dublin slang deck, anywhere else words about the city). If the permission is denied or the location can't be found a Toast asks you to type a topic instead
- choose how many words with the slider (3-6)
- Generate shows the list of words, untick the ones you don't want
- quick topics use the built-in decks, other topics: related words from the Datamuse API, then meaning, transcription and examples from the Free Dictionary API
- if there is no internet a Toast says so instead of crashing
- Save keeps the cards on the phone (text file in internal storage)
- Practise deck / Review all open the flashcards
- topic is checked before generating (2-40 characters), wrong input shows a Toast

**2. Flashcards (CardsActivity)**
- one card at a time: word, transcription, meaning, level badge, examples and the wrong example (cards from the API don't have a wrong example, so that box is hidden)
- swipe the card right = learned, left = repeat (the card follows your finger and shows LEARNED / REPEAT while dragging)
- Learned / Repeat buttons, Repeat puts the card at the end of the deck
- sensors: tilt right = learned, tilt left = repeat, shake = shuffle (accelerometer), phone to ear = listen (proximity)
- light sensor: the current light level (lux) is shown under the hints, in a dark room (under 10 lx) the flashcards switch to a dark theme so they are easier to read, and back to light above 30 lx (two limits so it doesn't flicker). On the emulator: Virtual sensors -> Additional sensors -> Light
- sensors are registered in ON_RESUME and unregistered in ON_PAUSE, so they don't run when the app is in the background
- panel at the bottom: Listen (TextToSpeech), Shuffle, Share, YouGlish and Sentence (see intents below)

**3. Write your own sentence (SentenceActivity)**
- shows the word and an example
- you write a sentence and press Check
- the app checks that you used the word and the sentence isn't too short
- grammar and spelling are checked with the LanguageTool API, each mistake shows a suggestion
- without internet it falls back to basic rules (capital letter, . ! or ? at the end, lowercase "i")

## Intents

Explicit:
- MainActivity -> CardsActivity, sends `mode` ("deck" or "all") and `topic`
- CardsActivity -> SentenceActivity, sends `word` and `example`

Implicit:
- Share uses `ACTION_SEND` with plain text, so Android shows the app chooser (WhatsApp, Gmail etc.)
- YouGlish uses `ACTION_VIEW` with a link, it opens in the browser so you can hear the word in real videos

## APIs

All free and without an API key, the app needs the INTERNET permission for them:
- [Datamuse](https://www.datamuse.com/api/) - words related to a topic
- [Free Dictionary API](https://dictionaryapi.dev/) - meaning, transcription, examples
- [LanguageTool](https://languagetool.org/http-api/) - grammar check (max 20 requests a minute)

## Milestone 1 checklist

- three different screens with their own layouts: main, flashcards, sentence
- user interaction: text input, chips, slider, checkboxes, buttons, Toasts, sensor gestures
- explicit intents: Main -> Cards, Cards -> Sentence (with extras)
- implicit intents: share card, open YouGlish
