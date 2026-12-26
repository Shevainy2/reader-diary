package ru.chitatelsky.dnevnik.data.importer

import org.w3c.dom.Element
import org.w3c.dom.Node
import org.xml.sax.InputSource
import ru.chitatelsky.dnevnik.data.model.BookDraft
import ru.chitatelsky.dnevnik.data.model.BookFormat
import ru.chitatelsky.dnevnik.data.model.ImportedBook
import ru.chitatelsky.dnevnik.data.model.SourceType
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.StringReader
import java.nio.charset.Charset
import java.util.Base64
import java.util.Locale
import java.util.zip.ZipException
import java.util.zip.ZipInputStream
import javax.inject.Inject
import javax.inject.Singleton
import javax.xml.XMLConstants
import javax.xml.parsers.DocumentBuilderFactory

enum class ImportFailure {
    EMPTY_FILE,
    FILE_TOO_LARGE,
    ARCHIVE_CORRUPTED,
    ARCHIVE_UNSAFE,
    ARCHIVE_NO_FB2,
    UNSUPPORTED_ENCODING,
    INVALID_XML,
    INVALID_FB2,
    UNSUPPORTED_FORMAT,
    READ_ERROR,
}

class ImportException(val failure: ImportFailure, cause: Throwable? = null) : Exception(failure.name, cause)

/**
 * Strict, offline FB2 parser. It never fetches external DTDs/entities and parses XML in memory.
 */
@Singleton
class Fb2Parser @Inject constructor() {

