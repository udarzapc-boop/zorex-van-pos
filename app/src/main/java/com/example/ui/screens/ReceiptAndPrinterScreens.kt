package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.*
import com.example.ui.ZorexUiState
import com.example.ui.components.ZorexCard
import com.example.ui.components.ZorexSubScreenHeader
import com.example.ui.theme.*

@Composable
fun PrinterSetupScreen(
    state: ZorexUiState,
    onBack: () -> Unit,
    onSetPaperWidth: (Int) -> Unit,
    onSelectPrinter: (PairedBluetoothPrinter) -> Unit,
    onRefreshPaired: () -> Unit,
    onTestPrint: () -> Unit,
    onShowToast: (String, Boolean) -> Unit
) {
    val context = LocalContext.current

    val btPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val allGranted = grants.values.all { it }
        if (allGranted) {
            onRefreshPaired()
        } else {
            onShowToast("Bluetooth permission denied. Enable it in Settings to scan paired printers.", true)
        }
    }

    fun requestAndRefresh() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            !ZorexBluetoothPrinter.hasConnectPermission(context)
        ) {
            btPermissionLauncher.launch(
                arrayOf(
                    Manifest.permission.BLUETOOTH_CONNECT,
                    Manifest.permission.BLUETOOTH_SCAN
                )
            )
        } else {
            onRefreshPaired()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ZorexBackground),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        ZorexSubScreenHeader(
            title = "Thermal Printer Setup",
            subtitle = "58mm / 80mm Bluetooth ESC/POS",
            onBack = onBack
        )

        Column(
            modifier = Modifier
                .widthIn(max = 480.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Paper Width Selection
            ZorexCard(modifier = Modifier.fillMaxWidth()) {
                Text("Paper Width", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                Spacer(modifier = Modifier.height(10.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    listOf(58 to "58mm (32 cols)", 80 to "80mm (48 cols)").forEach { (mm, label) ->
                        val selected = state.printerConfig.paperWidthMm == mm
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = if (selected) RoyalViolet else ZorexLavenderBanner,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .clickable { onSetPaperWidth(mm) }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    label,
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = if (selected) Color.White else RoyalViolet
                                )
                            }
                        }
                    }
                }
            }

            // Selected Printer & Paired Devices
            ZorexCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Paired Bluetooth Printers", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        Text(
                            text = if (state.printerConfig.selectedMac.isBlank()) "None selected"
                            else "Active: ${state.printerConfig.selectedName} (${state.printerConfig.selectedMac})",
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (state.printerConfig.selectedMac.isBlank()) TextSecondary else EmeraldGreen
                        )
                    }
                    FilledTonalButton(
                        onClick = { requestAndRefresh() },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.testTag("scan_printers_button")
                    ) {
                        Icon(Icons.Filled.BluetoothSearching, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Load Paired")
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                if (state.pairedPrinters.isEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = ZorexLavenderBanner,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Pair your thermal printer in Android Bluetooth Settings first, then tap \"Load Paired\".",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                } else {
                    state.pairedPrinters.forEach { dev ->
                        val isSelected = dev.mac == state.printerConfig.selectedMac
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (isSelected) ZorexLavenderBanner else ZorexSurface,
                            border = BorderStroke(1.dp, if (isSelected) RoyalViolet else DividerLight),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { onSelectPrinter(dev) }
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(Icons.Filled.Print, contentDescription = null, tint = RoyalViolet)
                                    Column {
                                        Text(dev.name, style = MaterialTheme.typography.labelLarge, color = TextPrimary)
                                        Text(dev.mac, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                                    }
                                }
                                if (isSelected) {
                                    Icon(Icons.Filled.CheckCircle, contentDescription = "Selected", tint = RoyalViolet)
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Button(
                    onClick = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                            !ZorexBluetoothPrinter.hasConnectPermission(context)
                        ) {
                            requestAndRefresh()
                        } else {
                            onTestPrint()
                        }
                    },
                    enabled = !state.isPrinting,
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = RoyalViolet),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("test_print_button")
                ) {
                    if (state.isPrinting) {
                        CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Sending Test Print...")
                    } else {
                        Icon(Icons.Filled.Print, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Print Test Receipt", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
fun ReceiptViewScreen(
    state: ZorexUiState,
    onDone: () -> Unit,
    onPrintAndroidBt: (String) -> Unit,
    onPrintRawBt: (String) -> Unit,
    onPrintBle: (String) -> Unit,
    onCopyReceipt: (String) -> Unit,
    onOpenPrinterSetup: () -> Unit
) {
    val context = LocalContext.current
    val receipt = state.currentReceipt

    val formattedText = remember(receipt, state.invoiceTemplate, state.printerConfig.paperWidthMm) {
        if (receipt == null) ""
        else ThermalReceiptFormatter.formatReceipt(
            receipt = receipt,
            template = state.invoiceTemplate,
            cols = state.printerConfig.columns
        )
    }

    val btPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        if (grants.values.all { it }) {
            onPrintAndroidBt(formattedText)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ZorexBackground),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        ZorexSubScreenHeader(
            title = receipt?.docType ?: "Thermal Receipt",
            subtitle = "${state.printerConfig.paperWidthMm}mm • ${receipt?.docNumber ?: ""}",
            onBack = onDone,
            trailing = {
                IconButton(onClick = onOpenPrinterSetup) {
                    Icon(Icons.Outlined.Settings, contentDescription = "Printer Setup", tint = RoyalViolet)
                }
            }
        )

        Column(
            modifier = Modifier
                .widthIn(max = 480.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Authentic Thermal Paper Preview Card
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = Color(0xFFFFFDF8),
                border = BorderStroke(1.dp, ZorexLavenderBorder),
                shadowElevation = 4.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(16.dp)
                ) {
                    Text(
                        text = formattedText.ifBlank { "No receipt selected." },
                        fontFamily = JetBrainsMono,
                        fontSize = if (state.printerConfig.paperWidthMm == 80) 11.sp else 12.sp,
                        lineHeight = 16.sp,
                        color = TextPrimary,
                        modifier = Modifier.testTag("receipt_monospace_preview")
                    )
                }
            }

            // 4 Safe Non-Blocking Print & Copy Actions
            ZorexCard(modifier = Modifier.fillMaxWidth()) {
                Text("Print & Export", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                Spacer(modifier = Modifier.height(12.dp))

                Button(
                    onClick = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                            !ZorexBluetoothPrinter.hasConnectPermission(context)
                        ) {
                            btPermLauncher.launch(arrayOf(Manifest.permission.BLUETOOTH_CONNECT))
                        } else {
                            onPrintAndroidBt(formattedText)
                        }
                    },
                    enabled = !state.isPrinting,
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = RoyalViolet),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("print_android_bt_button")
                ) {
                    Icon(Icons.Filled.Print, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Print via Android APK (Bluetooth)", fontWeight = FontWeight.Bold)
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = { onPrintRawBt(formattedText) },
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, RoyalViolet),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("print_rawbt_button")
                    ) {
                        Text("Print via RawBT", color = RoyalViolet, fontWeight = FontWeight.SemiBold)
                    }
                    OutlinedButton(
                        onClick = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                                !ZorexBluetoothPrinter.hasConnectPermission(context)
                            ) {
                                btPermLauncher.launch(arrayOf(Manifest.permission.BLUETOOTH_CONNECT))
                            } else {
                                onPrintBle(formattedText)
                            }
                        },
                        enabled = !state.isPrinting,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, RoyalViolet),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("print_ble_button")
                    ) {
                        Text("BLE Print", color = RoyalViolet, fontWeight = FontWeight.SemiBold)
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    FilledTonalButton(
                        onClick = { onCopyReceipt(formattedText) },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("copy_receipt_button")
                    ) {
                        Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Copy Text")
                    }
                    Button(
                        onClick = onDone,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldGreen),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("receipt_done_button")
                    ) {
                        Text("← Done", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
