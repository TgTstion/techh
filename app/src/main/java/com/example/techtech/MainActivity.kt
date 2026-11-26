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
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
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

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            TechtechTheme {
                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    GenerateScreen(
                        savedCount = savedCount.intValue,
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
            val n = CardStorage.load(this@MainActivity).size
            Log.d("techtech", "saved cards: $n")
            savedCount.intValue = n
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GenerateScreen(savedCount: Int, onSaved: () -> Unit, modifier: Modifier = Modifier) {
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

        OutlinedTextField(
            value = topic,
            onValueChange = { topic = it },
            label = { Text("Topic") },
            placeholder = { Text("e.g. DevOps terms") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AssistChip(onClick = { topic = "DevOps terms" }, label = { Text("DevOps terms") })
            AssistChip(onClick = { topic = "Dublin pub slang" }, label = { Text("Dublin pub slang") })
            AssistChip(onClick = { topic = "Gaming chat" }, label = { Text("Gaming chat") })
            AssistChip(
                onClick = {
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
                },
                enabled = !loading,
                label = { Text("Near me") }
            )
        }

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
        GenerateScreen(savedCount = 3, onSaved = {})
    }
}
