package com.demonlab.lune.ui.player

import android.content.Context
import android.content.ContextWrapper
import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.RuntimeShader
import android.graphics.drawable.BitmapDrawable
import android.media.AudioManager
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.core.graphics.ColorUtils
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import coil.imageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import com.demonlab.lune.tools.ImageAnalyzer
import com.demonlab.lune.tools.SettingsManager
import com.demonlab.lune.tools.Song
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

object PlayerShaderStyle {
    const val CLASSIC = 0
    const val MESH_FLUID = 1
    const val FROSTED_GRAIN = 2
    const val REACTIVE_AURORA = 3
}

data class CoverPalette(
    val primary: Color,
    val secondary: Color,
    val tertiary: Color,
    val accent: Color,
    val focalPoint: Offset = Offset(0.5f, 0.5f)
)

fun extractPaletteFromBitmap(bitmap: Bitmap, isDarkTheme: Boolean): CoverPalette {
    val scaled = if (bitmap.width > 32 || bitmap.height > 32) {
        Bitmap.createScaledBitmap(bitmap, 32, 32, false)
    } else {
        bitmap
    }

    val focalPoint = runCatching { ImageAnalyzer.findFocalPoint(scaled) }
        .getOrDefault(Offset(0.5f, 0.5f))

    val w = scaled.width
    val h = scaled.height
    val hsl = FloatArray(3)

    fun sampleZone(startX: Int, endX: Int, startY: Int, endY: Int): Color? {
        var bestColor: Color? = null
        var maxScore = -1f
        var sumR = 0L
        var sumG = 0L
        var sumB = 0L
        var count = 0

        for (y in startY until endY) {
            for (x in startX until endX) {
                val pixel = scaled.getPixel(x, y)
                val alpha = (pixel ushr 24) and 0xFF
                if (alpha < 128) continue

                val r = (pixel ushr 16) and 0xFF
                val g = (pixel ushr 8) and 0xFF
                val b = pixel and 0xFF
                sumR += r
                sumG += g
                sumB += b
                count++

                ColorUtils.RGBToHSL(r, g, b, hsl)
                val saturation = hsl[1]
                val lightness = hsl[2]

                val score = saturation * (1f - kotlin.math.abs(lightness - 0.5f) * 1.5f).coerceAtLeast(0.05f)
                if (score > maxScore && saturation > 0.10f && lightness in 0.08f..0.92f) {
                    maxScore = score
                    bestColor = Color(r, g, b)
                }
            }
        }

        return bestColor ?: if (count > 0) {
            Color((sumR / count).toInt(), (sumG / count).toInt(), (sumB / count).toInt())
        } else null
    }

    val cTopLeft = sampleZone(0, w / 2, 0, h / 2)
    val cTopRight = sampleZone(w / 2, w, 0, h / 2)
    val cBottomLeft = sampleZone(0, w / 2, h / 2, h)
    val cBottomRight = sampleZone(w / 2, w, h / 2, h)
    val cCenter = sampleZone(w / 4, 3 * w / 4, h / 4, 3 * h / 4)

    val fallbackBase = cCenter ?: Color(0xFF6750A4)
    val raw1 = cTopLeft ?: fallbackBase
    val raw2 = cTopRight ?: cCenter ?: fallbackBase
    val raw3 = cBottomLeft ?: cCenter ?: fallbackBase
    val raw4 = cBottomRight ?: fallbackBase

    fun adjust(color: Color): Color {
        val tempHsl = FloatArray(3)
        ColorUtils.RGBToHSL(
            (color.red * 255).toInt(),
            (color.green * 255).toInt(),
            (color.blue * 255).toInt(),
            tempHsl
        )
        if (isDarkTheme) {
            tempHsl[1] = tempHsl[1].coerceIn(0.40f, 0.90f)
            tempHsl[2] = tempHsl[2].coerceIn(0.28f, 0.52f)
        } else {
            tempHsl[1] = tempHsl[1].coerceIn(0.25f, 0.65f)
            tempHsl[2] = tempHsl[2].coerceIn(0.68f, 0.88f)
        }
        return Color(ColorUtils.HSLToColor(tempHsl))
    }

    val adj1 = adjust(raw1)
    val adj2 = adjust(raw2)
    val adj3 = adjust(raw3)
    val adj4 = adjust(raw4)

    val hsl0 = FloatArray(3)
    val hsl1 = FloatArray(3)
    ColorUtils.colorToHSL(adj1.toArgb(), hsl0)
    ColorUtils.colorToHSL(adj2.toArgb(), hsl1)
    val hueDiff = kotlin.math.abs(hsl0[0] - hsl1[0])

    if (hueDiff < 25f || hsl0[1] < 0.15f) {
        val baseHue = if (hsl0[1] < 0.15f) (if (isDarkTheme) 220f else 200f) else hsl0[0]
        val sat = if (isDarkTheme) 0.55f else 0.40f
        val lit = if (isDarkTheme) 0.38f else 0.76f

        fun shift(hShift: Float, sMod: Float = 1f, lMod: Float = 1f): Color {
            val hue = (baseHue + hShift + 360f) % 360f
            return Color(
                ColorUtils.HSLToColor(
                    floatArrayOf(
                        hue,
                        (sat * sMod).coerceIn(0f, 1f),
                        (lit * lMod).coerceIn(0f, 1f)
                    )
                )
            )
        }

        return CoverPalette(
            primary = adj1,
            secondary = shift(35f),
            tertiary = shift(-35f),
            accent = shift(70f),
            focalPoint = focalPoint
        )
    }

    return CoverPalette(adj1, adj2, adj3, adj4, focalPoint)
}

