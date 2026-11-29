package com.example.techtech

import android.Manifest
import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.lifecycleScope
import com.example.techtech.ui.theme.TechtechTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {

    var savedCount = mutableIntStateOf(0)
    // topics of the saved cards, newest first, shown in the suggestions
    var recentTopics = mutableStateListOf<String>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            TechtechTheme {
                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    GenerateScreen(
                        savedCount = savedCount.intValue,
                        recentTopics = recentTopics,
                        onSaved = { loadCount() },
                        modifier = Modifier.padding(innerPadding)
                    )
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        loadCount() // so the number is right after coming back from the cards
    }

    fun loadCount() {
        lifecycleScope.launch(Dispatchers.IO) {
            val cards = CardStorage.load(this@MainActivity)
            val topics = cards.map { it.topic }.filter { it != "" }.reversed().distinct()
            Log.d("techtech", "saved cards: ${cards.size}, topics: $topics")
            withContext(Dispatchers.Main) {
                savedCount.intValue = cards.size
                recentTopics.clear()
                recentTopics.addAll(topics)
            }
        }
    }
}

// the first three have hand written decks, the others are loaded from the API
val popularTopics = listOf(
    "DevOps terms", "Dublin pub slang", "Gaming chat",
    "Shop", "Food", "Travel", "Football", "Music", "Weather", "Job interview", "Movies", "Health"
)

