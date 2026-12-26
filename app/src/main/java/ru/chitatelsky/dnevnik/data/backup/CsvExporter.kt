package ru.chitatelsky.dnevnik.data.backup

import ru.chitatelsky.dnevnik.data.model.BookFormat
import ru.chitatelsky.dnevnik.data.model.LibraryBook
import ru.chitatelsky.dnevnik.data.model.ReadingStatus
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

object CsvExporter {
    private val dateTime = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")

    private val headers = listOf(
        "Название", "Авторы", "Серия", "Номер в серии", "Жанры", "Аннотация",
        "Год публикации", "Издательство", "ISBN", "Формат", "Статус",
        "Текущая страница", "Всего страниц", "Оценка", "Дата добавления",
        "Начало чтения", "Завершение чтения", "Прочитано",
    )

    fun export(rows: List<LibraryBook>, zone: ZoneId = ZoneId.systemDefault()): String {
        val builder = StringBuilder("\uFEFF")
        builder.append(headers.joinToString(";") { escape(it) }).append("\r\n")
        rows.forEach { row ->
            val b = row.book
            val values = listOf(
                b.title,
                row.authorsText,
                row.seriesName.orEmpty(),
                b.seriesNumber?.let { if (it == it.toLong().toFloat()) it.toLong().toString() else it.toString() }.orEmpty(),
                row.genresText,
                b.annotation.orEmpty(),
                b.publicationYear?.toString().orEmpty(),
                b.publisher.orEmpty(),
                b.isbn.orEmpty(),
                b.format.display(),
                b.status.display(),
                b.currentPage?.toString().orEmpty(),
                b.totalPages?.toString().orEmpty(),
                b.rating?.toString().orEmpty(),
                formatDate(b.addedAt, zone),
                formatDate(b.startedAt, zone),
                formatDate(b.finishedAt, zone),
                if (b.status == ReadingStatus.READ) "да" else "нет",
            )
            builder.append(values.joinToString(";") { escape(it) }).append("\r\n")
        }
        return builder.toString()
    }

    private fun escape(raw: String): String {
        // Protect spreadsheet applications from interpreting a cell as a formula.
        val safe = if (raw.isNotEmpty() && raw[0] in charArrayOf('=', '+', '-', '@', '\t', '\r')) "'$raw" else raw
        return if (safe.any { it == ';' || it == '"' || it == '\n' || it == '\r' }) {
            "\"" + safe.replace("\"", "\"\"") + "\""
        } else safe
    }

    private fun formatDate(ts: Long?, zone: ZoneId): String =
        ts?.let { Instant.ofEpochMilli(it).atZone(zone).format(dateTime) }.orEmpty()

    private fun ReadingStatus.display(): String = when (this) {
        ReadingStatus.WANT -> "Хочу прочитать"
        ReadingStatus.READING -> "Читаю"
        ReadingStatus.READ -> "Прочитано"
        ReadingStatus.POSTPONED -> "Отложено"
        ReadingStatus.UNFINISHED -> "Не дочитано"
    }

    private fun BookFormat.display(): String = when (this) {
        BookFormat.PAPER -> "Бумажная"
        BookFormat.FB2 -> "FB2"
        BookFormat.FB2_ZIP -> "FB2.ZIP"
        BookFormat.EPUB -> "EPUB"
        BookFormat.PDF -> "PDF"
        BookFormat.AUDIO -> "Аудиокнига"
        BookFormat.OTHER -> "Другое"
    }
}
