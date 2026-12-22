package moe.megurine.music.music.lyrics
import org.json.JSONArray
import org.json.JSONObject

object LyricoLyrics {
    private const val MINUTE_MS = 60_000L
    private const val SECOND_MS = 1_000L

    fun toResult(payload: JSONObject): LyricResult? {
        when (payload.optString("type")) {
            "rawTtml" -> payload.optString("rawTtml").takeIf { it.isNotBlank() }
                ?.let { return LyricResult(it, "", "") }
            "rawEnhancedLrc" -> payload.optString("rawEnhancedLrc").takeIf { it.isNotBlank() }
                ?.let { return LyricResult(it, "", "") }
            "rawMultiPersonEnhancedLrc" -> payload.optString("rawMultiPersonEnhancedLrc").takeIf { it.isNotBlank() }
                ?.let { return LyricResult(it, "", "") }
            "rawPlainLrc" -> payload.optString("rawPlainLrc").takeIf { it.isNotBlank() }
                ?.let { return LyricResult(it, "", "") }
        }
        val lyric = buildLrc(payload.optJSONArray("original")) ?: return null
        return LyricResult(
            lyric = lyric,
            translation = buildLrc(payload.optJSONArray("translated")).orEmpty(),
            roman = buildLrc(payload.optJSONArray("romanization")).orEmpty(),
        )
    }

    private fun buildLrc(rows: JSONArray?): String? {
        if (rows == null || rows.length() == 0) return null
        val out = StringBuilder()
        for (index in 0 until rows.length()) {
            val row = rows.optJSONArray(index) ?: continue
            val start = row.optLong(0, -1L)
            if (start < 0L) continue
            out.append('[').append(timeText(start)).append(']')
            when (val content = row.opt(2)) {
                is JSONArray -> {
                    for (wordIndex in 0 until content.length()) {
                        val word = content.optJSONArray(wordIndex) ?: continue
                        val wordStart = word.optLong(0, start).coerceAtLeast(0L)
                        val text = word.optString(2)
                        out.append('<').append(timeText(wordStart)).append('>').append(text)
                    }
                }
                null -> Unit
                else -> out.append(content.toString())
            }
            out.append('\n')
        }
        return out.toString().ifBlank { null }
    }

    private fun timeText(value: Long): String {
        val total = value.coerceAtLeast(0L)
        val minute = total / MINUTE_MS
        val second = (total % MINUTE_MS) / SECOND_MS
        val milli = total % SECOND_MS
        return minute.toString().padStart(2, '0') + ":" +
            second.toString().padStart(2, '0') + "." +
            milli.toString().padStart(3, '0')
    }
}
