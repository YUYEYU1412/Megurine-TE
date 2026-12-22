package moe.megurine.music.music.store

import android.content.SharedPreferences
import android.os.Looper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import moe.megurine.music.music.Song
import moe.megurine.music.music.playback.PlayMode

internal object SessionPersistence {
    internal data class SavedSession(
        val songs: List<Song>,
        val index: Int,
        val positionMs: Long,
        val mode: PlayMode,
    )

    fun save(
        prefs: SharedPreferences,
        queueKey: String,
        indexKey: String,
        positionKey: String,
        modeKey: String,
        songs: List<Song>,
        index: Int,
        positionMs: Long,
        mode: PlayMode,
        blocking: Boolean,
    ) {
        if (songs.isEmpty()) {
            clear(prefs, queueKey, indexKey, positionKey, modeKey)
            return
        }
        val editor = prefs.edit()
            .putString(queueKey, encodeSongs(songs))
            .putInt(indexKey, index)
            .putLong(positionKey, positionMs)
            .putString(modeKey, mode.name)
        if (!blocking) {
            editor.apply()
        } else if (Looper.myLooper() == Looper.getMainLooper()) {
            runBlocking(Dispatchers.IO) { editor.commit() }
        } else {
            editor.commit()
        }
    }

    fun load(
        prefs: SharedPreferences,
        queueKey: String,
        indexKey: String,
        positionKey: String,
        modeKey: String,
    ): SavedSession? {
        val songs = decodeSongs(prefs.getString(queueKey, null))
        if (songs.isEmpty()) return null
        val index = prefs.getInt(indexKey, 0).coerceIn(0, songs.lastIndex)
        val mode = prefs.getString(modeKey, null)
            ?.let { runCatching { PlayMode.valueOf(it) }.getOrNull() } ?: PlayMode.ORDER
        return SavedSession(songs, index, prefs.getLong(positionKey, 0L).coerceAtLeast(0L), mode)
    }

    fun clear(prefs: SharedPreferences, queueKey: String, indexKey: String, positionKey: String, modeKey: String) {
        prefs.edit()
            .remove(queueKey)
            .remove(indexKey)
            .remove(positionKey)
            .remove(modeKey)
            .apply()
    }
}
