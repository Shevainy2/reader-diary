package ru.chitatelsky.dnevnik.data.repository

import ru.chitatelsky.dnevnik.data.model.ReadingStatus

internal data class ResolvedReadingDates(val startedAt: Long?, val finishedAt: Long?)

/**
 * Resolves reading dates without letting an automatic metadata refresh invent or move them.
 * Default dates are only assigned to a new book or when the status actually enters a new phase.
 */
internal fun resolveReadingDates(
    existingStatus: ReadingStatus?,
    newStatus: ReadingStatus,
    existingStartedAt: Long?,
    existingFinishedAt: Long?,
    draftStartedAt: Long?,
    draftFinishedAt: Long?,
    manualEdit: Boolean,
    now: Long,
): ResolvedReadingDates {
    val wasRead = existingStatus == ReadingStatus.READ
    val manualStartChanged = manualEdit && draftStartedAt != existingStartedAt
    var startedAt = if (manualEdit) draftStartedAt else draftStartedAt ?: existingStartedAt
    var finishedAt = if (manualEdit) draftFinishedAt else draftFinishedAt ?: existingFinishedAt

    if (newStatus == ReadingStatus.READING && wasRead) {
        // A finished book started again: begin a fresh pass unless an explicit new date was chosen.
        startedAt = if (manualStartChanged && draftStartedAt != null) draftStartedAt else now
        finishedAt = null
    }
    if (newStatus == ReadingStatus.READING) {
        if (existingStatus != ReadingStatus.READING && startedAt == null) startedAt = now
        finishedAt = null
    }
    if (newStatus == ReadingStatus.READ) {
        if (existingStatus != ReadingStatus.READ) {
            if (startedAt == null) startedAt = now
            if (finishedAt == null) finishedAt = now
        }
    }
    return ResolvedReadingDates(startedAt, finishedAt)
}