@Composable
fun rememberCoverPalette(song: Song?, isDarkTheme: Boolean): CoverPalette {
    val context = LocalContext.current
    val primaryScheme = MaterialTheme.colorScheme.primary
    val secondaryScheme = MaterialTheme.colorScheme.secondary
    val tertiaryScheme = MaterialTheme.colorScheme.tertiary
    val containerScheme = MaterialTheme.colorScheme.primaryContainer

    var palette by remember(song?.id, isDarkTheme) {
        mutableStateOf(
            CoverPalette(
                primary = primaryScheme,
                secondary = secondaryScheme,
                tertiary = tertiaryScheme,
                accent = containerScheme
            )
        )
    }

    LaunchedEffect(song?.id, song?.coverUrl, isDarkTheme) {
        if (song == null) return@LaunchedEffect
        withContext(Dispatchers.IO) {
            try {
                val model = song.coverUrl ?: song.albumArtUri ?: song.uri
                val request = ImageRequest.Builder(context)
                    .data(model)
                    .size(64, 64)
                    .allowHardware(false)
                    .build()
                val result = (context.imageLoader.execute(request) as? SuccessResult)?.drawable
                if (result != null) {
                    val bitmap = when (result) {
                        is BitmapDrawable -> result.bitmap
                        else -> {
                            val bmp = Bitmap.createBitmap(
                                result.intrinsicWidth.coerceAtLeast(1),
                                result.intrinsicHeight.coerceAtLeast(1),
                                Bitmap.Config.ARGB_8888
                            )
                            val canvas = AndroidCanvas(bmp)
                            result.setBounds(0, 0, canvas.width, canvas.height)
                            result.draw(canvas)
                            bmp
                        }
                    }
                    palette = extractPaletteFromBitmap(bitmap, isDarkTheme)
                }
            } catch (_: Throwable) {
                // Keep fallback palette
            }
        }
    }

    return palette
}

@Composable
fun PlayerGradientBackground(
    colors: CoverPalette,
    modifier: Modifier = Modifier,
    hasBlurBackground: Boolean = false,
    isDarkTheme: Boolean = true,
    alpha: Float = 1f,
    shaderStyleOverride: Int? = null,
    filmGrainOverride: Float? = null,
    animationSpeedOverride: Float? = null,
    audioReactiveOverride: Boolean? = null,
    audioIntensity: Float = 0f
) {
    val context = LocalContext.current
    val settingsManager = remember(context) { SettingsManager.getInstance(context) }

    val activeStyle = shaderStyleOverride ?: settingsManager.playerShaderStyle
    val grainIntensity = (filmGrainOverride ?: settingsManager.shaderFilmGrainIntensity).coerceIn(0f, 1f)
    val speedScale = (animationSpeedOverride ?: settingsManager.shaderAnimationSpeed).coerceIn(0.35f, 1.8f)
    val audioReactive = audioReactiveOverride ?: settingsManager.shaderAudioReactive

    val c1 by animateColorAsState(targetValue = colors.primary, animationSpec = tween(1100, easing = LinearOutSlowInEasing), label = "c1")
    val c2 by animateColorAsState(targetValue = colors.secondary, animationSpec = tween(1100, easing = LinearOutSlowInEasing), label = "c2")
    val c3 by animateColorAsState(targetValue = colors.tertiary, animationSpec = tween(1100, easing = LinearOutSlowInEasing), label = "c3")
    val c4 by animateColorAsState(targetValue = colors.accent, animationSpec = tween(1100, easing = LinearOutSlowInEasing), label = "c4")

    val isResumed = rememberIsLifecycleResumed()

    if (activeStyle == PlayerShaderStyle.CLASSIC) {
        ClassicBlobGradientBackground(
            c1 = c1,
            c2 = c2,
            c3 = c3,
            c4 = c4,
            modifier = modifier,
            hasBlurBackground = hasBlurBackground,
            isDarkTheme = isDarkTheme,
            alpha = alpha,
            isResumed = isResumed
        )
    } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        AgslGenerativeBackground(
            style = activeStyle,
            c1 = c1,
            c2 = c2,
            c3 = c3,
            c4 = c4,
            focalPoint = colors.focalPoint,
            modifier = modifier,
            hasBlurBackground = hasBlurBackground,
            isDarkTheme = isDarkTheme,
            alpha = alpha,
            grainIntensity = grainIntensity,
            speedScale = speedScale,
            audioReactive = audioReactive,
            audioIntensity = audioIntensity,
            isResumed = isResumed
        )
    } else {
        LegacyGenerativeFallbackBackground(
            style = activeStyle,
            c1 = c1,
            c2 = c2,
            c3 = c3,
            c4 = c4,
            focalPoint = colors.focalPoint,
            modifier = modifier,
            hasBlurBackground = hasBlurBackground,
            isDarkTheme = isDarkTheme,
            alpha = alpha,
            speedScale = speedScale,
            audioReactive = audioReactive,
            audioIntensity = audioIntensity,
            isResumed = isResumed
        )
    }
}

