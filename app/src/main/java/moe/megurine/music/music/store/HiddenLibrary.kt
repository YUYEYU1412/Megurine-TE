package moe.megurine.music.music.store
import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import moe.megurine.music.music.Song

object HiddenLibrary {
    private const val PREFS = "hidden_library"
    private const val KEY_SONGS = "song_ids"
    private const val KEY_FOLDERS = "folders"

    private var prefs: SharedPreferences? = null

    private val _songIds = MutableStateFlow<Set<String>>(emptySet())
    val songIds: StateFlow<Set<String>> = _songIds

    private val _folders = MutableStateFlow<Set<String>>(emptySet())
    val folders: StateFlow<Set<String>> = _folders

    fun init(context: Context) {
        val p = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        prefs = p
        _songIds.value = p.getStringSet(KEY_SONGS, emptySet()).orEmpty().toSet()
        _folders.value = p.getStringSet(KEY_FOLDERS, emptySet()).orEmpty().toSet()
    }

    fun hideSongs(songs: List<Song>) {
        val ids = songs.filter { it.isLocal }.map { it.id }
        if (ids.isEmpty()) return
        val next = _songIds.value + ids
        if (next == _songIds.value) return
        _songIds.value = next
        prefs?.edit()?.putStringSet(KEY_SONGS, next)?.apply()
    }

    fun unhideSong(songId: String) {
        if (songId !in _songIds.value) return
        val next = _songIds.value - songId
        _songIds.value = next
        prefs?.edit()?.putStringSet(KEY_SONGS, next)?.apply()
    }

    fun hideFolder(path: String) {
        val normalized = path.trimEnd('/')
        if (normalized.isBlank()) return
        val next = _folders.value + normalized
        if (next == _folders.value) return
        _folders.value = next
        prefs?.edit()?.putStringSet(KEY_FOLDERS, next)?.apply()
    }

    fun unhideFolder(path: String) {
        val normalized = path.trimEnd('/')
        if (normalized !in _folders.value) return
        val next = _folders.value - normalized
        _folders.value = next
        prefs?.edit()?.putStringSet(KEY_FOLDERS, next)?.apply()
    }

    fun isHidden(
        song: Song,
        ids: Set<String> = _songIds.value,
        folders: Set<String> = _folders.value,
    ): Boolean {
        if (!song.isLocal) return false
        if (song.id in ids) return true
        return isFolderHidden(song.folderPath, folders)
    }

    fun isFolderHidden(
        path: String,
        folders: Set<String> = _folders.value,
    ): Boolean {
        val target = path.trimEnd('/')
        if (target.isBlank()) return false
        return folders.any { hidden ->
            hidden.isNotBlank() &&
                (target.equals(hidden, ignoreCase = true) ||
                    target.startsWith("$hidden/", ignoreCase = true))
        }
    }

    fun visibleSongs(
        songs: List<Song>,
        ids: Set<String> = _songIds.value,
        folders: Set<String> = _folders.value,
    ): List<Song> = songs.filterNot { isHidden(it, ids, folders) }

    fun hiddenSongs(
        songs: List<Song>,
        ids: Set<String> = _songIds.value,
    ): List<Song> = songs.filter { it.isLocal && it.id in ids }
}
