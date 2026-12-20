package com.example.core.export

import android.content.Context
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import com.example.core.common.DateUtil
import com.example.core.common.LocalizationHelper
import com.example.core.common.MoneyFormatter
import com.example.domain.model.TransactionVoucher
import com.example.domain.model.VoucherDirection
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

data class TabularReportData(
    val title: String,
    val subtitle: String,
    val headers: List<String>,
    val rows: List<List<String>>,
    val footerSummary: List<Pair<String, String>> = emptyList()
)

enum class ExportFormat(val extension: String, val mimeType: String) {
    PDF("pdf", "application/pdf"),
    CSV("csv", "text/csv"),
    XLSX("xlsx", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
}

class ReportExportEngine(private val context: Context) {

    suspend fun export(
        report: TabularReportData,
        format: ExportFormat,
        baseFileName: String
    ): File = withContext(Dispatchers.IO) {
        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val safeName = baseFileName.replace(Regex("[^a-zA-Z0-9_-]"), "_")
        val file = File(exportDir, "${safeName}.${format.extension}")
        when (format) {
            ExportFormat.PDF -> writePdf(report, file)
            ExportFormat.CSV -> writeCsv(report, file)
            ExportFormat.XLSX -> writeXlsx(report, file)
        }
        file
    }

    fun buildVoucherShareText(
        voucher: TransactionVoucher,
        isBengali: Boolean,
        bengaliNumerals: Boolean
    ): String {
        val title = if (isBengali) voucher.titleBn else voucher.titleEn
        val formattedAmount = MoneyFormatter.formatBdt(
            amountPoisha = voucher.amountPoisha,
            showSign = voucher.direction == VoucherDirection.INFLOW,
            bengaliNumerals = bengaliNumerals
        )
        val statusStr = LocalizationHelper.voucherStatusLabel(voucher.statusLabel, isBengali)
        return buildString {
            appendLine("*${voucher.ownerBusinessName}*")
            if (voucher.ownerPhone.isNotBlank()) appendLine(voucher.ownerPhone)
            appendLine("--------------------")
            appendLine("$title ($statusStr)")
            appendLine("${if (isBengali) "নং" else "Ref"}: ${voucher.documentNumber} | ${if (isBengali) "তারিখ" else "Date"}: ${DateUtil.formatDisplayDate(voucher.transactionDateIso, isBengali = isBengali, bengaliNumerals = bengaliNumerals)}")
            appendLine("${if (isBengali) "পরিমাণ" else "Amount"}: $formattedAmount")
            voucher.tenantName?.let { t ->
                val mob = voucher.tenantMobile?.takeIf { it.isNotBlank() }?.let { " ($it)" } ?: ""
                appendLine("${if (isBengali) "ভাড়াটিয়া" else "Tenant"}: $t$mob")
            }
            val location = listOfNotNull(
                voucher.propertyName,
                voucher.unitNumber?.let { "${if (isBengali) "ইউনিট" else "Unit"} $it" }
            ).joinToString(" • ")
            if (location.isNotBlank()) {
                appendLine("${if (isBengali) "প্রপার্টি" else "Property"}: $location")
            }
            voucher.paymentMethod?.let { m ->
                appendLine("${if (isBengali) "মাধ্যম" else "Method"}: ${LocalizationHelper.paymentMethodLabel(m, isBengali)}")
            }
            voucher.referenceNumber?.takeIf { it != voucher.documentNumber }?.let { r ->
                appendLine("${if (isBengali) "রেফারেন্স/TrxID" else "Reference"}: $r")
            }
            if (voucher.description.isNotBlank()) {
                appendLine("${if (isBengali) "বিবরণ" else "Details"}: ${voucher.description}")
            }
            if (voucher.breakdownRows.isNotEmpty()) {
                appendLine("--------------------")
                voucher.breakdownRows.forEach { row ->
                    val lbl = if (isBengali) row.labelBn else row.labelEn
                    appendLine("$lbl: ${row.value}")
                }
            }
            appendLine("--------------------")
            appendLine(if (isBengali) "হিসাব (ডেবিট/ক্রেডিট):" else "Accounting (Dr/Cr):")
            voucher.journalLines.forEach { jl ->
                val side = if (jl.debitPoisha > 0L) {
                    if (isBengali) "ডেবিট" else "Dr"
                } else {
                    if (isBengali) "ক্রেডিট" else "Cr"
                }
                val accName = LocalizationHelper.accountName(jl.accountCode, jl.accountName, isBengali)
                val amt = MoneyFormatter.formatBdt(
                    if (jl.debitPoisha > 0L) jl.debitPoisha else jl.creditPoisha,
                    bengaliNumerals = bengaliNumerals
                )
                appendLine("  $side ${jl.accountCode} $accName: $amt")
            }
            voucher.notes?.let { n ->
                appendLine("${if (isBengali) "নোট" else "Notes"}: $n")
            }
            append("${if (isBengali) "এন্ট্রি" else "Journal"}: ${voucher.entryNumber} • ${if (isBengali) "রেন্টলেজার" else "RentLedger"}")
        }
    }

