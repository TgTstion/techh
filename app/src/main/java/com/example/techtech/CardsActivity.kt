package com.example.techtech

import android.content.Context
import android.content.Intent
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.net.Uri
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.util.Log
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.techtech.ui.theme.AntiRed
import com.example.techtech.ui.theme.FormalColor
import com.example.techtech.ui.theme.InformalColor
import com.example.techtech.ui.theme.NeutralColor
import com.example.techtech.ui.theme.SlangColor
import com.example.techtech.ui.theme.TechtechTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.abs
import kotlin.math.sqrt

class CardsActivity : ComponentActivity(), TextToSpeech.OnInitListener {

    var tts: TextToSpeech? = null
    var ttsReady = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        tts = TextToSpeech(this, this)

        val mode = intent.getStringExtra("mode") ?: "all"
        val topic = intent.getStringExtra("topic") ?: ""

        setContent {
            // light sensor value in lux, -1 until the first reading (or if there is no sensor)
            var lux by remember { mutableFloatStateOf(-1f) }
            var darkMode by remember { mutableStateOf(false) }

            TechtechTheme(darkTheme = darkMode) {
                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    CardsScreen(
                        mode = mode,
                        topic = topic,
                        speak = { speak(it) },
                        goBack = { finish() },
                        lux = lux,
                        darkMode = darkMode,
                        onLightChanged = { value ->
                            lux = value
                            // two different limits so it doesn't keep switching when the light is around 20 lx
                            if (value < 10f) darkMode = true
                            if (value > 30f) darkMode = false
                        },
                        modifier = Modifier.padding(innerPadding)
                    )
                }
            }
        }
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            tts?.language = Locale.UK
            ttsReady = true
        }
    }

    fun speak(text: String) {
        if (ttsReady) {
            tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "word")
        } else {
            Toast.makeText(this, "TTS not ready", Toast.LENGTH_SHORT).show()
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
    topic: String,
    speak: (String) -> Unit,
    goBack: () -> Unit,
    lux: Float,
    darkMode: Boolean,
    onLightChanged: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val cards = remember { mutableStateListOf<WordCard>() }
    var index by remember { mutableIntStateOf(0) }
    var loaded by remember { mutableStateOf(false) }
    var learned by remember { mutableIntStateOf(0) }
    var repeat by remember { mutableIntStateOf(0) }

    // how far the card is dragged, and how far it has to go to count as a swipe
    val offsetX = remember { Animatable(0f) }
    val swipeLimit = with(LocalDensity.current) { 120.dp.toPx() }

    LaunchedEffect(Unit) {
        val all = withContext(Dispatchers.IO) { CardStorage.load(context) }
        if (mode == "deck") {
            cards.addAll(all.filter { it.topic == topic && it.status != "learned" })
        } else {
            cards.addAll(all)
        }
        loaded = true
    }

    fun markLearned() {
        if (index >= cards.size) return
        val c = cards[index]
        cards[index] = c.copy(status = "learned")
        learned++
        index++
        scope.launch(Dispatchers.IO) { CardStorage.updateStatus(context, c.word, "learned") }
    }

    // put the card at the end so it shows up again
    fun markRepeat() {
        if (index >= cards.size) return
        val c = cards.removeAt(index)
        cards.add(c.copy(status = "repeat"))
        repeat++
        scope.launch(Dispatchers.IO) { CardStorage.updateStatus(context, c.word, "repeat") }
    }

    fun shuffle() {
        val list = cards.shuffled()
        cards.clear()
        cards.addAll(list)
        index = 0
        Toast.makeText(context, "Shuffled", Toast.LENGTH_SHORT).show()
    }

    // sensors are only on while this screen is visible,
    // registered in ON_RESUME and removed in ON_PAUSE so they don't drain the battery
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
        val accelerometer = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        val proximity = sensorManager.getDefaultSensor(Sensor.TYPE_PROXIMITY)
        val light = sensorManager.getDefaultSensor(Sensor.TYPE_LIGHT)
        if (light == null) Log.w("techtech", "no light sensor, dark mode won't switch")
        if (accelerometer == null) Log.w("techtech", "no accelerometer, tilt and shake won't work")
        if (proximity == null) Log.w("techtech", "no proximity sensor, phone to ear won't work")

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
                        if (x < -7) {
                            tilted = true
                            markLearned()
                        } else if (x > 7) {
                            tilted = true
                            markRepeat()
                        }
                    }
                    if (abs(x) < 3) tilted = false
                }

                if (event.sensor.type == Sensor.TYPE_LIGHT) {
                    onLightChanged(event.values[0])
                }

                if (event.sensor.type == Sensor.TYPE_PROXIMITY) {
                    val near = event.values[0] < event.sensor.maximumRange
                    if (near && !wasNear && index < cards.size) {
                        speak(cards[index].word)
                    }
                    wasNear = near
                }
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
        }

        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                if (accelerometer != null) {
                    sensorManager.registerListener(listener, accelerometer, SensorManager.SENSOR_DELAY_UI)
                }
                if (proximity != null) {
                    sensorManager.registerListener(listener, proximity, SensorManager.SENSOR_DELAY_NORMAL)
                }
                if (light != null) {
                    sensorManager.registerListener(listener, light, SensorManager.SENSOR_DELAY_NORMAL)
                }
                Log.d("techtech", "sensors on")
            } else if (event == Lifecycle.Event.ON_PAUSE) {
                sensorManager.unregisterListener(listener)
                Log.d("techtech", "sensors off")
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)

        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            sensorManager.unregisterListener(listener)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = goBack) { Text("< Back") }
            Text(
                if (mode == "deck") topic else "Review all",
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
            if (index < cards.size) Text("${index + 1}/${cards.size}")
        }
        Text(
            "Swipe or tilt: right = learned, left = repeat. Shake = shuffle, phone to ear = listen",
            fontSize = 12.sp,
            color = Color.Gray
        )
        if (lux >= 0) {
            Text(
                "Light: " + lux.toInt() + " lx" + if (darkMode) " - dark mode for reading in the dark" else "",
                fontSize = 12.sp,
                color = Color.Gray
            )
        }
        Spacer(Modifier.height(8.dp))

        if (!loaded) {
            Text("Loading...")
        } else if (cards.isEmpty()) {
            Text("No cards yet, go back and save some first")
        } else if (index >= cards.size) {
            Text("Done!", fontSize = 28.sp, fontWeight = FontWeight.Bold)
            Text("Learned: $learned   Repeat: $repeat")
            Spacer(Modifier.height(16.dp))
            Button(onClick = { index = 0 }) { Text("Go again") }
            OutlinedButton(onClick = goBack) { Text("Back") }
        } else {
            val card = cards[index]

            // swipe: the card follows the finger, if it goes far enough it flies away
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            translationX = offsetX.value
                            rotationZ = offsetX.value / 40f
                        }
                        .pointerInput(index, cards.size) {
                            detectHorizontalDragGestures(
                                onDragEnd = {
                                    scope.launch {
                                        if (offsetX.value > swipeLimit) {
                                            offsetX.animateTo(size.width * 1.5f)
                                            markLearned()
                                        } else if (offsetX.value < -swipeLimit) {
                                            offsetX.animateTo(-size.width * 1.5f)
                                            markRepeat()
                                        } else {
                                            offsetX.animateTo(0f)
                                            return@launch
                                        }
                                        offsetX.snapTo(0f)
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

                // shows what will happen while you drag
                val progress = (abs(offsetX.value) / swipeLimit).coerceAtMost(1f)
                if (offsetX.value > 0) {
                    SwipeLabel("LEARNED", NeutralColor, progress, Modifier.align(Alignment.TopStart))
                } else if (offsetX.value < 0) {
                    SwipeLabel("REPEAT", SlangColor, progress, Modifier.align(Alignment.TopEnd))
                }
            }

            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { markRepeat() }, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Repeat")
                }
                Button(onClick = { markLearned() }, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Learned")
                }
            }

            Spacer(Modifier.height(8.dp))
            Surface(
                shape = RoundedCornerShape(16.dp),
                tonalElevation = 3.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(modifier = Modifier.padding(4.dp)) {
                    PanelButton(Icons.Default.PlayArrow, "Listen", Modifier.weight(1f)) { speak(card.word) }
                    PanelButton(Icons.AutoMirrored.Filled.List, "Shuffle", Modifier.weight(1f)) { shuffle() }
                    PanelButton(Icons.Default.Share, "Share", Modifier.weight(1f)) { shareCard(context, card) }
                    PanelButton(Icons.Default.Search, "YouGlish", Modifier.weight(1f)) { openYouGlish(context, card.word) }
                    PanelButton(Icons.Default.Edit, "Sentence", Modifier.weight(1f)) {
                        val intent = Intent(context, SentenceActivity::class.java)
                        intent.putExtra("word", card.word)
                        intent.putExtra("example", card.example1)
                        context.startActivity(intent)
                    }
                }
            }
        }
    }
}

