package com.example.spotconnect.data.remote

// Reading helpers shared by the document mappers. Firestore returns whole numbers as Long, but a
// map that came from somewhere else may hold an Int or a Double, so the readers accept any Number.

internal fun Map<String, Any?>.documentString(key: String): String? = (this[key] as? String)?.takeIf { it.isNotBlank() }

internal fun Map<String, Any?>.documentLong(key: String): Long? = (this[key] as? Number)?.toLong()

internal fun Map<String, Any?>.documentInt(key: String): Int? = (this[key] as? Number)?.toInt()

internal fun Map<String, Any?>.documentBoolean(key: String): Boolean? = this[key] as? Boolean