    fun parse(raw: ByteArray, fileName: String = "book.fb2"): ImportedBook {
        if (raw.isEmpty()) throw ImportException(ImportFailure.EMPTY_FILE)
        if (raw.size > MAX_INPUT_BYTES) throw ImportException(ImportFailure.FILE_TOO_LARGE)

        val isZip = fileName.lowercase(Locale.ROOT).endsWith(".zip") || looksLikeZip(raw)
        val xmlBytes = if (isZip) extractFb2FromZip(raw) else raw
        if (xmlBytes.isEmpty()) throw ImportException(ImportFailure.EMPTY_FILE)
        if (xmlBytes.size > MAX_XML_BYTES) throw ImportException(ImportFailure.FILE_TOO_LARGE)
        val xml = decodeXml(xmlBytes)
        val document = parseSecurely(xml)
        val root = document.documentElement
            ?: throw ImportException(ImportFailure.INVALID_FB2)
        if (root.localTag() != "fictionbook") throw ImportException(ImportFailure.INVALID_FB2)

        val description = root.child("description")
        val titleInfo = description?.child("title-info")
        val publishInfo = description?.child("publish-info")
        val documentInfo = description?.child("document-info")
        if (titleInfo == null) throw ImportException(ImportFailure.INVALID_FB2)

        // FB2 2.1/2.2 (and some 2.0 producers) use <book-title> inside title-info.
        val title = titleInfo.childText("title").cleanText().ifBlank { titleInfo.childText("book-title").cleanText() }
        if (title.isBlank()) throw ImportException(ImportFailure.INVALID_FB2)
        val annotation = titleInfo.child("annotation")?.readableText()?.trim()?.takeIf { it.isNotBlank() }
        val authors = titleInfo.children("author").mapNotNull { author ->
            val parts = listOf("first-name", "middle-name", "last-name").mapNotNull { tag ->
                author.childText(tag).cleanText().takeIf { it.isNotBlank() }
            }
            val name = parts.joinToString(" ").trim().ifBlank { author.childText("nickname").cleanText() }
            name.ifBlank { null }
        }.distinct()

        val sequences = titleInfo.children("sequence")
        val sequenceEl = sequences.firstOrNull { it.attr("name").isNotBlank() }
        val seriesName = sequenceEl?.attr("name")?.cleanText()?.takeIf { it.isNotBlank() }
        val seriesNumber = sequenceEl?.attr("number")?.trim()?.replace(',', '.')?.toFloatOrNull()?.takeIf { it >= 0f }
        val genres = titleInfo.children("genre").mapNotNull { it.textValue().cleanText().takeIf(String::isNotBlank) }
            .map { FB2_GENRES[it.lowercase(Locale.ROOT)] ?: it }
            .distinct()
        val keywords = titleInfo.childText("keywords").cleanText().takeIf { it.isNotBlank() }
        val language = titleInfo.childText("lang").cleanText().takeIf { it.isNotBlank() }
        val originalLanguage = titleInfo.childText("src-lang").cleanText().takeIf { it.isNotBlank() }
        val translators = titleInfo.children("translator").mapNotNull { translator ->
            val full = listOf("first-name", "middle-name", "last-name").mapNotNull { tag ->
                translator.childText(tag).cleanText().takeIf { it.isNotBlank() }
            }.joinToString(" ").trim()
            full.ifBlank { translator.childText("nickname").cleanText() }.ifBlank { null }
        }.distinct().joinToString(", ").takeIf { it.isNotBlank() }
        val year = publishInfo?.childText("year").orEmpty().cleanText().filter(Char::isDigit).take(4).toIntOrNull()
            ?: titleInfo.childText("date").cleanText().filter(Char::isDigit).take(4).toIntOrNull()
        val publisher = publishInfo?.childText("publisher").orEmpty().cleanText().takeIf { it.isNotBlank() }
        val isbn = publishInfo?.childText("isbn").orEmpty().cleanText().replace(Regex("[\\s-]"), "").takeIf { it.isNotBlank() }
        val publicationStatus: String? = null

        val warnings = mutableListOf<String>()
        val coverBytes = extractCover(root, titleInfo, warnings)
        if (coverBytes == null && titleInfo.child("coverpage") != null) {
            warnings += "Обложка в файле повреждена или не найдена. Её можно добавить вручную."
        }

        val textCharacters = root.children("body").sumOf { it.textValue().trim().length.toLong() }
            .takeIf { it > 0 }
        val documentDetails = documentInfo?.let { readDocumentDetails(it) }.orEmpty()
        val notes = buildList {
            if (documentDetails.isNotEmpty()) addAll(documentDetails)
            val city = publishInfo?.childText("city").orEmpty().cleanText()
            if (!city.isNullOrBlank()) add("Город издания: $city")
            if (authors.isEmpty()) add("Автор в метаданных не указан — можно добавить вручную.")
        }

        val format = if (isZip) BookFormat.FB2_ZIP else BookFormat.FB2
        val draft = BookDraft(
            title = title,
            annotation = annotation,
            authors = authors,
            seriesName = seriesName,
            seriesNumber = seriesNumber,
            genres = genres,
            keywords = keywords,
            publicationYear = year,
            publisher = publisher,
            isbn = isbn,
            language = language,
            originalLanguage = originalLanguage,
            translators = translators,
            format = format,
            publicationStatus = publicationStatus,
            textCharacters = textCharacters,
            sourceType = if (isZip) SourceType.FB2 else SourceType.FB2,
            sourceTitle = fileName.take(180),
        )
        return ImportedBook(
            draft = draft,
            sourceName = "FB2 • ${fileName.take(80)}",
            notes = notes,
            coverBytes = coverBytes,
            warnings = warnings,
        )
    }

