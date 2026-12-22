package moe.megurine.music.music.playback
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.roundToInt
import kotlin.math.tanh

@UnstableApi
internal class AdvancedEffectsAudioProcessor(
    private val enabled: () -> Boolean,
    private val effect: () -> Int,
) : BaseAudioProcessor() {
    private var engine: Engine? = null

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat =
        when (inputAudioFormat.encoding) {
            C.ENCODING_PCM_16BIT, C.ENCODING_PCM_FLOAT -> inputAudioFormat
            else -> AudioProcessor.AudioFormat.NOT_SET
        }

    override fun onFlush(streamMetadata: AudioProcessor.StreamMetadata) {
        engine = null
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        if (!inputBuffer.hasRemaining()) return
        val output = replaceOutputBuffer(inputBuffer.remaining())
        if (!enabled() || inputAudioFormat.channelCount != 2) {
            output.put(inputBuffer)
            output.flip()
            return
        }
        val engine = engine ?: Engine(inputAudioFormat.sampleRate, inputAudioFormat.channelCount)
            .also { this.engine = it }
        engine.process(
            input = inputBuffer,
            output = output,
            effect = effect(),
            floatingPoint = inputAudioFormat.encoding == C.ENCODING_PCM_FLOAT,
        )
        output.flip()
    }

    private class Engine(private val sampleRate: Int, private val channelCount: Int) {
        private val blendStep = 1.0 / (sampleRate.coerceAtLeast(8000) * 0.03)
        private var active: EffectChain? = null
        private var activeIndex = Int.MIN_VALUE
        private var retiring: EffectChain? = null
        private var blend = 1.0

        fun process(input: ByteBuffer, output: ByteBuffer, effect: Int, floatingPoint: Boolean) {
            val chain = active?.takeIf { activeIndex == effect } ?: run {
                if (active != null) {
                    retiring = active
                    blend = 0.0
                }
                EffectChain(sampleRate.coerceAtLeast(8000), channelCount, effect).also {
                    active = it
                    activeIndex = effect
                }
            }
            val frameBytes = (if (floatingPoint) 4 else 2) * channelCount
            val frames = input.remaining() / frameBytes.coerceAtLeast(1)
            var unstable = false
            for (frame in 0 until frames) {
                val left = if (floatingPoint) {
                    input.getFloat().toDouble()
                } else {
                    input.getShort() / 32768.0
                }
                val right = if (channelCount > 1) {
                    if (floatingPoint) input.getFloat().toDouble() else input.getShort() / 32768.0
                } else {
                    left
                }
                chain.process(left, right)
                var outLeft = chain.outLeft
                var outRight = chain.outRight
                val previous = retiring
                if (previous != null) {
                    previous.process(left, right)
                    blend = (blend + blendStep).coerceAtMost(1.0)
                    val weight = blend
                    outLeft = previous.outLeft * (1.0 - weight) + outLeft * weight
                    outRight = previous.outRight * (1.0 - weight) + outRight * weight
                    if (blend >= 1.0) retiring = null
                }
                if (!outLeft.isFinite() || !outRight.isFinite()) {
                    unstable = true
                    outLeft = 0.0
                    outRight = 0.0
                }
                if (floatingPoint) {
                    output.putFloat(outLeft.toFloat())
                    if (channelCount > 1) output.putFloat(outRight.toFloat())
                } else {
                    output.putShort((outLeft * 32768.0).coerceIn(-32768.0, 32767.0).roundToInt().toShort())
                    if (channelCount > 1) {
                        output.putShort(
                            (outRight * 32768.0).coerceIn(-32768.0, 32767.0).roundToInt().toShort(),
                        )
                    }
                }
            }
            if (unstable) {
                active = null
                activeIndex = Int.MIN_VALUE
                retiring = null
            }
            while (input.hasRemaining() && output.hasRemaining()) output.put(input.get())
        }
    }
}

private const val BUTTERWORTH = 0.7071067811865476

