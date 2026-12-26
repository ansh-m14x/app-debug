package com.tapas.redminote12.notify

import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.tapas.redminote12.MainActivity
import com.tapas.redminote12.R
import com.tapas.redminote12.model.Post

/** Shows notifications, remembering what was already announced. */
object Notifier {
    const val OPEN_SETTINGS = "open_settings"
    private const val CHANNEL = "updates"

    private fun prefs(context: Context) = context.getSharedPreferences("notify", Context.MODE_PRIVATE)

    @Synchronized
    fun onPosts(context: Context, posts: List<Post>) {
        if (posts.isEmpty()) return
        // Post numbers can be reused after a delete, so the time is part of the key.
        val current = posts.map { "${it.id}:${it.timestampEpochSeconds}" }
        val seen = prefs(context).getStringSet("posts", null)
        prefs(context).edit().putStringSet("posts", (seen.orEmpty() + current).toSet()).apply()
        if (seen == null) return // first run: don't announce old posts

        val fresh = posts.filterIndexed { i, _ -> current[i] !in seen }
        val newest = fresh.firstOrNull() ?: return
        val title = if (fresh.size == 1) "New post" else "${fresh.size} new posts"
        show(context, 1, title, newest.text.ifBlank { "New photo post" }, settings = false)
    }

    @Synchronized
    fun onUpdate(context: Context, version: String) {
        if (prefs(context).getString("version", null) == version) return
        prefs(context).edit().putString("version", version).apply()
        show(context, 2, "Update available", "Version $version is ready. Tap to install.", settings = true)
    }

    @SuppressLint("MissingPermission")
    private fun show(context: Context, id: Int, title: String, text: String, settings: Boolean) {
        val manager = NotificationManagerCompat.from(context)
        if (!manager.areNotificationsEnabled()) return
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL, "Posts and updates", NotificationManager.IMPORTANCE_DEFAULT)
        )
        val intent = Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            .putExtra(OPEN_SETTINGS, settings)
        val open = PendingIntent.getActivity(
            context, id, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        manager.notify(
            id,
            NotificationCompat.Builder(context, CHANNEL)
                .setSmallIcon(R.drawable.ic_launcher_foreground)
                .setContentTitle(title)
                .setContentText(text)
                .setStyle(NotificationCompat.BigTextStyle().bigText(text.take(300)))
                .setContentIntent(open)
                .setAutoCancel(true)
                .build()
        )
    }
}
