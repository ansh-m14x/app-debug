package com.tapas.redminote12.ui.feed

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.layout.ContentScale
import coil.compose.AsyncImage
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.tapas.redminote12.LocalLinkOpener
import com.tapas.redminote12.R
import com.tapas.redminote12.model.Post
import java.text.DateFormat
import java.util.Date

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FeedScreen(viewModel: FeedViewModel, onSettings: () -> Unit) {
    val state by viewModel.uiState.collectAsState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResourceCompat(R.string.feed_title)) },
                actions = {
                    IconButton(onClick = onSettings) {
                        Icon(Icons.Filled.Settings, contentDescription = "Settings")
                    }
                    IconButton(onClick = { viewModel.refresh() }) {
                        Icon(Icons.Filled.Refresh, contentDescription = "Refresh")
                    }
                }
            )
        }
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize().padding(padding)) {
            when (val s = state) {
                is FeedUiState.Loading -> CircularProgressIndicator(
                    modifier = Modifier.align(Alignment.Center)
                )

                is FeedUiState.Error -> Text(
                    text = stringResourceCompat(R.string.error_generic),
                    modifier = Modifier.align(Alignment.Center).padding(24.dp)
                )

                is FeedUiState.Loaded -> {
                    if (s.posts.isEmpty()) {
                        Text(
                            text = stringResourceCompat(R.string.empty_feed),
                            modifier = Modifier.align(Alignment.Center).padding(24.dp)
                        )
                    } else {
                        PostList(posts = s.posts, onEndReached = viewModel::loadOlder)
                    }
                }
            }
        }
    }
}

@Composable
private fun PostList(posts: List<Post>, onEndReached: () -> Unit) {
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(posts, key = { it.id }) { post ->
            PostCard(post)
        }
        // Composed only when scrolled into view; keyed so it fires again after each page.
        item(key = "older-${posts.size}") {
            LaunchedEffect(Unit) { onEndReached() }
        }
    }
}

@Composable
private fun PostCard(post: Post) {
    val openLink = LocalLinkOpener.current
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = formatTimestamp(post.timestampEpochSeconds),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary
            )
            post.photos.forEach { photo ->
                AsyncImage(
                    model = photo,
                    contentDescription = "Post photo",
                    contentScale = ContentScale.FillWidth,
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                )
            }
            if (post.text.isNotBlank()) {
                Text(
                    text = post.text,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }
            if (post.links.isNotEmpty()) {
                Column(modifier = Modifier.padding(top = 12.dp)) {
                    post.links.forEachIndexed { index, link ->
                        Button(
                            onClick = { openLink(link.url) },
                            modifier = Modifier.padding(top = if (index == 0) 0.dp else 8.dp)
                        ) {
                            Text(link.label, fontWeight = FontWeight.Medium)
                        }
                    }
                }
            }
        }
    }
}

private fun formatTimestamp(epochSeconds: Long): String =
    DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)
        .format(Date(epochSeconds * 1000))

// Small helper so this file doesn't need a @Composable context import juggle
// in every call site; kept local to this screen.
@Composable
private fun stringResourceCompat(id: Int): String =
    androidx.compose.ui.res.stringResource(id)
