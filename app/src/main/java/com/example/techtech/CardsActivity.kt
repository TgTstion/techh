package com.example.techtech

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.net.Uri
import android.os.BatteryManager
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Create
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.techtech.ui.theme.NeutralColor
import com.example.techtech.ui.theme.SlangColor
import com.example.techtech.ui.theme.TechtechTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sqrt

// null when the screen is paused -> no sensors
data class SensorConfig(val gestures: Boolean, val earSpeak: Boolean, val tilt: Float, val slow: Boolean)

class CardsActivity : ComponentActivity(), TextToSpeech.OnInitListener {

    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private val sensorConfig = mutableStateOf<SensorConfig?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        tts = TextToSpeech(this, this)

        val mode = intent.getStringExtra("mode") ?: "all"
        val deckId = intent.getLongExtra("deck_id", 0)
        val title = intent.getStringExtra("title") ?: ""

        setContent {
            TechtechTheme {
                CardsScreen(
                    mode = mode,
                    deckId = deckId,
                    title = if (mode == "deck") title else "Review all",
                    config = sensorConfig.value,
                    speak = { speak(it) },
                    goBack = { finish() }
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        val sp = getSharedPreferences("settings", MODE_PRIVATE)
        sensorConfig.value = SensorConfig(
            sp.getBoolean("gestures", true),
            sp.getBoolean("ear_speak", true),
            sp.getFloat("tilt", 7f),
            sp.getBoolean("battery_saver", true) && isBatteryLow()
        )
    }

    override fun onPause() {
        sensorConfig.value = null
        super.onPause()
    }

    private fun isBatteryLow(): Boolean {
        val i = registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED)) ?: return false
        val level = i.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = i.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
        val status = i.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
        if (level < 0 || scale <= 0) return false
        return !charging && level * 100 / scale <= 15
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            val voice = getSharedPreferences("settings", MODE_PRIVATE).getString("voice", "UK")
            tts?.language = if (voice == "US") Locale.US else Locale.UK
            ttsReady = true
        }
    }

    private fun speak(text: String) {
        if (ttsReady) {
            tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "word")
        } else {
            Toast.makeText(this, "Voice is not ready yet", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onDestroy() {
        tts?.stop()
        tts?.shutdown()
        super.onDestroy()
    }
}

@Composable
fun CardsScreen(
    mode: String,
    deckId: Long,
    title: String,
    config: SensorConfig?,
    speak: (String) -> Unit,
    goBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sensorManager = remember { context.getSystemService(Context.SENSOR_SERVICE) as SensorManager }
    val currentSpeak by rememberUpdatedState(speak)
    val offsetX = remember { Animatable(0f) } // for swiping the card

    val cards = remember { mutableStateListOf<WordCard>() }
    var index by remember { mutableIntStateOf(0) }
    var loaded by remember { mutableStateOf(false) }
    var learned by remember { mutableIntStateOf(0) }
    var repeat by remember { mutableIntStateOf(0) }

    LaunchedEffect(Unit) {
        val list = withContext(Dispatchers.IO) {
            if (mode == "deck") DBHelper.get(context).getCards(deckId) else DBHelper.get(context).getCards()
        }
        cards.addAll(list)
        loaded = true
    }

    fun markLearned() {
        if (index >= cards.size) return
        val c = cards[index]
        cards[index] = c.copy(status = "learned")
        learned++
        index++
        scope.launch(Dispatchers.IO) { DBHelper.get(context).updateStatus(c.id, "learned") }
    }

    // put it at the end so it comes again
    fun markRepeat() {
        if (index >= cards.size) return
        val c = cards.removeAt(index)
        cards.add(c.copy(status = "repeat"))
        repeat++
        scope.launch(Dispatchers.IO) { DBHelper.get(context).updateStatus(c.id, "repeat") }
    }

    fun shuffle() {
        if (cards.size < 2) return
        val list = cards.shuffled()
        cards.clear()
        cards.addAll(list)
        index = 0
        Toast.makeText(context, "Shuffled", Toast.LENGTH_SHORT).show()
    }

    DisposableEffect(config) {
        if (config == null) return@DisposableEffect onDispose { }

        val accelerometer = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        val proximity = sensorManager.getDefaultSensor(Sensor.TYPE_PROXIMITY)

        var tilted = false
        var lastShake = 0L
        var wasNear = false

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                if (event.sensor.type == Sensor.TYPE_ACCELEROMETER) {
                    val x = event.values[0]
                    val y = event.values[1]
                    val z = event.values[2]
                    val total = sqrt(x * x + y * y + z * z)

                    if (total > 25 && System.currentTimeMillis() - lastShake > 1000) {
                        lastShake = System.currentTimeMillis()
                        shuffle()
                    }

                    // x goes negative when the phone tilts right, positive when it tilts left
                    if (!tilted && total < 12) {
                        if (x < -config.tilt) {
                            tilted = true
                            markLearned()
                        } else if (x > config.tilt) {
                            tilted = true
                            markRepeat()
                        }
                    }
                    if (abs(x) < 3) tilted = false
                }

                if (event.sensor.type == Sensor.TYPE_PROXIMITY) {
                    val near = event.values[0] < event.sensor.maximumRange
                    if (near && !wasNear && index < cards.size) {
                        currentSpeak(cards[index].word)
                    }
                    wasNear = near
                }
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
        }

        if (config.gestures && accelerometer != null) {
            val delay = if (config.slow) SensorManager.SENSOR_DELAY_NORMAL else SensorManager.SENSOR_DELAY_UI
            sensorManager.registerListener(listener, accelerometer, delay)
        }
        if (config.earSpeak && proximity != null) {
            sensorManager.registerListener(listener, proximity, SensorManager.SENSOR_DELAY_NORMAL)
        }

        onDispose {
            sensorManager.unregisterListener(listener)
        }
    }

    Scaffold(
        topBar = {
            TopBar(title, onBack = goBack) {
                if (index < cards.size) {
                    Text("${index + 1} / ${cards.size}", modifier = Modifier.padding(end = 16.dp))
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(16.dp)
        ) {
            if (!loaded) {
                Text("Loading...")
            } else if (cards.isEmpty()) {
                EmptyState("No words here yet.\nGenerate a deck on the main screen first.", "Back", goBack)
            } else if (index >= cards.size) {
                FinishedView(learned, repeat, onAgain = { index = 0; learned = 0; repeat = 0 }, goBack = goBack)
            } else {
                val card = cards[index]

                LinearProgressIndicator(
                    progress = { (index + 1).toFloat() / cards.size },
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.primaryContainer
                )
                Text(
                    sensorHint(config),
                    fontSize = 12.sp,
                    color = Color.Gray,
                    modifier = Modifier.padding(vertical = 8.dp)
                )

                Box(modifier = Modifier.weight(1f)) {
                    Column(
                        modifier = Modifier
                            .offset { IntOffset(offsetX.value.roundToInt(), 0) }
                            .graphicsLayer { rotationZ = offsetX.value / 40f }
                            .pointerInput(Unit) {
                                detectHorizontalDragGestures(
                                    onDragEnd = {
                                        scope.launch {
                                            val x = offsetX.value
                                            if (abs(x) > size.width / 3) {
                                                // swiped far enough, card flies out
                                                offsetX.animateTo(if (x > 0) size.width * 1.5f else -size.width * 1.5f, tween(200))
                                                if (x > 0) markLearned() else markRepeat()
                                                offsetX.snapTo(0f)
                                            } else {
                                                offsetX.animateTo(0f)
                                            }
                                        }
                                    },
                                    onDragCancel = { scope.launch { offsetX.animateTo(0f) } },
                                    onHorizontalDrag = { change, dragAmount ->
                                        change.consume()
                                        scope.launch { offsetX.snapTo(offsetX.value + dragAmount) }
                                    }
                                )
                            }
                            .verticalScroll(rememberScrollState())
                    ) {
                        WordCardView(card)
                    }

                    if (offsetX.value > 60f) {
                        SwipeLabel("Learned", NeutralColor, Modifier.align(Alignment.TopStart))
                    } else if (offsetX.value < -60f) {
                        SwipeLabel("Repeat", SlangColor, Modifier.align(Alignment.TopEnd))
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp)
                ) {
                    ActionButton(Icons.Filled.PlayArrow, "Listen") { speak(card.word) }
                    ActionButton(Icons.Filled.Refresh, "Shuffle") { shuffle() }
                    ActionButton(Icons.Filled.Share, "Share") { shareCard(context, card) }
                    ActionButton(Icons.Filled.Search, "YouGlish") { openYouGlish(context, card.word) }
                    ActionButton(Icons.Filled.Create, "Sentence") {
                        context.startActivity(
                            Intent(context, SentenceActivity::class.java)
                                .putExtra("card_id", card.id)
                                .putExtra("word", card.word)
                                .putExtra("example", card.example1)
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedButton(onClick = { markRepeat() }, modifier = Modifier.weight(1f).height(52.dp)) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = null)
                        Text("Repeat")
                    }
                    Button(onClick = { markLearned() }, modifier = Modifier.weight(1f).height(52.dp)) {
                        Text("Learned")
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null)
                    }
                }
            }
        }
    }
}

@Composable
fun FinishedView(learned: Int, repeat: Int, onAgain: () -> Unit, goBack: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("Round done!", fontSize = 28.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            Text("Learned: $learned\nTo repeat: $repeat", textAlign = TextAlign.Center, fontSize = 18.sp)
            Spacer(Modifier.height(20.dp))
            Row {
                OutlinedButton(onClick = goBack) { Text("Back") }
                Spacer(Modifier.width(12.dp))
                Button(onClick = onAgain) { Text("Go again") }
            }
        }
    }
}

