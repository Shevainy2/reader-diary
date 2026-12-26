package ru.chitatelsky.dnevnik

import com.google.gson.Gson
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import ru.chitatelsky.dnevnik.data.backup.BackupEnvelope
import ru.chitatelsky.dnevnik.data.backup.BackupProfile
import java.util.Base64

class BackupProfileDataTest {
    private val gson = Gson()

    @Test fun profileNameAndAvatarAreSerializedInsideBackup() {
        val avatar = byteArrayOf(1, 2, 3, 42, 100)
        val envelope = BackupEnvelope(
            profile = BackupProfile(
                displayName = "Анна",
                avatarFile = "avatar_test.png",
                avatarBase64 = Base64.getEncoder().encodeToString(avatar),
            ),
        )
        val restored = gson.fromJson(gson.toJson(envelope), BackupEnvelope::class.java)
        assertEquals("Анна", restored.profile?.displayName)
        assertEquals("avatar_test.png", restored.profile?.avatarFile)
        assertEquals(avatar.toList(), Base64.getDecoder().decode(restored.profile?.avatarBase64).toList())
    }

    @Test fun oldBackupWithoutProfileStillParses() {
        val json = """{"format":"reader-diary-backup","version":1,"books":[],"authors":[]}"""
        val parsed = gson.fromJson(json, BackupEnvelope::class.java)
        assertEquals(BackupEnvelope.FORMAT, parsed.format)
        assertNull(parsed.profile)
    }
}
