package com.tapas.redminote12

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.tapas.redminote12.ui.settings.SettingsScreen
import com.tapas.redminote12.ui.suggest.SuggestScreen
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

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            RedmiNote12Theme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    CompositionLocalProvider(LocalLinkOpener provides ::openLink) {
                        var showSettings by rememberSaveable { mutableStateOf(false) }
                        var showSuggest by rememberSaveable { mutableStateOf(false) }
                        if (showSuggest) {
                            SuggestScreen(viewModel.botUsername, onBack = { showSuggest = false })
                        } else if (showSettings) {
                            SettingsScreen(onBack = { showSettings = false })
                        } else {
                            FeedScreen(
                                viewModel,
                                onSettings = { showSettings = true },
                                onSuggest = { showSuggest = true }
                            )
                        }
                    }
                }
            }
        }
    }

    private fun openLink(url: String) {
        runCatching {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        }
    }
}
