package ru.chitatelsky.dnevnik

import com.google.gson.JsonParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class UpdateHistoryDataTest {
    private fun versions() = JsonParser.parseString(updatesFile().readText(Charsets.UTF_8))
        .asJsonObject.getAsJsonArray("versions").map { it.asJsonObject }

    private fun updatesFile(): File {
        val candidates = listOf(
            File("src/main/assets/updates.json"),
            File("app/src/main/assets/updates.json"),
        )
        return candidates.firstOrNull { it.isFile }
            ?: error("assets/updates.json not found from ${File(".").absolutePath}")
    }

    @Test fun latestVersionMatchesAppVersionAndHistoryIsOrderedWithoutDuplicates() {
        val versions = versions()
        assertTrue(versions.size >= 2)
        assertEquals("1.13.0", versions.first().get("version").asString)
        assertEquals(BuildConfig.VERSION_NAME, versions.first().get("version").asString)
        assertEquals(versions.size, versions.map { it.get("version").asString }.distinct().size)
        val historyVersions = versions.map { it.get("version").asString }
        assertTrue(historyVersions.contains("1.0.0"))
        assertTrue(historyVersions.contains("1.3.2"))
        assertTrue(historyVersions.contains("1.4.0"))
        assertTrue(historyVersions.contains("1.5.0"))
        assertTrue(historyVersions.contains("1.5.1"))
        assertTrue(historyVersions.contains("1.6.0"))
        assertTrue(historyVersions.contains("1.6.1"))
        assertTrue(historyVersions.contains("1.6.2"))
        assertTrue(historyVersions.contains("1.7.0"))
        assertTrue(historyVersions.contains("1.8.0"))
        assertTrue(historyVersions.contains("1.8.1"))
        assertTrue(historyVersions.contains("1.8.2"))
        assertTrue(historyVersions.contains("1.9.0"))
        assertTrue(historyVersions.contains("1.10.0"))
        assertTrue(historyVersions.contains("1.10.1"))
        assertTrue(historyVersions.contains("1.10.2"))
        assertTrue(historyVersions.contains("1.11.0"))
        assertTrue(historyVersions.contains("1.11.1"))
        assertTrue(historyVersions.contains("1.11.2"))
        assertTrue(historyVersions.contains("1.11.3"))
        assertTrue(historyVersions.contains("1.11.4"))
        assertTrue(historyVersions.contains("1.11.5"))
        assertTrue(historyVersions.contains("1.12.0"))
        assertTrue(historyVersions.contains("1.12.1"))
        assertTrue(historyVersions.contains("1.12.2"))
        assertTrue(historyVersions.contains("1.12.3"))
        assertTrue(historyVersions.contains("1.12.4"))
    }

    @Test fun everyReleaseHasCompleteRussianEnglishAndUkrainianNotes() {
        for (entry in versions()) {
            val version = entry.get("version").asString
            val changes = entry.getAsJsonObject("changes")
            for (language in listOf("ru", "en", "uk")) {
                val notes = changes.getAsJsonArray(language)
                assertNotNull("$version: no $language notes", notes)
                assertTrue("$version: empty $language notes", notes.size() > 0)
                assertTrue("$version: blank $language note", notes.all { it.asString.isNotBlank() })
            }
            val ruCount = changes.getAsJsonArray("ru").size()
            assertEquals("$version: en/ru bullet count differs", ruCount, changes.getAsJsonArray("en").size())
            assertEquals("$version: uk/ru bullet count differs", ruCount, changes.getAsJsonArray("uk").size())
        }
    }
}
