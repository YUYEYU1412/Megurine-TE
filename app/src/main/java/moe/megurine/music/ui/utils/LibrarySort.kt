package moe.megurine.music.ui.utils
import moe.megurine.music.music.Song

enum class LibrarySortKey(val label: String) {
    TITLE("标题"),
    ARTIST("歌手"),
    ALBUM("专辑"),
    FILE_SIZE("文件大小"),
    ADDED_TIME("添加时间"),
    DURATION("时长"),
    PLAY_COUNT("播放次数"),
    LESS_PLAYED("少听优先"),
}

enum class LibrarySortTarget {
    LOCAL,
    CLOUD,
    FOLDER,
}

data class LibrarySortSelection(
    val key: LibrarySortKey = LibrarySortKey.TITLE,
    val descending: Boolean = false,
)

data class LibrarySortState(
    val local: LibrarySortSelection = LibrarySortSelection(),
    val cloud: LibrarySortSelection = LibrarySortSelection(),
    val folder: LibrarySortSelection = LibrarySortSelection(),
)

fun List<Song>.sortedForLibrary(
    key: LibrarySortKey,
    descending: Boolean,
    playCounts: Map<String, Int> = emptyMap(),
): List<Song> {
    if (isEmpty()) return this
    val comparator: Comparator<Song> = when (key) {
        LibrarySortKey.TITLE -> compareBy(String.CASE_INSENSITIVE_ORDER) { it.name }
        LibrarySortKey.ARTIST -> compareBy(String.CASE_INSENSITIVE_ORDER) { it.artistText }
        LibrarySortKey.ALBUM -> compareBy(String.CASE_INSENSITIVE_ORDER) { it.albumText }
        LibrarySortKey.FILE_SIZE -> compareBy { it.fileSizeBytes }
        LibrarySortKey.ADDED_TIME -> compareBy { it.addedAtMs }
        LibrarySortKey.DURATION -> compareBy { it.durationMs }
        // 播放次数：默认多听在前；少听优先：未播放/少听的在前。平局按歌名，倒序开关整体反转。
        LibrarySortKey.PLAY_COUNT -> compareByDescending<Song> { playCounts[it.id] ?: 0 }
            .thenBy(String.CASE_INSENSITIVE_ORDER) { it.name }
        LibrarySortKey.LESS_PLAYED -> compareBy<Song> { playCounts[it.id] ?: 0 }
            .thenBy(String.CASE_INSENSITIVE_ORDER) { it.name }
    }
    return sortedWith(if (descending) comparator.reversed() else comparator)
}