private class EffectChain(
    private val sampleRate: Int,
    private val channelCount: Int,
    profile: Int,
) {
    var outLeft = 0.0
        private set
    var outRight = 0.0
        private set

    private val rate = sampleRate.coerceAtLeast(8000).toDouble()
    private var preamp = 1.0
    private val tone = mutableListOf<AudioBiquad>()
    private var bass: BassEnhancer? = null
    private var virtualBass: VirtualBass? = null
    private var tube: TubeStage? = null
    private var reverb: Reverb? = null
    private var crossfeed: Crossfeed? = null
    private var width: StereoWidth? = null

    init {
        when (profile) {
            PROFILE_ELASTIC_BASS -> {
                preamp = 0.70
                tone += peak(62.0, 2.4, 1.0)
                tone += shelfLow(90.0, 3.2)
                tone += peak(250.0, -3.6, 1.0)
                tone += shelfHigh(9500.0, 1.8)
                virtualBass = VirtualBass(rate, channelCount, 0.74)
            }

            PROFILE_VOCAL -> {
                preamp = 0.62
                tone += peak(250.0, -3.2, 1.0)
                tone += peak(1000.0, 3.2, 1.0)
                tone += peak(2000.0, 4.4, 1.1)
                tone += peak(4000.0, 2.8, 1.2)
                tone += shelfHigh(9500.0, 1.8)
                width = StereoWidth(rate, 1.10)
            }

            PROFILE_NIGHT -> {
                preamp = 0.82
                tone += shelfLow(90.0, 2.4)
                tone += peak(2000.0, -2.8, 0.9)
                tone += peak(4000.0, -1.8, 1.0)
                tone += shelfHigh(9500.0, -1.2)
                virtualBass = VirtualBass(rate, channelCount, 0.36)
                crossfeed = Crossfeed(rate, 0.14)
            }

            PROFILE_LIVE_HOUSE -> {
                preamp = 0.78
                tone += peak(4000.0, 3.0, 1.0)
                virtualBass = VirtualBass(rate, channelCount, 0.38)
                reverb = Reverb(rate, wet = 0.24, feedback = 0.72)
                width = StereoWidth(rate, 1.38)
            }

            PROFILE_CONCERT_HALL -> {
                preamp = 0.74
                tone += highPass(18.0)
                tone += shelfLow(130.0, 2.2)
                tone += shelfHigh(13500.0, -0.7)
                tube = TubeStage(rate, channelCount)
                reverb = Reverb(rate, wet = 0.08, feedback = 0.62)
                crossfeed = Crossfeed(rate, 0.10)
                width = StereoWidth(rate, 1.24)
            }

            else -> {
                preamp = 0.72
                tone += peak(62.0, 1.6, 1.0)
                tone += peak(250.0, -2.0, 1.0)
                bass = BassEnhancer(rate, channelCount)
                width = StereoWidth(rate, 1.20)
            }
        }
    }

    fun process(left: Double, right: Double) {
        var l = left * preamp
        var r = right * preamp
        tube?.let {
            l = it.process(l, 0)
            r = it.process(r, 1)
        }
        for (filter in tone) {
            l = filter.process(l, 0)
            r = filter.process(r, 1)
        }
        bass?.let {
            l = it.process(l, 0)
            r = it.process(r, 1)
        }
        virtualBass?.let {
            l = it.process(l, 0)
            r = it.process(r, 1)
        }
        reverb?.let {
            val wet = it.render((l + r) * 0.5)
            l += wet
            r += wet
        }
        crossfeed?.let {
            it.apply(l, r)
            l = it.outLeft
            r = it.outRight
        }
        width?.let {
            it.apply(l, r)
            l = it.outLeft
            r = it.outRight
        }
        outLeft = limit(l)
        outRight = limit(r)
    }

    private fun peak(frequency: Double, gainDb: Double, q: Double): AudioBiquad =
        AudioBiquad.peaking(frequency, rate, q, gainDb, channelCount)

    private fun shelfLow(frequency: Double, gainDb: Double): AudioBiquad =
        AudioBiquad.lowShelf(frequency, rate, gainDb, channelCount)

    private fun shelfHigh(frequency: Double, gainDb: Double): AudioBiquad =
        AudioBiquad.highShelf(frequency.coerceAtMost(rate * 0.45), rate, gainDb, channelCount)

    private fun highPass(frequency: Double): AudioBiquad =
        AudioBiquad.highPass(frequency, rate, BUTTERWORTH, channelCount)

    private fun limit(x: Double): Double {
        val threshold = 0.95
        if (x > threshold) return threshold + (1 - threshold) * tanh((x - threshold) / (1 - threshold))
        if (x < -threshold) return -(threshold + (1 - threshold) * tanh((-x - threshold) / (1 - threshold)))
        return x
    }
}

private class BassEnhancer(rate: Double, channels: Int) {
    private val lowA = AudioBiquad.lowPass(112.5, rate, BUTTERWORTH, channels)
    private val lowB = AudioBiquad.lowPass(112.5, rate, BUTTERWORTH, channels)
    private val highA = AudioBiquad.highPass(112.5, rate, BUTTERWORTH, channels)
    private val highB = AudioBiquad.highPass(112.5, rate, BUTTERWORTH, channels)
    private val envelope = DoubleArray(channels)
    private val envelopeCoefficient = 1.0 - exp(-1.0 / (rate * 0.01))

