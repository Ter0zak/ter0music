package app.winters.octo.player

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.winters.octo.catalog.ArtistEntity
import app.winters.octo.catalog.CatalogDatabase
import app.winters.octo.catalog.TrackEntity
import app.winters.octo.data.SessionRepository
import app.winters.octo.data.SessionState
import app.winters.octo.mixes.TrackDeduplicator
import app.winters.octo.mixes.skipMix
import app.winters.octo.playback.PlaybackConnection
import app.winters.octo.server.ServerControls
import app.winters.octo.subsonic.sonicSimilar
import app.winters.octo.ui.common.Feedback
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

@HiltViewModel
class SonicMixViewModel @Inject constructor(
    private val sessions: SessionRepository,
    private val controls: ServerControls,
    private val catalog: CatalogDatabase,
    private val playback: PlaybackConnection,
    private val feedback: Feedback,
    private val playerSettings: PlayerSettings,
) : ViewModel() {
    private data class Match(val track: TrackEntity, val artistKey: String?)

    private var cached: Pair<Triple<String, String, Boolean>, List<Match>>? = null

    private suspend fun matches(trackId: String): List<Match> {
        val session = (sessions.state.value as? SessionState.SignedIn)?.session ?: return emptyList()
        val skipTagged = playerSettings.prefs.first().skipTagged
        val key = Triple(session.sourceId, trackId, skipTagged)
        cached?.takeIf { it.first == key }?.let { return it.second }
        val seed = controls.serverSongId(trackId) ?: return emptyList()
        val blocked = setOf("instrumental", "interlude", "nonstop mix")
        val suggestions = try {
            session.client.sonicSimilar(seed, 48).map { it.entry }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            return emptyList()
        }
        val allowed = if (skipTagged) {
            suggestions.filter { song ->
                (song.genres + listOfNotNull(song.genre)).none { genre ->
                    genre.split(';', ',', '|', '/').any { it.trim().lowercase() in blocked }
                }
            }
        } else {
            suggestions
        }
        val linked = catalog.sourceDao().libraryLinks(session.sourceId, allowed.map { it.id }).associate { it.serverId to it.trackId }
        if (linked.isEmpty()) return emptyList()
        val tracks = catalog.dao().tracksByIdsUnordered((linked.values + trackId).distinct()).associateBy { it.id }
        val dedup = TrackDeduplicator()
        tracks[trackId]?.let { dedup.add(it) }
        val result = allowed.mapNotNull { song ->
            val id = linked[song.id] ?: return@mapNotNull null
            val track = tracks[id] ?: return@mapNotNull null
            if (skipTagged && track.skipMix()) return@mapNotNull null
            if (!dedup.add(track, song.musicBrainzId, song.isrc)) return@mapNotNull null
            Match(track, track.artistId.takeIf { it.isNotBlank() })
        }
        if ((sessions.state.value as? SessionState.SignedIn)?.session?.sourceId != session.sourceId) return emptyList()
        cached = key to result
        return result
    }

    suspend fun relatedArtists(trackId: String, currentArtist: String?): List<ArtistEntity> =
        matches(trackId).mapNotNull { it.artistKey }.distinct().filter { it != currentArtist }.take(8)
            .mapNotNull { catalog.dao().artist(it).first() }

    suspend fun similarSongs(trackId: String): List<TrackEntity> =
        matches(trackId).map { it.track }.take(12)

    fun playSimilar(tracks: List<TrackEntity>, startIndex: Int, title: String?) {
        if (tracks.isEmpty()) return
        playback.playTracks(tracks.map { it.id }, startIndex = startIndex, source = title?.let { "Similar to $it" } ?: "Similar songs")
    }

    fun playMix(trackId: String, title: String?) {
        viewModelScope.launch {
            val picks = matches(trackId)
            if (picks.isEmpty()) {
                feedback.show("No AudioMuse matches in your library for this song.")
            } else {
                playback.playTracks(listOf(trackId) + picks.map { it.track.id }, source = title?.let { "Mix from $it" } ?: "AudioMuse mix")
            }
        }
    }

    fun playAlbumMix(albumId: String, albumName: String) {
        viewModelScope.launch {
            val seeds = catalog.dao().albumTracks(albumId).first()
            playSeededMix(seeds, albumName)
        }
    }

    fun playArtistMix(artistId: String, artistName: String) {
        viewModelScope.launch {
            val seeds = catalog.dao().artistTracks(artistId).first()
            playSeededMix(seeds, artistName)
        }
    }

    private suspend fun playSeededMix(candidateSeeds: List<TrackEntity>, label: String) {
        val skipTagged = playerSettings.prefs.first().skipTagged
        val seeds = (if (skipTagged) candidateSeeds.filterNot { it.skipMix() } else candidateSeeds).take(4)
        if (seeds.isEmpty()) {
            feedback.show("No eligible songs in \"$label\" for an AudioMuse mix.")
            return
        }
        val perSeed = coroutineScope {
            seeds.map { seed ->
                async { matches(seed.id).map { it.track } }
            }.awaitAll()
        }
        val dedup = TrackDeduplicator()
        val combined = ArrayList<TrackEntity>()
        for (seed in seeds) {
            if (dedup.add(seed)) combined += seed
        }
        val maxLen = perSeed.maxOfOrNull { it.size } ?: 0
        for (i in 0 until maxLen) {
            for (list in perSeed) {
                val track = list.getOrNull(i) ?: continue
                if (dedup.add(track)) combined += track
            }
        }
        if (combined.size <= seeds.size) {
            feedback.show("No AudioMuse matches in your library for \"$label\".")
        } else {
            playback.playTracks(combined.map { it.id }, source = "Mix from $label")
        }
    }
}
