package com.tapas.redminote12.model

/**
 * A single ROM-update post, trimmed down from a Telegram channel_post
 * into just what the UI needs.
 */
data class Post(
    val id: Long,
    val text: String,
    val timestampEpochSeconds: Long,
    val links: List<DownloadLink>,
    val photos: List<String>,
    val category: String,
    val author: String,
    val type: String
)

data class DownloadLink(
    val label: String,
    val url: String
)
