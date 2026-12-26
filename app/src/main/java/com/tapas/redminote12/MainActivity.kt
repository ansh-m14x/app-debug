package com.tapas.redminote12

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.lifecycleScope
import com.tapas.redminote12.notify.CheckWorker
import com.tapas.redminote12.notify.Notifier
import com.tapas.redminote12.ui.feed.FeedUiState
import com.tapas.redminote12.update.Updater
import kotlinx.coroutines.launch
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Home
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.tapas.redminote12.ui.settings.SettingsScreen
import com.tapas.redminote12.ui.suggest.SuggestScreen
import com.tapas.redminote12.ui.support.SupportScreen
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import com.tapas.redminote12.ui.feed.FeedScreen
import com.tapas.redminote12.ui.feed.FeedViewModel
import com.tapas.redminote12.ui.theme.RedmiNote12Theme

/** Lets composables ask the activity to open a URL without holding a Context reference. */
val LocalLinkOpener = staticCompositionLocalOf<(String) -> Unit> {
    { /* no-op default */ }
}

class MainActivity : ComponentActivity() {

    private val viewModel: FeedViewModel by viewModels()

    private val askNotifications =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) {}

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        CheckWorker.schedule(applicationContext)
        if (Build.VERSION.SDK_INT >= 33 && savedInstanceState == null) {
            askNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        // Every load (opening the app or Refresh) announces posts not seen before.
        lifecycleScope.launch {
            viewModel.uiState.collect {
                if (it is FeedUiState.Loaded) Notifier.onPosts(applicationContext, it.posts)
            }
        }
        val openSettings = intent.getBooleanExtra(Notifier.OPEN_SETTINGS, false)
        // Stops Android adding its own light backing behind the navigation buttons.
        if (Build.VERSION.SDK_INT >= 29) window.isNavigationBarContrastEnforced = false
        setContent {
            RedmiNote12Theme {
                CompositionLocalProvider(LocalLinkOpener provides ::openLink) {
                    var tab by rememberSaveable { mutableStateOf(0) }
                    val tabs = listOf(
                        "Updates" to Icons.Filled.Home,
                        "Suggest" to Icons.Filled.Email,
                        "Support" to Icons.Filled.Favorite
                    )
                    var showSettings by rememberSaveable { mutableStateOf(openSettings) }
                    var update by rememberSaveable { mutableStateOf<String?>(null) }
                    var checked by rememberSaveable { mutableStateOf(false) }
                    LaunchedEffect(Unit) {
                        if (checked) return@LaunchedEffect
                        checked = true
                        runCatching { Updater.check() }.getOrNull()?.let {
                            Notifier.onUpdate(applicationContext, it.version)
                            if (!openSettings) update = it.version
                        }
                    }
                    update?.let { version ->
                        AlertDialog(
                            onDismissRequest = { update = null },
                            title = { Text("Update available") },
                            text = { Text("Version $version is ready to install.") },
                            confirmButton = {
                                TextButton(onClick = { update = null; showSettings = true }) { Text("Update") }
                            },
                            dismissButton = {
                                TextButton(onClick = { update = null }) { Text("Later") }
                            }
                        )
                    }
                    Scaffold(
                        contentWindowInsets = WindowInsets(0, 0, 0, 0),
                        bottomBar = {
                            NavigationBar {
                                tabs.forEachIndexed { index, (label, icon) ->
                                    NavigationBarItem(
                                        selected = tab == index,
                                        onClick = { tab = index; showSettings = false },
                                        icon = { Icon(icon, contentDescription = null) },
                                        label = { Text(label) }
                                    )
                                }
                            }
                        }
                    ) { padding ->
                        Box(Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding)) {
                            when {
                                showSettings -> SettingsScreen(onBack = { showSettings = false })
                                tab == 0 -> FeedScreen(viewModel, onSettings = { showSettings = true })
                                tab == 1 -> SuggestScreen(viewModel.botUsername, onBack = { tab = 0 })
                                else -> SupportScreen(onBack = { tab = 0 })
                            }
                        }
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.refresh()
    }

    private fun openLink(url: String) {
        runCatching {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        }
    }
}
