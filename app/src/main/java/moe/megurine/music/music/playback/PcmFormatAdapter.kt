package moe.megurine.music.music.playback
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer
import java.nio.ByteOrder

@UnstableApi
internal class PcmFormatAdapter : BaseAudioProcessor() {
    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat =
        when (inputAudioFormat.encoding) {
            C.ENCODING_PCM_24BIT, C.ENCODING_PCM_32BIT -> AudioProcessor.AudioFormat(
                C.ENCODING_PCM_FLOAT,
                inputAudioFormat.sampleRate,
                inputAudioFormat.channelCount,
            )
            else -> AudioProcessor.AudioFormat.NOT_SET
        }

    override fun queueInput(inputBuffer: ByteBuffer) {
        if (!inputBuffer.hasRemaining()) return
        val channelCount = inputAudioFormat.channelCount.coerceAtLeast(1)
        val encoding = inputAudioFormat.encoding
        val sampleBytes = if (encoding == C.ENCODING_PCM_24BIT) 3 else 4
        val frameBytes = sampleBytes * channelCount
        val frames = inputBuffer.remaining() / frameBytes
        val output = replaceOutputBuffer(frames * Float.SIZE_BYTES * channelCount)
        for (frame in 0 until frames) {
            for (channel in 0 until channelCount) {
                output.putFloat(readSample(inputBuffer, encoding).toFloat())
            }
        }
        while (inputBuffer.hasRemaining() && output.hasRemaining()) output.put(inputBuffer.get())
        output.flip()
    }

    private fun readSample(buffer: ByteBuffer, encoding: Int): Double =
        if (encoding == C.ENCODING_PCM_24BIT) {
            read24(buffer) / 8388608.0
        } else {
            buffer.int / 2147483648.0
        }

    private fun read24(buffer: ByteBuffer): Int {
        val first = buffer.get().toInt() and 0xFF
        val second = buffer.get().toInt() and 0xFF
        val third = buffer.get().toInt() and 0xFF
        val packed = if (buffer.order() == ByteOrder.LITTLE_ENDIAN) {
            (third shl 16) or (second shl 8) or first
        } else {
            (first shl 16) or (second shl 8) or third
        }
        return (packed shl 8) shr 8
    }
}
