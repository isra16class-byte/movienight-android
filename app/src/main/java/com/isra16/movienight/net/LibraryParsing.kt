package com.isra16.movienight.net

import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.time.Instant
import java.time.format.DateTimeParseException
import kotlin.math.roundToLong

enum class LibrarySource(val wire: String, val label: String) {
    LOCAL("local", "Disco local"),
    R2("r2", "Cloudflare R2"),
    DRIVE("drive", "Mi Drive"),
}

data class LibraryItem(
    val id: String,
    val displayName: String,
    val sizeBytes: Long,
    val modifiedMillis: Long,
    val source: LibrarySource? = null,
    val available: Boolean = true,
    val durationMs: Long? = null,
    val hasThumbnail: Boolean = false,
) {
    val key: String get() = "${source?.wire.orEmpty()}:$id"
    val details: String get() = listOfNotNull(
        source?.label,
        formatFileSize(sizeBytes),
        "No disponible".takeUnless { available },
    ).joinToString(" · ")
}

data class DriveAccount(
    val status: String,
    val email: String?,
    val roomCount: Int,
    val androidPicker: Boolean,
) {
    val connected: Boolean get() = status == "connected"
}

data class LibraryCatalog(val items: List<LibraryItem>, val driveStatus: String?, val driveAccount: DriveAccount?)

/**
 * Parsea la respuesta de `GET /api/uploads`: un array `[{ filename, displayName, size, mtime }]`.
 * `null` si el cuerpo no es un array JSON (ej. una página HTML de error del túnel). Los elementos
 * sin `filename` se descartan. El orden se respeta: el server ya manda lo más nuevo primero.
 */
fun parseLibrary(body: String): List<LibraryItem>? {
    val array = try {
        JSONArray(body)
    } catch (e: JSONException) {
        return null
    }
    return parseLibraryItems(array, combined = false, driveConnected = false)
}

fun parseLibraryCatalog(body: String): LibraryCatalog? {
    val obj = parseJsonObject(body) ?: return null
    val items = obj.optJSONArray("items") ?: return null
    val drive = obj.optJSONObject("providers")?.optString("drive")
        ?.takeUnless { it.isBlank() || it == "disabled" || it == "sign-in" }
    val account = obj.optJSONObject("driveAccount")?.let {
        DriveAccount(
            status = it.optString("status"),
            email = (it.opt("email") as? String)?.takeIf(String::isNotBlank),
            roomCount = it.optInt("roomCount").coerceAtLeast(0),
            androidPicker = it.optBoolean("androidPicker"),
        )
    }
    val parsed = parseLibraryItems(items, combined = true, driveConnected = account?.connected == true)
    return LibraryCatalog(parsed, drive, account)
}

private fun parseLibraryItems(array: JSONArray, combined: Boolean, driveConnected: Boolean): List<LibraryItem> =
    (0 until array.length()).mapNotNull { index ->
        val obj = array.optJSONObject(index) ?: return@mapNotNull null
        val source = if (combined) {
            val wire = obj.optString("source")
            LibrarySource.entries.firstOrNull { it.wire == wire } ?: return@mapNotNull null
        } else null
        val isDrive = source == LibrarySource.DRIVE
        val id = obj.opt(if (isDrive) "driveId" else "filename") as? String ?: return@mapNotNull null
        if (id.isBlank()) return@mapNotNull null
        val available = obj.optString("availability", "available") == "available"
        LibraryItem(
            id = id,
            displayName = (obj.opt("displayName") as? String)?.takeIf { it.isNotBlank() }
                ?: if (isDrive) "Video de Mi Drive" else id,
            sizeBytes = obj.optLong("size", 0L),
            modifiedMillis = parseModifiedMillis(obj),
            source = source,
            available = available && (!isDrive || driveConnected),
            durationMs = obj.optLong("durationMs").takeIf { isDrive && it > 0 },
            hasThumbnail = isDrive && obj.optBoolean("hasThumbnail"),
        )
    }

private fun parseModifiedMillis(obj: JSONObject): Long {
    val numeric = obj.optLong("mtime", Long.MIN_VALUE)
    if (numeric != Long.MIN_VALUE) return numeric
    return try {
        Instant.parse(obj.optString("mtime")).toEpochMilli()
    } catch (_: DateTimeParseException) {
        0L
    }
}

/** `roomId` de la respuesta de `POST /create-room-from-upload` (`{ roomId, hostToken }`), o `null`. */
fun parseCreatedRoomId(body: String): String? =
    parseJsonObject(body)?.optString("roomId", "")?.takeIf { it.isNotBlank() }

/** Tamaño legible: `850 B`, `512 KB`, `1,5 MB`, `2,0 GB` (coma decimal, la app está en español). */
fun formatFileSize(bytes: Long): String {
    if (bytes < 1024) return "${bytes.coerceAtLeast(0)} B"
    val kb = bytes / 1024.0
    if (kb < 1024) return "${kb.roundToLong()} KB"
    val mb = kb / 1024.0
    if (mb < 1024) return withOneDecimal(mb) + " MB"
    return withOneDecimal(mb / 1024.0) + " GB"
}

private fun withOneDecimal(value: Double): String {
    val tenths = (value * 10).roundToLong()
    return "${tenths / 10},${tenths % 10}"
}
