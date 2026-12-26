package ru.chitatelsky.dnevnik

import org.junit.Assert.assertEquals
import org.junit.Test
import ru.chitatelsky.dnevnik.data.model.HomeBackground
import ru.chitatelsky.dnevnik.data.model.HomeBackgroundMode
import ru.chitatelsky.dnevnik.data.model.HomeBackgroundSchedule
import java.time.LocalDate

class HomeBackgroundScheduleTest {
    private fun day(year: Int, month: Int, day: Int): LocalDate = LocalDate.of(year, month, day)

    @Test fun newYearWindowStartsSevenDaysBeforeAndEndsAfterChristmas() {
        assertEquals(HomeBackground.EVERYDAY, HomeBackgroundSchedule.autoFor(day(2025, 12, 24)))
        assertEquals(HomeBackground.NEW_YEAR, HomeBackgroundSchedule.autoFor(day(2025, 12, 25)))
        assertEquals(HomeBackground.NEW_YEAR, HomeBackgroundSchedule.autoFor(day(2025, 12, 31)))
        assertEquals(HomeBackground.NEW_YEAR, HomeBackgroundSchedule.autoFor(day(2026, 1, 1)))
        assertEquals(HomeBackground.NEW_YEAR, HomeBackgroundSchedule.autoFor(day(2026, 1, 8)))
        assertEquals(HomeBackground.EVERYDAY, HomeBackgroundSchedule.autoFor(day(2026, 1, 9)))
    }

    @Test fun valentineAndMarchWindowsUseSevenDaysBeforeHoliday() {
        assertEquals(HomeBackground.EVERYDAY, HomeBackgroundSchedule.autoFor(day(2026, 2, 6)))
        assertEquals(HomeBackground.VALENTINE, HomeBackgroundSchedule.autoFor(day(2026, 2, 7)))
        assertEquals(HomeBackground.VALENTINE, HomeBackgroundSchedule.autoFor(day(2026, 2, 14)))
        assertEquals(HomeBackground.EVERYDAY, HomeBackgroundSchedule.autoFor(day(2026, 2, 15)))

        assertEquals(HomeBackground.EVERYDAY, HomeBackgroundSchedule.autoFor(day(2026, 2, 28)))
        assertEquals(HomeBackground.MARCH_8, HomeBackgroundSchedule.autoFor(day(2026, 3, 1)))
        assertEquals(HomeBackground.MARCH_8, HomeBackgroundSchedule.autoFor(day(2026, 3, 8)))
        assertEquals(HomeBackground.EVERYDAY, HomeBackgroundSchedule.autoFor(day(2026, 3, 9)))
    }

    @Test fun septemberAndHalloweenWindowsReturnToEverydayAfterHoliday() {
        assertEquals(HomeBackground.EVERYDAY, HomeBackgroundSchedule.autoFor(day(2026, 8, 24)))
        assertEquals(HomeBackground.SEPT_1, HomeBackgroundSchedule.autoFor(day(2026, 8, 25)))
        assertEquals(HomeBackground.SEPT_1, HomeBackgroundSchedule.autoFor(day(2026, 9, 1)))
        assertEquals(HomeBackground.EVERYDAY, HomeBackgroundSchedule.autoFor(day(2026, 9, 2)))

        assertEquals(HomeBackground.EVERYDAY, HomeBackgroundSchedule.autoFor(day(2026, 10, 23)))
        assertEquals(HomeBackground.HALLOWEEN, HomeBackgroundSchedule.autoFor(day(2026, 10, 24)))
        assertEquals(HomeBackground.HALLOWEEN, HomeBackgroundSchedule.autoFor(day(2026, 10, 31)))
        assertEquals(HomeBackground.EVERYDAY, HomeBackgroundSchedule.autoFor(day(2026, 11, 1)))
    }

    @Test fun orthodoxEasterMatchesKnownDates() {
        assertEquals(LocalDate.of(2024, 5, 5), HomeBackgroundSchedule.orthodoxEaster(2024))
        assertEquals(LocalDate.of(2025, 4, 20), HomeBackgroundSchedule.orthodoxEaster(2025))
        assertEquals(LocalDate.of(2026, 4, 12), HomeBackgroundSchedule.orthodoxEaster(2026))
        assertEquals(LocalDate.of(2027, 5, 2), HomeBackgroundSchedule.orthodoxEaster(2027))
    }

    @Test fun easterWindowStartsSevenDaysBeforeAndEndsOnEasterDay() {
        assertEquals(HomeBackground.EVERYDAY, HomeBackgroundSchedule.autoFor(day(2026, 4, 4)))
        assertEquals(HomeBackground.EASTER, HomeBackgroundSchedule.autoFor(day(2026, 4, 5)))
        assertEquals(HomeBackground.EASTER, HomeBackgroundSchedule.autoFor(day(2026, 4, 12)))
        assertEquals(HomeBackground.EVERYDAY, HomeBackgroundSchedule.autoFor(day(2026, 4, 13)))
    }

    @Test fun fixedChoiceOverridesAutomaticSchedule() {
        val holiday = day(2026, 12, 30)
        assertEquals(HomeBackground.NEW_YEAR, HomeBackgroundSchedule.autoFor(holiday))
        assertEquals(HomeBackground.EVERYDAY, HomeBackgroundSchedule.resolve(holiday, HomeBackgroundMode.FIXED, HomeBackground.EVERYDAY))
        assertEquals(HomeBackground.HALLOWEEN, HomeBackgroundSchedule.resolve(day(2026, 5, 20), HomeBackgroundMode.FIXED, HomeBackground.HALLOWEEN))
        assertEquals(HomeBackground.NEW_YEAR, HomeBackgroundSchedule.resolve(holiday, HomeBackgroundMode.AUTO, HomeBackground.EVERYDAY))
    }
}
