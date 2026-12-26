package ru.chitatelsky.dnevnik

import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import ru.chitatelsky.dnevnik.data.importer.Fb2Parser
import ru.chitatelsky.dnevnik.data.importer.ImportException
import ru.chitatelsky.dnevnik.data.importer.ImportFailure
import java.util.Base64

@RunWith(AndroidJUnit4::class)
class Fb2ParserAndroidTest {
    private val parser = Fb2Parser()
    private val png = byteArrayOf(
        0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 0x00, 0x00, 0x00, 0x0D,
        0x49, 0x48, 0x44, 0x52, 0x00, 0x00, 0x00, 0x01, 0x00, 0x00, 0x00, 0x01, 0x08, 0x06,
        0x00, 0x00, 0x00, 0x1F, 0x15, 0xC4.toByte(), 0x89.toByte(), 0x00, 0x00, 0x00, 0x0A,
        0x49, 0x44, 0x41, 0x54, 0x78, 0x9C.toByte(), 0x63, 0x00, 0x01, 0x00, 0x00, 0x05, 0x00,
        0x01, 0x0D, 0x0A, 0x2D, 0xB4.toByte(), 0x00, 0x00, 0x00, 0x00, 0x49, 0x45, 0x4E, 0x44,
        0xAE.toByte(), 0x42, 0x60, 0x82.toByte(),
    )

    private fun sample() = """
        <?xml version="1.0" encoding="UTF-8"?>
        <FictionBook xmlns:l="http://www.w3.org/1999/xlink"><description><title-info>
        <genre>sf_fantasy</genre><author><first-name>Иван</first-name><last-name>Соколов</last-name></author>
        <title>Тихий берег</title><annotation><p>Описание.</p></annotation><lang>ru</lang>
        <coverpage><image l:href="#cover.png"/></coverpage><sequence name="Северный цикл" number="2"/>
        </title-info><publish-info><year>2022</year><publisher>Гавань</publisher><isbn>978-5-00000-000-1</isbn></publish-info></description>
        <body><section><p>${"Слово ".repeat(20)}</p></section></body>
        <binary id="cover.png" content-type="image/png">${Base64.getEncoder().encodeToString(png)}</binary></FictionBook>
    """.trimIndent()

    @Test fun androidExpatParsesMetadataAndNamespacedCover() {
        val imported = parser.parse(sample().toByteArray(), "device-test.fb2")
        assertEquals("Тихий берег", imported.draft.title)
        assertEquals(listOf("Иван Соколов"), imported.draft.authors)
        assertEquals("Описание.", imported.draft.annotation)
        assertEquals("Северный цикл", imported.draft.seriesName)
        assertEquals(2f, imported.draft.seriesNumber)
        assertNotNull(imported.coverBytes)
        assertTrue(imported.coverBytes!!.contentEquals(png))
        assertEquals(null, imported.draft.totalPages)
    }

    @Test fun androidExpatRejectsDoctype() {
        val xml = "<?xml version=\"1.0\"?><!DOCTYPE FictionBook [<!ENTITY xxe SYSTEM \"file:///etc/passwd\">]><FictionBook/>"
        try {
            parser.parse(xml.toByteArray(), "evil.fb2")
            throw AssertionError("DOCTYPE must be rejected")
        } catch (e: ImportException) {
            assertEquals(ImportFailure.INVALID_XML, e.failure)
        }
    }
}
