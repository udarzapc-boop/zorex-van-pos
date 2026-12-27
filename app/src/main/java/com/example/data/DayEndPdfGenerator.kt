package com.example.data

import android.content.ContentValues
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Locale

data class PdfGenerationResult(
    val fileName: String,
    val internalFilePath: String,
    val savedToDownloads: Boolean,
    val contentUri: Uri?
)

object DayEndReportCalculator {
    fun calculateShiftDuration(dutyOnTime: String, dutyOffTime: String): String {
        if (dutyOnTime.isBlank() || dutyOffTime.isBlank()) return "N/A"
        return runCatching {
            val fmt = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)
            val start = fmt.parse(dutyOnTime)?.time ?: return "N/A"
            val end = fmt.parse(dutyOffTime)?.time ?: return "N/A"
            val diffMs = (end - start).coerceAtLeast(0L)
            val totalMinutes = diffMs / 60_000L
            val hours = totalMinutes / 60L
            val mins = totalMinutes % 60L
            when {
                hours > 0 -> "${hours}h ${mins}m"
                else -> "${mins}m"
            }
        }.getOrDefault("N/A")
    }

    fun buildReportData(
        rep: RepUser,
        activeLoading: VanLoading?,
        routes: List<RouteInfo>,
        invoices: List<InvoiceRecord>,
        collections: List<CollectionRecord>,
        returns: List<ReturnRecord>,
        shiftState: ShiftState,
        dutyOffTime: String
    ): DayEndReportData {
        val today = SafeHelpers.todayIsoDate()
        val shiftDate = shiftState.shiftDate.ifBlank { today }
        val dutyOn = shiftState.dutyOnTime.ifBlank { "$shiftDate 08:00:00" }
        val duration = calculateShiftDuration(dutyOn, dutyOffTime)

        val todaySalesInvoices = invoices.filter {
            SafeHelpers.datePart(it.date) == today &&
                !it.paymentType.equals("Sample", ignoreCase = true)
        }
        val todayCollections = collections.filter {
            SafeHelpers.datePart(it.date) == today
        }
        val todayReturns = returns.filter {
            SafeHelpers.datePart(it.date) == today
        }

        val totalDaySales = todaySalesInvoices.sumOf { it.netTotal }
        val cashBillsTotal = todaySalesInvoices.sumOf { inv ->
            if (inv.paymentType.equals("Cash", ignoreCase = true) && inv.paidAmount == 0.0 && inv.balanceDue == 0.0) {
                inv.netTotal
            } else {
                inv.paidAmount
            }
        }
        val creditGivenToday = todaySalesInvoices.sumOf { it.balanceDue }
        val creditSalesTotal = (totalDaySales - cashBillsTotal).coerceAtLeast(0.0)

        val cashCollectionsTotal = todayCollections
            .filter { it.paymentMethod.equals("Cash", ignoreCase = true) }
            .sumOf { it.amount }
        val chequeBankCollectionsTotal = todayCollections
            .filter { !it.paymentMethod.equals("Cash", ignoreCase = true) }
            .sumOf { it.amount }
        val allCollectionsTotal = todayCollections.sumOf { it.amount }

        val cashInHand = cashBillsTotal + cashCollectionsTotal
        val totalReturnsAmount = todayReturns.sumOf { it.totalValue }
        val totalReturnUnits = todayReturns.sumOf { r -> r.items.sumOf { it.qty + it.freeQty } }

        data class RawEntry(
            val sortTs: String,
            val shopName: String,
            val docRef: String,
            val time: String,
            val mode: String,
            val amount: Double,
            val isDeduction: Boolean
        )

        val rawEntries = mutableListOf<RawEntry>()
        todaySalesInvoices.forEach { inv ->
            val mode = if (inv.balanceDue > 0.01) "Credit" else "Cash"
            rawEntries.add(
                RawEntry(
                    sortTs = inv.timestamp,
                    shopName = inv.shopName,
                    docRef = inv.invoiceId,
                    time = SafeHelpers.shortTime(inv.timestamp),
                    mode = mode,
                    amount = inv.netTotal,
                    isDeduction = false
                )
            )
        }
        todayCollections.forEach { col ->
            rawEntries.add(
                RawEntry(
                    sortTs = col.timestamp,
                    shopName = col.shopName,
                    docRef = col.collectionId,
                    time = SafeHelpers.shortTime(col.timestamp),
                    mode = "Cr. Paid",
                    amount = col.amount,
                    isDeduction = false
                )
            )
        }
        todayReturns.forEach { ret ->
            rawEntries.add(
                RawEntry(
                    sortTs = ret.timestamp,
                    shopName = ret.shopName,
                    docRef = ret.returnId,
                    time = SafeHelpers.shortTime(ret.timestamp),
                    mode = "Return",
                    amount = ret.totalValue,
                    isDeduction = true
                )
            )
        }

        val rows = rawEntries.sortedBy { it.sortTs }.mapIndexed { idx, entry ->
            DayEndReportRow(
                index = idx + 1,
                shopName = entry.shopName,
                docRef = entry.docRef,
                time = entry.time,
                mode = entry.mode,
                amount = entry.amount,
                isDeduction = entry.isDeduction
            )
        }

        val netTotalAmount = (totalDaySales + allCollectionsTotal - totalReturnsAmount)
        val safeUsername = rep.username.replace(Regex("[^a-zA-Z0-9_-]"), "_")
        val fileName = "ZOREX_DayEnd_${safeUsername}_$today.pdf"
        val routeText = routes.joinToString(", ") { it.routeName }.ifBlank { "Assigned Route" }

        return DayEndReportData(
            repName = rep.fullName,
            repUsername = rep.username,
            vehicleNo = activeLoading?.vehicleNo?.ifBlank { rep.vehicleNo } ?: rep.vehicleNo,
            loadingId = activeLoading?.loadingId ?: "",
            assignedRoute = routeText,
            shiftDate = shiftDate,
            dutyOnTime = dutyOn,
            dutyOffTime = dutyOffTime,
            shiftDuration = duration,
            totalDaySales = totalDaySales,
            cashSalesTotal = cashBillsTotal,
            creditSalesTotal = creditSalesTotal,
            cashInHand = cashInHand,
            cashBillsTotal = cashBillsTotal,
            creditCollectionsTotal = cashCollectionsTotal,
            chequeBankCollectionsTotal = chequeBankCollectionsTotal,
            creditGivenToday = creditGivenToday,
            totalReturnsAmount = totalReturnsAmount,
            totalReturnUnits = totalReturnUnits,
            rows = rows,
            netTotalAmount = netTotalAmount,
            pdfFileName = fileName
        )
    }

    fun buildWhatsAppSummaryText(
        report: DayEndReportData,
        template: InvoiceTemplateConfig
    ): String {
        return buildString {
            appendLine("*${template.companyName} — DAY-END SHIFT REPORT*")
            appendLine("Date: ${report.shiftDate} | Status: SHIFT CLOSED")
            appendLine("Rep: ${report.repName} (${report.repUsername})")
            if (report.vehicleNo.isNotBlank() || report.loadingId.isNotBlank()) {
                appendLine("Van / Loading: ${report.vehicleNo.ifBlank { "-" }} • ${report.loadingId.ifBlank { "-" }}")
            }
            appendLine("Route: ${report.assignedRoute}")
            appendLine("Duty ON: ${report.dutyOnTime}")
            appendLine("Duty OFF: ${report.dutyOffTime}")
            appendLine("Duration: ${report.shiftDuration}")
            appendLine("-------------------------")
            appendLine("*Total Day Sales:* Rs. ${SafeHelpers.safeMoney(report.totalDaySales)}")
            appendLine("  (Cash: Rs. ${SafeHelpers.safeMoney(report.cashSalesTotal)} | Credit: Rs. ${SafeHelpers.safeMoney(report.creditSalesTotal)})")
            appendLine("*Cash in Hand (Handover):* Rs. ${SafeHelpers.safeMoney(report.cashInHand)}")
            appendLine("  (Cash Bills: Rs. ${SafeHelpers.safeMoney(report.cashBillsTotal)} + Collections: Rs. ${SafeHelpers.safeMoney(report.creditCollectionsTotal)})")
            if (report.chequeBankCollectionsTotal > 0) {
                appendLine("*Cheque/Bank Collections:* Rs. ${SafeHelpers.safeMoney(report.chequeBankCollectionsTotal)}")
            }
            appendLine("*Credit Given Today:* Rs. ${SafeHelpers.safeMoney(report.creditGivenToday)}")
            appendLine("*Sales Returns:* Rs. ${SafeHelpers.safeMoney(report.totalReturnsAmount)} (${report.totalReturnUnits} units)")
            appendLine("-------------------------")
            appendLine("Transactions Logged: ${report.rows.size}")
            appendLine("PDF: ${report.pdfFileName}")
        }
    }
}

