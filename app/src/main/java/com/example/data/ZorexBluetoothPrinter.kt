package com.example.data

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.util.Base64
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.IOException
import java.util.UUID
import kotlin.coroutines.resume

object ThermalReceiptFormatter {
    fun formatReceipt(
        receipt: ReceiptData,
        template: InvoiceTemplateConfig,
        cols: Int
    ): String {
        val sb = StringBuilder()
        val sep = "-".repeat(cols)
        val dblSep = "=".repeat(cols)

        fun center(text: String): String {
            val t = text.take(cols)
            val pad = ((cols - t.length) / 2).coerceAtLeast(0)
            return " ".repeat(pad) + t
        }

        fun twoCol(left: String, right: String): String {
            val r = right.take(cols / 2)
            val maxL = (cols - r.length - 1).coerceAtLeast(1)
            val l = left.take(maxL)
            val spaces = (cols - l.length - r.length).coerceAtLeast(1)
            return l + " ".repeat(spaces) + r
        }

        sb.appendLine(center(template.companyName.uppercase()))
        if (template.tagline.isNotBlank()) sb.appendLine(center(template.tagline))
        if (template.address.isNotBlank()) sb.appendLine(center(template.address))
        if (template.phone.isNotBlank()) sb.appendLine(center("Tel: ${template.phone}"))
        sb.appendLine(dblSep)
        sb.appendLine(center(receipt.docType.uppercase()))
        sb.appendLine(sep)
        sb.appendLine(twoCol("No: ${receipt.docNumber}", SafeHelpers.shortTime(receipt.timestamp)))
        sb.appendLine("Date: ${SafeHelpers.datePart(receipt.timestamp)}")
        sb.appendLine("Rep : ${receipt.repName.take(cols - 6)}")
        if (receipt.vehicleNo.isNotBlank()) {
            sb.appendLine("Van : ${receipt.vehicleNo}")
        }
        sb.appendLine(sep)
        sb.appendLine("Shop: ${receipt.shopName.take(cols - 6)}")
        if (receipt.ownerName.isNotBlank()) sb.appendLine("Attn: ${receipt.ownerName.take(cols - 6)}")
        if (receipt.shopPhone.isNotBlank()) sb.appendLine("Tel : ${receipt.shopPhone}")
        sb.appendLine(sep)

        if (receipt.lines.isNotEmpty()) {
            sb.appendLine(twoCol("ITEM / QTY", "AMOUNT"))
            sb.appendLine(sep)
            receipt.lines.forEach { line ->
                sb.appendLine(line.productName.take(cols))
                val qtyStr = buildString {
                    append("${line.qty} x ${SafeHelpers.safeMoney(line.unitPrice)}")
                    if (line.freeQty > 0) append(" (+${line.freeQty}F)")
                }
                val amtStr = SafeHelpers.safeMoney(line.lineTotal)
                sb.appendLine(twoCol("  $qtyStr", amtStr))
            }
            sb.appendLine(sep)
        }

        when (receipt.docType) {
            "PAYMENT RECEIPT" -> {
                sb.appendLine(twoCol("Method:", receipt.paymentMethod))
                sb.appendLine(twoCol("Paid Amount:", "Rs.${SafeHelpers.safeMoney(receipt.paidAmount)}"))
            }
            "SALES RETURN" -> {
                sb.appendLine(twoCol("Condition:", receipt.paymentMethod))
                sb.appendLine(twoCol("Return Value:", "Rs.${SafeHelpers.safeMoney(receipt.netTotal)}"))
                if (receipt.notes.isNotBlank()) sb.appendLine("Note: ${receipt.notes}")
            }
            "SAMPLE" -> {
                sb.appendLine(twoCol("Type:", "Free Sample Issue"))
                sb.appendLine(twoCol("Net Total:", "Rs.0.00"))
            }
            else -> {
                if (receipt.discount > 0) {
                    sb.appendLine(twoCol("Gross Total:", SafeHelpers.safeMoney(receipt.grossTotal)))
                    sb.appendLine(twoCol("Discount:", "-${SafeHelpers.safeMoney(receipt.discount)}"))
                }
                sb.appendLine(twoCol("NET TOTAL:", "Rs.${SafeHelpers.safeMoney(receipt.netTotal)}"))
                sb.appendLine(twoCol("Pay Mode:", receipt.paymentMethod))
                sb.appendLine(twoCol("Paid Amount:", "Rs.${SafeHelpers.safeMoney(receipt.paidAmount)}"))
                if (receipt.balanceDue > 0) {
                    sb.appendLine(twoCol("Bill Due:", "Rs.${SafeHelpers.safeMoney(receipt.balanceDue)}"))
                }
            }
        }

        if (template.showCustomerBalance) {
            sb.appendLine(sep)
            sb.appendLine(twoCol("Total Shop Credit:", "Rs.${SafeHelpers.safeMoney(receipt.customerTotalCredit)}"))
        }

        sb.appendLine(dblSep)
        if (template.footerNote.isNotBlank()) {
            sb.appendLine(center(template.footerNote))
        }
        sb.appendLine(center("*** ZOREX VAN POS ***"))
        sb.appendLine()
        sb.appendLine()
        return sb.toString()
    }