    suspend fun exportVoucherPdf(
        voucher: TransactionVoucher,
        isBengali: Boolean,
        bengaliNumerals: Boolean
    ): File = withContext(Dispatchers.IO) {
        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val safeDoc = voucher.documentNumber.replace(Regex("[^a-zA-Z0-9_-]"), "_")
        val file = File(exportDir, "RentLedger_${safeDoc}.pdf")
        writeVoucherPdf(voucher, file, isBengali, bengaliNumerals)
        file
    }

    suspend fun saveFileToUri(sourceFile: File, targetUri: Uri) = withContext(Dispatchers.IO) {
        context.contentResolver.openOutputStream(targetUri)?.use { out ->
            sourceFile.inputStream().use { input ->
                input.copyTo(out)
            }
        } ?: throw IllegalStateException("Unable to open destination file for export")
    }

    private fun writeVoucherPdf(
        voucher: TransactionVoucher,
        target: File,
        isBengali: Boolean,
        bengaliNumerals: Boolean
    ) {
        try {
            val doc = PdfDocument()
            val pageWidth = 595
            val pageHeight = 842
            val margin = 36f

            val headerBgPaint = Paint().apply { color = Color.parseColor("#640023") }
            val boxBgPaint = Paint().apply { color = Color.parseColor("#F8F4F5") }
            val borderPaint = Paint().apply {
                color = Color.parseColor("#DFD1D4")
                strokeWidth = 1f
                style = Paint.Style.STROKE
            }
            val dividerPaint = Paint().apply {
                color = Color.parseColor("#E5D9DB")
                strokeWidth = 1f
            }
            val whiteTitlePaint = Paint().apply {
                color = Color.WHITE
                textSize = 18f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val whiteSubPaint = Paint().apply {
                color = Color.parseColor("#F4DCE2")
                textSize = 10f
            }
            val sectionPaint = Paint().apply {
                color = Color.parseColor("#640023")
                textSize = 11f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val labelPaint = Paint().apply {
                color = Color.parseColor("#574144")
                textSize = 9.5f
            }
            val valuePaint = Paint().apply {
                color = Color.parseColor("#1A1C1B")
                textSize = 9.5f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val heroAmtPaint = Paint().apply {
                color = Color.parseColor("#640023")
                textSize = 20f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val footerPaint = Paint().apply {
                color = Color.parseColor("#6F6062")
                textSize = 8.5f
            }

            val page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, 1).create())
            val canvas = page.canvas

            // Header band
            canvas.drawRect(0f, 0f, pageWidth.toFloat(), 96f, headerBgPaint)
            canvas.drawText(truncateText(voucher.ownerBusinessName, 36), margin, 36f, whiteTitlePaint)
            val ownerLine = listOfNotNull(
                voucher.ownerName.takeIf { it.isNotBlank() },
                voucher.ownerPhone.takeIf { it.isNotBlank() }
            ).joinToString(" • ")
            if (ownerLine.isNotBlank()) {
                canvas.drawText(truncateText(ownerLine, 54), margin, 54f, whiteSubPaint)
            }
            if (voucher.ownerAddress.isNotBlank()) {
                canvas.drawText(truncateText(voucher.ownerAddress, 62), margin, 70f, whiteSubPaint)
            }
            val docLabel = "${voucher.documentNumber}  |  ${LocalizationHelper.voucherStatusLabel(voucher.statusLabel, isBengali)}"
            canvas.drawText(docLabel, pageWidth - margin - whiteSubPaint.measureText(docLabel), 36f, whiteSubPaint)
            val dateStr = DateUtil.formatDisplayDate(voucher.transactionDateIso, isBengali = isBengali, bengaliNumerals = bengaliNumerals)
            canvas.drawText(dateStr, pageWidth - margin - whiteSubPaint.measureText(dateStr), 54f, whiteSubPaint)

            var y = 122f
            val voucherTitle = if (isBengali) voucher.titleBn else voucher.titleEn
            canvas.drawText(voucherTitle, margin, y, sectionPaint)
            y += 10f

            // Hero Amount Box
            canvas.drawRect(margin, y, pageWidth - margin, y + 64f, boxBgPaint)
            canvas.drawRect(margin, y, pageWidth - margin, y + 64f, borderPaint)
            canvas.drawText(if (isBengali) "মোট পরিমাণ" else "TRANSACTION AMOUNT", margin + 14f, y + 20f, labelPaint)
            val amtText = MoneyFormatter.formatBdt(voucher.amountPoisha, bengaliNumerals = bengaliNumerals)
            canvas.drawText(amtText, margin + 14f, y + 46f, heroAmtPaint)
            val entryText = "${if (isBengali) "জার্নাল" else "Journal"}: ${voucher.entryNumber}"
            canvas.drawText(entryText, pageWidth - margin - 14f - labelPaint.measureText(entryText), y + 44f, labelPaint)
            y += 82f

            // Description
            if (voucher.description.isNotBlank()) {
                canvas.drawText(if (isBengali) "বিবরণ:" else "Description:", margin, y, labelPaint)
                canvas.drawText(truncateText(voucher.description, 68), margin + 96f, y, valuePaint)
                y += 18f
            }

            // Key Metadata
            val infoPairs = buildList {
                voucher.tenantName?.let { add((if (isBengali) "ভাড়াটিয়া" else "Tenant") to it) }
                voucher.tenantMobile?.takeIf { it.isNotBlank() }?.let { add((if (isBengali) "মোবাইল" else "Mobile") to it) }
                voucher.propertyName?.let { add((if (isBengali) "প্রপার্টি" else "Property") to it) }
                voucher.unitNumber?.let { add((if (isBengali) "ইউনিট" else "Unit") to it) }
                voucher.paymentMethod?.let { add((if (isBengali) "মাধ্যম" else "Method") to LocalizationHelper.paymentMethodLabel(it, isBengali)) }
                voucher.referenceNumber?.let { add((if (isBengali) "রেফারেন্স" else "Reference") to it) }
                voucher.metadataRows.forEach { row ->
                    add((if (isBengali) row.labelBn else row.labelEn) to row.value)
                }
                voucher.notes?.let { add((if (isBengali) "নোট" else "Notes") to it) }
            }

            if (infoPairs.isNotEmpty()) {
                y += 6f
                canvas.drawLine(margin, y, pageWidth - margin, y, dividerPaint)
                y += 18f
                canvas.drawText(if (isBengali) "লেনদেনের তথ্য" else "TRANSACTION DETAILS", margin, y, sectionPaint)
                y += 16f
                infoPairs.forEach { (k, v) ->
                    if (y < pageHeight - 160f) {
                        canvas.drawText(truncateText(k, 24), margin, y, labelPaint)
                        canvas.drawText(truncateText(v, 54), margin + 150f, y, valuePaint)
                        y += 16f
                    }
                }
            }

            if (voucher.breakdownRows.isNotEmpty()) {
                y += 6f
                canvas.drawLine(margin, y, pageWidth - margin, y, dividerPaint)
                y += 18f
                canvas.drawText(if (isBengali) "বিস্তারিত বিভাজন" else "ITEMIZED BREAKDOWN", margin, y, sectionPaint)
                y += 16f
                voucher.breakdownRows.forEach { row ->
                    if (y < pageHeight - 140f) {
                        val k = if (isBengali) row.labelBn else row.labelEn
                        canvas.drawText(truncateText(k, 42), margin, y, labelPaint)
                        val vText = truncateText(row.value, 28)
                        canvas.drawText(vText, pageWidth - margin - valuePaint.measureText(vText), y, valuePaint)
                        y += 16f
                    }
                }
            }

            // Double-Entry Ledger Table
            y += 10f
            canvas.drawLine(margin, y, pageWidth - margin, y, dividerPaint)
            y += 18f
            canvas.drawText(if (isBengali) "ডাবল-এন্ট্রি হিসাব (ডেবিট / ক্রেডিট)" else "DOUBLE-ENTRY ACCOUNTING BREAKDOWN", margin, y, sectionPaint)
            y += 16f

            val drColRight = pageWidth - margin - 105f
            val crColRight = pageWidth - margin
            canvas.drawText(if (isBengali) "হিসাব খাত" else "Account", margin, y, valuePaint)
            val drHdr = if (isBengali) "ডেবিট (Dr)" else "Debit (Dr)"
            val crHdr = if (isBengali) "ক্রেডিট (Cr)" else "Credit (Cr)"
            canvas.drawText(drHdr, drColRight - valuePaint.measureText(drHdr), y, valuePaint)
            canvas.drawText(crHdr, crColRight - valuePaint.measureText(crHdr), y, valuePaint)
            y += 6f
            canvas.drawLine(margin, y, pageWidth - margin, y, dividerPaint)
            y += 15f

            voucher.journalLines.forEach { jl ->
                if (y < pageHeight - 80f) {
                    val accName = LocalizationHelper.accountName(jl.accountCode, jl.accountName, isBengali)
                    val accStr = truncateText("${jl.accountCode} $accName", 40)
                    canvas.drawText(accStr, margin, y, labelPaint)
                    val drStr = if (jl.debitPoisha > 0L) MoneyFormatter.formatBdt(jl.debitPoisha, bengaliNumerals = bengaliNumerals) else "-"
                    val crStr = if (jl.creditPoisha > 0L) MoneyFormatter.formatBdt(jl.creditPoisha, bengaliNumerals = bengaliNumerals) else "-"
                    canvas.drawText(drStr, drColRight - labelPaint.measureText(drStr), y, labelPaint)
                    canvas.drawText(crStr, crColRight - labelPaint.measureText(crStr), y, labelPaint)
                    y += 16f
                }
            }

            canvas.drawLine(margin, y - 4f, pageWidth - margin, y - 4f, dividerPaint)
            y += 12f
            canvas.drawText(if (isBengali) "মোট (Dr == Cr)" else "Total (Balanced)", margin, y, valuePaint)
            val totDr = MoneyFormatter.formatBdt(voucher.totalDebitPoisha, bengaliNumerals = bengaliNumerals)
            val totCr = MoneyFormatter.formatBdt(voucher.totalCreditPoisha, bengaliNumerals = bengaliNumerals)
            canvas.drawText(totDr, drColRight - valuePaint.measureText(totDr), y, valuePaint)
            canvas.drawText(totCr, crColRight - valuePaint.measureText(totCr), y, valuePaint)

            // Footer
            val footerY = pageHeight - 32f
            canvas.drawLine(margin, footerY - 14f, pageWidth - margin, footerY - 14f, dividerPaint)
            val footerStr = if (isBengali) {
                "রেন্টলেজার দ্বারা অফলাইনে তৈরি • ${DateUtil.formatDisplayDate(DateUtil.todayIso(), isBengali = true, bengaliNumerals = bengaliNumerals)}"
            } else {
                "Generated offline by RentLedger • ${DateUtil.formatDisplayDate(DateUtil.todayIso(), isBengali = false, bengaliNumerals = bengaliNumerals)}"
            }
            canvas.drawText(
                footerStr,
                margin,
                footerY,
                footerPaint
            )

            doc.finishPage(page)
            FileOutputStream(target).use { doc.writeTo(it) }
            doc.close()
        } catch (_: Throwable) {
            val fallbackReport = TabularReportData(
                title = voucher.titleEn,
                subtitle = "${voucher.documentNumber} | ${voucher.transactionDateIso}",
                headers = listOf("Account", "Debit", "Credit"),
                rows = voucher.journalLines.map { jl ->
                    listOf(
                        "${jl.accountCode} ${jl.accountName}",
                        if (jl.debitPoisha > 0L) MoneyFormatter.formatBdt(jl.debitPoisha) else "-",
                        if (jl.creditPoisha > 0L) MoneyFormatter.formatBdt(jl.creditPoisha) else "-"
                    )
                },
                footerSummary = listOf(
                    "Amount" to MoneyFormatter.formatBdt(voucher.amountPoisha),
                    "Status" to voucher.statusLabel
                )
            )
            writeFallbackPdf(fallbackReport, target)
        }
    }

    private fun writePdf(report: TabularReportData, target: File) {
        try {
            val doc = PdfDocument()
            val pageWidth = 595
            val pageHeight = 842
            val margin = 36f
            val lineHeight = 20f

            val titlePaint = Paint().apply {
                color = Color.parseColor("#640023")
                textSize = 16f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val subPaint = Paint().apply {
                color = Color.parseColor("#574144")
                textSize = 10f
            }
            val headerPaint = Paint().apply {
                color = Color.parseColor("#1A1C1B")
                textSize = 9.5f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val cellPaint = Paint().apply {
                color = Color.parseColor("#1A1C1B")
                textSize = 9f
            }
            val linePaint = Paint().apply {
                color = Color.parseColor("#E5D9DB")
                strokeWidth = 1f
            }

            val colCount = report.headers.size.coerceAtLeast(1)
            val usableWidth = pageWidth - margin * 2f
            val colWidth = usableWidth / colCount
            val cellPadding = 4f
            val maxCellWidth = (colWidth - cellPadding * 2f).coerceAtLeast(24f)

            fun fitText(text: String, paint: Paint, maxPx: Float): String {
                if (paint.measureText(text) <= maxPx) return text
                val ellipsis = "…"
                val avail = (maxPx - paint.measureText(ellipsis)).coerceAtLeast(8f)
                val count = paint.breakText(text, true, avail, null)
                return if (count <= 0) ellipsis else text.take(count) + ellipsis
            }

            fun wrapTextLines(text: String, paint: Paint, maxPx: Float, maxLines: Int = 2): List<String> {
                if (text.isBlank()) return listOf("")
                val lines = mutableListOf<String>()
                var remaining = text
                while (remaining.isNotEmpty() && lines.size < maxLines) {
                    val count = paint.breakText(remaining, true, maxPx, null)
                    if (count <= 0) break
                    if (count >= remaining.length) {
                        lines.add(remaining)
                        remaining = ""
                    } else if (lines.size == maxLines - 1) {
                        lines.add(fitText(remaining, paint, maxPx))
                        remaining = ""
                    } else {
                        val breakIdx = remaining.lastIndexOf(' ', count - 1).takeIf { it > 0 } ?: count
                        lines.add(remaining.substring(0, breakIdx).trimEnd())
                        remaining = remaining.substring(breakIdx).trimStart()
                    }
                }
                return if (lines.isEmpty()) listOf(text) else lines
            }

            var pageNum = 1
            var page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
            var canvas = page.canvas
            var y = margin + 12f

            fun drawHeader() {
                canvas.drawText(fitText("RentLedger — ${report.title}", titlePaint, usableWidth), margin, y, titlePaint)
                y += 16f
                canvas.drawText(fitText("${report.subtitle}  |  Generated: ${DateUtil.todayIso()}", subPaint, usableWidth), margin, y, subPaint)
                y += 14f
                canvas.drawLine(margin, y, pageWidth - margin, y, linePaint)
                y += 16f
                report.headers.forEachIndexed { idx, h ->
                    val x = margin + idx * colWidth + cellPadding
                    canvas.drawText(fitText(h, headerPaint, maxCellWidth), x, y, headerPaint)
                }
                y += 8f
                canvas.drawLine(margin, y, pageWidth - margin, y, linePaint)
                y += 15f
            }

            drawHeader()

            for (row in report.rows) {
                val wrappedCells = row.map { cell -> wrapTextLines(cell, cellPaint, maxCellWidth, maxLines = 2) }
                val maxLinesInRow = wrappedCells.maxOfOrNull { it.size } ?: 1
                val rowHeight = maxLinesInRow * 12f + 8f

                if (y + rowHeight > pageHeight - margin - 28f) {
                    doc.finishPage(page)
                    pageNum++
                    page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
                    canvas = page.canvas
                    y = margin + 12f
                    drawHeader()
                }
                wrappedCells.forEachIndexed { idx, lines ->
                    if (idx < colCount) {
                        val x = margin + idx * colWidth + cellPadding
                        lines.forEachIndexed { lineIdx, line ->
                            canvas.drawText(line, x, y + lineIdx * 12f, cellPaint)
                        }
                    }
                }
                y += rowHeight
            }

            if (report.footerSummary.isNotEmpty()) {
                y += 6f
                canvas.drawLine(margin, y, pageWidth - margin, y, linePaint)
                y += 16f
                for ((k, v) in report.footerSummary) {
                    if (y > pageHeight - margin) {
                        doc.finishPage(page)
                        pageNum++
                        page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
                        canvas = page.canvas
                        y = margin + 16f
                    }
                    canvas.drawText(fitText("$k: $v", headerPaint, usableWidth), margin, y, headerPaint)
                    y += 16f
                }
            }

            doc.finishPage(page)
            FileOutputStream(target).use { doc.writeTo(it) }
            doc.close()
        } catch (_: Throwable) {
            writeFallbackPdf(report, target)
        }
    }

    private fun writeFallbackPdf(report: TabularReportData, target: File) {
        fun asciiSafe(s: String): String {
            val normalized = MoneyFormatter.toAsciiDigits(s)
                .replace("৳", "BDT ")
                .replace("•", "-")
                .replace("—", "-")
                .replace("→", "->")
            val sb = StringBuilder(normalized.length)
            for (ch in normalized) {
                when {
                    ch in ' '..'~' -> sb.append(ch)
                    ch == '\t' -> sb.append(' ')
                    else -> { /* omit unsupported glyphs for Type1 Helvetica fallback */ }
                }
            }
            return sb.toString().replace(Regex("\\s{2,}"), " ").trim()
        }
        fun pdfEsc(s: String): String = asciiSafe(s)
            .replace("\\", "\\\\")
            .replace("(", "\\(")
            .replace(")", "\\)")

        val lines = buildList {
            add("RentLedger - ${report.title}")
            add("${report.subtitle} | ${DateUtil.todayIso()}")
            add(report.headers.joinToString(" | "))
            report.rows.forEach { add(it.joinToString(" | ")) }
            report.footerSummary.forEach { (k, v) -> add("$k: $v") }
        }
        val streamContent = buildString {
            append("BT\n/F1 10 Tf\n36 780 Td\n")
            lines.take(44).forEach { line ->
                val escaped = pdfEsc(line).take(110)
                if (escaped.isNotBlank()) {
                    append("($escaped) Tj\n0 -15 Td\n")
                }
            }
            append("ET\n")
        }
        val obj1 = "1 0 obj\n<< /Type /Catalog /Pages 2 0 R >>\nendobj\n"
        val obj2 = "2 0 obj\n<< /Type /Pages /Kids [3 0 R] /Count 1 >>\nendobj\n"
        val obj3 = "3 0 obj\n<< /Type /Page /Parent 2 0 R /MediaBox [0 0 595 842] /Contents 4 0 R /Resources << /Font << /F1 5 0 R >> >> >>\nendobj\n"
        val obj4 = "4 0 obj\n<< /Length ${streamContent.toByteArray(Charsets.UTF_8).size} >>\nstream\n${streamContent}endstream\nendobj\n"
        val obj5 = "5 0 obj\n<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica >>\nendobj\n"

        val header = "%PDF-1.4\n"
        val objs = listOf(obj1, obj2, obj3, obj4, obj5)
        val offsets = mutableListOf<Int>()
        val sb = StringBuilder(header)
        for (o in objs) {
            offsets.add(sb.toString().toByteArray(Charsets.UTF_8).size)
            sb.append(o)
        }
        val xrefOffset = sb.toString().toByteArray(Charsets.UTF_8).size
        sb.append("xref\n0 ${objs.size + 1}\n0000000000 65535 f \n")
        offsets.forEach { off -> sb.append("%010d 00000 n \n".format(off)) }
        sb.append("trailer\n<< /Size ${objs.size + 1} /Root 1 0 R >>\nstartxref\n$xrefOffset\n%%EOF")
        target.writeText(sb.toString(), Charsets.UTF_8)
    }

    private fun writeCsv(report: TabularReportData, target: File) {
        val sb = StringBuilder()
        sb.append('\uFEFF') // UTF-8 BOM for Bengali & ৳ symbol compatibility
        sb.appendLine(report.headers.joinToString(",") { csvEscape(it) })
        for (row in report.rows) {
            sb.appendLine(row.joinToString(",") { csvEscape(it) })
        }
        if (report.footerSummary.isNotEmpty()) {
            sb.appendLine()
            for ((k, v) in report.footerSummary) {
                sb.appendLine("${csvEscape(k)},${csvEscape(v)}")
            }
        }
        target.writeText(sb.toString(), Charsets.UTF_8)
    }

    private fun writeXlsx(report: TabularReportData, target: File) {
        val allRows = buildList {
            add(listOf(report.title, report.subtitle))
            add(emptyList())
            add(report.headers)
            addAll(report.rows)
            if (report.footerSummary.isNotEmpty()) {
                add(emptyList())
                report.footerSummary.forEach { (k, v) -> add(listOf(k, v)) }
            }
        }

        val sharedStrings = mutableListOf<String>()
        val sharedMap = mutableMapOf<String, Int>()
        fun intern(s: String): Int = sharedMap.getOrPut(s) {
            sharedStrings.add(s)
            sharedStrings.lastIndex
        }

        fun parseNumericCell(raw: String): Double? {
            val cleaned = MoneyFormatter.toAsciiDigits(raw.trim())
            if (cleaned.isEmpty() || cleaned == "-") return null
            // Avoid turning phone numbers, dates, or account codes with leading zeros into numbers.
            if (cleaned.startsWith("0") && cleaned.length > 1 && !cleaned.startsWith("0.")) return null
            if (cleaned.contains("-") && !cleaned.startsWith("-") && !cleaned.startsWith("+-")) return null
            val candidate = cleaned
                .replace("৳", "")
                .replace("BDT", "", ignoreCase = true)
                .replace(",", "")
                .replace("+", "")
                .replace(" ", "")
                .trim()
            if (candidate.isEmpty()) return null
            if (!Regex("""^-?\d+(\.\d+)?$""").matches(candidate)) return null
            return candidate.toDoubleOrNull()
        }

        val sheetXml = buildString {
            append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
            append("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><sheetData>""")
            allRows.forEachIndexed { rIdx, row ->
                val rNum = rIdx + 1
                append("""<row r="$rNum">""")
                row.forEachIndexed { cIdx, cellVal ->
                    val ref = "${colLetters(cIdx)}$rNum"
                    val isDataOrFooter = rIdx >= 3
                    val numericVal = if (isDataOrFooter) parseNumericCell(cellVal) else null
                    if (numericVal != null) {
                        val numStr = if (numericVal == numericVal.toLong().toDouble()) {
                            numericVal.toLong().toString()
                        } else {
                            numericVal.toString()
                        }
                        append("""<c r="$ref"><v>$numStr</v></c>""")
                    } else {
                        val sIdx = intern(cellVal)
                        append("""<c r="$ref" t="s"><v>$sIdx</v></c>""")
                    }
                }
                append("</row>")
            }
            append("</sheetData></worksheet>")
        }

        val sstXml = buildString {
            append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
            append("""<sst xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" count="${sharedStrings.size}" uniqueCount="${sharedStrings.size}">""")
            for (s in sharedStrings) {
                append("<si><t>${xmlEscape(s)}</t></si>")
            }
            append("</sst>")
        }

        val contentTypes = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
  <Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
  <Override PartName="/xl/sharedStrings.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sharedStrings+xml"/>
</Types>"""

        val rootRels = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
</Relationships>"""

        val workbookXml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
  <sheets><sheet name="RentLedger" sheetId="1" r:id="rId1"/></sheets>
</workbook>"""

        val workbookRels = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>
  <Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/sharedStrings" Target="sharedStrings.xml"/>
</Relationships>"""

        ZipOutputStream(FileOutputStream(target)).use { zos ->
            fun addEntry(path: String, content: String) {
                zos.putNextEntry(ZipEntry(path))
                zos.write(content.toByteArray(Charsets.UTF_8))
                zos.closeEntry()
            }
            addEntry("[Content_Types].xml", contentTypes)
            addEntry("_rels/.rels", rootRels)
            addEntry("xl/workbook.xml", workbookXml)
            addEntry("xl/_rels/workbook.xml.rels", workbookRels)
            addEntry("xl/sharedStrings.xml", sstXml)
            addEntry("xl/worksheets/sheet1.xml", sheetXml)
        }
    }

    private fun csvEscape(value: String): String {
        val needsQuotes = value.contains(',') || value.contains('"') || value.contains('\n') || value.contains('\r')
        val escaped = value.replace("\"", "\"\"")
        return if (needsQuotes) "\"$escaped\"" else escaped
    }

    private fun xmlEscape(value: String): String = value
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "&apos;")

    private fun colLetters(index: Int): String {
        var n = index
        val sb = StringBuilder()
        while (n >= 0) {
            sb.insert(0, ('A' + (n % 26)))
            n = n / 26 - 1
        }
        return sb.toString()
    }

    private fun truncateText(text: String, maxChars: Int): String =
        if (text.length <= maxChars) text else text.take(maxChars - 1) + "…"
}
