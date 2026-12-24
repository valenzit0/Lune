package com.demonlab.lune.ui.sharecard

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.*
import android.graphics.drawable.BitmapDrawable
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.util.Size
import androidx.core.content.FileProvider
import androidx.core.graphics.drawable.toBitmap
import coil.imageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import com.demonlab.lune.tools.Song
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jaudiotagger.audio.AudioFileIO
import java.io.File
import java.io.FileOutputStream

object ShareCardExporter {

    private const val FILE_PROVIDER_AUTHORITY = "com.demonlab.lune.fileprovider"

    suspend fun renderShareCardBitmap(context: Context, state: ShareCardState): Bitmap =
        withContext(Dispatchers.IO) {
            val w = state.aspectRatio.widthPx
            val h = state.aspectRatio.heightPx
            val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)

            val coverBitmap = loadCoverBitmap(context, state.song)
            val isLight = state.theme == ShareCardTheme.LIGHT_PAPER
            val primaryColor = if (isLight) Color.parseColor("#141316") else Color.WHITE
            val secondaryColor = if (isLight) Color.parseColor("#4A4850") else Color.argb(200, 255, 255, 255)

            // 1. Fondo
            drawBackground(canvas, w, h, state.theme, coverBitmap)

            val pad = w * 0.08f

            // 2. Barra superior (Tier + Watermark)
            val topY = pad + 28f
            val tier = state.audioTierBadge()
            if (state.showTechSpecs && tier != null) {
                drawPill(
                    canvas = canvas,
                    text = tier,
                    x = pad,
                    y = topY,
                    bgColor = if (tier == "HI-RES") Color.argb(60, 255, 179, 0) else Color.argb(38, 255, 255, 255),
                    textColor = if (tier == "HI-RES") Color.parseColor("#FFD54F") else primaryColor,
                    textSize = 28f
                )
            }

