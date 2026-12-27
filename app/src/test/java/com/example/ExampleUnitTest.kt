package com.example

import com.example.data.InvoiceLine
import com.example.data.InvoiceTemplateConfig
import com.example.data.ReceiptData
import com.example.data.SafeHelpers
import com.example.data.ThermalReceiptFormatter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {
    @Test
    fun safeHelpers_handleBlankAndInvalidValues() {
        assertEquals(0.0, SafeHelpers.safeNum(null), 0.001)
        assertEquals(0.0, SafeHelpers.safeNum(""), 0.001)
        assertEquals(1250.5, SafeHelpers.safeNum("Rs. 1,250.50"), 0.001)
        assertEquals("0.00", SafeHelpers.safeMoney(null))
        assertEquals("1,250.50", SafeHelpers.safeMoney("1250.5"))
    }

    @Test
    fun thermalReceiptFormatter_formatsWithinColumnWidth() {
        val receipt = ReceiptData(
            docType = "INVOICE",
            docNumber = "INV-1001",
            timestamp = "2026-12-08 10:15:00",
            shopName = "Lanka Traders",
            ownerName = "Nimal",
            shopPhone = "0771234567",
            repName = "Kasun",
            vehicleNo = "WP LB-4582",
            paymentMethod = "Cash",
            lines = listOf(InvoiceLine("P1", "Biscuit Pack", 5, 1, 100.0, 500.0)),
            grossTotal = 500.0,
            discount = 0.0,
            netTotal = 500.0,
            paidAmount = 500.0,
            balanceDue = 0.0,
            customerTotalCredit = 0.0
        )
        val out32 = ThermalReceiptFormatter.formatReceipt(receipt, InvoiceTemplateConfig(), 32)
        assertTrue(out32.contains("INV-1001"))
        assertTrue(out32.contains("Lanka Traders"))
        assertTrue(out32.lines().all { it.length <= 32 })
    }

    @Test
    fun extractSheetId_parsesFullSpreadsheetUrlAndRawId() {
        val fullUrl = "https://docs.google.com/spreadsheets/d/1AbCdEfGhIjKlMnOpQrStUvWxYz123456/edit#gid=0"
        assertEquals("1AbCdEfGhIjKlMnOpQrStUvWxYz123456", com.example.data.ZorexLocalStorage.extractSheetId(fullUrl))
        assertEquals("my_sheet_id_99", com.example.data.ZorexLocalStorage.extractSheetId("  my_sheet_id_99  "))
        assertEquals(com.example.data.ZorexLocalStorage.DEFAULT_API_URL, com.example.data.ZorexApiClient.getApiUrl())
    }

    @Test
    fun uiState_countsPendingAndFailedOutboxItems() {
        val pending = com.example.data.OutboxItem(
            id = "OBX-1",
            docNumber = "INV-101",
            actionType = "createInvoice",
            label = "Invoice",
            shopName = "A-Mart",
            amount = 1500.0,
            createdAt = "2026-12-10 10:00:00",
            itemSummary = "Item A x2",
            payloadJson = "{}",
            status = com.example.data.OutboxStatus.PENDING
        )
        val failed = pending.copy(
            id = "OBX-2",
            docNumber = "INV-102",
            status = com.example.data.OutboxStatus.FAILED,
            errorReason = "Invalid Sheet ID"
        )
        val state = com.example.ui.ZorexUiState(outbox = listOf(pending, failed))
        assertEquals(1, state.pendingOutboxCount)
        assertEquals(1, state.failedOutboxCount)
    }

    @Test
    fun dayEndReportCalculator_computesTotalsAndShiftDuration() {
        val duration = com.example.data.DayEndReportCalculator.calculateShiftDuration(
            "2026-12-10 08:15:00",
            "2026-12-10 17:45:00"
        )
        assertEquals("9h 30m", duration)

        val today = SafeHelpers.todayIsoDate()
        val rep = com.example.data.RepUser("R1", "kasun.rep", "123", "Kasun Perera", "Sales Rep", "Active", "0771234567", "WP LB-4582")
        val inv1 = com.example.data.InvoiceRecord("INV-1", today, "$today 09:30:00", "C1", "Shop A", "R1", "LD-1", "WP LB-4582", "Cash", 2000.0, 0.0, 2000.0, 2000.0, 0.0, emptyList())
        val inv2 = com.example.data.InvoiceRecord("INV-2", today, "$today 11:00:00", "C2", "Shop B", "R1", "LD-1", "WP LB-4582", "Credit", 3000.0, 0.0, 3000.0, 500.0, 2500.0, emptyList())
        val col1 = com.example.data.CollectionRecord("COL-1", today, "$today 12:10:00", "C3", "Shop C", "R1", 1200.0, "Cash", "R-1", 1500.0, 300.0)
        val ret1 = com.example.data.ReturnRecord("RET-1", today, "$today 14:00:00", "C1", "Shop A", "R1", "LD-1", "Damaged", true, 400.0, "", listOf(InvoiceLine("P1", "Item 1", 2, 0, 200.0, 400.0)))

        val report = com.example.data.DayEndReportCalculator.buildReportData(
            rep = rep,
            activeLoading = null,
            routes = listOf(com.example.data.RouteInfo("RT-1", "Colombo South", "R1")),
            invoices = listOf(inv1, inv2),
            collections = listOf(col1),
            returns = listOf(ret1),
            shiftState = com.example.data.ShiftState(false, "$today 08:00:00", "$today 17:00:00", today),
            dutyOffTime = "$today 17:00:00"
        )

        assertEquals(5000.0, report.totalDaySales, 0.001)
        assertEquals(2500.0, report.cashBillsTotal, 0.001)
        assertEquals(1200.0, report.creditCollectionsTotal, 0.001)
        assertEquals(3700.0, report.cashInHand, 0.001)
        assertEquals(2500.0, report.creditGivenToday, 0.001)
        assertEquals(400.0, report.totalReturnsAmount, 0.001)
        assertEquals(2, report.totalReturnUnits)
        assertEquals(4, report.rows.size)
        assertEquals("ZOREX_DayEnd_kasun_rep_$today.pdf", report.pdfFileName)

        val thermal = ThermalReceiptFormatter.formatDayEndSummary(report, InvoiceTemplateConfig(), 32)
        assertTrue(thermal.contains("DAY-END SHIFT SUMMARY"))
        assertTrue(thermal.contains("3,700.00"))
    }
}
