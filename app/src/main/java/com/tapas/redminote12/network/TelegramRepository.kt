package com.tapas.redminote12.network

import com.tapas.redminote12.BuildConfig
import com.tapas.redminote12.model.DownloadLink
import com.tapas.redminote12.model.Post
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject

/** Talks to the app's server (server/worker.js), which holds the bot token. */
class TelegramRepository {

    private val client = OkHttpClient()

    private fun endpoint(path: String): String {
        check(BuildConfig.API_URL.isNotBlank()) { "Server address not set" }
        return BuildConfig.API_URL.trimEnd('/') + path
    }

    suspend fun fetchPosts(): List<Post> = withContext(Dispatchers.IO) {
        client.newCall(Request.Builder().url(endpoint("/posts")).build()).execute().use { response ->
            check(response.isSuccessful) { "HTTP ${response.code}" }
            JSONArray(response.body!!.string()).objects().map { post ->
                val photos = post.getJSONArray("photos")
                Post(
                    id = post.getLong("id"),
                    text = post.getString("text"),
                    timestampEpochSeconds = post.getLong("time"),
                    links = post.getJSONArray("links").objects()
                        .map { DownloadLink(it.getString("label"), it.getString("url")) },
                    photos = (0 until photos.length()).map { photos.getString(it) }
                )
            }
        }
    }

    /** Returns the HTTP status of the request. */
    suspend fun sendSuggestion(username: String, message: String): Int = withContext(Dispatchers.IO) {
        val body = JSONObject().put("username", username).put("message", message).toString()
            .toRequestBody("application/json".toMediaType())
        client.newCall(Request.Builder().url(endpoint("/suggest")).post(body).build())
            .execute().use { it.code }
    }

    private fun JSONArray.objects() = (0 until length()).map { getJSONObject(it) }
}
