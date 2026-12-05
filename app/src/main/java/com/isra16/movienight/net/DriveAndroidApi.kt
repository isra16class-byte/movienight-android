package com.isra16.movienight.net

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.CacheControl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

internal class DriveAndroidApi(private val baseUrl: String, http: OkHttpClient) {
    private val client = http.newBuilder()
        .followRedirects(false)
        .followSslRedirects(false)
        .readTimeout(60, TimeUnit.SECONDS)
        .build()
    private val json = "application/json; charset=utf-8".toMediaType()

    suspend fun startPickerTab() = post("picker/start", JSONObject())

    suspend fun pickerTabResult(operation: String, closed: Boolean) =
        post("picker/result", JSONObject().put("operation", operation).put("closed", closed))

    suspend fun start(replace: Boolean) = post("start", JSONObject().put("replace", replace))

    suspend fun complete(state: String, code: String) =
        post("complete", JSONObject().put("state", state).put("code", code))

    suspend fun import(accessToken: String, ids: List<String>) =
        post("import", JSONObject().put("accessToken", accessToken).put("fileIds", JSONArray(ids)))

    suspend fun remove(id: String): MovieNightApi.Result {
        val request = Request.Builder().url(driveItemUrl(id))
            .cacheControl(CacheControl.FORCE_NETWORK)
            .delete()
            .build()
        return execute(request)
    }

    private fun driveItemUrl(id: String) = "$baseUrl/api/drive/items/".toHttpUrl().newBuilder()
        .addPathSegment(id)
        .build()

    private suspend fun post(operation: String, body: JSONObject): MovieNightApi.Result {
        val request = Request.Builder()
            .url("$baseUrl/api/drive/android/$operation")
            .header("X-Requested-With", "MovieNight-Android")
            .cacheControl(CacheControl.FORCE_NETWORK)
            .post(body.toString().toRequestBody(json))
            .build()
        return execute(request)
    }

    private suspend fun execute(request: Request): MovieNightApi.Result = withContext(Dispatchers.IO) {
        try {
            client.newCall(request).execute().use {
                MovieNightApi.Result(it.code, it.body?.string().orEmpty())
            }
        } catch (_: IOException) {
            MovieNightApi.Result(-1, "")
        }
    }

    suspend fun thumbnail(id: String): Bitmap? = withContext(Dispatchers.IO) {
        val url = driveItemUrl(id).newBuilder()
            .addPathSegment("thumbnail")
            .build()
        val request = Request.Builder().url(url)
            .cacheControl(CacheControl.Builder().noStore().build())
            .build()
        try {
            client.newCall(request).execute().use {
                val body = it.body ?: return@use null
                val limit = 512L * 1024
                if (!it.isSuccessful || body.contentLength() > limit) return@use null
                val source = body.source()
                if (source.request(limit + 1)) return@use null
                val bytes = source.readByteArray()
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
                if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@use null
                var sample = 1
                while (maxOf(bounds.outWidth, bounds.outHeight) / sample > 768) sample *= 2
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply {
                    inSampleSize = sample
                })
            }
        } catch (_: IOException) {
            null
        }
    }
}