    fun process(input: Double, channel: Int): Double {
        val low = lowB.process(lowA.process(input, channel), channel)
        val high = highB.process(highA.process(input, channel), channel)
        envelope[channel] += (abs(low) - envelope[channel]) * envelopeCoefficient
        val drive = 2.4 / (1.0 + 2.2 * envelope[channel])
        return high + tanh(low * drive) / drive * 1.35
    }
}

private class VirtualBass(rate: Double, channels: Int, private val amount: Double) {
    private val low = AudioBiquad.lowPass(120.0, rate, BUTTERWORTH, channels)

    fun process(input: Double, channel: Int): Double {
        val bass = low.process(input, channel)
        return input + tanh(bass * 4.0) * 0.22 * amount
    }
}

private class TubeStage(rate: Double, channels: Int) {
    private val envelope = DoubleArray(channels)
    private val attack = 1.0 - exp(-1.0 / (rate * 0.004))
    private val release = 1.0 - exp(-1.0 / (rate * 0.120))

    fun process(input: Double, channel: Int): Double {
        val drive = 1.28
        val shaped = tanh(drive * input) / tanh(drive)
        val second = 0.06 * drive * input * input
        var output = shaped + second
        val magnitude = abs(output)
        envelope[channel] += (magnitude - envelope[channel]) *
            if (magnitude > envelope[channel]) attack else release
        output *= 1.0 - 0.12 * envelope[channel]
        return output
    }
}

private class Reverb(rate: Double, private val wet: Double, feedback: Double) {
    private val preDelay = DoubleArray((rate * 0.022).toInt().coerceAtLeast(1))
    private var preIndex = 0
    private val combLengths = intArrayOf(1116, 1188, 1277, 1356)
    private val combs = Array(combLengths.size) { index ->
        Comb((combLengths[index] * rate / 44100.0).toInt().coerceAtLeast(8), feedback)
    }
    private val allPassLengths = intArrayOf(556, 441)
    private val allPasses = Array(allPassLengths.size) { index ->
        AllPass((allPassLengths[index] * rate / 44100.0).toInt().coerceAtLeast(8))
    }

    fun render(input: Double): Double {
        val delayed = preDelay[preIndex]
        preDelay[preIndex] = input
        preIndex = (preIndex + 1) % preDelay.size
        var accumulated = 0.0
        for (comb in combs) accumulated += comb.process(delayed)
        accumulated /= combs.size
        for (allPass in allPasses) accumulated = allPass.process(accumulated)
        return accumulated * wet
    }

    private class Comb(size: Int, private val feedback: Double) {
        private val buffer = DoubleArray(size)
        private var index = 0
        private var damping = 0.0

        fun process(input: Double): Double {
            val delayed = buffer[index]
            damping = delayed * 0.75 + damping * 0.25
            buffer[index] = input + damping * feedback
            index = (index + 1) % buffer.size
            return delayed
        }
    }

    private class AllPass(size: Int) {
        private val buffer = DoubleArray(size)
        private var index = 0

        fun process(input: Double): Double {
            val delayed = buffer[index]
            val output = -input + delayed
            buffer[index] = input + delayed * 0.5
            index = (index + 1) % buffer.size
            return output
        }
    }
}

private class Crossfeed(rate: Double, private val amount: Double) {
    private val left = AudioBiquad.lowPass(700.0, rate, 0.5, 1)
    private val right = AudioBiquad.lowPass(700.0, rate, 0.5, 1)
    var outLeft = 0.0
        private set
    var outRight = 0.0
        private set

    fun apply(leftSample: Double, rightSample: Double) {
        val bleedFromRight = right.process(rightSample, 0) * amount * 0.5
        val bleedFromLeft = left.process(leftSample, 0) * amount * 0.5
        outLeft = leftSample + bleedFromRight
        outRight = rightSample + bleedFromLeft
    }
}

private class StereoWidth(rate: Double, private val factor: Double) {
    private val sideLowPass = AudioBiquad.lowPass(210.0, rate, BUTTERWORTH, 1)
    var outLeft = 0.0
        private set
    var outRight = 0.0
        private set

    fun apply(leftSample: Double, rightSample: Double) {
        val mid = (leftSample + rightSample) * 0.5
        val side = (leftSample - rightSample) * 0.5
        val anchored = sideLowPass.process(side, 0)
        val widened = anchored + (side - anchored) * factor
        outLeft = mid + widened
        outRight = mid - widened
    }
}

internal const val PROFILE_SUPER_BASS = 0
internal const val PROFILE_ELASTIC_BASS = 1
internal const val PROFILE_VOCAL = 2
internal const val PROFILE_NIGHT = 3
internal const val PROFILE_LIVE_HOUSE = 4
internal const val PROFILE_CONCERT_HALL = 5
