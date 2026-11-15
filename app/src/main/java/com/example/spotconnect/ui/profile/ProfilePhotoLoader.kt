package com.example.spotconnect.ui.profile

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/** Reads local picker images or caches HTTPS pictures so previously viewed photos work offline. */
internal fun loadProfilePhoto(
    context: Context,
    location: String,
): Bitmap? {
    val options = BitmapFactory.Options().apply { inSampleSize = 4 }
    if (!location.startsWith("https://")) {
        return context.contentResolver.openInputStream(Uri.parse(location))?.use { BitmapFactory.decodeStream(it, null, options) }
    }
    val key = MessageDigest.getInstance("SHA-256").digest(location.toByteArray()).joinToString("") { "%02x".format(it) }
    val directory = File(context.cacheDir, "profile_photos").apply { mkdirs() }
    val cached = File(directory, key)
    if (cached.exists()) return BitmapFactory.decodeFile(cached.path, options)
    val temporary = File.createTempFile("photo", ".tmp", directory)
    val connection = URL(location).openConnection() as HttpURLConnection
    try {
        connection.connectTimeout = 10_000
        connection.readTimeout = 10_000
        connection.inputStream.use { input ->
            temporary.outputStream().use { output ->
                val buffer = ByteArray(8192)
                var total = 0
                while (true) {
                    val count = input.read(buffer)
                    if (count < 0) break
                    total += count
                    check(total <= 5 * 1024 * 1024) { "Picture is too large." }
                    output.write(buffer, 0, count)
                }
            }
        }
        val bitmap = BitmapFactory.decodeFile(temporary.path, options) ?: return null
        temporary.renameTo(cached)
        return bitmap
    } finally {
        connection.disconnect()
        temporary.delete()
    }
}
