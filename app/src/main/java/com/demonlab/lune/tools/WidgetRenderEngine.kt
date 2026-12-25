package com.demonlab.lune.tools

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorSpace
import android.graphics.HardwareRenderer
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.RenderNode
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.graphics.SweepGradient
import android.hardware.HardwareBuffer
import android.media.ImageReader
import android.os.Build
import android.util.LruCache
import androidx.annotation.ColorInt
import androidx.annotation.RequiresApi
import androidx.core.graphics.ColorUtils
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

object WidgetRenderEngine {

    private const val AGSL_LOOP_FRAME_COUNT = 12
    private const val AGSL_LOOP_INTERVAL_MS = 95 // ~10.5 FPS en ViewFlipper
    private const val AGSL_LOOP_WIDTH = 128
    private const val AGSL_LOOP_HEIGHT = 64
    private const val STATIC_BG_MAX_WIDTH = 440

    private val backgroundCache = LruCache<String, WidgetRenderedBackground>(6)
    private val artworkCache = LruCache<String, Bitmap>(12)
    private val paletteCache = LruCache<String, WidgetPalette>(20)

    fun clearCaches() {
        backgroundCache.evictAll()
        artworkCache.evictAll()
        paletteCache.evictAll()
    }

    // =========================================================================
    // 1. EXTRACCIÓN DE PALETA + CONTRASTE AUTOMÁTICO
    // =========================================================================

    fun extractPalette(
        mediaKey: String,
        artwork: Bitmap?,
        config: WidgetRenderConfig
    ): WidgetPalette {
        val cacheKey = "$mediaKey|${config.backgroundMode.key}|${config.solidBackgroundColor}|${config.isDarkTheme}|${config.glassOpacity}"
        paletteCache.get(cacheKey)?.let { return it }

        val extracted = if (artwork != null && !artwork.isRecycled) {
            sampleArtworkColors(artwork)
        } else {
            defaultExtractedColors(config.isDarkTheme)
        }

        val surfaceColor = when (config.backgroundMode) {
            WidgetBackgroundMode.SOLID -> config.solidBackgroundColor
            WidgetBackgroundMode.DYNAMIC_PALETTE -> extracted.dominant
            WidgetBackgroundMode.GLASS -> {
                val base = if (config.isDarkTheme) Color.rgb(18, 20, 26) else Color.rgb(245, 247, 252)
                ColorUtils.blendARGB(base, extracted.dominant, 0.25f)
            }
            WidgetBackgroundMode.BLURRED_ARTWORK,
            WidgetBackgroundMode.AGSL_SHADER -> ColorUtils.blendARGB(extracted.deep, extracted.dominant, 0.45f)
        }

        val isLightSurface = when (config.backgroundMode) {
            WidgetBackgroundMode.SOLID,
            WidgetBackgroundMode.DYNAMIC_PALETTE -> ColorUtils.calculateLuminance(surfaceColor) > 0.42
            WidgetBackgroundMode.GLASS -> !config.isDarkTheme && config.glassOpacity >= 0.48f
            WidgetBackgroundMode.BLURRED_ARTWORK,
            WidgetBackgroundMode.AGSL_SHADER -> false // Llevan scrim oscuro sutil para legibilidad
        }

        val primaryText = if (isLightSurface) 0xFF111318.toInt() else 0xFFFFFFFF.toInt()
        val secondaryText = if (isLightSurface) 0xB8111318.toInt() else 0xC8FFFFFF.toInt()
        val accent = ensureContrastAccent(extracted.vibrant, surfaceColor, isLightSurface)
        val chipBg = if (isLightSurface) 0x1A000000 else 0x26FFFFFF
        val borderColor = when (config.backgroundMode) {
            WidgetBackgroundMode.GLASS -> if (isLightSurface) 0x66FFFFFF else 0x52FFFFFF
            else -> if (isLightSurface) 0x22000000 else 0x2EFFFFFF
        }

        val palette = WidgetPalette(
            dominant = extracted.dominant,
            vibrant = extracted.vibrant,
            muted = extracted.muted,
            deep = extracted.deep,
            focalX = extracted.focalX,
            focalY = extracted.focalY,
            isLightSurface = isLightSurface,
            primaryText = primaryText,
            secondaryText = secondaryText,
            accent = accent,
            chipBackground = chipBg,
            borderColor = borderColor
        )
        paletteCache.put(cacheKey, palette)
        return palette
    }

    private data class RawPalette(
        @ColorInt val dominant: Int,
        @ColorInt val vibrant: Int,
        @ColorInt val muted: Int,
        @ColorInt val deep: Int,
        val focalX: Float,
        val focalY: Float
    )

    private fun defaultExtractedColors(isDark: Boolean): RawPalette {
        return if (isDark) {
            RawPalette(
                dominant = 0xFF23293A.toInt(),
                vibrant = 0xFF6C8CFF.toInt(),
                muted = 0xFF39445E.toInt(),
                deep = 0xFF10131C.toInt(),
                focalX = 0.35f,
                focalY = 0.45f
            )
        } else {
            RawPalette(
                dominant = 0xFFE5EAF4.toInt(),
                vibrant = 0xFF3E63DD.toInt(),
                muted = 0xFFC8D3E8.toInt(),
                deep = 0xFF1F2A44.toInt(),
                focalX = 0.35f,
                focalY = 0.45f
            )
        }
    }

