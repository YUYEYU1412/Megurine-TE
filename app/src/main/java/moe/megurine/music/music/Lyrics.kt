package moe.megurine.music.music
import java.io.StringReader
import javax.xml.parsers.DocumentBuilderFactory
import kotlin.math.abs
import org.w3c.dom.Element
import org.w3c.dom.Node
import org.xml.sax.InputSource

data class LyricWord(
    val startTimeMs: Long,
    val endTimeMs: Long,
    val text: String,
    val hasTrailingSpace: Boolean = false,
)

data class LyricLine(
    val timeMs: Long,
    val text: String,
    val translation: String = "",
    val roman: String = "",
    val words: List<LyricWord> = emptyList(),
    val romanWords: List<LyricWord> = emptyList(),
)

data class BarLyricLine(
    val line: LyricLine,
    val endTimeMs: Long,
)

data class LyricResult(
    val lyric: String,
    val translation: String,
    val roman: String = "",
)

private val TIME_TAG = Regex("""\[(\d{1,3}):(\d{1,2})(?:[.:](\d{1,3}))?]""")

private val WORD_TAG = Regex("""<(\d{1,3}):(\d{1,2})(?:[.:](\d{1,3}))?>""")

private val INLINE_TAG = Regex(
    """\[(\d{1,3}):(\d{1,2})(?:[.:](\d{1,3}))?]|<(\d{1,3}):(\d{1,2})(?:[.:](\d{1,3}))?>""",
)

private const val LRC_FALLBACK_LINE_MS = 5_000L

private fun timeOf(minute: String?, second: String?, fractionRaw: String?): Long? {
    val minuteValue = minute?.toLongOrNull() ?: return null
    val secondValue = second?.toLongOrNull() ?: return null
    val raw = fractionRaw.orEmpty()
    val fraction = if (raw.isEmpty()) 0L else {
        val v = raw.toLongOrNull() ?: 0L
        if (raw.length <= 2) v * (10L.pow(3 - raw.length)) else v
    }
    return minuteValue * 60_000L + secondValue * 1_000L + fraction
}

private fun MatchResult.matchTime(): Long? = timeOf(groupValues[1], groupValues[2], groupValues[3])

private fun parseTime(text: String): Long? = TIME_TAG.matchAt(text, 0)?.matchTime()

private fun stripTags(line: String): String =
    TIME_TAG.replace(WORD_TAG.replace(line, ""), "").trim()

private fun parseLrc(raw: String?): Map<Long, String> {
    if (raw.isNullOrBlank()) return emptyMap()
    val result = LinkedHashMap<Long, String>()
    raw.lineSequence().forEach { rawLine ->
        val line = rawLine.trim()
        if (line.isEmpty()) return@forEach

        val first = parseTime(line) ?: return@forEach
        val text = stripTags(line)
        val times = TIME_TAG.findAll(line).mapNotNull { it.matchTime() }.toList()
        val keys = times.ifEmpty { listOf(first) }
        keys.forEach { t -> result[t] = text }
    }
    return result
}

private class TimeIndex<T>(map: Map<Long, T>) {
    private val times = map.keys.toLongArray().also { it.sort() }
    private val values = map

    fun at(time: Long, window: Long = 300L): T? {
        if (times.isEmpty()) return null
        values[time]?.let { return it }
        var low = 0
        var high = times.lastIndex
        while (low <= high) {
            val mid = (low + high) ushr 1
            if (times[mid] < time) low = mid + 1 else high = mid - 1
        }
        val after = times.getOrNull(low)
        val before = times.getOrNull(low - 1)
        val nearest = when {
            after == null -> before
            before == null -> after
            time - before <= after - time -> before
            else -> after
        } ?: return null
        return if (abs(nearest - time) <= window) values[nearest] else null
    }
}

private data class WordMark(val start: Long, val text: String, val trailing: Boolean)

private data class RawLrcLine(
    val time: Long,
    val text: String,
    val source: Int,
    val marks: List<WordMark> = emptyList(),
)

