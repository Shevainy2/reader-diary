package ru.chitatelsky.dnevnik

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.chitatelsky.dnevnik.data.importer.Fb2Parser
import ru.chitatelsky.dnevnik.data.importer.ImportException
import ru.chitatelsky.dnevnik.data.importer.ImportFailure
import ru.chitatelsky.dnevnik.data.model.BookFormat
import java.io.ByteArrayOutputStream
import java.nio.charset.Charset
import java.util.Base64
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class Fb2ParserTest {
    private val parser = Fb2Parser()
    private val png = byteArrayOf(
        0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A,
        0x00, 0x00, 0x00, 0x0D, 0x49, 0x48, 0x44, 0x52,
        0x00, 0x00, 0x00, 0x01, 0x00, 0x00, 0x00, 0x01,
        0x08, 0x06, 0x00, 0x00, 0x00, 0x1F, 0x15, 0xC4.toByte(),
        0x89.toByte(), 0x00, 0x00, 0x00, 0x0A, 0x49, 0x44, 0x41,
        0x54, 0x78, 0x9C.toByte(), 0x63, 0x00, 0x01, 0x00, 0x00, 0x05, 0x00, 0x01,
        0x0D, 0x0A, 0x2D, 0xB4.toByte(), 0x00, 0x00, 0x00, 0x00, 0x49, 0x45, 0x4E, 0x44,
        0xAE.toByte(), 0x42, 0x60, 0x82.toByte(),
    )

    private fun fb2(
        title: String = "Тихий берег",
        encoding: String = "UTF-8",
        withCover: Boolean = true,
        withDoctype: Boolean = false,
    ): ByteArray {
        val cover = if (withCover) "<coverpage><image l:href=\"#cover.jpg\"/></coverpage>" else ""
        val binary = if (withCover) "<binary id=\"cover.jpg\" content-type=\"image/png\">${Base64.getEncoder().encodeToString(png)}</binary>" else ""
        val doctype = if (withDoctype) "<!DOCTYPE FictionBook [<!ENTITY xxe SYSTEM \"file:///etc/passwd\">]>" else ""
        val xml = """
            <?xml version="1.0" encoding="$encoding"?>
            $doctype
            <FictionBook xmlns:l="http://www.w3.org/1999/xlink">
              <description>
                <title-info>
                  <genre>sf_fantasy</genre><genre>adventure</genre>
                  <author><first-name>Иван</first-name><middle-name>Петрович</middle-name><last-name>Соколов</last-name></author>
                  <author><nickname>Летописец</nickname></author>
                  <title>$title</title>
                  $cover
                  <annotation><p>Первая строка.</p><p>Вторая строка.</p></annotation>
                  <keywords>лес, тайна</keywords>
                  <date>2021</date>
                  <lang>ru</lang><src-lang>en</src-lang>
                  <translator><first-name>Анна</first-name><last-name>Волкова</last-name></translator>
                  <sequence name="Северный цикл" number="2"/>
                </title-info>
                <publish-info><publisher>Тихая гавань</publisher><year>2022</year><isbn>978-5-00000-777-7</isbn><city>Мурманск</city></publish-info>
                <document-info><id>abc-123</id><version>2.0</version><date value="2022-03-04">2022-03-04</date><program-used>Fixture</program-used></document-info>
              </description>
              <body><section><title><p>Глава</p></title><p>${"Слово ".repeat(30)}</p></section></body>
              $binary
            </FictionBook>
        """.trimIndent()
        return xml.toByteArray(Charset.forName(encoding))
    }

    @Test fun parsesAllAvailableFb2Metadata() {
        val parsed = parser.parse(fb2(), "book.fb2")
        val d = parsed.draft
        assertEquals("Тихий берег", d.title)
        assertEquals(listOf("Иван Петрович Соколов", "Летописец"), d.authors)
        assertEquals("Первая строка.\n\nВторая строка.", d.annotation)
        assertEquals(setOf("Фэнтези", "Приключения"), d.genres.toSet())
        assertEquals("лес, тайна", d.keywords)
        assertEquals("Северный цикл", d.seriesName)
        assertEquals(2f, d.seriesNumber)
        assertEquals("ru", d.language)
        assertEquals("en", d.originalLanguage)
        assertEquals("Анна Волкова", d.translators)
        assertEquals(2022, d.publicationYear)
        assertEquals("Тихая гавань", d.publisher)
        assertEquals("9785000007777", d.isbn)
        assertNotNull(parsed.coverBytes)
        assertTrue(parsed.coverBytes!!.contentEquals(png))
        assertTrue((d.textCharacters ?: 0) > 100)
        assertNull("FB2 must not invent a page count", d.totalPages)
        assertNull(d.currentPage)
        assertEquals(BookFormat.FB2, d.format)
        assertTrue(parsed.notes.any { it.contains("abc-123") })
        assertTrue(parsed.notes.any { it.contains("Мурманск") })
    }

    @Test fun decodesWindows1251() {
        val parsed = parser.parse(fb2(encoding = "windows-1251"), "book.fb2")
        assertEquals("Тихий берег", parsed.draft.title)
        assertEquals("Иван Петрович Соколов", parsed.draft.authors.first())
    }

    @Test fun parsesFb2InsideZip() {
        val bytes = zipOf("readme.txt" to "hi".toByteArray(), "text/book.fb2" to fb2())
        val parsed = parser.parse(bytes, "book.fb2.zip")
        assertEquals("Тихий берег", parsed.draft.title)
        assertEquals(BookFormat.FB2_ZIP, parsed.draft.format)
        assertNotNull(parsed.coverBytes)
    }

    @Test fun acceptsZipWithOpaqueExtension() {
        val parsed = parser.parse(zipOf("book.fb2" to fb2(withCover = false)), "download.bin")
        assertEquals(BookFormat.FB2_ZIP, parsed.draft.format)
        assertNull(parsed.coverBytes)
    }

    @Test fun leavesMissingMetadataEmptyAndUsesNoCover() {
        val xml = "<?xml version=\"1.0\" encoding=\"UTF-8\"?><FictionBook><description><title-info><title>Только название</title></title-info></description><body><section><p>Текст</p></section></body></FictionBook>"
        val parsed = parser.parse(xml.toByteArray(), "minimal.fb2")
        assertEquals("Только название", parsed.draft.title)
        assertTrue(parsed.draft.authors.isEmpty())
        assertNull(parsed.draft.annotation)
        assertNull(parsed.draft.publisher)
        assertNull(parsed.draft.isbn)
        assertNull(parsed.coverBytes)
        assertNull(parsed.draft.seriesName)
    }

    @Test fun parsesFb2Version21BookTitleAndAuthorTodayGenres() {
        val xml = """
            <?xml version="1.0" encoding="utf-8"?>
            <FictionBook xmlns="http://www.gribuser.ru/xml/fictionbook/2.0" xmlns:l="http://www.w3.org/1999/xlink">
              <description><title-info>
                <book-title>Орден Архитекторов. Книга XI</book-title>
                <author><first-name>Юрий</first-name><last-name>Винокуров</last-name></author>
                <author><first-name>Олег</first-name><last-name>Сапфир</last-name></author>
                <annotation><p>Первый абзац.</p><p>Второй абзац.</p></annotation>
                <coverpage><image l:href="#cover.jpg"/></coverpage>
                <lang>ru</lang>
                <sequence name="Орден Архитекторов" number="11"/>
                <genre>fantasy_action</genre><genre>popadancy</genre><genre>fantasy_action</genre>
                <date value="2025-05-22 23:02">2025-05-22 23:02</date>
              </title-info></description>
              <body><title><p>Орден Архитекторов</p></title><section><p>${"Текст ".repeat(20)}</p></section></body>
              <binary id="cover.jpg" content-type="image/png">${Base64.getEncoder().encodeToString(png)}</binary>
            </FictionBook>
        """.trimIndent()
        val parsed = parser.parse(xml.toByteArray(), "11_orden_arxitektorov_kniga_xi.fb2")
        assertEquals("Орден Архитекторов. Книга XI", parsed.draft.title)
        assertEquals(listOf("Юрий Винокуров", "Олег Сапфир"), parsed.draft.authors)
        assertEquals("Первый абзац.\n\nВторой абзац.", parsed.draft.annotation)
        assertEquals("Орден Архитекторов", parsed.draft.seriesName)
        assertEquals(11f, parsed.draft.seriesNumber)
        assertEquals(listOf("Боевое фэнтези", "Попаданцы"), parsed.draft.genres)
        assertEquals(2025, parsed.draft.publicationYear)
        assertNotNull(parsed.coverBytes)
        assertTrue(parsed.coverBytes!!.contentEquals(png))
    }

    @Test fun rejectsDoctypeAndExternalEntities() {
        assertFailure(ImportFailure.INVALID_XML) { parser.parse(fb2(withDoctype = true), "bad.fb2") }
    }

    @Test fun rejectsBrokenXml() {
        assertFailure(ImportFailure.INVALID_XML) { parser.parse("<FictionBook><description>".toByteArray(), "bad.fb2") }
    }

    @Test fun rejectsMissingTitle() {
        val xml = "<FictionBook><description><title-info><author><last-name>Автор</last-name></author></title-info></description></FictionBook>"
        assertFailure(ImportFailure.INVALID_FB2) { parser.parse(xml.toByteArray(), "bad.fb2") }
    }

    @Test fun rejectsEmptyFile() {
        assertFailure(ImportFailure.EMPTY_FILE) { parser.parse(ByteArray(0), "empty.fb2") }
    }

    @Test fun reportsZipWithoutFb2() {
        assertFailure(ImportFailure.ARCHIVE_NO_FB2) { parser.parse(zipOf("book.txt" to "text".toByteArray()), "book.zip") }
    }

    @Test fun reportsCorruptZip() {
        assertFailure(ImportFailure.ARCHIVE_CORRUPTED) { parser.parse(byteArrayOf(0x50, 0x4B, 0x03, 0x04, 0x11, 0x22), "broken.zip") }
    }

    @Test fun rejectsZipSlip() {
        assertFailure(ImportFailure.ARCHIVE_UNSAFE) { parser.parse(zipOf("../evil.fb2" to fb2()), "evil.zip") }
    }

    private fun assertFailure(expected: ImportFailure, block: () -> Unit) {
        try {
            block()
            throw AssertionError("Expected ImportException($expected)")
        } catch (e: ImportException) {
            assertEquals(expected, e.failure)
        }
    }

    private fun zipOf(vararg entries: Pair<String, ByteArray>): ByteArray {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zip ->
            entries.forEach { (name, data) ->
                zip.putNextEntry(ZipEntry(name))
                zip.write(data)
                zip.closeEntry()
            }
        }
        return out.toByteArray()
    }
}
