package com.warmcare.meds.domain

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Point
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.Text
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.chinese.ChineseTextRecognizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.atan2

object LabReportRecognizer {

    suspend fun recognizeFromUri(context: Context, uri: Uri): Result<ParsedLabReport> = withContext(Dispatchers.IO) {
        runCatching {
            val upright = decodeUprightBitmap(context, uri)
                ?: throw IllegalArgumentException("无法读取化验单图片，请重新选择")
            val prepared = enhanceIfLowContrast(upright)
            if (prepared !== upright) upright.recycle()

            val recognizer = TextRecognition.getClient(
                ChineseTextRecognizerOptions.Builder().build()
            )
            try {
                // Pass 1: initial OCR to detect exact paper tilt angle from horizontal text lines
                val pass1 = recognizer.process(InputImage.fromBitmap(prepared, 0)).await()
                val skewDeg = estimateSkewAngleDegrees(pass1)

                // If paper photo is tilted >= 0.6° (even slight phone skew makes right columns drift across rows!),
                // rotate the image back to level and run a second crisp OCR pass.
                val finalVision = if (abs(skewDeg) in 0.6..22.0) {
                    val deskewed = rotateBitmap(prepared, -skewDeg.toFloat())
                    try {
                        recognizer.process(InputImage.fromBitmap(deskewed, 0)).await()
                    } finally {
                        if (deskewed !== prepared) deskewed.recycle()
                    }
                } else {
                    pass1
                }

                val boxes = extractLineBoxes(finalVision)
                LabReportParser.parseFromSpatialBoxes(boxes)
            } finally {
                recognizer.close()
                prepared.recycle()
            }
        }
    }

    private fun extractLineBoxes(visionText: Text): List<OcrLineBox> {
        val boxes = mutableListOf<OcrLineBox>()
        visionText.textBlocks.forEach { block ->
            block.lines.forEach { line ->
                val rect = line.boundingBox
                val text = line.text.trim()
                if (text.isNotEmpty() && rect != null) {
                    val lineAngle = computeLineAngle(line.cornerPoints)
                    boxes.add(
                        OcrLineBox(
                            text = text,
                            left = rect.left.toFloat(),
                            top = rect.top.toFloat(),
                            right = rect.right.toFloat(),
                            bottom = rect.bottom.toFloat(),
                            angleDeg = lineAngle
                        )
                    )
                }
            }
        }
        return boxes
    }

    private fun estimateSkewAngleDegrees(visionText: Text): Double {
        val angles = mutableListOf<Double>()
        visionText.textBlocks.forEach { block ->
            block.lines.forEach { line ->
                val rect = line.boundingBox ?: return@forEach
                val w = rect.width().toFloat()
                val h = rect.height().toFloat().coerceAtLeast(1f)
                if (w < h * 2.4f) return@forEach
                val deg = computeLineAngle(line.cornerPoints)
                if (abs(deg) <= 22.0) {
                    angles.add(deg)
                }
            }
        }
        if (angles.size < 3) return 0.0
        angles.sort()
        return angles[angles.size / 2]
    }

    private fun computeLineAngle(corners: Array<Point>?): Double {
        if (corners == null || corners.size < 2) return 0.0
        val dx = (corners[1].x - corners[0].x).toDouble()
        val dy = (corners[1].y - corners[0].y).toDouble()
        if (dx == 0.0 && dy == 0.0) return 0.0
        return Math.toDegrees(atan2(dy, dx))
    }

    private fun rotateBitmap(src: Bitmap, angleDeg: Float): Bitmap {
        val matrix = Matrix().apply { postRotate(angleDeg) }
        return Bitmap.createBitmap(src, 0, 0, src.width, src.height, matrix, true)
    }

    /**
     * Only apply gentle luminance contrast stretch when a paper report photo is dim/washed-out
     * so tiny decimal dots (.) and arrows (↑/↓) remain crisp for ML Kit.
     */
    private fun enhanceIfLowContrast(src: Bitmap): Bitmap {
        val w = src.width
        val h = src.height
        val step = (maxOf(w, h) / 160).coerceAtLeast(1)
        val hist = IntArray(256)
        var samples = 0
        var y = 0
        while (y < h) {
            var x = 0
            while (x < w) {
                val px = src.getPixel(x, y)
                val luma = ((Color.red(px) * 77 + Color.green(px) * 150 + Color.blue(px) * 29) shr 8)
                    .coerceIn(0, 255)
                hist[luma]++
                samples++
                x += step
            }
            y += step
        }
        if (samples < 100) return src

        var low = 0
        var acc = 0
        val lowTarget = (samples * 0.02).toInt()
        while (low < 255 && acc < lowTarget) {
            acc += hist[low++]
        }
        var high = 255
        acc = 0
        val highTarget = (samples * 0.02).toInt()
        while (high > low && acc < highTarget) {
            acc += hist[high--]
        }

        val span = high - low
        // If already well-contrasted, return untouched bitmap for best ML Kit fidelity
        if (span >= 170) return src
        if (span < 30) return src

        val pixels = IntArray(w * h)
        src.getPixels(pixels, 0, w, 0, 0, w, h)
        val scale = 255f / span.toFloat()
        for (i in pixels.indices) {
            val c = pixels[i]
            val r = (((Color.red(c) - low) * scale)).toInt().coerceIn(0, 255)
            val g = (((Color.green(c) - low) * scale)).toInt().coerceIn(0, 255)
            val b = (((Color.blue(c) - low) * scale)).toInt().coerceIn(0, 255)
            pixels[i] = Color.argb(255, r, g, b)
        }
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        out.setPixels(pixels, 0, w, 0, 0, w, h)
        return out
    }

    private fun decodeUprightBitmap(context: Context, uri: Uri): Bitmap? {
        val orientation = context.contentResolver.openInputStream(uri)?.use { stream ->
            runCatching {
                ExifInterface(stream).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )
            }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)
        } ?: ExifInterface.ORIENTATION_NORMAL

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, bounds)
        }
        val maxDim = maxOf(bounds.outWidth, bounds.outHeight).coerceAtLeast(1)
        var sampleSize = 1
        // Keep up to ~2800px so decimal dots & tiny superscripts stay readable
        while (maxDim / sampleSize > 2800) {
            sampleSize *= 2
        }

        val decodeOpts = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val raw = context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOpts)
        } ?: return null

        val angle = when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90f
            ExifInterface.ORIENTATION_ROTATE_180 -> 180f
            ExifInterface.ORIENTATION_ROTATE_270 -> 270f
            else -> 0f
        }
        if (angle == 0f) return raw

        val matrix = Matrix().apply { postRotate(angle) }
        val rotated = Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, matrix, true)
        if (rotated != raw) raw.recycle()
        return rotated
    }
}
