package moe.megurine.music.music.lyrics
import com.atilika.kuromoji.ipadic.Token
import com.atilika.kuromoji.ipadic.Tokenizer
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

/**
 * 逐词罗马音注音单元：text=该词在原文中的表面串，roman=该词罗马音。
 * 供 UI 把 roman 画在原文对应词上方（椒盐式「逐词注音 + 译文在下」）。
 * 注意：跳过空白与纯标点，因此 tokens 拼接不一定逐字符还原整行原文，
 * 原文渲染仍以 [LyricLine.text] 为准，romanTokens 只用来做词级注音。
 */
data class RomanToken(
    val text: String,
    val roman: String,
)

data class LyricLine(
    val timeMs: Long,
    val text: String,
    val translation: String = "",
    val roman: String = "",
    val words: List<LyricWord> = emptyList(),
    val romanWords: List<LyricWord> = emptyList(),
    // 逐词注音（新字段放末尾，保持既有位置参数构造 LyricLine(...) 的兼容性）。
    val romanTokens: List<RomanToken> = emptyList(),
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

// ===== 罗马音自动生成（Kuromoji IPADIC，椒盐同款）=====
/**
 * 日文文本 → 罗马音。
 *
 * 机制：Kuromoji 形态素分析取每个 token 的 reading（片假名，覆盖汉字读音），
 * 再把假名按赫本式映射为罗马字。这样「見続けよう」里的汉字也能转出罗马音，
 * 是纯假名映射表做不到的（对应研究笔记「阶段2 Kuromoji 全转」方案）。
 */
private object Romanization {
    /*
     * 选赫本式（ヘボン式 / Hebon-shiki）而非训令式：
     * し=shi、ち=chi、つ=tsu、ふ=fu 是国际通行表记（护照、铁路），
     * 也是主流歌词 App 与用户直觉的写法；训令式的 si/ti/tu/hu 对中文用户反直觉。
     */
    private val BASE = mapOf(
        // 清音
        'あ' to "a", 'い' to "i", 'う' to "u", 'え' to "e", 'お' to "o",
        'か' to "ka", 'き' to "ki", 'く' to "ku", 'け' to "ke", 'こ' to "ko",
        'さ' to "sa", 'し' to "shi", 'す' to "su", 'せ' to "se", 'そ' to "so",
        'た' to "ta", 'ち' to "chi", 'つ' to "tsu", 'て' to "te", 'と' to "to",
        'な' to "na", 'に' to "ni", 'ぬ' to "nu", 'ね' to "ne", 'の' to "no",
        'は' to "ha", 'ひ' to "hi", 'ふ' to "fu", 'へ' to "he", 'ほ' to "ho",
        'ま' to "ma", 'み' to "mi", 'む' to "mu", 'め' to "me", 'も' to "mo",
        'や' to "ya", 'ゆ' to "yu", 'よ' to "yo",
        'ら' to "ra", 'り' to "ri", 'る' to "ru", 'れ' to "re", 'ろ' to "ro",
        'わ' to "wa", 'を' to "wo", 'ん' to "n",
        // 浊音 / 半浊音
        'が' to "ga", 'ぎ' to "gi", 'ぐ' to "gu", 'げ' to "ge", 'ご' to "go",
        'ざ' to "za", 'じ' to "ji", 'ず' to "zu", 'ぜ' to "ze", 'ぞ' to "zo",
        'だ' to "da", 'ぢ' to "ji", 'づ' to "zu", 'で' to "de", 'ど' to "do",
        'ば' to "ba", 'び' to "bi", 'ぶ' to "bu", 'べ' to "be", 'ぼ' to "bo",
        'ぱ' to "pa", 'ぴ' to "pi", 'ぷ' to "pu", 'ぺ' to "pe", 'ぽ' to "po",
    )

    /** 拗音：小写 ゃゅょ 与前一个子音假名合并 */
    private val YOON = mapOf(
        "きゃ" to "kya", "きゅ" to "kyu", "きょ" to "kyo",
        "しゃ" to "sha", "しゅ" to "shu", "しょ" to "sho",
        "ちゃ" to "cha", "ちゅ" to "chu", "ちょ" to "cho",
        "にゃ" to "nya", "にゅ" to "nyu", "にょ" to "nyo",
        "ひゃ" to "hya", "ひゅ" to "hyu", "ひょ" to "hyo",
        "みゃ" to "mya", "みゅ" to "myu", "みょ" to "myo",
        "りゃ" to "rya", "りゅ" to "ryu", "りょ" to "ryo",
        "ぎゃ" to "gya", "ぎゅ" to "gyu", "ぎょ" to "gyo",
        "じゃ" to "ja", "じゅ" to "ju", "じょ" to "jo",
        "びゃ" to "bya", "びゅ" to "byu", "びょ" to "byo",
        "ぴゃ" to "pya", "ぴゅ" to "pyu", "ぴょ" to "pyo",
    )
    private val SMALL_YOON = setOf('ゃ', 'ゅ', 'ょ')

    /**
     * Tokenizer 是重量级对象：首次构造要加载 IPADIC 词典（椒盐实测 ~7.58MB），
     * 耗时数百 ms、占用数 MB 堆。全局单例复用，绝不逐行 new。
     * 用 lazy 延迟到首次真正需要罗马音时才加载——开关关闭的用户零成本。
     */
    /**
     * 词典加载失败时返回 null 而不是抛出：release 经 R8 重打包后若相对资源路径失效，
     * 或低内存导致词典加载 OOM，都必须降级为「不注音」而非让歌词解析崩溃闪退。
     */
    private val tokenizer: Tokenizer? by lazy {
        try {
            Tokenizer.Builder().build()
        } catch (t: Throwable) {
            null
        }
    }

    /**
     * 线程安全：Kuromoji 官方文档声明 Tokenizer 线程安全，但本项目保守地用
     * @Synchronized 串行化 tokenize —— 歌词解析是切歌/加载时的一次性低频操作，
     * 锁竞争可忽略，换来跨线程（Default 池并发）的绝对安全。
     * Token 是只读数据（surface/reading），离开锁后安全使用。
     */
    @Synchronized
    private fun tokenize(text: String): List<Token> = tokenizer?.tokenize(text) ?: emptyList()

    /** 片假名 → 平假名（U+30A1..U+30F6 与平假名相差固定 0x60） */
    private fun normalize(c: Char): Char =
        if (c in '\u30A1'..'\u30F6') (c.code - 0x60).toChar() else c

    /** 单个假名单元（含拗音合并）→ 罗马字，返回 罗马字 to 消耗的字符数 */
    private fun unitRomaji(kana: String, index: Int): Pair<String, Int> {
        val c = normalize(kana[index])
        val next = kana.getOrNull(index + 1)?.let(::normalize)
        if (next != null && next in SMALL_YOON) {
            YOON["$c$next"]?.let { return it to 2 }
        }
        BASE[c]?.let { return it to 1 }
        // 汉字/符号/组合浊点等非假名字符：原样保留（Kuromoji reading 一般已是假名）
        return c.toString() to 1
    }

    /** 片假名读音 → 赫本式罗马字：处理促音双写、长音延长、拗音合并 */
    private fun kanaToRomaji(kana: String): String = buildString {
        var i = 0
        while (i < kana.length) {
            val c = normalize(kana[i])
            when {
                // 长音「ー」：延长前一个元音（如 ヨー → yoo）
                c == 'ー' -> {
                    val last = if (isNotEmpty()) this[length - 1] else null
                    if (last != null && last in "aeiou") append(last)
                    i++
                }
                // 促音「っ」：双写下一假名罗马字的首辅音（っち → tchi，った → tta）
                c == 'っ' -> {
                    val nextRomaji = if (i + 1 < kana.length) unitRomaji(kana, i + 1).first else null
                    if (!nextRomaji.isNullOrEmpty() && nextRomaji.all { it in 'a'..'z' }) {
                        append(if (nextRomaji.startsWith("ch")) "t" else nextRomaji[0])
                    }
                    i++
                }
                else -> {
                    val unit = unitRomaji(kana, i)
                    append(unit.first)
                    i += unit.second
                }
            }
        }
    }

    /**
     * 一次分词同时产出「整行罗马音」与「逐词注音」，供 fillAutoRoman 复用，
     * 避免同一行文本 tokenize 两次（Kuromoji 分词较重）。两份输出的规则与
     * [toRomaji] / [toTokens] 完全一致。
     */
    fun toRomanPair(text: String): Pair<String, List<RomanToken>> {
        if (text.isBlank()) return "" to emptyList()
        val whole = StringBuilder()
        val tokens = ArrayList<RomanToken>()
        for (token in tokenize(text)) {
            val surface = token.surface
            val reading = token.reading
            val roman = if (reading.isNullOrBlank() || reading == "*") {
                surface
            } else {
                kanaToRomaji(reading)
            }
            whole.append(roman)
            if (surface.isBlank()) continue
            if (roman.none { it.isLetterOrDigit() }) continue
            tokens += RomanToken(surface, roman)
        }
        return whole.toString() to tokens
    }

    /** 主入口：整行日文 → 罗马音。符号/未知词 reading 为 "*" 时回落为原表面串。 */
    fun toRomaji(text: String): String = toRomanPair(text).first

    /**
     * 逐词罗马音：按 Kuromoji 的形态素切分把整行拆成若干 [RomanToken]，
     * 每个 token 的 roman 规则与 [toRomaji] 完全一致。
     * 丢弃项：surface 全空白；roman 不含任何字母/数字（纯标点/记号）。
     * 数字/拉丁字母 token 保留（本身可供 UI 原样显示）。
     */
    fun toTokens(text: String): List<RomanToken> = toRomanPair(text).second

    /** 供调用方在后台线程预热词典，避免首次生成时卡顿（可选入口）。 */
    fun prewarm() {
        try {
            tokenizer?.tokenize("")
        } catch (t: Throwable) {
            // 预热失败不影响主流程，真正的注音路径另有兜底
        }
    }
}

/** 公开预热入口：App 启动或歌词预加载阶段在后台调用，提前加载 Kuromoji 词典。 */
fun prewarmRomanization() {
    Romanization.prewarm()
}

/**
 * 是否像日语歌词：只要任意一行的原文出现平假名/片假名即判定为日语歌。
 * credits 行（作词/作曲/编曲等制作信息）不参与判定，避免误判。
 */
private fun looksLikeJapaneseLyrics(lines: List<LyricLine>): Boolean =
    lines.any { line -> !isCreditLine(line.text) && line.text.any { it.isKana() } }

/**
 * 自动罗马音回填：仅对「原文行」且尚无 roman 的行生成；中文译文在 line.translation 中，
 * 天然不被误转。已有 roman（来自独立 romanRaw 轨）的行原样保留，绝不覆盖。
 * credits 行不做罗马音注音。
 */
private fun fillAutoRoman(lines: List<LyricLine>): List<LyricLine> = lines.map { line ->
    if (isCreditLine(line.text)) return@map line
    if (line.roman.isBlank() && line.text.any { it.isKana() || it.isCjkIdeograph() }) {
        // 一次分词同时产出整行罗马音与逐词注音，避免 tokenize 两次。
        val (roman, tokens) = Romanization.toRomanPair(line.text)
        line.copy(roman = roman, romanTokens = tokens)
    } else {
        line
    }
}

fun buildLyrics(
    raw: String?,
    translationRaw: String?,
    romanRaw: String? = null,
    dropEmptyLines: Boolean = true,
    wordByWord: Boolean = true,
    romanMode: String = "off",
): List<LyricLine> {
    val lines = parseLyricLines(raw, translationRaw, romanRaw, dropEmptyLines)
    // 自动罗马音：只回填原文行（line.text）；中文译文在 line.translation 中，天然不被误转。
    // 对取值做 trim + 小写归一，避免设置层大小写/空白差异导致落进默认分支。
    val filled = when (romanMode.trim().lowercase()) {
        "on" -> fillAutoRoman(lines)
        "auto" -> if (looksLikeJapaneseLyrics(lines)) fillAutoRoman(lines) else lines
        else -> lines
    }
    return if (wordByWord) {
        filled
    } else {
        filled.map { it.copy(words = emptyList(), romanWords = emptyList()) }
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
    val lines = sorted.flatMapIndexed { index, (time, list) ->
        val nextTime = sorted.getOrNull(index + 1)?.key
        val lineEnd = nextTime?.takeIf { it > time } ?: (time + LRC_FALLBACK_LINE_MS)
        val externalTranslation = trans.at(time)?.takeIf { it.isNotBlank() }

        fun buildLine(
            original: String,
            inline: String,
            marks: List<WordMark>,
            timeOverride: Long = time,
        ): LyricLine {
            // 音乐标签 App 导出的 LRC 常把「原文 + U+2009 薄空格 + 译文」写在同一时间轴。
            // 没有独立译文轨时才做同行拆分，且只认 U+2009，避免把日语全角空格断句误当翻译。
            val inlineSplit = if (externalTranslation == null && timeOverride == time) {
                splitInlineTranslation(original)
            } else null
            // 主行始终是原文：同行双语时去掉译文部分；独立译文轨/确认为译文的第二行只作副行。
            val text = inlineSplit?.first ?: original
            val translation = (externalTranslation
                ?: inlineSplit?.second
                ?: inline.takeIf { it.isNotBlank() && isTranslationLike(text, it) }).orEmpty()
            val rawWords = wordsOf(timeOverride, marks, lineEnd)
            val rawRomanWords = romanWordIndex.at(timeOverride).orEmpty()
            val words = if (inlineSplit != null) {
                truncateWordsToLength(rawWords, inlineSplit.first.length)
            } else {
                rawWords
            }
            val romanWords = if (inlineSplit != null) {
                truncateWordsToLength(rawRomanWords, inlineSplit.first.length)
            } else {
                rawRomanWords
            }
            val romanText = if (romanWords.isEmpty()) {
                roman.at(timeOverride).orEmpty()
            } else {
                romanWords.joinToString("") { it.text + if (it.hasTrailingSpace) " " else "" }.trimEnd()
            }
            return LyricLine(timeOverride, text, translation, romanText, words, romanWords)
        }

        buildList {
            // 作词/作曲/编曲等元信息常被写成共用同一时间戳的多行。它们必须各自独立，
            // 否则会被当成「主行 + 同时间戳译文」，把后续歌词整段拼进翻译里。
            val body = ArrayList<RawLrcLine>()
            list.forEach { line ->
                if (isCreditLine(line.text)) {
                    add(buildLine(line.text.trim(), "", line.marks))
                } else {
                    body += line
                }
            }
            if (body.isNotEmpty()) {
                val original = body.first().text
                val marks = body.firstOrNull { it.marks.isNotEmpty() }?.marks.orEmpty()
                val translationParts = ArrayList<String>()
                val extraOriginalLines = ArrayList<LyricLine>()
                body.drop(1).forEach { candidate ->
                    val text = candidate.text.trim()
                    if (text.isBlank() || text == original || text in translationParts) return@forEach
                    if (isTranslationLike(original, text)) {
                        translationParts += text
                    } else {
                        // 同一时间戳的另一句原文（例如日语里的汉字词+假名续句），
                        // 必须作为独立歌词行，不能吞进上一行的 translation。
                        extraOriginalLines += buildLine(text, "", candidate.marks, time + 1L)
                    }
                }
                add(buildLine(original, translationParts.joinToString(" "), marks))
                addAll(extraOriginalLines)
            }
        }
    }
    return if (dropEmptyLines) {
        lines.filter { it.text.isNotBlank() }
    } else {
        lines
    }
}

// ===== 同行双语拆分 =====
// 音乐标签 App 导出的歌词常把「原文 + U+2009 薄空格 + 译文」写在同一时间戳的同一行，
// 既没有独立译文轨也没有重复行。这里在薄空格处切成原文/译文，避免把下一句中文当翻译。

private fun Char.isKana(): Boolean =
    this in '\u3040'..'\u309F' || this in '\u30A0'..'\u30FF'

private fun Char.isCjkIdeograph(): Boolean = this in '\u4E00'..'\u9FFF'

private fun Char.isHangul(): Boolean = this in '\uAC00'..'\uD7AF'

private fun Char.isLatinLetter(): Boolean = this in 'A'..'Z' || this in 'a'..'z'

private data class ScriptProfile(
    val kana: Boolean,
    val cjk: Boolean,
    val hangul: Boolean,
    val latin: Boolean,
) {
    val hasIdeographic: Boolean get() = kana || cjk || hangul
    val isPureLatin: Boolean get() = latin && !hasIdeographic
}

private fun scriptProfileOf(text: String): ScriptProfile {
    var kana = false
    var cjk = false
    var hangul = false
    var latin = false
    for (ch in text) {
        if (ch.isKana()) kana = true
        else if (ch.isCjkIdeograph()) cjk = true
        else if (ch.isHangul()) hangul = true
        else if (ch.isLatinLetter()) latin = true
    }
    return ScriptProfile(kana, cjk, hangul, latin)
}

private val CREDIT_LINE = Regex(
    "(作词|作曲|编曲|作詞|作曲|編曲|lyrics|composed|arranged|written by|music by)",
    RegexOption.IGNORE_CASE,
)

private fun isCreditLine(text: String): Boolean = CREDIT_LINE.containsMatchIn(text)

private fun shouldSplitInline(left: String, right: String): Boolean {
    if (left.isEmpty() || right.isEmpty()) return false
    val l = scriptProfileOf(left)
    val r = scriptProfileOf(right)
    if (l.kana && r.kana) return false
    if (l.isPureLatin && r.isPureLatin) return false
    if (l.kana && !l.cjk && !l.hangul && r.cjk && !r.kana && !r.hangul && right.length < 3) {
        return false
    }
    if (l.kana != r.kana) return true
    if (l.isPureLatin && r.hasIdeographic) return true
    if (r.isPureLatin && l.hasIdeographic) return true
    return left.length >= 2 && right.length >= 2
}

/**
 * 判断同一时间戳的第二行是否真的是译文。
 * LRC 规范没有规定译文写法，除独立译文轨外，最稳的依据是「语言明显不同」：
 * 都含假名、都纯拉丁、纯汉字词+假名续句、都纯汉字时一律不判为译文，
 * 宁可少拆也不要把下一句原文吞进 translation。
 */
private fun isTranslationLike(original: String, candidate: String): Boolean {
    if (isCreditLine(original) || isCreditLine(candidate)) return false
    val a = scriptProfileOf(original)
    val b = scriptProfileOf(candidate)
    if (a.kana && b.kana) return false
    if (a.isPureLatin && b.isPureLatin) return false
    val aPureCjk = a.cjk && !a.kana && !a.hangul && !a.latin
    val bPureCjk = b.cjk && !b.kana && !b.hangul && !b.latin
    if (aPureCjk && b.kana && !b.latin) return false
    if (aPureCjk && bPureCjk) return false
    return true
}

private fun splitInlineTranslation(line: String): Pair<String, String>? {
    if (isCreditLine(line)) return null
    // 只认 U+2009 薄空格（音乐标签 App 的同行双语约定）。
    // 普通空格与全角空格 U+3000 是日语/中文歌词的自然停顿，绝不能当译文分隔符。
    val index = line.indexOf('\u2009').takeIf { it > 0 } ?: return null
    val main = line.substring(0, index).trim()
    val sub = line.substring(index).trim()
    if (main.isEmpty() || sub.isEmpty()) return null
    if (isCreditLine(main)) return null
    if (!shouldSplitInline(main, sub)) return null
    return main to sub
}

private fun truncateWordsToLength(words: List<LyricWord>, length: Int): List<LyricWord> {
    if (words.isEmpty() || length <= 0) return emptyList()
    val kept = ArrayList<LyricWord>()
    var consumed = 0
    for (word in words) {
        if (consumed >= length) break
        val remaining = length - consumed
        if (word.text.length <= remaining) {
            kept += word
            consumed += word.text.length
        } else {
            kept += word.copy(text = word.text.substring(0, remaining), hasTrailingSpace = false)
            consumed = length
            break
        }
    }
    return kept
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