            if (state.showWatermark) {
                val wmPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = secondaryColor
                    textSize = 30f
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                    letterSpacing = 0.2f
                    textAlign = Paint.Align.RIGHT
                }
                canvas.drawText("LUNE", w - pad, topY + 26f, wmPaint)
            }

            // 3. Contenido central por plantilla
            when (state.template) {
                ShareCardTemplate.MINIMAL_POSTER -> {
                    val coverSize = (w * if (state.aspectRatio == ShareCardAspectRatio.SQUARE_1_1) 0.54f else 0.76f)
                    val left = (w - coverSize) / 2f
                    val top = (h - coverSize) / 2f - h * 0.07f
                    drawRoundedCover(canvas, coverBitmap, RectF(left, top, left + coverSize, top + coverSize), 48f)

                    val titleY = top + coverSize + 72f
                    val nextY = drawMultilineCenteredText(
                        canvas, state.song.title, w / 2f, titleY, (w - pad * 2).toInt(),
                        56f, primaryColor, true, 2
                    )
                    drawMultilineCenteredText(
                        canvas, state.song.artist, w / 2f, nextY + 14f, (w - pad * 2).toInt(),
                        38f, secondaryColor, false, 1
                    )
                }

                ShareCardTemplate.LYRIC_QUOTE -> {
                    val quote = state.lyricQuote.ifBlank { "“${state.song.title}”" }
                    val quoteStartY = h * 0.28f
                    val nextY = drawMultilineLeftText(
                        canvas, "“$quote”", pad, quoteStartY, (w - pad * 2).toInt(),
                        58f, primaryColor, true, 7
                    )

                    // Tarjeta inferior con carátula + metadata
                    val cardTop = (nextY + 72f).coerceAtMost(h - pad - 240f)
                    val cardRect = RectF(pad, cardTop, w - pad, cardTop + 170f)
                    val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = if (isLight) Color.argb(24, 0, 0, 0) else Color.argb(40, 255, 255, 255)
                    }
                    canvas.drawRoundRect(cardRect, 36f, 36f, cardPaint)

                    val thumbSize = 122f
                    val thumbRect = RectF(
                        cardRect.left + 24f,
                        cardRect.top + 24f,
                        cardRect.left + 24f + thumbSize,
                        cardRect.top + 24f + thumbSize
                    )
                    drawRoundedCover(canvas, coverBitmap, thumbRect, 22f)

                    val textLeft = thumbRect.right + 28f
                    val textMaxW = (cardRect.right - textLeft - 24f).toInt().coerceAtLeast(100)
                    val artistY = drawMultilineLeftText(
                        canvas, state.song.title, textLeft, cardRect.top + 38f, textMaxW,
                        38f, primaryColor, true, 1
                    )
                    drawMultilineLeftText(
                        canvas, state.song.artist, textLeft, artistY + 8f, textMaxW,
                        30f, secondaryColor, false, 1
                    )
                }

                ShareCardTemplate.VINYL_CARD -> {
                    val discSize = w * if (state.aspectRatio == ShareCardAspectRatio.SQUARE_1_1) 0.54f else 0.72f
                    val cx = w / 2f
                    val cy = h * 0.44f
                    val radius = discSize / 2f

                    val discPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#121214") }
                    canvas.drawCircle(cx, cy, radius, discPaint)

                    val groovePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        style = Paint.Style.STROKE
                        strokeWidth = 3f
                        color = Color.argb(30, 255, 255, 255)
                    }
                    canvas.drawCircle(cx, cy, radius * 0.86f, groovePaint)
                    canvas.drawCircle(cx, cy, radius * 0.74f, groovePaint)

                    val labelR = radius * 0.56f
                    drawCircularCover(canvas, coverBitmap, cx, cy, labelR)

                    val holePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#0E0E10") }
                    canvas.drawCircle(cx, cy, 24f, holePaint)

                    val titleY = cy + radius + 70f
                    val nextY = drawMultilineCenteredText(
                        canvas, state.song.title, w / 2f, titleY, (w - pad * 2).toInt(),
                        52f, primaryColor, true, 1
                    )
                    drawMultilineCenteredText(
                        canvas, "${state.song.artist} • ${state.song.album}", w / 2f, nextY + 12f, (w - pad * 2).toInt(),
                        34f, secondaryColor, false, 1
                    )
                }

                ShareCardTemplate.AUDIOPHILE_SPEC -> {
                    val coverSize = w * if (state.aspectRatio == ShareCardAspectRatio.SQUARE_1_1) 0.44f else 0.64f
                    val left = (w - coverSize) / 2f
                    val top = h * 0.18f
                    drawRoundedCover(canvas, coverBitmap, RectF(left, top, left + coverSize, top + coverSize), 36f)

                    val titleY = top + coverSize + 64f
                    val nextY = drawMultilineCenteredText(
                        canvas, state.song.title, w / 2f, titleY, (w - pad * 2).toInt(),
                        52f, primaryColor, true, 1
                    )
                    val specY = drawMultilineCenteredText(
                        canvas, state.song.artist, w / 2f, nextY + 10f, (w - pad * 2).toInt(),
                        36f, secondaryColor, false, 1
                    )

                    val specText = state.buildTechSpecsLabel()
                    val specPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = primaryColor
                        textSize = 32f
                        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                    }
                    val tw = specPaint.measureText(specText)
                    val boxW = tw + 72f
                    val boxRect = RectF((w - boxW) / 2f, specY + 36f, (w + boxW) / 2f, specY + 116f)
                    val boxPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = if (isLight) Color.argb(26, 0, 0, 0) else Color.argb(42, 255, 255, 255)
                    }
                    canvas.drawRoundRect(boxRect, 28f, 28f, boxPaint)
                    specPaint.textAlign = Paint.Align.CENTER
                    canvas.drawText(specText, w / 2f, boxRect.centerY() + 11f, specPaint)
                }
            }

            // 4. Pie técnico
            if (state.showTechSpecs && state.template != ShareCardTemplate.AUDIOPHILE_SPEC) {
                val footPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = secondaryColor
                    textSize = 28f
                    textAlign = Paint.Align.CENTER
                }
                canvas.drawText(state.buildTechSpecsLabel(), w / 2f, h - pad, footPaint)
            }

            bitmap
        }

    suspend fun shareCardImage(context: Context, state: ShareCardState): Boolean =
        withContext(Dispatchers.IO) {
            try {
                val bitmap = renderShareCardBitmap(context, state)
                val dir = File(context.cacheDir, "share_cards").apply { mkdirs() }
                val file = File(dir, "lune_card_${System.currentTimeMillis()}.png")
                FileOutputStream(file).use { out ->
                    bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                }
                val uri = FileProvider.getUriForFile(context, FILE_PROVIDER_AUTHORITY, file)
                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "image/png"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                withContext(Dispatchers.Main) {
                    context.startActivity(Intent.createChooser(shareIntent, "Compartir tarjeta"))
                }
                true
            } catch (e: Exception) {
                e.printStackTrace()
                false
            }
        }

    suspend fun saveCardToGallery(context: Context, state: ShareCardState): Boolean =
        withContext(Dispatchers.IO) {
            try {
                val bitmap = renderShareCardBitmap(context, state)
                val fileName = "Lune_${System.currentTimeMillis()}.png"
                val values = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                    put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/Lune")
                        put(MediaStore.Images.Media.IS_PENDING, 1)
                    }
                }
                val resolver = context.contentResolver
                val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return@withContext false
                resolver.openOutputStream(uri)?.use { out ->
                    bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    values.clear()
                    values.put(MediaStore.Images.Media.IS_PENDING, 0)
                    resolver.update(uri, values, null, null)
                }
                true
            } catch (e: Exception) {
                e.printStackTrace()
                false
            }
        }

    private fun ensureSoftwareBitmap(bitmap: Bitmap?): Bitmap? {
        if (bitmap == null || bitmap.isRecycled) return null
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && bitmap.config == Bitmap.Config.HARDWARE) {
            bitmap.copy(Bitmap.Config.ARGB_8888, false)
        } else {
            bitmap
        }
    }

    private suspend fun loadCoverBitmap(context: Context, song: Song): Bitmap? {
        val coverModel: Any = (song.coverUrl as Any?)
            ?.takeIf { it.toString().isNotBlank() }
            ?: song.uri

        // 1. Usar el ImageLoader singleton de la app (incluye los fetchers personalizados de Lune)
        try {
            val request = ImageRequest.Builder(context)
                .data(coverModel)
                .size(1000)
                .allowHardware(false)
                .bitmapConfig(Bitmap.Config.ARGB_8888)
                .build()
            val result = context.imageLoader.execute(request)
            val drawable = (result as? SuccessResult)?.drawable
            val rawBitmap = (drawable as? BitmapDrawable)?.bitmap
                ?: drawable?.toBitmap(config = Bitmap.Config.ARGB_8888)
            ensureSoftwareBitmap(rawBitmap)?.let { return it }
        } catch (_: Throwable) {}

        val rawUri: Any? = song.uri
        val audioUri: Uri? = when (rawUri) {
            is Uri -> rawUri
            is String -> rawUri.takeIf { it.isNotBlank() }?.let { Uri.parse(it) }
            else -> null
        }

        val decodeOptions = BitmapFactory.Options().apply {
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }

        // 2. Fallback con MediaMetadataRetriever (path local o URI)
        val retriever = MediaMetadataRetriever()
        try {
            val file = song.path.takeIf { it.isNotBlank() }?.let { File(it) }
            if (file != null && file.exists()) {
                retriever.setDataSource(file.absolutePath)
            } else if (audioUri != null) {
                retriever.setDataSource(context, audioUri)
            }
            val bytes = retriever.embeddedPicture
            if (bytes != null && bytes.isNotEmpty()) {
                val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decodeOptions)
                ensureSoftwareBitmap(bmp)?.let { return it }
            }
        } catch (_: Throwable) {
        } finally {
            runCatching { retriever.release() }
        }

        // 3. Fallback con jaudiotagger (muy fiable para FLAC / ALAC / WavPack)
        if (song.path.isNotBlank()) {
            try {
                val file = File(song.path)
                if (file.exists()) {
                    val audioFile = AudioFileIO.read(file)
                    val artBytes = audioFile.tag?.firstArtwork?.binaryData
                    if (artBytes != null && artBytes.isNotEmpty()) {
                        val bmp = BitmapFactory.decodeByteArray(artBytes, 0, artBytes.size, decodeOptions)
                        ensureSoftwareBitmap(bmp)?.let { return it }
                    }
                }
            } catch (_: Throwable) {}
        }

        // 4. Fallback con thumbnail de MediaStore (Android 10+)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && audioUri != null) {
            try {
                val thumb = context.contentResolver.loadThumbnail(audioUri, Size(1000, 1000), null)
                ensureSoftwareBitmap(thumb)?.let { return it }
            } catch (_: Throwable) {}
        }

        return null
    }

    private fun drawBackground(canvas: Canvas, w: Int, h: Int, theme: ShareCardTheme, cover: Bitmap?) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        when (theme) {
            ShareCardTheme.COVER_GRADIENT -> {
                val baseColor = extractDominantColor(cover)
                val darkEnd = Color.rgb(
                    (Color.red(baseColor) * 0.22f).toInt(),
                    (Color.green(baseColor) * 0.22f).toInt(),
                    (Color.blue(baseColor) * 0.22f).toInt()
                )
                paint.shader = LinearGradient(
                    0f, 0f, 0f, h.toFloat(),
                    intArrayOf(baseColor, darkEnd, Color.parseColor("#0C0B10")),
                    floatArrayOf(0f, 0.55f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
            ShareCardTheme.DARK_AMOLED -> {
                paint.shader = LinearGradient(
                    0f, 0f, 0f, h.toFloat(),
                    Color.parseColor("#111116"), Color.BLACK,
                    Shader.TileMode.CLAMP
                )
            }
            ShareCardTheme.LIGHT_PAPER -> {
                paint.shader = LinearGradient(
                    0f, 0f, 0f, h.toFloat(),
                    Color.parseColor("#F6F3EC"), Color.parseColor("#E8E1D3"),
                    Shader.TileMode.CLAMP
                )
            }
            ShareCardTheme.VAPOR_NOIR -> {
                paint.shader = LinearGradient(
                    0f, 0f, w.toFloat(), h.toFloat(),
                    intArrayOf(Color.parseColor("#16132B"), Color.parseColor("#2B193D"), Color.parseColor("#0D0C14")),
                    null,
                    Shader.TileMode.CLAMP
                )
            }
        }
        canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), paint)
    }

    private fun extractDominantColor(bitmap: Bitmap?): Int {
        val safeBitmap = ensureSoftwareBitmap(bitmap) ?: return Color.parseColor("#2A263D")
        val small = Bitmap.createScaledBitmap(safeBitmap, 16, 16, true)
        var r = 0L
        var g = 0L
        var b = 0L
        var count = 0L
        for (x in 0 until 16) {
            for (y in 0 until 16) {
                val c = small.getPixel(x, y)
                r += Color.red(c)
                g += Color.green(c)
                b += Color.blue(c)
                count++
            }
        }
        if (small !== safeBitmap) {
            small.recycle()
        }
        return Color.rgb((r / count).toInt(), (g / count).toInt(), (b / count).toInt())
    }

    private fun centerCropSrcRect(bitmap: Bitmap, targetWidth: Float, targetHeight: Float): Rect {
        val bw = bitmap.width
        val bh = bitmap.height
        if (bw <= 0 || bh <= 0 || targetWidth <= 0f || targetHeight <= 0f) {
            return Rect(0, 0, bw, bh)
        }
        val targetRatio = targetWidth / targetHeight
        val bitmapRatio = bw.toFloat() / bh.toFloat()
        return if (bitmapRatio > targetRatio) {
            val cropW = (bh * targetRatio).toInt().coerceIn(1, bw)
            val left = (bw - cropW) / 2
            Rect(left, 0, left + cropW, bh)
        } else {
            val cropH = (bw / targetRatio).toInt().coerceIn(1, bh)
            val top = (bh - cropH) / 2
            Rect(0, top, bw, top + cropH)
        }
    }

    private fun drawRoundedCover(canvas: Canvas, cover: Bitmap?, rect: RectF, radius: Float) {
        val save = canvas.save()
        val path = Path().apply { addRoundRect(rect, radius, radius, Path.Direction.CW) }
        canvas.clipPath(path)
        if (cover != null) {
            val src = centerCropSrcRect(cover, rect.width(), rect.height())
            canvas.drawBitmap(cover, src, rect, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
        } else {
            canvas.drawRect(rect, Paint().apply { color = Color.DKGRAY })
        }
        canvas.restoreToCount(save)
    }

    private fun drawCircularCover(canvas: Canvas, cover: Bitmap?, cx: Float, cy: Float, radius: Float) {
        val save = canvas.save()
        val path = Path().apply { addCircle(cx, cy, radius, Path.Direction.CW) }
        canvas.clipPath(path)
        val rect = RectF(cx - radius, cy - radius, cx + radius, cy + radius)
        if (cover != null) {
            val src = centerCropSrcRect(cover, rect.width(), rect.height())
            canvas.drawBitmap(cover, src, rect, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
        } else {
            canvas.drawRect(rect, Paint().apply { color = Color.DKGRAY })
        }
        canvas.restoreToCount(save)
    }

    private fun drawPill(canvas: Canvas, text: String, x: Float, y: Float, bgColor: Int, textColor: Int, textSize: Float) {
        val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textColor
            this.textSize = textSize
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val tw = tp.measureText(text)
        val rect = RectF(x, y - 10f, x + tw + 44f, y + textSize + 18f)
        canvas.drawRoundRect(rect, 999f, 999f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = bgColor })
        canvas.drawText(text, x + 22f, y + textSize - 2f, tp)
    }

    private fun drawMultilineCenteredText(
        canvas: Canvas, text: String, centerX: Float, topY: Float, maxWidth: Int,
        textSize: Float, color: Int, bold: Boolean, maxLines: Int
    ): Float {
        val tp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            this.textSize = textSize
            typeface = Typeface.create(Typeface.DEFAULT, if (bold) Typeface.BOLD else Typeface.NORMAL)
        }
        val layout = StaticLayout.Builder.obtain(text, 0, text.length, tp, maxWidth)
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
            .setMaxLines(maxLines)
            .build()
        canvas.save()
        canvas.translate(centerX - maxWidth / 2f, topY)
        layout.draw(canvas)
        canvas.restore()
        return topY + layout.height
    }

    private fun drawMultilineLeftText(
        canvas: Canvas, text: String, leftX: Float, topY: Float, maxWidth: Int,
        textSize: Float, color: Int, bold: Boolean, maxLines: Int
    ): Float {
        val tp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            this.textSize = textSize
            typeface = Typeface.create(Typeface.DEFAULT, if (bold) Typeface.BOLD else Typeface.NORMAL)
        }
        val layout = StaticLayout.Builder.obtain(text, 0, text.length, tp, maxWidth)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setMaxLines(maxLines)
            .build()
        canvas.save()
        canvas.translate(leftX, topY)
        layout.draw(canvas)
        canvas.restore()
        return topY + layout.height
    }
}