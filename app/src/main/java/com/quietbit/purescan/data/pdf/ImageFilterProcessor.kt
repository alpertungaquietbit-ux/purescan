package com.quietbit.purescan.data.pdf

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import com.quietbit.purescan.domain.model.EditablePage
import com.quietbit.purescan.domain.model.PageFilter
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.max
import kotlin.math.roundToInt

@Singleton
class ImageFilterProcessor @Inject constructor() {

    /**
     * Decodes an image file safely within [maxDimensionPx] to prevent OutOfMemoryError,
     * applies rotation, filter, and contrast, and recycles any intermediate bitmaps.
     */
    fun loadAndProcessPage(page: EditablePage, maxDimensionPx: Int): Bitmap {
        val decoded = decodeSampledBitmap(File(page.imagePath), maxDimensionPx)
        val rotated = applyRotationIfNeeded(decoded, page.rotationDegrees)
        if (rotated !== decoded && !decoded.isRecycled) {
            decoded.recycle()
        }

        val needsColorProcessing = page.filter != PageFilter.ORIGINAL || page.contrast != 1.0f
        if (!needsColorProcessing) {
            return rotated
        }

        val filtered = applyFilterAndContrast(rotated, page.filter, page.contrast)
        if (filtered !== rotated && !rotated.isRecycled) {
            rotated.recycle()
        }
        return filtered
    }

    fun decodeSampledBitmap(file: File, maxDimensionPx: Int): Bitmap {
        require(file.exists()) { "Image file does not exist: ${file.absolutePath}" }

        val boundsOptions = BitmapFactory.Options().apply {
            inJustDecodeBounds = true
        }
        BitmapFactory.decodeFile(file.absolutePath, boundsOptions)

        val srcWidth = boundsOptions.outWidth.coerceAtLeast(1)
        val srcHeight = boundsOptions.outHeight.coerceAtLeast(1)

        var sampleSize = 1
        while ((srcWidth / sampleSize) > maxDimensionPx * 2 || (srcHeight / sampleSize) > maxDimensionPx * 2) {
            sampleSize *= 2
        }

        val decodeOptions = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val sampled = BitmapFactory.decodeFile(file.absolutePath, decodeOptions)
            ?: error("Unable to decode bitmap: ${file.absolutePath}")

        val longest = max(sampled.width, sampled.height)
        if (longest <= maxDimensionPx) {
            return sampled
        }

        val ratio = maxDimensionPx.toFloat() / longest.toFloat()
        val targetW = (sampled.width * ratio).roundToInt().coerceAtLeast(1)
        val targetH = (sampled.height * ratio).roundToInt().coerceAtLeast(1)
        val scaled = Bitmap.createScaledBitmap(sampled, targetW, targetH, true)
        if (scaled !== sampled && !sampled.isRecycled) {
            sampled.recycle()
        }
        return scaled
    }

    fun applyRotationIfNeeded(source: Bitmap, rotationDegrees: Int): Bitmap {
        val normalized = ((rotationDegrees % 360) + 360) % 360
        if (normalized == 0) return source
        val matrix = Matrix().apply { postRotate(normalized.toFloat()) }
        return Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true)
    }

    fun applyFilterAndContrast(
        source: Bitmap,
        filter: PageFilter,
        contrast: Float
    ): Bitmap {
        val safeContrast = contrast.coerceIn(0.5f, 2.0f)
        val output = Bitmap.createBitmap(source.width, source.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        val colorMatrix = when (filter) {
            PageFilter.ORIGINAL -> buildContrastMatrix(safeContrast, offsetBias = 0f)
            PageFilter.GRAYSCALE -> ColorMatrix().apply {
                setSaturation(0f)
                postConcat(buildContrastMatrix(safeContrast, offsetBias = 0f))
            }
            PageFilter.BLACK_AND_WHITE -> ColorMatrix().apply {
                setSaturation(0f)
                // Crisp document mode: strong contrast boost + clean white paper threshold
                val effectiveContrast = (safeContrast * 2.35f).coerceIn(1.3f, 4.5f)
                postConcat(buildContrastMatrix(effectiveContrast, offsetBias = 18f))
            }
        }

        paint.colorFilter = ColorMatrixColorFilter(colorMatrix)
        canvas.drawBitmap(source, 0f, 0f, paint)
        return output
    }

    private fun buildContrastMatrix(scale: Float, offsetBias: Float): ColorMatrix {
        val translate = 128f * (1f - scale) + offsetBias
        return ColorMatrix(
            floatArrayOf(
                scale, 0f, 0f, 0f, translate,
                0f, scale, 0f, 0f, translate,
                0f, 0f, scale, 0f, translate,
                0f, 0f, 0f, 1f, 0f
            )
        )
    }
}
