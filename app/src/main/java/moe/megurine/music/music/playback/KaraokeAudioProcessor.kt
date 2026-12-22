package moe.megurine.music.music.playback
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer
import kotlin.math.exp
import kotlin.math.roundToInt

@UnstableApi
internal class KaraokeAudioProcessor(
    private val enabled: () -> Boolean,
    private val strength: () -> Float,
) : BaseAudioProcessor() {
    private var splitter: VocalSplitter? = null
    private var smoothStrength = 0.0
    private var smoothCoefficient = 0.002

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat =
        when (inputAudioFormat.encoding) {
            C.ENCODING_PCM_16BIT, C.ENCODING_PCM_FLOAT -> inputAudioFormat
            else -> AudioProcessor.AudioFormat.NOT_SET
        }

    override fun onFlush(streamMetadata: AudioProcessor.StreamMetadata) {
        splitter = null
        smoothStrength = 0.0
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        if (!inputBuffer.hasRemaining()) return
        val output = replaceOutputBuffer(inputBuffer.remaining())
        val stereo = inputAudioFormat.channelCount == 2
        val target = if (enabled() && stereo) {
            strength().coerceIn(0f, 1f) * STRENGTH_SCALE
        } else {
            0.0
        }
        if (target == 0.0 && smoothStrength < 1e-4) {
            output.put(inputBuffer)
            output.flip()
            return
        }
        val split = if (stereo) splitter ?: VocalSplitter(inputAudioFormat.sampleRate).also {
            smoothStrength = target
            splitter = it
        } else null

        if (split == null) {
            output.put(inputBuffer)
            output.flip()
            return
        }

        smoothCoefficient = 1.0 - exp(-1.0 / (inputAudioFormat.sampleRate * 0.02))
        val floatingPoint = inputAudioFormat.encoding == C.ENCODING_PCM_FLOAT
        val frameBytes = inputAudioFormat.bytesPerFrame.coerceAtLeast(1)
        val frames = inputBuffer.remaining() / frameBytes
        for (frame in 0 until frames) {
            val left = if (floatingPoint) inputBuffer.getFloat().toDouble() else inputBuffer.getShort() / 32768.0
            val right = if (floatingPoint) inputBuffer.getFloat().toDouble() else inputBuffer.getShort() / 32768.0
            smoothStrength += (target - smoothStrength) * smoothCoefficient
            val (outLeft, outRight) = split.process(left, right, smoothStrength)
            if (floatingPoint) {
                output.putFloat(outLeft.toFloat())
                output.putFloat(outRight.toFloat())
            } else {
                output.putShort((outLeft * 32768.0).coerceIn(-32768.0, 32767.0).roundToInt().toShort())
                output.putShort((outRight * 32768.0).coerceIn(-32768.0, 32767.0).roundToInt().toShort())
            }
        }
        while (inputBuffer.hasRemaining() && output.hasRemaining()) output.put(inputBuffer.get())
        output.flip()
    }

    private class VocalSplitter(sampleRate: Int) {
        private val rate = sampleRate.coerceAtLeast(8000).toDouble()

        private val lowA = AudioBiquad.lowPass(150.0, rate, BUTTERWORTH, 1)
        private val lowB = AudioBiquad.lowPass(150.0, rate, BUTTERWORTH, 1)
        private val highA = AudioBiquad.highPass(150.0, rate, BUTTERWORTH, 1)
        private val highB = AudioBiquad.highPass(150.0, rate, BUTTERWORTH, 1)

        private val vocalA = AudioBiquad.lowPass(5500.0, rate, BUTTERWORTH, 1)
        private val vocalB = AudioBiquad.lowPass(5500.0, rate, BUTTERWORTH, 1)
        private val airA = AudioBiquad.highPass(5500.0, rate, BUTTERWORTH, 1)
        private val airB = AudioBiquad.highPass(5500.0, rate, BUTTERWORTH, 1)

        private val envelope = 1.0 - exp(-1.0 / (rate * 0.025))
        private var midEnergy = 1e-6
        private var sideEnergy = 1e-6

        fun process(left: Double, right: Double, strength: Double): Pair<Double, Double> {
            val mid = (left + right) * 0.5
            val side = (left - right) * 0.5

            val low = lowB.process(lowA.process(mid, 0), 0)
            val above = highB.process(highA.process(mid, 0), 0)
            val vocal = vocalB.process(vocalA.process(above, 0), 0)
            val air = airB.process(airA.process(above, 0), 0)

            midEnergy += (vocal * vocal - midEnergy) * envelope
            sideEnergy += (side * side - sideEnergy) * envelope
            val confidence = (midEnergy / (midEnergy + sideEnergy * 0.65 + 1e-9)).coerceIn(0.0, 1.0)

            val attenuation = (strength * (0.76 + 0.24 * confidence)).coerceAtMost(1.0)
            val newMid = low + vocal * (1.0 - attenuation) + air
            val newSide = side * (1.0 + 0.16 * strength)
            return (newMid + newSide).coerceIn(-1.0, 1.0) to
                (newMid - newSide).coerceIn(-1.0, 1.0)
        }
    }
}

private const val BUTTERWORTH = 0.7071067811865476

private const val STRENGTH_SCALE = 2.0
