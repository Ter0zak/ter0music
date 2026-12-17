package app.winters.octo.ui.home

import app.winters.octo.playlists.displayPlaylistName

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import app.winters.octo.catalog.PlaylistSummary
import app.winters.octo.ui.common.Artwork
import app.winters.octo.ui.common.PlaylistArtwork
import app.winters.octo.ui.nav.LikedRoute
import app.winters.octo.ui.nav.PlaylistRoute
import app.winters.octo.ui.nav.PlaylistsRoute
import app.winters.octo.ui.playlist.PlaylistCover
import app.winters.octo.ui.playlist.PlaylistSheetsViewModel
import app.winters.octo.ui.nav.ChartsRoute
import app.winters.octo.ui.nav.HomeSectionsRoute
import androidx.activity.compose.LocalActivity
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.LaunchedEffect
import app.winters.octo.design.LocalReduceMotion
import app.winters.octo.design.OctoDuration
import app.winters.octo.design.OctoMotion
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.NavKey
import app.winters.octo.catalog.AlbumEntity
import app.winters.octo.catalog.TrackEntity
import app.winters.octo.design.AccentButton
import app.winters.octo.design.ButtonSize
import app.winters.octo.design.GlazeButton
import app.winters.octo.design.OctoIcons
import app.winters.octo.design.OctoColors
import app.winters.octo.design.OctoType
import app.winters.octo.design.glassPanel
import app.winters.octo.device.Access
import app.winters.octo.discovery.Station
import app.winters.octo.home.EDIT_HOME
import app.winters.octo.home.HomeSection
import app.winters.octo.home.releaseText
import app.winters.octo.mixes.Mix
import app.winters.octo.ui.nav.AllMixesRoute
import app.winters.octo.ui.nav.MixDetailRoute
import app.winters.octo.ui.common.AlbumCard
import app.winters.octo.ui.common.ArtistCircle
import app.winters.octo.ui.common.LibrarySourceActions
import app.winters.octo.ui.common.PageHeader
import app.winters.octo.ui.common.RootHeaderActions
import app.winters.octo.ui.common.QuietButton
import app.winters.octo.ui.common.SectionTitle
import app.winters.octo.ui.common.SongCard
import app.winters.octo.ui.common.rememberCopyNoticeAsk
import app.winters.octo.ui.common.accessButtonLabel
import app.winters.octo.ui.common.rememberAccessRequest
import app.winters.octo.ui.common.screenPadding
import app.winters.octo.ui.nav.AlbumRoute
import app.winters.octo.ui.nav.ArtistRoute
import app.winters.octo.ui.nav.FavouritesRoute
import app.winters.octo.ui.nav.HistoryRoute
import app.winters.octo.ui.nav.ServerListRoute
import app.winters.octo.discovery.isRadio
import app.winters.octo.home.mixGroup
import app.winters.octo.home.shows
import app.winters.octo.liveradio.LiveShelfEntry
import app.winters.octo.liveradio.LiveStation
import app.winters.octo.liveradio.StationAction
import app.winters.octo.liveradio.liveShelf
import app.winters.octo.ui.common.Choice
import app.winters.octo.ui.common.ChoiceRequest
import app.winters.octo.ui.common.LocalChoiceSheet
import app.winters.octo.ui.common.choiceAnchor
import app.winters.octo.ui.menu.CollectionTarget
import app.winters.octo.ui.menu.LocalSongMenu
import app.winters.octo.ui.liveradio.FindNearCard
import app.winters.octo.ui.liveradio.KeptStationCard
import app.winters.octo.ui.nav.LiveRadioNearRoute

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(onOpen: (NavKey) -> Unit, vm: HomeViewModel = hiltViewModel(), playlistsVm: PlaylistSheetsViewModel = hiltViewModel()) {
    val playlists by playlistsVm.playlists.collectAsStateWithLifecycle()
    val access by vm.library.access.collectAsStateWithLifecycle()
    val recent by vm.recent.collectAsStateWithLifecycle()
    val librarySongs by vm.librarySongs.collectAsStateWithLifecycle()
    val accessDismissed by vm.accessDismissed.collectAsStateWithLifecycle()
    val recentlyPlayed by vm.recentlyPlayed.collectAsStateWithLifecycle()
    val mostPlayed by vm.mostPlayed.collectAsStateWithLifecycle()
    val mostPlayedCounts by vm.mostPlayedCounts.collectAsStateWithLifecycle()
    val pinned by vm.pinned.collectAsStateWithLifecycle()
    val favouriteAlbums by vm.favouriteAlbums.collectAsStateWithLifecycle()
    val rediscovery by vm.rediscovery.collectAsStateWithLifecycle()
    val playCountsProblem by vm.playCountsProblem.collectAsStateWithLifecycle()
    val sections by vm.sections.collectAsStateWithLifecycle()
    val keptStations by vm.keptStations.collectAsStateWithLifecycle()
    val newReleases by vm.newReleases.collectAsStateWithLifecycle()
    val albumDates by vm.albumDates.collectAsStateWithLifecycle()
    val mixes by vm.yourMixes.collectAsStateWithLifecycle()
    val mixPhotos by vm.mixPhotosEnabled.collectAsStateWithLifecycle()
    val copyCard by vm.copyCard.collectAsStateWithLifecycle()
    val copyWait by vm.copyWait.collectAsStateWithLifecycle()
    val sheet = LocalChoiceSheet.current
    val activity = LocalActivity.current
    val noticeAsk = rememberCopyNoticeAsk()
    // The Live radio shelf: the way to stations near the listener, then the
    // server's stations and the ones kept on this phone.
    val liveRadio: LazyListScope.(String) -> Unit = { title ->
        liveRadioShelf(
            title,
            liveShelf(vm.stations.filter { it.streamUrl != null }, keptStations.stations),
            vm.startingStation,
            onFindNear = { onOpen(LiveRadioNearRoute) },
            onPlay = vm::playLive,
            onKeptMenu = { station ->
                sheet.show(ChoiceRequest(station.name, listOf(Choice(StationAction.Remove.label)), selected = -1) { vm.removeKept(station) })
            },
        )
    }

    LifecycleResumeEffect(Unit) {
        vm.onShown()
        playlistsVm.freshen()
        onPauseOrDispose { vm.leftHome(turning = activity?.isChangingConfigurations == true) }
    }

    PullToRefreshBox(
        isRefreshing = vm.refreshing,
        onRefresh = vm::refresh,
        modifier = Modifier.fillMaxSize(),
    ) {
        LazyColumn(Modifier.fillMaxSize(), contentPadding = screenPadding()) {
            val layout = homeLayout(access, accessDismissed, librarySongs)
            // Edit Home sits quietly at the end of the title's line once
            // the shelves are drawn.
            item {
                PageHeader(
                    "Home",
                    onBack = null,
                    trailing = { RootHeaderActions(onOpen) },
                )
            }
            if (layout.askAccess) item(key = "access") { AccessCard(access, vm) }
            item(key = "resume") { ResumeCard() }
            item(key = "whats-new") { WhatsNewCard() }
            copyCard?.let { card -> item(key = "copy") { CopySlot(card, vm, noticeAsk, Modifier.animateItem()) } }
            when {
                layout.empty -> {
                    // Until whether the server's music is on its way is read,
                    // neither its card nor this note shows.
                    if (copyCard == null && copyWait != null) item(key = "empty") { EmptyCard(offerAccess = !layout.askAccess) }
                    // An empty library is where the charts and live radio
                    // help most: music to start from.
                    songShelf("Charts", vm.charts, vm::play, onTitle = { onOpen(ChartsRoute) })
                    if (sections?.shows(HomeSection.InternetRadio) != false) liveRadio(HomeSection.InternetRadio.title)
                }
                layout.shelves -> {
                    item(key = "quick-library") {
                        QuickLibrary(playlists, recentlyPlayed.orEmpty(), onOpen, vm::playFavorites)
                    }
                    newReleases?.let { (title, albums) ->
                        shelf(title, albums, onOpen, detail = { releaseText(it, albumDates) })
                    }
                    mixesShelf(mixes, mixPhotos, vm, onOpen)
                    playlistShelf(playlists, onOpen)
                    item(key = "edit-home") {
                        Box(Modifier.padding(horizontal = 20.dp)) { QuietButton(EDIT_HOME) { onOpen(HomeSectionsRoute) } }
                    }
                    // The shelves in the order kept in Settings, the hidden
                    // ones left out. Nothing is drawn until the order is read.
                    val order = sections
                    val shown = order?.filter { it.shown }.orEmpty()
                    // Play counts that cannot be read now say so once, where
                    // the first shelf made from them would be.
                    val problemAt = playCountsProblem?.let { shown.firstOrNull { it.section in PlayCountShelves }?.section }
                    shown.forEach { entry ->
                        val title = entry.section.title
                        if (entry.section == problemAt) playCountsCard(title, playCountsProblem.orEmpty(), vm::retryPlayCounts)
                        when (entry.section) {
                            HomeSection.Pinned -> pinnedShelf(pinned, onOpen)
                            HomeSection.RecentlyPlayed -> shelf(title, recentlyPlayed.orEmpty(), onOpen, onTitle = { onOpen(HistoryRoute()) })
                            HomeSection.MadeForYou -> stationShelf(title, vm.madeForYou, vm.startingStation, onOpen, vm::playStation)
                            HomeSection.Stations -> stationShelf(title, vm.stations.filter { it.streamUrl == null }, vm.startingStation, onOpen, vm::playStation)
                            HomeSection.InternetRadio -> liveRadio(title)
                            HomeSection.YearMixes, HomeSection.GenreMixes, HomeSection.ArtistMixes, HomeSection.CountryMixes ->
                                stationShelf(title, vm.mixes[entry.section.mixGroup].orEmpty(), vm.startingStation, onOpen, vm::playStation)
                            HomeSection.RecentlyAdded -> shelf(title, recent.orEmpty(), onOpen)
                            HomeSection.MostPlayed -> songShelf(title, mostPlayed.orEmpty(), vm::play, onTitle = { onOpen(HistoryRoute(mostPlayed = true)) }, counts = mostPlayedCounts.orEmpty())
                            HomeSection.FavoriteAlbums -> shelf(title, favouriteAlbums, onOpen, onTitle = { onOpen(FavouritesRoute(albums = true)) })
                            HomeSection.Charts -> songShelf(title, vm.charts, vm::play, onTitle = { onOpen(ChartsRoute) })
                            HomeSection.Artists -> artistShelf(vm, onOpen)
                            HomeSection.SomethingDifferent -> shelf(title, vm.surprise, onOpen)
                            HomeSection.NotPlayedLately -> shelf(title, rediscovery?.notPlayedLately.orEmpty(), onOpen)
                            HomeSection.NeverFinished -> shelf(title, rediscovery?.neverFinished.orEmpty(), onOpen)
                            HomeSection.NeverPlayed -> shelf(title, rediscovery?.neverPlayed.orEmpty(), onOpen)
                        }
                    }
                }
            }
        }
    }
}