object DayEndPdfGenerator {
    private const val PAGE_WIDTH = 595
    private const val PAGE_HEIGHT = 842
    private const val MARGIN = 28f

    private val colorViolet = Color.parseColor("#6D38F3")
    private val colorVioletDark = Color.parseColor("#5B21B6")
    private val colorLavenderBg = Color.parseColor("#F5F3FF")
    private val colorLavenderHeader = Color.parseColor("#EFEBFD")
    private val colorLavenderBorder = Color.parseColor("#DDD6FE")
    private val colorEmerald = Color.parseColor("#10B981")
    private val colorOrangeBg = Color.parseColor("#FFF7ED")
    private val colorOrangeBorder = Color.parseColor("#FED7AA")
    private val colorOrangeText = Color.parseColor("#EA580C")
    private val colorRedBg = Color.parseColor("#FEF2F2")
    private val colorRedBorder = Color.parseColor("#FECACA")
    private val colorRedText = Color.parseColor("#DC2626")
    private val colorTextPrimary = Color.parseColor("#1B1535")
    private val colorTextSecondary = Color.parseColor("#6B6584")
    private val colorDivider = Color.parseColor("#ECE8F8")

    fun generateAndSavePdf(
        context: Context,
        report: DayEndReportData,
        template: InvoiceTemplateConfig
    ): Result<PdfGenerationResult> = runCatching {
        val pdfDocument = PdfDocument()
        val contentWidth = PAGE_WIDTH - (MARGIN * 2)

        var pageNum = 1
        var page = pdfDocument.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNum).create())
        var canvas = page.canvas

        var y = drawFullHeaderAndKpis(canvas, report, template, contentWidth)

        // Table Header
        y = drawTableHeader(canvas, y, contentWidth)

        if (report.rows.isEmpty()) {
            val emptyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = colorTextSecondary
                textSize = 10f
                textAlign = Paint.Align.CENTER
            }
            canvas.drawRect(MARGIN, y, MARGIN + contentWidth, y + 34f, Paint().apply {
                color = Color.WHITE
                style = Paint.Style.FILL
            })
            canvas.drawRect(MARGIN, y, MARGIN + contentWidth, y + 34f, Paint().apply {
                color = colorLavenderBorder
                style = Paint.Style.STROKE
                strokeWidth = 0.8f
            })
            canvas.drawText(
                "No sales, collections, or returns recorded for this shift.",
                PAGE_WIDTH / 2f,
                y + 20f,
                emptyPaint
            )
            y += 34f
        } else {
            val rowHeight = 22f
            report.rows.forEachIndexed { idx, row ->
                if (y + rowHeight > PAGE_HEIGHT - 105f) {
                    pdfDocument.finishPage(page)
                    pageNum++
                    page = pdfDocument.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNum).create())
                    canvas = page.canvas
                    y = drawContinuationHeader(canvas, report, pageNum, contentWidth)
                    y = drawTableHeader(canvas, y, contentWidth)
                }
                y = drawTableRow(canvas, y, contentWidth, row, idx % 2 == 1)
            }
        }

        // Net Total Footer Row
        if (y + 30f > PAGE_HEIGHT - 95f) {
            pdfDocument.finishPage(page)
            pageNum++
            page = pdfDocument.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNum).create())
            canvas = page.canvas
            y = drawContinuationHeader(canvas, report, pageNum, contentWidth)
        }
        y = drawTableFooter(canvas, y, contentWidth, report)

        // Bottom Signature Lines
        if (y + 70f > PAGE_HEIGHT - 24f) {
            pdfDocument.finishPage(page)
            pageNum++
            page = pdfDocument.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNum).create())
            canvas = page.canvas
            y = drawContinuationHeader(canvas, report, pageNum, contentWidth) + 20f
        }
        drawSignatureSection(canvas, (y + 28f).coerceAtLeast(PAGE_HEIGHT - 86f), contentWidth)

        pdfDocument.finishPage(page)

        // 1. Always save inside app internal filesDir/reports/ for instant viewing & FileProvider WhatsApp sharing
        val reportsDir = File(context.filesDir, "reports").apply { if (!exists()) mkdirs() }
        val internalFile = File(reportsDir, report.pdfFileName)
        FileOutputStream(internalFile).use { out ->
            pdfDocument.writeTo(out)
        }

        // 2. Also export to public Downloads folder via MediaStore (API 29+) or public Downloads fallback
        val savedDownloads = saveToDownloadsFolder(context, internalFile, report.pdfFileName)

        pdfDocument.close()

        val uri = runCatching {
            FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                internalFile
            )
        }.getOrNull()

        PdfGenerationResult(
            fileName = report.pdfFileName,
            internalFilePath = internalFile.absolutePath,
            savedToDownloads = savedDownloads,
            contentUri = uri
        )
    }

    private fun saveToDownloadsFolder(context: Context, sourceFile: File, fileName: String): Boolean {
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                    put(MediaStore.Downloads.MIME_TYPE, "application/pdf")
                    put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                    put(MediaStore.Downloads.IS_PENDING, 1)
                }
                val resolver = context.contentResolver
                val itemUri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: return false
                resolver.openOutputStream(itemUri)?.use { out ->
                    sourceFile.inputStream().use { input -> input.copyTo(out) }
                }
                values.clear()
                values.put(MediaStore.Downloads.IS_PENDING, 0)
                resolver.update(itemUri, values, null, null)
                true
            } else {
                @Suppress("DEPRECATION")
                val downloadsDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
                if (!downloadsDir.exists()) downloadsDir.mkdirs()
                val dest = File(downloadsDir, fileName)
                sourceFile.copyTo(dest, overwrite = true)
                true
            }
        }.getOrDefault(false)
    }

    fun getShareUri(context: Context, internalFilePath: String): Uri? {
        val file = File(internalFilePath)
        if (!file.exists()) return null
        return runCatching {
            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        }.getOrNull()
    }

    private fun drawFullHeaderAndKpis(
        canvas: Canvas,
        report: DayEndReportData,
        template: InvoiceTemplateConfig,
        contentWidth: Float
    ): Float {
        var y = MARGIN

        // 1. Top Royal Violet Header Banner (#6D38F3)
        val bannerRect = RectF(MARGIN, y, MARGIN + contentWidth, y + 76f)
        canvas.drawRoundRect(
            bannerRect,
            12f,
            12f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = colorViolet }
        )

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 11.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#EDE9FE")
            textSize = 8.5f
        }
        canvas.drawText("ZOREX VAN POS — DAY-END SHIFT & SALES SUMMARY REPORT", MARGIN + 14f, y + 24f, titlePaint)
        canvas.drawText(
            "${template.companyName}  •  ${template.address}  •  ${template.phone}",
            MARGIN + 14f,
            y + 42f,
            subPaint
        )
        canvas.drawText(
            template.tagline,
            MARGIN + 14f,
            y + 56f,
            subPaint
        )

        // "SHIFT CLOSED" badge on the right
        val badgeRect = RectF(MARGIN + contentWidth - 118f, y + 16f, MARGIN + contentWidth - 12f, y + 60f)
        canvas.drawRoundRect(
            badgeRect,
            8f,
            8f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = colorVioletDark }
        )
        val badgeLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 8.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("SHIFT CLOSED", badgeRect.centerX(), badgeRect.top + 18f, badgeLabelPaint)
        canvas.drawText(
            report.shiftDate,
            badgeRect.centerX(),
            badgeRect.top + 33f,
            Paint(badgeLabelPaint).apply { textSize = 8.5f; color = Color.parseColor("#DDD6FE") }
        )

        y += 86f

        // 2. Soft Lavender Info Box (#F5F3FF)
        val infoRect = RectF(MARGIN, y, MARGIN + contentWidth, y + 72f)
        canvas.drawRoundRect(
            infoRect,
            10f,
            10f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = colorLavenderBg }
        )
        canvas.drawRoundRect(
            infoRect,
            10f,
            10f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = colorLavenderBorder
                style = Paint.Style.STROKE
                strokeWidth = 1f
            }
        )

        val lblPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorTextSecondary
            textSize = 8.5f
        }
        val valPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorTextPrimary
            textSize = 9f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }

        val leftX = MARGIN + 14f
        val leftValX = MARGIN + 106f
        canvas.drawText("Sales Rep:", leftX, y + 20f, lblPaint)
        canvas.drawText("${report.repName} (${report.repUsername})", leftValX, y + 20f, valPaint)

        canvas.drawText("Vehicle / Load:", leftX, y + 39f, lblPaint)
        val vanText = listOf(report.vehicleNo, report.loadingId).filter { it.isNotBlank() }.joinToString(" • ").ifBlank { "N/A" }
        canvas.drawText(vanText, leftValX, y + 39f, valPaint)

        canvas.drawText("Assigned Route:", leftX, y + 58f, lblPaint)
        canvas.drawText(report.assignedRoute.take(36), leftValX, y + 58f, valPaint)

        val rightX = MARGIN + contentWidth * 0.56f
        val rightValX = MARGIN + contentWidth - 14f
        canvas.drawText("Duty ON Time:", rightX, y + 20f, lblPaint)
        canvas.drawText(
            report.dutyOnTime,
            rightValX,
            y + 20f,
            Paint(valPaint).apply { color = colorEmerald; textAlign = Paint.Align.RIGHT }
        )

        canvas.drawText("Duty OFF Time:", rightX, y + 39f, lblPaint)
        canvas.drawText(
            report.dutyOffTime,
            rightValX,
            y + 39f,
            Paint(valPaint).apply { color = colorRedText; textAlign = Paint.Align.RIGHT }
        )

        canvas.drawText("Shift Duration:", rightX, y + 58f, lblPaint)
        canvas.drawText(
            report.shiftDuration,
            rightValX,
            y + 58f,
            Paint(valPaint).apply { color = colorViolet; textAlign = Paint.Align.RIGHT }
        )

        y += 84f

        // 3. 2x2 Financial Summary Cards
        val gap = 10f
        val cardW = (contentWidth - gap) / 2f
        val cardH = 66f

        // Card 1: TOTAL DAY SALES (#6D38F3)
        drawSummaryCard(
            canvas = canvas,
            rect = RectF(MARGIN, y, MARGIN + cardW, y + cardH),
            bgColor = colorViolet,
            borderColor = null,
            titleColor = Color.parseColor("#EDE9FE"),
            valueColor = Color.WHITE,
            subColor = Color.parseColor("#DDD6FE"),
            title = "TOTAL DAY SALES",
            value = "Rs. ${SafeHelpers.safeMoney(report.totalDaySales)}",
            subtitle = "Cash: Rs. ${SafeHelpers.safeMoney(report.cashSalesTotal)}  |  Credit: Rs. ${SafeHelpers.safeMoney(report.creditSalesTotal)}"
        )

        // Card 2: CASH IN HAND (TO HANDOVER) (#10B981)
        drawSummaryCard(
            canvas = canvas,
            rect = RectF(MARGIN + cardW + gap, y, MARGIN + contentWidth, y + cardH),
            bgColor = colorEmerald,
            borderColor = null,
            titleColor = Color.parseColor("#D1FAE5"),
            valueColor = Color.WHITE,
            subColor = Color.parseColor("#ECFDF5"),
            title = "CASH IN HAND (TO HANDOVER)",
            value = "Rs. ${SafeHelpers.safeMoney(report.cashInHand)}",
            subtitle = "Cash Bills: Rs. ${SafeHelpers.safeMoney(report.cashBillsTotal)} + Coll: Rs. ${SafeHelpers.safeMoney(report.creditCollectionsTotal)}"
        )

        y += cardH + gap

        // Card 3: CREDIT GIVEN TODAY (#FFF7ED)
        drawSummaryCard(
            canvas = canvas,
            rect = RectF(MARGIN, y, MARGIN + cardW, y + cardH),
            bgColor = colorOrangeBg,
            borderColor = colorOrangeBorder,
            titleColor = colorOrangeText,
            valueColor = colorOrangeText,
            subColor = colorTextSecondary,
            title = "CREDIT GIVEN TODAY",
            value = "Rs. ${SafeHelpers.safeMoney(report.creditGivenToday)}",
            subtitle = if (report.chequeBankCollectionsTotal > 0)
                "Cheque/Bank Coll: Rs. ${SafeHelpers.safeMoney(report.chequeBankCollectionsTotal)}"
            else
                "Outstanding bill balance added today"
        )

        // Card 4: TOTAL SALES RETURNS (#FEF2F2)
        drawSummaryCard(
            canvas = canvas,
            rect = RectF(MARGIN + cardW + gap, y, MARGIN + contentWidth, y + cardH),
            bgColor = colorRedBg,
            borderColor = colorRedBorder,
            titleColor = colorRedText,
            valueColor = colorRedText,
            subColor = colorTextSecondary,
            title = "TOTAL SALES RETURNS",
            value = "Rs. ${SafeHelpers.safeMoney(report.totalReturnsAmount)}",
            subtitle = "${report.totalReturnUnits} returned unit(s) logged"
        )

        y += cardH + 18f

        val secTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorTextPrimary
            textSize = 10.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText("BILLED SHOPS & SHIFT TRANSACTIONS (${report.rows.size})", MARGIN, y, secTitlePaint)

        return y + 8f
    }

    private fun drawContinuationHeader(
        canvas: Canvas,
        report: DayEndReportData,
        pageNum: Int,
        contentWidth: Float
    ): Float {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorTextSecondary
            textSize = 9f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText(
            "ZOREX VAN POS — DAY-END REPORT (${report.repName}) • ${report.shiftDate}",
            MARGIN,
            MARGIN + 10f,
            paint
        )
        canvas.drawText(
            "Page $pageNum",
            MARGIN + contentWidth,
            MARGIN + 10f,
            Paint(paint).apply { textAlign = Paint.Align.RIGHT }
        )
        return MARGIN + 22f
    }

    private fun drawSummaryCard(
        canvas: Canvas,
        rect: RectF,
        bgColor: Int,
        borderColor: Int?,
        titleColor: Int,
        valueColor: Int,
        subColor: Int,
        title: String,
        value: String,
        subtitle: String
    ) {
        canvas.drawRoundRect(
            rect,
            10f,
            10f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = bgColor }
        )
        if (borderColor != null) {
            canvas.drawRoundRect(
                rect,
                10f,
                10f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = borderColor
                    style = Paint.Style.STROKE
                    strokeWidth = 1f
                }
            )
        }
        val tPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = titleColor
            textSize = 7.8f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val vPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = valueColor
            textSize = 14.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val sPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = subColor
            textSize = 7.5f
        }
        canvas.drawText(title, rect.left + 12f, rect.top + 17f, tPaint)
        canvas.drawText(value, rect.left + 12f, rect.top + 38f, vPaint)
        canvas.drawText(subtitle, rect.left + 12f, rect.top + 54f, sPaint)
    }

    private fun drawTableHeader(canvas: Canvas, y: Float, contentWidth: Float): Float {
        val h = 24f
        canvas.drawRect(
            MARGIN,
            y,
            MARGIN + contentWidth,
            y + h,
            Paint().apply { color = colorLavenderHeader }
        )
        canvas.drawRect(
            MARGIN,
            y,
            MARGIN + contentWidth,
            y + h,
            Paint().apply {
                color = colorLavenderBorder
                style = Paint.Style.STROKE
                strokeWidth = 0.8f
            }
        )
        val hdrPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorVioletDark
            textSize = 8.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val rightPaint = Paint(hdrPaint).apply { textAlign = Paint.Align.RIGHT }

        canvas.drawText("#", MARGIN + 8f, y + 15f, hdrPaint)
        canvas.drawText("Shop Name", MARGIN + 30f, y + 15f, hdrPaint)
        canvas.drawText("Invoice / Ref", MARGIN + 215f, y + 15f, hdrPaint)
        canvas.drawText("Time", MARGIN + 320f, y + 15f, hdrPaint)
        canvas.drawText("Mode", MARGIN + 378f, y + 15f, hdrPaint)
        canvas.drawText("Amount (Rs.)", MARGIN + contentWidth - 8f, y + 15f, rightPaint)

        return y + h
    }

    private fun drawTableRow(
        canvas: Canvas,
        y: Float,
        contentWidth: Float,
        row: DayEndReportRow,
        shaded: Boolean
    ): Float {
        val h = 22f
        canvas.drawRect(
            MARGIN,
            y,
            MARGIN + contentWidth,
            y + h,
            Paint().apply { color = if (shaded) Color.parseColor("#FAF9FF") else Color.WHITE }
        )
        canvas.drawLine(
            MARGIN,
            y + h,
            MARGIN + contentWidth,
            y + h,
            Paint().apply { color = colorDivider; strokeWidth = 0.7f }
        )

        val cellPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorTextPrimary
            textSize = 8.5f
        }
        val subCellPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorTextSecondary
            textSize = 8.2f
        }
        val modeColor = when (row.mode) {
            "Cash" -> colorEmerald
            "Credit" -> colorOrangeText
            "Cr. Paid" -> colorViolet
            "Return" -> colorRedText
            else -> colorTextPrimary
        }
        val modePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = modeColor
            textSize = 8.2f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val amtPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (row.isDeduction) colorRedText else colorTextPrimary
            textSize = 8.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.RIGHT
        }

        canvas.drawText(row.index.toString(), MARGIN + 8f, y + 14f, subCellPaint)
        canvas.drawText(row.shopName.take(28), MARGIN + 30f, y + 14f, cellPaint)
        canvas.drawText(row.docRef.take(16), MARGIN + 215f, y + 14f, subCellPaint)
        canvas.drawText(row.time.take(8), MARGIN + 320f, y + 14f, subCellPaint)
        canvas.drawText(row.mode, MARGIN + 378f, y + 14f, modePaint)

        val amtStr = if (row.isDeduction) "-${SafeHelpers.safeMoney(row.amount)}" else SafeHelpers.safeMoney(row.amount)
        canvas.drawText(amtStr, MARGIN + contentWidth - 8f, y + 14f, amtPaint)

        return y + h
    }

    private fun drawTableFooter(
        canvas: Canvas,
        y: Float,
        contentWidth: Float,
        report: DayEndReportData
    ): Float {
        val h = 26f
        canvas.drawRect(
            MARGIN,
            y,
            MARGIN + contentWidth,
            y + h,
            Paint().apply { color = colorLavenderHeader }
        )
        canvas.drawRect(
            MARGIN,
            y,
            MARGIN + contentWidth,
            y + h,
            Paint().apply {
                color = colorViolet
                style = Paint.Style.STROKE
                strokeWidth = 1f
            }
        )
        val lblPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorTextPrimary
            textSize = 9.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val valPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorVioletDark
            textSize = 10f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.RIGHT
        }
        canvas.drawText("NET SHIFT TOTAL (Sales + Collections - Returns)", MARGIN + 10f, y + 17f, lblPaint)
        canvas.drawText("Rs. ${SafeHelpers.safeMoney(report.netTotalAmount)}", MARGIN + contentWidth - 8f, y + 17f, valPaint)
        return y + h
    }

    private fun drawSignatureSection(canvas: Canvas, y: Float, contentWidth: Float) {
        val dashPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorTextSecondary
            strokeWidth = 1f
            style = Paint.Style.STROKE
            pathEffect = DashPathEffect(floatArrayOf(5f, 4f), 0f)
        }
        val sigTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorTextPrimary
            textSize = 8.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }

        val sigWidth = 185f
        val leftStart = MARGIN + 16f
        val leftEnd = leftStart + sigWidth
        canvas.drawLine(leftStart, y, leftEnd, y, dashPaint)
        canvas.drawText("Sales Rep Signature", (leftStart + leftEnd) / 2f, y + 14f, sigTextPaint)

        val rightEnd = MARGIN + contentWidth - 16f
        val rightStart = rightEnd - sigWidth
        canvas.drawLine(rightStart, y, rightEnd, y, dashPaint)
        canvas.drawText("Cashier / Storekeeper Signature", (rightStart + rightEnd) / 2f, y + 14f, sigTextPaint)

        val footPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorTextSecondary
            textSize = 7.5f
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("Generated automatically by ZOREX Van POS", PAGE_WIDTH / 2f, y + 34f, footPaint)
    }
}