    fun formatDayEndSummary(
        report: DayEndReportData,
        template: InvoiceTemplateConfig,
        cols: Int
    ): String {
        val sb = StringBuilder()
        val sep = "-".repeat(cols)
        val dblSep = "=".repeat(cols)

        fun center(text: String): String {
            val t = text.take(cols)
            val pad = ((cols - t.length) / 2).coerceAtLeast(0)
            return " ".repeat(pad) + t
        }

        fun twoCol(left: String, right: String): String {
            val r = right.take(cols / 2)
            val maxL = (cols - r.length - 1).coerceAtLeast(1)
            val l = left.take(maxL)
            val spaces = (cols - l.length - r.length).coerceAtLeast(1)
            return l + " ".repeat(spaces) + r
        }

        sb.appendLine(center(template.companyName.uppercase()))
        sb.appendLine(dblSep)
        sb.appendLine(center("DAY-END SHIFT SUMMARY"))
        sb.appendLine(center("STATUS: SHIFT CLOSED"))
        sb.appendLine(sep)
        sb.appendLine("Date: ${report.shiftDate}")
        sb.appendLine("Rep : ${report.repName.take(cols - 6)}")
        if (report.vehicleNo.isNotBlank()) sb.appendLine("Van : ${report.vehicleNo}")
        if (report.loadingId.isNotBlank()) sb.appendLine("Load: ${report.loadingId}")
        sb.appendLine("ON  : ${SafeHelpers.shortTime(report.dutyOnTime)}  OFF: ${SafeHelpers.shortTime(report.dutyOffTime)}")
        sb.appendLine("Dur : ${report.shiftDuration}")
        sb.appendLine(sep)
        sb.appendLine(twoCol("DAY SALES:", "Rs.${SafeHelpers.safeMoney(report.totalDaySales)}"))
        sb.appendLine(twoCol("  Cash Bills:", "Rs.${SafeHelpers.safeMoney(report.cashSalesTotal)}"))
        sb.appendLine(twoCol("  Credit Bills:", "Rs.${SafeHelpers.safeMoney(report.creditSalesTotal)}"))
        sb.appendLine(sep)
        sb.appendLine(twoCol("CASH IN HAND:", "Rs.${SafeHelpers.safeMoney(report.cashInHand)}"))
        sb.appendLine(twoCol("  Credit Coll:", "Rs.${SafeHelpers.safeMoney(report.creditCollectionsTotal)}"))
        if (report.chequeBankCollectionsTotal > 0) {
            sb.appendLine(twoCol("  Cheque/Bank:", "Rs.${SafeHelpers.safeMoney(report.chequeBankCollectionsTotal)}"))
        }
        sb.appendLine(twoCol("CREDIT GIVEN:", "Rs.${SafeHelpers.safeMoney(report.creditGivenToday)}"))
        sb.appendLine(twoCol("RETURNS (${report.totalReturnUnits}u):", "Rs.${SafeHelpers.safeMoney(report.totalReturnsAmount)}"))
        sb.appendLine(sep)
        if (report.rows.isNotEmpty()) {
            sb.appendLine(twoCol("SHOP / MODE", "AMOUNT"))
            sb.appendLine(sep)
            report.rows.forEach { row ->
                sb.appendLine("${row.index}. ${row.shopName.take(cols - 4)}")
                val amtStr = if (row.isDeduction) "-${SafeHelpers.safeMoney(row.amount)}" else SafeHelpers.safeMoney(row.amount)
                sb.appendLine(twoCol("   ${row.docRef} ${row.mode}", amtStr))
            }
            sb.appendLine(sep)
        }
        sb.appendLine(twoCol("NET TOTAL:", "Rs.${SafeHelpers.safeMoney(report.netTotalAmount)}"))
        sb.appendLine(dblSep)
        sb.appendLine()
        sb.appendLine("Rep Sig  : ___________________")
        sb.appendLine("Cashier  : ___________________")
        sb.appendLine()
        sb.appendLine(center("*** ZOREX VAN POS ***"))
        sb.appendLine()
        sb.appendLine()
        return sb.toString()
    }

    fun buildRawBtUri(escPosText: String): String {
        val base64 = Base64.encodeToString(escPosText.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
        return "rawbt:base64,$base64"
    }
}

object ZorexBluetoothPrinter {
    private val SPP_UUID: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")

    fun hasConnectPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) ==
                PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    private fun getAdapter(context: Context): BluetoothAdapter? {
        val manager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        return manager?.adapter ?: BluetoothAdapter.getDefaultAdapter()
    }

    @SuppressLint("MissingPermission")
    fun getPairedDevices(context: Context): Result<List<PairedBluetoothPrinter>> {
        if (!hasConnectPermission(context)) {
            return Result.failure(SecurityException("Bluetooth Connect permission is required"))
        }
        val adapter = getAdapter(context)
            ?: return Result.failure(IllegalStateException("Bluetooth not supported on this device"))
        if (!adapter.isEnabled) {
            return Result.failure(IllegalStateException("Please turn on Bluetooth first"))
        }
        val bonded = adapter.bondedDevices.orEmpty()
        val list = bonded.map { device ->
            PairedBluetoothPrinter(
                name = device.name ?: "Bluetooth Printer",
                mac = device.address ?: ""
            )
        }.filter { it.mac.isNotBlank() }
        return Result.success(list)
    }

