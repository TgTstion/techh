package com.example.techtech

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import androidx.lifecycle.lifecycleScope
import com.example.techtech.ui.theme.TechtechTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

const val OWN_WORDS = "My own words"

class LibraryActivity : ComponentActivity() {

    private val decks = mutableStateOf<List<Deck>?>(null) // null = still loading

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            TechtechTheme {
                LibraryScreen(decks.value, onChanged = { loadDecks() }, goBack = { finish() })
            }
        }
    }

    override fun onResume() {
        super.onResume()
        loadDecks()
    }

    private fun loadDecks() {
        lifecycleScope.launch {
            decks.value = withContext(Dispatchers.IO) { DBHelper.get(this@LibraryActivity).getDecks() }
        }
    }
}

@Composable
fun LibraryScreen(decks: List<Deck>?, onChanged: () -> Unit, goBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }

    var openDeck by remember { mutableStateOf<Long?>(null) }
    var deckToDelete by remember { mutableStateOf<Deck?>(null) }
    var showAddDialog by remember { mutableStateOf(false) }

    Scaffold(
        topBar = { TopBar("My decks", onBack = goBack) },
        snackbarHost = { SnackbarHost(snackbar) },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { showAddDialog = true },
                icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                text = { Text("Add word") }
            )
        }
    ) { innerPadding ->
        if (decks == null) {
            Text("Loading...", modifier = Modifier.padding(innerPadding).padding(16.dp))
        } else if (decks.isEmpty()) {
            Column(modifier = Modifier.padding(innerPadding)) {
                EmptyState("No decks yet.\nGenerate one on the main screen or add your own word.")
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 88.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(decks, key = { it.id }) { deck ->
                    DeckItem(
                        deck = deck,
                        expanded = openDeck == deck.id,
                        onExpand = { openDeck = if (openDeck == deck.id) null else deck.id },
                        onPractise = { openCards(context, "deck", deck.id, deck.topic) },
                        onDelete = { deckToDelete = deck },
                        onCardDeleted = { word ->
                            onChanged()
                            scope.launch { snackbar.showSnackbar("Deleted \"$word\"") }
                        }
                    )
                }
            }
        }
    }

    val d = deckToDelete
    if (d != null) {
        ConfirmDialog(
            title = "Delete deck?",
            text = "\"${d.topic}\" and all ${d.total} words in it will be deleted. This can't be undone.",
            confirmText = "Delete",
            onConfirm = {
                deckToDelete = null
                scope.launch {
                    withContext(Dispatchers.IO) { DBHelper.get(context).deleteDeck(d.id) }
                    onChanged()
                    snackbar.showSnackbar("Deck deleted")
                }
            },
            onDismiss = { deckToDelete = null }
        )
    }

    if (showAddDialog) {
        AddWordDialog(
            onDismiss = { showAddDialog = false },
            onAdd = { card ->
                showAddDialog = false
                scope.launch {
                    val added = withContext(Dispatchers.IO) { DBHelper.get(context).saveCards(OWN_WORDS, listOf(card)) }
                    onChanged()
                    snackbar.showSnackbar(if (added > 0) "Added \"${card.word}\"" else "\"${card.word}\" is already saved")
                }
            }
        )
    }
}

@Composable
fun DeckItem(
    deck: Deck,
    expanded: Boolean,
    onExpand: () -> Unit,
    onPractise: () -> Unit,
    onDelete: () -> Unit,
    onCardDeleted: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var words by remember { mutableStateOf(listOf<WordCard>()) }

    LaunchedEffect(expanded, deck.total) {
        if (expanded) {
            words = withContext(Dispatchers.IO) { DBHelper.get(context).getCards(deck.id) }
        }
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(deck.topic, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Text("${deck.learned} of ${deck.total} learned", fontSize = 14.sp, color = Color.Gray)
                }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Filled.Delete, contentDescription = "Delete deck", tint = Color.Gray)
                }
            }
            Spacer(Modifier.height(8.dp))
            LinearProgressIndicator(
                progress = { if (deck.total == 0) 0f else deck.learned.toFloat() / deck.total },
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.primaryContainer
            )
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 8.dp)) {
                TextButton(onClick = onExpand) {
                    Text(if (expanded) "Hide words" else "Show words")
                    Icon(
                        if (expanded) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
                        contentDescription = null
                    )
                }
                Spacer(Modifier.weight(1f))
                Button(onClick = onPractise, enabled = deck.total > 0) { Text("Practise") }
            }

            if (expanded) {
                for (w in words) {
                    HorizontalDivider()
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f).padding(vertical = 6.dp)) {
                            Text(w.word, fontWeight = FontWeight.Bold)
                            Text(w.meaning + " (" + w.status + ")", fontSize = 13.sp, color = Color.Gray)
                        }
                        IconButton(onClick = {
                            scope.launch {
                                withContext(Dispatchers.IO) { DBHelper.get(context).deleteCard(w.id) }
                                onCardDeleted(w.word)
                            }
                        }) {
                            Icon(Icons.Filled.Delete, contentDescription = "Delete word", tint = Color.Gray)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddWordDialog(onDismiss: () -> Unit, onAdd: (WordCard) -> Unit) {
    var word by remember { mutableStateOf("") }
    var meaning by remember { mutableStateOf("") }
    var example by remember { mutableStateOf("") }
    var level by remember { mutableStateOf("neutral") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add your own word") },
        text = {
            Column {
                OutlinedTextField(
                    value = word,
                    onValueChange = { if (it.length <= 40) word = it },
                    label = { Text("Word or phrase") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = meaning,
                    onValueChange = { if (it.length <= 100) meaning = it },
                    label = { Text("Meaning") }
                )
                OutlinedTextField(
                    value = example,
                    onValueChange = { if (it.length <= 150) example = it },
                    label = { Text("Example (optional)") }
                )
                Spacer(Modifier.height(8.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (l in listOf("formal", "neutral", "informal", "slang")) {
                        FilterChip(selected = level == l, onClick = { level = l }, label = { Text(l) })
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onAdd(
                        WordCard(
                            word = word.trim(),
                            transcription = "",
                            meaning = meaning.trim(),
                            level = level,
                            example1 = example.trim(),
                            example2 = "",
                            antiExample = "",
                            antiNote = "",
                            topic = OWN_WORDS
                        )
                    )
                },
                enabled = word.isNotBlank() && meaning.isNotBlank()
            ) { Text("Add") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
