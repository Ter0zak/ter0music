package app.winters.octo.subsonic

import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer

// ter0music: OpenSubsonic's sonicSimilarity extension, which Navidrome
// answers through a plugin that analyses the audio (AudioMuse-AI here):
// songs that sound like one, and a path of songs from one to another.
const val SONIC_SIMILARITY_EXTENSION = "sonicSimilarity"

// A song and how close it sounds, 0 to 1.
@Serializable
data class SonicMatch(val entry: Song, val similarity: Double = 0.0)

// Songs that sound like `id`, closest first.
suspend fun SubsonicClient.sonicSimilar(id: String, count: Int = 30): List<SonicMatch> =
    get("getSonicSimilarTracks", mapOf("id" to id, "count" to "$count"), "sonicMatch", ListSerializer(SonicMatch.serializer()), emptyList())

// A path from `start` to `end` (both in it, first and last), at most `count` songs.
suspend fun SubsonicClient.sonicPath(start: String, end: String, count: Int = 25): List<SonicMatch> =
    get("findSonicPath", mapOf("startSongId" to start, "endSongId" to end, "count" to "$count"), "sonicMatch", ListSerializer(SonicMatch.serializer()), emptyList())

// Artists like `id`, those not in the library too (Navidrome's
// includeNotPresent): the ones it doesn't have come with no id.
suspend fun SubsonicClient.artistsLikeEverywhere(id: String, count: Int = 12): List<Artist> =
    get("getArtistInfo2", mapOf("id" to id, "count" to "$count", "includeNotPresent" to "true"), "artistInfo2", ArtistInfo.serializer(), ArtistInfo()).similarArtist
