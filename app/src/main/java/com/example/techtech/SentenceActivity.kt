package com.example.techtech

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.techtech.ui.theme.AntiRed
import com.example.techtech.ui.theme.GoodGreen
import com.example.techtech.ui.theme.NeutralColor
import com.example.techtech.ui.theme.SlangColor
import com.example.techtech.ui.theme.TechtechTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class SentenceActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val cardId = intent.getLongExtra("card_id", 0)
        val word = intent.getStringExtra("word") ?: ""
        val example = intent.getStringExtra("example") ?: ""

        setContent {
            TechtechTheme {
                SentenceScreen(cardId, word, example, goBack = { finish() })
            }
        }
    }
}

@Composable
fun SentenceScreen(cardId: Long, word: String, example: String, goBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var sentence by remember { mutableStateOf("") }
    var checking by remember { mutableStateOf(false) }
    var problems by remember { mutableStateOf<List<String>?>(null) }
    var checkedOnline by remember { mutableStateOf(true) }
    var history by remember { mutableStateOf(listOf<SentenceAttempt>()) }

    LaunchedEffect(cardId) {
        history = withContext(Dispatchers.IO) { DBHelper.get(context).getSentences(cardId) }
    }

    Scaffold(topBar = { TopBar("My sentence", onBack = goBack) }) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
        ) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("Use this word in your own sentence:")
                    Text(word, fontSize = 30.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    if (example != "") {
                        Text("Example: $example", fontStyle = FontStyle.Italic, fontSize = 14.sp)
                    }
                }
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
                        val rules = SentenceChecker.check(text, word)
                        val online = withContext(Dispatchers.IO) { GrammarCheck.check(text) }
                        // languagetool already checks capital letters so dont show those twice
                        val result = if (online == null) rules else rules.filter { !it.contains("capital") } + online
                        checkedOnline = online != null
                        history = withContext(Dispatchers.IO) {
                            DBHelper.get(context).addSentence(cardId, text, result.size)
                            DBHelper.get(context).getSentences(cardId)
                        }
                        problems = result
                        checking = false
                    }
                },
                enabled = sentence.isNotBlank() && !checking,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp)
            ) {
                if (checking) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
                    Spacer(Modifier.width(8.dp))
                }
                Text("Check")
            }

            val p = problems
            if (p != null && !checking) {
                Spacer(Modifier.height(16.dp))
                ResultCard(p, checkedOnline)
            }

            if (history.isNotEmpty()) {
                Spacer(Modifier.height(24.dp))
                Text("Your earlier sentences", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                for (h in history) {
                    HistoryRow(h)
                }
            }
        }
    }
}

@Composable
fun HistoryRow(h: SentenceAttempt) {
    val date = SimpleDateFormat("d MMM, HH:mm", Locale.getDefault()).format(Date(h.createdAt))
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 6.dp)) {
        Column(modifier = Modifier.weight(1f)) {
            Text(h.text)
            Text(date, fontSize = 12.sp, color = Color.Gray)
        }
        Text(
            if (h.problems == 0) "OK" else "${h.problems} to fix",
            color = if (h.problems == 0) NeutralColor else SlangColor,
            fontWeight = FontWeight.Bold,
            fontSize = 13.sp
        )
    }
}

@Composable
fun ResultCard(problems: List<String>, online: Boolean) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = if (problems.isEmpty()) GoodGreen else AntiRed)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            if (problems.isEmpty()) {
                Text("Looks good!", color = NeutralColor, fontWeight = FontWeight.Bold, fontSize = 20.sp)
                Text("No mistakes found, nice one!", color = Color.Black)
            } else {
                Text("Things to fix:", fontWeight = FontWeight.Bold, color = SlangColor, fontSize = 18.sp)
                for (s in problems) {
                    Row(verticalAlignment = Alignment.Top, modifier = Modifier.padding(top = 4.dp)) {
                        Text("- ", color = Color.Black)
                        Text(s, color = Color.Black)
                    }
                }
            }
            Text(
                if (online) "Spelling and grammar checked with LanguageTool" else "No internet, only a basic check was done",
                fontSize = 12.sp,
                color = Color.DarkGray,
                modifier = Modifier.padding(top = 8.dp)
            )
        }
    }
}

// basic rules, used together with GrammarCheck (or alone when offline)
object SentenceChecker {

    fun check(sentence: String, word: String): List<String> {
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
