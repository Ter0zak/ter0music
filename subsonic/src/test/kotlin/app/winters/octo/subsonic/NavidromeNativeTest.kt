package app.winters.octo.subsonic

import kotlinx.coroutines.test.runTest
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NavidromeNativeTest {
    private val server = MockWebServer().apply { start() }

    @After
    fun stop() = server.close()

    private fun client(credentials: Credentials = Credentials("winters", "secret")) = SubsonicClient(server.url("/"), credentials, OkHttpClient())

    @Test
    fun playlistsWithAnUploadedOrLinkedPictureAreTheirOwn() {
        val body = """[
            {"id":"a","name":"Gym","uploadedImage":"a_1.jpg"},
            {"id":"b","name":"Chill","uploadedImage":""},
            {"id":"c","name":"Linked","uploadedImage":"","externalImageUrl":"https://example.com/c.png"}
        ]"""
        assertEquals(setOf("a", "c"), ownPictures(body))
    }

    @Test
    fun anOlderServerSaysNothing() {
        assertNull(ownPictures("""[{"id":"a","name":"Gym"}]"""))
        assertNull(ownPictures("""{"error":"nope"}"""))
    }

    // Signs in as Navidrome's web page does, then reads its playlists with the token.
    @Test
    fun itSignsInThenReadsThePlaylists() = runTest {
        server.enqueue(MockResponse.Builder().body("""{"id":"u","username":"winters","token":"jwt-1"}""").build())
        server.enqueue(MockResponse.Builder().body("""[{"id":"a","uploadedImage":"a.jpg"},{"id":"b","uploadedImage":""}]""").build())
        assertEquals(setOf("a"), client().playlistsWithOwnPicture())
        val login = server.takeRequest()
        assertEquals("/auth/login", login.url.encodedPath)
        assertTrue(login.body!!.utf8().contains("\"username\":\"winters\""))
        val list = server.takeRequest()
        assertEquals("/api/playlist", list.url.encodedPath)
        assertEquals("Bearer jwt-1", list.headers["x-nd-authorization"])
    }

    @Test
    fun aRefusedSignInOrAnApiKeySaysNothing() = runTest {
        server.enqueue(MockResponse.Builder().code(401).body("""{"error":"Invalid username or password"}""").build())
        assertNull(client().playlistsWithOwnPicture())
        assertNull(client(Credentials("winters", "key", AuthMode.ApiKey)).playlistsWithOwnPicture())
    }

    // A picture goes up as Navidrome's web page sends it; a 403 is a refusal.
    @Test
    fun aPictureIsUploadedThenRemoved() = runTest {
        server.enqueue(MockResponse.Builder().body("""{"token":"jwt-2"}""").build())
        server.enqueue(MockResponse.Builder().body("""{"status":"ok"}""").build())
        assertEquals(PictureChange.Done, client().setPlaylistPicture("p1", byteArrayOf(1, 2, 3), "cover.png"))
        server.takeRequest()
        val upload = server.takeRequest()
        assertEquals("POST", upload.method)
        assertEquals("/api/playlist/p1/image", upload.url.encodedPath)
        assertEquals("Bearer jwt-2", upload.headers["x-nd-authorization"])
        val sent = upload.body!!.utf8()
        assertTrue(sent.contains("name=\"image\"; filename=\"cover.png\""))

        server.enqueue(MockResponse.Builder().body("""{"token":"jwt-3"}""").build())
        server.enqueue(MockResponse.Builder().code(403).body("""{"error":"artwork upload is disabled"}""").build())
        assertEquals(PictureChange.Refused, client().removePlaylistPicture("p1"))
        server.takeRequest()
        val delete = server.takeRequest()
        assertEquals("DELETE", delete.method)
        assertEquals("/api/playlist/p1/image", delete.url.encodedPath)
    }
}

