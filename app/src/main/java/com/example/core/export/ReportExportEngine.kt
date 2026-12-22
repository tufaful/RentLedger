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
            showSign = false,
            bengaliNumerals = bengaliNumerals
        )
        val statusStr = LocalizationHelper.customerVoucherStatusLabel(voucher.statusLabel, voucher.kind, isBengali)
        return buildString {
            appendLine("*${voucher.ownerBusinessName}*")
            if (voucher.ownerPhone.isNotBlank()) appendLine(voucher.ownerPhone)
            if (voucher.ownerAddress.isNotBlank()) appendLine(voucher.ownerAddress)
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
                appendLine("${if (isBengali) "রেফারেন্স/TrxID" else "Reference / TrxID"}: $r")
            }
            voucher.metadataRows
                .filterNot { it.labelEn.equals("Receipt No", ignoreCase = true) || it.labelEn.equals("Original Entry", ignoreCase = true) }
                .forEach { row ->
                    val lbl = if (isBengali) row.labelBn else row.labelEn
                    appendLine("$lbl: ${row.value}")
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
            append(
                if (isBengali) {
                    "ইস্যুকারী: ${voucher.ownerBusinessName}"
                } else {
                    "Issued by ${voucher.ownerBusinessName}"
                }
            )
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

    private fun fitTextToWidth(text: String, paint: Paint, maxPx: Float): String {
        if (text.isEmpty() || paint.measureText(text) <= maxPx) return text
        val ellipsis = "…"
        val avail = (maxPx - paint.measureText(ellipsis)).coerceAtLeast(8f)
        val count = paint.breakText(text, true, avail, null)
        return if (count <= 0) ellipsis else text.take(count) + ellipsis
    }

    private fun wrapTextToLines(
        text: String,
        paint: Paint,
        maxPx: Float,
        maxLines: Int = 4
    ): List<String> {
        if (text.isBlank()) return emptyList()
        val lines = mutableListOf<String>()
        var remaining = text.trim()
        while (remaining.isNotEmpty() && lines.size < maxLines) {
            val count = paint.breakText(remaining, true, maxPx, null)
            if (count <= 0) break
            if (count >= remaining.length) {
                lines.add(remaining)
                remaining = ""
            } else if (lines.size == maxLines - 1) {
                lines.add(fitTextToWidth(remaining, paint, maxPx))
                remaining = ""
            } else {
                val breakIdx = remaining.lastIndexOf(' ', count - 1).takeIf { it > 0 } ?: count
                lines.add(remaining.substring(0, breakIdx).trimEnd())
                remaining = remaining.substring(breakIdx).trimStart()
            }
        }
        return if (lines.isEmpty()) listOf(fitTextToWidth(text, paint, maxPx)) else lines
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
            val usableWidth = pageWidth - margin * 2f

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
                textSize = 16.5f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val whiteSubPaint = Paint().apply {
                color = Color.parseColor("#F4DCE2")
                textSize = 9.5f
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
                textSize = 19f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val footerPaint = Paint().apply {
                color = Color.parseColor("#6F6062")
                textSize = 8.5f
            }

            val customerStatus = LocalizationHelper.customerVoucherStatusLabel(voucher.statusLabel, voucher.kind, isBengali)
            val dateStr = DateUtil.formatDisplayDate(voucher.transactionDateIso, isBengali = isBengali, bengaliNumerals = bengaliNumerals)
            val todayFormatted = DateUtil.formatDisplayDate(DateUtil.todayIso(), isBengali = isBengali, bengaliNumerals = bengaliNumerals)
            val footerReservedTop = pageHeight - 48f

            var pageNum = 1
            var page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
            var canvas = page.canvas

            fun drawVoucherFooter(c: android.graphics.Canvas, currentPage: Int) {
                val footerY = pageHeight - 28f
                c.drawLine(margin, footerY - 14f, pageWidth - margin, footerY - 14f, dividerPaint)
                val baseFooter = if (isBengali) {
                    "ইস্যুকারী: ${voucher.ownerBusinessName} • $todayFormatted"
                } else {
                    "Issued by ${voucher.ownerBusinessName} • $todayFormatted"
                }
                val pageTag = if (currentPage > 1) " ($currentPage)" else ""
                val footerStr = fitTextToWidth(baseFooter + pageTag, footerPaint, usableWidth)
                c.drawText(footerStr, margin, footerY, footerPaint)
            }

            fun startNextVoucherPage(): Float {
                drawVoucherFooter(canvas, pageNum)
                doc.finishPage(page)
                pageNum++
                page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
                canvas = page.canvas
                canvas.drawRect(0f, 0f, pageWidth.toFloat(), 48f, headerBgPaint)
                val contLeft = fitTextToWidth(voucher.ownerBusinessName, whiteSubPaint, usableWidth * 0.58f)
                val contRight = fitTextToWidth("${voucher.documentNumber} • $customerStatus", whiteSubPaint, usableWidth * 0.40f)
                canvas.drawText(contLeft, margin, 29f, whiteSubPaint)
                canvas.drawText(contRight, pageWidth - margin - whiteSubPaint.measureText(contRight), 29f, whiteSubPaint)
                return 70f
            }

            // First-page header band with non-overlapping left & right columns
            val leftColWidth = usableWidth * 0.57f
            val rightColWidth = usableWidth * 0.39f
            val bizLines = wrapTextToLines(voucher.ownerBusinessName, whiteTitlePaint, leftColWidth, maxLines = 2)
            val ownerLine = listOfNotNull(
                voucher.ownerName.takeIf { it.isNotBlank() },
                voucher.ownerPhone.takeIf { it.isNotBlank() }
            ).joinToString(" • ")
            val ownerSubLines = wrapTextToLines(ownerLine, whiteSubPaint, leftColWidth, maxLines = 2)
            val addrLines = wrapTextToLines(voucher.ownerAddress, whiteSubPaint, leftColWidth, maxLines = 2)

            val docLine = fitTextToWidth(voucher.documentNumber, whiteSubPaint, rightColWidth)
            val statusHeaderLine = fitTextToWidth(customerStatus, whiteSubPaint, rightColWidth)
            val dateHeaderLine = fitTextToWidth(dateStr, whiteSubPaint, rightColWidth)

            val leftContentHeight = 24f + (bizLines.size * 19f) +
                (if (ownerSubLines.isNotEmpty()) ownerSubLines.size * 13f + 3f else 0f) +
                (if (addrLines.isNotEmpty()) addrLines.size * 13f + 2f else 0f) + 12f
            val rightContentHeight = 24f + 3 * 15f + 12f
            val headerHeight = maxOf(96f, leftContentHeight, rightContentHeight)

            canvas.drawRect(0f, 0f, pageWidth.toFloat(), headerHeight, headerBgPaint)

            var leftY = 30f
            bizLines.forEach { line ->
                canvas.drawText(line, margin, leftY, whiteTitlePaint)
                leftY += 19f
            }
            if (ownerSubLines.isNotEmpty()) {
                leftY += 2f
                ownerSubLines.forEach { line ->
                    canvas.drawText(line, margin, leftY, whiteSubPaint)
                    leftY += 13f
                }
            }
            if (addrLines.isNotEmpty()) {
                leftY += 2f
                addrLines.forEach { line ->
                    canvas.drawText(line, margin, leftY, whiteSubPaint)
                    leftY += 13f
                }
            }

            var rightY = 28f
            listOf(docLine, statusHeaderLine, dateHeaderLine).forEach { rLine ->
                canvas.drawText(rLine, pageWidth - margin - whiteSubPaint.measureText(rLine), rightY, whiteSubPaint)
                rightY += 15f
            }

            var y = headerHeight + 24f
            val voucherTitle = if (isBengali) voucher.titleBn else voucher.titleEn
            val titleLines = wrapTextToLines(voucherTitle, sectionPaint, usableWidth, maxLines = 2)
            titleLines.forEach { tLine ->
                canvas.drawText(tLine, margin, y, sectionPaint)
                y += 14f
            }
            y += 2f

            // Hero Amount Box (Customer-facing only, no internal journal entry IDs)
            canvas.drawRect(margin, y, pageWidth - margin, y + 64f, boxBgPaint)
            canvas.drawRect(margin, y, pageWidth - margin, y + 64f, borderPaint)
            canvas.drawText(if (isBengali) "মোট পরিমাণ" else "AMOUNT", margin + 14f, y + 20f, labelPaint)
            val statusRight = fitTextToWidth(customerStatus, labelPaint, usableWidth * 0.30f)
            val statusRightWidth = labelPaint.measureText(statusRight)
            val amtMaxWidth = (usableWidth - 28f - statusRightWidth - 16f).coerceAtLeast(120f)
            val amtText = fitTextToWidth(
                MoneyFormatter.formatBdt(voucher.amountPoisha, bengaliNumerals = bengaliNumerals),
                heroAmtPaint,
                amtMaxWidth
            )
            canvas.drawText(amtText, margin + 14f, y + 46f, heroAmtPaint)
            canvas.drawText(statusRight, pageWidth - margin - 14f - statusRightWidth, y + 44f, labelPaint)
            y += 82f

            // Description (wrapped cleanly, never cut off)
            if (voucher.description.isNotBlank()) {
                val descLabel = if (isBengali) "বিবরণ:" else "Description:"
                val descValX = margin + 88f
                val descLines = wrapTextToLines(voucher.description, valuePaint, pageWidth - margin - descValX, maxLines = 4)
                val neededH = maxOf(1, descLines.size) * 14f + 6f
                if (y + neededH > footerReservedTop) {
                    y = startNextVoucherPage()
                }
                canvas.drawText(descLabel, margin, y, labelPaint)
                descLines.forEachIndexed { idx, line ->
                    canvas.drawText(line, descValX, y + idx * 14f, valuePaint)
                }
                y += neededH
            }

            // Customer-Facing Metadata (excludes internal notes & journal IDs)
            val infoPairs = buildList {
                voucher.tenantName?.let { add((if (isBengali) "ভাড়াটিয়া" else "Tenant") to it) }
                voucher.tenantMobile?.takeIf { it.isNotBlank() }?.let { add((if (isBengali) "মোবাইল" else "Mobile") to it) }
                voucher.propertyName?.let { add((if (isBengali) "প্রপার্টি" else "Property") to it) }
                voucher.unitNumber?.let { add((if (isBengali) "ইউনিট" else "Unit") to it) }
                voucher.paymentMethod?.let { add((if (isBengali) "মাধ্যম" else "Method") to LocalizationHelper.paymentMethodLabel(it, isBengali)) }
                voucher.referenceNumber?.takeIf { it != voucher.documentNumber }?.let {
                    add((if (isBengali) "রেফারেন্স / TrxID" else "Reference / TrxID") to it)
                }
                voucher.metadataRows
                    .filterNot { it.labelEn.equals("Original Entry", ignoreCase = true) }
                    .forEach { row ->
                        add((if (isBengali) row.labelBn else row.labelEn) to row.value)
                    }
            }

            if (infoPairs.isNotEmpty()) {
                if (y + 48f > footerReservedTop) {
                    y = startNextVoucherPage()
                }
                y += 6f
                canvas.drawLine(margin, y, pageWidth - margin, y, dividerPaint)
                y += 18f
                canvas.drawText(if (isBengali) "লেনদেনের তথ্য" else "DETAILS", margin, y, sectionPaint)
                y += 16f
                val keyColWidth = 136f
                val valStartX = margin + keyColWidth + 10f
                val valColWidth = (pageWidth - margin - valStartX).coerceAtLeast(120f)
                infoPairs.forEach { (k, v) ->
                    val kLines = wrapTextToLines(k, labelPaint, keyColWidth, maxLines = 2)
                    val vLines = wrapTextToLines(v, valuePaint, valColWidth, maxLines = 3)
                    val rowLines = maxOf(kLines.size, vLines.size, 1)
                    val rowHeight = rowLines * 14f + 4f
                    if (y + rowHeight > footerReservedTop) {
                        y = startNextVoucherPage()
                        canvas.drawText(if (isBengali) "লেনদেনের তথ্য (চলমান)" else "DETAILS (CONT.)", margin, y, sectionPaint)
                        y += 16f
                    }
                    kLines.forEachIndexed { idx, line ->
                        canvas.drawText(line, margin, y + idx * 14f, labelPaint)
                    }
                    vLines.forEachIndexed { idx, line ->
                        canvas.drawText(line, valStartX, y + idx * 14f, valuePaint)
                    }
                    y += rowHeight
                }
            }

            if (voucher.breakdownRows.isNotEmpty()) {
                if (y + 48f > footerReservedTop) {
                    y = startNextVoucherPage()
                }
                y += 6f
                canvas.drawLine(margin, y, pageWidth - margin, y, dividerPaint)
                y += 18f
                canvas.drawText(if (isBengali) "বিস্তারিত বিভাজন" else "ITEMIZED BREAKDOWN", margin, y, sectionPaint)
                y += 16f
                voucher.breakdownRows.forEach { row ->
                    val kRaw = if (isBengali) row.labelBn else row.labelEn
                    val vRaw = row.value
                    val valuePx = valuePaint.measureText(vRaw)
                    val maxRightSingleLine = usableWidth * 0.60f
                    if (valuePx <= maxRightSingleLine && labelPaint.measureText(kRaw) <= usableWidth - valuePx - 14f) {
                        if (y + 18f > footerReservedTop) {
                            y = startNextVoucherPage()
                            canvas.drawText(if (isBengali) "বিস্তারিত বিভাজন (চলমান)" else "ITEMIZED BREAKDOWN (CONT.)", margin, y, sectionPaint)
                            y += 16f
                        }
                        canvas.drawText(kRaw, margin, y, labelPaint)
                        canvas.drawText(vRaw, pageWidth - margin - valuePx, y, valuePaint)
                        y += 17f
                    } else {
                        val leftW = usableWidth * 0.42f
                        val rightW = usableWidth * 0.54f
                        val kLines = wrapTextToLines(kRaw, labelPaint, leftW, maxLines = 3)
                        val vLines = wrapTextToLines(vRaw, valuePaint, rightW, maxLines = 3)
                        val rowHeight = maxOf(kLines.size, vLines.size, 1) * 14f + 4f
                        if (y + rowHeight > footerReservedTop) {
                            y = startNextVoucherPage()
                            canvas.drawText(if (isBengali) "বিস্তারিত বিভাজন (চলমান)" else "ITEMIZED BREAKDOWN (CONT.)", margin, y, sectionPaint)
                            y += 16f
                        }
                        kLines.forEachIndexed { idx, line ->
                            canvas.drawText(line, margin, y + idx * 14f, labelPaint)
                        }
                        vLines.forEachIndexed { idx, line ->
                            val lw = valuePaint.measureText(line)
                            canvas.drawText(line, pageWidth - margin - lw, y + idx * 14f, valuePaint)
                        }
                        y += rowHeight
                    }
                }
            }

            drawVoucherFooter(canvas, pageNum)
            doc.finishPage(page)
            FileOutputStream(target).use { doc.writeTo(it) }
            doc.close()
        } catch (_: Throwable) {
            val customerStatus = LocalizationHelper.customerVoucherStatusLabel(voucher.statusLabel, voucher.kind, isBengali)
            val fallbackRows = buildList {
                voucher.tenantName?.let { add(listOf("Tenant", it)) }
                voucher.propertyName?.let { add(listOf("Property", it)) }
                voucher.unitNumber?.let { add(listOf("Unit", it)) }
                voucher.paymentMethod?.let { add(listOf("Method", LocalizationHelper.paymentMethodLabel(it, false))) }
                voucher.breakdownRows.forEach { row ->
                    add(listOf(row.labelEn, row.value))
                }
            }
            val fallbackReport = TabularReportData(
                title = voucher.titleEn,
                subtitle = "${voucher.documentNumber} | ${voucher.transactionDateIso}",
                headers = listOf("Item", "Details"),
                rows = fallbackRows,
                footerSummary = listOf(
                    "Amount" to MoneyFormatter.formatBdt(voucher.amountPoisha),
                    "Status" to customerStatus
                )
            )
            writeFallbackPdf(fallbackReport, target)
        }
    }

    private fun writePdf(report: TabularReportData, target: File) {
        try {
            val doc = PdfDocument()
            val colCount = report.headers.size.coerceAtLeast(1)
            // Use Landscape A4 for 6+ columns so tables have plenty of horizontal room without truncation
            val isLandscape = colCount >= 6
            val pageWidth = if (isLandscape) 842 else 595
            val pageHeight = if (isLandscape) 595 else 842
            val margin = 32f
            val usableWidth = pageWidth - margin * 2f

            val titlePaint = Paint().apply {
                color = Color.parseColor("#640023")
                textSize = 15.5f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val subPaint = Paint().apply {
                color = Color.parseColor("#574144")
                textSize = 9.5f
            }
            val headerPaint = Paint().apply {
                color = Color.parseColor("#1A1C1B")
                textSize = 9f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val cellPaint = Paint().apply {
                color = Color.parseColor("#1A1C1B")
                textSize = 8.8f
            }
            val linePaint = Paint().apply {
                color = Color.parseColor("#E5D9DB")
                strokeWidth = 1f
            }
            val footerPaint = Paint().apply {
                color = Color.parseColor("#6F6062")
                textSize = 8.5f
            }

            // Compute proportional column widths based on header & sample cell widths
            val cellPadding = 4f
            val minColWidth = 50f
            val desiredWidths = FloatArray(colCount) { idx ->
                val headerW = headerPaint.measureText(report.headers.getOrElse(idx) { "" }) + cellPadding * 2f
                val maxSampleW = report.rows.take(40).maxOfOrNull { row ->
                    cellPaint.measureText(row.getOrElse(idx) { "" }) + cellPadding * 2f
                } ?: 0f
                maxOf(minColWidth, minOf(usableWidth * 0.36f, maxOf(headerW, maxSampleW * 0.85f)))
            }
            val totalDesired = desiredWidths.sum().coerceAtLeast(1f)
            val colWidths = FloatArray(colCount) { idx ->
                (desiredWidths[idx] / totalDesired) * usableWidth
            }
            val colStarts = FloatArray(colCount)
            var accumX = margin
            for (i in 0 until colCount) {
                colStarts[i] = accumX
                accumX += colWidths[i]
            }

            val bottomLimit = pageHeight - margin - 18f
            var pageNum = 1
            var page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
            var canvas = page.canvas
            var y = margin + 12f

            fun drawPageFooter(c: android.graphics.Canvas, currentPage: Int) {
                val pText = "Page $currentPage"
                c.drawText(pText, pageWidth - margin - footerPaint.measureText(pText), pageHeight - 16f, footerPaint)
            }

            fun drawHeader() {
                canvas.drawText(fitTextToWidth("RentLedger — ${report.title}", titlePaint, usableWidth), margin, y, titlePaint)
                y += 15f
                canvas.drawText(fitTextToWidth("${report.subtitle}  |  Generated: ${DateUtil.todayIso()}", subPaint, usableWidth), margin, y, subPaint)
                y += 12f
                canvas.drawLine(margin, y, pageWidth - margin, y, linePaint)
                y += 14f
                val wrappedHeaders = report.headers.mapIndexed { idx, h ->
                    val maxW = (colWidths.getOrElse(idx) { usableWidth / colCount } - cellPadding * 2f).coerceAtLeast(24f)
                    wrapTextToLines(h, headerPaint, maxW, maxLines = 2)
                }
                val maxHeaderLines = wrappedHeaders.maxOfOrNull { it.size } ?: 1
                wrappedHeaders.forEachIndexed { idx, lines ->
                    val x = colStarts[idx] + cellPadding
                    lines.forEachIndexed { lineIdx, line ->
                        canvas.drawText(line, x, y + lineIdx * 11.5f, headerPaint)
                    }
                }
                y += maxHeaderLines * 11.5f + 4f
                canvas.drawLine(margin, y, pageWidth - margin, y, linePaint)
                y += 14f
            }

            drawHeader()

            for (row in report.rows) {
                val wrappedCells = row.mapIndexed { idx, cell ->
                    val maxW = (colWidths.getOrElse(idx) { usableWidth / colCount } - cellPadding * 2f).coerceAtLeast(24f)
                    wrapTextToLines(cell, cellPaint, maxW, maxLines = 4)
                }
                val maxLinesInRow = wrappedCells.maxOfOrNull { it.size } ?: 1
                val rowHeight = maxLinesInRow * 11.5f + 8f

                if (y + rowHeight > bottomLimit) {
                    drawPageFooter(canvas, pageNum)
                    doc.finishPage(page)
                    pageNum++
                    page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
                    canvas = page.canvas
                    y = margin + 12f
                    drawHeader()
                }
                wrappedCells.forEachIndexed { idx, lines ->
                    if (idx < colCount) {
                        val x = colStarts[idx] + cellPadding
                        lines.forEachIndexed { lineIdx, line ->
                            canvas.drawText(line, x, y + lineIdx * 11.5f, cellPaint)
                        }
                    }
                }
                y += rowHeight
            }

            if (report.footerSummary.isNotEmpty()) {
                if (y + 28f > bottomLimit) {
                    drawPageFooter(canvas, pageNum)
                    doc.finishPage(page)
                    pageNum++
                    page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
                    canvas = page.canvas
                    y = margin + 16f
                }
                y += 6f
                canvas.drawLine(margin, y, pageWidth - margin, y, linePaint)
                y += 16f
                for ((k, v) in report.footerSummary) {
                    val sumLines = wrapTextToLines("$k: $v", headerPaint, usableWidth, maxLines = 2)
                    val sumH = maxOf(1, sumLines.size) * 14f + 3f
                    if (y + sumH > bottomLimit) {
                        drawPageFooter(canvas, pageNum)
                        doc.finishPage(page)
                        pageNum++
                        page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
                        canvas = page.canvas
                        y = margin + 16f
                    }
                    sumLines.forEachIndexed { idx, line ->
                        canvas.drawText(line, margin, y + idx * 14f, headerPaint)
                    }
                    y += sumH
                }
            }

            drawPageFooter(canvas, pageNum)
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
        fun wrapAsciiLine(s: String, maxChars: Int = 92): List<String> {
            val clean = asciiSafe(s)
            if (clean.isBlank()) return emptyList()
            if (clean.length <= maxChars) return listOf(clean)
            val result = mutableListOf<String>()
            var rest = clean
            while (rest.isNotEmpty()) {
                if (rest.length <= maxChars) {
                    result.add(rest)
                    break
                }
                val splitAt = rest.lastIndexOf(' ', maxChars).takeIf { it > 0 } ?: maxChars
                result.add(rest.substring(0, splitAt).trimEnd())
                rest = rest.substring(splitAt).trimStart()
            }
            return result
        }
        fun pdfEsc(s: String): String = s
            .replace("\\", "\\\\")
            .replace("(", "\\(")
            .replace(")", "\\)")

        val allLines = buildList {
            addAll(wrapAsciiLine("RentLedger - ${report.title}"))
            addAll(wrapAsciiLine("${report.subtitle} | ${DateUtil.todayIso()}"))
            addAll(wrapAsciiLine(report.headers.joinToString(" | ")))
            report.rows.forEach { addAll(wrapAsciiLine(it.joinToString(" | "))) }
            report.footerSummary.forEach { (k, v) -> addAll(wrapAsciiLine("$k: $v")) }
        }.ifEmpty { listOf("RentLedger") }

        val linesPerPage = 46
        val pageChunks = allLines.chunked(linesPerPage)
        val pageCount = pageChunks.size
        // Object layout: 1=Catalog, 2=Pages, 3=Font, then per page (PageObj, ContentObj)
        val pageObjIds = (0 until pageCount).map { 4 + it * 2 }
        val obj1 = "1 0 obj\n<< /Type /Catalog /Pages 2 0 R >>\nendobj\n"
        val obj2 = "2 0 obj\n<< /Type /Pages /Kids [${pageObjIds.joinToString(" ") { "$it 0 R" }}] /Count $pageCount >>\nendobj\n"
        val obj3 = "3 0 obj\n<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica >>\nendobj\n"

        val objs = mutableListOf(obj1, obj2, obj3)
        pageChunks.forEachIndexed { idx, chunk ->
            val pageId = 4 + idx * 2
            val contentId = pageId + 1
            val streamContent = buildString {
                append("BT\n/F1 10 Tf\n36 780 Td\n")
                chunk.forEach { line ->
                    val escaped = pdfEsc(line)
                    if (escaped.isNotBlank()) {
                        append("($escaped) Tj\n0 -15 Td\n")
                    }
                }
                append("ET\n")
            }
            objs += "$pageId 0 obj\n<< /Type /Page /Parent 2 0 R /MediaBox [0 0 595 842] /Contents $contentId 0 R /Resources << /Font << /F1 3 0 R >> >> >>\nendobj\n"
            objs += "$contentId 0 obj\n<< /Length ${streamContent.toByteArray(Charsets.UTF_8).size} >>\nstream\n${streamContent}endstream\nendobj\n"
        }

        val header = "%PDF-1.4\n"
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
        val trimmed = value.trimStart()
        val isSafeNumber = trimmed.isNotEmpty() && Regex("""^-?\d+(\.\d+)?$""").matches(trimmed)
        val firstChar = value.firstOrNull()
        val neutralized = if (!isSafeNumber && firstChar != null && firstChar in charArrayOf('=', '+', '-', '@', '\t', '\r')) {
            "'$value"
        } else {
            value
        }
        val needsQuotes = neutralized.contains(',') || neutralized.contains('"') || neutralized.contains('\n') || neutralized.contains('\r')
        val escaped = neutralized.replace("\"", "\"\"")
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
}
