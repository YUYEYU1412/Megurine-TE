package moe.megurine.music.music.playback

import androidx.media3.extractor.Extractor
import androidx.media3.extractor.amr.AmrExtractor
import androidx.media3.extractor.flac.FlacExtractor
import androidx.media3.extractor.mp3.Mp3Extractor
import androidx.media3.extractor.mp4.FragmentedMp4Extractor
import androidx.media3.extractor.mp4.Mp4Extractor
import androidx.media3.extractor.ogg.OggExtractor
import androidx.media3.extractor.text.SubtitleParser
import androidx.media3.extractor.ts.Ac3Extractor
import androidx.media3.extractor.ts.AdtsExtractor
import androidx.media3.extractor.wav.WavExtractor

internal enum class PlaybackFormat(
    val extensions: Set<String>,
    val mimeTypes: Set<String>,
    private val factory: () -> Extractor,
) {
    MP3(setOf("mp3"), setOf("audio/mpeg"), ::Mp3Extractor),
    M4A(
        setOf("m4a", "mp4", "m4b", "3gp"),
        setOf("audio/mp4", "audio/mp4a-latm", "audio/3gpp", "audio/3gpp2", "video/mp4"),
        { Mp4Extractor(SubtitleParser.Factory.UNSUPPORTED) },
    ),
    // 分片 MP4 与 M4A 共用扩展名，这里只参与解码器注册，不重复计入曲库过滤集合。
    FRAGMENTED_MP4(
        emptySet(),
        emptySet(),
        { FragmentedMp4Extractor(SubtitleParser.Factory.UNSUPPORTED) },
    ),
    FLAC(setOf("flac"), setOf("audio/flac", "audio/x-flac"), ::FlacExtractor),
    OGG(setOf("ogg", "oga", "opus"), setOf("audio/ogg", "audio/opus"), ::OggExtractor),
    WAV(setOf("wav", "wave"), setOf("audio/wav", "audio/x-wav", "audio/wave"), ::WavExtractor),
    AAC(setOf("aac"), setOf("audio/aac", "audio/aacp"), ::AdtsExtractor),
    AMR(setOf("amr"), setOf("audio/amr"), ::AmrExtractor),
    AC3(setOf("ac3"), setOf("audio/ac3", "audio/x-ac3"), ::Ac3Extractor),
    ;


    fun createExtractor(): Extractor = factory()
}

internal object PlaybackFormats {
    val extensions: Set<String> = PlaybackFormat.entries.flatMap { it.extensions }.toSet()
    val mimeTypes: Set<String> = PlaybackFormat.entries.flatMap { it.mimeTypes }.toSet()

    fun createExtractors(): Array<Extractor> =
        PlaybackFormat.entries.map { it.createExtractor() }.toTypedArray()
}
