package com.example.data

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject

class ZorexLocalStorage(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("zorex_van_pos_prefs", Context.MODE_PRIVATE)

    companion object {
        const val DEFAULT_API_URL =
            "https://script.google.com/macros/s/AKfycby-9svgb67_aeAXMctpMzkWZC9PMNucj5cifP9Cj0b08CYvnCD_V4a1izCfUQklsuZg/exec"

        private const val KEY_API_URL = "zorex_van_api_url"
        private const val KEY_SHEET_ID = "zorex_van_sheet_id"
        private const val KEY_SESSION = "zorex_van_rep_session_v1"
        private const val KEY_OUTBOX = "zorex_van_outbox_v1"
        private const val KEY_CACHED_DB = "zorex_van_cached_db_v1"
        private const val KEY_BOOTSTRAP_LEGACY = "zorex_van_cached_bootstrap_v1"
        private const val KEY_PRINTER = "zorex_van_printer_config_v1"
        private const val KEY_DUTY_ON = "zorex_van_duty_on_v1"
        private const val KEY_SHIFT = "zorex_van_shift_v1"

        private val sheetUrlRegex = Regex("/spreadsheets/d/([a-zA-Z0-9-_]+)")

        fun extractSheetId(raw: String): String {
            val trimmed = raw.trim()
            if (trimmed.isEmpty()) return ""
            val match = sheetUrlRegex.find(trimmed)
            return match?.groupValues?.getOrNull(1) ?: trimmed
        }
    }

    fun getApiUrl(): String {
        val saved = prefs.getString(KEY_API_URL, null)?.trim()
        return if (saved.isNullOrEmpty()) DEFAULT_API_URL else saved
    }

    fun saveApiUrl(url: String) {
        val cleaned = url.trim()
        prefs.edit().putString(KEY_API_URL, if (cleaned.isEmpty()) DEFAULT_API_URL else cleaned).apply()
    }

    fun resetApiUrl(): String {
        prefs.edit().putString(KEY_API_URL, DEFAULT_API_URL).apply()
        return DEFAULT_API_URL
    }

    fun getSheetId(): String = prefs.getString(KEY_SHEET_ID, "") ?: ""

    fun saveSheetId(sheetId: String) {
        prefs.edit().putString(KEY_SHEET_ID, extractSheetId(sheetId)).apply()
    }

    fun isDutyOn(): Boolean = getShiftState().isDutyOn

    fun saveDutyOn(on: Boolean) {
        val current = getShiftState()
        saveShiftState(current.copy(isDutyOn = on))
    }

    fun getShiftState(): ShiftState {
        val raw = prefs.getString(KEY_SHIFT, null)
        if (raw.isNullOrBlank()) {
            val legacyDuty = prefs.getBoolean(KEY_DUTY_ON, false)
            return ShiftState(isDutyOn = legacyDuty)
        }
        return runCatching {
            val obj = JSONObject(raw)
            ShiftState(
                isDutyOn = obj.optBoolean("isDutyOn", false),
                dutyOnTime = obj.optString("dutyOnTime", ""),
                dutyOffTime = obj.optString("dutyOffTime", ""),
                shiftDate = obj.optString("shiftDate", "")
            )
        }.getOrDefault(ShiftState())
    }

    fun saveShiftState(shift: ShiftState) {
        val obj = JSONObject().apply {
            put("isDutyOn", shift.isDutyOn)
            put("dutyOnTime", shift.dutyOnTime)
            put("dutyOffTime", shift.dutyOffTime)
            put("shiftDate", shift.shiftDate)
        }
        prefs.edit()
            .putString(KEY_SHIFT, obj.toString())
            .putBoolean(KEY_DUTY_ON, shift.isDutyOn)
            .apply()
    }

    fun clearSession() {
        prefs.edit().remove(KEY_SESSION).apply()
    }

    fun saveSession(user: RepUser?) {
        if (user == null) {
            prefs.edit().remove(KEY_SESSION).apply()
            return
        }
        val obj = JSONObject().apply {
            put("userId", user.userId)
            put("username", user.username)
            put("password", user.password)
            put("fullName", user.fullName)
            put("roleName", user.roleName)
            put("status", user.status)
            put("phone", user.phone)
            put("vehicleNo", user.vehicleNo)
        }
        prefs.edit().putString(KEY_SESSION, obj.toString()).apply()
    }

    fun saveBootstrapCache(json: JSONObject) {
        prefs.edit()
            .putString(KEY_CACHED_DB, json.toString())
            .remove(KEY_BOOTSTRAP_LEGACY)
            .apply()
    }

    fun getBootstrapCache(): JSONObject? {
        val raw = prefs.getString(KEY_CACHED_DB, null)
            ?: prefs.getString(KEY_BOOTSTRAP_LEGACY, null)
            ?: return null
        return runCatching { JSONObject(raw) }.getOrNull()
    }

    fun getOutbox(): List<OutboxItem> {
        val raw = prefs.getString(KEY_OUTBOX, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val statusStr = obj.optString("status", "pending").uppercase()
                    val status = if (statusStr == "FAILED") OutboxStatus.FAILED else OutboxStatus.PENDING
                    val receiptObj = obj.optJSONObject("receiptData")
                    add(
                        OutboxItem(
                            id = obj.optString("id"),
                            docNumber = obj.optString("docNumber", obj.optString("id")),
                            actionType = obj.optString("actionType", obj.optString("action")),
                            label = obj.optString("label", obj.optString("description", "Transaction")),
                            shopName = obj.optString("shopName", ""),
                            amount = obj.optDouble("amount", 0.0),
                            createdAt = obj.optString("createdAt"),
                            itemSummary = obj.optString("itemSummary", obj.optString("description", "")),
                            payloadJson = obj.optString("payloadJson"),
                            receiptData = receiptObj?.let { receiptFromJson(it) },
                            status = status,
                            errorReason = obj.optString("errorReason", "")
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    fun saveOutbox(items: List<OutboxItem>) {
        val arr = JSONArray()
        items.forEach { item ->
            arr.put(
                JSONObject().apply {
                    put("id", item.id)
                    put("docNumber", item.docNumber)
                    put("actionType", item.actionType)
                    put("label", item.label)
                    put("shopName", item.shopName)
                    put("amount", item.amount)
                    put("createdAt", item.createdAt)
                    put("itemSummary", item.itemSummary)
                    put("payloadJson", item.payloadJson)
                    put("status", item.status.name.lowercase())
                    put("errorReason", item.errorReason)
                    item.receiptData?.let { put("receiptData", receiptToJson(it)) }
                }
            )
        }
        prefs.edit().putString(KEY_OUTBOX, arr.toString()).apply()
    }

    private fun receiptToJson(r: ReceiptData): JSONObject = JSONObject().apply {
        put("docType", r.docType)
        put("docNumber", r.docNumber)
        put("timestamp", r.timestamp)
        put("shopName", r.shopName)
        put("ownerName", r.ownerName)
        put("shopPhone", r.shopPhone)
        put("repName", r.repName)
        put("vehicleNo", r.vehicleNo)
        put("paymentMethod", r.paymentMethod)
        put("grossTotal", r.grossTotal)
        put("discount", r.discount)
        put("netTotal", r.netTotal)
        put("paidAmount", r.paidAmount)
        put("balanceDue", r.balanceDue)
        put("customerTotalCredit", r.customerTotalCredit)
        put("notes", r.notes)
        put("lines", JSONArray().apply {
            r.lines.forEach { l ->
                put(
                    JSONObject().apply {
                        put("productId", l.productId)
                        put("productName", l.productName)
                        put("qty", l.qty)
                        put("freeQty", l.freeQty)
                        put("unitPrice", l.unitPrice)
                        put("lineTotal", l.lineTotal)
                    }
                )
            }
        })
    }

    private fun receiptFromJson(obj: JSONObject): ReceiptData {
        val linesArr = obj.optJSONArray("lines") ?: JSONArray()
        val lines = buildList {
            for (i in 0 until linesArr.length()) {
                val l = linesArr.optJSONObject(i) ?: continue
                add(
                    InvoiceLine(
                        productId = l.optString("productId"),
                        productName = l.optString("productName"),
                        qty = l.optInt("qty"),
                        freeQty = l.optInt("freeQty"),
                        unitPrice = l.optDouble("unitPrice"),
                        lineTotal = l.optDouble("lineTotal")
                    )
                )
            }
        }
        return ReceiptData(
            docType = obj.optString("docType"),
            docNumber = obj.optString("docNumber"),
            timestamp = obj.optString("timestamp"),
            shopName = obj.optString("shopName"),
            ownerName = obj.optString("ownerName"),
            shopPhone = obj.optString("shopPhone"),
            repName = obj.optString("repName"),
            vehicleNo = obj.optString("vehicleNo"),
            paymentMethod = obj.optString("paymentMethod"),
            lines = lines,
            grossTotal = obj.optDouble("grossTotal"),
            discount = obj.optDouble("discount"),
            netTotal = obj.optDouble("netTotal"),
            paidAmount = obj.optDouble("paidAmount"),
            balanceDue = obj.optDouble("balanceDue"),
            customerTotalCredit = obj.optDouble("customerTotalCredit"),
            notes = obj.optString("notes")
        )
    }

    fun getPrinterConfig(): PrinterConfig {
        val raw = prefs.getString(KEY_PRINTER, null) ?: return PrinterConfig()
        return runCatching {
            val obj = JSONObject(raw)
            PrinterConfig(
                paperWidthMm = obj.optInt("paperWidthMm", 58),
                selectedMac = obj.optString("selectedMac", ""),
                selectedName = obj.optString("selectedName", "")
            )
        }.getOrDefault(PrinterConfig())
    }

    fun savePrinterConfig(config: PrinterConfig) {
        val obj = JSONObject().apply {
            put("paperWidthMm", config.paperWidthMm)
            put("selectedMac", config.selectedMac)
            put("selectedName", config.selectedName)
        }
        prefs.edit().putString(KEY_PRINTER, obj.toString()).apply()
    }
}
