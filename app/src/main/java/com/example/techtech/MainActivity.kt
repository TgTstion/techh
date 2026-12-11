package com.example.techtech

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.example.techtech.ui.theme.TechtechTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {

    private val savedCount = mutableIntStateOf(0)
    private val learnedCount = mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            TechtechTheme {
                MainScreen(
                    savedCount = savedCount.intValue,
                    learnedCount = learnedCount.intValue,
                    onSaved = { loadStats() }
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        loadStats()
    }

    private fun loadStats() {
        lifecycleScope.launch {
            val stats = withContext(Dispatchers.IO) { DBHelper.get(this@MainActivity).getStats() }
            savedCount.intValue = stats.first
            learnedCount.intValue = stats.second
        }
    }
}

fun openCards(context: Context, mode: String, deckId: Long = 0, title: String = "") {
    context.startActivity(
        Intent(context, CardsActivity::class.java)
            .putExtra("mode", mode)
            .putExtra("deck_id", deckId)
            .putExtra("title", title)
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MainScreen(savedCount: Int, learnedCount: Int, onSaved: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }

    var topic by remember { mutableStateOf("") }
    var count by remember { mutableFloatStateOf(5f) }
    var loading by remember { mutableStateOf(false) }
    var deckName by remember { mutableStateOf("") }
    val generated = remember { mutableStateListOf<WordCard>() }
    val checked = remember { mutableStateListOf<String>() }
    var topicNames by remember { mutableStateOf(listOf<String>()) }
    var locating by remember { mutableStateOf(false) }
    var nearTopics by remember { mutableStateOf(listOf<String>()) }
    var placeName by remember { mutableStateOf("") }

    fun findNearMe() {
        scope.launch {
            locating = true
            val place = LocationHelper.getPlace(context)
            locating = false
            if (place == null) {
                nearTopics = listOf("Travel & airport")
                placeName = ""
                snackbar.showSnackbar("Couldn't find your city, is location turned on?")
            } else {
                nearTopics = LocationHelper.topicsFor(place)
                placeName = listOf(place.city, place.country).filter { it != "" }.joinToString(", ")
            }
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) findNearMe()
        else scope.launch { snackbar.showSnackbar("No location permission, you can still type a topic") }
    }

    LaunchedEffect(Unit) {
        topicNames = withContext(Dispatchers.IO) { WordBank.getTopics(context).map { it.name } }
    }

    Scaffold(
        topBar = {
            TopBar(title = "techtech") {
                IconButton(onClick = { context.startActivity(Intent(context, LibraryActivity::class.java)) }) {
                    Icon(Icons.AutoMirrored.Filled.List, contentDescription = "My decks")
                }
                IconButton(onClick = { context.startActivity(Intent(context, SettingsActivity::class.java)) }) {
                    Icon(Icons.Filled.Settings, contentDescription = "Settings")
                }
            }
        },
        snackbarHost = { SnackbarHost(snackbar) }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
                ) {
                    Column(modifier = Modifier.padding(20.dp)) {
                        Text("Learn words in real context", fontSize = 20.sp, fontWeight = FontWeight.Bold)
                        Text(
                            if (savedCount == 0) "Pick a topic below to make your first deck"
                            else "$savedCount words saved, $learnedCount learned",
                            modifier = Modifier.padding(top = 4.dp)
                        )
                        Spacer(Modifier.height(12.dp))
                        Button(onClick = { openCards(context, "all") }, enabled = savedCount > 0) {
                            Text("Review all words")
                        }
                    }
                }
            }

            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("New deck", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(
                            value = topic,
                            onValueChange = { if (it.length <= 40) topic = it },
                            label = { Text("Topic") },
                            placeholder = { Text("e.g. DevOps terms, pub slang") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            for (name in topicNames) {
                                FilterChip(
                                    selected = topic == name,
                                    onClick = { topic = name },
                                    label = { Text(name) }
                                )
                            }
                        }
                        OutlinedButton(
                            onClick = {
                                val ok = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) ==
                                        PackageManager.PERMISSION_GRANTED
                                if (ok) findNearMe() else permissionLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
                            },
                            enabled = !locating
                        ) {
                            Icon(Icons.Filled.LocationOn, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text(if (locating) "Finding you..." else "Words near me")
                        }
                        if (nearTopics.isNotEmpty()) {
                            Text(
                                if (placeName != "") "Near you ($placeName):" else "Suggested:",
                                fontSize = 13.sp,
                                color = Color.Gray
                            )
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                for (n in nearTopics) {
                                    FilterChip(selected = topic == n, onClick = { topic = n }, label = { Text(n) })
                                }
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Text("Number of words: ${count.toInt()}")
                        Slider(value = count, onValueChange = { count = it }, valueRange = 3f..8f, steps = 4)

                        Button(
                            onClick = {
                                val t = topic.trim()
                                if (t.length < 2) {
                                    scope.launch { snackbar.showSnackbar("Type a topic first") }
                                } else {
                                    scope.launch {
                                        loading = true
                                        val found = withContext(Dispatchers.IO) {
                                            WordBank.findTopic(WordBank.getTopics(context), t)
                                        }
                                        val saved = withContext(Dispatchers.IO) { DBHelper.get(context).savedWords() }
                                        val result: List<WordCard>
                                        val name: String
                                        if (found != null) {
                                            result = WordBank.pickWords(found, count.toInt(), saved)
                                            name = found.name
                                        } else {
                                            // not in our word bank, get words from the internet
                                            name = t.replaceFirstChar { it.uppercase() }
                                            result = OnlineWords.generate(name, count.toInt(), saved)
                                        }
                                        generated.clear()
                                        generated.addAll(result)
                                        checked.clear()
                                        checked.addAll(result.map { it.word })
                                        deckName = name
                                        loading = false
                                        if (result.isEmpty() && found != null) {
                                            snackbar.showSnackbar("You already saved all words from $name!")
                                        } else if (result.isEmpty()) {
                                            snackbar.showSnackbar("Couldn't get words for \"$t\", check your internet or try another topic")
                                        }
                                    }
                                }
                            },
                            enabled = !loading,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            if (loading) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    color = Color.White,
                                    strokeWidth = 2.dp
                                )
                                Spacer(Modifier.width(8.dp))
                            }
                            Text("Generate deck")
                        }
                    }
                }
            }

            if (generated.isNotEmpty()) {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "$deckName - pick your words (${checked.size}/${generated.size})",
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = {
                            if (checked.size == generated.size) checked.clear()
                            else {
                                checked.clear()
                                checked.addAll(generated.map { it.word })
                            }
                        }) {
                            Text(if (checked.size == generated.size) "None" else "All")
                        }
                    }
                }

                items(generated, key = { it.word }) { card ->
                    GeneratedRow(
                        card = card,
                        isChecked = checked.contains(card.word),
                        onToggle = {
                            if (checked.contains(card.word)) checked.remove(card.word) else checked.add(card.word)
                        }
                    )
                }

                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { generated.clear() }, modifier = Modifier.weight(1f)) {
                            Text("Clear")
                        }
                        Button(
                            onClick = {
                                val toSave = generated.filter { checked.contains(it.word) }
                                scope.launch {
                                    val db = DBHelper.get(context)
                                    val added = withContext(Dispatchers.IO) { db.saveCards(deckName, toSave) }
                                    val deckId = withContext(Dispatchers.IO) { db.getDeckId(deckName) }
                                    val name = deckName
                                    generated.clear()
                                    onSaved()
                                    val res = snackbar.showSnackbar(
                                        "Saved $added new words to $name",
                                        actionLabel = "Practise"
                                    )
                                    if (res == SnackbarResult.ActionPerformed) {
                                        openCards(context, "deck", deckId, name)
                                    }
                                }
                            },
                            enabled = checked.isNotEmpty(),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Save (${checked.size})")
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun GeneratedRow(card: WordCard, isChecked: Boolean, onToggle: () -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onToggle() },
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(8.dp)) {
            Checkbox(checked = isChecked, onCheckedChange = { onToggle() })
            Column(modifier = Modifier.weight(1f)) {
                Text(card.word, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                Text(card.meaning, fontSize = 14.sp, color = Color.Gray)
            }
            LevelBadge(card.level)
        }
    }
}
