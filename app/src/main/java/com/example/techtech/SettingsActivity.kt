package com.example.techtech

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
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
import com.example.techtech.ui.theme.SlangColor
import com.example.techtech.ui.theme.TechtechTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class SettingsActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val version = packageManager.getPackageInfo(packageName, 0).versionName ?: ""
        setContent {
            TechtechTheme {
                SettingsScreen(version, goBack = { finish() })
            }
        }
    }
}

@Composable
fun SettingsScreen(version: String, goBack: () -> Unit) {
    val context = LocalContext.current
    val sp = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }

    var gestures by remember { mutableStateOf(sp.getBoolean("gestures", true)) }
    var earSpeak by remember { mutableStateOf(sp.getBoolean("ear_speak", true)) }
    var tilt by remember { mutableFloatStateOf(sp.getFloat("tilt", 7f)) }
    var voice by remember { mutableStateOf(sp.getString("voice", "UK") ?: "UK") }
    var batterySaver by remember { mutableStateOf(sp.getBoolean("battery_saver", true)) }
    var showReset by remember { mutableStateOf(false) }

    Scaffold(
        topBar = { TopBar("Settings", onBack = goBack) },
        snackbarHost = { SnackbarHost(snackbar) }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SettingsGroup("Practice") {
                SwitchRow("Motion gestures", "Tilt and shake to control the cards", gestures) {
                    gestures = it
                    sp.edit().putBoolean("gestures", it).apply()
                }
                SwitchRow("Speak when phone is at your ear", "Uses the proximity sensor", earSpeak) {
                    earSpeak = it
                    sp.edit().putBoolean("ear_speak", it).apply()
                }
                Text("How far to tilt: " + if (tilt < 6.5f) "a little" else if (tilt < 8f) "normal" else "a lot")
                Slider(
                    value = tilt,
                    onValueChange = { tilt = it },
                    onValueChangeFinished = { sp.edit().putFloat("tilt", tilt).apply() },
                    valueRange = 5f..9f,
                    enabled = gestures
                )
            }

            SettingsGroup("Voice") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (v in listOf("UK", "US")) {
                        FilterChip(
                            selected = voice == v,
                            onClick = {
                                voice = v
                                sp.edit().putString("voice", v).apply()
                            },
                            label = { Text("$v English") }
                        )
                    }
                }
            }

            SettingsGroup("Battery") {
                SwitchRow("Battery saver", "Slower sensor updates when battery is under 15%", batterySaver) {
                    batterySaver = it
                    sp.edit().putBoolean("battery_saver", it).apply()
                }
            }

            SettingsGroup("Data") {
                Text("All decks, words and sentences are saved only on this phone.", fontSize = 14.sp)
                Spacer(Modifier.height(8.dp))
                OutlinedButton(onClick = { showReset = true }) {
                    Text("Delete all my words", color = SlangColor)
                }
            }

            SettingsGroup("About") {
                Text("techtech $version")
                TextButton(onClick = {
                    // example address, only for the demo
                    val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:feedback@techtech.example"))
                        .putExtra(Intent.EXTRA_SUBJECT, "techtech feedback")
                    try {
                        context.startActivity(intent)
                    } catch (e: Exception) {
                        scope.launch { snackbar.showSnackbar("No email app found") }
                    }
                }) {
                    Text("Send feedback")
                }
            }
        }
    }

    if (showReset) {
        ConfirmDialog(
            title = "Delete everything?",
            text = "All decks, words, progress and sentences will be deleted from this phone. This can't be undone.",
            confirmText = "Delete all",
            onConfirm = {
                showReset = false
                scope.launch {
                    withContext(Dispatchers.IO) { DBHelper.get(context).resetAll() }
                    snackbar.showSnackbar("All words deleted")
                }
            },
            onDismiss = { showReset = false }
        )
    }
}

@Composable
fun SettingsGroup(title: String, content: @Composable ColumnScope.() -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(title, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.height(8.dp))
            content()
        }
    }
}

@Composable
fun SwitchRow(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 4.dp)) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title)
            Text(subtitle, fontSize = 13.sp, color = Color.Gray)
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
