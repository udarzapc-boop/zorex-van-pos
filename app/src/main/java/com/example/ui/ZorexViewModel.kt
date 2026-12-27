package com.example.ui

import android.app.Application
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

data class ZorexUiState(
    val activeScreen: ActiveScreen = ActiveScreen.LOGIN,
    val returnScreen: ActiveScreen = ActiveScreen.MAIN,
    val mainTab: MainTab = MainTab.OVERVIEW,
    val chartRange: SalesChartRange = SalesChartRange.TODAY,
    val selectedChartIndex: Int = 6,
    val sheetId: String = "",
    val currentRep: RepUser? = null,
    val dutyOn: Boolean = false,
    val shiftState: ShiftState = ShiftState(),
    val dayEndReport: DayEndReportData? = null,
    val isGeneratingReport: Boolean = false,
    val isLoggingIn: Boolean = false,
    val isSyncing: Boolean = false,
    val isFlushingOutbox: Boolean = false,
    val isOnline: Boolean = true,
    val isPrinting: Boolean = false,
    val loginError: String? = null,
    val activeLoading: VanLoading? = null,
    val vanStock: List<VanStockItem> = emptyList(),
    val routes: List<RouteInfo> = emptyList(),
    val customers: List<Customer> = emptyList(),
    val products: List<Product> = emptyList(),
    val invoices: List<InvoiceRecord> = emptyList(),
    val collections: List<CollectionRecord> = emptyList(),
    val returns: List<ReturnRecord> = emptyList(),
    val invoiceTemplate: InvoiceTemplateConfig = InvoiceTemplateConfig(),
    val outbox: List<OutboxItem> = emptyList(),
    val printerConfig: PrinterConfig = PrinterConfig(),
    val pairedPrinters: List<PairedBluetoothPrinter> = emptyList(),
    val selectedShop: Customer? = null,
    val currentReceipt: ReceiptData? = null,
    val toast: ToastMessage? = null,
    val apiUrl: String = ZorexLocalStorage.DEFAULT_API_URL,
    val isSettingsUnlocked: Boolean = false,
    val isVerifyingSettingsAuth: Boolean = false,
    val apiAuthError: String? = null,
    val isTestingConnection: Boolean = false,
    val pingResultMessage: String? = null,
    val pingResultSuccess: Boolean? = null
) {
    val pendingOutboxCount: Int
        get() = outbox.count { it.status == OutboxStatus.PENDING }

    val failedOutboxCount: Int
        get() = outbox.count { it.status == OutboxStatus.FAILED }
    val todaySalesTotal: Double
        get() {
            val today = SafeHelpers.todayIsoDate()
            return invoices.filter {
                SafeHelpers.datePart(it.date) == today &&
                    !it.paymentType.equals("Sample", ignoreCase = true)
            }.sumOf { it.netTotal }
        }

    val todayBillsCount: Int
        get() {
            val today = SafeHelpers.todayIsoDate()
            return invoices.count {
                SafeHelpers.datePart(it.date) == today &&
                    !it.paymentType.equals("Sample", ignoreCase = true)
            }
        }

    val todayCashCollected: Double
        get() {
            val today = SafeHelpers.todayIsoDate()
            val invPaid = invoices.filter { SafeHelpers.datePart(it.date) == today }.sumOf { it.paidAmount }
            val colPaid = collections.filter { SafeHelpers.datePart(it.date) == today }.sumOf { it.amount }
            return invPaid + colPaid
        }

    val totalRemainingUnits: Int
        get() = vanStock.sumOf { it.remainingQty }

    val totalRouteCreditDue: Double
        get() = customers.sumOf { it.creditBalance.coerceAtLeast(0.0) }
}

class ZorexViewModel(application: Application) : AndroidViewModel(application) {
    private val storage = ZorexLocalStorage(application.applicationContext)
    private val _uiState = MutableStateFlow(ZorexUiState())
    val uiState: StateFlow<ZorexUiState> = _uiState.asStateFlow()

    private var toastJob: Job? = null
    private var autoSyncJob: Job? = null
    private var connectivityManager: ConnectivityManager? = null
    private var networkCallback: ConnectivityManager.NetworkCallback? = null
    private var allRawInvoices: List<InvoiceRecord> = emptyList()
    private var allRawCollections: List<CollectionRecord> = emptyList()
    private var allRawCustomers: List<Customer> = emptyList()
    private var allRawRoutes: List<RouteInfo> = emptyList()
    private var allRawLoadings: List<VanLoading> = emptyList()
    private var allRawProducts: List<Product> = emptyList()

    init {
        ZorexApiClient.apiUrlProvider = { storage.getApiUrl() }
        // Enforce fresh login on every app launch (never auto-login from stored session)
        storage.clearSession()

        val savedApiUrl = storage.getApiUrl()
        val savedSheetId = storage.getSheetId()
        val savedOutbox = storage.getOutbox()
        val savedPrinter = storage.getPrinterConfig()
        val initialOnline = checkCurrentNetworkConnected()

        _uiState.update {
            it.copy(
                apiUrl = savedApiUrl,
                sheetId = savedSheetId,
                currentRep = null,
                dutyOn = false,
                outbox = savedOutbox,
                printerConfig = savedPrinter,
                isOnline = initialOnline,
                activeScreen = ActiveScreen.LOGIN
            )
        }

        registerConnectivityMonitor()
        startAutoSyncTicker()
    }

    private fun checkCurrentNetworkConnected(): Boolean {
        return runCatching {
            val cm = getApplication<Application>().getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                ?: return true
            val active = cm.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(active) ?: return false
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        }.getOrDefault(true)
    }