    private fun extractFb2FromZip(raw: ByteArray): ByteArray {
        if (raw.size > MAX_ZIP_BYTES) throw ImportException(ImportFailure.FILE_TOO_LARGE)
        return try {
            ZipInputStream(ByteArrayInputStream(raw)).use { zip ->
                var entries = 0
                var fallback: Pair<String, ByteArray>? = null
                while (true) {
                    val entry = zip.nextEntry ?: break
                    entries++
                    if (entries > MAX_ZIP_ENTRIES) throw ImportException(ImportFailure.ARCHIVE_UNSAFE)
                    val name = entry.name.replace('\\', '/')
                    if (name.startsWith("/") || name.split('/').any { it == ".." }) {
                        throw ImportException(ImportFailure.ARCHIVE_UNSAFE)
                    }
                    if (entry.isDirectory) continue
                    val lower = name.lowercase(Locale.ROOT)
                    if (lower.endsWith(".fb2")) {
                        val bytes = zip.readEntryLimited(MAX_XML_BYTES)
                            ?: throw ImportException(ImportFailure.FILE_TOO_LARGE)
                        // Prefer the first FB2 entry. Keep scanning only to validate the archive header.
                        return@use bytes
                    }
                    if (lower.endsWith(".epub")) {
                        fallback = name to ByteArray(0)
                    }
                }
                if (entries == 0) throw ImportException(ImportFailure.ARCHIVE_CORRUPTED)
                if (fallback != null) throw ImportException(ImportFailure.UNSUPPORTED_FORMAT)
                throw ImportException(ImportFailure.ARCHIVE_NO_FB2)
            }
        } catch (e: ImportException) {
            throw e
        } catch (e: ZipException) {
            throw ImportException(ImportFailure.ARCHIVE_CORRUPTED, e)
        } catch (e: java.io.IOException) {
            throw ImportException(ImportFailure.ARCHIVE_CORRUPTED, e)
        }
    }

    private fun ZipInputStream.readEntryLimited(maxBytes: Int): ByteArray? {
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(32 * 1024)
        var total = 0L
        while (true) {
            val read = read(buffer)
            if (read == -1) break
            total += read
            if (total > maxBytes) return null
            out.write(buffer, 0, read)
        }
        return out.toByteArray()
    }

    private fun decodeXml(bytes: ByteArray): String {
        val charset = detectCharset(bytes)
        val text = try {
            String(bytes, charset)
        } catch (e: Exception) {
            throw ImportException(ImportFailure.UNSUPPORTED_ENCODING, e)
        }
        return text.removePrefix("\uFEFF")
    }

    private fun detectCharset(bytes: ByteArray): Charset {
        if (bytes.size >= 3 && bytes[0] == 0xEF.toByte() && bytes[1] == 0xBB.toByte() && bytes[2] == 0xBF.toByte()) {
            return Charsets.UTF_8
        }
        if (bytes.size >= 2 && bytes[0] == 0xFF.toByte() && bytes[1] == 0xFE.toByte()) return Charsets.UTF_16LE
        if (bytes.size >= 2 && bytes[0] == 0xFE.toByte() && bytes[1] == 0xFF.toByte()) return Charsets.UTF_16BE
        val ascii = String(bytes, 0, minOf(bytes.size, 8192), Charsets.ISO_8859_1)
        val match = Regex("<\\?xml[^>]*encoding\\s*=\\s*[\"']([A-Za-z0-9._-]+)[\"']", RegexOption.IGNORE_CASE)
            .find(ascii)
        val declared = match?.groupValues?.getOrNull(1)
        if (declared != null) {
            return try {
                val normalized = when (declared.lowercase(Locale.ROOT)) {
                    "windows-1251", "cp1251" -> "windows-1251"
                    "koi8-r", "koi8r" -> "KOI8-R"
                    "utf-8", "utf8" -> "UTF-8"
                    "utf-16", "utf-16le" -> "UTF-16LE"
                    "utf-16be" -> "UTF-16BE"
                    "iso-8859-1", "latin1" -> "ISO-8859-1"
                    else -> declared
                }
                Charset.forName(normalized)
            } catch (e: Exception) {
                throw ImportException(ImportFailure.UNSUPPORTED_ENCODING, e)
            }
        }
        return Charsets.UTF_8
    }