    @SuppressLint("MissingPermission")
    suspend fun printClassicSpp(
        context: Context,
        mac: String,
        escPosText: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            if (!hasConnectPermission(context)) {
                throw SecurityException("Bluetooth permission not granted")
            }
            if (mac.isBlank()) {
                throw IllegalArgumentException("No Bluetooth printer selected. Open Printer Setup first.")
            }
            val adapter = getAdapter(context)
                ?: throw IllegalStateException("Bluetooth adapter unavailable")
            if (!adapter.isEnabled) {
                throw IllegalStateException("Bluetooth is turned off")
            }
            val device: BluetoothDevice = adapter.getRemoteDevice(mac)
            runCatching { adapter.cancelDiscovery() }

            val socket = device.createRfcommSocketToServiceRecord(SPP_UUID)
            socket.use { s ->
                s.connect()
                val out = s.outputStream
                // ESC/POS initialize + text + feed + partial cut
                val init = byteArrayOf(0x1B, 0x40)
                val body = escPosText.toByteArray(Charsets.UTF_8)
                val feedAndCut = byteArrayOf(0x0A, 0x0A, 0x0A, 0x1D, 0x56, 0x42, 0x00)
                out.write(init)
                out.write(body)
                out.write(feedAndCut)
                out.flush()
            }
        }
    }

    @SuppressLint("MissingPermission")
    suspend fun printBle(
        context: Context,
        mac: String,
        escPosText: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        if (!hasConnectPermission(context)) {
            return@withContext Result.failure(SecurityException("Bluetooth permission not granted"))
        }
        if (mac.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("Select a printer in Printer Setup first"))
        }
        val adapter = getAdapter(context)
            ?: return@withContext Result.failure(IllegalStateException("Bluetooth adapter unavailable"))
        if (!adapter.isEnabled) {
            return@withContext Result.failure(IllegalStateException("Bluetooth is turned off"))
        }
        val device = runCatching { adapter.getRemoteDevice(mac) }.getOrNull()
            ?: return@withContext Result.failure(IllegalArgumentException("Invalid printer MAC address"))

        val result = withTimeoutOrNull(8000L) {
            suspendCancellableCoroutine<Result<Unit>> { cont ->
                val payload = byteArrayOf(0x1B, 0x40) +
                    escPosText.toByteArray(Charsets.UTF_8) +
                    byteArrayOf(0x0A, 0x0A, 0x0A)

                val gatt = device.connectGatt(context, false, object : BluetoothGattCallback() {
                    override fun onConnectionStateChange(g: BluetoothGatt, status: Int, newState: Int) {
                        if (newState == BluetoothProfile.STATE_CONNECTED) {
                            g.discoverServices()
                        } else if (newState == BluetoothProfile.STATE_DISCONNECTED) {
                            g.close()
                            if (cont.isActive) {
                                cont.resume(Result.failure(IOException("BLE printer disconnected (status $status)")))
                            }
                        }
                    }

                    override fun onServicesDiscovered(g: BluetoothGatt, status: Int) {
                        if (status != BluetoothGatt.GATT_SUCCESS) {
                            g.disconnect()
                            g.close()
                            if (cont.isActive) cont.resume(Result.failure(IOException("BLE services not found")))
                            return
                        }
                        val writableChar = g.services.asSequence()
                            .flatMap { it.characteristics.asSequence() }
                            .firstOrNull { char ->
                                (char.properties and BluetoothGattCharacteristic.PROPERTY_WRITE) != 0 ||
                                    (char.properties and BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE) != 0
                            }
                        if (writableChar == null) {
                            g.disconnect()
                            g.close()
                            if (cont.isActive) cont.resume(Result.failure(IllegalStateException("No writable BLE print characteristic")))
                            return
                        }

                        var idx = 0
                        val chunkSize = 20
                        var success = true
                        while (idx < payload.size) {
                            val end = minOf(idx + chunkSize, payload.size)
                            val chunk = payload.copyOfRange(idx, end)
                            @Suppress("DEPRECATION")
                            writableChar.value = chunk
                            @Suppress("DEPRECATION")
                            if (!g.writeCharacteristic(writableChar)) {
                                success = false
                                break
                            }
                            idx = end
                            Thread.sleep(25)
                        }
                        g.disconnect()
                        g.close()
                        if (cont.isActive) {
                            if (success) cont.resume(Result.success(Unit))
                            else cont.resume(Result.failure(IOException("Failed writing BLE print chunks")))
                        }
                    }
                })

                cont.invokeOnCancellation {
                    runCatching {
                        gatt?.disconnect()
                        gatt?.close()
                    }
                }
            }
        }
        result ?: Result.failure(IOException("BLE connection timed out. Try Android Classic BT or RawBT."))
    }
}
