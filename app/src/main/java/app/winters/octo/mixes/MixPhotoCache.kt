package app.winters.octo.mixes

import android.content.Context
import app.winters.octo.data.SessionRepository
import app.winters.octo.data.SessionState
import app.winters.octo.discovery.serverArtistIdOf
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request

private const val TTL_MS = 14L * 86_400_000L
private const val PACE_MS = 2_100L
private val MbidFormat = Regex("""[0-9a-f]{8}-(?:[0-9a-f]{4}-){3}[0-9a-f]{12}""")

@Serializable
private data class CachedMbid(val mbid: String, val at: Long)

@Serializable
private data class CachedPhotos(val urls: List<String>, val at: Long)

@Serializable
private data class PhotoDiskCache(
    val mbids: Map<String, CachedMbid> = emptyMap(),
    val photos: Map<String, CachedPhotos> = emptyMap(),
)

internal fun parseArtistPhotos(json: String, mbid: String): List<String> {
    val rows = (Json.parseToJsonElement(json) as? JsonObject)?.get("artists") as? JsonArray ?: return emptyList()
    fun JsonObject.word(key: String) = (get(key) as? JsonPrimitive)?.contentOrNull?.trim()?.lowercase()
    fun JsonObject.rawWord(key: String) = (get(key) as? JsonPrimitive)?.contentOrNull?.trim()
    val artist = rows.filterIsInstance<JsonObject>().firstOrNull { it.word("strMusicBrainzID") == mbid } ?: return emptyList()
    return listOf("strArtistThumb", "strArtistFanart", "strArtistFanart2", "strArtistFanart3", "strArtistFanart4")
        .mapNotNull { artist.rawWord(it)?.toHttpUrlOrNull() }
        .filter { it.isHttps && it.host.endsWith(".theaudiodb.com") && it.encodedPath.startsWith("/images/media/artist/") }
        .map { it.toString() }
        .distinct()
}

@Singleton
class MixPhotoCache @Inject constructor(
    @ApplicationContext private val context: Context,
    private val http: OkHttpClient,
    private val sessions: SessionRepository,
) {
    private val json = Json { ignoreUnknownKeys = true }
    private val file by lazy { File(context.filesDir, "mix-photos.json") }
    private val lock = Mutex()
    private val paceLock = Mutex()
    private var lastFetchAt = 0L
    private var loaded: PhotoDiskCache? = null

    private suspend fun cache(now: Long): PhotoDiskCache = lock.withLock {
        loaded?.let { return@withLock it }
        val read = withContext(Dispatchers.IO) {
            if (!file.isFile) return@withContext PhotoDiskCache()
            runCatching { json.decodeFromString<PhotoDiskCache>(file.readText()) }.getOrDefault(PhotoDiskCache())
        }
        val pruned = PhotoDiskCache(
            mbids = read.mbids.filterValues { now - it.at < TTL_MS },
            photos = read.photos.filterValues { now - it.at < TTL_MS },
        )
        loaded = pruned
        pruned
    }

    private suspend fun save(updated: PhotoDiskCache) = lock.withLock {
        loaded = updated
        withContext(Dispatchers.IO) {
            runCatching {
                val temp = File(file.parentFile, file.name + ".tmp")
                temp.writeText(json.encodeToString(updated))
                if (!temp.renameTo(file)) temp.delete()
            }
        }
    }

    suspend fun photoFor(artistId: String, day: LocalDate): String? {
        val now = System.currentTimeMillis()
        val current = cache(now)
        val mbid = resolveMbid(artistId, current, now) ?: return null
        val freshCache = cache(now)
        val cachedUrls = freshCache.photos[mbid]?.takeIf { now - it.at < TTL_MS }?.urls
        val options = cachedUrls ?: run {
            val fetched = fetchAudioDb(mbid)
            val latest = cache(now)
            save(latest.copy(photos = latest.photos + (mbid to CachedPhotos(fetched, now))))
            fetched
        }
        if (options.isEmpty()) return null
        return options[(day.toEpochDay().toInt() + mbid.hashCode()).mod(options.size)]
    }

    private suspend fun resolveMbid(artistId: String, current: PhotoDiskCache, now: Long): String? {
        val cached = current.mbids[artistId]?.takeIf { now - it.at < TTL_MS }
        if (cached != null) return cached.mbid.takeIf { MbidFormat.matches(it) }
        val session = (sessions.state.value as? SessionState.SignedIn)?.session ?: return null
        val serverId = withContext(Dispatchers.IO) { serverArtistIdOf(artistId, session.sourceId) } ?: artistId
        val mbid = try {
            withContext(Dispatchers.IO) {
                session.client.artistInfo(serverId, similar = 0).musicBrainzId?.trim()?.lowercase()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        } ?: return null
        val valid = mbid.takeIf { MbidFormat.matches(it) } ?: ""
        val latest = cache(now)
        save(latest.copy(mbids = latest.mbids + (artistId to CachedMbid(valid, now))))
        return valid.takeIf { it.isNotEmpty() }
    }

    private suspend fun fetchAudioDb(mbid: String): List<String> = paceLock.withLock {
        val waitMs = lastFetchAt + PACE_MS - System.currentTimeMillis()
        if (waitMs > 0) delay(waitMs)
        lastFetchAt = System.currentTimeMillis()
        withContext(Dispatchers.IO) {
            val request = Request.Builder()
                .url("https://www.theaudiodb.com/api/v1/json/123/artist-mb.php?i=$mbid")
                .build()
            try {
                http.newCall(request).execute().use { response ->
                    if (response.isSuccessful) parseArtistPhotos(response.body.string(), mbid) else emptyList()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                emptyList()
            }
        }
    }
}