    private fun parseSecurely(xml: String): org.w3c.dom.Document {
        if (Regex("<\\s*!DOCTYPE", RegexOption.IGNORE_CASE).containsMatchIn(xml.take(65536))) {
            throw ImportException(ImportFailure.INVALID_XML)
        }
        val factory = DocumentBuilderFactory.newInstance()
        factory.isNamespaceAware = false
        factory.isValidating = false
        // Android's built-in Expat-backed factory rejects some JAXP profile switches.
        runCatching { factory.isXIncludeAware = false }
        runCatching { factory.isExpandEntityReferences = false }
        // Every hardening flag is applied individually: Android vendors differ in supported features.
        listOf(
            XMLConstants.FEATURE_SECURE_PROCESSING to true,
            "http://apache.org/xml/features/disallow-doctype-decl" to true,
            "http://xml.org/sax/features/external-general-entities" to false,
            "http://xml.org/sax/features/external-parameter-entities" to false,
            "http://apache.org/xml/features/nonvalidating/load-external-dtd" to false,
        ).forEach { (name, value) ->
            runCatching { factory.setFeature(name, value) }
        }
        runCatching { factory.setAttribute("http://javax.xml.XMLConstants/property/accessExternalDTD", "") }
        runCatching { factory.setAttribute("http://javax.xml.XMLConstants/property/accessExternalSchema", "") }
        return try {
            val builder = factory.newDocumentBuilder()
            builder.setEntityResolver { _, _ -> InputSource(StringReader("")) }
            builder.setErrorHandler(null)
            builder.parse(InputSource(StringReader(xml)))
        } catch (e: ImportException) {
            throw e
        } catch (e: Exception) {
            throw ImportException(ImportFailure.INVALID_XML, e)
        }
    }

    private fun extractCover(root: Element, titleInfo: Element, warnings: MutableList<String>): ByteArray? {
        val image = titleInfo.child("coverpage")?.children("image")?.firstOrNull() ?: return null
        var href = image.getAttribute("href").orEmpty()
        if (href.isBlank()) {
            // Namespace-unaware DOM builds keep xlink:href in the qualified attribute name.
            val attributes = image.attributes
            for (index in 0 until attributes.length) {
                val attribute = attributes.item(index)
                val name = attribute.nodeName
                if (name == "href" || name.endsWith(":href", ignoreCase = true)) {
                    href = attribute.nodeValue.orEmpty()
                    break
                }
            }
        }
        if (href.isBlank()) {
            href = image.getAttributeNS("http://www.w3.org/1999/xlink", "href").orEmpty()
        }
        if (href.isBlank()) return null
        val id = href.removePrefix("#").trim()
        if (id.isBlank()) return null
        val binary = root.children("binary").firstOrNull { it.attr("id") == id } ?: return null
        val base64 = binary.textValue().filterNot(Char::isWhitespace)
        if (base64.isBlank()) return null
        if (base64.length > MAX_COVER_B64_CHARS) {
            warnings += "Встроенная обложка слишком большая и была пропущена."
            return null
        }
        val bytes = runCatching { Base64.getMimeDecoder().decode(base64) }.getOrNull() ?: return null
        if (bytes.isEmpty() || bytes.size > MAX_COVER_BYTES) {
            warnings += "Встроенная обложка слишком большая и была пропущена."
            return null
        }
        if (detectImageExtension(bytes) == null) {
            warnings += "Встроенная обложка имеет неизвестный формат и была пропущена."
            return null
        }
        return bytes
    }

    private fun readDocumentDetails(info: Element): List<String> = buildList {
        info.childText("id").cleanText().takeIf { it.isNotBlank() }?.let { add("ID документа: $it") }
        info.childText("version").cleanText().takeIf { it.isNotBlank() }?.let { add("Версия FB2: $it") }
        info.childText("date").cleanText().takeIf { it.isNotBlank() }?.let { add("Дата документа: $it") }
        info.childText("program-used").cleanText().takeIf { it.isNotBlank() }?.let { add("Программа: $it") }
        info.childText("src-ocr").cleanText().takeIf { it.isNotBlank() }?.let { add("OCR: $it") }
        info.child("history")?.readableText()?.cleanText()?.take(600)?.takeIf { it.isNotBlank() }?.let { add("История: $it") }
        info.child("custom-info")?.readableText()?.cleanText()?.take(400)?.takeIf { it.isNotBlank() }?.let { add("Дополнительно: $it") }
    }

