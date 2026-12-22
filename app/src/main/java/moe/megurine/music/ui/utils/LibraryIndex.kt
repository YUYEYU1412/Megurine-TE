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

// 首字符 -> 字母分组。只有首字符影响分组，缓存按字符而非整串，命中率接近 100%；
// 避免每次重组都把整库歌名重新跑一遍 ICU 音译规则。
private val sectionCharCache = java.util.concurrent.ConcurrentHashMap<Char, String>()

internal fun alphabetSectionOf(text: String?): String {
    val raw = text?.trim().orEmpty()
    if (raw.isEmpty()) return "#"
    val first = raw.first()
    if (first.isDigit()) return "0"
    if (first in 'A'..'Z' || first in 'a'..'z') return first.uppercaseChar().toString()
    return sectionCharCache.getOrPut(first) {
        val transliterated = latinTransliterator?.transliterate(first.toString()).orEmpty()
        val initial = transliterated.firstOrNull { it in 'A'..'Z' || it in 'a'..'z' }
        initial?.uppercaseChar()?.toString() ?: "#"
    }
}

private fun sectionRank(section: String): Int = when (section) {
    "0" -> 0
    "#" -> 2
    else -> 1
}

// 文本 -> ICU 排序键的全局缓存：`Collator.getCollationKey` 对每条文本都相当昂贵，
// 而曲库页在每次进入组合（例如从设置子页返回、底部主页面重建）都会重排全库。
// 排序键只由文本内容决定，缓存后可把重排从几十毫秒降到排序本身的开销。
private val collationKeyCache = java.util.concurrent.ConcurrentHashMap<String, ByteArray>()
private val threadCollator: ThreadLocal<Collator> = ThreadLocal.withInitial { Collator.getInstance(Locale.CHINA) }

private fun collationKeyOf(text: String): ByteArray {
    collationKeyCache[text]?.let { return it }
    val key = threadCollator.get()!!.getCollationKey(text).toByteArray()
    if (collationKeyCache.size > 32768) collationKeyCache.clear()
    collationKeyCache[text] = key
    return key
}

internal fun List<Song>.sortedForLibraryIndexed(
    key: LibrarySortKey,
    descending: Boolean,
    playCounts: Map<String, Int> = emptyMap(),
): IndexedSongs {
    if (isEmpty()) return IndexedSongs(this, emptyMap())
    if (!key.hasAlphabetSections) {
        return IndexedSongs(sortedForLibrary(key, descending, playCounts), emptyMap())
    }
    val selector: (Song) -> String = when (key) {
        LibrarySortKey.ARTIST -> { song -> song.artistText }
        LibrarySortKey.ALBUM -> { song -> song.albumText }
        else -> { song -> song.name }
    }

    val decorated = map { song ->
        val text = selector(song).orEmpty()
        val section = alphabetSectionOf(text)
        val sortKey = collationKeyOf(text)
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
