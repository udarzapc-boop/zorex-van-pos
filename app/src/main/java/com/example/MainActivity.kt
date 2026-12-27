package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.ActiveScreen
import com.example.ui.ZorexViewModel
import com.example.ui.components.ZorexToastOverlay
import com.example.ui.screens.*
import com.example.ui.theme.ZorexVanPosTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            ZorexVanPosTheme {
                ZorexAppRoot()
            }
        }
    }
}

@Composable
fun ZorexAppRoot(viewModel: ZorexViewModel = viewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    val chartPoints = remember(state.chartRange, state.invoices) {
        viewModel.getChartPoints(state.chartRange)
    }

    // Handle system back navigation cleanly across all non-root screens
    BackHandler(enabled = state.activeScreen != ActiveScreen.LOGIN && state.activeScreen != ActiveScreen.MAIN) {
        viewModel.navigateBack()
    }

    Box(modifier = Modifier.fillMaxSize()) {
        when (state.activeScreen) {
            ActiveScreen.LOGIN -> LoginScreen(
                initialSheetId = state.sheetId,
                isLoading = state.isLoggingIn,
                errorMessage = state.loginError,
                onLogin = { user, pass, sheet -> viewModel.login(user, pass, sheet) },
                onOpenApiSettings = { viewModel.openApiSettings(fromLogin = true) }
            )

            ActiveScreen.MAIN -> MainDashboardScreen(
                state = state,
                chartPoints = chartPoints,
                onSelectTab = { viewModel.selectMainTab(it) },
                onToggleDuty = { viewModel.toggleDuty() },
                onSync = { viewModel.syncNow() },
                onOpenPrinterSetup = { viewModel.navigateTo(ActiveScreen.PRINTER_SETUP) },
                onOpenApiSettings = { viewModel.openApiSettings(fromLogin = false) },
                onLogout = { viewModel.logout() },
                onSetChartRange = { viewModel.setChartRange(it) },
                onSelectChartPoint = { viewModel.selectChartPoint(it) },
                onOpenShopHub = { shop -> viewModel.openShopHub(shop) },
                onOpenAddCustomer = { viewModel.navigateTo(ActiveScreen.ADD_CUSTOMER) },
                onOpenQuickMenu = { viewModel.navigateTo(ActiveScreen.QUICK_MENU) },
                onOpenSyncQueue = { viewModel.openSyncQueue() },
                onOpenDutyReport = { viewModel.navigateTo(ActiveScreen.DUTY_REPORT) },
                onOpenInvoiceReceipt = { inv -> viewModel.openReceiptForInvoice(inv) },
                onOpenCollectionReceipt = { col -> viewModel.openReceiptForCollection(col) }
            )

            ActiveScreen.QUICK_MENU -> QuickMenuScreen(
                onBack = { viewModel.navigateBack() },
                onSelectAction = { target ->
                    viewModel.navigateTo(target, returnTo = ActiveScreen.MAIN)
                }
            )

            ActiveScreen.SHOP_HUB -> ShopHubScreen(
                shop = state.selectedShop,
                dutyOn = state.dutyOn,
                onBack = { viewModel.navigateBack() },
                onAction = { target ->
                    viewModel.navigateTo(target, shop = state.selectedShop, returnTo = ActiveScreen.SHOP_HUB)
                }
            )

            ActiveScreen.NEW_INVOICE -> NewInvoiceScreen(
                state = state,
                onBack = { viewModel.navigateBack() },
                onSelectShop = { shop -> viewModel.navigateTo(ActiveScreen.NEW_INVOICE, shop = shop, returnTo = state.returnScreen) },
                onSubmitInvoice = { shop, lines, disc, mode, paid ->
                    viewModel.submitNewInvoice(shop, lines, disc, mode, paid)
                },
                onShowToast = { msg, err -> viewModel.showToast(msg, err) }
            )

            ActiveScreen.COLLECT_PAYMENT -> CollectPaymentScreen(
                state = state,
                onBack = { viewModel.navigateBack() },
                onSelectShop = { shop -> viewModel.navigateTo(ActiveScreen.COLLECT_PAYMENT, shop = shop, returnTo = state.returnScreen) },
                onSubmitPayment = { shop, amt, method, ref ->
                    viewModel.submitCollectPayment(shop, amt, method, ref)
                },
                onShowToast = { msg, err -> viewModel.showToast(msg, err) }
            )

            ActiveScreen.ISSUE_SAMPLE -> IssueSampleScreen(
                state = state,
                onBack = { viewModel.navigateBack() },
                onSelectShop = { shop -> viewModel.navigateTo(ActiveScreen.ISSUE_SAMPLE, shop = shop, returnTo = state.returnScreen) },
                onSubmitSample = { shop, lines -> viewModel.submitIssueSample(shop, lines) },
                onShowToast = { msg, err -> viewModel.showToast(msg, err) }
            )

            ActiveScreen.SALES_RETURN -> SalesReturnScreen(
                state = state,
                onBack = { viewModel.navigateBack() },
                onSelectShop = { shop -> viewModel.navigateTo(ActiveScreen.SALES_RETURN, shop = shop, returnTo = state.returnScreen) },
                onSubmitReturn = { shop, lines, type, deduct, notes ->
                    viewModel.submitSalesReturn(shop, lines, type, deduct, notes)
                },
                onShowToast = { msg, err -> viewModel.showToast(msg, err) }
            )

            ActiveScreen.ADD_CUSTOMER -> AddCustomerScreen(
                routes = state.routes,
                onBack = { viewModel.navigateBack() },
                onSubmitCustomer = { shopName, owner, phone, addr, limit, routeId ->
                    viewModel.submitAddCustomer(shopName, owner, phone, addr, limit, routeId)
                },
                onShowToast = { msg, err -> viewModel.showToast(msg, err) }
            )

            ActiveScreen.PRINTER_SETUP -> PrinterSetupScreen(
                state = state,
                onBack = { viewModel.navigateBack() },
                onSetPaperWidth = { viewModel.setPaperWidth(it) },
                onSelectPrinter = { viewModel.selectPrinter(it) },
                onRefreshPaired = { viewModel.refreshPairedPrinters() },
                onTestPrint = { viewModel.printTestPage() },
                onShowToast = { msg, err -> viewModel.showToast(msg, err) }
            )

            ActiveScreen.RECEIPT_VIEW -> ReceiptViewScreen(
                state = state,
                onDone = {
                    if (state.returnScreen == ActiveScreen.SYNC_QUEUE) viewModel.navigateBack()
                    else viewModel.navigateTo(ActiveScreen.MAIN)
                },
                onPrintAndroidBt = { text -> viewModel.printViaAndroidBluetooth(text) },
                onPrintRawBt = { text -> viewModel.printViaRawBt(context, text) },
                onPrintBle = { text -> viewModel.printViaBle(text) },
                onCopyReceipt = { text -> viewModel.copyReceiptToClipboard(context, text) },
                onOpenPrinterSetup = { viewModel.navigateTo(ActiveScreen.PRINTER_SETUP) }
            )

            ActiveScreen.API_SETTINGS -> ApiSettingsScreen(
                state = state,
                onBack = { viewModel.navigateBack() },
                onVerifyAuth = { user, pass -> viewModel.verifyApiSettingsAuth(user, pass) },
                onTestConnection = { url -> viewModel.testApiConnection(url) },
                onSaveSettings = { url, sheetId -> viewModel.saveApiSettings(url, sheetId) },
                onResetDefaultUrl = { viewModel.resetDefaultApiUrl() }
            )

            ActiveScreen.SYNC_QUEUE -> SyncQueueScreen(
                state = state,
                onBack = { viewModel.navigateBack() },
                onSyncAllNow = { viewModel.syncAllOutboxNow() },
                onRetryItem = { itemId -> viewModel.retryOutboxItem(itemId) },
                onViewBill = { item -> viewModel.openReceiptForOutboxItem(item) }
            )

            ActiveScreen.CONFIRM_DUTY_OFF -> {
                val preview = remember(
                    state.invoices,
                    state.collections,
                    state.returns,
                    state.shiftState
                ) {
                    viewModel.getDutyOffPreviewReport()
                }
                ConfirmDutyOffScreen(
                    state = state,
                    previewReport = preview,
                    onBack = { viewModel.navigateBack() },
                    onConfirmDutyOff = { viewModel.confirmDutyOffAndGenerateReport() }
                )
            }

            ActiveScreen.DUTY_REPORT -> DutyReportScreen(
                state = state,
                onDone = { viewModel.navigateTo(ActiveScreen.MAIN) },
                onDownloadPdfAgain = { viewModel.downloadDayEndPdfAgain() },
                onThermalPrint = { mode -> viewModel.thermalPrintDayEndSummary(context, mode) },
                onShareWhatsApp = { viewModel.shareDayEndReportViaWhatsApp(context) },
                onOpenPrinterSetup = { viewModel.navigateTo(ActiveScreen.PRINTER_SETUP) }
            )
        }

        // Custom in-app Toast Banner (3s auto-dismiss, never blocks UI)
        ZorexToastOverlay(
            toast = state.toast,
            onDismiss = { viewModel.dismissToast() },
            modifier = Modifier.align(Alignment.TopCenter)
        )
    }
}
