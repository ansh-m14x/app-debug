package com.tapas.redminote12.ui.suggest

import android.net.Uri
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.tapas.redminote12.LocalLinkOpener

/** Opens the bot chat with the message filled in; Telegram supplies the real username. */
@Composable
fun SuggestScreen(botUsername: String, onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    val openLink = LocalLinkOpener.current
    var message by rememberSaveable { mutableStateOf("") }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        TextButton(onClick = onBack) { Text("Back") }
        Text("Suggestion box", style = MaterialTheme.typography.headlineSmall)
        OutlinedTextField(
            value = message,
            onValueChange = { message = it.take(1000) },
            label = { Text("Bug or idea to improve the ROMs") },
            minLines = 5,
            modifier = Modifier.fillMaxWidth()
        )
        Button(
            enabled = botUsername.isNotBlank() && message.isNotBlank(),
            onClick = { openLink("https://t.me/$botUsername?text=${Uri.encode(message.trim())}") }
        ) { Text("Continue in Telegram") }
        Text(
            if (botUsername.isBlank()) "The suggestion box isn't ready yet."
            else "In Telegram, press Start if asked, then send your message."
        )
    }
}
