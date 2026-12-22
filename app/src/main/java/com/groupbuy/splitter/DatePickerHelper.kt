package com.groupbuy.splitter

import android.app.DatePickerDialog
import android.content.Context
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

fun todayDateStamp(): String =
    SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Calendar.getInstance().time)

fun normalizeDateOnly(raw: String): String {
    val cleaned = raw.trim().replace('/', '-')
    val inputPatterns = listOf(
        "yyyy-MM-dd HH:mm:ss",
        "yyyy-MM-dd HH:mm",
        "yyyy-M-d H:m",
        "yyyy-MM-dd",
        "yyyy-M-d"
    )
    val parsed = inputPatterns.firstNotNullOfOrNull { pattern ->
        runCatching {
            SimpleDateFormat(pattern, Locale.getDefault()).apply {
                isLenient = false
            }.parse(cleaned)
        }.getOrNull()
    } ?: Calendar.getInstance().time

    return SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(parsed)
}

fun showTripDatePicker(
    context: Context,
    currentDate: String,
    onDatePicked: (String) -> Unit
) {
    val dateFmt = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
    val cal = Calendar.getInstance()
    val parsed = runCatching { dateFmt.parse(normalizeDateOnly(currentDate)) }.getOrNull()
    if (parsed != null) {
        cal.time = parsed
    }

    DatePickerDialog(
        context,
        { _, year, month, dayOfMonth ->
            cal.set(Calendar.YEAR, year)
            cal.set(Calendar.MONTH, month)
            cal.set(Calendar.DAY_OF_MONTH, dayOfMonth)
            onDatePicked(dateFmt.format(cal.time))
        },
        cal.get(Calendar.YEAR),
        cal.get(Calendar.MONTH),
        cal.get(Calendar.DAY_OF_MONTH)
    ).show()
}
