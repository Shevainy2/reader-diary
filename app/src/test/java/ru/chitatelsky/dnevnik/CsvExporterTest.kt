package ru.chitatelsky.dnevnik

import org.junit.Assert.assertTrue
import org.junit.Test
import ru.chitatelsky.dnevnik.data.backup.CsvExporter
import ru.chitatelsky.dnevnik.data.db.BookEntity
import ru.chitatelsky.dnevnik.data.model.BookFormat
import ru.chitatelsky.dnevnik.data.model.LibraryBook
import ru.chitatelsky.dnevnik.data.model.ReadingStatus
import java.time.ZoneOffset

class CsvExporterTest {
    @Test fun escapesSeparatorsQuotesNewlinesAndFormulaPrefix() {
        val row = LibraryBook(
            BookEntity(id = 1, title = "=Опасное; \"имя\"\nвторая строка", status = ReadingStatus.READ, totalPages = 123, currentPage = 123, rating = 5, format = BookFormat.FB2, publicationYear = 2025),
            authorsText = "Иванов, Петров", genresText = "Фэнтези",
        )
        val csv = CsvExporter.export(listOf(row), ZoneOffset.UTC)
        assertTrue(csv.startsWith("\uFEFFНазвание;Авторы;"))
        assertTrue(csv.contains("\"'=Опасное; \"\"имя\"\"\nвторая строка\";Иванов, Петров;"))
        assertTrue(csv.contains(";FB2;Прочитано;123;123;5;"))
        assertTrue(csv.endsWith("\r\n"))

        val audio = row.copy(book = row.book.copy(format = BookFormat.AUDIO))
        val audioCsv = CsvExporter.export(listOf(audio), ZoneOffset.UTC)
        assertTrue(audioCsv.contains(";Аудиокнига;Прочитано;123;123;5;"))
    }
}
