package com.tapas.redminote12.network

import com.tapas.redminote12.BuildConfig
import com.tapas.redminote12.model.DownloadLink
import com.tapas.redminote12.model.Post
import java.time.OffsetDateTime
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.jsoup.Jsoup
import org.jsoup.nodes.Element

/** Reads the channel's public web preview (t.me/s/...). No bot or token needed. */
class TelegramRepository {

    private val client = OkHttpClient()
    private val photoUrl = Regex("background-image:url\\('([^']+)'\\)")

    /** One page of posts, newest first. Pass the oldest loaded id to go further back. */
    suspend fun fetchPosts(before: Long? = null): List<Post> = withContext(Dispatchers.IO) {
        val query = if (before == null) "" else "?before=$before"
        val url = "https://t.me/s/${BuildConfig.TELEGRAM_CHANNEL}$query"
        client.newCall(Request.Builder().url(url).build()).execute().use { response ->
            check(response.isSuccessful) { "HTTP ${response.code}" }
            val page = Jsoup.parse(response.body!!.string())
            // A channel without a public preview redirects to a page with no history.
            check(page.selectFirst(".tgme_channel_history") != null) { "No public preview" }
            page.select(".tgme_widget_message[data-post]")
                .mapNotNull(::toPost)
                .sortedByDescending { it.id }
        }
    }

    private fun toPost(message: Element): Post? {
        val id = message.attr("data-post").substringAfterLast('/').toLongOrNull() ?: return null
        val body = message.select(".tgme_widget_message_text").lastOrNull()
        body?.select("br")?.append("\\n")
        val text = body?.wholeText()?.replace("\\n", "\n")?.trim().orEmpty()

        val links = body?.select("a[href^=http]").orEmpty()
            .map { DownloadLink(label = it.text().take(40), url = it.attr("href")) }
            .distinctBy { it.url }

        val photos = message.select(".tgme_widget_message_photo_wrap, .tgme_widget_message_video_thumb")
            .mapNotNull { photoUrl.find(it.attr("style"))?.groupValues?.get(1) }

        val time = message.selectFirst("time[datetime]")?.attr("datetime")
            ?.let { runCatching { OffsetDateTime.parse(it).toEpochSecond() }.getOrNull() } ?: 0L

        // Skip service messages such as "channel created".
        if (text.isEmpty() && photos.isEmpty()) return null
        return Post(id, text, time, links, photos)
    }
}
