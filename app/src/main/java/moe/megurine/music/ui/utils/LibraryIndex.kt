package moe.megurine.music.ui.utils
import android.icu.text.Transliterator
import java.text.Collator
import java.util.Comparator
import java.util.Locale
import moe.megurine.music.music.Song

internal val AlphabetSections: List<String> =
    listOf("0") + ('A'..'Z').map(Char::toString) + listOf("#")

internal data class IndexedSongs(
    val songs: List<Song>,
    val sectionIndexMap: Map<String, Int>,
)

internal val LibrarySortKey.hasAlphabetSections: Boolean
    get() = this == LibrarySortKey.TITLE ||
        this == LibrarySortKey.ARTIST ||
        this == LibrarySortKey.ALBUM

private val latinTransliterator: Transliterator? by lazy {
    listOf("Han-Latin; Latin-ASCII", "Han-Latin", "Any-Latin; Latin-ASCII")
        .firstNotNullOfOrNull { id -> runCatching { Transliterator.getInstance(id) }.getOrNull() }
}

internal fun alphabetSectionOf(text: String?): String {
    val raw = text?.trim().orEmpty()
    if (raw.isEmpty()) return "#"
    val first = raw.first()
    if (first.isDigit()) return "0"
    if (first in 'A'..'Z' || first in 'a'..'z') return first.uppercaseChar().toString()
    val transliterated = latinTransliterator?.transliterate(first.toString()).orEmpty()
    val initial = transliterated.firstOrNull { it in 'A'..'Z' || it in 'a'..'z' }
    return initial?.uppercaseChar()?.toString() ?: "#"
}

private fun sectionRank(section: String): Int = when (section) {
    "0" -> 0
    "#" -> 2
    else -> 1
}

internal fun List<Song>.sortedForLibraryIndexed(
    key: LibrarySortKey,
    descending: Boolean,
): IndexedSongs {
    if (isEmpty()) return IndexedSongs(this, emptyMap())
    if (!key.hasAlphabetSections) {
        return IndexedSongs(sortedForLibrary(key, descending), emptyMap())
    }
    val selector: (Song) -> String = when (key) {
        LibrarySortKey.ARTIST -> { song -> song.artistText }
        LibrarySortKey.ALBUM -> { song -> song.albumText }
        else -> { song -> song.name }
    }

    val collator = Collator.getInstance(Locale.CHINA)
    val sectionCache = HashMap<String, String>()
    val keyCache = HashMap<String, ByteArray>()
    val decorated = map { song ->
        val text = selector(song).orEmpty()
        val section = sectionCache.getOrPut(text) { alphabetSectionOf(text) }
        val sortKey = keyCache.getOrPut(text) { collator.getCollationKey(text).toByteArray() }
        DecoratedSong(song, sortKey, section)
    }
    val comparator = Comparator<DecoratedSong> { a, b ->
        val bySection = sectionRank(a.section) - sectionRank(b.section)
        if (bySection != 0) bySection else compareCollationBytes(a.sortKey, b.sortKey)
    }
    val ordered = decorated.sortedWith(if (descending) comparator.reversed() else comparator)
    val indexMap = buildMap {
        ordered.forEachIndexed { index, entry -> putIfAbsent(entry.section, index) }
    }
    return IndexedSongs(
        songs = ordered.map(DecoratedSong::song),
        sectionIndexMap = indexMap,
    )
}

private fun compareCollationBytes(a: ByteArray, b: ByteArray): Int {
    val size = minOf(a.size, b.size)
    var index = 0
    while (index < size) {
        val left = a[index].toInt() and 0xff
        val right = b[index].toInt() and 0xff
        if (left != right) return left - right
        index++
    }
    return a.size - b.size
}

private data class DecoratedSong(
    val song: Song,
    val sortKey: ByteArray,
    val section: String,
)
