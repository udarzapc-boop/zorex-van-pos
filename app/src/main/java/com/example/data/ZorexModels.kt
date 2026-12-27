package com.example.data

enum class ActiveScreen {
    LOGIN,
    MAIN,
    SHOP_HUB,
    NEW_INVOICE,
    COLLECT_PAYMENT,
    ISSUE_SAMPLE,
    SALES_RETURN,
    ADD_CUSTOMER,
    RECEIPT_VIEW,
    PRINTER_SETUP,
    QUICK_MENU,
    API_SETTINGS,
    SYNC_QUEUE,
    CONFIRM_DUTY_OFF,
    DUTY_REPORT
}

enum class MainTab {
    OVERVIEW,
    ROUTES_SHOPS,
    VAN_STOCK,
    RECEIPTS
}

enum class SalesChartRange {
    TODAY,
    WEEKLY
}

data class RepUser(
    val userId: String,
    val username: String,
    val password: String,
    val fullName: String,
    val roleName: String,
    val status: String,
    val phone: String = "",
    val vehicleNo: String = ""
)

data class LoadedItem(
    val productId: String,
    val productName: String,
    val sku: String,
    val loadedQty: Int,
    val unitPrice: Double
)

data class VanLoading(
    val loadingId: String,
    val repId: String,
    val vehicleNo: String,
    val date: String,
    val status: String,
    val items: List<LoadedItem>
)

data class VanStockItem(
    val productId: String,
    val productName: String,
    val sku: String,
    val category: String,
    val unit: String,
    val loadedQty: Int,
    val soldQty: Int,
    val freeQty: Int,
    val remainingQty: Int,
    val wholesalePrice: Double,
    val retailPrice: Double
)

data class RouteInfo(
    val routeId: String,
    val routeName: String,
    val repId: String,
    val area: String = ""
)

data class Customer(
    val customerId: String,
    val shopName: String,
    val ownerName: String,
    val phone: String,
    val address: String,
    val routeId: String,
    val creditLimit: Double,
    val creditBalance: Double,
    val status: String = "Active"
)

data class Product(
    val productId: String,
    val productName: String,
    val sku: String,
    val category: String,
    val unit: String,
    val wholesalePrice: Double,
    val retailPrice: Double
)

data class InvoiceLine(
    val productId: String,
    val productName: String,
    val qty: Int,
    val freeQty: Int,
    val unitPrice: Double,
    val lineTotal: Double
)

data class InvoiceRecord(
    val invoiceId: String,
    val date: String,
    val timestamp: String,
    val customerId: String,
    val shopName: String,
    val repId: String,
    val loadingId: String,
    val vehicleNo: String,
    val paymentType: String,
    val grossTotal: Double,
    val discount: Double,
    val netTotal: Double,
    val paidAmount: Double,
    val balanceDue: Double,
    val items: List<InvoiceLine>,
    val isSynced: Boolean = true
)

data class CollectionRecord(
    val collectionId: String,
    val date: String,
    val timestamp: String,
    val customerId: String,
    val shopName: String,
    val repId: String,
    val amount: Double,
    val paymentMethod: String,
    val referenceNo: String,
    val previousBalance: Double,
    val newBalance: Double,
    val isSynced: Boolean = true
)

data class ReturnRecord(
    val returnId: String,
    val date: String,
    val timestamp: String,
    val customerId: String,
    val shopName: String,
    val repId: String,
    val loadingId: String,
    val returnType: String,
    val deductCredit: Boolean,
    val totalValue: Double,
    val notes: String,
    val items: List<InvoiceLine>,
    val isSynced: Boolean = true
)

data class InvoiceTemplateConfig(
    val companyName: String = "ZOREX DISTRIBUTION",
    val tagline: String = "Field Sales & Van Distribution",
    val address: String = "Colombo, Sri Lanka",
    val phone: String = "+94 11 234 5678",
    val showCustomerBalance: Boolean = true,
    val footerNote: String = "Thank you for your business!"
)

enum class OutboxStatus {
    PENDING,
    FAILED
}

data class OutboxItem(
    val id: String,
    val docNumber: String,
    val actionType: String,
    val label: String,
    val shopName: String,
    val amount: Double,
    val createdAt: String,
    val itemSummary: String,
    val payloadJson: String,
    val receiptData: ReceiptData? = null,
    val status: OutboxStatus = OutboxStatus.PENDING,
    val errorReason: String = ""
)

data class PrinterConfig(
    val paperWidthMm: Int = 58,
    val selectedMac: String = "",
    val selectedName: String = ""
) {
    val columns: Int get() = if (paperWidthMm == 80) 48 else 32
}

data class PairedBluetoothPrinter(
    val name: String,
    val mac: String
)

data class ReceiptData(
    val docType: String, // "INVOICE", "SAMPLE", "PAYMENT RECEIPT", "SALES RETURN"
    val docNumber: String,
    val timestamp: String,
    val shopName: String,
    val ownerName: String,
    val shopPhone: String,
    val repName: String,
    val vehicleNo: String,
    val paymentMethod: String,
    val lines: List<InvoiceLine>,
    val grossTotal: Double,
    val discount: Double,
    val netTotal: Double,
    val paidAmount: Double,
    val balanceDue: Double,
    val customerTotalCredit: Double,
    val notes: String = ""
)

data class ChartDataPoint(
    val label: String,
    val amount: Double
)

data class ToastMessage(
    val id: Long = System.currentTimeMillis(),
    val text: String,
    val isError: Boolean = false
)

data class ShiftState(
    val isDutyOn: Boolean = false,
    val dutyOnTime: String = "",
    val dutyOffTime: String = "",
    val shiftDate: String = ""
)

data class DayEndReportRow(
    val index: Int,
    val shopName: String,
    val docRef: String,
    val time: String,
    val mode: String, // "Cash", "Credit", "Cr. Paid", "Return"
    val amount: Double,
    val isDeduction: Boolean = false
)

data class DayEndReportData(
    val repName: String,
    val repUsername: String,
    val vehicleNo: String,
    val loadingId: String,
    val assignedRoute: String,
    val shiftDate: String,
    val dutyOnTime: String,
    val dutyOffTime: String,
    val shiftDuration: String,
    val totalDaySales: Double,
    val cashSalesTotal: Double,
    val creditSalesTotal: Double,
    val cashInHand: Double,
    val cashBillsTotal: Double,
    val creditCollectionsTotal: Double,
    val chequeBankCollectionsTotal: Double,
    val creditGivenToday: Double,
    val totalReturnsAmount: Double,
    val totalReturnUnits: Int,
    val rows: List<DayEndReportRow>,
    val netTotalAmount: Double,
    val pdfFileName: String,
    val savedPdfPath: String = "",
    val savedToDownloads: Boolean = false
)
