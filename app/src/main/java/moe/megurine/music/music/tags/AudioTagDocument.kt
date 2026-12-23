package moe.megurine.music.music.tags

import java.io.File
import java.io.RandomAccessFile
import java.nio.charset.StandardCharsets
import org.jaudiotagger.audio.AudioFileIO
import org.jaudiotagger.tag.FieldKey
import org.jaudiotagger.tag.Tag
import org.jaudiotagger.tag.images.AndroidArtwork
import org.jaudiotagger.tag.mp4.Mp4FieldKey
import org.jaudiotagger.tag.mp4.Mp4Tag
import org.jaudiotagger.tag.mp4.field.Mp4TagReverseDnsField

/**
 * 可编辑的音频标签字段。
 * 标签读写引擎参考 AuraPlayer（AGPL-3.0）的 AudioTagDocument / LocalAudioTags 实现，
 * 并适配 Megurine TE 的本地歌曲模型。
 */
enum class AudioTagField(val key: FieldKey, val multiline: Boolean = false) {
    TITLE(FieldKey.TITLE),
    ARTIST(FieldKey.ARTIST),
    ALBUM(FieldKey.ALBUM),
    COMPOSER(FieldKey.COMPOSER),
    LYRICIST(FieldKey.LYRICIST),
    YEAR(FieldKey.YEAR),
    TRACK(FieldKey.TRACK),
    ALBUM_ARTIST(FieldKey.ALBUM_ARTIST),
    RELEASE_DATE(FieldKey.ORIGINAL_YEAR),
    COMMENT(FieldKey.COMMENT, multiline = true),
    LYRICS(FieldKey.LYRICS, multiline = true),
    ;

    fun accepts(value: String): Boolean = this != TRACK || value.all { it in '0'..'9' }
}

class TagCover(
    val bytes: ByteArray,
    val mime: String,
    val width: Int = 0,
    val height: Int = 0,
) {
    override fun equals(other: Any?): Boolean =
        other is TagCover && mime == other.mime && bytes.contentEquals(other.bytes)

    override fun hashCode(): Int = 31 * bytes.contentHashCode() + mime.hashCode()
}

data class AudioTagDocument(
    val values: Map<AudioTagField, String>,
    val cover: TagCover?,
) {
    operator fun get(field: AudioTagField): String = values[field].orEmpty()

    fun edited(field: AudioTagField, value: String): AudioTagDocument {
        require(field.accepts(value)) { "INVALID_TRACK_NUMBER" }
        return copy(
            values = values + (field to if (field.multiline) value else value.replace('\n', ' ').replace('\r', ' ')),
        )
    }
}

/**
 * 只修改发生变化的字段，保留其余标签、内嵌封面与音频编码数据；
 * 写入后重新读取校验，避免容器不支持某字段却误报成功。
 */
internal object AudioTagFiles {
    private val M4A_EXTENSIONS = setOf("m4a", "mp4", "m4b", "alac")
    private val LYRIC_FREEFORM_NAMES = setOf(
        "lyrics", "lyric", "unsyncedlyrics", "syncedlyrics", "uslt", "unsynced lyrics",
    )

    fun read(file: File): AudioTagDocument {
        val tag = AudioFileIO.read(file).tagOrCreateAndSetDefault
        val values = AudioTagField.entries.associateWith { field ->
            var value = runCatching { tag.getFirst(field.key) }.getOrDefault("")
            if (field == AudioTagField.LYRICS) {
                if (value.isBlank()) value = readMp4TagLyrics(tag)
                if (value.isBlank() && file.extension.lowercase() in M4A_EXTENSIONS) {
                    value = readM4aLyricsFallback(file)
                }
                value = normalizeLyricsLineEndings(value)
            }
            value
        }
        val art = tag.artworkList?.let { list ->
            list.firstOrNull { it.pictureType == 3 } ?: list.firstOrNull()
        }
        val cover = art?.binaryData?.takeIf { it.isNotEmpty() }?.let {
            TagCover(it, art.mimeType.orEmpty(), art.width, art.height)
        }
        return AudioTagDocument(values, cover)
    }