private fun wordMarks(payload: String, lineStart: Long): List<WordMark> {
    val tags = INLINE_TAG.findAll(payload).toList()
    if (tags.isEmpty()) return emptyList()
    val words = ArrayList<WordMark>()
    val pending = StringBuilder()
    var wordStart = lineStart
    var accepted = false
    var textStart = 0
    tags.forEach { tag ->
        pending.append(payload, textStart, tag.range.first)
        textStart = tag.range.last + 1
        val time = if (tag.groupValues[1].isNotEmpty()) tag.matchTime() else timeOf(
            tag.groupValues[4], tag.groupValues[5], tag.groupValues[6],
        )
        if (time == null || time < lineStart || (accepted && time <= wordStart)) return@forEach
        appendWordMark(words, pending.toString(), wordStart)
        pending.clear()
        wordStart = time
        accepted = true
    }
    pending.append(payload, textStart, payload.length)
    if (pending.isNotBlank() || (pending.isNotEmpty() && words.isNotEmpty())) {
        appendWordMark(words, pending.toString(), wordStart)
    }
    return if (accepted) words else emptyList()
}

private fun appendWordMark(words: MutableList<WordMark>, rawText: String, start: Long) {
    if (rawText.firstOrNull()?.isWhitespace() == true && words.isNotEmpty()) {
        words[words.lastIndex] = words.last().copy(trailing = true)
    }
    val visible = rawText.trim()
    if (visible.isEmpty()) return
    words += WordMark(start, visible, rawText.lastOrNull()?.isWhitespace() == true)
}

private fun parseLrcLines(raw: String?): List<RawLrcLine> {
    if (raw.isNullOrBlank()) return emptyList()
    val result = ArrayList<RawLrcLine>()
    var source = 0
    raw.lineSequence().forEach { rawLine ->
        val line = rawLine.trim()
        if (line.isEmpty()) return@forEach

        val tags = TIME_TAG.findAll(line).toList()
        if (tags.isEmpty()) return@forEach
        if (line.substring(0, tags.first().range.first).isNotBlank()) return@forEach

        var leading = 1
        while (leading < tags.size && line.substring(
                tags[leading - 1].range.last + 1,
                tags[leading].range.first,
            ).isBlank()
        ) {
            leading++
        }
        val starts = tags.take(leading).mapNotNull { it.matchTime() }
        if (starts.isEmpty()) return@forEach
        val payload = line.substring(tags[leading - 1].range.last + 1)
        val text = payload.replace(INLINE_TAG, "").trim()
        val index = source++
        starts.forEach { time ->
            result += RawLrcLine(time, text, index, wordMarks(payload, time))
        }
    }
    return result
}

private fun wordsOf(time: Long, marks: List<WordMark>, lineEnd: Long): List<LyricWord> =
    marks.mapIndexed { index, mark ->
        val start = mark.start.coerceAtLeast(time)
        val next = marks.getOrNull(index + 1)?.start
        val end = if (index == marks.lastIndex) lineEnd else (next ?: lineEnd)
        LyricWord(start, end.coerceAtLeast(start + 1L), mark.text, mark.trailing)
    }

private fun wordIndex(lines: List<RawLrcLine>): Map<Long, List<LyricWord>> {
    if (lines.isEmpty()) return emptyMap()
    val sorted = lines.sortedBy { it.time }
    val result = LinkedHashMap<Long, List<LyricWord>>()
    sorted.forEachIndexed { index, line ->
        if (line.marks.isEmpty()) return@forEachIndexed
        val nextTime = sorted.getOrNull(index + 1)?.time
        val lineEnd = nextTime?.takeIf { it > line.time } ?: (line.time + LRC_FALLBACK_LINE_MS)
        result[line.time] = wordsOf(line.time, line.marks, lineEnd)
    }
    return result
}

fun buildLyrics(
    raw: String?,
    translationRaw: String?,
    romanRaw: String? = null,
    dropEmptyLines: Boolean = true,
    wordByWord: Boolean = true,
): List<LyricLine> {
    val lines = parseLyricLines(raw, translationRaw, romanRaw, dropEmptyLines)
    return if (wordByWord) {
        lines
    } else {
        lines.map { it.copy(words = emptyList(), romanWords = emptyList()) }
    }
}

