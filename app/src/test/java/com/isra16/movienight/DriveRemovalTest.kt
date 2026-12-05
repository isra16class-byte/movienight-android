package com.isra16.movienight

import com.isra16.movienight.net.DriveRemovalResult
import com.isra16.movienight.net.DriveAndroidApi
import com.isra16.movienight.net.LibraryItem
import com.isra16.movienight.net.LibrarySource
import com.isra16.movienight.net.MovieNightApi
import com.isra16.movienight.net.driveRemovalIds
import com.isra16.movienight.net.removeDriveSelection
import kotlinx.coroutines.runBlocking
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Test

class DriveRemovalTest {
    @Test
    fun sendsDeleteToThePrivateCatalogEndpoint() = runBlocking {
        val client = OkHttpClient.Builder().addInterceptor { chain ->
            val request = chain.request()
            assertEquals("DELETE", request.method)
            assertEquals("https://movienight.invalid/api/drive/items/catalog-id", request.url.toString())
            Response.Builder().request(request).protocol(Protocol.HTTP_1_1)
                .code(200).message("OK")
                .body("""{"ok":true}""".toResponseBody("application/json".toMediaType()))
                .build()
        }.build()

        val result = DriveAndroidApi("https://movienight.invalid", client).remove("catalog-id")

        assertEquals(MovieNightApi.Result(200, """{"ok":true}"""), result)
    }

    @Test
    fun onlyDriveCatalogEntriesCanBeRemovedEvenIfOtherOriginsShareSelectedIds() {
        val items = listOf(
            LibraryItem("local", "Local", 1, 0, LibrarySource.LOCAL),
            LibraryItem("r2", "R2", 1, 0, LibrarySource.R2),
            LibraryItem("first", "Drive", 1, 0, LibrarySource.DRIVE),
            LibraryItem("unavailable", "Drive sin acceso", 1, 0, LibrarySource.DRIVE, available = false),
            LibraryItem("first", "R2 coincidente", 1, 0, LibrarySource.R2),
            LibraryItem("unselected", "Mi Drive", 1, 0, LibrarySource.DRIVE),
        )

        assertEquals(listOf("first", "unavailable"), driveRemovalIds(items, setOf("local", "r2", "first", "unavailable")))
    }

    @Test
    fun removesOtherVideosWhenOneIsInUse() = runBlocking {
        val attempted = mutableListOf<String>()
        val result = removeDriveSelection(listOf("first", "in-room", "last")) { id ->
            attempted.add(id)
            if (id == "in-room") MovieNightApi.Result(409, """{"code":"DRIVE_IN_USE"}""")
            else MovieNightApi.Result(200, """{"ok":true}""")
        }

        assertEquals(listOf("first", "in-room", "last"), attempted)
        assertEquals(DriveRemovalResult(removed = 2, inUse = 1, unconfirmed = 0), result)
    }

    @Test
    fun stopsDeletingWhenSessionExpiresOrConnectionFails() = runBlocking {
        for (interruption in listOf(401, -1)) {
            val attempted = mutableListOf<String>()
            val result = removeDriveSelection(listOf("first", "interrupt", "not-sent")) { id ->
                attempted.add(id)
                if (id == "first") MovieNightApi.Result(200, """{"ok":true}""")
                else MovieNightApi.Result(interruption, "")
            }

            assertEquals(listOf("first", "interrupt"), attempted)
            assertEquals(DriveRemovalResult(1, 0, 2, sessionExpired = interruption == 401), result)
        }
    }
}