// -----------------------------------------------------------------------------
// LIFECYCLE & RELOJ 30 FPS (SE PAUSA AL BLOQUEAR PANTALLA / BACKGROUND)
// -----------------------------------------------------------------------------
private tailrec fun Context.findLifecycleOwner(): LifecycleOwner? = when (this) {
    is LifecycleOwner -> this
    is ContextWrapper -> baseContext.findLifecycleOwner()
    else -> null
}

@Composable
private fun rememberIsLifecycleResumed(): Boolean {
    val context = LocalContext.current
    val lifecycleOwner = remember(context) { context.findLifecycleOwner() }
    var isResumed by remember(lifecycleOwner) {
        mutableStateOf(
            lifecycleOwner?.lifecycle?.currentState?.isAtLeast(Lifecycle.State.RESUMED) ?: true
        )
    }

    DisposableEffect(lifecycleOwner) {
        val owner = lifecycleOwner ?: return@DisposableEffect onDispose {}
        val observer = LifecycleEventObserver { _, _ ->
            isResumed = owner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
        }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }

    return isResumed
}

@Composable
private fun rememberCapped30FpsClockAndEnergy(
    isResumed: Boolean,
    speedScale: Float,
    audioReactive: Boolean,
    externalAudioIntensity: Float
): Pair<Float, Float> {
    val context = LocalContext.current
    val audioManager = remember(context) {
        context.applicationContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    }

    var timeSeconds by remember { mutableFloatStateOf(0f) }
    var smoothEnergy by remember { mutableFloatStateOf(0.2f) }

    val latestSpeed by rememberUpdatedState(speedScale)
    val latestReactive by rememberUpdatedState(audioReactive)
    val latestExternalAudio by rememberUpdatedState(externalAudioIntensity)

    LaunchedEffect(isResumed) {
        if (!isResumed) return@LaunchedEffect
        var lastFrameNanos = 0L
        var lastAudioPollNanos = 0L
        var musicActive = runCatching { audioManager?.isMusicActive == true }.getOrDefault(false)
        val minFrameDeltaNanos = 33_333_333L // Límite estricto ~30 FPS

        while (isActive) {
            withFrameNanos { frameNanos ->
                if (lastFrameNanos == 0L) {
                    lastFrameNanos = frameNanos
                    return@withFrameNanos
                }
                val delta = frameNanos - lastFrameNanos
                if (delta >= minFrameDeltaNanos) {
                    val dt = (delta / 1_000_000_000f).coerceAtMost(0.1f)
                    if (frameNanos - lastAudioPollNanos >= 250_000_000L) {
                        lastAudioPollNanos = frameNanos
                        musicActive = runCatching { audioManager?.isMusicActive == true }.getOrDefault(false)
                    }

                    val targetEnergy = if (!latestReactive) {
                        0.15f
                    } else if (latestExternalAudio > 0.01f) {
                        latestExternalAudio.coerceIn(0f, 1f)
                    } else if (musicActive) {
                        // Modulación orgánica suave sincronizada mientras el audio está activo
                        val pulse = 0.50f +
                            0.26f * sin(timeSeconds * 2.3f) +
                            0.16f * cos(timeSeconds * 4.1f)
                        pulse.coerceIn(0.22f, 0.95f)
                    } else {
                        0.08f
                    }

                    smoothEnergy += (targetEnergy - smoothEnergy) * (dt * 4.5f).coerceIn(0.05f, 1f)
                    val reactiveBoost = if (latestReactive) 1f + smoothEnergy * 0.45f else 1f
                    timeSeconds = (timeSeconds + dt * latestSpeed * reactiveBoost) % 3600f
                    lastFrameNanos = frameNanos
                }
            }
        }
    }

    return timeSeconds to smoothEnergy
}

