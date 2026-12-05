package com.isra16.movienight

import com.isra16.movienight.net.LibrarySource
import com.isra16.movienight.net.RoomEvent
import com.isra16.movienight.net.SyncMessage
import com.isra16.movienight.net.SyncType
import com.isra16.movienight.net.acceptsVideoSync
import com.isra16.movienight.net.changeVideoBody
import com.isra16.movienight.net.createRoomBody
import com.isra16.movienight.net.driveMediaUrl
import com.isra16.movienight.net.parseLibraryCatalog
import com.isra16.movienight.net.parseServerEvent
import com.isra16.movienight.net.toSyncPayload
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DriveIntegrationTest {
    @Test
    fun driveUsesItsOwnReferenceWithoutChangingTheLegacyPayload() {
        assertEquals(setOf("source", "driveId"), createRoomBody("catalog-id", "", LibrarySource.DRIVE).keySet())
        assertEquals("catalog-id", changeVideoBody("catalog-id", null, LibrarySource.DRIVE).getString("driveId"))
        assertEquals("local", createRoomBody("local.mp4", "", LibrarySource.LOCAL).getString("source"))
        assertEquals(setOf("filename"), changeVideoBody("old.mp4", null).keySet())
    }

    @Test
    fun disconnectedDriveKeepsItsCatalogSeparateAndDisabled() {
        val body = """
            {
              "items": [
                {"source":"drive","driveId":"same","displayName":"Privada","mtime":"2026-12-04T12:00:00Z"},
                {"source":"local","filename":"same","displayName":"Compartida"},
                {"source":"unknown","filename":"incorrecta"}
              ],
              "providers":{"drive":"disconnected"},
              "driveAccount":{"status":"disconnected"}
            }
        """.trimIndent()
        val catalog = parseLibraryCatalog(body)!!
        assertEquals("disconnected", catalog.driveStatus)
        assertEquals(listOf("drive:same", "local:same"), catalog.items.map { it.key })
        assertEquals(listOf(false, true), catalog.items.map { it.available })
        assertEquals(1796385600000L, catalog.items.first().modifiedMillis)
        val connected = body.replace("disconnected", "connected")
        assertTrue(parseLibraryCatalog(connected)!!.items.first().available)
        assertFalse(parseLibraryCatalog(connected.replace("\"mtime\"", "\"availability\":\"changed\",\"mtime\""))!!.items.first().available)
    }

    @Test
    fun socketAndMediaAreScopedToTheVideoVersionAndRoom() {
        val changed = parseServerEvent("video-changed", arrayOf(JSONObject("""{"source":"drive","videoFile":null,"videoVersion":3}"""))) as RoomEvent.VideoChanged
        assertTrue(changed.drive)
        assertNull(changed.videoFile)
        assertEquals(3L, changed.videoVersion)
        assertTrue(acceptsVideoSync(3, 3, drive = true))
        assertFalse(acceptsVideoSync(3, 2, drive = true))
        assertFalse(acceptsVideoSync(3, null, drive = true))
        assertTrue(acceptsVideoSync(null, null, drive = false))
        assertEquals(3L, toSyncPayload(SyncMessage(SyncType.PLAY, 0, null), 3).getLong("videoVersion"))

        val endpoint = "http://localhost:3001"
        val path = "/api/room/abcdef/media/" + "a".repeat(32)
        assertEquals(endpoint + path, driveMediaUrl(endpoint, "abcdef", path).toString())
        assertNull(driveMediaUrl(endpoint, "123456", path))
        assertNull(driveMediaUrl(endpoint, "abcdef", "https://other.test$path"))
        assertNull(driveMediaUrl(endpoint, "abcdef", "$path/otra-ruta"))
    }
}
