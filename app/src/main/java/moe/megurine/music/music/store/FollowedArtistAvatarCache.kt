package moe.megurine.music.music.store
import android.content.Context
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import moe.megurine.music.music.FollowedArtist
import moe.megurine.music.music.api.HttpClient

internal object FollowedArtistAvatarCache {
    private const val DIR = "followed_artist_avatars"

    private fun dir(context: Context): File = File(context.applicationContext.cacheDir, DIR)

    private fun nameOf(artist: FollowedArtist): String {
        val key = "${artist.pluginId}\u0000${artist.name}\u0000${artist.id}"
        return "${Integer.toHexString(key.hashCode())}.img"
    }

    fun path(context: Context, artist: FollowedArtist): String? {
        val file = File(dir(context), nameOf(artist))
        return if (file.isFile && file.length() > 0L) file.absolutePath else null
    }

    suspend fun ensure(context: Context, artist: FollowedArtist) = withContext(Dispatchers.IO) {
        val url = artist.avatar
        if (url.isBlank()) return@withContext
        val parent = dir(context).apply { if (!exists() && !mkdirs()) return@withContext }
        val target = File(parent, nameOf(artist))
        if (target.isFile && target.length() > 0L) return@withContext
        val temp = File(parent, "${target.name}.tmp")
        val code = HttpClient.downloadTo(url, temp)
        if (code in 200..299 && temp.length() > 0L) {
            if (target.exists()) target.delete()
            temp.renameTo(target)
        } else {
            runCatching { temp.delete() }
        }
    }

    fun prune(context: Context, artists: List<FollowedArtist>) {
        val keep = artists.map { nameOf(it) }.toHashSet()
        runCatching {
            dir(context).listFiles()?.forEach { file ->
                if (file.name !in keep) file.delete()
            }
        }.let {}
    }

    fun clear(context: Context) {
        AppCache.deleteDir(dir(context))
    }
}