private fun parseLyricLines(
    raw: String?,
    translationRaw: String?,
    romanRaw: String? = null,
    dropEmptyLines: Boolean = true,
): List<LyricLine> {
    if (looksLikeTtml(raw)) {
        val ttml = parseTtml(raw.orEmpty())
        if (ttml.isNotEmpty()) {
            return if (dropEmptyLines) {
                ttml.filter { it.text.isNotBlank() }
            } else {
                ttml
            }
        }
    }
    val main = parseLrcLines(raw)
    if (main.isEmpty()) return emptyList()
    val trans = TimeIndex(parseLrc(translationRaw))
    val roman = TimeIndex(parseLrc(romanRaw))
    val romanWordIndex = TimeIndex(wordIndex(parseLrcLines(romanRaw)))

    val byTime = LinkedHashMap<Long, MutableList<RawLrcLine>>()
    main.forEach { line -> byTime.getOrPut(line.time) { ArrayList() } += line }

    val sorted = byTime.entries.sortedBy { it.key }
    val lines = sorted.mapIndexed { index, (time, list) ->
        val original = list.first().text
        val inline = list.drop(1)
            .map { it.text }
            .filter { it.isNotBlank() && it != original }
            .distinct()
            .joinToString(" ")
        val text = trans.at(time)?.takeIf { it.isNotBlank() } ?: inline
        val nextTime = sorted.getOrNull(index + 1)?.key
        val lineEnd = nextTime?.takeIf { it > time } ?: (time + LRC_FALLBACK_LINE_MS)
        val marks = list.firstOrNull { it.marks.isNotEmpty() }?.marks.orEmpty()
        val words = wordsOf(time, marks, lineEnd)
        val romanWords = romanWordIndex.at(time).orEmpty()
        val romanText = if (romanWords.isEmpty()) {
            roman.at(time).orEmpty()
        } else {
            romanWords.joinToString("") { it.text + if (it.hasTrailingSpace) " " else "" }.trimEnd()
        }
        LyricLine(time, original, text, romanText, words, romanWords)
    }
    return if (dropEmptyLines) {
        lines.filter { it.text.isNotBlank() }
    } else {
        lines
    }
}

fun currentLineIndex(lines: List<LyricLine>, positionMs: Long): Int {
    if (lines.isEmpty()) return -1
    var index = -1

    for (i in lines.indices) {
        if (lines[i].timeMs <= positionMs + 120L) index = i else break
    }
    return if (index < 0) 0 else index
}

private const val TTML_DEFAULT_FRAME_RATE = 30.0
private const val TTML_DEFAULT_TICK_RATE = 10_000_000.0
private const val TTML_FALLBACK_LINE_MS = 4_000L

private val TTML_AUX_ROLES = setOf("x-translation", "x-roman", "x-bg", "x-other")
private val TTML_OFFSET = Regex("""^([0-9]+(?:\.[0-9]+)?)(h|ms|m|s|f|t)$""")

private class TtmlTiming(val frameRate: Double, val tickRate: Double)

private data class RawWord(
    val start: Long,
    val end: Long?,
    val text: String,
    val trailing: Boolean = false,
)

private fun looksLikeTtml(raw: String?): Boolean {
    if (raw == null) return false
    val head = raw.trimStart()
    if (!head.startsWith("<")) return false
    val sample = head.take(2048)
    return sample.contains("<tt", ignoreCase = true) ||
        (sample.startsWith("<?xml", ignoreCase = true) && sample.contains("ttml", ignoreCase = true))
}

private fun ttmlFactory(): DocumentBuilderFactory = DocumentBuilderFactory.newInstance().apply {
    isNamespaceAware = true
    isExpandEntityReferences = false
    runCatching { setFeature("http://apache.org/xml/features/disallow-doctype-decl", true) }.let {}
    runCatching { setFeature("http://xml.org/sax/features/external-general-entities", false) }.let {}
    runCatching { setFeature("http://xml.org/sax/features/external-parameter-entities", false) }.let {}
}