// -----------------------------------------------------------------------------
// RENDERER AGSL (ANDROID 13+ / API 33+)
// -----------------------------------------------------------------------------
@RequiresApi(Build.VERSION_CODES.TIRAMISU)
@Composable
private fun AgslGenerativeBackground(
    style: Int,
    c1: Color,
    c2: Color,
    c3: Color,
    c4: Color,
    focalPoint: Offset,
    modifier: Modifier,
    hasBlurBackground: Boolean,
    isDarkTheme: Boolean,
    alpha: Float,
    grainIntensity: Float,
    speedScale: Float,
    audioReactive: Boolean,
    audioIntensity: Float,
    isResumed: Boolean
) {
    val surfaceColor = MaterialTheme.colorScheme.surface
    val (timeSeconds, smoothEnergy) = rememberCapped30FpsClockAndEnergy(
        isResumed = isResumed,
        speedScale = speedScale,
        audioReactive = audioReactive && style == PlayerShaderStyle.REACTIVE_AURORA,
        externalAudioIntensity = audioIntensity
    )

    val shaderSource = when (style) {
        PlayerShaderStyle.FROSTED_GRAIN -> AGSL_FROSTED_GRAIN
        PlayerShaderStyle.REACTIVE_AURORA -> AGSL_REACTIVE_AURORA
        else -> AGSL_MESH_GRADIENT
    }

    val runtimeShader = remember(shaderSource) {
        runCatching { RuntimeShader(shaderSource) }.getOrNull()
    }

    if (runtimeShader == null) {
        LegacyGenerativeFallbackBackground(
            style = style,
            c1 = c1,
            c2 = c2,
            c3 = c3,
            c4 = c4,
            focalPoint = focalPoint,
            modifier = modifier,
            hasBlurBackground = hasBlurBackground,
            isDarkTheme = isDarkTheme,
            alpha = alpha,
            speedScale = speedScale,
            audioReactive = audioReactive,
            audioIntensity = audioIntensity,
            isResumed = isResumed
        )
        return
    }

    val effectiveAlpha = (when {
        hasBlurBackground && isDarkTheme -> 0.58f
        hasBlurBackground && !isDarkTheme -> 0.46f
        isDarkTheme -> 0.88f
        else -> 0.80f
    } * alpha).coerceIn(0f, 1f)

    Canvas(modifier = modifier.fillMaxSize()) {
        if (size.width <= 1f || size.height <= 1f) return@Canvas

        runtimeShader.setFloatUniform("iResolution", size.width, size.height)
        runtimeShader.setFloatUniform("iTime", timeSeconds)
        runtimeShader.setFloatUniform("uColor1", c1.red, c1.green, c1.blue, 1f)
        runtimeShader.setFloatUniform("uColor2", c2.red, c2.green, c2.blue, 1f)
        runtimeShader.setFloatUniform("uColor3", c3.red, c3.green, c3.blue, 1f)
        runtimeShader.setFloatUniform("uColor4", c4.red, c4.green, c4.blue, 1f)
        runtimeShader.setFloatUniform("uFocal", focalPoint.x, focalPoint.y)
        runtimeShader.setFloatUniform("uAlpha", effectiveAlpha)
        runtimeShader.setFloatUniform("uGrain", grainIntensity)
        runtimeShader.setFloatUniform("uIsDark", if (isDarkTheme) 1f else 0f)
        if (style == PlayerShaderStyle.REACTIVE_AURORA) {
            runtimeShader.setFloatUniform("uAudio", smoothEnergy)
        }

        drawRect(brush = ShaderBrush(runtimeShader))

        drawLegibilityScrim(
            hasBlurBackground = hasBlurBackground,
            isDarkTheme = isDarkTheme,
            surfaceColor = surfaceColor,
            alpha = alpha
        )
    }
}

