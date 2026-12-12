package app.winters.octo.subsonic

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

// ter0music: what only Navidrome's own API (the one its web page uses) says.
// The Subsonic API gives every playlist a picture, an uploaded one or the
// album mosaic Navidrome makes, and does not say which; Navidrome's own
// playlist records do ("uploadedImage", from Navidrome 0.61). It signs in
// the way Navidrome's web page does, with the same name and password, to the
// same server. Neither the password nor the token is ever written anywhere.

private val NativeJson = Json { ignoreUnknownKeys = true }

// The ids of the playlists with a picture of their own (uploaded, or from
// an address), or null when the server doesn't say: not Navidrome, an
// older one, an API key sign-in, or no answer.
suspend fun SubsonicClient.playlistsWithOwnPicture(): Set<String>? = withContext(Dispatchers.IO) {
    runCatching {
        val (user, password) = ter0SignIn() ?: return@runCatching null
        val login = Request.Builder()
            .url(baseUrl.newBuilder().addPathSegments("auth/login").build())
            .post(buildJsonObject { put("username", user); put("password", password) }.toString().toByteArray().toRequestBody("application/json".toMediaType()))
            .build()
        val token = ter0Http.newCall(login).execute().use { response ->
            if (!response.isSuccessful) return@runCatching null
            (NativeJson.parseToJsonElement(response.body.string()) as? JsonObject)?.get("token")?.jsonPrimitive?.contentOrNull
        } ?: return@runCatching null
        val list = Request.Builder()
            .url(baseUrl.newBuilder().addPathSegments("api/playlist").addQueryParameter("_start", "0").addQueryParameter("_end", "100000").build())
            .header("x-nd-authorization", "Bearer $token")
            .build()
        ter0Http.newCall(list).execute().use { response ->
            if (!response.isSuccessful) return@runCatching null
            ownPictures(response.body.string())
        }
    }.getOrElse {
        // The kind of failure only: never the request, which carries the sign-in.
        System.err.println("ter0music: Navidrome's playlist pictures not read (${it.javaClass.simpleName})")
        null
    }
}

// The ids in Navidrome's playlist list whose picture is their own; null
// when the list is not one, or no record says either way (an older server).
fun ownPictures(body: String): Set<String>? {
    val records = NativeJson.parseToJsonElement(body) as? JsonArray ?: return null
    val objects = records.mapNotNull { it as? JsonObject }
    if (objects.none { "uploadedImage" in it }) return null
    return objects.filter { record ->
        listOf("uploadedImage", "externalImageUrl").any { !record[it]?.jsonPrimitive?.contentOrNull.isNullOrBlank() }
    }.mapNotNull { it["id"]?.jsonPrimitive?.contentOrNull }.toSet()
}