    /** 读取内嵌歌词；M4A/MP4 直接扫描 atom，避免 jaudiotagger 漏读。 */
    fun readEmbeddedLyrics(file: File): String {
        if (file.extension.lowercase() in M4A_EXTENSIONS) {
            val direct = readM4aLyricsFallback(file)
            if (direct.isNotBlank()) return direct
        }
        return runCatching { read(file)[AudioTagField.LYRICS] }.getOrDefault("")
    }

    private fun readMp4TagLyrics(tag: Tag): String {
        val mp4 = tag as? Mp4Tag ?: return ""
        val std = runCatching { mp4.getFirst(Mp4FieldKey.LYRICS) }.getOrDefault("")
        if (std.isNotBlank()) return std
        val iter = runCatching { mp4.fields }.getOrNull() ?: return ""
        while (iter.hasNext()) {
            val field = iter.next() ?: continue
            val id = field.id.orEmpty()
            if (id == "\u00A9lyr" || id.equals("©lyr", ignoreCase = true)) {
                val content = field.toString().trim()
                if (content.isNotBlank()) return content
            }
            if (field is Mp4TagReverseDnsField) {
                val desc = field.descriptor.orEmpty().trim().lowercase()
                if (desc in LYRIC_FREEFORM_NAMES) {
                    val content = field.content.orEmpty().trim()
                    if (content.isNotBlank()) return content
                }
            }
        }
        return ""
    }

    /** 逐层遍历 moov -> udta -> meta -> ilst，直接读 ©lyr 与 freeform(----) 歌词 atom。 */
    internal fun readM4aLyricsFallback(file: File): String {
        return runCatching {
            RandomAccessFile(file, "r").use { raf ->
                val found = scanMp4Container(raf, 0L, raf.length(), 0)
                normalizeLyricsLineEndings(found.orEmpty())
            }
        }.getOrDefault("")
    }

    private fun scanMp4Container(raf: RandomAccessFile, start: Long, end: Long, depth: Int): String? {
        if (depth > 8 || start >= end) return null
        var pos = start
        val header = ByteArray(8)
        while (pos + 8 <= end) {
            raf.seek(pos)
            if (raf.read(header) != 8) break
            var size = ((header[0].toLong() and 0xFF) shl 24) or
                ((header[1].toLong() and 0xFF) shl 16) or
                ((header[2].toLong() and 0xFF) shl 8) or
                (header[3].toLong() and 0xFF)
            var headerSize = 8L
            if (size == 1L) {
                if (pos + 16 > end) break
                size = raf.readLong()
                headerSize = 16L
            } else if (size == 0L) {
                size = end - pos
            }
            if (size < headerSize || pos + size > end) break
            val boxStart = pos + headerSize
            val boxEnd = pos + size

            val b0 = header[4].toInt() and 0xFF
            val b1 = header[5].toInt() and 0xFF
            val b2 = header[6].toInt() and 0xFF
            val b3 = header[7].toInt() and 0xFF
            val isLyr = b0 == 0xA9 && b1 == 'l'.code && b2 == 'y'.code && b3 == 'r'.code
            val type = String(header, 4, 4, StandardCharsets.ISO_8859_1)

            when {
                isLyr -> {
                    val text = readIlstDataText(raf, boxStart, boxEnd)
                    if (!text.isNullOrBlank()) return text
                }
                type == "----" -> {
                    val text = readFreeformLyricAtom(raf, boxStart, boxEnd)
                    if (!text.isNullOrBlank()) return text
                }
                type == "moov" || type == "udta" || type == "ilst" -> {
                    val hit = scanMp4Container(raf, boxStart, boxEnd, depth + 1)
                    if (!hit.isNullOrBlank()) return hit
                }
                type == "meta" -> {
                    // ISO BMFF 'meta' 是 FullBox（4 字节 version+flags），个别旧编码器省略。
                    val hit = (if (boxStart + 4 < boxEnd) scanMp4Container(raf, boxStart + 4, boxEnd, depth + 1) else null)
                        ?: scanMp4Container(raf, boxStart, boxEnd, depth + 1)
                    if (!hit.isNullOrBlank()) return hit
                }
            }
            pos = boxEnd
        }
        return null
    }

