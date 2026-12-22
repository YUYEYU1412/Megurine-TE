package moe.megurine.music.music.store
import android.content.Context
import android.net.Uri
import android.provider.MediaStore
import androidx.documentfile.provider.DocumentFile
import java.io.File
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import moe.megurine.music.music.Song

object LocalSongs {
    private val _revision = MutableStateFlow(0)

    val revision: StateFlow<Int> = _revision.asStateFlow()

    fun notifyChanged() {
        _revision.value += 1
    }

    fun deletePlan(songs: List<Song>): DeletePlan {
        val media = mutableListOf<Song>()
        val direct = mutableListOf<Song>()
        for (song in songs) {
            if (!song.isLocal) continue
            val uri = runCatching { Uri.parse(song.localUri) }.getOrNull() ?: continue
            if (uri.scheme.equals("content", ignoreCase = true) &&
                uri.authority.equals(MediaStore.AUTHORITY, ignoreCase = true)
            ) {
                media.add(song)
            } else {
                direct.add(song)
            }
        }
        return DeletePlan(mediaStoreSongs = media, directSongs = direct)
    }

    fun deleteDirect(context: Context, songs: List<Song>): List<Song> {
        val app = context.applicationContext
        val deleted = mutableListOf<Song>()
        for (song in songs) {
            if (!song.isLocal) continue
            val uri = runCatching { Uri.parse(song.localUri) }.getOrNull() ?: continue
            val ok = runCatching {
                when {
                    uri.scheme.equals("content", ignoreCase = true) ->
                        (DocumentFile.fromSingleUri(app, uri)?.delete() == true) ||
                            app.contentResolver.delete(uri, null, null) > 0
                    else -> File(uri.path ?: song.localUri).delete()
                }
            }.getOrDefault(false)
            if (ok) deleted.add(song)
        }
        return deleted
    }

    data class DeletePlan(
        val mediaStoreSongs: List<Song>,
        val directSongs: List<Song>,
    )
}
