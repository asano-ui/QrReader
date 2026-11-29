package com.example.qrreader

import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.widget.Toast
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object PdfExporter {

    fun exportAndShare(context: Context, records: List<TransactionRecord>) {
        if (records.isEmpty()) {
            Toast.makeText(context, "Tiada rekod untuk dieksport ke PDF", Toast.LENGTH_SHORT).show()
            return
        }

        val pdfDocument = PdfDocument()
        val pageWidth = 595 // A4 width in points
        val pageHeight = 842 // A4 height in points

        val titlePaint = Paint().apply {
            color = Color.parseColor("#1E201D")
            textSize = 20f
            isFakeBoldText = true
        }
        val headerPaint = Paint().apply {
            color = Color.parseColor("#1E201D")
            textSize = 11f
            isFakeBoldText = true
        }
        val textPaint = Paint().apply {
            color = Color.parseColor("#1E201D")
            textSize = 10.5f
        }
        val subPaint = Paint().apply {
            color = Color.parseColor("#686D67")
            textSize = 10f
        }
        val limeBgPaint = Paint().apply {
            color = Color.parseColor("#C6F806")
        }
        val linePaint = Paint().apply {
            color = Color.parseColor("#CCCCCC")
            strokeWidth = 1f
        }

        var pageNumber = 1
        var pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create()
        var page = pdfDocument.startPage(pageInfo)
        var canvas: Canvas = page.canvas

        val generatedDate = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault()).format(Date())
        val totalSum = records.sumOf { it.amount }

        fun drawPageHeader(c: Canvas, isFirstPage: Boolean) {
            c.drawRect(36f, 36f, pageWidth - 36f, 82f, limeBgPaint)
            c.drawText("LAPORAN TRANSAKSI - QR READER", 48f, 65f, titlePaint)

            var startY = 105f
            if (isFirstPage) {
                c.drawText("Tarikh Dijana: $generatedDate", 40f, startY, subPaint)
                c.drawText(
                    String.format(Locale.US, "Jumlah Keseluruhan (%d transaksi): RM %,.2f", records.size, totalSum),
                    40f,
                    startY + 18f,
                    headerPaint
                )
                startY += 42f
            }

            // Table Header
            c.drawLine(36f, startY - 14f, pageWidth - 36f, startY - 14f, linePaint)
            c.drawText("No.", 40f, startY, headerPaint)
            c.drawText("Tarikh & Masa", 75f, startY, headerPaint)
            c.drawText("Sumber", 195f, startY, headerPaint)
            c.drawText("No. Rujukan", 310f, startY, headerPaint)
            c.drawText("Amaun (RM)", 465f, startY, headerPaint)
            c.drawLine(36f, startY + 8f, pageWidth - 36f, startY + 8f, linePaint)
        }

        drawPageHeader(canvas, true)
        var yPos = 172f

        records.forEachIndexed { index, record ->
            if (yPos > pageHeight - 60f) {
                pdfDocument.finishPage(page)
                pageNumber++
                pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create()
                page = pdfDocument.startPage(pageInfo)
                canvas = page.canvas
                drawPageHeader(canvas, false)
                yPos = 130f
            }

            canvas.drawText("${index + 1}", 40f, yPos, textPaint)
            canvas.drawText("${record.dateText} ${record.timeText}", 75f, yPos, textPaint)
            canvas.drawText(record.sourceApp, 195f, yPos, textPaint)
            canvas.drawText(record.referenceNo, 310f, yPos, textPaint)
            canvas.drawText(String.format(Locale.US, "%,.2f", record.amount), 465f, yPos, headerPaint)

            canvas.drawLine(36f, yPos + 7f, pageWidth - 36f, yPos + 7f, linePaint)
            yPos += 24f
        }

        pdfDocument.finishPage(page)

        try {
            val pdfDir = File(context.cacheDir, "pdfs")
            if (!pdfDir.exists()) pdfDir.mkdirs()

            val fileStamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.getDefault()).format(Date())
            val pdfFile = File(pdfDir, "Rekod_QR_Reader_$fileStamp.pdf")

            FileOutputStream(pdfFile).use { out ->
                pdfDocument.writeTo(out)
            }
            pdfDocument.close()

            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                pdfFile
            )

            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "Laporan Transaksi QR Reader")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }

            context.startActivity(Intent.createChooser(shareIntent, "Simpan atau Kongsi PDF"))
        } catch (e: Exception) {
            pdfDocument.close()
            Toast.makeText(context, "Gagal menjana PDF: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }
}
