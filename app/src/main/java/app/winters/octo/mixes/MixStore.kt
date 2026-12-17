package app.winters.octo.mixes

import app.winters.octo.catalog.CatalogDatabase
import app.winters.octo.catalog.TrackEntity
import app.winters.octo.catalog.rawQuery
import app.winters.octo.data.SessionRepository
import app.winters.octo.data.SessionState
import app.winters.octo.listening.PlayCount
import app.winters.octo.player.PlayerSettings
import app.winters.octo.server.ServerControls
import app.winters.octo.subsonic.SonicMatch
import app.winters.octo.subsonic.sonicSimilar
import app.winters.octo.ui.home.HomePrefs
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

@Singleton
class MixStore @Inject constructor(
    private val db: CatalogDatabase,
    private val sessions: SessionRepository,
    private val controls: ServerControls,
    private val photoCache: MixPhotoCache,
    private val prefs: HomePrefs,
    private val playerSettings: PlayerSettings,
) {
    private val lock = Mutex()
    private val _mixes = MutableStateFlow<List<Mix>>(emptyList())
    val mixes: StateFlow<List<Mix>> = _mixes

    private var cachedDay: LocalDate? = null
    private var cachedTracks: Map<String, TrackEntity> = emptyMap()
    private var cachedPlays: Map<String, PlayCount> = emptyMap()
    private var cachedLikes: Set<String> = emptySet()
    private var cachedSkipTagged: Boolean = true
    private val assembled = HashMap<String, Pair<Int, List<MixTrack>>>()

    fun mixOf(id: String): Mix? = _mixes.value.firstOrNull { it.id == id }

    suspend fun ensureMixes(forceRefresh: Boolean = false): List<Mix> = lock.withLock {
        val today = LocalDate.now()
        val skipTagged = playerSettings.prefs.first().skipTagged
        if (!forceRefresh && cachedDay == today && cachedSkipTagged == skipTagged && _mixes.value.isNotEmpty()) {
            return@withLock _mixes.value
        }
        val (tracks, artists, plays, likes) = withContext(Dispatchers.IO) {
            val trackList = db.dao().tracks().first()
            val artistList = db.dao().artists().first()
            val playMap = db.playTotalsDao().allPlayCounts().associateBy { it.trackId }
            val likedIds = db.listsDao().ids(rawQuery("SELECT trackId FROM liked_track", emptyList())).toHashSet()
            Quad(trackList, artistList, playMap, likedIds)
        }
        val next = mixesOf(tracks, artists, plays, likes, day = today, skipTagged = skipTagged)
        if (cachedDay != today || cachedSkipTagged != skipTagged || forceRefresh) {
            assembled.clear()
        }
        cachedDay = today
        cachedSkipTagged = skipTagged
        cachedTracks = tracks.associateBy { it.id }
        cachedPlays = plays
        cachedLikes = likes
        _mixes.value = next
        next
    }

    suspend fun loadMix(mixId: String, forceRefresh: Boolean = false): List<MixTrack> {
        ensureMixes()
        val mix = mixOf(mixId) ?: return emptyList()
        val existing = lock.withLock { assembled[mixId] }
        if (!forceRefresh && existing != null) return existing.second

        val nextRevision = if (forceRefresh) (existing?.first ?: 0) + 1 else (existing?.first ?: 0)
        val session = (sessions.state.value as? SessionState.SignedIn)?.session
        val matches: List<List<SonicMatch>> = if (session != null) {
            coroutineScope {
                mix.seeds.map { seed ->
                    async(Dispatchers.IO) {
                        val serverId = controls.serverSongId(seed.id) ?: return@async emptyList()
                        try {
                            session.client.sonicSimilar(serverId, 30)
                        } catch (e: CancellationException) {
                            throw e
                        } catch (_: Exception) {
                            emptyList()
                        }
                    }
                }.awaitAll()
            }
        } else {
            emptyList()
        }

        val serverToLocal: Map<String, String> = if (session != null && matches.any { it.isNotEmpty() }) {
            val serverIds = matches.flatten().map { it.entry.id }.distinct()
            withContext(Dispatchers.IO) {
                serverIds.chunked(900).flatMap { chunk ->
                    db.sourceDao().libraryLinks(session.sourceId, chunk)
                }.associate { it.serverId to it.trackId }
            }
        } else {
            emptyMap()
        }

        val (tracks, plays, likes, skipTagged) = lock.withLock {
            Quad(cachedTracks, cachedPlays, cachedLikes, cachedSkipTagged)
        }
        val built = assembleMix(
            mix = mix,
            library = tracks,
            serverToLocal = serverToLocal,
            matches = matches,
            playCounts = plays,
            likedIds = likes,
            revision = nextRevision,
            skipTagged = skipTagged,
        )
        lock.withLock {
            if (built.isNotEmpty() || existing == null) {
                assembled[mixId] = nextRevision to built
            }
        }
        return if (built.isNotEmpty()) built else existing?.second.orEmpty()
    }

    suspend fun photoUrl(mix: Mix): String? {
        if (mix.kind != MixKind.Artist || mix.artistId == null) return null
        if (!prefs.mixPhotos.first()) return null
        return photoCache.photoFor(mix.artistId, mix.day)
    }

    private data class Quad<A, B, C, D>(val a: A, val b: B, val c: C, val d: D)
}
