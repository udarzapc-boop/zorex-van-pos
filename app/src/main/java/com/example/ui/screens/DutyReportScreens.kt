package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.DayEndReportData
import com.example.data.SafeHelpers
import com.example.ui.ZorexUiState
import com.example.ui.components.ZorexCard
import com.example.ui.components.ZorexSubScreenHeader
import com.example.ui.theme.*

private val SoftOrangeBg = Color(0xFFFFF7ED)
private val SoftOrangeBorder = Color(0xFFFED7AA)
private val SoftOrangeText = Color(0xFFEA580C)
private val SoftRedBg = Color(0xFFFEF2F2)
private val SoftRedBorder = Color(0xFFFECACA)
private val SoftRedText = Color(0xFFDC2626)

@Composable
fun ConfirmDutyOffScreen(
    state: ZorexUiState,
    previewReport: DayEndReportData?,
    onBack: () -> Unit,
    onConfirmDutyOff: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ZorexBackground),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        ZorexSubScreenHeader(
            title = "Close Shift & Duty OFF",
            subtitle = "Confirm Day-End Handover & PDF Report",
            onBack = onBack
        )

        Column(
            modifier = Modifier
                .widthIn(max = 480.dp)
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            ZorexCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = CoralSoftBg,
                        modifier = Modifier.size(46.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.AssignmentTurnedIn,
                                contentDescription = null,
                                tint = CoralOrangeDark,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Ready to End Today's Shift?",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = TextPrimary
                        )
                        Text(
                            text = "Turning Duty OFF locks billing and immediately generates & downloads your A4 Day-End Summary PDF.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                if (previewReport != null) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = ZorexBackground,
                        border = BorderStroke(1.dp, ZorexLavenderBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            InfoKeyValueRow("Sales Rep", "${previewReport.repName} (${previewReport.repUsername})")
                            InfoKeyValueRow(
                                "Vehicle / Loading",
                                listOf(previewReport.vehicleNo, previewReport.loadingId)
                                    .filter { it.isNotBlank() }
                                    .joinToString(" • ")
                                    .ifBlank { "N/A" }
                            )
                            InfoKeyValueRow("Assigned Route", previewReport.assignedRoute)
                            InfoKeyValueRow("Duty ON Time", previewReport.dutyOnTime, valueColor = EmeraldGreen)
                            InfoKeyValueRow("Est. Duration", previewReport.shiftDuration, valueColor = RoyalViolet)
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = RoyalViolet,
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(
                                    "TOTAL DAY SALES",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.85f)
                                )
                                Text(
                                    "Rs. ${SafeHelpers.safeMoney(previewReport.totalDaySales)}",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                                    color = Color.White
                                )
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = EmeraldGreen,
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(
                                    "CASH HANDOVER",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.85f)
                                )
                                Text(
                                    "Rs. ${SafeHelpers.safeMoney(previewReport.cashInHand)}",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                                    color = Color.White
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = SoftOrangeBg,
                            border = BorderStroke(1.dp, SoftOrangeBorder),
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text("CREDIT GIVEN", style = MaterialTheme.typography.labelSmall, color = SoftOrangeText)
                                Text(
                                    "Rs. ${SafeHelpers.safeMoney(previewReport.creditGivenToday)}",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = SoftOrangeText
                                )
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = SoftRedBg,
                            border = BorderStroke(1.dp, SoftRedBorder),
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text("SALES RETURNS", style = MaterialTheme.typography.labelSmall, color = SoftRedText)
                                Text(
                                    "Rs. ${SafeHelpers.safeMoney(previewReport.totalReturnsAmount)}",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = SoftRedText
                                )
                            }
                        }
                    }
                }
            }

            if (state.outbox.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = AmberSoftBg,
                    border = BorderStroke(1.dp, AmberWarning.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Filled.Info, contentDescription = null, tint = AmberWarning)
                        Text(
                            text = "${state.outbox.size} transaction(s) are still in Sync Queue (${state.failedOutboxCount} failed, ${state.pendingOutboxCount} pending). They are included in this shift report and remain safely queued.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextPrimary
                        )
                    }
                }
            }

            Button(
                onClick = onConfirmDutyOff,
                enabled = !state.isGeneratingReport,
                shape = RoundedCornerShape(18.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = RoyalViolet,
                    contentColor = Color.White
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("confirm_duty_off_button")
            ) {
                if (state.isGeneratingReport) {
                    CircularProgressIndicator(
                        color = Color.White,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text("Generating PDF Report...", fontWeight = FontWeight.Bold)
                } else {
                    Icon(Icons.Filled.PictureAsPdf, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Confirm Duty OFF & Download Report", fontWeight = FontWeight.Bold)
                }
            }

            OutlinedButton(
                onClick = onBack,
                enabled = !state.isGeneratingReport,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, ZorexLavenderBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("cancel_duty_off_button")
            ) {
                Text("Cancel — Keep Duty ON", color = TextPrimary, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
fun DutyReportScreen(
    state: ZorexUiState,
    onDone: () -> Unit,
    onDownloadPdfAgain: () -> Unit,
    onThermalPrint: (String) -> Unit,
    onShareWhatsApp: () -> Unit,
    onOpenPrinterSetup: () -> Unit
) {
    val report = state.dayEndReport
    var showThermalPanel by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ZorexBackground),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        ZorexSubScreenHeader(
            title = "Day-End Shift Report",
            subtitle = report?.pdfFileName ?: "Shift Closed",
            onBack = onDone,
            trailing = {
                TextButton(
                    onClick = onDone,
                    modifier = Modifier.testTag("duty_report_done_header_button")
                ) {
                    Text("Done", color = RoyalViolet, fontWeight = FontWeight.Bold)
                }
            }
        )

        if (report == null) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("No shift report generated yet.", color = TextSecondary)
            }
            return
        }

        Column(
            modifier = Modifier
                .widthIn(max = 480.dp)
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // PDF Saved Confirmation Chip
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = EmeraldSoftBg,
                border = BorderStroke(1.dp, EmeraldGreen.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = EmeraldGreen, modifier = Modifier.size(18.dp))
                    Text(
                        text = if (report.savedToDownloads)
                            "Saved to Downloads/${report.pdfFileName}"
                        else
                            "Report saved as ${report.pdfFileName}",
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                        color = EmeraldGreen
                    )
                }
            }

            // Styled A4 Report Preview Card
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = ZorexSurface,
                border = BorderStroke(1.dp, ZorexLavenderBorder),
                shadowElevation = 6.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    // 1. Top Royal Violet Header Banner (#6D38F3)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(RoyalViolet)
                            .padding(16.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                                Text(
                                    text = "ZOREX VAN POS — DAY-END SHIFT & SALES SUMMARY REPORT",
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontWeight = FontWeight.ExtraBold,
                                        lineHeight = 18.sp
                                    ),
                                    color = Color.White
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "${state.invoiceTemplate.companyName} • ${state.invoiceTemplate.address}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.88f)
                                )
                                Text(
                                    text = state.invoiceTemplate.phone,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.82f)
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = RoyalVioletDark
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = "SHIFT CLOSED",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = FontWeight.ExtraBold,
                                            fontSize = 10.sp
                                        ),
                                        color = Color.White
                                    )
                                    Text(
                                        text = report.shiftDate,
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                        color = ZorexLavenderBanner
                                    )
                                }
                            }
                        }
                    }

                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // 2. Soft Lavender Info Box (#F5F3FF)
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = ZorexBackground,
                            border = BorderStroke(1.dp, ZorexLavenderBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text("Sales Rep", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                                    Text(
                                        "${report.repName} (${report.repUsername})",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = TextPrimary
                                    )
                                    Text("Vehicle / Loading ID", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                                    Text(
                                        listOf(report.vehicleNo, report.loadingId).filter { it.isNotBlank() }.joinToString(" • ").ifBlank { "N/A" },
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = TextPrimary
                                    )
                                    Text("Assigned Route", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                                    Text(
                                        report.assignedRoute,
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = TextPrimary
                                    )
                                }
                                Column(
                                    modifier = Modifier.weight(1f),
                                    horizontalAlignment = Alignment.End,
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text("Duty ON Time", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                                    Text(
                                        report.dutyOnTime,
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = EmeraldGreen,
                                        textAlign = TextAlign.End
                                    )
                                    Text("Duty OFF Time", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                                    Text(
                                        report.dutyOffTime,
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = SoftRedText,
                                        textAlign = TextAlign.End
                                    )
                                    Text("Total Shift Duration", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                                    Text(
                                        report.shiftDuration,
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold),
                                        color = RoyalViolet,
                                        textAlign = TextAlign.End
                                    )
                                }
                            }
                        }

                        // 3. 2x2 Financial Summary Cards
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = RoyalViolet,
                                modifier = Modifier.weight(1f)
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text(
                                        "TOTAL DAY SALES",
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                                        color = Color.White.copy(alpha = 0.85f)
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        "Rs. ${SafeHelpers.safeMoney(report.totalDaySales)}",
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                                        color = Color.White
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        "Cash: ${SafeHelpers.safeMoney(report.cashSalesTotal)}\nCredit: ${SafeHelpers.safeMoney(report.creditSalesTotal)}",
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                        color = Color.White.copy(alpha = 0.85f)
                                    )
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = EmeraldGreen,
                                modifier = Modifier.weight(1f)
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text(
                                        "CASH IN HAND\n(TO HANDOVER)",
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                                        color = Color.White.copy(alpha = 0.9f)
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        "Rs. ${SafeHelpers.safeMoney(report.cashInHand)}",
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                                        color = Color.White
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        "Bills: ${SafeHelpers.safeMoney(report.cashBillsTotal)}\nColl: ${SafeHelpers.safeMoney(report.creditCollectionsTotal)}",
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                        color = Color.White.copy(alpha = 0.88f)
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = SoftOrangeBg,
                                border = BorderStroke(1.dp, SoftOrangeBorder),
                                modifier = Modifier.weight(1f)
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text(
                                        "CREDIT GIVEN TODAY",
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                                        color = SoftOrangeText
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        "Rs. ${SafeHelpers.safeMoney(report.creditGivenToday)}",
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                                        color = SoftOrangeText
                                    )
                                    Text(
                                        "Credit due on today's bills",
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                        color = TextSecondary
                                    )
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = SoftRedBg,
                                border = BorderStroke(1.dp, SoftRedBorder),
                                modifier = Modifier.weight(1f)
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text(
                                        "TOTAL SALES RETURNS",
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                                        color = SoftRedText
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        "Rs. ${SafeHelpers.safeMoney(report.totalReturnsAmount)}",
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                                        color = SoftRedText
                                    )
                                    Text(
                                        "${report.totalReturnUnits} returned unit(s)",
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                        color = TextSecondary
                                    )
                                }
                            }
                        }

                        // 4. Billed Shops Table
                        Text(
                            text = "Billed Shops & Transactions (${report.rows.size})",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = TextPrimary
                        )

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                        ) {
                            // #EFEBFD Header Row
                            Row(
                                modifier = Modifier
                                    .background(ZorexLavenderBanner)
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("#", Modifier.width(24.dp), style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = RoyalVioletDark)
                                Text("Shop Name", Modifier.width(126.dp), style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = RoyalVioletDark)
                                Text("Invoice / Ref", Modifier.width(86.dp), style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = RoyalVioletDark)
                                Text("Time", Modifier.width(46.dp), style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = RoyalVioletDark)
                                Text("Mode", Modifier.width(58.dp), style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = RoyalVioletDark)
                                Text(
                                    "Amount (Rs.)",
                                    Modifier.width(86.dp),
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = RoyalVioletDark,
                                    textAlign = TextAlign.End
                                )
                            }

                            if (report.rows.isEmpty()) {
                                Box(
                                    modifier = Modifier
                                        .width(446.dp)
                                        .padding(16.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        "No billed shops, collections, or returns logged today.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextMuted
                                    )
                                }
                            } else {
                                report.rows.forEach { row ->
                                    val modeColor = when (row.mode) {
                                        "Cash" -> EmeraldGreen
                                        "Credit" -> SoftOrangeText
                                        "Cr. Paid" -> RoyalViolet
                                        "Return" -> SoftRedText
                                        else -> TextPrimary
                                    }
                                    Row(
                                        modifier = Modifier
                                            .padding(horizontal = 10.dp, vertical = 7.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(row.index.toString(), Modifier.width(24.dp), style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                                        Text(
                                            row.shopName,
                                            Modifier.width(126.dp),
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                            color = TextPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            row.docRef,
                                            Modifier.width(86.dp),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = TextSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(row.time, Modifier.width(46.dp), style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                                        Text(
                                            row.mode,
                                            Modifier.width(58.dp),
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = modeColor
                                        )
                                        val amtText = if (row.isDeduction) "-${SafeHelpers.safeMoney(row.amount)}" else SafeHelpers.safeMoney(row.amount)
                                        Text(
                                            amtText,
                                            Modifier.width(86.dp),
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = if (row.isDeduction) SoftRedText else TextPrimary,
                                            textAlign = TextAlign.End
                                        )
                                    }
                                    HorizontalDivider(color = DividerLight, modifier = Modifier.width(446.dp))
                                }
                            }

                            // Bold Net Total Footer Row
                            Row(
                                modifier = Modifier
                                    .background(ZorexLavenderBanner)
                                    .padding(horizontal = 10.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    "NET TOTAL (Sales + Coll - Returns)",
                                    Modifier.width(340.dp),
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = TextPrimary
                                )
                                Text(
                                    "Rs. ${SafeHelpers.safeMoney(report.netTotalAmount)}",
                                    Modifier.width(86.dp),
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold),
                                    color = RoyalVioletDark,
                                    textAlign = TextAlign.End
                                )
                            }
                        }

                        // 5. Bottom Signature Lines
                        Spacer(modifier = Modifier.height(14.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(18.dp)
                        ) {
                            DashedSignatureBlock(
                                label = "Sales Rep Signature",
                                modifier = Modifier.weight(1f)
                            )
                            DashedSignatureBlock(
                                label = "Cashier / Storekeeper Signature",
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            // Thermal Print Expandable Options (zero modal popup)
            if (showThermalPanel) {
                ZorexCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Thermal Print Summary (${state.printerConfig.paperWidthMm}mm)",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = TextPrimary
                        )
                        TextButton(onClick = onOpenPrinterSetup) {
                            Text("Printer Setup", color = RoyalViolet)
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { onThermalPrint("spp") },
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = RoyalViolet),
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) {
                            Text("Android BT", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            onClick = { onThermalPrint("rawbt") },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) {
                            Text("RawBT", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = RoyalViolet)
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { onThermalPrint("ble") },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) {
                            Text("BLE Print", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
                        }
                        OutlinedButton(
                            onClick = { onThermalPrint("copy") },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) {
                            Text("Copy Text", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))
        }

        // Bottom Action Dock
        Surface(
            color = ZorexSurface,
            shadowElevation = 10.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 480.dp)
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onDownloadPdfAgain,
                        enabled = !state.isGeneratingReport,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = RoyalViolet),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("download_pdf_again_button")
                    ) {
                        Icon(Icons.Outlined.Description, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Download PDF Again", fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = { showThermalPanel = !showThermalPanel },
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, RoyalViolet.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("thermal_print_summary_button")
                    ) {
                        Icon(Icons.Outlined.Print, contentDescription = null, tint = RoyalViolet, modifier = Modifier.size(17.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Thermal Print Summary", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = RoyalViolet, maxLines = 1)
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onShareWhatsApp,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldGreen),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("share_whatsapp_button")
                    ) {
                        Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Share via WhatsApp", fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = onDone,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, ZorexLavenderBorder),
                        modifier = Modifier
                            .weight(0.7f)
                            .height(48.dp)
                            .testTag("duty_report_done_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, tint = TextPrimary, modifier = Modifier.size(17.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Done", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
                    }
                }
            }
        }
    }
}

@Composable
private fun InfoKeyValueRow(
    label: String,
    value: String,
    valueColor: Color = TextPrimary
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
            color = valueColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun DashedSignatureBlock(
    label: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(modifier = Modifier.height(14.dp))
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(2.dp)
        ) {
            drawLine(
                color = Color(0xFF6B6584),
                start = Offset(0f, 0f),
                end = Offset(size.width, 0f),
                strokeWidth = 1.5.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = TextSecondary,
            textAlign = TextAlign.Center
        )
    }
}
