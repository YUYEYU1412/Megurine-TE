package moe.megurine.music.ui.effects.glass
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import moe.megurine.music.ui.utils.isAppDarkTheme
import top.yukonga.miuix.kmp.material.RuntimeShader
import top.yukonga.miuix.kmp.material.asBrush
import top.yukonga.miuix.kmp.theme.MiuixTheme

private const val AURORA_FRAG = """
    uniform vec2 uResolution;
    uniform float uAnimTime;
    uniform vec4 uBound;
    uniform float uTranslateY;
    uniform vec3 uPoints[4];
    uniform vec2 uPointsAnim[4];
    uniform vec4 uColors[4];
    uniform float uAlphaMulti;
    uniform float uNoiseScale;
    uniform float uPointRadiusMulti;
    uniform float uSaturateOffset;
    uniform float uLightOffset;

    vec3 rgb2hsv(vec3 c) {
        vec4 K = vec4(0.0, -1.0 / 3.0, 2.0 / 3.0, -1.0);
        vec4 p = mix(vec4(c.bg, K.wz), vec4(c.gb, K.xy), step(c.b, c.g));
        vec4 q = mix(vec4(p.xyw, c.r), vec4(c.r, p.yzx), step(p.x, c.r));
        float d = q.x - min(q.w, q.y);
        float e = 1.0e-10;
        return vec3(abs(q.z + (q.w - q.y) / (6.0 * d + e)), d / (q.x + e), q.x);
    }

    vec3 hsv2rgb(vec3 c) {
        vec4 K = vec4(1.0, 2.0 / 3.0, 1.0 / 3.0, 3.0);
        vec3 p = abs(fract(c.xxx + K.xyz) * 6.0 - K.www);
        return c.z * mix(K.xxx, clamp(p - K.xxx, 0.0, 1.0), c.y);
    }

    float hash(vec2 p) {
        vec3 p3 = fract(vec3(p.xyx) * 0.13);
        p3 += dot(p3, p3.yzx + 3.333);
        return fract((p3.x + p3.y) * p3.z);
    }

    float perlin(vec2 x) {
        vec2 i = floor(x); vec2 f = fract(x);
        float a = hash(i); float b = hash(i + vec2(1.0, 0.0));
        float c = hash(i + vec2(0.0, 1.0)); float d = hash(i + vec2(1.0, 1.0));
        vec2 u = f * f * (3.0 - 2.0 * f);
        return mix(a, b, u.x) + (c - a) * u.y * (1.0 - u.x) + (d - b) * u.x * u.y;
    }

    float gradientNoise(in vec2 uv) {
        return fract(52.9829189 * fract(dot(uv, vec2(0.06711056, 0.00583715))));
    }

    vec4 main(vec2 fragCoord) {
        vec2 vUv = fragCoord / uResolution;
        vUv.y = 1.0 - vUv.y;
        vec2 uv = vUv;
        uv -= vec2(0.0, uTranslateY);
        uv.xy -= uBound.xy;
        uv.xy /= uBound.zw;
        vec4 color = vec4(0.0);
        float noiseValue = perlin(vUv * uNoiseScale + vec2(-uAnimTime, -uAnimTime));
        for (int i = 0; i < 4; i++) {
            vec4 pointColor = uColors[i];
            pointColor.rgb *= pointColor.a;
            vec2 point = uPointsAnim[i];
            float rad = uPoints[i].z * uPointRadiusMulti;
            float d = distance(uv, point);
            float pct = smoothstep(rad, 0.0, d);
            color.rgb = mix(color.rgb, pointColor.rgb, pct);
            color.a = mix(color.a, pointColor.a, pct);
        }
        float oppositeNoise = smoothstep(0.0, 1.0, noiseValue);
        color.rgb /= color.a;
        vec3 hsv = rgb2hsv(color.rgb);
        hsv.y = mix(hsv.y, 0.0, oppositeNoise * uSaturateOffset);
        color.rgb = hsv2rgb(hsv);
        color.rgb += oppositeNoise * uLightOffset;
        color.a = clamp(color.a, 0.0, 1.0);
        color.a *= uAlphaMulti;
        color += (10.0 / 255.0) * gradientNoise(fragCoord.xy) - (5.0 / 255.0);
        return vec4(color.rgb * color.a, color.a);
    }
"""

