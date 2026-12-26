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
import androidx.compose.material3.Text
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.tapas.redminote12.LocalLinkOpener

/** Sends users to the bot chat, which forwards their feedback to the owner. */
@Composable
fun SuggestScreen(botUsername: String, onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    val openLink = LocalLinkOpener.current
    Column(
        modifier = Modifier.fillMaxSize().statusBarsPadding().verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Suggestion box", style = MaterialTheme.typography.headlineLarge)
        Text("Found a bug or have an idea for the ROMs?")
        Text(
            "1. Tap the button below to open our Telegram bot.\n" +
                "2. Press Start.\n" +
                "3. Send /feedback and choose your ROM.\n" +
                "4. Write your feedback. It goes to the person who posted that ROM."
        )
        Button(
            enabled = botUsername.isNotBlank(),
            onClick = { openLink("https://t.me/$botUsername") },
            modifier = Modifier.fillMaxWidth()
        ) { Text("Send feedback in Telegram") }
        if (botUsername.isBlank()) Text("The suggestion box isn't ready yet.")
    }
}
