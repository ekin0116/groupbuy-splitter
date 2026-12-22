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

fun renderReceiptBitmap(lines: List<String>): Bitmap {
    val width = 1080
    val padding = 64f
    val lineHeight = 52f
    val height = (padding * 2 + lines.size * lineHeight + 40f).toInt().coerceAtLeast(420)
    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    canvas.drawColor(Color.WHITE)

    val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#111827")
        textSize = 40f
        isFakeBoldText = true
    }
    val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#1F2937")
        textSize = 31f
    }
    var y = padding + 32f
    lines.forEachIndexed { idx, line ->
        canvas.drawText(line, padding, y, if (idx == 0) titlePaint else bodyPaint)
        y += lineHeight
    }
    return bitmap
}

fun renderReceiptPdfBytes(lines: List<String>): ByteArray {
    val doc = PdfDocument()
    val info = PdfDocument.PageInfo.Builder(595, (120 + lines.size * 24).coerceAtLeast(420), 1).create()
    val page = doc.startPage(info)
    page.canvas.drawColor(Color.WHITE)

    val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.BLACK
        textSize = 18f
        isFakeBoldText = true
    }
    val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.DKGRAY
        textSize = 13f
    }
    var y = 48f
    lines.forEachIndexed { idx, line ->
        page.canvas.drawText(line, 36f, y, if (idx == 0) titlePaint else bodyPaint)
        y += 23f
    }
    doc.finishPage(page)
    return ByteArrayOutputStream().use { out ->
        doc.writeTo(out)
        doc.close()
        out.toByteArray()
    }
}

private fun csvEscape(value: String): String =
    if (value.contains(',') || value.contains('"') || value.contains('\n')) {
        "\"${value.replace("\"", "\"\"")}\""
    } else value

fun buildCsvBytes(
    activePeople: List<Person>,
    items: List<LineItem>,
    adjustments: List<TripAdjustment>,
    dateTime: String,
    lang: AppLang
): ByteArray {
    val sb = StringBuilder().append('\uFEFF')
    sb.appendLine(if (lang == AppLang.ZH) "日期时间,$dateTime" else "DateTime,$dateTime")
    val header = mutableListOf(
        if (lang == AppLang.ZH) "菜名" else "Item",
        if (lang == AppLang.ZH) "金额" else "TotalAmount",
        if (lang == AppLang.ZH) "购买重量" else "ReceiptQty",
        if (lang == AppLang.ZH) "实际总重" else "ActualSum"
    )
    activePeople.forEach { header += "${it.name}_Qty" }
    activePeople.forEach { header += "${it.name}_Amt" }
    sb.appendLine(header.joinToString(",") { csvEscape(it) })
    items.forEach { item ->
        val row = mutableListOf(item.name, item.totalAmount, item.receiptQty, fmt2(item.actualSum(activePeople)))
        activePeople.forEach { p -> row += fmt2(item.qtyOf(p.id)) }
        activePeople.forEach { p -> row += fmt2(item.amountFor(p.id, activePeople)) }
        sb.appendLine(row.joinToString(",") { csvEscape(it) })
    }
    adjustments.forEach { adj ->
        val row = mutableListOf(adj.label, adj.amount, "", adj.mode.name)
        activePeople.forEach { row += "" }
        activePeople.forEach { p -> row += fmt2(adjustmentShareOf(p.id, activePeople, items, listOf(adj))) }
        sb.appendLine(row.joinToString(",") { csvEscape(it) })
    }
    val subRow = mutableListOf(if (lang == AppLang.ZH) "总金额" else "Subtotal", "", "", "")
    activePeople.forEach { subRow += "" }
    activePeople.forEach { p -> subRow += fmtWhole(exactTotalOf(p.id, activePeople, items, adjustments)) }
    sb.appendLine(subRow.joinToString(",") { csvEscape(it) })
    return sb.toString().toByteArray(Charsets.UTF_8)
}

fun saveBytesLocally(
    context: Context,
    fileName: String,
    mimeType: String,
    bytes: ByteArray,
    isImage: Boolean
): Uri? {
    val dirPath = if (isImage) "${Environment.DIRECTORY_PICTURES}/GroupBuyReports"
    else "${Environment.DIRECTORY_DOCUMENTS}/GroupBuyReports"
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        val collection = if (isImage) MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        else MediaStore.Files.getContentUri("external")
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
            put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
            put(MediaStore.MediaColumns.RELATIVE_PATH, dirPath)
        }
        context.contentResolver.insert(collection, values)?.also { uri ->
            context.contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
        }
    } else {
        val base = Environment.getExternalStoragePublicDirectory(
            if (isImage) Environment.DIRECTORY_PICTURES else Environment.DIRECTORY_DOCUMENTS
        )
        val file = File(File(base, "GroupBuyReports").apply { mkdirs() }, fileName)
        FileOutputStream(file).use { it.write(bytes) }
        Uri.fromFile(file)
    }
}

fun saveAndShareExport(
    context: Context,
    baseLabel: String,
    format: ExportFormat,
    lines: List<String>,
    shareAfterSave: Boolean
) {
    val ext = if (format == ExportFormat.PNG) "png" else "pdf"
    val fileName = "${sanitizeFileName(baseLabel)}_${nowFileStamp()}.$ext"
    val mime = if (format == ExportFormat.PNG) "image/png" else "application/pdf"
    val bytes = if (format == ExportFormat.PNG) {
        ByteArrayOutputStream().use { out ->
            renderReceiptBitmap(lines).compress(Bitmap.CompressFormat.PNG, 100, out)
            out.toByteArray()
        }
    } else renderReceiptPdfBytes(lines)
    saveBytesLocally(context, fileName, mime, bytes, isImage = format == ExportFormat.PNG)
    Toast.makeText(context, "Saved $fileName", Toast.LENGTH_SHORT).show()
    if (shareAfterSave) {
        val cacheFile = File(File(context.cacheDir, "exports").apply { mkdirs() }, fileName)
        FileOutputStream(cacheFile).use { it.write(bytes) }
        val shareUri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", cacheFile)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mime
            putExtra(Intent.EXTRA_STREAM, shareUri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, fileName))
    }
}