@Composable
fun AuroraBackground(
    modifier: Modifier = Modifier,
    static: Boolean = false,
    cardStyle: Boolean = false,
    baseColor: Color? = null,
) {
    val surface = MiuixTheme.colorScheme.surface
    val darkTarget = if (isAppDarkTheme()) 1f else 0f
    val mix by animateFloatAsState(
        targetValue = darkTarget,
        animationSpec = tween(420, easing = FastOutSlowInEasing),
        label = "auroraDarkMix",
    )

    val colorStage = remember { Animatable(0f) }
    LaunchedEffect(static) {
        if (static) return@LaunchedEffect
        var target = floor(colorStage.value) + 1f
        while (isActive) {
            val period = AuroraPresets.Light.colorInterpPeriod +
                (AuroraPresets.Dark.colorInterpPeriod - AuroraPresets.Light.colorInterpPeriod) * mix
            delay((period * 500).toLong())
            colorStage.animateTo(target, spring(dampingRatio = 0.9f, stiffness = 35f))
            target += 1f
        }
    }

    val clock = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(static) {
        if (static) return@LaunchedEffect
        val origin = withFrameNanos { it }
        var last = origin
        val minDelta = 1_000_000_000L / 60L
        while (isActive) {
            val now = withFrameNanos { it }
            if (now - last < minDelta) continue
            last = now
            clock.floatValue = (now - origin) / 1_000_000_000f
        }
    }

    val shader = remember { RuntimeShader(AURORA_FRAG) }
    val brush = remember(shader) { shader.asBrush() }
    val colors = remember { FloatArray(16) }
    val pointsAnim = remember { FloatArray(8) }
    val bound = remember { FloatArray(4) }
    val resolution = remember { FloatArray(2) }

    Canvas(modifier = modifier) {
        drawRect(baseColor ?: surface)
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas

        blendPalette(
            AuroraPresets.Light,
            if (cardStyle) AuroraPresets.DarkCard else AuroraPresets.Dark,
            colorStage.value,
            mix,
            colors,
        )
        val time = clock.floatValue
        val points = AuroraPresets.Light.points
        val offset = AuroraPresets.Light.pointOffset +
            (AuroraPresets.Dark.pointOffset - AuroraPresets.Light.pointOffset) * mix
        for (i in 0 until 4) {
            val srcX = points[i * 3]
            val srcY = points[i * 3 + 1]
            val animX = srcX + sin(time + srcY) * offset
            val animY = srcY + cos(time + animX) * offset
            pointsAnim[i * 2] = animX
            pointsAnim[i * 2 + 1] = animY
        }

        val heightRatio = 0.8f
        if (w <= h) {
            bound[0] = 0f
            bound[1] = 1f - heightRatio
            bound[2] = 1f
            bound[3] = heightRatio
        } else {
            val aspect = w / h
            val centerY = 1f - heightRatio / 2f
            bound[0] = 0f
            bound[1] = centerY - aspect / 2f
            bound[2] = 1f
            bound[3] = aspect
        }
        resolution[0] = w
        resolution[1] = h

        shader.setFloatUniform("uResolution", resolution)
        shader.setFloatUniform("uBound", bound)
        shader.setFloatUniform("uColors", colors)
        shader.setFloatUniform("uPoints", points)
        shader.setFloatUniform("uPointsAnim", pointsAnim)
        shader.setFloatUniform("uAnimTime", time)
        shader.setFloatUniform("uTranslateY", 0f)
        shader.setFloatUniform("uNoiseScale", 1.5f)
        shader.setFloatUniform("uPointRadiusMulti", 1f)
        shader.setFloatUniform("uAlphaMulti", 1f)
        shader.setFloatUniform("uLightOffset", 0.1f * (1f - mix))
        shader.setFloatUniform("uSaturateOffset", 0.2f + (0.17f - 0.2f) * mix)
        drawRect(brush)
    }
}

private class AuroraPreset(
    val points: FloatArray,
    val colors1: FloatArray,
    val colors2: FloatArray,
    val colors3: FloatArray,
    val colorInterpPeriod: Float,
    val pointOffset: Float,
)