@Composable
fun PanelButton(icon: ImageVector, label: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable { onClick() }
            .padding(vertical = 8.dp)
    ) {
        Icon(icon, contentDescription = label)
        Text(label, fontSize = 11.sp)
    }
}

@Composable
fun SwipeLabel(text: String, color: Color, alpha: Float, modifier: Modifier = Modifier) {
    Text(
        text,
        color = Color.White,
        fontWeight = FontWeight.Bold,
        modifier = modifier
            .padding(12.dp)
            .alpha(alpha)
            .background(color, RoundedCornerShape(8.dp))
            .padding(horizontal = 12.dp, vertical = 6.dp)
    )
}

fun shareCard(context: Context, card: WordCard) {
    var text = card.word + " " + card.transcription + " - " + card.meaning
    if (card.example1 != "") text += "\n\nExample: " + card.example1
    if (card.antiExample != "") text += "\nDon't say: " + card.antiExample
    text += "\n\n(from techtech app)"
    val sendIntent = Intent(Intent.ACTION_SEND)
    sendIntent.putExtra(Intent.EXTRA_TEXT, text)
    sendIntent.type = "text/plain"
    context.startActivity(Intent.createChooser(sendIntent, "Share card"))
}

fun openYouGlish(context: Context, word: String) {
    val url = "https://youglish.com/pronounce/" + Uri.encode(word) + "/english"
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    } catch (e: Exception) {
        Toast.makeText(context, "Can't open browser", Toast.LENGTH_SHORT).show()
    }
}

