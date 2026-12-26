package ru.chitatelsky.dnevnik.ui.components

import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Material DatePicker works with UTC midnight, while the diary stores local instants.
 * Store the chosen calendar date at local noon to keep it stable across time zones/DST.
 */
fun epochMillisToPickerDate(epochMs: Long, zone: ZoneId = ZoneId.systemDefault()): Long =
    Instant.ofEpochMilli(epochMs).atZone(zone).toLocalDate()
        .atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

fun pickerDateToEpochMillis(pickerUtcMillis: Long, zone: ZoneId = ZoneId.systemDefault()): Long =
    Instant.ofEpochMilli(pickerUtcMillis).atZone(ZoneOffset.UTC).toLocalDate()
        .atTime(12, 0).atZone(zone).toInstant().toEpochMilli()

fun formatBookDate(epochMs: Long, zone: ZoneId = ZoneId.systemDefault(), locale: Locale = Locale.getDefault()): String =
    DateTimeFormatter.ofPattern("d MMMM yyyy", locale)
        .format(Instant.ofEpochMilli(epochMs).atZone(zone))