    private fun sampleArtworkColors(bitmap: Bitmap): RawPalette {
        val sampleSize = 36
        val small = Bitmap.createScaledBitmap(bitmap, sampleSize, sampleSize, true)
        val pixels = IntArray(sampleSize * sampleSize)
        small.getPixels(pixels, 0, sampleSize, 0, 0, sampleSize, sampleSize)
        if (small != bitmap) small.recycle()

        // Cuantización en 4x4x4 = 64 cubetas RGB para encontrar dominante rápido
        val counts = IntArray(64)
        val sumR = LongArray(64)
        val sumG = LongArray(64)
        val sumB = LongArray(64)
        val hsl = FloatArray(3)

        var bestVibrantColor = 0xFF5B7FFF.toInt()
        var bestVibrantScore = -1f

        var bestMutedColor = 0xFF3A4256.toInt()
        var bestMutedScore = -1f

        var bestDeepColor = 0xFF12151E.toInt()
        var bestDeepScore = -1f

        var focalWeightSum = 0f
        var focalXAcc = 0f
        var focalYAcc = 0f

        for (y in 0 until sampleSize) {
            for (x in 0 until sampleSize) {
                val c = pixels[y * sampleSize + x]
                if (Color.alpha(c) < 180) continue
                val r = Color.red(c)
                val g = Color.green(c)
                val b = Color.blue(c)

                val bucket = ((r shr 6) shl 4) or ((g shr 6) shl 2) or (b shr 6)
                counts[bucket]++
                sumR[bucket] += r
                sumG[bucket] += g
                sumB[bucket] += b

                ColorUtils.RGBToHSL(r, g, b, hsl)
                val sat = hsl[1]
                val lum = hsl[2]

                val weight = (sat * 0.75f + (1f - abs(lum - 0.55f)) * 0.25f).coerceAtLeast(0.02f)
                focalWeightSum += weight
                focalXAcc += (x.toFloat() / sampleSize) * weight
                focalYAcc += (y.toFloat() / sampleSize) * weight

                val vibrantScore = sat * 1.4f + (1f - abs(lum - 0.52f)) * 0.6f
                if (vibrantScore > bestVibrantScore) {
                    bestVibrantScore = vibrantScore
                    bestVibrantColor = c
                }

                val mutedScore = (1f - abs(sat - 0.35f)) * 0.7f + (1f - abs(lum - 0.42f)) * 0.8f
                if (mutedScore > bestMutedScore) {
                    bestMutedScore = mutedScore
                    bestMutedColor = c
                }

                val deepScore = (1f - abs(lum - 0.14f)) * 1.1f + sat * 0.35f
                if (deepScore > bestDeepScore) {
                    bestDeepScore = deepScore
                    bestDeepColor = c
                }
            }
        }

        var topBucket = 0
        var topCount = -1
        for (i in counts.indices) {
            if (counts[i] > topCount) {
                topCount = counts[i]
                topBucket = i
            }
        }

        val dominant = if (topCount > 0) {
            Color.rgb(
                (sumR[topBucket] / topCount).toInt(),
                (sumG[topBucket] / topCount).toInt(),
                (sumB[topBucket] / topCount).toInt()
            )
        } else {
            bestMutedColor
        }

        val fx = if (focalWeightSum > 0f) (focalXAcc / focalWeightSum).coerceIn(0.15f, 0.85f) else 0.35f
        val fy = if (focalWeightSum > 0f) (focalYAcc / focalWeightSum).coerceIn(0.15f, 0.85f) else 0.45f

        return RawPalette(
            dominant = dominant,
            vibrant = bestVibrantColor,
            muted = bestMutedColor,
            deep = darkenColor(bestDeepColor, 0.65f),
            focalX = fx,
            focalY = fy
        )
    }

    private fun ensureContrastAccent(
        @ColorInt candidate: Int,
        @ColorInt background: Int,
        isLightSurface: Boolean
    ): Int {
        val hsl = FloatArray(3)
        ColorUtils.colorToHSL(candidate, hsl)
        hsl[1] = hsl[1].coerceAtLeast(0.45f)
        hsl[2] = if (isLightSurface) hsl[2].coerceIn(0.26f, 0.44f) else hsl[2].coerceIn(0.62f, 0.82f)
        var adjusted = ColorUtils.HSLToColor(hsl)

        if (ColorUtils.calculateContrast(adjusted, background or 0xFF000000.toInt()) < 3.0) {
            adjusted = if (isLightSurface) {
                ColorUtils.blendARGB(adjusted, Color.BLACK, 0.35f)
            } else {
                ColorUtils.blendARGB(adjusted, Color.WHITE, 0.45f)
            }
        }
        return adjusted
    }

    // =========================================================================
    // 2. MOTOR DE FONDOS (BLUR, SÓLIDO, DINÁMICO, GLASS, AGSL ESTÁTICO/ANIMADO)
    // =========================================================================

    fun renderBackground(
        context: Context,
        mediaKey: String,
        artwork: Bitmap?,
        config: WidgetRenderConfig,
        targetWidthPx: Int,
        targetHeightPx: Int
    ): WidgetRenderedBackground {
        val density = context.resources.displayMetrics.density
        val safeW = targetWidthPx.coerceIn(160, STATIC_BG_MAX_WIDTH)
        val aspect = (targetHeightPx.toFloat() / targetWidthPx.coerceAtLeast(1)).coerceIn(0.28f, 2.2f)
        val safeH = (safeW * aspect).roundToInt().coerceIn(80, 640)

        val cacheKey = buildString {
            append(mediaKey).append('|')
            append(config.backgroundMode.key).append('|')
            append(config.agslStyle.key).append('|')
            append(config.agslPlaybackMode.key).append('|')
            append(config.cornerRadiusDp).append('|')
            append(config.showBorder).append('|')
            append((config.glassOpacity * 100).roundToInt()).append('|')
            append(config.solidBackgroundColor).append('|')
            append(config.isDarkTheme).append('|')
            append(safeW).append('x').append(safeH)
        }
        backgroundCache.get(cacheKey)?.let { cached ->
            val valid = when (cached) {
                is WidgetRenderedBackground.StaticBitmap -> !cached.bitmap.isRecycled
                is WidgetRenderedBackground.AnimatedFrames -> cached.frames.none { it.isRecycled }
            }
            if (valid) return cached
        }

        val palette = extractPalette(mediaKey, artwork, config)
        val radiusPx = (config.cornerRadiusDp * density) * (safeW.toFloat() / targetWidthPx.coerceAtLeast(1))

        val rendered: WidgetRenderedBackground = when (config.backgroundMode) {
            WidgetBackgroundMode.SOLID -> {
                val bmp = renderSolidBackground(safeW, safeH, config.solidBackgroundColor, radiusPx, config.showBorder, palette.borderColor, density)
                WidgetRenderedBackground.StaticBitmap(bmp, palette)
            }

            WidgetBackgroundMode.BLURRED_ARTWORK -> {
                val bmp = renderBlurredBackground(artwork, palette, safeW, safeH, radiusPx, config.showBorder, palette.borderColor, density)
                WidgetRenderedBackground.StaticBitmap(bmp, palette)
            }

            WidgetBackgroundMode.DYNAMIC_PALETTE -> {
                val bmp = renderDynamicPaletteBackground(palette, safeW, safeH, radiusPx, config.showBorder, palette.borderColor, density)
                WidgetRenderedBackground.StaticBitmap(bmp, palette)
            }

            WidgetBackgroundMode.GLASS -> {
                val bmp = renderGlassBackground(palette, config, safeW, safeH, radiusPx, density)
                WidgetRenderedBackground.StaticBitmap(bmp, palette)
            }

            WidgetBackgroundMode.AGSL_SHADER -> {
                if (config.agslPlaybackMode == WidgetAgslPlaybackMode.ANIMATED_LOOP) {
                    val frames = renderAgslAnimatedLoop(
                        style = config.agslStyle,
                        palette = palette,
                        aspect = aspect
                    )
                    WidgetRenderedBackground.AnimatedFrames(
                        frames = frames,
                        frameIntervalMs = AGSL_LOOP_INTERVAL_MS,
                        palette = palette
                    )
                } else {
                    val rawFrame = renderAgslSingleFrame(
                        style = config.agslStyle,
                        palette = palette,
                        width = safeW,
                        height = safeH,
                        phase = 0.22f,
                        targetConfig = Bitmap.Config.ARGB_8888
                    )
                    val styled = applyRoundedClipAndBorder(
                        source = rawFrame,
                        radiusPx = radiusPx,
                        showBorder = config.showBorder,
                        borderColor = palette.borderColor,
                        borderWidthPx = max(1f, density * 1f),
                        scrimAlpha = 48
                    )
                    if (styled != rawFrame) rawFrame.recycle()
                    WidgetRenderedBackground.StaticBitmap(styled, palette)
                }
            }
        }

        backgroundCache.put(cacheKey, rendered)
        return rendered
    }