private fun parseTtml(raw: String): List<LyricLine> {
    if (raw.isBlank()) return emptyList()
    val document = runCatching {
        ttmlFactory().newDocumentBuilder().parse(InputSource(StringReader(raw)))
    }.getOrNull() ?: return emptyList()
    val root = document.documentElement ?: return emptyList()
    val timing = TtmlTiming(
        frameRate = root.ttmlFrameRate(),
        tickRate = root.attrOf("tickRate")?.toDoubleOrNull()?.takeIf { it > 0.0 } ?: TTML_DEFAULT_TICK_RATE,
    )
    val paragraphs = buildList {
        val nodes = root.getElementsByTagNameNS("*", "p")
        for (i in 0 until nodes.length) (nodes.item(i) as? Element)?.let { add(it) }
        if (isEmpty()) {
            val fallback = root.getElementsByTagName("p")
            for (i in 0 until fallback.length) (fallback.item(i) as? Element)?.let { add(it) }
        }
    }
    if (paragraphs.isEmpty()) return emptyList()

    val rows = paragraphs.mapNotNull { paragraph ->
        val start = paragraph.ttmlTime("begin", timing) ?: return@mapNotNull null
        val explicitEnd = paragraph.ttmlTime("end", timing)
            ?: paragraph.ttmlTime("dur", timing)?.let { start + it }
        val words = ttmlWords(paragraph, timing, start, explicitEnd ?: start + TTML_FALLBACK_LINE_MS)
        val text = paragraph.ttmlVisibleText().trim()
        val translation = paragraph.ttmlAuxiliary("x-translation")
        if (text.isEmpty() && words.isEmpty() && translation.isEmpty()) return@mapNotNull null
        TtmlRow(
            start = start,
            end = explicitEnd ?: words.lastOrNull()?.endTimeMs ?: start + TTML_FALLBACK_LINE_MS,
            text = text.ifEmpty { words.joinToString("") { it.text + if (it.hasTrailingSpace) " " else "" }.trimEnd() },
            translation = translation,
            words = words,
        )
    }.sortedBy { it.start }
    if (rows.isEmpty()) return emptyList()

    return rows.mapIndexed { index, row ->
        val nextStart = rows.getOrNull(index + 1)?.start
        val end = row.end.coerceAtLeast(row.start + 1L)
        val clamped = if (nextStart != null && nextStart > row.start) minOf(end, nextStart) else end
        val words = row.words
            .filter { it.startTimeMs < clamped }
            .map { word -> word.copy(endTimeMs = word.endTimeMs.coerceIn(word.startTimeMs + 1L, clamped)) }
        LyricLine(row.start, row.text, row.translation, "", words)
    }
}

private data class TtmlRow(
    val start: Long,
    val end: Long,
    val text: String,
    val translation: String,
    val words: List<LyricWord>,
)

private fun Element.ttmlFrameRate(): Double {
    val base = attrOf("frameRate")?.toDoubleOrNull()?.takeIf { it > 0.0 } ?: TTML_DEFAULT_FRAME_RATE
    val multiplier = attrOf("frameRateMultiplier")
        ?.trim()
        ?.split(Regex("""\s+"""))
        ?.takeIf { it.size == 2 }
        ?.let { parts ->
            val numerator = parts[0].toDoubleOrNull()
            val denominator = parts[1].toDoubleOrNull()
            if (numerator != null && denominator != null && denominator > 0.0) {
                numerator / denominator
            } else {
                null
            }
        }
        ?.takeIf { it > 0.0 }
        ?: 1.0
    return (base * multiplier).takeIf { it > 0.0 } ?: TTML_DEFAULT_FRAME_RATE
}

private fun Element.attrOf(localName: String): String? {
    val attrs = attributes ?: return null
    for (i in 0 until attrs.length) {
        val attr = attrs.item(i)
        val name = attr.localName ?: attr.nodeName.substringAfter(':')
        if (name.equals(localName, ignoreCase = true)) return attr.nodeValue
    }
    return null
}

private fun Element.ttmlTime(name: String, timing: TtmlTiming): Long? =
    attrOf(name)?.let { parseTtmlTimeMs(it, timing) }

private fun parseTtmlTimeMs(raw: String, timing: TtmlTiming): Long? {
    val value = raw.trim().lowercase()
    if (value.isEmpty()) return null
    TTML_OFFSET.matchEntire(value)?.let { match ->
        val amount = match.groupValues[1].toDoubleOrNull() ?: return null
        val unit = when (match.groupValues[2]) {
            "h" -> 3_600_000.0
            "m" -> 60_000.0
            "s" -> 1_000.0
            "ms" -> 1.0
            "f" -> 1_000.0 / timing.frameRate
            "t" -> 1_000.0 / timing.tickRate
            else -> return null
        }
        return (amount * unit).toLong().coerceAtLeast(0L)
    }
    val parts = value.split(':')
    return when (parts.size) {
        2 -> {
            val minutes = parts[0].toDoubleOrNull() ?: return null
            val seconds = parts[1].toDoubleOrNull() ?: return null
            (minutes * 60_000.0 + seconds * 1_000.0).toLong().coerceAtLeast(0L)
        }
        3, 4 -> {
            val hours = parts[0].toDoubleOrNull() ?: return null
            val minutes = parts[1].toDoubleOrNull() ?: return null
            val seconds = parts[2].toDoubleOrNull() ?: return null
            val frames = if (parts.size == 4) parts[3].toDoubleOrNull() ?: return null else 0.0
            (hours * 3_600_000.0 + minutes * 60_000.0 + seconds * 1_000.0 +
                frames * 1_000.0 / timing.frameRate).toLong().coerceAtLeast(0L)
        }
        else -> value.toDoubleOrNull()?.let { (it * 1_000.0).toLong().coerceAtLeast(0L) }
    }
}

