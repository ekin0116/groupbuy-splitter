package com.groupbuy.splitter

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.widget.Toast
import androidx.core.content.FileProvider
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import kotlin.math.abs

fun buildPersonLines(
    person: Person,
    activePeople: List<Person>,
    items: List<LineItem>,
    adjustments: List<TripAdjustment>,
    currency: String,
    dateTime: String,
    lang: AppLang,
    trackPaid: Boolean,
    isPaid: Boolean,
    trackFronter: Boolean,
    fronterName: String?
): List<String> {
    val lines = mutableListOf<String>()
    lines += if (lang == AppLang.ZH) "${person.name} - 拼单账单" else "${person.name} - Group Buy Report"
    lines += if (lang == AppLang.ZH) "日期时间: $dateTime" else "Date & Time: $dateTime"
    if (trackFronter && !fronterName.isNullOrBlank()) {
        lines += if (lang == AppLang.ZH) "垫付人: $fronterName" else "Paid by: $fronterName"
    }
    if (trackPaid) {
        val status = if (isPaid) {
            if (lang == AppLang.ZH) "已付" else "Paid"
        } else {
            if (lang == AppLang.ZH) "未付" else "Unpaid"
        }
        lines += if (lang == AppLang.ZH) "付款状态: $status" else "Status: $status"
    }
    lines += "--------------------------------"
    items.forEach { item ->
        val q = item.qtyOf(person.id)
        if (q > 0.0) {
            val share = item.amountFor(person.id, activePeople)
            lines += "${item.name}: ${fmt2(q)} ${item.unit} = $currency${fmt2(share)}"
        }
    }
    val adjShare = adjustmentShareOf(person.id, activePeople, items, adjustments)
    if (abs(adjShare) > 0.004) {
        val lbl = if (lang == AppLang.ZH) "运费/折扣分摊" else "Shared fees / discounts"
        lines += "$lbl: $currency${fmt2(adjShare)}"
    }
    val exact = exactTotalOf(person.id, activePeople, items, adjustments)
    lines += "--------------------------------"
    lines += if (lang == AppLang.ZH) {
        "应付总额: $currency${fmtWhole(exact)} (精确: $currency${fmt2(exact)})"
    } else {
        "Total: $currency${fmtWhole(exact)} (exact: $currency${fmt2(exact)})"
    }
    return lines
}

fun buildCombinedLines(
    activePeople: List<Person>,
    roster: List<Person>,
    items: List<LineItem>,
    adjustments: List<TripAdjustment>,
    currency: String,
    dateTime: String,
    lang: AppLang,
    trackPaid: Boolean,
    paidStatus: Map<String, Boolean>,
    trackFronter: Boolean,
    fronterPersonId: String?
): List<String> {
    val lines = mutableListOf<String>()
    lines += if (lang == AppLang.ZH) "拼单总账单" else "Combined Group Buy Report"
    lines += if (lang == AppLang.ZH) "日期时间: $dateTime" else "Date & Time: $dateTime"
    val fronterName = roster.find { it.id == fronterPersonId }?.name
    if (trackFronter && !fronterName.isNullOrBlank()) {
        lines += if (lang == AppLang.ZH) "垫付人: $fronterName" else "Paid by: $fronterName"
    }
    lines += "--------------------------------"
    activePeople.forEach { p ->
        val exact = exactTotalOf(p.id, activePeople, items, adjustments)
        val badge = if (trackPaid) {
            val paid = paidStatus[p.id] == true
            if (lang == AppLang.ZH) {
                if (paid) " [已付]" else " [未付]"
            } else {
                if (paid) " [Paid]" else " [Unpaid]"
            }
        } else ""
        lines += "${p.name}$badge: $currency${fmtWhole(exact)} ($currency${fmt2(exact)})"
    }
    lines += "--------------------------------"
    items.forEach { item ->
        val price = item.totalAmount.toDoubleOrNull() ?: 0.0
        val actual = item.actualSum(activePeople)
        lines += "${item.name} • $currency${fmt2(price)} (${fmt2(actual)} ${item.unit})"
        item.weightStatusNote(activePeople, lang)?.let { lines += "  $it" }
        activePeople.forEach { p ->
            val q = item.qtyOf(p.id)
            if (q > 0.0) {
                lines += "  ${p.name}: ${fmt2(q)} ${item.unit} = $currency${fmt2(item.amountFor(p.id, activePeople))}"
            }
        }
    }
    if (adjustments.isNotEmpty()) {
        lines += "--------------------------------"
        adjustments.forEach { adj ->
            val amt = adj.amount.toDoubleOrNull() ?: 0.0
            val modeText = if (adj.mode == FeeSplitMode.EVEN) {
                if (lang == AppLang.ZH) "均摊" else "Even"
            } else {
                if (lang == AppLang.ZH) "按比例" else "Proportional"
            }
            lines += "${adj.label}: $currency${fmt2(amt)} ($modeText)"
        }
    }
    val tripTotal = items.sumOf { it.totalAmount.toDoubleOrNull() ?: 0.0 } +
        adjustments.sumOf { it.amount.toDoubleOrNull() ?: 0.0 }
    val roundedSum = activePeople.sumOf {
        roundWholeDouble(exactTotalOf(it.id, activePeople, items, adjustments))
    }
    val gap = roundedSum - tripTotal
    lines += "--------------------------------"
    lines += if (lang == AppLang.ZH) {
        "取整合计: $currency${fmtWhole(roundedSum)} / 账单总额: $currency${fmt2(tripTotal)} (差额: ${fmt2(gap)})"
    } else {
        "Rounded sum: $currency${fmtWhole(roundedSum)} vs Trip total: $currency${fmt2(tripTotal)} (gap: ${fmt2(gap)})"
    }
    return lines
}