// -----------------------------------------------------------------------------
// FALLBACK COMPATIBLE PARA ANDROID < 13 (RESPETA LOS 3 ESTILOS Y 30 FPS)
// -----------------------------------------------------------------------------
@Composable
private fun LegacyGenerativeFallbackBackground(
    style: Int,
    c1: Color,
    c2: Color,
    c3: Color,
    c4: Color,
    focalPoint: Offset,
    modifier: Modifier,
    hasBlurBackground: Boolean,
    isDarkTheme: Boolean,
    alpha: Float,
    speedScale: Float,
    audioReactive: Boolean,
    audioIntensity: Float,
    isResumed: Boolean
) {
    val surfaceColor = MaterialTheme.colorScheme.surface
    val (t, energy) = rememberCapped30FpsClockAndEnergy(
        isResumed = isResumed,
        speedScale = speedScale,
        audioReactive = audioReactive && style == PlayerShaderStyle.REACTIVE_AURORA,
        externalAudioIntensity = audioIntensity
    )

    val baseAlpha = (when {
        isDarkTheme && !hasBlurBackground -> 0.62f
        isDarkTheme && hasBlurBackground -> 0.48f
        !isDarkTheme && !hasBlurBackground -> 0.50f
        else -> 0.38f
    } * alpha).coerceIn(0f, 1f)

    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val maxDim = maxOf(w, h)

        when (style) {
            PlayerShaderStyle.REACTIVE_AURORA -> {
                val boost = (0.85f + energy * 0.45f).coerceAtMost(1.3f)
                val bandY1 = h * (0.26f + 0.08f * sin(t * 0.9f))
                val bandY2 = h * (0.52f + 0.09f * cos(t * 0.7f))
                val bandY3 = h * (0.74f + 0.07f * sin(t * 0.6f + 1.2f))

                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(c1.copy(alpha = (baseAlpha * 0.95f * boost).coerceAtMost(1f)), Color.Transparent),
                        center = Offset(w * (0.35f + 0.25f * sin(t * 0.5f)), bandY1),
                        radius = maxDim * 0.85f
                    ),
                    center = Offset(w * (0.35f + 0.25f * sin(t * 0.5f)), bandY1),
                    radius = maxDim * 0.85f
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(c2.copy(alpha = (baseAlpha * 0.90f * boost).coerceAtMost(1f)), Color.Transparent),
                        center = Offset(w * (0.68f + 0.22f * cos(t * 0.6f)), bandY2),
                        radius = maxDim * 0.80f
                    ),
                    center = Offset(w * (0.68f + 0.22f * cos(t * 0.6f)), bandY2),
                    radius = maxDim * 0.80f
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(c4.copy(alpha = (baseAlpha * 0.75f * boost).coerceAtMost(1f)), Color.Transparent),
                        center = Offset(w * focalPoint.x, bandY3),
                        radius = maxDim * 0.75f
                    ),
                    center = Offset(w * focalPoint.x, bandY3),
                    radius = maxDim * 0.75f
                )
            }
            PlayerShaderStyle.FROSTED_GRAIN -> {
                drawRect(
                    brush = Brush.linearGradient(
                        colors = listOf(
                            c1.copy(alpha = baseAlpha * 0.85f),
                            c2.copy(alpha = baseAlpha * 0.75f),
                            c3.copy(alpha = baseAlpha * 0.85f)
                        ),
                        start = Offset(w * (0.1f + 0.1f * sin(t * 0.4f)), 0f),
                        end = Offset(w * (0.9f - 0.1f * cos(t * 0.4f)), h)
                    )
                )
                val veil = if (isDarkTheme) Color.White.copy(alpha = 0.05f * alpha) else Color.White.copy(alpha = 0.14f * alpha)
                drawRect(color = veil)
            }
            else -> {
                val p1 = Offset(w * (0.24f + 0.16f * sin(t * 0.55f)), h * (0.22f + 0.14f * cos(t * 0.45f)))
                val p2 = Offset(w * (0.78f + 0.14f * cos(t * 0.50f)), h * (0.28f + 0.14f * sin(t * 0.60f)))
                val p3 = Offset(w * (0.26f + 0.15f * cos(t * 0.42f)), h * (0.76f + 0.12f * sin(t * 0.52f)))
                val p4 = Offset(w * (focalPoint.x + 0.10f * sin(t * 0.48f)), h * (focalPoint.y + 0.10f * cos(t * 0.38f)))

                drawCircle(Brush.radialGradient(listOf(c1.copy(alpha = baseAlpha), Color.Transparent), p1, maxDim * 0.85f), maxDim * 0.85f, p1)
                drawCircle(Brush.radialGradient(listOf(c2.copy(alpha = baseAlpha * 0.9f), Color.Transparent), p2, maxDim * 0.82f), maxDim * 0.82f, p2)
                drawCircle(Brush.radialGradient(listOf(c3.copy(alpha = baseAlpha * 0.9f), Color.Transparent), p3, maxDim * 0.82f), maxDim * 0.82f, p3)
                drawCircle(Brush.radialGradient(listOf(c4.copy(alpha = baseAlpha * 0.8f), Color.Transparent), p4, maxDim * 0.72f), maxDim * 0.72f, p4)
            }
        }

        drawLegibilityScrim(
            hasBlurBackground = hasBlurBackground,
            isDarkTheme = isDarkTheme,
            surfaceColor = surfaceColor,
            alpha = alpha
        )
    }
}