@Composable
fun SwipeLabel(text: String, color: Color, modifier: Modifier) {
    Text(
        text,
        color = Color.White,
        fontWeight = FontWeight.Bold,
        modifier = modifier
            .padding(12.dp)
            .background(color, RoundedCornerShape(8.dp))
            .padding(horizontal = 12.dp, vertical = 6.dp)
    )
}

fun sensorHint(config: SensorConfig?): String {
    var hint = "Swipe right = learned, swipe left = repeat. "
    if (config == null) return hint.trim()
    if (config.gestures) hint += "Tilting works too, shake = shuffle. "
    if (config.earSpeak) hint += "Phone to ear = listen. "
    if (config.slow) hint += "(battery saver on)"
    return hint.trim()
}

fun shareCard(context: Context, card: WordCard) {
    var text = card.word
    if (card.transcription != "") text += " " + card.transcription
    text += " - " + card.meaning
    if (card.example1 != "") text += "\n\nExample: " + card.example1
    if (card.antiExample != "") text += "\nDon't say: " + card.antiExample
    text += "\n\n(sent from techtech)"

    val intent = Intent(Intent.ACTION_SEND)
        .putExtra(Intent.EXTRA_TEXT, text)
        .setType("text/plain")
    context.startActivity(Intent.createChooser(intent, "Share card"))
}

fun openYouGlish(context: Context, word: String) {
    val url = "https://youglish.com/pronounce/" + Uri.encode(word) + "/english"
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    } catch (e: Exception) {
        Toast.makeText(context, "Can't open the browser", Toast.LENGTH_SHORT).show()
    }
}
