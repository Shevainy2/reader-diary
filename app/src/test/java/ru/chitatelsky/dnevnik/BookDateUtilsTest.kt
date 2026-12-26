package ru.chitatelsky.dnevnik

import org.junit.Assert.assertEquals
import org.junit.Test
import ru.chitatelsky.dnevnik.ui.components.epochMillisToPickerDate
import ru.chitatelsky.dnevnik.ui.components.formatBookDate
import ru.chitatelsky.dnevnik.ui.components.pickerDateToEpochMillis
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.Locale

class BookDateUtilsTest {
    private val kyiv = ZoneId.of("Europe/Kiev")

    private fun pickerDate(year: Int, month: Int, day: Int): Long =
        LocalDate.of(year, month, day).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

    @Test fun chosenCalendarDateSurvivesPickerRoundTripAndFormatsInActiveLocale() {
        val picked = pickerDate(2026, 12, 24)
        val stored = pickerDateToEpochMillis(picked, kyiv)
        val local = Instant.ofEpochMilli(stored).atZone(kyiv)
        assertEquals(LocalDate.of(2026, 12, 24), local.toLocalDate())
        assertEquals(LocalTime.NOON, local.toLocalTime())
        assertEquals(picked, epochMillisToPickerDate(stored, kyiv))
        assertEquals("24 декабря 2026", formatBookDate(stored, kyiv, Locale.forLanguageTag("ru")))
        assertEquals("24 December 2026", formatBookDate(stored, kyiv, Locale.ENGLISH))
    }

    @Test fun roundTripAlsoKeepsDateOnDaylightSavingTransition() {
        val picked = pickerDate(2026, 3, 29)
        val stored = pickerDateToEpochMillis(picked, kyiv)
        assertEquals(picked, epochMillisToPickerDate(stored, kyiv))
        assertEquals(LocalDate.of(2026, 3, 29), Instant.ofEpochMilli(stored).atZone(kyiv).toLocalDate())
        assertEquals(LocalTime.NOON, Instant.ofEpochMilli(stored).atZone(kyiv).toLocalTime())
    }
}