    /**
     * Genera un marco transparente con esquinas redondeadas y borde opcional para superponer
     * encima del ViewFlipper cuando AGSL está en modo animado (en RGB_565 los frames no tienen alpha).
     */
    fun renderBorderOverlay(
        context: Context,
        widthPx: Int,
        heightPx: Int,
        cornerRadiusDp: Float,
        @ColorInt borderColor: Int
    ): Bitmap {
        val density = context.resources.displayMetrics.density
        val out = Bitmap.createBitmap(widthPx.coerceAtLeast(16), heightPx.coerceAtLeast(16), Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val stroke = max(1.5f, density * 1.1f)
        val half = stroke / 2f
        val rect = RectF(half, half, out.width - half, out.height - half)
        val radiusPx = (cornerRadiusDp * density).coerceAtMost(min(out.width, out.height) / 2f)

        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = stroke
            shader = LinearGradient(
                0f, 0f, 0f, out.height.toFloat(),
                ColorUtils.setAlphaComponent(Color.WHITE, (Color.alpha(borderColor) * 1.25f).roundToInt().coerceAtMost(255)),
                borderColor,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRoundRect(rect, radiusPx, radiusPx, paint)
        return out
    }

    private fun renderSolidBackground(
        w: Int,
        h: Int,
        @ColorInt solidColor: Int,
        radiusPx: Float,
        showBorder: Boolean,
        @ColorInt borderColor: Int,
        density: Float
    ): Bitmap {
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val rect = RectF(0f, 0f, w.toFloat(), h.toFloat())
        val r = radiusPx.coerceAtMost(min(w, h) / 2f)

        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = solidColor or 0xFF000000.toInt()
        }
        canvas.drawRoundRect(rect, r, r, fillPaint)

        if (showBorder) {
            drawSubtleBorder(canvas, rect, r, borderColor, max(1f, density))
        }
        return out
    }

    private fun renderBlurredBackground(
        artwork: Bitmap?,
        palette: WidgetPalette,
        w: Int,
        h: Int,
        radiusPx: Float,
        showBorder: Boolean,
        @ColorInt borderColor: Int,
        density: Float
    ): Bitmap {
        if (artwork == null || artwork.isRecycled) {
            return renderDynamicPaletteBackground(palette, w, h, radiusPx, showBorder, borderColor, density)
        }
        val blurW = (w / 3).coerceIn(48, 140)
        val blurH = (h / 3).coerceIn(28, 120)
        val scaled = centerCropBitmap(artwork, blurW, blurH)
        val blurred = fastBlur(scaled, 14)
        if (scaled != artwork && scaled != blurred) scaled.recycle()

        val upscaled = Bitmap.createScaledBitmap(blurred, w, h, true)
        if (blurred != upscaled) blurred.recycle()

        val result = applyRoundedClipAndBorder(
            source = upscaled,
            radiusPx = radiusPx,
            showBorder = showBorder,
            borderColor = borderColor,
            borderWidthPx = max(1f, density),
            scrimAlpha = 92
        )
        if (result != upscaled) upscaled.recycle()
        return result
    }

    private fun renderDynamicPaletteBackground(
        palette: WidgetPalette,
        w: Int,
        h: Int,
        radiusPx: Float,
        showBorder: Boolean,
        @ColorInt borderColor: Int,
        density: Float
    ): Bitmap {
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val rect = RectF(0f, 0f, w.toFloat(), h.toFloat())
        val r = radiusPx.coerceAtMost(min(w, h) / 2f)

        val clipPath = Path().apply { addRoundRect(rect, r, r, Path.Direction.CW) }
        canvas.save()
        canvas.clipPath(clipPath)

        val basePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, w.toFloat(), h.toFloat(),
                intArrayOf(
                    palette.dominant,
                    ColorUtils.blendARGB(palette.dominant, palette.muted, 0.55f),
                    ColorUtils.blendARGB(palette.dominant, palette.deep, 0.45f)
                ),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(rect, basePaint)

        // Halo focal sutil derivado de la carátula
        val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                w * palette.focalX,
                h * palette.focalY,
                max(w, h) * 0.72f,
                ColorUtils.setAlphaComponent(palette.vibrant, 115),
                Color.TRANSPARENT,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(rect, glowPaint)
        canvas.restore()

        if (showBorder) {
            drawSubtleBorder(canvas, rect, r, borderColor, max(1f, density))
        }
        return out
    }

    private fun renderGlassBackground(
        palette: WidgetPalette,
        config: WidgetRenderConfig,
        w: Int,
        h: Int,
        radiusPx: Float,
        density: Float
    ): Bitmap {
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val rect = RectF(0f, 0f, w.toFloat(), h.toFloat())
        val r = radiusPx.coerceAtMost(min(w, h) / 2f)

        val clipPath = Path().apply { addRoundRect(rect, r, r, Path.Direction.CW) }
        canvas.save()
        canvas.clipPath(clipPath)

        val baseTint = if (config.isDarkTheme) {
            ColorUtils.blendARGB(0xFF0E1118.toInt(), palette.dominant, 0.30f)
        } else {
            ColorUtils.blendARGB(0xFFF6F8FC.toInt(), palette.dominant, 0.16f)
        }
        val alphaInt = (config.glassOpacity.coerceIn(0.10f, 0.85f) * 255f).roundToInt()

        val glassFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ColorUtils.setAlphaComponent(baseTint, alphaInt)
        }
        canvas.drawRect(rect, glassFill)

        // Reflejo especular diagonal tipo vidrio
        val sheen = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, w * 0.4f, h.toFloat(),
                intArrayOf(
                    ColorUtils.setAlphaComponent(Color.WHITE, if (config.isDarkTheme) 48 else 88),
                    ColorUtils.setAlphaComponent(palette.vibrant, 22),
                    ColorUtils.setAlphaComponent(Color.WHITE, 12)
                ),
                floatArrayOf(0f, 0.48f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(rect, sheen)
        canvas.restore()

        // En Glass, el borde cristalino es clave si showBorder está activo
        if (config.showBorder) {
            val stroke = max(1.2f, density * 1.15f)
            val half = stroke / 2f
            val borderRect = RectF(half, half, w - half, h - half)
            val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = stroke
                shader = LinearGradient(
                    0f, 0f, 0f, h.toFloat(),
                    0x99FFFFFF.toInt(),
                    0x26FFFFFF,
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawRoundRect(borderRect, r, r, borderPaint)
        }
        return out
    }

    // =========================================================================
    // 3. PIPELINE AGSL OFFSCREEN (ANDROID 13+ GPU + FALLBACK CANVAS)
    // =========================================================================

    private fun renderAgslAnimatedLoop(
        style: WidgetAgslStyle,
        palette: WidgetPalette,
        aspect: Float
    ): List<Bitmap> {
        val frameW = AGSL_LOOP_WIDTH
        val frameH = (frameW * aspect).roundToInt().coerceIn(48, 128)
        val frames = ArrayList<Bitmap>(AGSL_LOOP_FRAME_COUNT)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val gpuFrames = runCatching {
                renderAgslBatchGpu(
                    style = style,
                    palette = palette,
                    width = frameW,
                    height = frameH,
                    frameCount = AGSL_LOOP_FRAME_COUNT,
                    targetConfig = Bitmap.Config.RGB_565
                )
            }.getOrNull()
            if (!gpuFrames.isNullOrEmpty()) return gpuFrames
        }

        for (i in 0 until AGSL_LOOP_FRAME_COUNT) {
            val phase = i.toFloat() / AGSL_LOOP_FRAME_COUNT.toFloat()
            frames.add(renderAgslFallbackCanvas(style, palette, frameW, frameH, phase, Bitmap.Config.RGB_565))
        }
        return frames
    }

    private fun renderAgslSingleFrame(
        style: WidgetAgslStyle,
        palette: WidgetPalette,
        width: Int,
        height: Int,
        phase: Float,
        targetConfig: Bitmap.Config
    ): Bitmap {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val gpuFrame = runCatching {
                renderAgslBatchGpu(
                    style = style,
                    palette = palette,
                    width = width,
                    height = height,
                    frameCount = 1,
                    targetConfig = targetConfig,
                    fixedPhase = phase
                ).firstOrNull()
            }.getOrNull()
            if (gpuFrame != null) return gpuFrame
        }
        return renderAgslFallbackCanvas(style, palette, width, height, phase, targetConfig)
    }

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    private fun renderAgslBatchGpu(
        style: WidgetAgslStyle,
        palette: WidgetPalette,
        width: Int,
        height: Int,
        frameCount: Int,
        targetConfig: Bitmap.Config,
        fixedPhase: Float? = null
    ): List<Bitmap> {
        val shader = RuntimeShader(getAgslSource(style))
        shader.setFloatUniform("uResolution", width.toFloat(), height.toFloat())
        shader.setFloatUniform("uFocal", palette.focalX, palette.focalY)
        setColorUniform(shader, "uColor0", palette.deep)
        setColorUniform(shader, "uColor1", palette.dominant)
        setColorUniform(shader, "uColor2", palette.vibrant)
        setColorUniform(shader, "uColor3", palette.muted)

        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.shader = shader }
        val usage = HardwareBuffer.USAGE_GPU_SAMPLED_IMAGE or HardwareBuffer.USAGE_GPU_COLOR_OUTPUT
        val imageReader = ImageReader.newInstance(width, height, PixelFormat.RGBA_8888, 2, usage)
        val renderNode = RenderNode("LuneWidgetAgsl")
        renderNode.setPosition(0, 0, width, height)
        val hardwareRenderer = HardwareRenderer()

