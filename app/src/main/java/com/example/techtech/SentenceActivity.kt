package com.example.techtech

import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.techtech.ui.theme.NeutralColor
import com.example.techtech.ui.theme.SlangColor
import com.example.techtech.ui.theme.TechtechTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class SentenceActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val word = intent.getStringExtra("word") ?: ""
        val example = intent.getStringExtra("example") ?: ""

        setContent {
            TechtechTheme {
                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    SentenceScreen(word, example, { finish() }, Modifier.padding(innerPadding))
                }
            }
        }
    }
}

@Composable
fun SentenceScreen(word: String, example: String, goBack: () -> Unit, modifier: Modifier = Modifier) {
    val scope = rememberCoroutineScope()
    var sentence by remember { mutableStateOf("") }
    var checking by remember { mutableStateOf(false) }
    var problems by remember { mutableStateOf<List<String>?>(null) }
    var offline by remember { mutableStateOf(false) }

    Column(modifier = modifier.padding(16.dp)) {
        TextButton(onClick = goBack) { Text("< Back") }

        Text("Use this word in a sentence:")
        Text(word, fontSize = 30.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
        if (example != "") {
            Text("Example: $example", fontStyle = FontStyle.Italic, fontSize = 13.sp, color = Color.Gray)
        }

        Spacer(Modifier.height(16.dp))
        OutlinedTextField(
            value = sentence,
            onValueChange = { if (it.length <= 200) sentence = it },
            label = { Text("Your sentence") },
            minLines = 3,
            modifier = Modifier.fillMaxWidth()
        )

        Button(
            onClick = {
                scope.launch {
                    checking = true
                    val text = sentence.trim()
                    try {
                        val grammar = withContext(Dispatchers.IO) { GrammarApi.check(text) }
                        problems = SentenceChecker.checkWord(text, word) + grammar
                        offline = false
                    } catch (e: Exception) {
                        Log.e("techtech", "grammar check failed", e)
                        problems = SentenceChecker.check(text, word)
                        offline = true
                    }
                    checking = false
                }
            },
            enabled = sentence.isNotBlank() && !checking,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp)
        ) {
            Text("Check")
        }

        if (checking) {
            CircularProgressIndicator(modifier = Modifier.padding(8.dp))
        }

        val p = problems
        if (p != null && !checking) {
            Spacer(Modifier.height(12.dp))
            if (p.isEmpty()) {
                Text("Looks good!", color = NeutralColor, fontWeight = FontWeight.Bold, fontSize = 20.sp)
            } else {
                Text("Things to fix:", fontWeight = FontWeight.Bold)
                for (s in p) {
                    Text("- $s", color = SlangColor)
                }
            }
            if (offline) {
                Text(
                    "No internet, only the basic check was done",
                    fontSize = 12.sp,
                    color = Color.Gray,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }
        }
    }
}

// basic rules, used when there is no internet. the real grammar check is GrammarApi
object SentenceChecker {

    // is the word there and is the sentence long enough, the API can't check this
    fun checkWord(sentence: String, word: String): List<String> {
        val problems = mutableListOf<String>()
        val s = sentence.trim()

        // only check the start of the word so "deployed" is ok for "deploy"
        val start = word.lowercase().take(maxOf(3, word.length - 2))
        if (!s.lowercase().contains(start)) {
            problems.add("you didn't use \"$word\"")
        }
        if (s.split(" ").size < 4) {
            problems.add("too short, add more context")
        }
        return problems
    }

    fun check(sentence: String, word: String): List<String> {
        val problems = checkWord(sentence, word).toMutableList()
        val s = sentence.trim()

        if (s.isNotEmpty() && !s[0].isUpperCase()) {
            problems.add("start with a capital letter")
        }
        if (!s.endsWith(".") && !s.endsWith("!") && !s.endsWith("?")) {
            problems.add("put . ! or ? at the end")
        }
        if (s.contains(" i ") || s.startsWith("i ") || s.contains(" i'")) {
            problems.add("\"I\" is always a capital letter")
        }
        return problems
    }
}
