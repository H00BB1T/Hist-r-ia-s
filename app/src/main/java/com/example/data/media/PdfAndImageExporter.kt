package com.example.data.media

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import com.example.domain.model.ExportPageFormat
import com.example.domain.model.Story
import com.example.domain.service.StoryExporter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

class PdfAndImageExporter(private val context: Context) : StoryExporter {

    override suspend fun exportStoryPdf(
        story: Story,
        format: ExportPageFormat,
        printOptimized: Boolean
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val exportDir = File(context.filesDir, "exports")
            if (!exportDir.exists()) exportDir.mkdirs()

            val safeName = story.title.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(40).ifBlank { "historia" }
            val pdfFile = File(exportDir, "${safeName}_${format.name.lowercase()}.pdf")

            val document = PdfDocument()
            val width = format.widthPt
            val height = format.heightPt

            // Page 1: Cover
            val coverInfo = PdfDocument.PageInfo.Builder(width, height, 1).create()
            val coverPage = document.startPage(coverInfo)
            drawCoverPage(coverPage.canvas, width, height, story, printOptimized)
            document.finishPage(coverPage)

            // Chapter Pages (auto-paginate if long text overflows)
            var currentPageNum = 2
            story.chapters.forEachIndexed { index, chapterText ->
                val imagePath = story.imagePaths.getOrNull(index)
                currentPageNum = drawChapterPages(
                    document = document,
                    width = width,
                    height = height,
                    chapterIndex = index,
                    chapterText = chapterText,
                    imagePath = imagePath,
                    startingPageNumber = currentPageNum,
                    printOptimized = printOptimized
                )
            }

            FileOutputStream(pdfFile).use { out ->
                document.writeTo(out)
            }
            document.close()
            pdfFile
        }
    }

    override suspend fun exportIllustrationPng(
        storyTitle: String,
        imagePath: String,
        chapterIndex: Int
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val src = File(imagePath)
            require(src.exists()) { "Ilustração não encontrada para exportação." }
            val exportDir = File(context.filesDir, "exports")
            if (!exportDir.exists()) exportDir.mkdirs()
            val safeName = storyTitle.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(32).ifBlank { "ilustracao" }
            val dest = File(exportDir, "${safeName}_cap_${chapterIndex + 1}.png")
            src.copyTo(dest, overwrite = true)
            dest
        }
    }

    override suspend fun exportCoverPng(
        storyTitle: String,
        coverPath: String
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val src = File(coverPath)
            require(src.exists()) { "Capa personalizada não encontrada para exportação." }
            val exportDir = File(context.filesDir, "exports")
            if (!exportDir.exists()) exportDir.mkdirs()
            val safeName = storyTitle.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(32).ifBlank { "capa" }
            val dest = File(exportDir, "${safeName}_capa.png")
            src.copyTo(dest, overwrite = true)
            dest
        }
    }

    override fun shareFile(file: File, mimeType: String, title: String) {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, title)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val chooser = Intent.createChooser(intent, title).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }

    override fun shareText(title: String, body: String) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, title)
            putExtra(Intent.EXTRA_TEXT, body)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val chooser = Intent.createChooser(intent, title).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }

    private fun drawCoverPage(
        canvas: Canvas,
        width: Int,
        height: Int,
        story: Story,
        printOptimized: Boolean
    ) {
        val bgColor = if (printOptimized) Color.WHITE else Color.rgb(255, 251, 244)
        canvas.drawColor(bgColor)

        val borderPaint = Paint().apply {
            color = Color.rgb(61, 52, 131)
            style = Paint.Style.STROKE
            strokeWidth = 6f
        }
        canvas.drawRect(28f, 28f, width - 28f, height - 28f, borderPaint)

        val titlePaint = TextPaint().apply {
            color = Color.rgb(61, 52, 131)
            textSize = 28f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val titleLayout = StaticLayout.Builder
            .obtain(story.title, 0, story.title.length, titlePaint, width - 100)
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
            .build()
        canvas.save()
        canvas.translate(50f, 70f)
        titleLayout.draw(canvas)
        canvas.restore()

        var cursorY = 70f + titleLayout.height + 24f

        val coverPath = story.effectiveCoverPath
        if (coverPath != null) {
            val bitmap = decodeScaledBitmap(coverPath, width - 120, (height * 0.45f).toInt())
            if (bitmap != null) {
                val left = (width - bitmap.width) / 2
                canvas.drawBitmap(
                    bitmap,
                    null,
                    Rect(left, cursorY.toInt(), left + bitmap.width, cursorY.toInt() + bitmap.height),
                    null
                )
                cursorY += bitmap.height + 24f
                bitmap.recycle()
            }
        }

        val metaPaint = TextPaint().apply {
            color = Color.rgb(93, 87, 107)
            textSize = 15f
            isAntiAlias = true
        }
        val summaryLayout = StaticLayout.Builder
            .obtain(story.summary, 0, story.summary.length, metaPaint, width - 100)
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
            .build()
        canvas.save()
        canvas.translate(50f, cursorY)
        summaryLayout.draw(canvas)
        canvas.restore()

        val footerPaint = Paint().apply {
            color = Color.rgb(224, 116, 58)
            textSize = 13f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        canvas.drawText(
            "Histór'IA's • ${story.genre} • ${story.ageGroupEnum.labelPt}",
            width / 2f,
            height - 48f,
            footerPaint
        )
    }

    private fun drawChapterPages(
        document: PdfDocument,
        width: Int,
        height: Int,
        chapterIndex: Int,
        chapterText: String,
        imagePath: String?,
        startingPageNumber: Int,
        printOptimized: Boolean
    ): Int {
        val bodyPaint = TextPaint().apply {
            color = Color.rgb(31, 28, 44)
            textSize = 15f
            isAntiAlias = true
        }
        val fullLayout = StaticLayout.Builder
            .obtain(chapterText, 0, chapterText.length, bodyPaint, width - 96)
            .setLineSpacing(4f, 1.25f)
            .build()

        var lineIndex = 0
        var pageNum = startingPageNumber
        var isFirstChapterPage = true

        do {
            val info = PdfDocument.PageInfo.Builder(width, height, pageNum).create()
            val page = document.startPage(info)
            val canvas = page.canvas
            canvas.drawColor(if (printOptimized) Color.WHITE else Color.rgb(255, 251, 244))

            val headerPaint = Paint().apply {
                color = Color.rgb(224, 116, 58)
                textSize = 14f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                isAntiAlias = true
            }
            val headerLabel = if (isFirstChapterPage) {
                "Capítulo ${chapterIndex + 1}"
            } else {
                "Capítulo ${chapterIndex + 1} (continuação)"
            }
            canvas.drawText(headerLabel, 48f, 54f, headerPaint)

            var contentY = 74f
            if (isFirstChapterPage && !imagePath.isNullOrBlank()) {
                val bitmap = decodeScaledBitmap(imagePath, width - 96, (height * 0.36f).toInt())
                if (bitmap != null) {
                    val left = (width - bitmap.width) / 2
                    canvas.drawBitmap(
                        bitmap,
                        null,
                        Rect(left, contentY.toInt(), left + bitmap.width, contentY.toInt() + bitmap.height),
                        null
                    )
                    contentY += bitmap.height + 20f
                    bitmap.recycle()
                }
            }

            val bottomLimit = height - 56f
            var drawY = contentY
            while (lineIndex < fullLayout.lineCount) {
                val lineHeight = fullLayout.getLineBottom(lineIndex) - fullLayout.getLineTop(lineIndex)
                if (drawY + lineHeight > bottomLimit && drawY > contentY) {
                    break
                }
                val start = fullLayout.getLineStart(lineIndex)
                val end = fullLayout.getLineEnd(lineIndex)
                val baseline = drawY - fullLayout.getLineAscent(lineIndex)
                canvas.drawText(chapterText, start, end, 48f, baseline, bodyPaint)
                drawY += lineHeight
                lineIndex++
            }

            val pagePaint = Paint().apply {
                color = Color.rgb(120, 115, 130)
                textSize = 12f
                textAlign = Paint.Align.CENTER
                isAntiAlias = true
            }
            canvas.drawText("Página $pageNum", width / 2f, height - 30f, pagePaint)
            document.finishPage(page)

            isFirstChapterPage = false
            pageNum++
        } while (lineIndex < fullLayout.lineCount)

        return pageNum
    }

    private fun decodeScaledBitmap(path: String, maxWidth: Int, maxHeight: Int): Bitmap? {
        val file = File(path)
        if (!file.exists()) return null
        val original = BitmapFactory.decodeFile(path) ?: return null
        val ratio = minOf(
            maxWidth.toFloat() / original.width.coerceAtLeast(1),
            maxHeight.toFloat() / original.height.coerceAtLeast(1),
            1f
        )
        val targetW = (original.width * ratio).toInt().coerceAtLeast(1)
        val targetH = (original.height * ratio).toInt().coerceAtLeast(1)
        val scaled = Bitmap.createScaledBitmap(original, targetW, targetH, true)
        if (scaled != original) original.recycle()
        return scaled
    }
}