        val result = ArrayList<Bitmap>(frameCount)
        try {
            hardwareRenderer.setSurface(imageReader.surface)
            hardwareRenderer.setContentRoot(renderNode)

            for (i in 0 until frameCount) {
                val phase = fixedPhase ?: (i.toFloat() / frameCount.toFloat())
                shader.setFloatUniform("uPhase", phase)

                val canvas = renderNode.beginRecording()
                canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), paint)
                renderNode.endRecording()

                hardwareRenderer.createRenderRequest()
                    .setWaitForPresent(true)
                    .syncAndDraw()

                val image = imageReader.acquireNextImage() ?: continue
                image.use { img ->
                    val hwBuffer = img.hardwareBuffer ?: return@use
                    hwBuffer.use { buffer ->
                        val hwBitmap = Bitmap.wrapHardwareBuffer(
                            buffer,
                            ColorSpace.get(ColorSpace.Named.SRGB)
                        ) ?: return@use
                        try {
                            val softwareCopy = hwBitmap.copy(targetConfig, false)
                            if (softwareCopy != null) {
                                result.add(softwareCopy)
                            }
                        } finally {
                            hwBitmap.recycle()
                        }
                    }
                }
            }
        } finally {
            hardwareRenderer.destroy()
            renderNode.discardDisplayList()
            imageReader.close()
        }
        return result
    }

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    private fun setColorUniform(shader: RuntimeShader, name: String, @ColorInt color: Int) {
        shader.setFloatUniform(
            name,
            Color.red(color) / 255f,
            Color.green(color) / 255f,
            Color.blue(color) / 255f
        )
    }

    /**
     * Shaders AGSL periódicos (uPhase en [0, 1] -> ángulo 0..2π) para loop 100% seamless.
     * Replican los 4 estilos visuales de PlayerGradientBackground.
     */
    private fun getAgslSource(style: WidgetAgslStyle): String = when (style) {
        WidgetAgslStyle.CLASSIC -> """
            uniform float2 uResolution;
            uniform float2 uFocal;
            uniform float uPhase;
            uniform float3 uColor0;
            uniform float3 uColor1;
            uniform float3 uColor2;
            uniform float3 uColor3;

            half4 main(float2 fragCoord) {
                float2 uv = fragCoord / uResolution;
                float a = uPhase * 6.2831853;
                float2 drift = float2(cos(a) * 0.08, sin(a) * 0.06);
                float d1 = length(uv - (uFocal + drift));
                float d2 = length(uv - (float2(1.0 - uFocal.x, 1.0 - uFocal.y) - drift));
                float3 col = mix(uColor0, uColor1, smoothstep(1.15, 0.05, d1));
                col = mix(col, uColor2, smoothstep(0.95, 0.1, d2) * 0.65);
                col = mix(col, uColor3, uv.y * 0.28);
                return half4(col * 0.88, 1.0);
            }
        """.trimIndent()

        WidgetAgslStyle.MESH_FLUID -> """
            uniform float2 uResolution;
            uniform float2 uFocal;
            uniform float uPhase;
            uniform float3 uColor0;
            uniform float3 uColor1;
            uniform float3 uColor2;
            uniform float3 uColor3;

            half4 main(float2 fragCoord) {
                float2 uv = fragCoord / uResolution;
                float a = uPhase * 6.2831853;
                float2 p1 = float2(0.25 + 0.18 * cos(a), 0.35 + 0.18 * sin(a));
                float2 p2 = float2(0.75 + 0.16 * sin(a), 0.65 + 0.16 * cos(a));
                float2 p3 = float2(uFocal.x + 0.14 * cos(a + 2.1), uFocal.y + 0.14 * sin(a + 2.1));

                float2 warp = uv + 0.06 * float2(
                    sin(uv.y * 4.2 + a),
                    cos(uv.x * 3.8 - a)
                );

                float w1 = exp(-3.2 * dot(warp - p1, warp - p1));
                float w2 = exp(-3.0 * dot(warp - p2, warp - p2));
                float w3 = exp(-3.6 * dot(warp - p3, warp - p3));
                float w0 = 0.45;

                float3 col = (uColor0 * w0 + uColor1 * w1 + uColor2 * w2 + uColor3 * w3) / (w0 + w1 + w2 + w3);
                return half4(col * 0.90, 1.0);
            }
        """.trimIndent()

        WidgetAgslStyle.FROSTED_GRAIN -> """
            uniform float2 uResolution;
            uniform float2 uFocal;
            uniform float uPhase;
            uniform float3 uColor0;
            uniform float3 uColor1;
            uniform float3 uColor2;
            uniform float3 uColor3;

            float hash(float2 p) {
                return fract(sin(dot(p, float2(127.1, 311.7))) * 43758.5453);
            }

            half4 main(float2 fragCoord) {
                float2 uv = fragCoord / uResolution;
                float a = uPhase * 6.2831853;
                float2 c1 = uFocal + float2(0.10 * cos(a), 0.08 * sin(a));
                float2 c2 = float2(0.8, 0.25) + float2(0.08 * sin(a), 0.10 * cos(a));

                float3 col = mix(uColor0, uColor3, smoothstep(0.0, 1.0, uv.x * 0.65 + uv.y * 0.35));
                col = mix(col, uColor1, exp(-2.8 * dot(uv - c1, uv - c1)) * 0.8);
                col = mix(col, uColor2, exp(-3.4 * dot(uv - c2, uv - c2)) * 0.55);

                // Grano sutil estilo vidrio esmerilado
                float grain = (hash(floor(fragCoord)) - 0.5) * 0.055;
                return half4(clamp(col * 0.88 + grain, 0.0, 1.0), 1.0);
            }
        """.trimIndent()

        WidgetAgslStyle.REACTIVE_AURORA -> """
            uniform float2 uResolution;
            uniform float2 uFocal;
            uniform float uPhase;
            uniform float3 uColor0;
            uniform float3 uColor1;
            uniform float3 uColor2;
            uniform float3 uColor3;

            half4 main(float2 fragCoord) {
                float2 uv = fragCoord / uResolution;
                float a = uPhase * 6.2831853;

                float wave1 = sin(uv.x * 5.0 + a) * 0.14 + 0.38;
                float wave2 = cos(uv.x * 3.5 - a) * 0.16 + 0.62;
                float band1 = exp(-18.0 * (uv.y - wave1) * (uv.y - wave1));
                float band2 = exp(-14.0 * (uv.y - wave2) * (uv.y - wave2));

                float3 col = mix(uColor0, uColor3 * 0.75, uv.y);
                col += uColor1 * band1 * 0.68;
                col += uColor2 * band2 * 0.58;
                return half4(clamp(col * 0.85, 0.0, 1.0), 1.0);
            }
        """.trimIndent()
    }

    private fun renderAgslFallbackCanvas(
        style: WidgetAgslStyle,
        palette: WidgetPalette,
        width: Int,
        height: Int,
        phase: Float,
        targetConfig: Bitmap.Config
    ): Bitmap {
        val out = Bitmap.createBitmap(width, height, targetConfig)
        val canvas = Canvas(out)
        val angle = (phase * 2.0 * PI).toFloat()

        val base = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, width.toFloat(), height.toFloat(),
                palette.deep,
                ColorUtils.blendARGB(palette.deep, palette.muted, 0.65f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), base)

        val cx1 = width * (palette.focalX + 0.14f * cos(angle))
        val cy1 = height * (palette.focalY + 0.14f * sin(angle))
        val blob1 = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                cx1, cy1, max(width, height) * 0.7f,
                ColorUtils.setAlphaComponent(palette.dominant, 210),
                Color.TRANSPARENT,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), blob1)

        val cx2 = width * (0.72f + 0.14f * sin(angle))
        val cy2 = height * (if (style == WidgetAgslStyle.REACTIVE_AURORA) 0.35f + 0.18f * cos(angle) else 0.62f + 0.14f * cos(angle))
        val blob2 = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                cx2, cy2, max(width, height) * 0.65f,
                ColorUtils.setAlphaComponent(palette.vibrant, 185),
                Color.TRANSPARENT,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), blob2)
        return out
    }

    // =========================================================================
    // 4. CARÁTULAS FÍSICAS (SQUARE, CIRCLE, VINYL, FUNDA + VINILO, ESTUCHE CD)
    // =========================================================================

    fun renderArtwork(
        context: Context,
        mediaKey: String,
        artwork: Bitmap?,
        style: WidgetArtworkStyle,
        @ColorInt accentColor: Int,
        heightPx: Int
    ): Bitmap? {
        if (artwork == null || artwork.isRecycled) return null
        val h = heightPx.coerceIn(72, 280)
        val cacheKey = "$mediaKey|${style.key}|$h|$accentColor"
        artworkCache.get(cacheKey)?.let { if (!it.isRecycled) return it }

        val density = context.resources.displayMetrics.density
        val out = when (style) {
            WidgetArtworkStyle.SQUARE -> renderSquareArtwork(artwork, h, density * 12f)
            WidgetArtworkStyle.CIRCLE -> renderCircleArtwork(artwork, h)
            WidgetArtworkStyle.VINYL -> renderVinylDisc(artwork, h, accentColor)
            WidgetArtworkStyle.SLEEVE_VINYL -> renderSleeveWithVinyl(artwork, h, accentColor, density)
            WidgetArtworkStyle.CD_CASE -> renderCdJewelCase(artwork, h, density)
        }
        artworkCache.put(cacheKey, out)
        return out
    }

    private fun renderSquareArtwork(source: Bitmap, size: Int, radiusPx: Float): Bitmap {
        val cropped = centerCropBitmap(source, size, size)
        val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = BitmapShader(cropped, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
        }
        val r = radiusPx.coerceAtMost(size * 0.24f)
        canvas.drawRoundRect(RectF(0f, 0f, size.toFloat(), size.toFloat()), r, r, paint)
        if (cropped != source) cropped.recycle()
        return out
    }

    private fun renderCircleArtwork(source: Bitmap, size: Int): Bitmap {
        val cropped = centerCropBitmap(source, size, size)
        val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = BitmapShader(cropped, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
        }
        val radius = size / 2f
        canvas.drawCircle(radius, radius, radius, paint)
        if (cropped != source) cropped.recycle()
        return out
    }

    private fun renderVinylDisc(source: Bitmap, size: Int, @ColorInt accentColor: Int): Bitmap {
        val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        drawVinylIntoCanvas(canvas, source, size / 2f, size / 2f, size / 2f, accentColor)
        return out
    }

    /**
     * Funda cuadrada a la izquierda + medio vinilo asomando por el costado derecho.
     * Relación de aspecto 1.38 : 1 para que se luzca sin recortar la portada.
     */
    private fun renderSleeveWithVinyl(
        source: Bitmap,
        height: Int,
        @ColorInt accentColor: Int,
        density: Float
    ): Bitmap {
        val width = (height * 1.38f).roundToInt()
        val out = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)

        // 1. Vinilo asomado por la derecha
        val discRadius = height * 0.455f
        val discCx = width - discRadius - max(1f, density * 1.2f)
        val discCy = height / 2f
        drawVinylIntoCanvas(canvas, source, discCx, discCy, discRadius, accentColor)

        // 2. Sombra que proyecta la funda sobre el vinilo
        val sleeveSize = height.toFloat()
        val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                sleeveSize - density * 3f, 0f,
                sleeveSize + density * 10f, 0f,
                0x99000000.toInt(),
                Color.TRANSPARENT,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(sleeveSize - density * 3f, height * 0.04f, sleeveSize + density * 10f, height * 0.96f, shadowPaint)

        // 3. Funda cuadrada con portada recortada
        val cropped = centerCropBitmap(source, height, height)
        val sleeveRect = RectF(0f, 0f, sleeveSize, sleeveSize)
        val sleeveRadius = (density * 5.5f).coerceAtMost(height * 0.08f)
        val sleevePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = BitmapShader(cropped, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
        }
        canvas.drawRoundRect(sleeveRect, sleeveRadius, sleeveRadius, sleevePaint)
        if (cropped != source) cropped.recycle()

        // 4. Detalle de lomo izquierdo y filo de apertura derecho
        val spineHighlight = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, density * 5f, 0f,
                0x38FFFFFF, Color.TRANSPARENT, Shader.TileMode.CLAMP
            )
        }
        canvas.drawRoundRect(sleeveRect, sleeveRadius, sleeveRadius, spineHighlight)

        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = max(1f, density * 0.8f)
            color = 0x33FFFFFF
        }
        canvas.drawRoundRect(
            RectF(0.5f, 0.5f, sleeveSize - 0.5f, sleeveSize - 0.5f),
            sleeveRadius,
            sleeveRadius,
            borderPaint
        )
        return out
    }

    /**
     * Estuche Jewel Case de CD: bandeja lateral izquierda acanalada + portada + reflejo acrílico.
     * Relación de aspecto 1.14 : 1.
     */
    private fun renderCdJewelCase(
        source: Bitmap,
        height: Int,
        density: Float
    ): Bitmap {
        val width = (height * 1.14f).roundToInt()
        val out = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)

        val outerRect = RectF(0f, 0f, width.toFloat(), height.toFloat())
        val outerRadius = (density * 5f).coerceAtMost(height * 0.07f)

        val clipPath = Path().apply { addRoundRect(outerRect, outerRadius, outerRadius, Path.Direction.CW) }
        canvas.save()
        canvas.clipPath(clipPath)

        // 1. Base plástica translúcida
        val plasticBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xD91A1D24.toInt() }
        canvas.drawRect(outerRect, plasticBg)

        // 2. Bandeja izquierda acanalada (lomo del CD)
        val trayWidth = width * 0.135f
        val trayRect = RectF(0f, 0f, trayWidth, height.toFloat())
        val trayPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, trayWidth, 0f,
                0xFF232730.toInt(), 0xFF14171D.toInt(), Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(trayRect, trayPaint)

        // Ranuras horizontales de la bandeja
        val ridgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0x26FFFFFF
            strokeWidth = max(1f, height * 0.012f)
        }
        val step = max(3f, height / 28f)
        var y = step * 2f
        while (y < height - step * 2f) {
            canvas.drawLine(trayWidth * 0.18f, y, trayWidth * 0.84f, y, ridgePaint)
            y += step
        }

        // Bisagras superior e inferior
        val hingePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x44FFFFFF }
        val hingeH = height * 0.085f
        canvas.drawRect(trayWidth - density * 2.2f, height * 0.06f, trayWidth + density * 1.5f, height * 0.06f + hingeH, hingePaint)
        canvas.drawRect(trayWidth - density * 2.2f, height * 0.94f - hingeH, trayWidth + density * 1.5f, height * 0.94f, hingePaint)

        // 3. Carátula encajada en el frente
        val inset = max(2f, density * 1.6f)
        val coverLeft = trayWidth + inset * 0.6f
        val coverRect = RectF(coverLeft, inset, width - inset, height - inset)
        val coverW = coverRect.width().roundToInt().coerceAtLeast(16)
        val coverH = coverRect.height().roundToInt().coerceAtLeast(16)
        val cropped = centerCropBitmap(source, coverW, coverH)
        canvas.drawBitmap(cropped, null, coverRect, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
        if (cropped != source) cropped.recycle()

        // 4. Brillo diagonal de tapa acrílica
        val acrylicSheen = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                coverLeft, 0f, width.toFloat(), height * 0.78f,
                intArrayOf(0x36FFFFFF, 0x0AFFFFFF, 0x22FFFFFF, Color.TRANSPARENT),
                floatArrayOf(0f, 0.34f, 0.42f, 0.72f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(outerRect, acrylicSheen)

        // Línea divisoria entre bandeja y tapa
        val divider = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0x55FFFFFF
            strokeWidth = max(1f, density * 0.9f)
        }
        canvas.drawLine(trayWidth, 0f, trayWidth, height.toFloat(), divider)
        canvas.restore()

        // Borde exterior de acrílico
        val rim = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = max(1.2f, density * 1.1f)
            color = 0x66FFFFFF
        }
        canvas.drawRoundRect(
            RectF(0.6f, 0.6f, width - 0.6f, height - 0.6f),
            outerRadius,
            outerRadius,
            rim
        )
        return out
    }

    private fun drawVinylIntoCanvas(
        canvas: Canvas,
        source: Bitmap,
        cx: Float,
        cy: Float,
        radius: Float,
        @ColorInt accentColor: Int
    ) {
        // Base negra del vinilo
        val discPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                cx, cy, radius,
                intArrayOf(0xFF1F2126.toInt(), 0xFF0E0F12.toInt(), 0xFF181A1F.toInt(), 0xFF090A0C.toInt()),
                floatArrayOf(0.28f, 0.55f, 0.86f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawCircle(cx, cy, radius, discPaint)

        // Brillo angular característico de vinilo
        val sweep = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = SweepGradient(
                cx, cy,
                intArrayOf(0x00FFFFFF, 0x26FFFFFF, 0x00FFFFFF, 0x1EFFFFFF, 0x00FFFFFF),
                floatArrayOf(0f, 0.14f, 0.35f, 0.64f, 1f)
            )
        }
        canvas.drawCircle(cx, cy, radius * 0.97f, sweep)

        // Surcos concéntricos sutiles
        val groovePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = max(0.8f, radius * 0.012f)
            color = 0x18FFFFFF
        }
        var r = radius * 0.44f
        val grooveStep = max(2.2f, radius * 0.075f)
        while (r < radius * 0.94f) {
            canvas.drawCircle(cx, cy, r, groovePaint)
            r += grooveStep
        }

        // Etiqueta central con mini-crop de la carátula + aro de acento
        val labelRadius = radius * 0.35f
        val labelSize = (labelRadius * 2f).roundToInt().coerceAtLeast(16)
        val labelCrop = centerCropBitmap(source, labelSize, labelSize)
        val matrix = Matrix().apply { postTranslate(cx - labelRadius, cy - labelRadius) }
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = BitmapShader(labelCrop, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply {
                setLocalMatrix(matrix)
            }
        }
        canvas.drawCircle(cx, cy, labelRadius, labelPaint)
        if (labelCrop != source) labelCrop.recycle()

        val labelRing = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = max(1f, radius * 0.025f)
            color = ColorUtils.setAlphaComponent(accentColor, 180)
        }
        canvas.drawCircle(cx, cy, labelRadius, labelRing)

        // Orificio central del husillo
        val holePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF0A0B0E.toInt() }
        canvas.drawCircle(cx, cy, radius * 0.085f, holePaint)
    }

    // =========================================================================
    // 5. BARRA DE PROGRESO (LINEA FINA / ONDA)
    // =========================================================================

    fun renderProgressBar(
        progress: Float,
        style: WidgetProgressStyle,
        widthPx: Int,
        heightPx: Int,
        @ColorInt activeColor: Int,
        @ColorInt trackColor: Int,
        wavePhase: Float = 0f
    ): Bitmap? {
        if (style == WidgetProgressStyle.NONE) return null
        val w = widthPx.coerceIn(100, 480)
        val h = heightPx.coerceIn(14, 36)
        val clamped = progress.coerceIn(0f, 1f)

        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val cy = h / 2f
        val pad = h * 0.32f
        val startX = pad
        val endX = w - pad
        val thumbX = startX + (endX - startX) * clamped
        val strokeW = max(3f, h * 0.19f)

        val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = trackColor
            this.style = Paint.Style.STROKE
            strokeWidth = strokeW
            strokeCap = Paint.Cap.ROUND
        }
        val activePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = activeColor
            this.style = Paint.Style.STROKE
            strokeWidth = strokeW
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }

        // Tramo restante
        if (thumbX < endX) {
            canvas.drawLine(thumbX, cy, endX, cy, trackPaint)
        }

        // Tramo reproducido
        if (thumbX > startX) {
            when (style) {
                WidgetProgressStyle.LINE -> {
                    canvas.drawLine(startX, cy, thumbX, cy, activePaint)
                }

                WidgetProgressStyle.WAVE -> {
                    val wavePath = Path()
                    val amplitude = (h * 0.24f).coerceAtMost(5.5f)
                    val wavelength = max(18f, h * 1.1f)
                    val step = 2.5f
                    var x = startX
                    var first = true
                    while (x <= thumbX) {
                        val y = cy + sin(((x - startX) / wavelength) * (2f * PI.toFloat()) + wavePhase) * amplitude
                        if (first) {
                            wavePath.moveTo(x, y)
                            first = false
                        } else {
                            wavePath.lineTo(x, y)
                        }
                        x += step
                    }
                    canvas.drawPath(wavePath, activePaint)
                }

                WidgetProgressStyle.NONE -> Unit
            }
        }

        // Indicador (thumb) sutil
        val thumbPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = activeColor
            this.style = Paint.Style.FILL
        }
        canvas.drawCircle(thumbX, cy, strokeW * 0.85f, thumbPaint)
        return out
    }

    // =========================================================================
    // 6. UTILIDADES GRÁFICAS (RECORTES, BORDES Y STACKBLUR PURO)
    // =========================================================================

    private fun applyRoundedClipAndBorder(
        source: Bitmap,
        radiusPx: Float,
        showBorder: Boolean,
        @ColorInt borderColor: Int,
        borderWidthPx: Float,
        scrimAlpha: Int
    ): Bitmap {
        val w = source.width
        val h = source.height
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val rect = RectF(0f, 0f, w.toFloat(), h.toFloat())
        val r = radiusPx.coerceAtMost(min(w, h) / 2f)

        val clipPath = Path().apply { addRoundRect(rect, r, r, Path.Direction.CW) }
        canvas.save()
        canvas.clipPath(clipPath)
        canvas.drawBitmap(source, 0f, 0f, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))

        if (scrimAlpha > 0) {
            val scrim = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    0f, 0f, 0f, h.toFloat(),
                    Color.argb((scrimAlpha * 0.72f).roundToInt(), 0, 0, 0),
                    Color.argb(scrimAlpha, 0, 0, 0),
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawRect(rect, scrim)
        }
        canvas.restore()

        if (showBorder) {
            drawSubtleBorder(canvas, rect, r, borderColor, borderWidthPx)
        }
        return out
    }

    private fun drawSubtleBorder(
        canvas: Canvas,
        rect: RectF,
        radiusPx: Float,
        @ColorInt borderColor: Int,
        strokeWidthPx: Float
    ) {
        val half = strokeWidthPx / 2f
        val insetRect = RectF(rect.left + half, rect.top + half, rect.right - half, rect.bottom - half)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = strokeWidthPx
            color = borderColor
        }
        canvas.drawRoundRect(insetRect, radiusPx, radiusPx, paint)
    }

    private fun centerCropBitmap(source: Bitmap, targetW: Int, targetH: Int): Bitmap {
        val srcW = source.width
        val srcH = source.height
        if (srcW == targetW && srcH == targetH) return source

        val scale = max(targetW.toFloat() / srcW, targetH.toFloat() / srcH)
        val scaledW = (srcW * scale).roundToInt().coerceAtLeast(targetW)
        val scaledH = (srcH * scale).roundToInt().coerceAtLeast(targetH)
        val scaled = Bitmap.createScaledBitmap(source, scaledW, scaledH, true)
        val x = ((scaledW - targetW) / 2).coerceAtLeast(0)
        val y = ((scaledH - targetH) / 2).coerceAtLeast(0)
        val cropped = Bitmap.createBitmap(scaled, x, y, targetW, targetH)
        if (scaled != source && scaled != cropped) scaled.recycle()
        return cropped
    }

    private fun darkenColor(@ColorInt color: Int, factor: Float): Int {
        val r = (Color.red(color) * factor).roundToInt().coerceIn(0, 255)
        val g = (Color.green(color) * factor).roundToInt().coerceIn(0, 255)
        val b = (Color.blue(color) * factor).roundToInt().coerceIn(0, 255)
        return Color.rgb(r, g, b)
    }

    /**
     * StackBlur rápido sin RenderScript (compatible con Android 12–16).
     */
    private fun fastBlur(source: Bitmap, radius: Int): Bitmap {
        if (radius < 1) return source
        val bitmap = source.copy(Bitmap.Config.ARGB_8888, true)
        val w = bitmap.width
        val h = bitmap.height
        val pix = IntArray(w * h)
        bitmap.getPixels(pix, 0, w, 0, 0, w, h)

        val wm = w - 1
        val hm = h - 1
        val wh = w * h
        val div = radius + radius + 1

        val r = IntArray(wh)
        val g = IntArray(wh)
        val b = IntArray(wh)
        val vmin = IntArray(max(w, h))

        var divsum = (div + 1) shr 1
        divsum *= divsum
        val dv = IntArray(256 * divsum) { it / divsum }

        val stack = Array(div) { IntArray(3) }
        val r1 = radius + 1
        var yw = 0
        var yi = 0

        for (y in 0 until h) {
            var rinsum = 0; var ginsum = 0; var binsum = 0
            var routsum = 0; var goutsum = 0; var boutsum = 0
            var rsum = 0; var gsum = 0; var bsum = 0

            for (i in -radius..radius) {
                val p = pix[yi + min(wm, max(i, 0))]
                val sir = stack[i + radius]
                sir[0] = (p and 0xff0000) shr 16
                sir[1] = (p and 0x00ff00) shr 8
                sir[2] = p and 0x0000ff
                val rbs = r1 - abs(i)
                rsum += sir[0] * rbs; gsum += sir[1] * rbs; bsum += sir[2] * rbs
                if (i > 0) {
                    rinsum += sir[0]; ginsum += sir[1]; binsum += sir[2]
                } else {
                    routsum += sir[0]; goutsum += sir[1]; boutsum += sir[2]
                }
            }
            var stackpointer = radius
            for (x in 0 until w) {
                r[yi] = dv[rsum]; g[yi] = dv[gsum]; b[yi] = dv[bsum]
                rsum -= routsum; gsum -= goutsum; bsum -= boutsum
                val stackstart = stackpointer - radius + div
                var sir = stack[stackstart % div]
                routsum -= sir[0]; goutsum -= sir[1]; boutsum -= sir[2]
                if (y == 0) vmin[x] = min(x + radius + 1, wm)
                val p = pix[yw + vmin[x]]
                sir[0] = (p and 0xff0000) shr 16
                sir[1] = (p and 0x00ff00) shr 8
                sir[2] = p and 0x0000ff
                rinsum += sir[0]; ginsum += sir[1]; binsum += sir[2]
                rsum += rinsum; gsum += ginsum; bsum += binsum
                stackpointer = (stackpointer + 1) % div
                sir = stack[stackpointer % div]
                routsum += sir[0]; goutsum += sir[1]; boutsum += sir[2]
                rinsum -= sir[0]; ginsum -= sir[1]; binsum -= sir[2]
                yi++
            }
            yw += w
        }

        for (x in 0 until w) {
            var rinsum = 0; var ginsum = 0; var binsum = 0
            var routsum = 0; var goutsum = 0; var boutsum = 0
            var rsum = 0; var gsum = 0; var bsum = 0
            var yp = -radius * w

            for (i in -radius..radius) {
                yi = max(0, yp) + x
                val sir = stack[i + radius]
                sir[0] = r[yi]; sir[1] = g[yi]; sir[2] = b[yi]
                val rbs = r1 - abs(i)
                rsum += r[yi] * rbs; gsum += g[yi] * rbs; bsum += b[yi] * rbs
                if (i > 0) {
                    rinsum += sir[0]; ginsum += sir[1]; binsum += sir[2]
                } else {
                    routsum += sir[0]; goutsum += sir[1]; boutsum += sir[2]
                }
                if (i < hm) yp += w
            }
            yi = x
            var stackpointer = radius
            for (y in 0 until h) {
                pix[yi] = (0xff000000.toInt() and pix[yi]) or (dv[rsum] shl 16) or (dv[gsum] shl 8) or dv[bsum]
                rsum -= routsum; gsum -= goutsum; bsum -= boutsum
                val stackstart = stackpointer - radius + div
                var sir = stack[stackstart % div]
                routsum -= sir[0]; goutsum -= sir[1]; boutsum -= sir[2]
                if (x == 0) vmin[y] = min(y + r1, hm) * w
                val p = x + vmin[y]
                sir[0] = r[p]; sir[1] = g[p]; sir[2] = b[p]
                rinsum += sir[0]; ginsum += sir[1]; binsum += sir[2]
                rsum += rinsum; gsum += ginsum; bsum += binsum
                stackpointer = (stackpointer + 1) % div
                sir = stack[stackpointer]
                routsum += sir[0]; goutsum += sir[1]; boutsum += sir[2]
                rinsum -= sir[0]; ginsum -= sir[1]; binsum -= sir[2]
                yi += w
            }
        }

        bitmap.setPixels(pix, 0, w, 0, 0, w, h)
        return bitmap
    }
}
