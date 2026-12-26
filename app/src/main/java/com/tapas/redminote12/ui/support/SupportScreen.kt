package com.tapas.redminote12.ui.support

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.tapas.redminote12.LocalLinkOpener

private class Developer(
    val name: String,
    val role: String,
    val links: List<Pair<String, String>>,
    val donate: String
)

private val me = Developer(
    name = "Ansh-m14x",
    role = "Lead developer of the app\nWorking developer for tapas/topaz",
    links = listOf(
        "GitHub: ansh-m14x" to "https://github.com/ansh-m14x",
        "Telegram: @Ansh_m14x" to "https://t.me/Ansh_m14x"
    ),
    donate = "https://t.me/ServerHive_bot?start=dev_JSM886"
)

private val others = listOf(
    Developer(
        name = "Dyatz-Snezhnaya",
        role = "Developer for tapas/topaz",
        links = listOf("GitHub: Codename-riho" to "https://github.com/Codename-riho"),
        donate = "https://t.me/ServerHive_bot?start=dev_6TV7YV"
    ),
    Developer(
        name = "𝗥𝗮𝗺𝟭𝗻",
        role = "Developer for tapas/topaz",
        links = listOf("Telegram: @tapaslover" to "https://t.me/tapaslover"),
        donate = "https://t.me/ServerHive_bot?start=dev_LF4WWD"
    )
)

@Composable
fun SupportScreen(onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    Column(
        modifier = Modifier.fillMaxSize().statusBarsPadding()
            .verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text("Support", style = MaterialTheme.typography.headlineLarge)
        Text("About me", style = MaterialTheme.typography.titleLarge)
        DeveloperCard(me)
        Text("Other developers for tapas/topaz", style = MaterialTheme.typography.titleLarge)
        others.forEach { DeveloperCard(it) }
    }
}

@Composable
private fun DeveloperCard(developer: Developer) {
    val openLink = LocalLinkOpener.current
    ElevatedCard(modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large) {
        Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(developer.name, style = MaterialTheme.typography.headlineSmall)
            Text(developer.role, style = MaterialTheme.typography.bodyMedium)
            developer.links.forEach { (label, url) ->
                OutlinedButton(onClick = { openLink(url) }, modifier = Modifier.fillMaxWidth()) { Text(label) }
            }
            Button(onClick = { openLink(developer.donate) }, modifier = Modifier.fillMaxWidth()) {
                Text("Donate")
            }
        }
    }
}
