package moe.megurine.music.music.playback
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

internal class AudioBiquad private constructor(
    private val b0: Double,
    private val b1: Double,
    private val b2: Double,
    private val a1: Double,
    private val a2: Double,
    channelCount: Int,
) {
    private val z1 = DoubleArray(channelCount)
    private val z2 = DoubleArray(channelCount)

    fun process(input: Double, channel: Int): Double {
        val output = b0 * input + z1[channel]
        z1[channel] = b1 * input - a1 * output + z2[channel]
        z2[channel] = b2 * input - a2 * output
        return output
    }

    companion object {
        fun lowPass(frequency: Double, sampleRate: Double, q: Double, channels: Int): AudioBiquad {
            val omega = 2 * PI * frequency / sampleRate
            val alpha = sin(omega) / (2 * q)
            val cosine = cos(omega)
            val a0 = 1 + alpha
            return AudioBiquad(
                b0 = (1 - cosine) / 2 / a0,
                b1 = (1 - cosine) / a0,
                b2 = (1 - cosine) / 2 / a0,
                a1 = -2 * cosine / a0,
                a2 = (1 - alpha) / a0,
                channelCount = channels,
            )
        }

        fun highPass(frequency: Double, sampleRate: Double, q: Double, channels: Int): AudioBiquad {
            val omega = 2 * PI * frequency / sampleRate
            val alpha = sin(omega) / (2 * q)
            val cosine = cos(omega)
            val a0 = 1 + alpha
            return AudioBiquad(
                b0 = (1 + cosine) / 2 / a0,
                b1 = -(1 + cosine) / a0,
                b2 = (1 + cosine) / 2 / a0,
                a1 = -2 * cosine / a0,
                a2 = (1 - alpha) / a0,
                channelCount = channels,
            )
        }

        fun peaking(
            frequency: Double,
            sampleRate: Double,
            q: Double,
            gainDb: Double,
            channels: Int,
        ): AudioBiquad {
            val amplitude = 10.0.pow(gainDb / 40.0)
            val omega = 2 * PI * frequency / sampleRate
            val alpha = sin(omega) / (2 * q)
            val cosine = cos(omega)
            val a0 = 1 + alpha / amplitude
            return AudioBiquad(
                b0 = (1 + alpha * amplitude) / a0,
                b1 = -2 * cosine / a0,
                b2 = (1 - alpha * amplitude) / a0,
                a1 = -2 * cosine / a0,
                a2 = (1 - alpha / amplitude) / a0,
                channelCount = channels,
            )
        }

        fun lowShelf(
            frequency: Double,
            sampleRate: Double,
            gainDb: Double,
            channels: Int,
        ): AudioBiquad {
            val amplitude = 10.0.pow(gainDb / 40.0)
            val omega = 2 * PI * frequency / sampleRate
            val cosine = cos(omega)
            val alpha = sin(omega) / 2 * sqrt(2.0)
            val edge = 2 * sqrt(amplitude) * alpha
            val plus = amplitude + 1
            val minus = amplitude - 1
            val a0 = plus + minus * cosine + edge
            return AudioBiquad(
                b0 = amplitude * (plus - minus * cosine + edge) / a0,
                b1 = 2 * amplitude * (minus - plus * cosine) / a0,
                b2 = amplitude * (plus - minus * cosine - edge) / a0,
                a1 = -2 * (minus + plus * cosine) / a0,
                a2 = (plus + minus * cosine - edge) / a0,
                channelCount = channels,
            )
        }

        fun highShelf(
            frequency: Double,
            sampleRate: Double,
            gainDb: Double,
            channels: Int,
        ): AudioBiquad {
            val amplitude = 10.0.pow(gainDb / 40.0)
            val omega = 2 * PI * frequency / sampleRate
            val cosine = cos(omega)
            val alpha = sin(omega) / 2 * sqrt(2.0)
            val edge = 2 * sqrt(amplitude) * alpha
            val plus = amplitude + 1
            val minus = amplitude - 1
            val a0 = plus - minus * cosine + edge
            return AudioBiquad(
                b0 = amplitude * (plus + minus * cosine + edge) / a0,
                b1 = -2 * amplitude * (minus + plus * cosine) / a0,
                b2 = amplitude * (plus + minus * cosine - edge) / a0,
                a1 = 2 * (minus - plus * cosine) / a0,
                a2 = (plus - minus * cosine - edge) / a0,
                channelCount = channels,
            )
        }
    }
}
