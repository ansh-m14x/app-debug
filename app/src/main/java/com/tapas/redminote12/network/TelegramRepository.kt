package com.tapas.redminote12.network

import com.tapas.redminote12.BuildConfig
import com.tapas.redminote12.model.DownloadLink
import com.tapas.redminote12.model.Post
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject

data class Feed(val botUsername: String, val posts: List<Post>)

/** Reads the posts that server/bot.py publishes to the repo's data branch. */
class TelegramRepository {

    private val client = OkHttpClient()

    suspend fun fetchFeed(): Feed = withContext(Dispatchers.IO) {
        // A branch URL can be minutes old, but a commit URL is always exact.
        // If GitHub's hourly API limit is reached, fall back to the branch.
        val ref = latestCommit() ?: "data"
        val url = "https://raw.githubusercontent.com/${BuildConfig.GITHUB_REPO}/$ref/posts.json"
        client.newCall(Request.Builder().url(url).build()).execute().use { response ->
            if (response.code == 404) return@withContext Feed("", emptyList()) // nothing posted yet
            check(response.isSuccessful) { "HTTP ${response.code}" }
            val root = JSONObject(response.body!!.string())
            Feed(root.getString("bot"), root.getJSONArray("posts").objects().map { post ->
                val photos = post.getJSONArray("photos")
                Post(
                    id = post.getLong("id"),
                    text = post.getString("text"),
                    timestampEpochSeconds = post.getLong("time"),
                    links = post.getJSONArray("links").objects()
                        .map { DownloadLink(it.getString("label"), it.getString("url")) },
                    photos = (0 until photos.length()).map { photos.getString(it) },
                    category = post.optString("category", "rom"),
                    author = post.optString("author"),
                    type = post.optString("type", "aosp")
                )
            })
        }
    }

    private fun latestCommit(): String? = runCatching {
        val url = "https://api.github.com/repos/${BuildConfig.GITHUB_REPO}/git/ref/heads/data"
        val request = Request.Builder().url(url).header("Cache-Control", "no-cache").build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) null
            else JSONObject(response.body!!.string()).getJSONObject("object").getString("sha")
        }
    }.getOrNull()

    private fun JSONArray.objects() = (0 until length()).map { getJSONObject(it) }
}
