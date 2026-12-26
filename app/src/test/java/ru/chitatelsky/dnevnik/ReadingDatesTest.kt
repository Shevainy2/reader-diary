package ru.chitatelsky.dnevnik

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import ru.chitatelsky.dnevnik.data.model.ReadingStatus
import ru.chitatelsky.dnevnik.data.repository.resolveReadingDates

class ReadingDatesTest {
    private val now = 1_800_000_000_000L

    @Test fun metadataRefreshOfExistingReadBookKeepsMissingStartEmpty() {
        // Base.xlsx imports have finishedAt but no known startedAt. An internet refresh must not invent today.
        val result = resolveReadingDates(
            existingStatus = ReadingStatus.READ, newStatus = ReadingStatus.READ,
            existingStartedAt = null, existingFinishedAt = 1000L,
            draftStartedAt = null, draftFinishedAt = 1000L, manualEdit = false, now = now,
        )
        assertNull(result.startedAt)
        assertEquals(1000L, result.finishedAt)
    }

    @Test fun metadataRefreshNeverMovesExistingReadingDates() {
        val result = resolveReadingDates(
            existingStatus = ReadingStatus.READ, newStatus = ReadingStatus.READ,
            existingStartedAt = 111L, existingFinishedAt = 222L,
            draftStartedAt = 111L, draftFinishedAt = 222L, manualEdit = false, now = now,
        )
        assertEquals(111L, result.startedAt)
        assertEquals(222L, result.finishedAt)
    }

    @Test fun metadataRefreshOfExistingReadingBookDoesNotInventStartDate() {
        val result = resolveReadingDates(
            existingStatus = ReadingStatus.READING, newStatus = ReadingStatus.READING,
            existingStartedAt = null, existingFinishedAt = null,
            draftStartedAt = null, draftFinishedAt = null, manualEdit = false, now = now,
        )
        assertNull(result.startedAt)
        assertNull(result.finishedAt)
    }

    @Test fun newOrJustFinishedBookGetsDefaultsButExplicitDatesWin() {
        val defaults = resolveReadingDates(
            existingStatus = null, newStatus = ReadingStatus.READ,
            existingStartedAt = null, existingFinishedAt = null,
            draftStartedAt = null, draftFinishedAt = null, manualEdit = true, now = now,
        )
        assertEquals(now, defaults.startedAt)
        assertEquals(now, defaults.finishedAt)

        val explicit = resolveReadingDates(
            existingStatus = ReadingStatus.WANT, newStatus = ReadingStatus.READ,
            existingStartedAt = null, existingFinishedAt = null,
            draftStartedAt = 100L, draftFinishedAt = 200L, manualEdit = true, now = now,
        )
        assertEquals(100L, explicit.startedAt)
        assertEquals(200L, explicit.finishedAt)
    }

    @Test fun switchingBackToReadingStartsNewPassUnlessManualStartWasChosen() {
        val automatic = resolveReadingDates(
            existingStatus = ReadingStatus.READ, newStatus = ReadingStatus.READING,
            existingStartedAt = 100L, existingFinishedAt = 200L,
            draftStartedAt = 100L, draftFinishedAt = 200L, manualEdit = false, now = now,
        )
        assertEquals(now, automatic.startedAt)
        assertNull(automatic.finishedAt)

        val manual = resolveReadingDates(
            existingStatus = ReadingStatus.READ, newStatus = ReadingStatus.READING,
            existingStartedAt = 100L, existingFinishedAt = 200L,
            draftStartedAt = 500L, draftFinishedAt = null, manualEdit = true, now = now,
        )
        assertEquals(500L, manual.startedAt)
        assertNull(manual.finishedAt)
    }

    @Test fun manualEditCanClearDatesWithoutRepositoryReplacingThemOnExistingReadBook() {
        val result = resolveReadingDates(
            existingStatus = ReadingStatus.READ, newStatus = ReadingStatus.READ,
            existingStartedAt = 100L, existingFinishedAt = 200L,
            draftStartedAt = null, draftFinishedAt = null, manualEdit = true, now = now,
        )
        assertNull(result.startedAt)
        assertNull(result.finishedAt)
    }

    @Test fun manualEditOfExistingReadBookUsesChosenDates() {
        val result = resolveReadingDates(
            existingStatus = ReadingStatus.READ, newStatus = ReadingStatus.READ,
            existingStartedAt = 100L, existingFinishedAt = 200L,
            draftStartedAt = 300L, draftFinishedAt = 400L, manualEdit = true, now = now,
        )
        assertEquals(300L, result.startedAt)
        assertEquals(400L, result.finishedAt)
    }
}