private object AuroraPresets {
    val Light = AuroraPreset(
        points = floatArrayOf(0.8f, 0.2f, 1.0f, 0.8f, 0.9f, 1.0f, 0.2f, 0.9f, 1.0f, 0.2f, 0.2f, 1.0f),
        colors1 = floatArrayOf(
            1.0f, 0.9f, 0.94f, 1.0f, 1.0f, 0.84f, 0.89f, 1.0f, 0.97f, 0.73f, 0.82f, 1.0f, 0.64f, 0.65f, 0.98f, 1.0f,
        ),
        colors2 = floatArrayOf(
            0.58f, 0.74f, 1.0f, 1.0f, 1.0f, 0.9f, 0.93f, 1.0f, 0.74f, 0.76f, 1.0f, 1.0f, 0.97f, 0.77f, 0.84f, 1.0f,
        ),
        colors3 = floatArrayOf(
            0.98f, 0.86f, 0.9f, 1.0f, 0.6f, 0.73f, 0.98f, 1.0f, 0.92f, 0.93f, 1.0f, 1.0f, 0.56f, 0.69f, 1.0f, 1.0f,
        ),
        colorInterpPeriod = 5.0f,
        pointOffset = 0.2f,
    )

    val Dark = AuroraPreset(
        points = floatArrayOf(0.8f, 0.2f, 1.0f, 0.8f, 0.9f, 1.0f, 0.2f, 0.9f, 1.0f, 0.2f, 0.2f, 1.0f),
        colors1 = floatArrayOf(
            0.2f, 0.06f, 0.88f, 0.4f, 0.3f, 0.14f, 0.55f, 0.5f, 0.0f, 0.64f, 0.96f, 0.5f, 0.11f, 0.16f, 0.83f, 0.4f,
        ),
        colors2 = floatArrayOf(
            0.07f, 0.15f, 0.79f, 0.5f, 0.62f, 0.21f, 0.67f, 0.5f, 0.06f, 0.25f, 0.84f, 0.5f, 0.0f, 0.2f, 0.78f, 0.5f,
        ),
        colors3 = floatArrayOf(
            0.58f, 0.3f, 0.74f, 0.4f, 0.27f, 0.18f, 0.6f, 0.5f, 0.66f, 0.26f, 0.62f, 0.5f, 0.12f, 0.16f, 0.7f, 0.6f,
        ),
        colorInterpPeriod = 8.0f,
        pointOffset = 0.4f,
    )

    val DarkCard = AuroraPreset(
        points = floatArrayOf(0.8f, 0.2f, 1.0f, 0.8f, 0.9f, 1.0f, 0.2f, 0.9f, 1.0f, 0.2f, 0.2f, 1.0f),
        colors1 = floatArrayOf(
            0.68f, 0.42f, 0.82f, 0.48f, 0.52f, 0.30f, 0.74f, 0.52f, 0.40f, 0.24f, 0.62f, 0.46f, 0.60f, 0.36f, 0.78f, 0.5f,
        ),
        colors2 = floatArrayOf(
            0.62f, 0.36f, 0.80f, 0.5f, 0.48f, 0.26f, 0.70f, 0.5f, 0.58f, 0.32f, 0.76f, 0.5f, 0.42f, 0.24f, 0.64f, 0.5f,
        ),
        colors3 = floatArrayOf(
            0.72f, 0.44f, 0.84f, 0.46f, 0.54f, 0.30f, 0.76f, 0.5f, 0.46f, 0.26f, 0.68f, 0.48f, 0.64f, 0.38f, 0.80f, 0.5f,
        ),
        colorInterpPeriod = 8.0f,
        pointOffset = 0.4f,
    )
}

private fun paletteOf(preset: AuroraPreset, index: Int): FloatArray = when (index.mod(4)) {
    1 -> preset.colors1
    3 -> preset.colors3
    else -> preset.colors2
}

private fun blendPalette(
    light: AuroraPreset,
    dark: AuroraPreset,
    stage: Float,
    mix: Float,
    out: FloatArray,
) {
    val base = floor(stage).toInt()
    val fraction = stage - base
    val lightStart = paletteOf(light, base)
    val lightEnd = paletteOf(light, base + 1)
    val darkStart = paletteOf(dark, base)
    val darkEnd = paletteOf(dark, base + 1)
    for (i in 0 until 16) {
        val l = lightStart[i] + (lightEnd[i] - lightStart[i]) * fraction
        val d = darkStart[i] + (darkEnd[i] - darkStart[i]) * fraction
        out[i] = l + (d - l) * mix
    }
}
