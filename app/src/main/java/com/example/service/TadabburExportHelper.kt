package com.example.service

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Zero-Permission Native PDF & Formatted Text Backup Exporter for Tadabbur Reflections.
 * Writes PDF directly into `context.cacheDir/exports/` and shares via FileProvider.
 */
object TadabburExportHelper {

    fun buildFormattedTextBackup(notes: List<LocalTadabburEntry>): String {
        val dateNow = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date())
        if (notes.isEmpty()) {
            return "دفتر خواطر وتدبرات سَدْف — لا توجد ملاحظات محفوظة حتى الآن ($dateNow)."
        }
        return buildString {
            appendLine("══════════════════════════════════")
            appendLine("📖 دفتر خواطر وتدبرات سَدْف الإسلامي")
            appendLine("تاريخ النسخ الاحتياطي: $dateNow")
            appendLine("عدد الخواطر: ${notes.size}")
            appendLine("══════════════════════════════════")
            appendLine()
            notes.forEachIndexed { idx, entry ->
                appendLine("${idx + 1}. ${entry.referenceTitle}  [${entry.tag}]")
                if (entry.dateFormatted.isNotBlank()) {
                    appendLine("   التاريخ: ${entry.dateFormatted}")
                }
                appendLine("   ${entry.noteText}")
                appendLine("──────────────────────────────────")
            }
        }.trim()
    }

    fun shareFormattedTextBackup(context: Context, notes: List<LocalTadabburEntry>): Result<Unit> {
        return runCatching {
            val content = buildFormattedTextBackup(notes)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, "نسخة احتياطية — دفتر تدبرات سَدْف")
                putExtra(Intent.EXTRA_TEXT, content)
            }
            context.startActivity(Intent.createChooser(intent, "مشاركة أو حفظ النسخة النصية"))
        }
    }

    fun exportAndSharePdf(context: Context, notes: List<LocalTadabburEntry>): Result<File> {
        return runCatching {
            val pdf = PdfDocument()
            val pageWidth = 595 // A4 pt width
            val pageHeight = 842 // A4 pt height
            val margin = 42
            val contentWidth = pageWidth - (margin * 2)

            val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#0F5132")
                textSize = 20f
                textAlign = Paint.Align.RIGHT
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val subHeaderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#6B7280")
                textSize = 11f
                textAlign = Paint.Align.RIGHT
            }
            val dividerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#D4AF37")
                strokeWidth = 1.5f
            }
            val noteTitlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#0F5132")
                textSize = 13.5f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val noteBodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#1F2937")
                textSize = 12f
            }

            var pageNum = 1
            var page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
            var canvas = page.canvas
            var y = margin + 10f

            fun drawHeader() {
                canvas.drawText("دفتر خواطر وتدبرات سَدْف الإسلامي", (pageWidth - margin).toFloat(), y + 16f, headerPaint)
                y += 28f
                val dateLabel = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
                canvas.drawText("عدد الخواطر: ${notes.size}  •  تاريخ التصدير: $dateLabel", (pageWidth - margin).toFloat(), y + 10f, subHeaderPaint)
                y += 18f
                canvas.drawLine(margin.toFloat(), y, (pageWidth - margin).toFloat(), y, dividerPaint)
                y += 18f
            }

            drawHeader()

            if (notes.isEmpty()) {
                val emptyLayout = StaticLayout.Builder
                    .obtain("لا توجد خواطر تدبرية محفوظة حتى الآن.", 0, "لا توجد خواطر تدبرية محفوظة حتى الآن.".length, noteBodyPaint, contentWidth)
                    .setAlignment(Layout.Alignment.ALIGN_OPPOSITE)
                    .build()
                canvas.save()
                canvas.translate(margin.toFloat(), y)
                emptyLayout.draw(canvas)
                canvas.restore()
            } else {
                notes.forEachIndexed { index, entry ->
                    val titleStr = "${index + 1}. ${entry.referenceTitle}  (${entry.tag} • ${entry.dateFormatted})"
                    val titleLayout = StaticLayout.Builder
                        .obtain(titleStr, 0, titleStr.length, noteTitlePaint, contentWidth)
                        .setAlignment(Layout.Alignment.ALIGN_OPPOSITE)
                        .build()
                    val bodyLayout = StaticLayout.Builder
                        .obtain(entry.noteText, 0, entry.noteText.length, noteBodyPaint, contentWidth)
                        .setAlignment(Layout.Alignment.ALIGN_OPPOSITE)
                        .build()

                    val blockHeight = titleLayout.height + bodyLayout.height + 24f
                    if (y + blockHeight > pageHeight - margin) {
                        pdf.finishPage(page)
                        pageNum += 1
                        page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
                        canvas = page.canvas
                        y = margin.toFloat()
                    }

                    canvas.save()
                    canvas.translate(margin.toFloat(), y)
                    titleLayout.draw(canvas)
                    canvas.translate(0f, titleLayout.height + 4f)
                    bodyLayout.draw(canvas)
                    canvas.restore()

                    y += titleLayout.height + bodyLayout.height + 14f
                    canvas.drawLine(margin.toFloat(), y, (pageWidth - margin).toFloat(), y, dividerPaint)
                    y += 12f
                }
            }

            pdf.finishPage(page)

            val outDir = File(context.cacheDir, "exports").apply { mkdirs() }
            val pdfFile = File(outDir, "sadaf_tadabbur_backup.pdf")
            FileOutputStream(pdfFile).use { out ->
                pdf.writeTo(out)
            }
            pdf.close()

            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", pdfFile)
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "دفتر تدبرات سَدْف (PDF)")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(shareIntent, "مشاركة أو حفظ ملف PDF"))
            pdfFile
        }
    }
}