    private fun readElementText(element: Element, depth: Int = 0): String {
        if (depth > 64) return ""
        val builder = StringBuilder()
        var child = element.firstChild
        while (child != null) {
            when (child.nodeType) {
                Node.TEXT_NODE, Node.CDATA_SECTION_NODE -> builder.append(child.nodeValue.orEmpty())
                Node.ELEMENT_NODE -> {
                    val el = child as Element
                    when (el.localTag()) {
                        "br" -> builder.append('\n')
                        "p", "div", "v", "subtitle", "title", "cite", "epigraph", "poem", "stanza", "text-author" -> {
                            builder.append(readElementText(el, depth + 1)).append("\n\n")
                        }
                        "image" -> Unit
                        else -> builder.append(readElementText(el, depth + 1))
                    }
                }
            }
            child = child.nextSibling
        }
        return builder.toString()
    }

    private fun Element.readableText(): String =
        readElementText(this).replace('\u00A0', ' ').lines().joinToString("\n") { it.trim() }
            .replace(Regex("\\n{3,}"), "\n\n").trim()

    private fun String.cleanText(): String =
        replace('\u00A0', ' ').replace(Regex("\\s+"), " ").trim()

    private fun Node.localTag(): String = nodeName.substringAfterLast(':').lowercase(Locale.ROOT)

    private fun Node.textValue(): String = textContent.orEmpty()

    private fun Element.child(name: String): Element? {
        var node = firstChild
        while (node != null) {
            if (node.nodeType == Node.ELEMENT_NODE && node.localTag() == name) return node as Element
            node = node.nextSibling
        }
        return null
    }

    private fun Element.children(name: String): List<Element> {
        val result = ArrayList<Element>()
        var node = firstChild
        while (node != null) {
            if (node.nodeType == Node.ELEMENT_NODE && node.localTag() == name) result += node as Element
            node = node.nextSibling
        }
        return result
    }

    private fun Element.childText(name: String): String = child(name)?.readableTextSimple().orEmpty()

    private fun Element.readableTextSimple(): String = textContent.orEmpty().replace('\u00A0', ' ').replace(Regex("\\s+"), " ").trim()

    private fun Element.attr(name: String): String = getAttribute(name).orEmpty()

    private fun looksLikeZip(bytes: ByteArray): Boolean =
        bytes.size > 4 && bytes[0] == 0x50.toByte() && bytes[1] == 0x4B.toByte()

    private fun detectImageExtension(bytes: ByteArray): String? {
        fun startsWith(vararg prefix: Int): Boolean =
            bytes.size >= prefix.size && prefix.indices.all { (bytes[it].toInt() and 0xFF) == prefix[it] }
        return when {
            startsWith(0xFF, 0xD8, 0xFF) -> "jpg"
            startsWith(0x89, 0x50, 0x4E, 0x47) -> "png"
            startsWith(0x47, 0x49, 0x46, 0x38) -> "gif"
            bytes.size > 12 && startsWith(0x52, 0x49, 0x46, 0x46) &&
                bytes[8].toInt() == 0x57 && bytes[9].toInt() == 0x45 && bytes[10].toInt() == 0x42 && bytes[11].toInt() == 0x50 -> "webp"
            else -> null
        }
    }

