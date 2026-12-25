package com.tapas.redminote12.ui.settings

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.tapas.redminote12.BuildConfig
import com.tapas.redminote12.update.Update
import com.tapas.redminote12.update.Updater
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var status by remember { mutableStateOf("") }
    var update by remember { mutableStateOf<Update?>(null) }
    var busy by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        TextButton(onClick = onBack) { Text("Back") }
        Text("Settings", style = MaterialTheme.typography.headlineSmall)
        Text("Installed version: ${BuildConfig.VERSION_NAME}")
        Button(enabled = !busy, onClick = {
            busy = true
            status = "Checking…"
            scope.launch {
                runCatching { Updater.check() }
                    .onSuccess {
                        update = it
                        status = if (it == null) "You're up to date" else "Version ${it.version} is available"
                    }
                    .onFailure { status = "Check failed: ${it.message}" }
                busy = false
            }
        }) { Text("Check for updates") }

        update?.let { found ->
            Button(enabled = !busy, onClick = {
                busy = true
                status = "Downloading…"
                scope.launch {
                    runCatching { Updater.install(context, Updater.download(context, found)) }
                        .onSuccess { status = "Confirm the install when Android asks" }
                        .onFailure { status = "Update failed: ${it.message}" }
                    busy = false
                }
            }) { Text("Download and install ${found.version}") }
        }
        Text(status)
    }
}