    private fun readFreeformLyricAtom(raf: RandomAccessFile, start: Long, end: Long): String? {
        var pos = start
        val header = ByteArray(8)
        var nameMatches = false
        var dataText: String? = null
        while (pos + 8 <= end) {
            raf.seek(pos)
            if (raf.read(header) != 8) break
            val size = ((header[0].toLong() and 0xFF) shl 24) or
                ((header[1].toLong() and 0xFF) shl 16) or
                ((header[2].toLong() and 0xFF) shl 8) or
                (header[3].toLong() and 0xFF)
            if (size < 8 || pos + size > end) break
            val type = String(header, 4, 4, StandardCharsets.ISO_8859_1)
            val payloadStart = pos + 8
            val payloadLen = (size - 8).toInt()
            if (type == "name" && payloadLen > 4 && payloadLen <= 256) {
                raf.seek(payloadStart + 4)
                val buf = ByteArray(payloadLen - 4)
                raf.readFully(buf)
                val name = String(buf, StandardCharsets.UTF_8).trim().lowercase()
                if (name in LYRIC_FREEFORM_NAMES) nameMatches = true
            } else if (type == "data" && payloadLen > 8 && payloadLen <= 2 * 1024 * 1024) {
                dataText = decodeDataAtom(raf, payloadStart, payloadLen)
            }
            pos += size
        }
        return if (nameMatches) dataText else null
    }

    private fun readIlstDataText(raf: RandomAccessFile, start: Long, end: Long): String? {
        var pos = start
        val header = ByteArray(8)
        while (pos + 8 <= end) {
            raf.seek(pos)
            if (raf.read(header) != 8) break
            val size = ((header[0].toLong() and 0xFF) shl 24) or
                ((header[1].toLong() and 0xFF) shl 16) or
                ((header[2].toLong() and 0xFF) shl 8) or
                (header[3].toLong() and 0xFF)
            if (size < 8 || pos + size > end) break
            val type = String(header, 4, 4, StandardCharsets.ISO_8859_1)
            val payloadLen = (size - 8).toInt()
            if (type == "data" && payloadLen > 8 && payloadLen <= 2 * 1024 * 1024) {
                val decoded = decodeDataAtom(raf, pos + 8, payloadLen)
                if (!decoded.isNullOrBlank()) return decoded
            }
            pos += size
        }
        return null
    }

    private fun decodeDataAtom(raf: RandomAccessFile, payloadStart: Long, payloadLen: Int): String? {
        raf.seek(payloadStart)
        val typeIndicator = raf.readInt()
        raf.readInt() // locale
        val textLen = payloadLen - 8
        if (textLen <= 0) return null
        val bytes = ByteArray(textLen)
        raf.readFully(bytes)
        val charset = when (typeIndicator and 0xFF) {
            2 -> StandardCharsets.UTF_16BE
            else -> StandardCharsets.UTF_8
        }
        return String(bytes, charset).trim('\u0000', ' ', '\t')
    }

    private fun normalizeLyricsLineEndings(raw: String): String =
        if (raw.contains('\r')) raw.replace("\r\n", "\n").replace('\r', '\n') else raw

    fun edit(file: File, original: AudioTagDocument, draft: AudioTagDocument) {
        val audio = AudioFileIO.read(file)
        val tag = audio.tagOrCreateAndSetDefault
        for (field in AudioTagField.entries) {
            if (draft[field] == original[field]) continue
            require(field.accepts(draft[field])) { "INVALID_TRACK_NUMBER" }
            if (draft[field].isEmpty()) tag.deleteField(field.key) else tag.setField(field.key, draft[field])
        }
        if (draft.cover != original.cover) {
            tag.deleteArtworkField()
            draft.cover?.let { cover ->
                tag.setField(AndroidArtwork().apply {
                    binaryData = cover.bytes
                    mimeType = cover.mime
                    pictureType = 3
                    description = ""
                    width = cover.width
                    height = cover.height
                })
            }
        }
        audio.commit()
        val saved = read(file)
        // 容器无法表达被改字段时绝不发布，避免「显示保存成功但文件未变」。
        for (field in AudioTagField.entries) {
            if (draft[field] != original[field]) {
                check(saved[field] == draft[field]) { "TAG_VERIFICATION_FAILED:$field" }
            }
        }
        if (draft.cover != original.cover) check(saved.cover == draft.cover) { "COVER_VERIFICATION_FAILED" }
    }
}