// -----------------------------------------------------------------------------
// MODO CLÁSICO ORIGINAL (CON PAUSA POR LIFECYCLE)
// -----------------------------------------------------------------------------
@Composable
private fun ClassicBlobGradientBackground(
    c1: Color,
    c2: Color,
    c3: Color,
    c4: Color,
    modifier: Modifier,
    hasBlurBackground: Boolean,
    isDarkTheme: Boolean,
    alpha: Float,
    isResumed: Boolean
) {
    val posX1 = remember { Animatable(0.20f) }
    val posY1 = remember { Animatable(0.20f) }
    val scale1 = remember { Animatable(0.85f) }

    val posX2 = remember { Animatable(0.80f) }
    val posY2 = remember { Animatable(0.30f) }
    val scale2 = remember { Animatable(0.80f) }

    val posX3 = remember { Animatable(0.22f) }
    val posY3 = remember { Animatable(0.72f) }
    val scale3 = remember { Animatable(0.85f) }

    val posX4 = remember { Animatable(0.82f) }
    val posY4 = remember { Animatable(0.80f) }
    val scale4 = remember { Animatable(0.80f) }

    val posX5 = remember { Animatable(0.50f) }
    val posY5 = remember { Animatable(0.50f) }
    val scale5 = remember { Animatable(0.65f) }

    LaunchedEffect(isResumed) {
        if (!isResumed) return@LaunchedEffect
        val smoothEasing = CubicBezierEasing(0.42f, 0.0f, 0.58f, 1.0f)

        fun animateWander(
            animatable: Animatable<Float, AnimationVector1D>,
            min: Float,
            max: Float,
            minDur: Int,
            maxDur: Int
        ) = launch {
            while (isActive) {
                val target = Random.nextFloat() * (max - min) + min
                val duration = Random.nextInt(minDur, maxDur)
                animatable.animateTo(
                    targetValue = target,
                    animationSpec = tween(durationMillis = duration, easing = smoothEasing)
                )
            }
        }

        animateWander(posX1, 0.06f, 0.38f, 8000, 15000)
        animateWander(posY1, 0.06f, 0.38f, 10000, 18000)
        animateWander(scale1, 0.75f, 0.95f, 9000, 16000)

        animateWander(posX2, 0.62f, 0.94f, 9000, 17000)
        animateWander(posY2, 0.12f, 0.44f, 8500, 16000)
        animateWander(scale2, 0.70f, 0.92f, 10000, 18000)

        animateWander(posX3, 0.08f, 0.40f, 8500, 16500)
        animateWander(posY3, 0.58f, 0.88f, 9500, 17500)
        animateWander(scale3, 0.75f, 0.95f, 9000, 15500)

        animateWander(posX4, 0.60f, 0.94f, 10000, 18000)
        animateWander(posY4, 0.60f, 0.92f, 9000, 16000)
        animateWander(scale4, 0.70f, 0.92f, 8500, 16500)

        animateWander(posX5, 0.35f, 0.65f, 11000, 19000)
        animateWander(posY5, 0.35f, 0.65f, 10500, 18500)
        animateWander(scale5, 0.55f, 0.75f, 9500, 17000)
    }

    val surfaceColor = MaterialTheme.colorScheme.surface
    val baseAlpha = (when {
        isDarkTheme && !hasBlurBackground -> 0.55f
        isDarkTheme && hasBlurBackground -> 0.45f
        !isDarkTheme && !hasBlurBackground -> 0.45f
        else -> 0.35f
    } * alpha).coerceIn(0f, 1f)

    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val maxDim = maxOf(w, h)

        val center1 = Offset(w * posX1.value, h * posY1.value)
        val r1 = maxDim * scale1.value
        drawCircle(Brush.radialGradient(listOf(c1.copy(alpha = baseAlpha), Color.Transparent), center1, r1), r1, center1)

        val center2 = Offset(w * posX2.value, h * posY2.value)
        val r2 = maxDim * scale2.value
        drawCircle(Brush.radialGradient(listOf(c2.copy(alpha = baseAlpha * 0.90f), Color.Transparent), center2, r2), r2, center2)

        val center3 = Offset(w * posX3.value, h * posY3.value)
        val r3 = maxDim * scale3.value
        drawCircle(Brush.radialGradient(listOf(c3.copy(alpha = baseAlpha * 0.95f), Color.Transparent), center3, r3), r3, center3)

        val center4 = Offset(w * posX4.value, h * posY4.value)
        val r4 = maxDim * scale4.value
        drawCircle(Brush.radialGradient(listOf(c4.copy(alpha = baseAlpha * 0.85f), Color.Transparent), center4, r4), r4, center4)

        val center5 = Offset(w * posX5.value, h * posY5.value)
        val r5 = maxDim * scale5.value
        drawCircle(Brush.radialGradient(listOf(c1.copy(alpha = baseAlpha * 0.40f), Color.Transparent), center5, r5), r5, center5)

        drawLegibilityScrim(
            hasBlurBackground = hasBlurBackground,
            isDarkTheme = isDarkTheme,
            surfaceColor = surfaceColor,
            alpha = alpha
        )
    }
}