    private fun registerConnectivityMonitor() {
        runCatching {
            val cm = getApplication<Application>().getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                ?: return
            connectivityManager = cm
            val callback = object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) {
                    val wasOffline = !_uiState.value.isOnline
                    _uiState.update { it.copy(isOnline = true) }
                    if (wasOffline) {
                        viewModelScope.launch {
                            val s = _uiState.value
                            if (s.currentRep != null && s.pendingOutboxCount > 0) {
                                flushOutboxQueue(includeFailed = false, autoTriggered = true)
                            }
                        }
                    }
                }

                override fun onLost(network: Network) {
                    val stillOnline = checkCurrentNetworkConnected()
                    _uiState.update { it.copy(isOnline = stillOnline) }
                }

                override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
                    val hasNet = networkCapabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                    val wasOffline = !_uiState.value.isOnline
                    _uiState.update { it.copy(isOnline = hasNet) }
                    if (wasOffline && hasNet) {
                        viewModelScope.launch {
                            val s = _uiState.value
                            if (s.currentRep != null && s.pendingOutboxCount > 0) {
                                flushOutboxQueue(includeFailed = false, autoTriggered = true)
                            }
                        }
                    }
                }
            }
            networkCallback = callback
            cm.registerDefaultNetworkCallback(callback)
        }
    }

    private fun startAutoSyncTicker() {
        autoSyncJob?.cancel()
        autoSyncJob = viewModelScope.launch {
            while (true) {
                delay(15_000L)
                val s = _uiState.value
                if (s.isOnline &&
                    s.currentRep != null &&
                    !s.isSyncing &&
                    !s.isFlushingOutbox &&
                    s.outbox.any { it.status == OutboxStatus.PENDING }
                ) {
                    flushOutboxQueue(includeFailed = false, autoTriggered = true)
                }
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        autoSyncJob?.cancel()
        runCatching {
            networkCallback?.let { cb -> connectivityManager?.unregisterNetworkCallback(cb) }
        }
    }

    fun showToast(message: String, isError: Boolean = false) {
        toastJob?.cancel()
        val msg = ToastMessage(text = message, isError = isError)
        _uiState.update { it.copy(toast = msg) }
        toastJob = viewModelScope.launch {
            delay(3000)
            _uiState.update { current ->
                if (current.toast?.id == msg.id) current.copy(toast = null) else current
            }
        }
    }

    fun dismissToast() {
        toastJob?.cancel()
        _uiState.update { it.copy(toast = null) }
    }

    fun login(usernameInput: String, passwordInput: String, sheetIdInput: String) {
        val user = usernameInput.trim()
        val pass = passwordInput.trim()
        val sheet = ZorexLocalStorage.extractSheetId(sheetIdInput)

        if (user.isEmpty() || pass.isEmpty()) {
            _uiState.update { it.copy(loginError = "Please enter your username and password.") }
            return
        }

        _uiState.update { it.copy(isLoggingIn = true, loginError = null) }
        storage.saveSheetId(sheet)

        viewModelScope.launch {
            val result = if (_uiState.value.isOnline) {
                ZorexApiClient.getBootstrapData(sheet)
            } else {
                Result.failure(java.io.IOException("Device is offline"))
            }

            result.fold(
                onSuccess = { json ->
                    storage.saveBootstrapCache(json)
                    authenticateAgainstBootstrap(
                        json = json,
                        user = user,
                        pass = pass,
                        sheet = sheet,
                        isOfflineFallback = false
                    )
                },
                onFailure = { err ->
                    val cached = storage.getBootstrapCache()
                    if (cached != null) {
                        authenticateAgainstBootstrap(
                            json = cached,
                            user = user,
                            pass = pass,
                            sheet = sheet,
                            isOfflineFallback = true
                        )
                    } else {
                        _uiState.update {
                            it.copy(
                                isLoggingIn = false,
                                loginError = "Offline & no cached ERP data available (${err.message ?: "No connection"}). Connect to internet for initial sign-in."
                            )
                        }
                    }
                }
            )
        }
    }

    private fun authenticateAgainstBootstrap(
        json: JSONObject,
        user: String,
        pass: String,
        sheet: String,
        isOfflineFallback: Boolean
    ) {
        val users = BootstrapParser.parseUsers(json)
        val matched = users.firstOrNull {
            it.username.trim().equals(user, ignoreCase = true)
        }
        when {
            matched == null -> {
                _uiState.update {
                    it.copy(
                        isLoggingIn = false,
                        loginError = if (isOfflineFallback) {
                            "Offline: Username \"$user\" not found in cached Users_Roles."
                        } else {
                            "Username \"$user\" not found in Users_Roles."
                        }
                    )
                }
            }
            matched.password.trim() != pass -> {
                _uiState.update {
                    it.copy(
                        isLoggingIn = false,
                        loginError = "Incorrect password for ${matched.fullName}."
                    )
                }
            }
            !matched.status.trim().equals("Active", ignoreCase = true) -> {
                _uiState.update {
                    it.copy(
                        isLoggingIn = false,
                        loginError = "Account is ${matched.status}. Contact admin."
                    )
                }
            }
            else -> {
                storage.clearSession()
                applyBootstrapJson(json, matched)
                val today = SafeHelpers.todayIsoDate()
                val savedShift = storage.getShiftState()
                val restoredShift = if (savedShift.shiftDate == today && savedShift.isDutyOn) {
                    savedShift
                } else {
                    ShiftState(isDutyOn = false, dutyOnTime = "", dutyOffTime = "", shiftDate = today)
                }
                _uiState.update {
                    it.copy(
                        isLoggingIn = false,
                        loginError = null,
                        sheetId = sheet,
                        currentRep = matched,
                        dutyOn = restoredShift.isDutyOn,
                        shiftState = restoredShift,
                        activeScreen = ActiveScreen.MAIN,
                        mainTab = MainTab.OVERVIEW
                    )
                }
                val failedCount = _uiState.value.failedOutboxCount
                val pendingCount = _uiState.value.pendingOutboxCount
                when {
                    failedCount > 0 -> showToast(
                        "⚠️ Sync Failed: $failedCount bill(s) could not sync to ERP. Tap the alert banner to review.",
                        isError = true
                    )
                    isOfflineFallback -> showToast("Offline Login: Loaded cached routes & stock for ${matched.fullName}.")
                    else -> {
                        showToast("Welcome back, ${matched.fullName}!")
                        if (pendingCount > 0 && _uiState.value.isOnline) {
                            viewModelScope.launch {
                                flushOutboxQueue(includeFailed = false, autoTriggered = true)
                            }
                        }
                    }
                }
            }
        }
    }

    fun logout() {
        storage.saveSession(null)
        _uiState.update {
            it.copy(
                currentRep = null,
                dutyOn = false,
                selectedShop = null,
                currentReceipt = null,
                dayEndReport = null,
                activeScreen = ActiveScreen.LOGIN,
                loginError = null
            )
        }
        showToast("Logged out safely.")
    }

    fun toggleDuty() {
        val state = _uiState.value
        if (!state.dutyOn) {
            val now = SafeHelpers.nowTimestamp()
            val today = SafeHelpers.todayIsoDate()
            val nextShift = ShiftState(
                isDutyOn = true,
                dutyOnTime = now,
                dutyOffTime = "",
                shiftDate = today
            )
            storage.saveShiftState(nextShift)
            _uiState.update {
                it.copy(
                    dutyOn = true,
                    shiftState = nextShift
                )
            }
            showToast("Duty ON (${SafeHelpers.shortTime(now)}) — Syncing route & van stock...")
            syncNow()
        } else {
            _uiState.update {
                it.copy(
                    activeScreen = ActiveScreen.CONFIRM_DUTY_OFF,
                    returnScreen = ActiveScreen.MAIN
                )
            }
        }
    }

    fun getDutyOffPreviewReport(): DayEndReportData? {
        val state = _uiState.value
        val rep = state.currentRep ?: return null
        return DayEndReportCalculator.buildReportData(
            rep = rep,
            activeLoading = state.activeLoading,
            routes = state.routes,
            invoices = state.invoices,
            collections = state.collections,
            returns = state.returns,
            shiftState = state.shiftState,
            dutyOffTime = SafeHelpers.nowTimestamp()
        )
    }

    fun confirmDutyOffAndGenerateReport() {
        val state = _uiState.value
        val rep = state.currentRep ?: return
        if (state.isGeneratingReport) return

        val dutyOffNow = SafeHelpers.nowTimestamp()
        val today = SafeHelpers.todayIsoDate()
        val closedShift = ShiftState(
            isDutyOn = false,
            dutyOnTime = state.shiftState.dutyOnTime.ifBlank { "$today 08:00:00" },
            dutyOffTime = dutyOffNow,
            shiftDate = state.shiftState.shiftDate.ifBlank { today }
        )
        storage.saveShiftState(closedShift)

        val baseReport = DayEndReportCalculator.buildReportData(
            rep = rep,
            activeLoading = state.activeLoading,
            routes = state.routes,
            invoices = state.invoices,
            collections = state.collections,
            returns = state.returns,
            shiftState = closedShift,
            dutyOffTime = dutyOffNow
        )

        _uiState.update {
            it.copy(
                dutyOn = false,
                shiftState = closedShift,
                isGeneratingReport = true
            )
        }

        val ctx = getApplication<Application>().applicationContext
        val template = state.invoiceTemplate
        viewModelScope.launch {
            val pdfResult = withContext(Dispatchers.IO) {
                DayEndPdfGenerator.generateAndSavePdf(ctx, baseReport, template)
            }
            pdfResult.fold(
                onSuccess = { res ->
                    val completedReport = baseReport.copy(
                        savedPdfPath = res.internalFilePath,
                        savedToDownloads = res.savedToDownloads
                    )
                    _uiState.update {
                        it.copy(
                            isGeneratingReport = false,
                            dayEndReport = completedReport,
                            activeScreen = ActiveScreen.DUTY_REPORT,
                            returnScreen = ActiveScreen.MAIN
                        )
                    }
                    val destMsg = if (res.savedToDownloads) "Downloads/${res.fileName}" else res.fileName
                    showToast("Duty OFF ✓ PDF saved: $destMsg")
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            isGeneratingReport = false,
                            dayEndReport = baseReport,
                            activeScreen = ActiveScreen.DUTY_REPORT,
                            returnScreen = ActiveScreen.MAIN
                        )
                    }
                    showToast("Duty OFF ✓ Report ready (PDF export warning: ${err.message})", isError = true)
                }
            )
        }
    }

    fun downloadDayEndPdfAgain() {
        val state = _uiState.value
        val report = state.dayEndReport ?: return
        if (state.isGeneratingReport) return
        _uiState.update { it.copy(isGeneratingReport = true) }
        val ctx = getApplication<Application>().applicationContext
        val template = state.invoiceTemplate
        viewModelScope.launch {
            val pdfResult = withContext(Dispatchers.IO) {
                DayEndPdfGenerator.generateAndSavePdf(ctx, report, template)
            }
            pdfResult.fold(
                onSuccess = { res ->
                    _uiState.update {
                        it.copy(
                            isGeneratingReport = false,
                            dayEndReport = report.copy(
                                savedPdfPath = res.internalFilePath,
                                savedToDownloads = res.savedToDownloads
                            )
                        )
                    }
                    val destMsg = if (res.savedToDownloads) "Downloads/${res.fileName}" else res.fileName
                    showToast("Downloaded PDF again: $destMsg ✓")
                },
                onFailure = { err ->
                    _uiState.update { it.copy(isGeneratingReport = false) }
                    showToast("PDF download error: ${err.message}", isError = true)
                }
            )
        }
    }

    fun thermalPrintDayEndSummary(context: Context, mode: String) {
        val state = _uiState.value
        val report = state.dayEndReport ?: return
        val formatted = ThermalReceiptFormatter.formatDayEndSummary(
            report = report,
            template = state.invoiceTemplate,
            cols = state.printerConfig.columns
        )
        when (mode) {
            "spp" -> printViaAndroidBluetooth(formatted)
            "ble" -> printViaBle(formatted)
            "rawbt" -> printViaRawBt(context, formatted)
            "copy" -> copyReceiptToClipboard(context, formatted)
        }
    }

    fun shareDayEndReportViaWhatsApp(context: Context) {
        val state = _uiState.value
        val report = state.dayEndReport ?: return
        val summaryText = DayEndReportCalculator.buildWhatsAppSummaryText(report, state.invoiceTemplate)
        val pdfUri = if (report.savedPdfPath.isNotBlank()) {
            DayEndPdfGenerator.getShareUri(context, report.savedPdfPath)
        } else null

        try {
            val baseIntent = Intent(Intent.ACTION_SEND).apply {
                if (pdfUri != null) {
                    type = "application/pdf"
                    putExtra(Intent.EXTRA_STREAM, pdfUri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                } else {
                    type = "text/plain"
                }
                putExtra(Intent.EXTRA_SUBJECT, "ZOREX Day-End Report - ${report.shiftDate}")
                putExtra(Intent.EXTRA_TEXT, summaryText)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }

            val pm = context.packageManager
            val whatsappPkg = listOf("com.whatsapp", "com.whatsapp.w4b").firstOrNull { pkg ->
                runCatching { pm.getPackageInfo(pkg, 0) }.isSuccess
            }
            if (whatsappPkg != null) {
                val targeted = Intent(baseIntent).apply { setPackage(whatsappPkg) }
                context.startActivity(targeted)
            } else {
                val chooser = Intent.createChooser(baseIntent, "Share Day-End Report").apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(chooser)
            }
        } catch (e: Exception) {
            showToast("Unable to open WhatsApp share sheet: ${e.message}", isError = true)
        }
    }

    fun syncNow() {
        val rep = _uiState.value.currentRep ?: return
        if (_uiState.value.isSyncing) return

        _uiState.update { it.copy(isSyncing = true) }
        val sheet = _uiState.value.sheetId

        viewModelScope.launch {
            val flushSummary = flushOutboxInternal(includeFailed = true)

            val bootstrapResult = ZorexApiClient.getBootstrapData(sheet)
            bootstrapResult.fold(
                onSuccess = { json ->
                    storage.saveBootstrapCache(json)
                    applyBootstrapJson(json, rep)
                    _uiState.update { it.copy(isSyncing = false, isOnline = true) }
                    when {
                        flushSummary.failedCount > 0 -> showToast(
                            "⚠️ Sync Failed: ${flushSummary.failedCount} bill(s) rejected by ERP. Tap Sync Queue to inspect.",
                            isError = true
                        )
                        flushSummary.syncedCount > 0 -> showToast(
                            "Synced ${flushSummary.syncedCount} queued bill(s) & refreshed ERP data ✓"
                        )
                        flushSummary.pendingNetworkCount > 0 -> showToast(
                            "Refreshed ERP; ${flushSummary.pendingNetworkCount} item(s) still waiting."
                        )
                        else -> showToast("ERP data synced successfully ✓")
                    }
                },
                onFailure = { err ->
                    _uiState.update { it.copy(isSyncing = false) }
                    when {
                        flushSummary.failedCount > 0 -> showToast(
                            "⚠️ Sync Failed: ${flushSummary.failedCount} bill(s) could not sync to ERP.",
                            isError = true
                        )
                        flushSummary.syncedCount > 0 -> showToast(
                            "Uploaded ${flushSummary.syncedCount} bill(s), refresh failed: ${err.message}",
                            isError = true
                        )
                        else -> showToast(
                            "Offline mode: ${err.message ?: "Unable to reach ERP"}",
                            isError = true
                        )
                    }
                }
            )
        }
    }

    fun syncAllOutboxNow() {
        if (_uiState.value.isFlushingOutbox || _uiState.value.isSyncing) return
        viewModelScope.launch {
            flushOutboxQueue(includeFailed = true, autoTriggered = false)
        }
    }

    fun retryOutboxItem(itemId: String) {
        if (_uiState.value.isFlushingOutbox) return
        val item = _uiState.value.outbox.firstOrNull { it.id == itemId } ?: return
        val payload = runCatching { JSONObject(item.payloadJson) }.getOrNull()
        if (payload == null) {
            val next = _uiState.value.outbox.filterNot { it.id == itemId }
            storage.saveOutbox(next)
            _uiState.update { it.copy(outbox = next) }
            showToast("Corrupted payload removed from queue.", isError = true)
            return
        }

        _uiState.update { it.copy(isFlushingOutbox = true) }
        val sheet = _uiState.value.sheetId
        viewModelScope.launch {
            when (val outcome = ZorexApiClient.postPayloadDetailed(payload, sheet)) {
                is ZorexApiClient.PostOutcome.Success -> {
                    val remaining = _uiState.value.outbox.filterNot { it.id == itemId }
                    storage.saveOutbox(remaining)
                    _uiState.update { st ->
                        markDocumentSynced(st, item).copy(
                            outbox = remaining,
                            isFlushingOutbox = false,
                            isOnline = true
                        )
                    }
                    showToast("Synced ${item.docNumber} to ERP ✓")
                }
                is ZorexApiClient.PostOutcome.NetworkError -> {
                    val updated = _uiState.value.outbox.map {
                        if (it.id == itemId) it.copy(status = OutboxStatus.PENDING, errorReason = "") else it
                    }
                    storage.saveOutbox(updated)
                    _uiState.update {
                        it.copy(
                            outbox = updated,
                            isFlushingOutbox = false,
                            isOnline = false
                        )
                    }
                    showToast("No signal — moved back to Pending Offline queue.")
                }
                is ZorexApiClient.PostOutcome.ServerRejected -> {
                    val updated = _uiState.value.outbox.map {
                        if (it.id == itemId) it.copy(status = OutboxStatus.FAILED, errorReason = outcome.reason) else it
                    }
                    storage.saveOutbox(updated)
                    _uiState.update {
                        it.copy(
                            outbox = updated,
                            isFlushingOutbox = false,
                            isOnline = true
                        )
                    }
                    showToast("⚠️ Sync Failed: ${outcome.reason}", isError = true)
                }
            }
        }
    }

    private data class FlushSummary(
        val syncedCount: Int,
        val failedCount: Int,
        val pendingNetworkCount: Int
    )

    private suspend fun flushOutboxQueue(includeFailed: Boolean, autoTriggered: Boolean) {
        if (_uiState.value.isFlushingOutbox) return
        val summary = flushOutboxInternal(includeFailed = includeFailed)
        when {
            summary.failedCount > 0 -> showToast(
                "⚠️ Sync Failed: ${summary.failedCount} bill(s) could not sync to ERP. Tap to inspect.",
                isError = true
            )
            summary.syncedCount > 0 -> showToast(
                if (autoTriggered) "Auto-synced ${summary.syncedCount} offline bill(s) to ERP ✓"
                else "Synced ${summary.syncedCount} bill(s) to ERP ✓"
            )
            !autoTriggered && summary.pendingNetworkCount > 0 -> showToast(
                "Offline — ${summary.pendingNetworkCount} bill(s) waiting for signal."
            )
            !autoTriggered && summary.syncedCount == 0 && summary.failedCount == 0 -> showToast(
                "All bills are already synced ✓"
            )
        }
    }

    private suspend fun flushOutboxInternal(includeFailed: Boolean): FlushSummary {
        val snapshot = _uiState.value.outbox
        val toProcess = if (includeFailed) snapshot else snapshot.filter { it.status == OutboxStatus.PENDING }
        if (toProcess.isEmpty()) {
            return FlushSummary(
                syncedCount = 0,
                failedCount = snapshot.count { it.status == OutboxStatus.FAILED },
                pendingNetworkCount = snapshot.count { it.status == OutboxStatus.PENDING }
            )
        }

        _uiState.update { it.copy(isFlushingOutbox = true) }
        val sheet = _uiState.value.sheetId
        var currentList = _uiState.value.outbox.toMutableList()
        var syncedCount = 0
        var networkDropped = false

        for (target in toProcess) {
            if (networkDropped) break
            val payload = runCatching { JSONObject(target.payloadJson) }.getOrNull()
            if (payload == null) {
                currentList.removeAll { it.id == target.id }
                continue
            }

            when (val outcome = ZorexApiClient.postPayloadDetailed(payload, sheet)) {
                is ZorexApiClient.PostOutcome.Success -> {
                    syncedCount++
                    currentList.removeAll { it.id == target.id }
                    _uiState.update { st -> markDocumentSynced(st, target) }
                }
                is ZorexApiClient.PostOutcome.NetworkError -> {
                    networkDropped = true
                    val idx = currentList.indexOfFirst { it.id == target.id }
                    if (idx >= 0) {
                        currentList[idx] = currentList[idx].copy(status = OutboxStatus.PENDING, errorReason = "")
                    }
                    _uiState.update { it.copy(isOnline = false) }
                }
                is ZorexApiClient.PostOutcome.ServerRejected -> {
                    val idx = currentList.indexOfFirst { it.id == target.id }
                    if (idx >= 0) {
                        currentList[idx] = currentList[idx].copy(
                            status = OutboxStatus.FAILED,
                            errorReason = outcome.reason
                        )
                    }
                    _uiState.update { it.copy(isOnline = true) }
                }
            }
        }

        // Preserve any brand-new outbox items added while loop was running
        val processedIds = toProcess.map { it.id }.toSet()
        val latestOutbox = _uiState.value.outbox
        val newlyAdded = latestOutbox.filter { it.id !in processedIds && currentList.none { c -> c.id == it.id } }
        val finalOutbox = currentList + newlyAdded

        storage.saveOutbox(finalOutbox)
        _uiState.update { it.copy(outbox = finalOutbox, isFlushingOutbox = false) }

        return FlushSummary(
            syncedCount = syncedCount,
            failedCount = finalOutbox.count { it.status == OutboxStatus.FAILED },
            pendingNetworkCount = finalOutbox.count { it.status == OutboxStatus.PENDING }
        )
    }

    private fun markDocumentSynced(state: ZorexUiState, item: OutboxItem): ZorexUiState {
        return when (item.actionType) {
            "createInvoice" -> state.copy(
                invoices = state.invoices.map {
                    if (it.invoiceId == item.docNumber) it.copy(isSynced = true) else it
                }
            )
            "collectCredit" -> state.copy(
                collections = state.collections.map {
                    if (it.collectionId == item.docNumber) it.copy(isSynced = true) else it
                }
            )
            "saveRecord" -> state.copy(
                returns = state.returns.map {
                    if (it.returnId == item.docNumber) it.copy(isSynced = true) else it
                }
            )
            else -> state
        }
    }

    private fun applyBootstrapJson(json: JSONObject, rep: RepUser) {
        allRawProducts = BootstrapParser.parseProducts(json)
        allRawRoutes = BootstrapParser.parseRoutes(json)
        allRawCustomers = BootstrapParser.parseCustomers(json)
        allRawLoadings = BootstrapParser.parseVanLoadings(json, allRawProducts)
        allRawInvoices = BootstrapParser.parseInvoices(json)
        allRawCollections = BootstrapParser.parseCollections(json)
        val template = BootstrapParser.parseInvoiceTemplate(json)

        val activeLoadings = allRawLoadings.filter { it.status.equals("Active", ignoreCase = true) }
        val repLoading = activeLoadings.firstOrNull {
            it.repId.equals(rep.userId, ignoreCase = true) ||
                it.repId.equals(rep.username, ignoreCase = true)
        } ?: activeLoadings.firstOrNull { it.repId.isBlank() }
            ?: activeLoadings.firstOrNull()

        val repRoutes = allRawRoutes.filter {
            it.repId.equals(rep.userId, ignoreCase = true) ||
                it.repId.equals(rep.username, ignoreCase = true)
        }.let { matched ->
            if (matched.isNotEmpty()) matched
            else allRawRoutes.filter { it.repId.isBlank() }.ifEmpty { allRawRoutes }
        }

        val repRouteIds = repRoutes.map { it.routeId.lowercase() }.toSet()
        val repCustomers = if (repRouteIds.isNotEmpty()) {
            allRawCustomers.filter {
                it.routeId.isBlank() || it.routeId.lowercase() in repRouteIds
            }.ifEmpty { allRawCustomers }
        } else {
            allRawCustomers
        }

        val repInvoices = allRawInvoices.filter {
            it.repId.isBlank() ||
                it.repId.equals(rep.userId, ignoreCase = true) ||
                it.repId.equals(rep.username, ignoreCase = true) ||
                (repLoading != null && it.loadingId.equals(repLoading.loadingId, ignoreCase = true))
        }

        val repCollections = allRawCollections.filter {
            it.repId.isBlank() ||
                it.repId.equals(rep.userId, ignoreCase = true) ||
                it.repId.equals(rep.username, ignoreCase = true)
        }

        // Reconstruct & overlay persisted outbox transactions so offline bills survive fresh app launches
        val currentOutbox = _uiState.value.outbox
        val outboxCustomers = mutableListOf<Customer>()
        val outboxInvoices = mutableListOf<InvoiceRecord>()
        val outboxCollections = mutableListOf<CollectionRecord>()
        val outboxReturns = mutableListOf<ReturnRecord>()
        val creditDeltasByCustomer = mutableMapOf<String, Double>()

        currentOutbox.forEach { obx ->
            val payload = runCatching { JSONObject(obx.payloadJson) }.getOrNull() ?: return@forEach
            when (obx.actionType) {
                "createInvoice" -> {
                    val invObj = payload.optJSONObject("invoice") ?: return@forEach
                    val invId = SafeHelpers.safeStr(invObj.opt("Invoice_ID"), obx.docNumber)
                    if (repInvoices.none { it.invoiceId == invId }) {
                        val custId = SafeHelpers.safeStr(invObj.opt("Customer_ID"))
                        val balDue = SafeHelpers.safeNum(invObj.opt("Balance_Due"))
                        val linesArr = invObj.optJSONArray("Items") ?: JSONArray()
                        val lines = buildList {
                            for (i in 0 until linesArr.length()) {
                                val lo = linesArr.optJSONObject(i) ?: continue
                                add(
                                    InvoiceLine(
                                        productId = SafeHelpers.safeStr(lo.opt("Product_ID")),
                                        productName = SafeHelpers.safeStr(lo.opt("Product_Name")),
                                        qty = SafeHelpers.safeInt(lo.opt("Qty")),
                                        freeQty = SafeHelpers.safeInt(lo.opt("Free_Qty")),
                                        unitPrice = SafeHelpers.safeNum(lo.opt("Unit_Price")),
                                        lineTotal = SafeHelpers.safeNum(lo.opt("Line_Total"))
                                    )
                                )
                            }
                        }
                        outboxInvoices.add(
                            InvoiceRecord(
                                invoiceId = invId,
                                date = SafeHelpers.datePart(SafeHelpers.safeStr(invObj.opt("Date"))),
                                timestamp = SafeHelpers.safeStr(invObj.opt("Timestamp"), obx.createdAt),
                                customerId = custId,
                                shopName = SafeHelpers.safeStr(invObj.opt("Shop_Name"), obx.shopName),
                                repId = SafeHelpers.safeStr(invObj.opt("Rep_ID"), rep.userId),
                                loadingId = SafeHelpers.safeStr(invObj.opt("Loading_ID")),
                                vehicleNo = SafeHelpers.safeStr(invObj.opt("Vehicle_No")),
                                paymentType = SafeHelpers.safeStr(invObj.opt("Payment_Type"), "Cash"),
                                grossTotal = SafeHelpers.safeNum(invObj.opt("Gross_Total")),
                                discount = SafeHelpers.safeNum(invObj.opt("Discount")),
                                netTotal = SafeHelpers.safeNum(invObj.opt("Net_Total")),
                                paidAmount = SafeHelpers.safeNum(invObj.opt("Paid_Amount")),
                                balanceDue = balDue,
                                items = lines,
                                isSynced = false
                            )
                        )
                        if (custId.isNotEmpty() && balDue > 0.0) {
                            creditDeltasByCustomer[custId] = (creditDeltasByCustomer[custId] ?: 0.0) + balDue
                        }
                    }
                }
                "collectCredit" -> {
                    val colObj = payload.optJSONObject("collection") ?: return@forEach
                    val colId = SafeHelpers.safeStr(colObj.opt("Collection_ID"), obx.docNumber)
                    if (repCollections.none { it.collectionId == colId }) {
                        val custId = SafeHelpers.safeStr(colObj.opt("Customer_ID"))
                        val amt = SafeHelpers.safeNum(colObj.opt("Amount"))
                        outboxCollections.add(
                            CollectionRecord(
                                collectionId = colId,
                                date = SafeHelpers.datePart(SafeHelpers.safeStr(colObj.opt("Date"))),
                                timestamp = SafeHelpers.safeStr(colObj.opt("Timestamp"), obx.createdAt),
                                customerId = custId,
                                shopName = SafeHelpers.safeStr(colObj.opt("Shop_Name"), obx.shopName),
                                repId = SafeHelpers.safeStr(colObj.opt("Rep_ID"), rep.userId),
                                amount = amt,
                                paymentMethod = SafeHelpers.safeStr(colObj.opt("Payment_Method"), "Cash"),
                                referenceNo = SafeHelpers.safeStr(colObj.opt("Reference_No")),
                                previousBalance = SafeHelpers.safeNum(colObj.opt("Previous_Balance")),
                                newBalance = SafeHelpers.safeNum(colObj.opt("New_Balance")),
                                isSynced = false
                            )
                        )
                        if (custId.isNotEmpty() && amt > 0.0) {
                            creditDeltasByCustomer[custId] = (creditDeltasByCustomer[custId] ?: 0.0) - amt
                        }
                    }
                }
                "saveRecord" -> {
                    val tab = SafeHelpers.safeStr(payload.opt("tab"))
                    val rec = payload.optJSONObject("record") ?: return@forEach
                    if (tab == "Customers") {
                        val custId = SafeHelpers.safeStr(rec.opt("Customer_ID"), obx.docNumber)
                        if (repCustomers.none { it.customerId == custId }) {
                            outboxCustomers.add(
                                Customer(
                                    customerId = custId,
                                    shopName = SafeHelpers.safeStr(rec.opt("Shop_Name"), obx.shopName),
                                    ownerName = SafeHelpers.safeStr(rec.opt("Owner_Name")),
                                    phone = SafeHelpers.safeStr(rec.opt("Phone")),
                                    address = SafeHelpers.safeStr(rec.opt("Address")),
                                    routeId = SafeHelpers.safeStr(rec.opt("Route_ID")),
                                    creditLimit = SafeHelpers.safeNum(rec.opt("Credit_Limit")),
                                    creditBalance = SafeHelpers.safeNum(rec.opt("Credit_Balance")),
                                    status = SafeHelpers.safeStr(rec.opt("Status"), "Active")
                                )
                            )
                        }
                    } else if (tab == "Returns_Log") {
                        val retId = SafeHelpers.safeStr(rec.opt("Return_ID"), obx.docNumber)
                        val custId = SafeHelpers.safeStr(rec.opt("Customer_ID"))
                        val deduct = rec.optBoolean("Deduct_Credit", false)
                        val totalVal = SafeHelpers.safeNum(rec.opt("Total_Value"))
                        outboxReturns.add(
                            ReturnRecord(
                                returnId = retId,
                                date = SafeHelpers.datePart(SafeHelpers.safeStr(rec.opt("Date"))),
                                timestamp = SafeHelpers.safeStr(rec.opt("Timestamp"), obx.createdAt),
                                customerId = custId,
                                shopName = SafeHelpers.safeStr(rec.opt("Shop_Name"), obx.shopName),
                                repId = SafeHelpers.safeStr(rec.opt("Rep_ID"), rep.userId),
                                loadingId = SafeHelpers.safeStr(rec.opt("Loading_ID")),
                                returnType = SafeHelpers.safeStr(rec.opt("Return_Type")),
                                deductCredit = deduct,
                                totalValue = totalVal,
                                notes = SafeHelpers.safeStr(rec.opt("Notes")),
                                items = obx.receiptData?.lines ?: emptyList(),
                                isSynced = false
                            )
                        )
                        if (deduct && custId.isNotEmpty() && totalVal > 0.0) {
                            creditDeltasByCustomer[custId] = (creditDeltasByCustomer[custId] ?: 0.0) - totalVal
                        }
                    }
                }
            }
        }

        val adjustedCustomers = (outboxCustomers + repCustomers).map { cust ->
            val delta = creditDeltasByCustomer[cust.customerId] ?: 0.0
            if (delta != 0.0) {
                cust.copy(creditBalance = (cust.creditBalance + delta).coerceAtLeast(0.0))
            } else cust
        }

        val existingUnsyncedInv = _uiState.value.invoices.filter { inv ->
            !inv.isSynced && repInvoices.none { r -> r.invoiceId == inv.invoiceId } && outboxInvoices.none { o -> o.invoiceId == inv.invoiceId }
        }
        val existingUnsyncedCol = _uiState.value.collections.filter { col ->
            !col.isSynced && repCollections.none { r -> r.collectionId == col.collectionId } && outboxCollections.none { o -> o.collectionId == col.collectionId }
        }

        val mergedInvoices = (outboxInvoices + existingUnsyncedInv + repInvoices).sortedByDescending { it.timestamp }
        val mergedCollections = (outboxCollections + existingUnsyncedCol + repCollections).sortedByDescending { it.timestamp }
        val mergedReturns = (outboxReturns + _uiState.value.returns.filter { r -> outboxReturns.none { o -> o.returnId == r.returnId } })
            .sortedByDescending { it.timestamp }

        val stock = computeVanStock(repLoading, allRawProducts, mergedInvoices)

        _uiState.update { state ->
            val updatedSelectedShop = state.selectedShop?.let { sel ->
                adjustedCustomers.firstOrNull { it.customerId == sel.customerId } ?: sel
            }
            state.copy(
                activeLoading = repLoading,
                products = allRawProducts,
                routes = repRoutes,
                customers = adjustedCustomers,
                invoices = mergedInvoices,
                collections = mergedCollections,
                returns = mergedReturns,
                invoiceTemplate = template,
                vanStock = stock,
                selectedShop = updatedSelectedShop
            )
        }
    }

    private fun computeVanStock(
        loading: VanLoading?,
        products: List<Product>,
        invoices: List<InvoiceRecord>
    ): List<VanStockItem> {
        if (loading == null) return emptyList()
        val productMap = products.associateBy { it.productId }
        val relevantInvoices = invoices.filter {
            it.loadingId.equals(loading.loadingId, ignoreCase = true) ||
                (it.loadingId.isBlank() && SafeHelpers.datePart(it.date) == SafeHelpers.todayIsoDate())
        }

        val soldByProduct = mutableMapOf<String, Int>()
        val freeByProduct = mutableMapOf<String, Int>()
        relevantInvoices.forEach { inv ->
            inv.items.forEach { line ->
                soldByProduct[line.productId] = (soldByProduct[line.productId] ?: 0) + line.qty
                freeByProduct[line.productId] = (freeByProduct[line.productId] ?: 0) + line.freeQty
            }
        }

        return loading.items.map { item ->
            val prod = productMap[item.productId]
            val sold = soldByProduct[item.productId] ?: 0
            val free = freeByProduct[item.productId] ?: 0
            val rem = (item.loadedQty - sold - free).coerceAtLeast(0)
            val wholesale = (prod?.wholesalePrice ?: 0.0).let {
                if (it > 0) it else (prod?.retailPrice ?: item.unitPrice)
            }
            val retail = (prod?.retailPrice ?: 0.0).let { if (it > 0) it else wholesale }

            VanStockItem(
                productId = item.productId,
                productName = prod?.productName ?: item.productName,
                sku = prod?.sku ?: item.sku,
                category = prod?.category ?: "General",
                unit = prod?.unit ?: "Pcs",
                loadedQty = item.loadedQty,
                soldQty = sold,
                freeQty = free,
                remainingQty = rem,
                wholesalePrice = wholesale,
                retailPrice = retail
            )
        }
    }

    fun selectMainTab(tab: MainTab) {
        _uiState.update { it.copy(mainTab = tab) }
    }

    fun setChartRange(range: SalesChartRange) {
        val points = getChartPoints(range)
        _uiState.update {
            it.copy(
                chartRange = range,
                selectedChartIndex = (points.size - 1).coerceAtLeast(0)
            )
        }
    }

    fun selectChartPoint(index: Int) {
        _uiState.update { it.copy(selectedChartIndex = index) }
    }

    fun getChartPoints(range: SalesChartRange = _uiState.value.chartRange): List<ChartDataPoint> {
        val invoices = _uiState.value.invoices.filter { !it.paymentType.equals("Sample", ignoreCase = true) }
        return if (range == SalesChartRange.TODAY) {
            val today = SafeHelpers.todayIsoDate()
            val todayInvs = invoices.filter { SafeHelpers.datePart(it.date) == today }
            val buckets = listOf("08h" to 0..9, "10h" to 10..11, "12h" to 12..13, "14h" to 14..15, "16h" to 16..17, "18h" to 18..23)
            buckets.map { (label, hourRange) ->
                val sum = todayInvs.filter { inv ->
                    val hour = inv.timestamp.drop(11).take(2).toIntOrNull() ?: 12
                    hour in hourRange
                }.sumOf { it.netTotal }
                ChartDataPoint(label, sum)
            }
        } else {
            val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            val dayFmt = SimpleDateFormat("EEE", Locale.US)
            val cal = Calendar.getInstance()
            cal.add(Calendar.DAY_OF_YEAR, -6)
            (0..6).map {
                val iso = fmt.format(cal.time)
                val dayLabel = dayFmt.format(cal.time)
                val sum = invoices.filter { SafeHelpers.datePart(it.date) == iso }.sumOf { it.netTotal }
                cal.add(Calendar.DAY_OF_YEAR, 1)
                ChartDataPoint(dayLabel, sum)
            }
        }
    }

    private fun isDutyLockedScreen(screen: ActiveScreen): Boolean {
        return screen == ActiveScreen.QUICK_MENU ||
            screen == ActiveScreen.NEW_INVOICE ||
            screen == ActiveScreen.COLLECT_PAYMENT ||
            screen == ActiveScreen.ISSUE_SAMPLE ||
            screen == ActiveScreen.SALES_RETURN
    }

    fun navigateTo(screen: ActiveScreen, shop: Customer? = null, returnTo: ActiveScreen = ActiveScreen.MAIN) {
        if (isDutyLockedScreen(screen) && !_uiState.value.dutyOn) {
            showToast("⚠️ Duty is OFF. Please turn Duty ON first before billing.", isError = true)
            return
        }
        _uiState.update { state ->
            state.copy(
                activeScreen = screen,
                returnScreen = returnTo,
                selectedShop = shop ?: state.selectedShop,
                isSettingsUnlocked = if (screen == ActiveScreen.API_SETTINGS) state.isSettingsUnlocked else false,
                apiAuthError = if (screen == ActiveScreen.API_SETTINGS) state.apiAuthError else null
            )
        }
    }

    fun openShopHub(shop: Customer) {
        _uiState.update {
            it.copy(
                selectedShop = shop,
                activeScreen = ActiveScreen.SHOP_HUB,
                returnScreen = ActiveScreen.MAIN
            )
        }
    }

    fun openReceiptForInvoice(invoice: InvoiceRecord) {
        val state = _uiState.value
        val shop = state.customers.firstOrNull { it.customerId == invoice.customerId }
        val receipt = ReceiptData(
            docType = if (invoice.paymentType.equals("Sample", ignoreCase = true)) "SAMPLE" else "INVOICE",
            docNumber = invoice.invoiceId,
            timestamp = invoice.timestamp,
            shopName = invoice.shopName,
            ownerName = shop?.ownerName ?: "",
            shopPhone = shop?.phone ?: "",
            repName = state.currentRep?.fullName ?: invoice.repId,
            vehicleNo = invoice.vehicleNo.ifBlank { state.activeLoading?.vehicleNo ?: "" },
            paymentMethod = invoice.paymentType,
            lines = invoice.items,
            grossTotal = invoice.grossTotal,
            discount = invoice.discount,
            netTotal = invoice.netTotal,
            paidAmount = invoice.paidAmount,
            balanceDue = invoice.balanceDue,
            customerTotalCredit = shop?.creditBalance ?: invoice.balanceDue
        )
        _uiState.update {
            it.copy(
                currentReceipt = receipt,
                activeScreen = ActiveScreen.RECEIPT_VIEW,
                returnScreen = ActiveScreen.MAIN
            )
        }
    }

    fun openReceiptForCollection(collection: CollectionRecord) {
        val state = _uiState.value
        val shop = state.customers.firstOrNull { it.customerId == collection.customerId }
        val receipt = ReceiptData(
            docType = "PAYMENT RECEIPT",
            docNumber = collection.collectionId,
            timestamp = collection.timestamp,
            shopName = collection.shopName,
            ownerName = shop?.ownerName ?: "",
            shopPhone = shop?.phone ?: "",
            repName = state.currentRep?.fullName ?: collection.repId,
            vehicleNo = state.activeLoading?.vehicleNo ?: "",
            paymentMethod = collection.paymentMethod,
            lines = emptyList(),
            grossTotal = collection.amount,
            discount = 0.0,
            netTotal = collection.amount,
            paidAmount = collection.amount,
            balanceDue = 0.0,
            customerTotalCredit = shop?.creditBalance ?: collection.newBalance,
            notes = collection.referenceNo
        )
        _uiState.update {
            it.copy(
                currentReceipt = receipt,
                activeScreen = ActiveScreen.RECEIPT_VIEW,
                returnScreen = ActiveScreen.MAIN
            )
        }
    }

    fun openApiSettings(fromLogin: Boolean) {
        val origin = if (fromLogin || _uiState.value.currentRep == null) ActiveScreen.LOGIN else ActiveScreen.MAIN
        _uiState.update {
            it.copy(
                activeScreen = ActiveScreen.API_SETTINGS,
                returnScreen = origin,
                apiUrl = storage.getApiUrl(),
                sheetId = storage.getSheetId(),
                isSettingsUnlocked = false,
                isVerifyingSettingsAuth = false,
                apiAuthError = null,
                isTestingConnection = false,
                pingResultMessage = null,
                pingResultSuccess = null
            )
        }
    }

    fun verifyApiSettingsAuth(usernameInput: String, passwordInput: String) {
        val user = usernameInput.trim()
        val pass = passwordInput.trim()
        if (user.isEmpty() || pass.isEmpty()) {
            _uiState.update { it.copy(apiAuthError = "Please enter both Username and Password.") }
            return
        }

        // 1. Check current logged-in Rep session
        val currentRep = _uiState.value.currentRep
        if (currentRep != null &&
            currentRep.username.trim().equals(user, ignoreCase = true) &&
            currentRep.password.trim() == pass &&
            currentRep.status.trim().equals("Active", ignoreCase = true)
        ) {
            _uiState.update {
                it.copy(
                    isSettingsUnlocked = true,
                    apiAuthError = null,
                    isVerifyingSettingsAuth = false
                )
            }
            return
        }

        // 2. Check cached Users_Roles in local storage
        val cachedUsers = storage.getBootstrapCache()?.let { BootstrapParser.parseUsers(it) }.orEmpty()
        val cachedMatch = cachedUsers.firstOrNull {
            it.username.trim().equals(user, ignoreCase = true)
        }
        if (cachedMatch != null) {
            if (cachedMatch.password.trim() == pass && cachedMatch.status.trim().equals("Active", ignoreCase = true)) {
                _uiState.update {
                    it.copy(
                        isSettingsUnlocked = true,
                        apiAuthError = null,
                        isVerifyingSettingsAuth = false
                    )
                }
            } else {
                _uiState.update {
                    it.copy(
                        isSettingsUnlocked = false,
                        apiAuthError = if (!cachedMatch.status.trim().equals("Active", ignoreCase = true)) {
                            "User account is ${cachedMatch.status}."
                        } else {
                            "Incorrect password for ${cachedMatch.fullName}."
                        }
                    )
                }
            }
            return
        }

        // 3. Fetch live Users_Roles from current API URL
        _uiState.update { it.copy(isVerifyingSettingsAuth = true, apiAuthError = null) }
        val sheet = _uiState.value.sheetId
        viewModelScope.launch {
            val res = ZorexApiClient.getBootstrapData(sheet)
            res.fold(
                onSuccess = { json ->
                    storage.saveBootstrapCache(json)
                    val users = BootstrapParser.parseUsers(json)
                    val matched = users.firstOrNull {
                        it.username.trim().equals(user, ignoreCase = true)
                    }
                    when {
                        matched == null -> _uiState.update {
                            it.copy(
                                isVerifyingSettingsAuth = false,
                                apiAuthError = "Username \"$user\" not found in Users_Roles."
                            )
                        }
                        matched.password.trim() != pass -> _uiState.update {
                            it.copy(
                                isVerifyingSettingsAuth = false,
                                apiAuthError = "Incorrect password for ${matched.fullName}."
                            )
                        }
                        !matched.status.trim().equals("Active", ignoreCase = true) -> _uiState.update {
                            it.copy(
                                isVerifyingSettingsAuth = false,
                                apiAuthError = "Account is ${matched.status}. Contact admin."
                            )
                        }
                        else -> _uiState.update {
                            it.copy(
                                isVerifyingSettingsAuth = false,
                                isSettingsUnlocked = true,
                                apiAuthError = null
                            )
                        }
                    }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            isVerifyingSettingsAuth = false,
                            apiAuthError = "Unable to verify against server (${err.message ?: "Offline"}). Sign in first or verify cached credentials."
                        )
                    }
                }
            )
        }
    }

    fun testApiConnection(testUrl: String) {
        if (_uiState.value.isTestingConnection) return
        _uiState.update {
            it.copy(
                isTestingConnection = true,
                pingResultMessage = null,
                pingResultSuccess = null
            )
        }
        viewModelScope.launch {
            val res = ZorexApiClient.ping(testUrl)
            res.fold(
                onSuccess = { msg ->
                    _uiState.update {
                        it.copy(
                            isTestingConnection = false,
                            pingResultSuccess = true,
                            pingResultMessage = msg
                        )
                    }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            isTestingConnection = false,
                            pingResultSuccess = false,
                            pingResultMessage = err.message ?: "Connection failed"
                        )
                    }
                }
            )
        }
    }

    fun saveApiSettings(newUrl: String, newSheetId: String) {
        val trimmedUrl = newUrl.trim()
        if (trimmedUrl.isNotEmpty() && !trimmedUrl.startsWith("http://") && !trimmedUrl.startsWith("https://")) {
            showToast("API URL must start with https:// or http://", isError = true)
            return
        }
        storage.saveApiUrl(trimmedUrl)
        storage.saveSheetId(newSheetId)
        val savedUrl = storage.getApiUrl()
        val savedSheet = storage.getSheetId()
        val target = _uiState.value.returnScreen.let {
            if (it == ActiveScreen.API_SETTINGS) {
                if (_uiState.value.currentRep != null) ActiveScreen.MAIN else ActiveScreen.LOGIN
            } else it
        }
        _uiState.update {
            it.copy(
                apiUrl = savedUrl,
                sheetId = savedSheet,
                isSettingsUnlocked = false,
                apiAuthError = null,
                pingResultMessage = null,
                pingResultSuccess = null,
                activeScreen = target
            )
        }
        showToast("API URL updated successfully")
    }

    fun resetDefaultApiUrl(): String {
        val defaultUrl = storage.resetApiUrl()
        _uiState.update {
            it.copy(
                apiUrl = defaultUrl,
                pingResultMessage = null,
                pingResultSuccess = null
            )
        }
        showToast("Reset to default API URL")
        return defaultUrl
    }

    fun openSyncQueue() {
        _uiState.update {
            it.copy(
                activeScreen = ActiveScreen.SYNC_QUEUE,
                returnScreen = ActiveScreen.MAIN
            )
        }
    }

    fun openReceiptForOutboxItem(item: OutboxItem) {
        val receipt = item.receiptData
        if (receipt == null) {
            showToast("No printable receipt available for this queue entry.")
            return
        }
        _uiState.update {
            it.copy(
                currentReceipt = receipt,
                activeScreen = ActiveScreen.RECEIPT_VIEW,
                returnScreen = ActiveScreen.SYNC_QUEUE
            )
        }
    }

    fun navigateBack() {
        val current = _uiState.value.activeScreen
        val target = when (current) {
            ActiveScreen.SHOP_HUB,
            ActiveScreen.QUICK_MENU,
            ActiveScreen.PRINTER_SETUP,
            ActiveScreen.ADD_CUSTOMER,
            ActiveScreen.SYNC_QUEUE,
            ActiveScreen.CONFIRM_DUTY_OFF,
            ActiveScreen.DUTY_REPORT -> ActiveScreen.MAIN
            ActiveScreen.RECEIPT_VIEW -> {
                if (_uiState.value.returnScreen == ActiveScreen.SYNC_QUEUE) ActiveScreen.SYNC_QUEUE
                else ActiveScreen.MAIN
            }
            ActiveScreen.API_SETTINGS -> {
                if (_uiState.value.returnScreen == ActiveScreen.MAIN && _uiState.value.currentRep != null) {
                    ActiveScreen.MAIN
                } else {
                    ActiveScreen.LOGIN
                }
            }
            ActiveScreen.NEW_INVOICE,
            ActiveScreen.COLLECT_PAYMENT,
            ActiveScreen.ISSUE_SAMPLE,
            ActiveScreen.SALES_RETURN -> {
                if (_uiState.value.returnScreen == ActiveScreen.SHOP_HUB && _uiState.value.selectedShop != null) {
                    ActiveScreen.SHOP_HUB
                } else {
                    ActiveScreen.MAIN
                }
            }
            ActiveScreen.MAIN,
            ActiveScreen.LOGIN -> current
        }
        _uiState.update {
            it.copy(
                activeScreen = target,
                isSettingsUnlocked = false,
                apiAuthError = null,
                pingResultMessage = null,
                pingResultSuccess = null
            )
        }
    }

    fun submitNewInvoice(
        shop: Customer,
        lines: List<InvoiceLine>,
        discount: Double,
        paymentMode: String,
        paidAmount: Double
    ) {
        val state = _uiState.value
        if (!state.dutyOn) {
            showToast("⚠️ Duty is OFF. Please turn Duty ON first before billing.", isError = true)
            return
        }
        val rep = state.currentRep ?: return
        val loadingId = state.activeLoading?.loadingId ?: ""
        val vehicleNo = state.activeLoading?.vehicleNo ?: rep.vehicleNo
        val now = SafeHelpers.nowTimestamp()
        val today = SafeHelpers.todayIsoDate()
        val invId = "INV-${System.currentTimeMillis().toString().takeLast(6)}"

        val gross = lines.sumOf { it.lineTotal }
        val cleanDiscount = discount.coerceIn(0.0, gross)
        val net = (gross - cleanDiscount).coerceAtLeast(0.0)
        val effectivePaid = if (paymentMode == "Cash") paidAmount.coerceIn(0.0, net) else paidAmount.coerceIn(0.0, net)
        val balanceDue = (net - effectivePaid).coerceAtLeast(0.0)

        val record = InvoiceRecord(
            invoiceId = invId,
            date = today,
            timestamp = now,
            customerId = shop.customerId,
            shopName = shop.shopName,
            repId = rep.userId,
            loadingId = loadingId,
            vehicleNo = vehicleNo,
            paymentType = paymentMode,
            grossTotal = gross,
            discount = cleanDiscount,
            netTotal = net,
            paidAmount = effectivePaid,
            balanceDue = balanceDue,
            items = lines,
            isSynced = false
        )

        val newCustomerCredit = shop.creditBalance + balanceDue
        val updatedCustomers = state.customers.map {
            if (it.customerId == shop.customerId) it.copy(creditBalance = newCustomerCredit) else it
        }
        val updatedShop = shop.copy(creditBalance = newCustomerCredit)
        val updatedInvoices = listOf(record) + state.invoices
        val updatedStock = computeVanStock(state.activeLoading, state.products, updatedInvoices)

        val receipt = ReceiptData(
            docType = "INVOICE",
            docNumber = invId,
            timestamp = now,
            shopName = shop.shopName,
            ownerName = shop.ownerName,
            shopPhone = shop.phone,
            repName = rep.fullName,
            vehicleNo = vehicleNo,
            paymentMethod = paymentMode,
            lines = lines,
            grossTotal = gross,
            discount = cleanDiscount,
            netTotal = net,
            paidAmount = effectivePaid,
            balanceDue = balanceDue,
            customerTotalCredit = newCustomerCredit
        )

        _uiState.update {
            it.copy(
                customers = updatedCustomers,
                selectedShop = updatedShop,
                invoices = updatedInvoices,
                vanStock = updatedStock,
                currentReceipt = receipt,
                activeScreen = ActiveScreen.RECEIPT_VIEW,
                returnScreen = ActiveScreen.MAIN
            )
        }

        val itemsJson = JSONArray().apply {
            lines.forEach { l ->
                put(
                    JSONObject().apply {
                        put("Product_ID", l.productId)
                        put("Product_Name", l.productName)
                        put("Qty", l.qty)
                        put("Free_Qty", l.freeQty)
                        put("Unit_Price", l.unitPrice)
                        put("Line_Total", l.lineTotal)
                    }
                )
            }
        }
        val invoiceJson = JSONObject().apply {
            put("Invoice_ID", invId)
            put("Date", today)
            put("Timestamp", now)
            put("Customer_ID", shop.customerId)
            put("Shop_Name", shop.shopName)
            put("Rep_ID", rep.userId)
            put("Rep_Name", rep.fullName)
            put("Loading_ID", loadingId)
            put("Vehicle_No", vehicleNo)
            put("Payment_Type", paymentMode)
            put("Gross_Total", gross)
            put("Discount", cleanDiscount)
            put("Net_Total", net)
            put("Paid_Amount", effectivePaid)
            put("Balance_Due", balanceDue)
            put("Items", itemsJson)
        }
        val payload = JSONObject().apply {
            put("action", "createInvoice")
            put("invoice", invoiceJson)
        }

        val summaryText = lines.joinToString(", ") { line ->
            val freePart = if (line.freeQty > 0) " +${line.freeQty} free" else ""
            "${line.productName} x${line.qty}$freePart"
        }

        submitOrQueue(
            payload = payload,
            docNumber = invId,
            actionType = "createInvoice",
            label = "Invoice",
            shopName = shop.shopName,
            amount = net,
            createdAt = now,
            itemSummary = summaryText,
            receiptData = receipt,
            onSynced = {
                _uiState.update { st ->
                    st.copy(invoices = st.invoices.map { if (it.invoiceId == invId) it.copy(isSynced = true) else it })
                }
            }
        )
    }

    fun submitIssueSample(shop: Customer, lines: List<InvoiceLine>) {
        val state = _uiState.value
        if (!state.dutyOn) {
            showToast("⚠️ Duty is OFF. Please turn Duty ON first before billing.", isError = true)
            return
        }
        val rep = state.currentRep ?: return
        val loadingId = state.activeLoading?.loadingId ?: ""
        val vehicleNo = state.activeLoading?.vehicleNo ?: rep.vehicleNo
        val now = SafeHelpers.nowTimestamp()
        val today = SafeHelpers.todayIsoDate()
        val smpId = "SMP-${System.currentTimeMillis().toString().takeLast(6)}"

        val sampleLines = lines.map {
            it.copy(qty = 0, freeQty = it.freeQty.coerceAtLeast(it.qty), lineTotal = 0.0)
        }

        val record = InvoiceRecord(
            invoiceId = smpId,
            date = today,
            timestamp = now,
            customerId = shop.customerId,
            shopName = shop.shopName,
            repId = rep.userId,
            loadingId = loadingId,
            vehicleNo = vehicleNo,
            paymentType = "Sample",
            grossTotal = 0.0,
            discount = 0.0,
            netTotal = 0.0,
            paidAmount = 0.0,
            balanceDue = 0.0,
            items = sampleLines,
            isSynced = false
        )

        val updatedInvoices = listOf(record) + state.invoices
        val updatedStock = computeVanStock(state.activeLoading, state.products, updatedInvoices)

        val receipt = ReceiptData(
            docType = "SAMPLE",
            docNumber = smpId,
            timestamp = now,
            shopName = shop.shopName,
            ownerName = shop.ownerName,
            shopPhone = shop.phone,
            repName = rep.fullName,
            vehicleNo = vehicleNo,
            paymentMethod = "Sample",
            lines = sampleLines,
            grossTotal = 0.0,
            discount = 0.0,
            netTotal = 0.0,
            paidAmount = 0.0,
            balanceDue = 0.0,
            customerTotalCredit = shop.creditBalance
        )

        _uiState.update {
            it.copy(
                invoices = updatedInvoices,
                vanStock = updatedStock,
                currentReceipt = receipt,
                activeScreen = ActiveScreen.RECEIPT_VIEW,
                returnScreen = ActiveScreen.MAIN
            )
        }

        val itemsJson = JSONArray().apply {
            sampleLines.forEach { l ->
                put(
                    JSONObject().apply {
                        put("Product_ID", l.productId)
                        put("Product_Name", l.productName)
                        put("Qty", 0)
                        put("Free_Qty", l.freeQty)
                        put("Unit_Price", 0.0)
                        put("Line_Total", 0.0)
                    }
                )
            }
        }
        val invoiceJson = JSONObject().apply {
            put("Invoice_ID", smpId)
            put("Date", today)
            put("Timestamp", now)
            put("Customer_ID", shop.customerId)
            put("Shop_Name", shop.shopName)
            put("Rep_ID", rep.userId)
            put("Rep_Name", rep.fullName)
            put("Loading_ID", loadingId)
            put("Vehicle_No", vehicleNo)
            put("Payment_Type", "Sample")
            put("Gross_Total", 0.0)
            put("Discount", 0.0)
            put("Net_Total", 0.0)
            put("Paid_Amount", 0.0)
            put("Balance_Due", 0.0)
            put("Items", itemsJson)
        }
        val payload = JSONObject().apply {
            put("action", "createInvoice")
            put("invoice", invoiceJson)
        }

        val summaryText = sampleLines.joinToString(", ") { "${it.productName} x${it.freeQty} sample" }

        submitOrQueue(
            payload = payload,
            docNumber = smpId,
            actionType = "createInvoice",
            label = "Sample",
            shopName = shop.shopName,
            amount = 0.0,
            createdAt = now,
            itemSummary = summaryText,
            receiptData = receipt,
            onSynced = {
                _uiState.update { st ->
                    st.copy(invoices = st.invoices.map { if (it.invoiceId == smpId) it.copy(isSynced = true) else it })
                }
            }
        )
    }

    fun submitCollectPayment(
        shop: Customer,
        amount: Double,
        method: String,
        referenceNo: String
    ) {
        val state = _uiState.value
        if (!state.dutyOn) {
            showToast("⚠️ Duty is OFF. Please turn Duty ON first before billing.", isError = true)
            return
        }
        val rep = state.currentRep ?: return
        val now = SafeHelpers.nowTimestamp()
        val today = SafeHelpers.todayIsoDate()
        val colId = "COL-${System.currentTimeMillis().toString().takeLast(6)}"
        val prevBal = shop.creditBalance
        val newBal = (prevBal - amount).coerceAtLeast(0.0)

        val record = CollectionRecord(
            collectionId = colId,
            date = today,
            timestamp = now,
            customerId = shop.customerId,
            shopName = shop.shopName,
            repId = rep.userId,
            amount = amount,
            paymentMethod = method,
            referenceNo = referenceNo,
            previousBalance = prevBal,
            newBalance = newBal,
            isSynced = false
        )

        val updatedCustomers = state.customers.map {
            if (it.customerId == shop.customerId) it.copy(creditBalance = newBal) else it
        }
        val updatedShop = shop.copy(creditBalance = newBal)
        val updatedCollections = listOf(record) + state.collections

        val receipt = ReceiptData(
            docType = "PAYMENT RECEIPT",
            docNumber = colId,
            timestamp = now,
            shopName = shop.shopName,
            ownerName = shop.ownerName,
            shopPhone = shop.phone,
            repName = rep.fullName,
            vehicleNo = state.activeLoading?.vehicleNo ?: rep.vehicleNo,
            paymentMethod = method,
            lines = emptyList(),
            grossTotal = amount,
            discount = 0.0,
            netTotal = amount,
            paidAmount = amount,
            balanceDue = 0.0,
            customerTotalCredit = newBal,
            notes = referenceNo
        )

        _uiState.update {
            it.copy(
                customers = updatedCustomers,
                selectedShop = updatedShop,
                collections = updatedCollections,
                currentReceipt = receipt,
                activeScreen = ActiveScreen.RECEIPT_VIEW,
                returnScreen = ActiveScreen.MAIN
            )
        }

        val colJson = JSONObject().apply {
            put("Collection_ID", colId)
            put("Date", today)
            put("Timestamp", now)
            put("Customer_ID", shop.customerId)
            put("Shop_Name", shop.shopName)
            put("Rep_ID", rep.userId)
            put("Rep_Name", rep.fullName)
            put("Amount", amount)
            put("Payment_Method", method)
            put("Reference_No", referenceNo)
            put("Previous_Balance", prevBal)
            put("New_Balance", newBal)
        }
        val payload = JSONObject().apply {
            put("action", "collectCredit")
            put("collection", colJson)
        }

        val summaryText = "$method Payment" + if (referenceNo.isNotBlank()) " • Ref: $referenceNo" else ""

        submitOrQueue(
            payload = payload,
            docNumber = colId,
            actionType = "collectCredit",
            label = "Payment",
            shopName = shop.shopName,
            amount = amount,
            createdAt = now,
            itemSummary = summaryText,
            receiptData = receipt,
            onSynced = {
                _uiState.update { st ->
                    st.copy(collections = st.collections.map { if (it.collectionId == colId) it.copy(isSynced = true) else it })
                }
            }
        )
    }

    fun submitSalesReturn(
        shop: Customer,
        lines: List<InvoiceLine>,
        returnType: String,
        deductCredit: Boolean,
        notes: String
    ) {
        val state = _uiState.value
        if (!state.dutyOn) {
            showToast("⚠️ Duty is OFF. Please turn Duty ON first before billing.", isError = true)
            return
        }
        val rep = state.currentRep ?: return
        val loadingId = state.activeLoading?.loadingId ?: ""
        val now = SafeHelpers.nowTimestamp()
        val today = SafeHelpers.todayIsoDate()
        val retId = "RET-${System.currentTimeMillis().toString().takeLast(6)}"
        val totalValue = lines.sumOf { it.lineTotal }

        val newCredit = if (deductCredit) (shop.creditBalance - totalValue).coerceAtLeast(0.0) else shop.creditBalance
        val updatedCustomers = state.customers.map {
            if (it.customerId == shop.customerId) it.copy(creditBalance = newCredit) else it
        }
        val updatedShop = shop.copy(creditBalance = newCredit)

        val record = ReturnRecord(
            returnId = retId,
            date = today,
            timestamp = now,
            customerId = shop.customerId,
            shopName = shop.shopName,
            repId = rep.userId,
            loadingId = loadingId,
            returnType = returnType,
            deductCredit = deductCredit,
            totalValue = totalValue,
            notes = notes,
            items = lines,
            isSynced = false
        )

        val receipt = ReceiptData(
            docType = "SALES RETURN",
            docNumber = retId,
            timestamp = now,
            shopName = shop.shopName,
            ownerName = shop.ownerName,
            shopPhone = shop.phone,
            repName = rep.fullName,
            vehicleNo = state.activeLoading?.vehicleNo ?: rep.vehicleNo,
            paymentMethod = returnType,
            lines = lines,
            grossTotal = totalValue,
            discount = 0.0,
            netTotal = totalValue,
            paidAmount = 0.0,
            balanceDue = 0.0,
            customerTotalCredit = newCredit,
            notes = notes
        )

        _uiState.update {
            it.copy(
                customers = updatedCustomers,
                selectedShop = updatedShop,
                returns = listOf(record) + state.returns,
                currentReceipt = receipt,
                activeScreen = ActiveScreen.RECEIPT_VIEW,
                returnScreen = ActiveScreen.MAIN
            )
        }

        val itemsJson = JSONArray().apply {
            lines.forEach { l ->
                put(
                    JSONObject().apply {
                        put("Product_ID", l.productId)
                        put("Product_Name", l.productName)
                        put("Qty", l.qty)
                        put("Unit_Price", l.unitPrice)
                        put("Line_Total", l.lineTotal)
                    }
                )
            }
        }
        val recordJson = JSONObject().apply {
            put("Return_ID", retId)
            put("Date", today)
            put("Timestamp", now)
            put("Customer_ID", shop.customerId)
            put("Shop_Name", shop.shopName)
            put("Rep_ID", rep.userId)
            put("Loading_ID", loadingId)
            put("Return_Type", returnType)
            put("Deduct_Credit", deductCredit)
            put("Total_Value", totalValue)
            put("Notes", notes)
            put("Items", itemsJson.toString())
        }
        val payload = JSONObject().apply {
            put("action", "saveRecord")
            put("tab", "Returns_Log")
            put("record", recordJson)
        }

        val summaryText = "$returnType • " + lines.joinToString(", ") { "${it.productName} x${it.qty}" }

        submitOrQueue(
            payload = payload,
            docNumber = retId,
            actionType = "saveRecord",
            label = "Return",
            shopName = shop.shopName,
            amount = totalValue,
            createdAt = now,
            itemSummary = summaryText,
            receiptData = receipt,
            onSynced = {
                _uiState.update { st ->
                    st.copy(returns = st.returns.map { if (it.returnId == retId) it.copy(isSynced = true) else it })
                }
            }
        )
    }

    fun submitAddCustomer(
        shopName: String,
        ownerName: String,
        phone: String,
        address: String,
        creditLimit: Double,
        routeId: String
    ) {
        val state = _uiState.value
        val rep = state.currentRep ?: return
        val custId = "CUS-${System.currentTimeMillis().toString().takeLast(6)}"
        val chosenRoute = routeId.ifBlank { state.routes.firstOrNull()?.routeId ?: "RT-01" }

        val customer = Customer(
            customerId = custId,
            shopName = shopName.trim(),
            ownerName = ownerName.trim(),
            phone = phone.trim(),
            address = address.trim(),
            routeId = chosenRoute,
            creditLimit = creditLimit,
            creditBalance = 0.0,
            status = "Active"
        )

        _uiState.update {
            it.copy(
                customers = listOf(customer) + it.customers,
                activeScreen = ActiveScreen.MAIN,
                mainTab = MainTab.ROUTES_SHOPS
            )
        }

        val recJson = JSONObject().apply {
            put("Customer_ID", custId)
            put("Shop_Name", customer.shopName)
            put("Owner_Name", customer.ownerName)
            put("Phone", customer.phone)
            put("Address", customer.address)
            put("Route_ID", customer.routeId)
            put("Credit_Limit", customer.creditLimit)
            put("Credit_Balance", 0.0)
            put("Linked_Rep_ID", rep.userId)
            put("Status", "Active")
        }
        val payload = JSONObject().apply {
            put("action", "saveRecord")
            put("tab", "Customers")
            put("record", recJson)
        }

        submitOrQueue(
            payload = payload,
            docNumber = custId,
            actionType = "saveRecord",
            label = "New Shop",
            shopName = customer.shopName,
            amount = 0.0,
            createdAt = SafeHelpers.nowTimestamp(),
            itemSummary = "${customer.ownerName.ifBlank { "Owner" }} • Route ${customer.routeId}",
            receiptData = null
        )
    }

    private fun submitOrQueue(
        payload: JSONObject,
        docNumber: String,
        actionType: String,
        label: String,
        shopName: String,
        amount: Double,
        createdAt: String,
        itemSummary: String,
        receiptData: ReceiptData?,
        onSynced: (() -> Unit)? = null
    ) {
        val outboxItem = OutboxItem(
            id = "OBX-${System.currentTimeMillis()}-${(100..999).random()}",
            docNumber = docNumber,
            actionType = actionType,
            label = label,
            shopName = shopName,
            amount = amount,
            createdAt = createdAt,
            itemSummary = itemSummary,
            payloadJson = payload.toString(),
            receiptData = receiptData,
            status = OutboxStatus.PENDING,
            errorReason = ""
        )

        // 1. Persist immediately into zorex_van_outbox_v1 before attempting upload
        val initialOutbox = listOf(outboxItem) + _uiState.value.outbox
        storage.saveOutbox(initialOutbox)
        _uiState.update { it.copy(outbox = initialOutbox) }

        if (!_uiState.value.isOnline) {
            showToast("Saved on phone (Offline). Will auto-sync when signal returns.")
            return
        }

        val sheet = _uiState.value.sheetId
        viewModelScope.launch {
            when (val outcome = ZorexApiClient.postPayloadDetailed(payload, sheet)) {
                is ZorexApiClient.PostOutcome.Success -> {
                    val remaining = _uiState.value.outbox.filterNot { it.id == outboxItem.id }
                    storage.saveOutbox(remaining)
                    _uiState.update { it.copy(outbox = remaining, isOnline = true) }
                    onSynced?.invoke()
                    showToast("Synced to ERP ✓")
                }
                is ZorexApiClient.PostOutcome.NetworkError -> {
                    _uiState.update { it.copy(isOnline = false) }
                    showToast("Saved on phone (Offline). Will auto-sync when signal returns.")
                }
                is ZorexApiClient.PostOutcome.ServerRejected -> {
                    val updated = _uiState.value.outbox.map {
                        if (it.id == outboxItem.id) {
                            it.copy(status = OutboxStatus.FAILED, errorReason = outcome.reason)
                        } else it
                    }
                    storage.saveOutbox(updated)
                    _uiState.update { it.copy(outbox = updated, isOnline = true) }
                    showToast("⚠️ Sync Failed: ${outcome.reason}", isError = true)
                }
            }
        }
    }

    // Printer Actions
    fun setPaperWidth(widthMm: Int) {
        val next = _uiState.value.printerConfig.copy(paperWidthMm = widthMm)
        storage.savePrinterConfig(next)
        _uiState.update { it.copy(printerConfig = next) }
        showToast("Paper width set to ${widthMm}mm")
    }

    fun selectPrinter(printer: PairedBluetoothPrinter) {
        val next = _uiState.value.printerConfig.copy(
            selectedMac = printer.mac,
            selectedName = printer.name
        )
        storage.savePrinterConfig(next)
        _uiState.update { it.copy(printerConfig = next) }
        showToast("Selected printer: ${printer.name}")
    }

    fun refreshPairedPrinters() {
        val ctx = getApplication<Application>().applicationContext
        val result = ZorexBluetoothPrinter.getPairedDevices(ctx)
        result.fold(
            onSuccess = { devices ->
                _uiState.update { it.copy(pairedPrinters = devices) }
                if (devices.isEmpty()) {
                    showToast("No paired Bluetooth printers found in Android settings.", isError = true)
                } else {
                    showToast("Found ${devices.size} paired Bluetooth device(s)")
                }
            },
            onFailure = { err ->
                showToast(err.message ?: "Bluetooth unavailable", isError = true)
            }
        )
    }

    fun printTestPage() {
        val state = _uiState.value
        val sampleReceipt = ReceiptData(
            docType = "TEST PRINT",
            docNumber = "TST-001",
            timestamp = SafeHelpers.nowTimestamp(),
            shopName = "Test Outlet Store",
            ownerName = "Store Manager",
            shopPhone = "0771234567",
            repName = state.currentRep?.fullName ?: "ZOREX Rep",
            vehicleNo = state.activeLoading?.vehicleNo ?: "WP LB-4582",
            paymentMethod = "Cash",
            lines = listOf(
                InvoiceLine("P01", "Zorex Sample Product", 2, 1, 450.0, 900.0)
            ),
            grossTotal = 900.0,
            discount = 0.0,
            netTotal = 900.0,
            paidAmount = 900.0,
            balanceDue = 0.0,
            customerTotalCredit = 0.0
        )
        val formatted = ThermalReceiptFormatter.formatReceipt(
            sampleReceipt,
            state.invoiceTemplate,
            state.printerConfig.columns
        )
        printViaAndroidBluetooth(formatted)
    }

    fun printViaAndroidBluetooth(escPosText: String) {
        val mac = _uiState.value.printerConfig.selectedMac
        if (mac.isBlank()) {
            showToast("Select a paired Bluetooth printer in Printer Setup first.", isError = true)
            return
        }
        val ctx = getApplication<Application>().applicationContext
        _uiState.update { it.copy(isPrinting = true) }
        viewModelScope.launch {
            val res = ZorexBluetoothPrinter.printClassicSpp(ctx, mac, escPosText)
            _uiState.update { it.copy(isPrinting = false) }
            res.fold(
                onSuccess = { showToast("Printed via Bluetooth SPP!") },
                onFailure = { err -> showToast("BT Print error: ${err.message}", isError = true) }
            )
        }
    }

    fun printViaBle(escPosText: String) {
        val mac = _uiState.value.printerConfig.selectedMac
        if (mac.isBlank()) {
            showToast("Select a printer in Printer Setup first.", isError = true)
            return
        }
        val ctx = getApplication<Application>().applicationContext
        _uiState.update { it.copy(isPrinting = true) }
        viewModelScope.launch {
            val res = ZorexBluetoothPrinter.printBle(ctx, mac, escPosText)
            _uiState.update { it.copy(isPrinting = false) }
            res.fold(
                onSuccess = { showToast("Printed via BLE!") },
                onFailure = { err -> showToast("BLE Print: ${err.message}", isError = true) }
            )
        }
    }

    fun printViaRawBt(context: Context, escPosText: String) {
        try {
            val uri = Uri.parse(ThermalReceiptFormatter.buildRawBtUri(escPosText))
            val intent = Intent(Intent.ACTION_VIEW, uri).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (e: Exception) {
            showToast("RawBT app not installed. Install RawBT or use Android BT Print.", isError = true)
        }
    }

    fun copyReceiptToClipboard(context: Context, text: String) {
        try {
            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            cm.setPrimaryClip(ClipData.newPlainText("ZOREX Receipt", text))
            showToast("Receipt text copied to clipboard!")
        } catch (e: Exception) {
            showToast("Could not copy text: ${e.message}", isError = true)
        }
    }
}
