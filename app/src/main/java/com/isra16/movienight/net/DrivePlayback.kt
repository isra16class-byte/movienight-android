package com.isra16.movienight.net

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

private const val DRIVE_COOKIE = "mn_drive_playback"
private val permitId = Regex("[A-Za-z0-9_-]{32}")

internal fun driveMediaUrl(baseUrl: String, roomId: String, path: String?): HttpUrl? {
    val prefix = "/api/room/$roomId/media/"
    if (path == null || !path.startsWith(prefix) || !permitId.matches(path.removePrefix(prefix))) return null
    return (baseUrl + path).toHttpUrlOrNull()
}

/** Permiso en memoria, exclusivo del medio privado para el socket y la versión admitidos. */
class DriveGrant(val url: HttpUrl, internal val cookie: Cookie)

class DrivePlayback(private val baseUrl: String, private val roomId: String) {
    @Volatile private var grant: DriveGrant? = null

    val client: OkHttpClient = OkHttpClient.Builder()
        .cookieJar(object : CookieJar {
            override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) = Unit

            override fun loadForRequest(url: HttpUrl): List<Cookie> {
                val active = grant ?: return emptyList()
                return if (active.url == url && active.cookie.expiresAt > System.currentTimeMillis()) {
                    listOf(active.cookie)
                } else emptyList()
            }
        })
        .followRedirects(false)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    fun activate(grant: DriveGrant) {
        this.grant = grant
    }

    fun clear() {
        grant = null
    }

    suspend fun exchange(offer: RoomEvent.DrivePlaybackOffer): DriveGrant? = withContext(Dispatchers.IO) {
        val endpoint = "$baseUrl/api/room/$roomId/playback".toHttpUrlOrNull() ?: return@withContext null
        val body = JSONObject().put("socketId", offer.socketId).put("ticket", offer.ticket)
        val request = Request.Builder().url(endpoint)
            .post(body.toString().toRequestBody("application/json".toMediaType()))
            .build()
        try {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@use null
                val data = parseJsonObject(response.body?.string().orEmpty()) ?: return@use null
                if (data.readVideoVersion() != offer.videoVersion) return@use null
                val media = driveMediaUrl(baseUrl, roomId, data.optString("url")) ?: return@use null
                val cookie = Cookie.parseAll(endpoint, response.headers).singleOrNull {
                    it.name == DRIVE_COOKIE && it.path == media.encodedPath && it.hostOnly && it.httpOnly &&
                        it.secure == media.isHttps && it.matches(media) && it.expiresAt > System.currentTimeMillis()
                } ?: return@use null
                DriveGrant(media, cookie)
            }
        } catch (_: IOException) {
            null
        }
    }
}

internal fun JSONObject.readVideoVersion(): Long? =
    (opt("videoVersion") as? Number)?.toLong()?.takeIf { it >= 0 }
