package app.winters.octo.desktop.ter0

import androidx.compose.runtime.Composable
import app.winters.octo.design.OctoIcons
import app.winters.octo.desktop.AppState
import app.winters.octo.desktop.library.LibraryIndex
import app.winters.octo.desktop.nav.Page
import app.winters.octo.desktop.pages.SettingRow
import app.winters.octo.desktop.pages.SettingsCard
import app.winters.octo.desktop.pages.SwitchRow
import app.winters.octo.desktop.ui.ChoiceButton
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request

internal fun historyOptions() = buildList {
    add(MixHistory.Auto)
    if (Ter0Settings.lastFmUser.isNotBlank() && Ter0Settings.lastFmKey.isNotBlank()) add(MixHistory.LastFm)
    if (Ter0Settings.listenBrainzUser.isNotBlank()) add(MixHistory.ListenBrainz)
    add(MixHistory.Server)
}

@Composable
fun MixesCard() {
    val choices = historyOptions()
    SettingsCard("Your mixes", OctoIcons.Wave) {
        SettingRow("Listening history", "Automatic uses ${choices[1].label} for recent listening. All-time plays, hearts and ratings come from Navidrome.") {
            ChoiceButton(choices, Ter0Settings.mixHistory.takeIf { it in choices } ?: MixHistory.Auto,
                { it.label }, Ter0Settings::mixHistory, title = "Listening history")
        }
        SwitchRow("Artist photos", "Look up artist photos on TheAudioDB by MusicBrainz ID. Otherwise, rotate covers from your library.",
            Ter0Settings.mixPhotos, change = Ter0Settings::mixPhotos)
    }
}

private suspend fun AppState.profileListens(index: LibraryIndex, source: MixHistory, day: LocalDate): MixListens = coroutineScope {
    val range = StatsRange(day.minusDays(13), day.plusDays(1), "Fortnight", emptyList(), "day")
    when (source) {
        MixHistory.LastFm -> {
            val lfm = LastFm(http, Ter0Settings.lastFmUser.trim(), Ter0Settings.lastFmKey.trim())
            val from = range.fromMs(ZoneId.systemDefault()) / 1000
            val recent = async {
                lfm.chart("user.getweeklytrackchart", "weeklytrackchart", "track",
                    mapOf("from" to "$from", "to" to "${System.currentTimeMillis() / 1000}")).first
            }
            val yearly = async { lfm.chart("user.gettopartists", "topartists", "artist", mapOf("period" to "12month", "limit" to "100")).first }
            val library = ChartLibrary(index)
            MixListens(recent.await().mapNotNull { e -> library.song(e)?.id?.let { it to e.plays } }.toMap(),
                yearly.await().mapNotNull { e -> library.artist(e)?.id?.let { it to e.plays } }.toMap())
        }
        MixHistory.ListenBrainz -> {
            val view = ListenBrainz(http, Ter0Settings.listenBrainzUser.trim()).review(index, range, limit = Int.MAX_VALUE)
            MixListens(view.topSongs.mapNotNull { item -> item.song?.id?.let { it to item.plays } }.toMap(),
                view.topArtists.mapNotNull { item -> (item.open as? Page.Artist)?.id?.let { it to item.plays } }.toMap())
        }
        else -> MixListens()
    }
}

// Keep a day's cards and their tracks across page visits. Only opening a
// particular card requests its AudioMuse matches. Refreshing the library
// discards stale tags, credits and account-specific matches.
internal class MixStore {
    private var library: LibraryIndex? = null
    private var key: List<Any> = emptyList()
    private var mixes = emptyList<Mix>()

    fun clear() {
        library = null
        key = emptyList()
        mixes = emptyList()
    }

    suspend fun cards(app: AppState, index: LibraryIndex, day: LocalDate): List<Mix> {
        val options = historyOptions()
        val source = Ter0Settings.mixHistory.takeIf { it != MixHistory.Auto && it in options } ?: options[1]
        val profile = listOf(day, source, Ter0Settings.profileVersion)
        if (library === index && profile == key) return mixes
        val loaded = withContext(Dispatchers.IO) {
            val listens = try {
                withTimeoutOrNull(12_000) { app.profileListens(index, source, day) }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                null
            }
            val log = if (listens?.songs.isNullOrEmpty() && Ter0Settings.mixHistory != MixHistory.Server) {
                app.plays.log()?.read().orEmpty()
            } else emptyList()
            mixesOf(index, log, history = listens ?: MixListens(), day = day, current = app::currentSong)
        }
        library = index
        key = profile
        mixes = loaded
        return loaded
    }
}

private val photoPace = RequestPace(2100)
private val photos = LinkedHashMap<String, List<String>>()
private val mbidFormat = Regex("[0-9a-f]{8}-(?:[0-9a-f]{4}-){3}[0-9a-f]{12}")

internal fun artistPhotos(json: String, mbid: String): List<String> {
    val rows = (Json.parseToJsonElement(json) as? JsonObject)?.get("artists") as? JsonArray ?: return emptyList()
    fun JsonObject.word(key: String) = (get(key) as? JsonPrimitive)?.contentOrNull
    val artist = rows.filterIsInstance<JsonObject>().firstOrNull { it.word("strMusicBrainzID").identifier() == mbid } ?: return emptyList()
    return listOf("strArtistThumb", "strArtistFanart", "strArtistFanart2", "strArtistFanart3", "strArtistFanart4")
        .mapNotNull { artist.word(it)?.toHttpUrlOrNull() }
        .filter { it.isHttps && it.host.endsWith(".theaudiodb.com") && it.encodedPath.startsWith("/images/media/artist/") }
        .map { it.toString() }.distinct()
}

// No name searches or shared profile credentials. Fetch only for visible
// artists, rotate once a day and let the normal image loader cache the files.
internal suspend fun mixPhoto(http: OkHttpClient, mix: Mix): String? {
    val id = mix.artistMbid.identifier()?.takeIf(mbidFormat::matches) ?: return null
    val options = photos[id] ?: run {
        photoPace.waitTurn()
        photos[id] ?: withContext(Dispatchers.IO) {
            val request = Request.Builder().url("https://www.theaudiodb.com/api/v1/json/123/artist-mb.php?i=$id").build()
            try {
                http.newCall(request).execute().use { response ->
                    photoPace.observe(response)
                    if (response.isSuccessful) artistPhotos(response.body.string(), id) else emptyList()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                emptyList()
            }
        }.also {
            photos[id] = it
            if (photos.size > 100) photos.remove(photos.keys.first())
        }
    }
    return if (options.isEmpty()) null else options[(mix.day.toEpochDay().toInt() + id.hashCode()).mod(options.size)]
}
