package app.winters.octo.desktop.ter0

// A playlist page's line without who made it and whether it's public (one
// listener, all of them theirs and private), unless asked for in Settings >
// Appearance > Playlists. Octo's tests keep both.
const val PLAYLIST_OWNER = "Show who made a playlist"

object PlaylistFacts {
    val owner: Boolean get() = System.getProperty("ter0.upstreamLook") == "true" || Ter0Settings.playlistOwner
}
