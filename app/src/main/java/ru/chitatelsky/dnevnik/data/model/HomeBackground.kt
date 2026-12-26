package ru.chitatelsky.dnevnik.data.model

import java.time.LocalDate
import java.time.Month

enum class HomeBackground {
    EVERYDAY,
    NEW_YEAR,
    VALENTINE,
    MARCH_8,
    EASTER,
    SEPT_1,
    HALLOWEEN,
}

enum class HomeBackgroundMode {
    AUTO,
    FIXED,
}

/**
 * Automatic home-screen background schedule. Holiday backgrounds turn on seven days
 * before the holiday and stay until the end of the holiday date; the next day is everyday.
 */
object HomeBackgroundSchedule {
    const val LEAD_DAYS = 7

    fun resolve(date: LocalDate, mode: HomeBackgroundMode, fixed: HomeBackground): HomeBackground =
        if (mode == HomeBackgroundMode.FIXED) fixed else autoFor(date)

    fun autoFor(date: LocalDate): HomeBackground {
        val year = date.year
        return when {
            isNewYearWindow(date) -> HomeBackground.NEW_YEAR
            inWindow(date, LocalDate.of(year, 2, 14)) -> HomeBackground.VALENTINE
            inWindow(date, LocalDate.of(year, 3, 8)) -> HomeBackground.MARCH_8
            inWindow(date, LocalDate.of(year, 9, 1)) -> HomeBackground.SEPT_1
            inWindow(date, LocalDate.of(year, 10, 31)) -> HomeBackground.HALLOWEEN
            inWindow(date, orthodoxEaster(year)) -> HomeBackground.EASTER
            else -> HomeBackground.EVERYDAY
        }
    }

    /**
     * Orthodox Easter in the Gregorian calendar for modern years (Julian computus + 13 days
     * for 1900–2099, + 14 days from 2100).
     */
    fun orthodoxEaster(year: Int): LocalDate {
        val a = year % 4
        val b = year % 7
        val c = year % 19
        val d = (19 * c + 15) % 30
        val e = (2 * a + 4 * b - d + 34) % 7
        val month = (d + e + 114) / 31
        val day = (d + e + 114) % 31 + 1
        val julian = LocalDate.of(year, month, day)
        return julian.plusDays(if (year >= 2100) 14 else 13)
    }

    private fun inWindow(date: LocalDate, holiday: LocalDate): Boolean {
        val start = holiday.minusDays(LEAD_DAYS.toLong())
        return !date.isBefore(start) && !date.isAfter(holiday)
    }

    private fun isNewYearWindow(date: LocalDate): Boolean =
        (date.month == Month.DECEMBER && date.dayOfMonth >= 25) ||
            (date.month == Month.JANUARY && date.dayOfMonth <= 8)
}