    companion object {
        const val MAX_INPUT_BYTES = 40 * 1024 * 1024
        const val MAX_ZIP_BYTES = 40 * 1024 * 1024
        const val MAX_XML_BYTES = 32 * 1024 * 1024
        const val MAX_ZIP_ENTRIES = 250
        const val MAX_COVER_BYTES = 8 * 1024 * 1024
        const val MAX_COVER_B64_CHARS = 12 * 1024 * 1024

        val FB2_GENRES = mapOf(
            "sf" to "Фантастика", "sf_history" to "Историческая фантастика", "sf_action" to "Боевая фантастика",
            "sf_epic" to "Эпическая фантастика", "sf_heroic" to "Героическая фантастика",
            "sf_detective" to "Фантастический детектив", "sf_cyberpunk" to "Киберпанк",
            "sf_space" to "Космическая фантастика", "sf_social" to "Социальная фантастика",
            "sf_horror" to "Хоррор", "sf_fantasy" to "Фэнтези", "detective" to "Детектив",
            "det_classic" to "Классический детектив", "det_police" to "Полицейский детектив",
            "det_action" to "Боевик", "det_irony" to "Иронический детектив",
            "det_history" to "Исторический детектив", "det_espionage" to "Шпионский детектив",
            "prose" to "Проза", "prose_classic" to "Классическая проза",
            "prose_contemporary" to "Современная проза", "prose_history" to "Историческая проза",
            "prose_adventure" to "Приключенческая проза", "prose_military" to "Военная проза",
            "prose_rus_classic" to "Русская классика", "prose_su_classics" to "Советская классика",
            "love" to "Любовный роман", "love_contemporary" to "Современный любовный роман",
            "love_history" to "Исторический любовный роман", "love_detective" to "Любовный детектив",
            "humor" to "Юмор", "humor_prose" to "Юмористическая проза", "humor_verse" to "Юмористические стихи",
            "adventure" to "Приключения", "adventure_history" to "Исторические приключения",
            "adventure_sea" to "Морские приключения", "adventure_military" to "Военные приключения",
            "adventure_foreign" to "Зарубежные приключения", "adventure_rus" to "Русские приключения",
            "children" to "Детская литература", "child_prose" to "Детская проза",
            "child_det" to "Детский детектив", "child_fantasy" to "Детское фэнтези",
            "child_tale" to "Сказки", "child_verse" to "Детские стихи", "child_adv" to "Детские приключения",
            "science" to "Научная литература", "science_history" to "История", "science_philosophy" to "Философия",
            "science_psychology" to "Психология", "science_religion" to "Религия",
            "science_tech" to "Техническая литература", "science_medicine" to "Медицина",
            "nonf_biography" to "Биографии и мемуары", "nonf_publicism" to "Публицистика",
            "nonf_criticism" to "Литературоведение", "nonf_art" to "Искусство",
            "nonf_business" to "Деловая литература", "nonf_selfhelp" to "Саморазвитие",
            "nonf_travel" to "Путешествия", "nonf_cooking" to "Кулинария",
            "poetry" to "Поэзия", "poetry_rus" to "Русская поэзия", "poetry_foreign" to "Зарубежная поэзия",
            "fantasy" to "Фэнтези", "fantasy_fight" to "Боевое фэнтези", "fantasy_rus" to "Русское фэнтези",
            "fantasy_foreign" to "Зарубежное фэнтези", "fantasy_heroic" to "Героическое фэнтези",
            "fantasy_dark" to "Тёмное фэнтези", "thriller" to "Триллер", "horror" to "Ужасы",
            "drama" to "Драматургия", "religion" to "Религия", "reference" to "Справочная литература",
            "study" to "Учебная литература", "home" to "Домоводство", "sport" to "Спорт",
            // FB2 2.1+ / Author.Today genre codes.
            "fantasy_action" to "Боевое фэнтези", "fantasy_romantic" to "Романтическое фэнтези",
            "fantasy_epic" to "Эпическое фэнтези", "fantasy_urban" to "Городское фэнтези",
            "popadancy" to "Попаданцы", "popadancy_v_magic" to "Попаданцы в магические миры",
            "popadancy_v_magic_worlds" to "Попаданцы в магические миры", "popadancy_v_kosmos" to "Попаданцы в космос",
            "popadancy_vo_vremeni" to "Попаданцы во времени", "popadancy_in_time" to "Попаданцы во времени",
            "alternative_history" to "Альтернативная история", "love_sf" to "Романтическая фантастика",
            "love_fantasy" to "Романтическое фэнтези", "love_modern" to "Современный любовный роман",
            "nonfiction" to "Документальная проза", "nonfiction_history" to "История",
            "nonfiction_philosophy" to "Философия", "nonfiction_psychology" to "Психология",
            "child_sf" to "Детская фантастика", "child_detective" to "Детский детектив",
            "thriller_rus" to "Триллер", "detective_rus" to "Детектив", "prose_counter" to "Современная проза",
        )
    }
}
