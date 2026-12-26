package ru.chitatelsky.dnevnik

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.chitatelsky.dnevnik.data.update.AppUpdateManifestParser

class AppUpdateTest {
    private val sha = "a".repeat(64)
    private fun manifest(
        versionCode: Int = 31,
        versionName: String = "1.12.1",
        apkUrl: String = "https://github.com/Shevainy2/reader-diary/releases/download/v1.12.1/ReaderDiary-1.12.1.apk",
        required: Boolean = false,
        minSupportedVersionCode: Int? = 29,
        shaValue: String = sha,
    ): String = """
        {
          "versionCode": $versionCode,
          "versionName": "$versionName",
          "apkUrl": "$apkUrl",
          "sha256": "$shaValue",
          "sizeBytes": 30100000,
          "required": $required,
          "minSupportedVersionCode": ${minSupportedVersionCode ?: "null"},
          "notes": {"ru": "Что нового", "en": "What's new"}
        }
    """.trimIndent()

    @Test fun newerManifestIsOfferedWithLocalizedNotes() {
        val info = AppUpdateManifestParser.parse(manifest(), currentVersionCode = 30)!!
        assertEquals(31, info.versionCode)
        assertEquals("1.12.1", info.versionName)
        assertEquals(sha, info.sha256)
        assertEquals(30100000L, info.sizeBytes)
        assertFalse(info.required)
        assertEquals("Что нового", info.notes["ru"])
        assertEquals("What's new", info.notes["en"])
    }

    @Test fun sameOrOlderVersionIsNotAnUpdate() {
        assertNull(AppUpdateManifestParser.parse(manifest(versionCode = 30), currentVersionCode = 30))
        assertNull(AppUpdateManifestParser.parse(manifest(versionCode = 29), currentVersionCode = 30))
    }

    @Test fun mandatoryFlagAndMinimumVersionForceAnUpdate() {
        assertTrue(AppUpdateManifestParser.parse(manifest(required = true), currentVersionCode = 30)!!.required)
        assertTrue(AppUpdateManifestParser.parse(manifest(minSupportedVersionCode = 31), currentVersionCode = 30)!!.required)
        assertFalse(AppUpdateManifestParser.parse(manifest(minSupportedVersionCode = 29), currentVersionCode = 30)!!.required)
    }

    @Test fun malformedInsecureOrChecksumlessManifestIsRejected() {
        assertNull(AppUpdateManifestParser.parse("{broken", currentVersionCode = 30))
        assertNull(AppUpdateManifestParser.parse(manifest(apkUrl = "http://example.org/app.apk"), 30))
        assertNull(AppUpdateManifestParser.parse(manifest(shaValue = "abc"), 30))
        assertNull(AppUpdateManifestParser.parse("""{"versionCode": 31, "sha256": "$sha"}""", 30))
    }
}
