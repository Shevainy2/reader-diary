package ru.chitatelsky.dnevnik

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.chitatelsky.dnevnik.data.backup.BackupEnvelope

class BackupCompatibilityTest {
    @Test fun backupVersionGateReadsPreviousVersionsAndRejectsNewerCopies() {
        assertEquals(2, BackupEnvelope.BACKUP_VERSION)
        assertTrue(BackupEnvelope.isSupportedVersion(1))
        assertTrue(BackupEnvelope.isSupportedVersion(2))
        assertFalse(BackupEnvelope.isSupportedVersion(3))
        assertFalse(BackupEnvelope.isSupportedVersion(0))
        assertFalse(BackupEnvelope.isSupportedVersion(null))
    }
}