private fun DrawScope.drawLegibilityScrim(
    hasBlurBackground: Boolean,
    isDarkTheme: Boolean,
    surfaceColor: Color,
    alpha: Float
) {
    if (!hasBlurBackground) {
        if (isDarkTheme) {
            drawRect(
                brush = Brush.verticalGradient(
                    0.00f to Color.Transparent,
                    0.55f to Color.Transparent,
                    0.80f to surfaceColor.copy(alpha = 0.40f * alpha),
                    1.00f to surfaceColor.copy(alpha = 0.70f * alpha)
                )
            )
        } else {
            drawRect(
                brush = Brush.verticalGradient(
                    0.00f to surfaceColor.copy(alpha = 0.20f * alpha),
                    0.45f to surfaceColor.copy(alpha = 0.12f * alpha),
                    0.65f to surfaceColor.copy(alpha = 0.20f * alpha),
                    0.80f to surfaceColor.copy(alpha = 0.40f * alpha),
                    1.00f to surfaceColor.copy(alpha = 0.70f * alpha)
                )
            )
        }
    }
}

// -----------------------------------------------------------------------------
// SHADERS AGSL (ANDROID 13+ / SKSL)
// -----------------------------------------------------------------------------
private const val AGSL_MESH_GRADIENT = """
uniform float2 iResolution;
uniform float iTime;
uniform float4 uColor1;
uniform float4 uColor2;
uniform float4 uColor3;
uniform float4 uColor4;
uniform float2 uFocal;
uniform float uAlpha;
uniform float uGrain;
uniform float uIsDark;

float hash12(float2 p) {
    float3 p3 = fract(p.xyx * 0.1031);
    p3 += dot(p3, p3.yzx + 33.33);
    return fract((p3.x + p3.y) * p3.z);
}

half4 main(float2 fragCoord) {
    float2 res = max(iResolution, float2(1.0, 1.0));
    float2 uv = fragCoord / res;
    float t = iTime * 0.24;

    float2 centered = uv - uFocal;
    float2 warp = float2(
        sin(uv.y * 3.2 + t * 1.1 + centered.x * 2.0) * 0.11 + cos(uv.x * 2.4 - t * 0.8) * 0.07,
        cos(uv.x * 3.0 - t * 0.95 + centered.y * 2.0) * 0.11 + sin(uv.y * 2.6 + t * 0.7) * 0.07
    );
    float2 p = uv + warp;

    float2 n1 = float2(0.22 + 0.16 * sin(t * 0.85), 0.20 + 0.14 * cos(t * 0.70));
    float2 n2 = float2(0.78 + 0.14 * cos(t * 0.75), 0.26 + 0.16 * sin(t * 0.90));
    float2 n3 = float2(0.24 + 0.16 * cos(t * 0.65), 0.76 + 0.14 * sin(t * 0.80));
    float2 n4 = mix(float2(0.78 + 0.15 * sin(t * 0.95), 0.78 + 0.15 * cos(t * 0.60)), uFocal, 0.28);

    float w1 = exp(-3.2 * dot(p - n1, p - n1));
    float w2 = exp(-3.2 * dot(p - n2, p - n2));
    float w3 = exp(-3.2 * dot(p - n3, p - n3));
    float w4 = exp(-3.0 * dot(p - n4, p - n4));

    float totalW = w1 + w2 + w3 + w4 + 0.0001;
    float3 col = (uColor1.rgb * w1 + uColor2.rgb * w2 + uColor3.rgb * w3 + uColor4.rgb * w4) / totalW;

    float sheen = 0.92 + 0.12 * sin((p.x + p.y) * 4.2 + t);
    col *= sheen;

    float noise = (hash12(fragCoord + fract(iTime * 0.5) * 37.0) - 0.5) * (0.045 * uGrain + 0.008);
    col = clamp(col + float3(noise), 0.0, 1.0);

    float a = clamp(uAlpha, 0.0, 1.0);
    return half4(half3(col * a), half(a));
}
"""

