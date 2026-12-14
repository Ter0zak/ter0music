package app.winters.octo.desktop.ter0

import app.winters.octo.theme.ThemeChoice

// ter0music: the app's own name and id, kept in one place.
// ter0music is a personal build based on Octo Player (GPL-3.0). "Octo" and its
// logo belong to their owner, so nothing the user sees carries them.
object Brand {
    // What the window, tray, MPRIS and notifications show.
    const val NAME = "ter0music"

    // The credit on the About page. GPL-3.0 keeps the original notices.
    const val CREDIT = "Based on Octo Player by Brandon Winters. Licensed under the GPL, version 3 or later."

    // The name in the Discord status's picture captions ("Octo" in Octo's tests).
    val SHOWN_NAME: String = if (System.getProperty("ter0.upstreamLook") == "true") "Octo" else NAME

    // Folder names, the desktop entry, the MPRIS bus name and the client name
    // Navidrome sees.
    const val ID = "ter0music"

    // ter0music never updates itself: new versions come from its own repo.
    const val SELF_UPDATE = false

    // Octo registers itself as a launcher and as the octo:// link handler.
    // ter0music's package installs its own launcher, and needs no links.
    const val REGISTER_DESKTOP_ENTRY = false

    // Closing the window leaves ter0music playing in the tray (Octo's default is off).
    const val CLOSE_TO_TRAY = true

    // The quality badge in the player bar (ter0/QualityBadge.kt); not in
    // Octo's tests (ter0.upstreamLook), which measure its bar.
    val QUALITY_BADGE: Boolean = System.getProperty("ter0.upstreamLook") != "true"

    // The ter0music theme is the default and is offered in Settings >
    // Appearance; Octo's tests keep Octo's own.
    val DEFAULT_THEME: ThemeChoice = if (System.getProperty("ter0.upstreamLook") == "true") ThemeChoice.Octo else ThemeChoice.Ter0

    val COVER_PLAY_BUTTON: Boolean = System.getProperty("ter0.upstreamLook") != "true"
    val PLAYLIST_GRID: Boolean = System.getProperty("ter0.upstreamLook") != "true"

    // Favorites as a playlist (ter0/Favourites.kt): at the top of the
    // sidebar's playlists with its cover, and a playlist's header on its page.
    val FAVOURITES_AS_PLAYLIST: Boolean = System.getProperty("ter0.upstreamLook") != "true"

    // Playlists' own covers from Navidrome, Octo's designed cover for the
    // rest (ter0/OwnCovers.kt).
    val OWN_PLAYLIST_COVERS: Boolean = System.getProperty("ter0.upstreamLook") != "true"

    // Home is the title bar's logo, so the sidebar has no Home row; nor a
    // Folders one (the music folders, not wanted here).
    val HOME_IN_TITLE_BAR: Boolean = System.getProperty("ter0.upstreamLook") != "true"
    val FOLDERS_PAGE: Boolean = System.getProperty("ter0.upstreamLook") == "true"

    // Pages' headers with Play under the name and a bigger picture (ter0/Headers.kt).
    val ACTIONS_UNDER_NAME: Boolean = System.getProperty("ter0.upstreamLook") != "true"

    // An artist's releases on one shelf (ter0/Releases.kt), and monthly
    // playlists in year folders (ter0/YearFolders.kt), each with a switch.
    val CONDENSE_RELEASES: Boolean = System.getProperty("ter0.upstreamLook") != "true"
    val YEAR_FOLDERS: Boolean = System.getProperty("ter0.upstreamLook") != "true"

    // Playlist folders kept by this app when the server keeps none
    // (ter0/LocalFolders.kt), and room for the sidebar's scrollbar beside the
    // Playlists title's buttons.
    val LOCAL_FOLDERS: Boolean = System.getProperty("ter0.upstreamLook") != "true"
    val SCROLLBAR_ROOM: Boolean = System.getProperty("ter0.upstreamLook") != "true"

    // Artists in rounded squares (ter0/ArtistShapes.kt), and a refresh
    // button in the title bar (ter0/Refresh.kt).
    val SQUARE_ARTISTS: Boolean = System.getProperty("ter0.upstreamLook") != "true"
    val REFRESH_BUTTON: Boolean = System.getProperty("ter0.upstreamLook") != "true"

    // The player as a strip along the window's foot, Sonor's way, in place
    // of the floating bar; the queue's clearing and Autoplay as buttons.
    val PLAYER_STRIP: Boolean = System.getProperty("ter0.upstreamLook") != "true"
    val MINI_CONTROLS: Boolean = System.getProperty("ter0.upstreamLook") != "true"
    val QUEUE_BUTTONS: Boolean = System.getProperty("ter0.upstreamLook") != "true"

