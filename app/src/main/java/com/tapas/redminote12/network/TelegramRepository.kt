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
        val url = "https://raw.githubusercontent.com/${BuildConfig.GITHUB_REPO}/data/posts.json"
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
                    author = post.optString("author")
                )
            })
        }
    }

    private fun JSONArray.objects() = (0 until length()).map { getJSONObject(it) }
}
