package com.tapas.redminote12.ui.suggest

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.tapas.redminote12.network.TelegramRepository
import kotlinx.coroutines.launch

@Composable
fun SuggestScreen(onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    val scope = rememberCoroutineScope()
    val repository = remember { TelegramRepository() }
    var username by rememberSaveable { mutableStateOf("") }
    var message by rememberSaveable { mutableStateOf("") }
    var status by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    val validName = Regex("@?\\w{4,32}").matches(username.trim())

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        TextButton(onClick = onBack) { Text("Back") }
        Text("Suggestion box", style = MaterialTheme.typography.headlineSmall)
        OutlinedTextField(
            value = username,
            onValueChange = { username = it },
            label = { Text("Your Telegram username") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = message,
            onValueChange = { message = it.take(1000) },
            label = { Text("Bug or idea to improve the ROMs") },
            minLines = 5,
            modifier = Modifier.fillMaxWidth()
        )
        Button(enabled = !busy && validName && message.isNotBlank(), onClick = {
            busy = true
            status = "Sending…"
            scope.launch {
                runCatching { repository.sendSuggestion(username.trim(), message.trim()) }
                    .onSuccess { code ->
                        status = when (code) {
                            200 -> "Sent. Thank you!"
                            429 -> "Please wait a minute before sending again."
                            else -> "Couldn't send (error $code)."
                        }
                        if (code == 200) message = ""
                    }
                    .onFailure { status = "Couldn't send: ${it.message}" }
                busy = false
            }
        }) { Text("Send") }
        Text(status)
    }
}
