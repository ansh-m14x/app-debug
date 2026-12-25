package com.tapas.redminote12.update

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.tapas.redminote12.BuildConfig
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject

data class Update(val version: String, val apkUrl: String)

/** Finds newer APKs in the repo's GitHub Releases. */
object Updater {
    private val client = OkHttpClient()

    suspend fun check(): Update? = withContext(Dispatchers.IO) {
        val url = "https://api.github.com/repos/${BuildConfig.GITHUB_REPO}/releases/latest"
        client.newCall(Request.Builder().url(url).build()).execute().use { response ->
            if (response.code == 404) return@withContext null // nothing released yet
            check(response.isSuccessful) { "HTTP ${response.code}" }
            val release = JSONObject(response.body!!.string())
            val version = release.getString("tag_name").removePrefix("v")
            if (number(version) <= BuildConfig.VERSION_CODE) return@withContext null
            val assets = release.getJSONArray("assets")
            (0 until assets.length()).map { assets.getJSONObject(it) }
                .firstOrNull { it.getString("name").endsWith(".apk") }
                ?.let { Update(version, it.getString("browser_download_url")) }
        }
    }

    private fun number(version: String): Int {
        val parts = version.split(".").map { it.toIntOrNull() ?: 0 }
        return parts[0] * 1000 + parts.getOrElse(1) { 0 }
    }

    suspend fun download(context: Context, update: Update): File = withContext(Dispatchers.IO) {
        val file = File(context.cacheDir, "app_${update.version}.apk")
        client.newCall(Request.Builder().url(update.apkUrl).build()).execute().use { response ->
            check(response.isSuccessful) { "HTTP ${response.code}" }
            response.body!!.byteStream().use { input ->
                file.outputStream().use { input.copyTo(it) }
            }
        }
        file
    }

    /** Opens the system installer; Android asks the user to confirm. */
    fun install(context: Context, apk: File) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", apk)
        context.startActivity(
            Intent(Intent.ACTION_VIEW)
                .setDataAndType(uri, "application/vnd.android.package-archive")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }
}