// A part of Home that glides to its new place when the shelves are
// reordered or one is shown or hidden.
private fun LazyListScope.mixesShelf(
    mixes: List<Mix>,
    mixPhotos: Boolean,
    vm: HomeViewModel,
    onOpen: (NavKey) -> Unit,
) {
    if (mixes.isEmpty()) return
    moving(key = "title:your-mixes") { ShelfTitle("Your mixes") { onOpen(AllMixesRoute) } }
    moving(key = "row:your-mixes") {
        LazyRow(
            contentPadding = PaddingValues(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            items(mixes.take(12), key = { it.id }) { mix ->
                val photoUrl by produceState<String?>(null, mix.id, mix.day, mixPhotos) {
                    value = if (mixPhotos) vm.mixPhoto(mix) else null
                }
                Column(Modifier.width(150.dp).clickable { onOpen(MixDetailRoute(mix.id)) }) {
                    MixCover(mix, photoUrl, 150.dp)
                    Text(
                        mix.title,
                        Modifier.padding(top = 8.dp),
                        color = OctoColors.TextPrimary,
                        style = OctoType.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        mix.sub,
                        color = OctoColors.TextMuted,
                        style = OctoType.caption,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

private fun LazyListScope.playlistShelf(lists: List<PlaylistSummary>, onOpen: (NavKey) -> Unit) {
    item(key = "your-playlists-title") { ShelfTitle("Your playlists") { onOpen(PlaylistsRoute) } }
    item(key = "your-playlists") {
        LazyRow(contentPadding = PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            items(lists.take(12), key = { it.id }) { list ->
                Column(Modifier.width(112.dp).clickable { onOpen(PlaylistRoute(list.id)) }) {
                    PlaylistArtwork(list.id, list.name, list.covers, 112.dp, serverId = list.serverId) {
                        PlaylistCover(list.covers, 112.dp)
                    }
                    Text(displayPlaylistName(list.name), Modifier.padding(top = 6.dp), color = OctoColors.TextPrimary, style = OctoType.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

private sealed interface QuickTile {
    data object Favorites : QuickTile
    data class Playlist(val playlist: PlaylistSummary) : QuickTile
    data class Album(val album: AlbumEntity) : QuickTile
}

@Composable
private fun QuickLibrary(
    playlists: List<PlaylistSummary>,
    recent: List<AlbumEntity>,
    onOpen: (NavKey) -> Unit,
    onPlayFavorites: (Boolean) -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    val menus = LocalSongMenu.current.collections
    val sheet = LocalChoiceSheet.current
    val left: List<QuickTile> = listOf(QuickTile.Favorites) + playlists.take(2).map { QuickTile.Playlist(it) }
    val right: List<QuickTile> = recent.take(3).map { QuickTile.Album(it) }
    val rowCount = maxOf(left.size, right.size)
    Column(Modifier.padding(horizontal = 20.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        for (row in 0 until rowCount) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val slots = listOf(left.getOrNull(row), right.getOrNull(row))
                for (tile in slots) {
                    if (tile == null) {
                        Box(Modifier.weight(1f))
                        continue
                    }
                    val onClick: () -> Unit = when (tile) {
                        QuickTile.Favorites -> { { onOpen(LikedRoute) } }
                        is QuickTile.Playlist -> { { onOpen(PlaylistRoute(tile.playlist.id)) } }
                        is QuickTile.Album -> { { onOpen(AlbumRoute(tile.album.id)) } }
                    }
                    val onLongClick: () -> Unit = {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        when (tile) {
                            QuickTile.Favorites -> sheet.show(
                                ChoiceRequest(
                                    "Favorites",
                                    listOf(Choice("Play Favorites"), Choice("Shuffle Favorites")),
                                    selected = -1,
                                ) { index -> onPlayFavorites(index == 1) },
                            )
                            is QuickTile.Playlist -> menus.open(CollectionTarget.Playlist(tile.playlist.id))
                            is QuickTile.Album -> menus.open(CollectionTarget.Album(tile.album.id))
                        }
                    }
                    Row(
                        Modifier.weight(1f).height(52.dp).background(OctoColors.BackgroundTertiary, RoundedCornerShape(10.dp))
                            .combinedClickable(onClick = onClick, onLongClick = onLongClick).padding(horizontal = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        when (tile) {
                            QuickTile.Favorites -> {
                                Icon(painterResource(OctoIcons.Liked), null, Modifier.padding(8.dp), tint = OctoColors.Accent)
                                Text("Favorites", style = OctoType.bodySmall, color = OctoColors.TextPrimary, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            }
                            is QuickTile.Playlist -> {
                                PlaylistArtwork(tile.playlist.id, tile.playlist.name, tile.playlist.covers, 40.dp, serverId = tile.playlist.serverId) {
                                    PlaylistCover(tile.playlist.covers, 40.dp)
                                }
                                Text(displayPlaylistName(tile.playlist.name), style = OctoType.bodySmall, color = OctoColors.TextPrimary, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            }
                            is QuickTile.Album -> {
                                Artwork(tile.album.artwork, 40.dp)
                                Text(tile.album.title, style = OctoType.bodySmall, color = OctoColors.TextPrimary, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun LazyListScope.moving(key: String, content: @Composable () -> Unit) {
    item(key = key) { Box(Modifier.animateItem()) { content() } }
}

// A row of the library's artists, picked at random.
private fun LazyListScope.artistShelf(vm: HomeViewModel, onOpen: (NavKey) -> Unit) {
    if (vm.artists.isEmpty()) return
    val title = HomeSection.Artists.title
    moving(key = "title:$title") { SectionTitle(title, Modifier.padding(top = 18.dp)) }
    moving(key = "row:$title") {
        LazyRow(
            contentPadding = PaddingValues(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            items(vm.artists, key = { it.id }) { artist ->
                ArtistCircle(artist) { onOpen(ArtistRoute(artist.id)) }
            }
        }
    }
}

private fun LazyListScope.shelf(
    title: String,
    albums: List<AlbumEntity>,
    onOpen: (NavKey) -> Unit,
    onTitle: (() -> Unit)? = null,
    detail: ((AlbumEntity) -> String?)? = null,
) {
    if (albums.isEmpty()) return
    moving(key = "title:$title") { ShelfTitle(title, onTitle) }
    moving(key = "row:$title") {
        LazyRow(
            contentPadding = PaddingValues(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            items(albums, key = { it.id }) { album ->
                AlbumCard(album, onClick = { onOpen(AlbumRoute(album.id)) }, detail = detail?.invoke(album))
            }
        }
    }
}

// The shelves made from play counts.
private val PlayCountShelves = setOf(
    HomeSection.RecentlyPlayed,
    HomeSection.MostPlayed,
    HomeSection.NotPlayedLately,
    HomeSection.NeverFinished,
    HomeSection.NeverPlayed,
)

// Play counts that cannot be brought up to date, under the shelf's title:
// why, and Try again.
private fun LazyListScope.playCountsCard(title: String, words: String, onTryAgain: () -> Unit) {
    moving(key = "title:$title") { ShelfTitle(title, null) }
    moving(key = "play-counts") {
        Column(
            Modifier
                .padding(horizontal = 20.dp)
                .fillMaxWidth()
                .glassPanel(RoundedCornerShape(20.dp))
                .padding(20.dp),
        ) {
            Text(words, style = OctoType.bodySmall, color = OctoColors.TextSecondary)
            AccentButton("Try again", onClick = onTryAgain, size = ButtonSize.Medium, modifier = Modifier.padding(top = 12.dp))
        }
    }
}

// A row of songs; tapping one plays the row from that song.
private fun LazyListScope.songShelf(
    title: String,
    tracks: List<TrackEntity>,
    onPlay: (List<TrackEntity>, Int) -> Unit,
    onTitle: (() -> Unit)? = null,
    counts: Map<String, Int> = emptyMap(),
) {
    if (tracks.isEmpty()) return
    moving(key = "title:$title") { ShelfTitle(title, onTitle) }
    moving(key = "row:$title") {
        LazyRow(
            contentPadding = PaddingValues(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            itemsIndexed(tracks, key = { _, track -> track.id }) { index, track ->
                SongCard(track, playCount = counts[track.id], onClick = { onPlay(tracks, index) })
            }
        }
    }
}

// A shelf's name. One that leads to a page of its own is a button, with a
// chevron saying so.
@Composable
private fun ShelfTitle(title: String, onClick: (() -> Unit)?) {
    if (onClick == null) {
        SectionTitle(title, Modifier.padding(top = 18.dp))
        return
    }
    Row(
        Modifier
            .padding(top = 18.dp)
            .clickable(role = Role.Button, onClickLabel = "Open $title", onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SectionTitle(title)
        // Drawn into the title's own end margin, close to the words.
        Icon(
            painterResource(OctoIcons.Chevron),
            contentDescription = null,
            tint = OctoColors.TextMuted,
            modifier = Modifier.offset(x = (-16).dp).size(22.dp),
        )
    }
}

// The server's stations, or the lists it made for the listener; tapping
// one opens what it has lined up, its play button plays it.
private fun LazyListScope.stationShelf(
    title: String,
    stations: List<Station>,
    starting: String?,
    onOpen: (NavKey) -> Unit,
    onPlay: (Station) -> Unit,
) {
    if (stations.isEmpty()) return
    moving(key = "title:$title") { SectionTitle(title, Modifier.padding(top = 18.dp)) }
    moving(key = "row:$title") {
        LazyRow(
            contentPadding = PaddingValues(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            items(stations, key = { it.id }) { station ->
                StationCard(
                    station,
                    starting = station.id == starting,
                    onOpen = { onOpen(ServerListRoute(station.id, station.name, station.artwork, radio = station.isRadio)) },
                    onPlay = { onPlay(station) },
                )
            }
        }
    }
}

// Live radio: always there, led by the card to stations near the listener,
// then the server's stations and those kept on this phone. A server station
// or a kept one plays at a tap; a long press on a kept one offers to remove it.
private fun LazyListScope.liveRadioShelf(
    title: String,
    entries: List<LiveShelfEntry>,
    starting: String?,
    onFindNear: () -> Unit,
    onPlay: (List<LiveShelfEntry>, Int) -> Unit,
    onKeptMenu: (LiveStation) -> Unit,
) {
    moving(key = "title:$title") { SectionTitle(title, Modifier.padding(top = 18.dp)) }
    moving(key = "row:$title") {
        LazyRow(
            contentPadding = PaddingValues(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item(key = "find-near") { FindNearCard(onFindNear) }
            itemsIndexed(entries, key = { _, it -> it.key }) { index, entry ->
                when (entry) {
                    is LiveShelfEntry.Server -> StationCard(
                        entry.station,
                        starting = entry.station.id == starting,
                        onOpen = { onPlay(entries, index) },
                        onPlay = { onPlay(entries, index) },
                    )
                    is LiveShelfEntry.Kept -> KeptStationCard(
                        entry.station,
                        onPlay = { onPlay(entries, index) },
                        onLongPress = { onKeptMenu(entry.station) },
                        modifier = Modifier.choiceAnchor(LocalChoiceSheet.current),
                    )
                }
            }
        }
    }
}

// A quiet ask for the music on the phone, above everything else. "Not now"
// puts it away for good; the empty Library pages still offer access.
@Composable
private fun AccessCard(access: Access, vm: HomeViewModel) {
    val requestAccess = rememberAccessRequest(vm.library, access)
    Column(
        Modifier
            .padding(horizontal = 20.dp)
            .padding(bottom = 12.dp)
            .fillMaxWidth()
            .glassPanel(RoundedCornerShape(20.dp))
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text("Music on this phone", style = OctoType.bodySmall, color = OctoColors.TextPrimary)
        Text(
            "Allow access to play the music already on your phone here too.",
            style = OctoType.caption,
            color = OctoColors.TextSecondary,
        )
        Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            AccentButton(if (access == Access.DeniedForever) accessButtonLabel(access) else "Allow", onClick = requestAccess)
            GlazeButton("Not now", onClick = vm::dismissAccess)
        }
    }
}

// Home's one copy slot: the hero, banner, done card and failed card take
// turns in it, fading between each other while it settles to the new size.
// `noticeAsk` offers a notification for while the copy runs.
@Composable
private fun CopySlot(card: HomeCopyCard, vm: HomeViewModel, noticeAsk: (() -> Unit)?, modifier: Modifier) {
    val still = LocalReduceMotion.current
    val done = (card as? HomeCopyCard.Here)?.token
    LaunchedEffect(done) { vm.copyCardShown(done) }
    AnimatedContent(
        card,
        modifier,
        transitionSpec = {
            (fadeIn(tween(OctoDuration.Card)) togetherWith fadeOut(tween(OctoDuration.Card)))
                .using(SizeTransform(clip = false) { _, _ -> if (still) snap() else OctoMotion.calm() })
        },
        contentKey = { it.slotKind() },
        label = "copy slot",
    ) { shown ->
        when (shown) {
            is HomeCopyCard.Coming -> if (shown.big) CopyHero(shown, onAsk = noticeAsk) else CopyBanner(shown)
            is HomeCopyCard.Here -> CopyDone(shown, onDismiss = { vm.dismissCopy(shown.token) })
            is HomeCopyCard.Stopped -> CopyFailed(shown, onTryAgain = vm::tryCopyAgain)
        }
    }
}

// Cards of one kind change in place; another kind fades in.
private fun HomeCopyCard.slotKind(): String = when (this) {
    is HomeCopyCard.Coming -> if (big) "hero" else "banner"
    is HomeCopyCard.Here -> "done"
    is HomeCopyCard.Stopped -> if (big) "stopped" else "stopped-banner"
}

// A library with no songs at all, from anywhere. `offerAccess` is off
// while the access card above already asks.
@Composable
private fun EmptyCard(offerAccess: Boolean) {
    Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("No music yet", style = OctoType.headline, color = OctoColors.TextPrimary)
        Text(
            "Songs on this phone and on your server show up here on their own.",
            style = OctoType.bodySmall,
            color = OctoColors.TextMuted,
        )
        LibrarySourceActions(Modifier.padding(top = 12.dp), offerAccess = offerAccess)
    }
}
