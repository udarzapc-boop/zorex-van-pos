package com.example.data

import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object SafeHelpers {
    private val numMatchRegex = Regex("-?\\d+(?:\\.\\d+)?|-?\\.\\d+")
    private val moneySymbols = DecimalFormatSymbols(Locale("en", "LK")).apply {
        groupingSeparator = ','
        decimalSeparator = '.'
    }
    private val moneyFormat = DecimalFormat("#,##0.00", moneySymbols)

    fun safeNum(v: Any?): Double {
        if (v == null) return 0.0
        if (v is Number) {
            val d = v.toDouble()
            return if (d.isNaN() || d.isInfinite()) 0.0 else d
        }
        val noCommas = v.toString().replace(",", "")
        val match = numMatchRegex.find(noCommas)?.value ?: return 0.0
        val parsed = match.toDoubleOrNull() ?: return 0.0
        return if (parsed.isNaN() || parsed.isInfinite()) 0.0 else parsed
    }

    fun safeInt(v: Any?): Int = safeNum(v).toInt()

    fun safeMoney(v: Any?): String {
        return moneyFormat.format(safeNum(v))
    }

    fun safeStr(v: Any?, fallback: String = ""): String {
        val s = v?.toString()?.trim() ?: ""
        return if (s.isEmpty() || s.equals("null", ignoreCase = true)) fallback else s
    }

    fun todayIsoDate(): String {
        return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
    }

    fun nowTimestamp(): String {
        return SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())
    }

    fun shortTime(timestamp: String): String {
        return if (timestamp.length >= 16) timestamp.substring(11, 16) else timestamp
    }

    fun datePart(dateOrTs: String): String {
        return if (dateOrTs.length >= 10) dateOrTs.substring(0, 10) else dateOrTs
    }
}
