package com.demonlab.lune.tools

import android.graphics.Bitmap
import androidx.compose.ui.geometry.Offset
import androidx.core.graphics.get // Required KTX import for 2D array operator

object ImageAnalyzer {
    fun findFocalPoint(bitmap: Bitmap): Offset {
        val width = bitmap.width
        val height = bitmap.height
        val gridCount = 4
        if (width < gridCount || height < gridCount) {
            return Offset(0.5f, 0.5f)
        }

        val cellWidth = width / gridCount
        val cellHeight = height / gridCount

        var maxContrast = -1f
        var bestCellX = gridCount / 2
        var bestCellY = gridCount / 2

        for (gy in 0 until gridCount) {
            for (gx in 0 until gridCount) {
                val contrast = calculateVariance(
                    bitmap,
                    gx * cellWidth,
                    gy * cellHeight,
                    cellWidth,
                    cellHeight
                )
                if (contrast > maxContrast) {
                    maxContrast = contrast
                    bestCellX = gx
                    bestCellY = gy
                }
            }
        }

        return Offset(
            ((bestCellX + 0.5f) / gridCount).coerceIn(0.15f, 0.85f),
            ((bestCellY + 0.5f) / gridCount).coerceIn(0.15f, 0.85f)
        )
    }

    private fun calculateVariance(bitmap: Bitmap, x: Int, y: Int, w: Int, h: Int): Float {
        var sum = 0L
        var sumSq = 0L
        val limitX = (x + w).coerceAtMost(bitmap.width)
        val limitY = (y + h).coerceAtMost(bitmap.height)
        val n = (limitX - x) * (limitY - y)

        if (n <= 0) return 0f

        for (i in x until limitX) {
            for (j in y until limitY) {
                val pixel = bitmap[i, j]
                val r = (pixel shr 16) and 0xFF
                val g = (pixel shr 8) and 0xFF
                val b = pixel and 0xFF
                val gray = (r + g + b) / 3
                sum += gray
                sumSq += (gray * gray).toLong()
            }
        }

        val mean = sum.toFloat() / n
        return (sumSq.toFloat() / n) - (mean * mean)
    }
}