private const val AGSL_FROSTED_GRAIN = """
uniform float2 iResolution;
uniform float iTime;
uniform float4 uColor1;
uniform float4 uColor2;
uniform float4 uColor3;
uniform float4 uColor4;
uniform float2 uFocal;
uniform float uAlpha;
uniform float uGrain;
uniform float uIsDark;

float hash12(float2 p) {
    float3 p3 = fract(p.xyx * 0.1031);
    p3 += dot(p3, p3.yzx + 33.33);
    return fract((p3.x + p3.y) * p3.z);
}

float valueNoise(float2 p) {
    float2 i = floor(p);
    float2 f = fract(p);
    float2 u = f * f * (3.0 - 2.0 * f);
    float a = hash12(i);
    float b = hash12(i + float2(1.0, 0.0));
    float c = hash12(i + float2(0.0, 1.0));
    float d = hash12(i + float2(1.0, 1.0));
    return mix(mix(a, b, u.x), mix(c, d, u.x), u.y);
}

half4 main(float2 fragCoord) {
    float2 res = max(iResolution, float2(1.0, 1.0));
    float2 uv = fragCoord / res;
    float t = iTime * 0.15;

    float nA = valueNoise(uv * 7.5 + float2(t, -t * 0.6));
    float nB = valueNoise(uv * 14.0 - float2(t * 0.5, t * 0.8));
    float2 frostOffset = (float2(nA, nB) - 0.5) * 0.065;
    float2 p = uv + frostOffset;

    float d1 = exp(-2.4 * dot(p - float2(0.25, 0.22), p - float2(0.25, 0.22)));
    float d2 = exp(-2.4 * dot(p - float2(0.78, 0.30), p - float2(0.78, 0.30)));
    float d3 = exp(-2.4 * dot(p - float2(0.28, 0.78), p - float2(0.28, 0.78)));
    float d4 = exp(-2.2 * dot(p - uFocal, p - uFocal));

    float sumW = d1 + d2 + d3 + d4 + 0.0001;
    float3 col = (uColor1.rgb * d1 + uColor2.rgb * d2 + uColor3.rgb * d3 + uColor4.rgb * d4) / sumW;

    float diag = sin((uv.x * 1.4 + uv.y * 0.9) * 3.14159 + t * 1.2) * 0.5 + 0.5;
    float frostVeil = mix(0.06, 0.15, diag);
    float3 veilColor = mix(float3(1.0, 1.0, 1.0), float3(0.82, 0.86, 0.95), uIsDark);
    col = mix(col, veilColor, frostVeil * (1.0 - uIsDark * 0.45));

    float grainFine = hash12(fragCoord + floor(iTime * 10.0) * 0.17) - 0.5;
    float grainCoarse = valueNoise(fragCoord * 0.35) - 0.5;
    float grainMix = (grainFine * 0.75 + grainCoarse * 0.25) * (0.09 * uGrain + 0.015);
    col = clamp(col + float3(grainMix), 0.0, 1.0);

    float a = clamp(uAlpha, 0.0, 1.0);
    return half4(half3(col * a), half(a));
}
"""

private const val AGSL_REACTIVE_AURORA = """
uniform float2 iResolution;
uniform float iTime;
uniform float4 uColor1;
uniform float4 uColor2;
uniform float4 uColor3;
uniform float4 uColor4;
uniform float2 uFocal;
uniform float uAlpha;
uniform float uGrain;
uniform float uAudio;
uniform float uIsDark;

float hash12(float2 p) {
    float3 p3 = fract(p.xyx * 0.1031);
    p3 += dot(p3, p3.yzx + 33.33);
    return fract((p3.x + p3.y) * p3.z);
}

half4 main(float2 fragCoord) {
    float2 res = max(iResolution, float2(1.0, 1.0));
    float2 uv = fragCoord / res;
    float t = iTime * 0.34;
    float energy = clamp(uAudio, 0.0, 1.0);

    float3 darkBase = mix(uColor3.rgb * 0.28, uColor1.rgb * 0.22, uv.y);
    float3 lightBase = mix(uColor1.rgb * 0.90, uColor2.rgb * 0.95, uv.y);
    float3 col = mix(lightBase, darkBase, uIsDark);

    float wave1 = 0.28 + 0.10 * sin(uv.x * 3.8 + t * 1.1) + 0.05 * cos(uv.x * 7.2 - t * 0.7) * (1.0 + energy * 0.7);
    float d1 = (uv.y - wave1) * (5.2 - energy * 1.1);
    float band1 = exp(-(d1 * d1));
    float shimmer1 = 0.72 + 0.28 * sin(uv.x * 11.0 + t * 1.9);

    float wave2 = 0.50 + 0.12 * cos(uv.x * 3.1 - t * 0.9 + uFocal.x * 2.0) + 0.06 * sin(uv.x * 6.0 + t * 1.3);
    float d2 = (uv.y - wave2) * (4.6 - energy * 0.9);
    float band2 = exp(-(d2 * d2));
    float shimmer2 = 0.72 + 0.28 * cos(uv.x * 9.5 - t * 1.6);

    float wave3 = 0.72 + 0.09 * sin(uv.x * 4.5 + t * 0.8 + 1.4) - 0.05 * cos(uv.x * 8.0 + t * 1.1);
    float d3 = (uv.y - wave3) * 5.0;
    float band3 = exp(-(d3 * d3));

    float boost = 0.85 + energy * 0.55;
    col += uColor1.rgb * band1 * shimmer1 * 0.58 * boost;
    col += uColor2.rgb * band2 * shimmer2 * 0.56 * boost;
    col += uColor4.rgb * band3 * 0.45 * boost;

    float focalGlow = exp(-3.5 * dot(uv - uFocal, uv - uFocal)) * (0.14 + energy * 0.16);
    col += uColor4.rgb * focalGlow;

    float grain = (hash12(fragCoord + fract(iTime * 0.5) * 29.0) - 0.5) * (0.04 * uGrain + 0.008);
    col = clamp(col + float3(grain), 0.0, 1.0);

    float a = clamp(uAlpha, 0.0, 1.0);
    return half4(half3(col * a), half(a));
}
"""