@Composable
fun MenuHeader(text: String) {
    Text(
        text,
        fontSize = 12.sp,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 16.dp, top = 8.dp, bottom = 4.dp)
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GenerateScreen(
    savedCount: Int,
    recentTopics: List<String>,
    onSaved: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var topic by remember { mutableStateOf("") }
    var count by remember { mutableFloatStateOf(5f) }
    var loading by remember { mutableStateOf(false) }
    val cards = remember { mutableStateListOf<WordCard>() }
    val checked = remember { mutableStateListOf<String>() }
    var savedTopic by remember { mutableStateOf("") }

    fun generate(t: String) {
        scope.launch {
            loading = true
            try {
                val result = withContext(Dispatchers.IO) { WordApi.generateDeck(t, count.toInt()) }
                if (result.isEmpty()) {
                    Toast.makeText(context, "No words found, try another topic", Toast.LENGTH_SHORT).show()
                }
                cards.clear()
                cards.addAll(result)
                checked.clear()
                for (c in result) checked.add(c.word)
            } catch (e: Exception) {
                Log.e("techtech", "generate failed", e)
                Toast.makeText(context, "Can't load words, check the internet connection", Toast.LENGTH_LONG).show()
            }
            loading = false
        }
    }

    fun nearMe() {
        scope.launch {
            loading = true
            val place = withContext(Dispatchers.IO) {
                try {
                    val location = LocationHelper.getLocation(context)
                    if (location == null) null else LocationHelper.getPlace(context, location)
                } catch (e: Exception) {
                    Log.e("techtech", "location failed", e)
                    null
                }
            }
            loading = false
            if (place == null) {
                Toast.makeText(context, "Can't find where you are, type a topic instead", Toast.LENGTH_LONG).show()
            } else {
                Log.d("techtech", "location: ${place.city}, ${place.country}")
                Toast.makeText(context, "You're in ${place.city}", Toast.LENGTH_SHORT).show()
                topic = LocationHelper.topicFor(place)
                generate(topic)
            }
        }
    }

    val locationPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        if (result.values.any { it }) {
            nearMe()
        } else {
            Toast.makeText(context, "Location permission is needed for Near me", Toast.LENGTH_SHORT).show()
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        Text(
            stringResource(R.string.app_name),
            fontSize = 32.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary
        )
        Text(stringResource(R.string.tagline))
        Spacer(Modifier.height(16.dp))

        // dropdown with topics under the text field, works like a filter while you type
        var menuOpen by remember { mutableStateOf(false) }
        val typed = topic.trim()
        fun matches(t: String) = typed == "" || t.contains(typed, ignoreCase = true)
        val yourTopics = recentTopics.filter { matches(it) }
        val popular = popularTopics.filter { matches(it) && yourTopics.none { y -> y.equals(it, ignoreCase = true) } }

        ExposedDropdownMenuBox(
            expanded = menuOpen,
            onExpandedChange = { menuOpen = it }
        ) {
            OutlinedTextField(
                value = topic,
                onValueChange = {
                    topic = it
                    menuOpen = true
                },
                label = { Text("Topic") },
                placeholder = { Text("e.g. shop, football, Dublin slang") },
                singleLine = true,
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = menuOpen) },
                modifier = Modifier
                    .menuAnchor(MenuAnchorType.PrimaryEditable)
                    .fillMaxWidth()
            )
            ExposedDropdownMenu(
                expanded = menuOpen,
                onDismissRequest = { menuOpen = false }
            ) {
                DropdownMenuItem(
                    text = { Text("Near me") },
                    leadingIcon = { Icon(Icons.Default.LocationOn, contentDescription = null) },
                    onClick = {
                        menuOpen = false
                        if (LocationHelper.hasPermission(context)) {
                            nearMe()
                        } else {
                            locationPermission.launch(
                                arrayOf(
                                    Manifest.permission.ACCESS_FINE_LOCATION,
                                    Manifest.permission.ACCESS_COARSE_LOCATION
                                )
                            )
                        }
                    }
                )
                if (yourTopics.isNotEmpty()) {
                    MenuHeader("Your topics")
                    for (t in yourTopics) {
                        DropdownMenuItem(
                            text = { Text(t) },
                            leadingIcon = { Icon(Icons.Default.Star, contentDescription = null) },
                            onClick = {
                                topic = t
                                menuOpen = false
                                generate(t)
                            }
                        )
                    }
                }
                if (popular.isNotEmpty()) {
                    MenuHeader("Popular")
                    for (t in popular) {
                        DropdownMenuItem(
                            text = { Text(t) },
                            onClick = {
                                topic = t
                                menuOpen = false
                                generate(t)
                            }
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(8.dp))

        Text("Number of words: " + count.toInt())
        Slider(
            value = count,
            onValueChange = { count = it },
            valueRange = 3f..6f,
            steps = 2
        )

        Button(
            onClick = {
                val t = topic.trim()
                if (t.length < 2 || t.length > 40) {
                    Toast.makeText(context, "Topic must be 2-40 characters", Toast.LENGTH_SHORT).show()
                } else {
                    generate(t)
                }
            },
            enabled = !loading,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Generate")
        }

        if (loading) {
            CircularProgressIndicator(modifier = Modifier.padding(8.dp))
        }

        LazyColumn(modifier = Modifier.weight(1f)) {
            items(cards) { card ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            if (checked.contains(card.word)) checked.remove(card.word)
                            else checked.add(card.word)
                        }
                ) {
                    Checkbox(
                        checked = checked.contains(card.word),
                        onCheckedChange = {
                            if (it) checked.add(card.word) else checked.remove(card.word)
                        }
                    )
                    Column {
                        Text(card.word, fontWeight = FontWeight.Bold)
                        Text(card.meaning + " (" + card.level + ")", fontSize = 13.sp)
                    }
                }
                HorizontalDivider()
            }
        }

        if (cards.isNotEmpty()) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = {
                        val toSave = cards.filter { checked.contains(it.word) }
                        scope.launch {
                            val added = withContext(Dispatchers.IO) {
                                CardStorage.addCards(context, toSave)
                            }
                            Toast.makeText(context, "Saved $added cards", Toast.LENGTH_SHORT).show()
                            savedTopic = toSave[0].topic
                            onSaved()
                        }
                    },
                    enabled = checked.size > 0,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Save (" + checked.size + ")")
                }
                OutlinedButton(
                    onClick = {
                        val intent = Intent(context, CardsActivity::class.java)
                        intent.putExtra("mode", "deck")
                        intent.putExtra("topic", savedTopic)
                        context.startActivity(intent)
                    },
                    enabled = savedTopic != "",
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Practise deck")
                }
            }
        }

        OutlinedButton(
            onClick = {
                val intent = Intent(context, CardsActivity::class.java)
                intent.putExtra("mode", "all")
                context.startActivity(intent)
            },
            enabled = savedCount > 0,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Review all ($savedCount)")
        }
    }
}

@Preview(showBackground = true)
@Composable
fun GenerateScreenPreview() {
    TechtechTheme {
        GenerateScreen(savedCount = 3, recentTopics = listOf("Shop"), onSaved = {})
    }
}
