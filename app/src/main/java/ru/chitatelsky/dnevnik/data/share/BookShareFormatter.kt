package ru.chitatelsky.dnevnik.data.share

import ru.chitatelsky.dnevnik.data.model.BookFormat
import ru.chitatelsky.dnevnik.data.model.BookWithDetails
import ru.chitatelsky.dnevnik.data.model.ReadingStatus
import kotlin.math.roundToInt

/**
 * Builds the complete plain-text book card shared through Android's Share sheet.
 * Only information about the book and the reader's status are included; private notes
 * and quotes are deliberately not exported by this action.
 */
object BookShareFormatter {
    private data class Labels(
        val author: String, val series: String, val volume: String, val genres: String,
        val publisher: String, val year: String, val isbn: String, val language: String,
        val originalLanguage: String, val translators: String, val publicationStatus: String,
        val keywords: String, val format: String, val totalPages: String, val textSize: String,
        val characters: String, val status: String, val progress: String, val pageUnit: String,
        val rating: String, val outOf: String, val review: String, val source: String,
        val annotation: String,
    )

    private val ru = Labels(
        "Автор", "Серия", "том", "Жанры", "Издательство", "Год публикации", "ISBN",
        "Язык произведения", "Язык оригинала", "Переводчики", "Статус публикации",
        "Ключевые слова", "Формат", "Страниц всего", "Объём текста", "знаков",
        "Статус чтения", "Прогресс", "страниц", "Моя оценка", "из", "Мой отзыв", "Источник",
        "Аннотация",
    )
    private val en = Labels(
        "Author", "Series", "vol.", "Genres", "Publisher", "Year", "ISBN",
        "Book language", "Original language", "Translators", "Publication status",
        "Keywords", "Format", "Total pages", "Text size", "characters",
        "Reading status", "Progress", "pages", "My rating", "out of", "My review", "Source",
        "Synopsis",
    )
    private val uk = Labels(
        "Автор", "Серія", "том", "Жанри", "Видавництво", "Рік публікації", "ISBN",
        "Мова твору", "Мова оригіналу", "Перекладачі", "Статус публікації",
        "Ключові слова", "Формат", "Сторінок усього", "Обсяг тексту", "знаків",
        "Статус читання", "Прогрес", "сторінок", "Моя оцінка", "із", "Мій відгук", "Джерело",
        "Анотація",
    )

    fun format(details: BookWithDetails, reviewText: String? = null, language: String = "ru"): String {
        val lang = if (language == "en" || language == "uk") language else "ru"
        val labels = when (lang) { "en" -> en; "uk" -> uk; else -> ru }
        val book = details.book
        val out = StringBuilder()
        out.append(book.title.trim())
        if (!book.subtitle.isNullOrBlank()) out.append("\n").append(book.subtitle!!.trim())
        out.append("\n\n")

        fun add(label: String, value: String?) {
            val clean = value?.trim().orEmpty()
            if (clean.isNotBlank()) out.append(label).append(": ").append(clean).append("\n")
        }

        add(labels.author, details.authors.joinToString(", ").takeIf { it.isNotBlank() })
        details.series?.let { series ->
            val number = book.seriesNumber?.let { " • ${labels.volume} ${cleanNumber(it)}" }.orEmpty()
            add(labels.series, series.name + number)
        }
        add(labels.genres, details.genres.joinToString(", ").takeIf { it.isNotBlank() })
        add(labels.publisher, book.publisher)
        add(labels.year, book.publicationYear?.toString())
        add(labels.isbn, book.isbn)
        add(labels.language, book.language)
        add(labels.originalLanguage, book.originalLanguage)
        add(labels.translators, book.translators)
        add(labels.publicationStatus, book.publicationStatus)
        add(labels.keywords, book.keywords)
        add(labels.format, formatLabel(book.format, lang))
        add(labels.totalPages, book.totalPages?.toString())
        add(labels.textSize, book.textCharacters?.let { "$it ${labels.characters}" })

        if (!book.annotation.isNullOrBlank()) {
            out.append("\n").append(labels.annotation).append(":\n").append(book.annotation!!.trim()).append("\n")
        }

        if (!reviewText.isNullOrBlank()) {
            out.append("\n").append(labels.review).append(":\n").append(reviewText.trim()).append("\n")
        }

        out.append("\n")
        add(labels.status, statusLabel(book.status, lang))
        progressText(book.currentPage, book.totalPages, labels.pageUnit, labels.outOf, lang)?.let { add(labels.progress, it) }
        add(labels.rating, book.rating?.let { "$it ${labels.outOf} 5" })
        add(labels.source, book.sourceUrl)
        return out.toString().trim()
    }

    private fun progressText(currentPage: Int?, totalPages: Int?, pageUnit: String, outOf: String, lang: String): String? {
        if (totalPages == null && (currentPage == null || currentPage <= 0)) return null
        val current = currentPage ?: 0
        if (totalPages != null && totalPages > 0) {
            val percent = (current.toFloat() / totalPages * 100).roundToInt().coerceIn(0, 100)
            return "$current $outOf $totalPages $pageUnit ($percent%)"
        }
        return if (lang == "en") "$current $pageUnit read" else "$current $pageUnit"
    }

    private fun statusLabel(status: ReadingStatus, lang: String): String = when (lang) {
        "en" -> when (status) {
            ReadingStatus.WANT -> "Want to read"
            ReadingStatus.READING -> "Reading"
            ReadingStatus.READ -> "Read"
            ReadingStatus.POSTPONED -> "Postponed"
            ReadingStatus.UNFINISHED -> "Unfinished"
        }
        "uk" -> when (status) {
            ReadingStatus.WANT -> "Хочу прочитати"
            ReadingStatus.READING -> "Читаю"
            ReadingStatus.READ -> "Прочитано"
            ReadingStatus.POSTPONED -> "Відкладено"
            ReadingStatus.UNFINISHED -> "Не дочитано"
        }
        else -> when (status) {
            ReadingStatus.WANT -> "Хочу прочитать"
            ReadingStatus.READING -> "Читаю"
            ReadingStatus.READ -> "Прочитано"
            ReadingStatus.POSTPONED -> "Отложено"
            ReadingStatus.UNFINISHED -> "Не дочитано"
        }
    }

    private fun formatLabel(format: BookFormat, lang: String): String = when (format) {
        BookFormat.PAPER -> when (lang) { "en" -> "Paperback"; "uk" -> "Паперова книга"; else -> "Бумажная книга" }
        BookFormat.FB2 -> "FB2"
        BookFormat.FB2_ZIP -> "FB2.ZIP"
        BookFormat.EPUB -> "EPUB"
        BookFormat.PDF -> "PDF"
        BookFormat.AUDIO -> when (lang) { "en" -> "Audiobook"; "uk" -> "Аудіокнига"; else -> "Аудиокнига" }
        BookFormat.OTHER -> when (lang) { "en" -> "Other"; "uk" -> "Інше"; else -> "Другое" }
    }

    private fun cleanNumber(value: Float): String =
        if (value == value.toInt().toFloat()) value.toInt().toString() else value.toString().replace('.', ',')
}
