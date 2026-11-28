package com.example.util

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import java.io.File
import java.io.FileOutputStream

object QrCodeGenerator {

    fun generateQrBitmap(content: String, sizePx: Int = 720): Bitmap {
        val hints = mapOf(
            EncodeHintType.MARGIN to 4,
            EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M
        )
        val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, 0, 0, hints)
        val matrixWidth = matrix.width
        val matrixHeight = matrix.height
        val moduleSize = (sizePx / maxOf(matrixWidth, matrixHeight)).coerceAtLeast(1)
        val drawnWidth = matrixWidth * moduleSize
        val drawnHeight = matrixHeight * moduleSize
        val finalSize = maxOf(sizePx, maxOf(drawnWidth, drawnHeight))
        val offsetX = (finalSize - drawnWidth) / 2
        val offsetY = (finalSize - drawnHeight) / 2

        val bitmap = Bitmap.createBitmap(finalSize, finalSize, Bitmap.Config.ARGB_8888)
        val darkColor = 0xFF000000.toInt()
        val lightColor = 0xFFFFFFFF.toInt()
        val pixels = IntArray(finalSize * finalSize) { lightColor }

        for (my in 0 until matrixHeight) {
            for (mx in 0 until matrixWidth) {
                if (matrix.get(mx, my)) {
                    val startX = offsetX + mx * moduleSize
                    val startY = offsetY + my * moduleSize
                    for (py in startY until (startY + moduleSize)) {
                        val rowOffset = py * finalSize
                        for (px in startX until (startX + moduleSize)) {
                            pixels[rowOffset + px] = darkColor
                        }
                    }
                }
            }
        }
        bitmap.setPixels(pixels, 0, finalSize, 0, 0, finalSize, finalSize)
        return bitmap
    }

    fun generateQrSvg(content: String, sizePx: Int = 512): String {
        val hints = mapOf(
            EncodeHintType.MARGIN to 4,
            EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M
        )
        val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, 0, 0, hints)
        val w = matrix.width
        val h = matrix.height
        val pathData = buildString {
            for (y in 0 until h) {
                for (x in 0 until w) {
                    if (matrix.get(x, y)) {
                        append("M${x},${y}h1v1h-1z")
                    }
                }
            }
        }
        return """
            <svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 $w $h" width="$sizePx" height="$sizePx" shape-rendering="crispEdges">
              <rect width="$w" height="$h" fill="#FFFFFF"/>
              <path d="$pathData" fill="#000000"/>
            </svg>
        """.trimIndent()
    }

    fun generatePrintablePoster(pgName: String, qrUrl: String): Bitmap {
        val width = 1080
        val height = 1440
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        // Clean White UI background
        canvas.drawColor(0xFFFFFFFF.toInt())

        // Top forest header banner
        val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF173B2E.toInt() }
        canvas.drawRect(0f, 0f, width.toFloat(), 250f, headerPaint)

        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFD8E6DF.toInt()
            textSize = 32f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            letterSpacing = 0.12f
        }
        canvas.drawText("VISITOR REGISTRATION", width / 2f, 92f, labelPaint)

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFFFFFFF.toInt()
            textSize = 54f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        canvas.drawText(pgName.take(28), width / 2f, 172f, titlePaint)

        // White QR Card with subtle hairline border
        val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFFFFF.toInt() }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFE5E7EB.toInt()
            style = Paint.Style.STROKE
            strokeWidth = 4f
        }
        val cardRect = RectF(110f, 320f, 970f, 1180f)
        canvas.drawRoundRect(cardRect, 40f, 40f, cardPaint)
        canvas.drawRoundRect(cardRect, 40f, 40f, borderPaint)

        val qrBitmap = generateQrBitmap(qrUrl, 720)
        val qrPaint = Paint().apply { isFilterBitmap = false }
        val qrLeft = (width - qrBitmap.width) / 2f
        val qrTop = 380f
        canvas.drawBitmap(qrBitmap, qrLeft, qrTop, qrPaint)

        val scanTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF111827.toInt()
            textSize = 42f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        canvas.drawText("SCAN TO REGISTER VISIT", width / 2f, 1146f, scanTextPaint)

        val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF6B7280.toInt()
            textSize = 30f
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("No login required • Opens Visitor Registration", width / 2f, 1280f, footerPaint)
        canvas.drawText("Permanent Entrance QR • Scan with Google Lens or Camera", width / 2f, 1340f, footerPaint)

        return bitmap
    }

    fun savePureQrToGallery(context: Context, qrUrl: String, pgName: String): Result<String> {
        val pureBitmap = generateQrBitmap(qrUrl, 800)
        return saveBitmapToGallery(
            context = context,
            bitmap = pureBitmap,
            filePrefix = "${pgName}_qr_code"
        )
    }

    fun savePosterToGallery(context: Context, bitmap: Bitmap, pgName: String): Result<String> {
        return saveBitmapToGallery(
            context = context,
            bitmap = bitmap,
            filePrefix = "${pgName}_entrance_qr_poster"
        )
    }

    private fun saveBitmapToGallery(
        context: Context,
        bitmap: Bitmap,
        filePrefix: String
    ): Result<String> {
        return try {
            val safePrefix = filePrefix.lowercase()
                .replace(Regex("[^a-z0-9]+"), "_")
                .trim('_')
                .ifEmpty { "pg_qr" }
            val filename = "${safePrefix}_${System.currentTimeMillis()}.png"

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, filename)
                    put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                    put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/PG Visitor Register")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
                val resolver = context.contentResolver
                val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                    ?: return Result.failure(IllegalStateException("Unable to create image entry"))
                resolver.openOutputStream(uri)?.use { out ->
                    bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                    out.flush()
                } ?: return Result.failure(IllegalStateException("Unable to open image output stream"))
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
                Result.success("Saved PNG to Pictures/PG Visitor Register/$filename")
            } else {
                val dir = File(context.getExternalFilesDir(Environment.DIRECTORY_PICTURES), "PG Visitor Register")
                if (!dir.exists()) dir.mkdirs()
                val file = File(dir, filename)
                FileOutputStream(file).use { out ->
                    bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                    out.flush()
                }
                MediaScannerConnection.scanFile(context, arrayOf(file.absolutePath), arrayOf("image/png"), null)
                Result.success("Saved PNG to ${file.absolutePath}")
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun getShareablePosterUri(context: Context, bitmap: Bitmap): Result<Uri> {
        return try {
            val exportDir = File(context.cacheDir, "exports")
            if (!exportDir.exists()) exportDir.mkdirs()
            val file = File(exportDir, "pg_entrance_qr_poster.png")
            FileOutputStream(file).use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            Result.success(uri)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun getShareableSvgUri(context: Context, qrUrl: String): Result<Uri> {
        return try {
            val exportDir = File(context.cacheDir, "exports")
            if (!exportDir.exists()) exportDir.mkdirs()
            val file = File(exportDir, "pg_entrance_qr.svg")
            file.writeText(generateQrSvg(qrUrl), Charsets.UTF_8)
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            Result.success(uri)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