@Composable
fun WordCardView(card: WordCard) {
    val levelColor = when (card.level) {
        "formal" -> FormalColor
        "neutral" -> NeutralColor
        "informal" -> InformalColor
        else -> SlangColor
    }

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(card.word, fontSize = 30.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                Text(
                    card.level,
                    color = Color.White,
                    fontSize = 12.sp,
                    modifier = Modifier
                        .background(levelColor, RoundedCornerShape(12.dp))
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
            Text(card.transcription, color = Color.Gray)
            Spacer(Modifier.height(8.dp))
            Text(card.meaning, fontSize = 17.sp)

            // cards from the dictionary API don't always have examples or an anti-example
            if (card.example1 != "") {
                Spacer(Modifier.height(12.dp))
                Text("Examples", fontWeight = FontWeight.Bold)
                Text("1. " + card.example1)
                if (card.example2 != "") Text("2. " + card.example2)
            }

            if (card.antiExample != "") {
                Spacer(Modifier.height(12.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(AntiRed, RoundedCornerShape(8.dp))
                        .padding(10.dp)
                ) {
                    Text("Don't say it like this", fontWeight = FontWeight.Bold, color = SlangColor)
                    Text(card.antiExample, fontStyle = FontStyle.Italic, color = Color.Black)
                    Text(card.antiNote, fontSize = 13.sp, color = Color.DarkGray)
                }
            }
        }
    }
}