    // Sidebar entries hidden and moved by the listener; a playlist's cover there plays it.
    val SIDEBAR_LAYOUT: Boolean = System.getProperty("ter0.upstreamLook") != "true"

    // Spotify's search: the field in the middle of the title bar, and what
    // is typed shows on the Search page as it is typed (the list under the
    // field keeps the recent searches and the > commands).
    val SEARCH_IN_TITLE_BAR: Boolean = System.getProperty("ter0.upstreamLook") != "true"

    // The artist page: Popular mixing the listener's plays with Last.fm's,
    // "Fans also like", About at the foot with links out.
    val ARTIST_EXTRAS: Boolean = System.getProperty("ter0.upstreamLook") != "true"

    // The Stats page, under Your music (Stats.kt).
    val STATS_PAGE: Boolean = System.getProperty("ter0.upstreamLook") != "true"

    // Latin letters find names in Hangul and kana (Romanize.kt).
    val ROMANIZED_SEARCH: Boolean = System.getProperty("ter0.upstreamLook") != "true"

    val HOME_RESUME_ROW: Boolean = System.getProperty("ter0.upstreamLook") != "true"

    // Home's New releases shelf, by full release date (NewReleases.kt).
    val NEW_RELEASES: Boolean = System.getProperty("ter0.upstreamLook") != "true"

    // A live list saved on Navidrome as a smart playlist (SmartPlaylists.kt).
    val SMART_PLAYLISTS: Boolean = System.getProperty("ter0.upstreamLook") != "true"

    // "About the artist" at the foot of the Info panel (AboutArtist.kt).
    val ABOUT_ARTIST: Boolean = System.getProperty("ter0.upstreamLook") != "true"

    // Album, artist and playlist headers washed in their cover's colour (HeaderFade.kt).
    val HEADER_FADE: Boolean = System.getProperty("ter0.upstreamLook") != "true"

    // Plasma's file window through kdialog (KdeFiles.kt).
    val KDE_FILES: Boolean = System.getProperty("ter0.upstreamLook") != "true"

    // AudioMuse-AI's sonic mix, song path and "Sounds like" (Sonic.kt).
    val SONIC: Boolean = System.getProperty("ter0.upstreamLook") != "true"

    val COMPACT_INFO: Boolean = System.getProperty("ter0.upstreamLook") != "true"
    val HOME_MIXES: Boolean = System.getProperty("ter0.upstreamLook") != "true"
    val AUTOMATIC_FILTER: Boolean = System.getProperty("ter0.upstreamLook") != "true"
    val PLAIN_PLAYBACK: Boolean = System.getProperty("ter0.upstreamLook") != "true"

    // Stars set with a click in song tables; the pink Discord mark (RatingStars.kt).
    val CLICK_STARS: Boolean = System.getProperty("ter0.upstreamLook") != "true"

    // Octo-server features behind a switch (OctoExtras.kt).
    val OCTO_SWITCH: Boolean = System.getProperty("ter0.upstreamLook") != "true"

    // The title bar's Update button (Updater.kt).
    val UPDATER: Boolean = System.getProperty("ter0.upstreamLook") != "true"

    fun themeShown(choice: ThemeChoice): Boolean = choice != ThemeChoice.Ter0 || System.getProperty("ter0.upstreamLook") != "true"
    fun themeLabel(choice: ThemeChoice): String =
        if (choice == ThemeChoice.Octo && DEFAULT_THEME == ThemeChoice.Ter0) "Midnight" else choice.label

    val themeLabels = ThemeChoice.entries.filter(::themeShown).map(::themeLabel)

    // Sound and Settings sit in the title bar at the top right, not at the
    // foot of the sidebar. Octo's tests (ter0.upstreamLook) keep them in the sidebar.
    val SETTINGS_IN_TITLE_BAR: Boolean = System.getProperty("ter0.upstreamLook") != "true"

    // Octo's live (internet) radio: off. Song radio, mixed from the library, stays.
    // On in tests run with Octo's own look (ter0.upstreamLook), which check it.
    val LIVE_RADIO: Boolean = System.getProperty("ter0.upstreamLook") == "true"

    // Where a crash report's "Report on GitHub" goes: ter0music's own
    // repository, not Octo's, whose developer can't fix ter0music's changes.
    const val ISSUES_REPO = "Ter0zak/ter0music"
}

// Octo's crash-report draft, pointed at ter0music's repository.
fun ter0Issue(draft: app.winters.octo.diagnostics.crash.Draft): app.winters.octo.diagnostics.crash.Draft {
    val from = "https://github.com/${draft.repo}/"
    val to = "https://github.com/${Brand.ISSUES_REPO}/"
    return draft.copy(
        repo = Brand.ISSUES_REPO,
        url = draft.url.replace(from, to),
        urlNoCopy = draft.urlNoCopy.replace(from, to),
        urlPrefix = draft.urlPrefix.replace(from, to),
    )
}