private fun Element.childElementList(): List<Element> {
    val nodes = childNodes
    return buildList {
        for (i in 0 until nodes.length) (nodes.item(i) as? Element)?.let { add(it) }
    }
}

private fun Element.localTag(): String = localName ?: tagName.substringAfter(':')

private fun Element.ttmlHasTiming(): Boolean = childElementList().any { child ->
    child.attrOf("role") !in TTML_AUX_ROLES &&
        (child.attrOf("begin") != null || child.ttmlHasTiming())
}

private fun Node.ttmlTextValue(): String {
    val text = nodeValue.orEmpty()
    if (text.isBlank() && ('\n' in text || '\r' in text)) return ""
    return text.replace(Regex("""\s+"""), " ")
}

private fun Element.ttmlVisibleText(): String {
    val nodes = childNodes
    return buildString {
        for (i in 0 until nodes.length) {
            val child = nodes.item(i)
            when {
                child is Element && (child.attrOf("role") in TTML_AUX_ROLES ||
                    child.attrOf("ruby") in setOf("text", "textContainer")) -> Unit
                child is Element -> append(child.ttmlVisibleText())
                child.nodeType == Node.TEXT_NODE || child.nodeType == Node.CDATA_SECTION_NODE ->
                    append(child.ttmlTextValue())
            }
        }
    }
}

private fun Element.ttmlAuxiliary(role: String): String {
    val found = getElementsByTagNameNS("*", "span")
    for (i in 0 until found.length) {
        val element = found.item(i) as? Element ?: continue
        if (element.attrOf("role") == role) {
            val text = element.ttmlVisibleText().trim()
            if (text.isNotEmpty()) return text
        }
    }
    return ""
}

private fun ttmlWords(
    element: Element,
    timing: TtmlTiming,
    start: Long,
    fallbackEnd: Long,
): List<LyricWord> {
    if (!element.ttmlHasTiming()) return emptyList()
    val raw = ArrayList<RawWord>()
    fun visit(node: Node, inheritedStart: Long, inheritedEnd: Long) {
        if (node is Element) {
            if (node.attrOf("role") in TTML_AUX_ROLES) return
            val wordStart = node.ttmlTime("begin", timing) ?: inheritedStart
            val wordEnd = node.ttmlTime("end", timing)
                ?: node.ttmlTime("dur", timing)?.let { wordStart + it }
                ?: inheritedEnd
            if (node.localTag() == "span" && !node.ttmlHasTiming()) {
                val text = node.ttmlVisibleText()
                if (text.isNotEmpty()) raw += RawWord(wordStart, wordEnd, text)
                return
            }
            val nodes = node.childNodes
            for (i in 0 until nodes.length) visit(nodes.item(i), wordStart, wordEnd)
        } else if (node.nodeType == Node.TEXT_NODE || node.nodeType == Node.CDATA_SECTION_NODE) {
            val text = node.ttmlTextValue()
            if (text.isBlank()) {
                if (text.isNotEmpty() && raw.isNotEmpty() && !raw.last().trailing) {
                    raw[raw.lastIndex] = raw.last().copy(trailing = true)
                }
            } else {
                raw += RawWord(inheritedStart, inheritedEnd, text)
            }
        }
    }
    val nodes = element.childNodes
    for (i in 0 until nodes.length) visit(nodes.item(i), start, fallbackEnd)

    return raw.mapIndexed { index, word ->
        val nextStart = raw.getOrNull(index + 1)?.start?.takeIf { it > word.start }
        val end = word.end?.takeIf { it > word.start } ?: nextStart ?: fallbackEnd
        LyricWord(
            startTimeMs = word.start,
            endTimeMs = end.coerceAtLeast(word.start + 1L),
            text = word.text.trimEnd(),
            hasTrailingSpace = word.trailing || word.text.lastOrNull()?.isWhitespace() == true,
        )
    }.filter { it.text.isNotEmpty() }
}

private fun Long.pow(n: Int): Long {
    var result = 1L
    repeat(n.coerceAtLeast(0)) { result *= 10L }
    return result
}
