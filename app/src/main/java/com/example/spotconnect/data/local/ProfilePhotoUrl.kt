package com.example.spotconnect.data.local

import java.net.URI

const val PHOTO_URL_LIMIT = 2048

/** An empty URL removes the picture. Otherwise require a public HTTPS image link. */
fun profilePhotoUrlError(value: String): String? {
    val trimmed = value.trim()
    if (trimmed.isEmpty()) return null
    if (trimmed.length > PHOTO_URL_LIMIT) return "Keep the image URL to $PHOTO_URL_LIMIT characters or fewer."
    val uri = runCatching { URI(trimmed) }.getOrNull()
    return if (uri == null || uri.scheme != "https" || uri.host.isNullOrBlank() || uri.userInfo != null) {
        "Enter a valid HTTPS image URL, or leave it blank to remove your picture."
    } else {
        null
    }
}
