package app.winters.octo.offline

import android.content.Context
import app.winters.octo.OctoApp
import app.winters.octo.playlists.PlaylistArt
import coil3.SingletonImageLoader
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject

class CoverCache @Inject constructor(
    @ApplicationContext private val context: Context,
    private val playlistArt: PlaylistArt,
) {
    private val loader get() = OctoApp.coverLoader ?: SingletonImageLoader.get(context)

    suspend fun usedBytes(): Long = withContext(Dispatchers.IO) {
        (loader.diskCache?.size ?: 0L) + playlistArt.diskBytes()
    }

    suspend fun clear() = withContext(Dispatchers.IO) {
        val images = loader
        images.memoryCache?.clear()
        images.diskCache?.clear()
        playlistArt.clearCache()
    }
}
