package com.example.domain.format

import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

object BrFormatters {
    private val ptBr = Locale("pt", "BR")

    fun currency(value: Double): String {
        val format = NumberFormat.getCurrencyInstance(ptBr)
        return format.format(value)
    }

    fun currencyCompact(value: Double): String {
        val absVal = abs(value)
        val sign = if (value < 0) "-" else ""
        return when {
            absVal >= 1_000_000.0 -> "${sign}R$ ${String.format(ptBr, "%.2f", absVal / 1_000_000.0)}M"
            absVal >= 1_000.0 -> "${sign}R$ ${String.format(ptBr, "%.1f", absVal / 1_000.0)}k"
            else -> currency(value)
        }
    }

    fun percent(value: Double, decimals: Int = 2): String {
        return "${String.format(ptBr, "%.${decimals}f", value)}%"
    }

    fun signedPercent(value: Double, decimals: Int = 2): String {
        val prefix = if (value >= 0) "+" else ""
        return "$prefix${String.format(ptBr, "%.${decimals}f", value)}%"
    }

    fun decimalInput(value: Double, decimals: Int = 2): String {
        val formatted = String.format(Locale.US, "%.${decimals}f", value)
        return formatted.trimEnd('0').trimEnd('.')
    }

    fun parseNumber(raw: String, fallback: Double): Double {
        val cleaned = raw.trim()
            .replace("R$", "")
            .replace("%", "")
            .replace(" ", "")
        if (cleaned.isEmpty()) return 0.0
        val normalized = if (cleaned.contains(",") && cleaned.contains(".")) {
            cleaned.replace(".", "").replace(",", ".")
        } else if (cleaned.contains(",")) {
            cleaned.replace(",", ".")
        } else {
            cleaned
        }
        return normalized.toDoubleOrNull() ?: fallback
    }

    fun shortDate(date: Date): String {
        val sdf = SimpleDateFormat("dd/MM/yyyy", ptBr)
        return sdf.format(date)
    }

    fun dateTime(date: Date): String {
        val sdf = SimpleDateFormat("dd/MM/yyyy HH:mm", ptBr)
        return sdf.format(date)
    }
}
