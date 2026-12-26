package ru.chitatelsky.dnevnik.ui.i18n

import android.content.Context
import com.google.gson.reflect.TypeToken
import com.google.gson.Gson
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

/**
 * Runtime localization for the Russian UI strings used by Compose screens.
 * English and Ukrainian dictionaries live in assets/i18n and are generated from
 * every static UI literal. Dynamic phrases are handled by the small set of rules below.
 */
object AppTranslator {
    private val gson = Gson()
    private val mapType = object : TypeToken<Map<String, String>>() {}.type
    private val dictionaries = ConcurrentHashMap<String, Map<String, String>>()
    private val resultCache = ConcurrentHashMap<String, String>()
    private val regexCache = ConcurrentHashMap<String, Regex>()

    fun currentLanguage(context: Context): String {
        val configuration = context.resources.configuration
        val tags = configuration.locales
        val language = if (tags.isEmpty) Locale.getDefault().language else tags[0].language
        return when (language.lowercase(Locale.ROOT)) {
            "en" -> "en"
            "uk" -> "uk"
            else -> "ru"
        }
    }

    fun translate(context: Context, text: String): String {
        val language = currentLanguage(context)
        if (language == "ru" || text.isBlank()) return text
        val dictionary = dictionary(context, language)
        dictionary[text]?.let { return it }
        // Labels such as section headers are rendered with uppercase(); their source
        // literal is title/lower case, so resolve case variants through the dictionary.
        lookup(dictionary, text).takeIf { it != text }?.let { return it }
        val cacheKey = language + "\u0000" + text
        resultCache[cacheKey]?.let { return it }
        val translated = translateUnknown(text, language, dictionary)
        if (resultCache.size > 4096) resultCache.clear()
        resultCache[cacheKey] = translated
        return translated
    }

    /** Translates an exact UI phrase if it is known; useful for ViewModel messages. */
    fun translatePhrase(context: Context, text: String): String = translate(context, text)

    private fun dictionary(context: Context, language: String): Map<String, String> {
        dictionaries[language]?.let { return it }
        synchronized(this) {
            dictionaries[language]?.let { return it }
            val loaded = context.applicationContext.assets.open("i18n/$language.json")
                .bufferedReader(Charsets.UTF_8).use { reader ->
                    gson.fromJson<Map<String, String>>(reader, mapType) ?: emptyMap()
                }
            dictionaries[language] = loaded
            return loaded
        }
    }

    private fun regex(pattern: String): Regex = regexCache.getOrPut(pattern) { Regex(pattern) }

    private fun translateUnknown(text: String, lang: String, dict: Map<String, String>): String {
        dynamicRule(text, lang, dict)?.let { return it }
        if (text.contains(" • ")) {
            val parts = text.split(" • ")
            var changed = false
            val translated = parts.map { part ->
                val value = dict[part] ?: dynamicRule(part, lang, dict) ?: part
                if (value != part) changed = true
                value
            }.joinToString(" • ")
            if (changed) return translated
        }
        return text
    }

    private fun lookup(dict: Map<String, String>, value: String): String {
        dict[value]?.let { return it }
        val ru = Locale.forLanguageTag("ru")
        val lower = value.lowercase(ru)
        val isAllCaps = value == value.uppercase(ru) && value.any { it.isLetter() }
        val candidates = listOf(lower, lower.replaceFirstChar { it.uppercase(ru) })
        for (candidate in candidates) {
            dict[candidate]?.let { translated ->
                return if (isAllCaps) translated.uppercase(Locale.getDefault()) else translated
            }
        }
        return value
    }

    private fun translateWords(value: String, lang: String, dict: Map<String, String>): String =
        value.split(Regex("\\s*,\\s*")).joinToString(", ") { lookup(dict, it) }

    private fun dynamicRule(text: String, lang: String, dict: Map<String, String>): String? {
        val uk = lang == "uk"
        fun c(en: String, ukText: String) = if (uk) ukText else en
        fun m(pattern: String, block: (MatchResult) -> String): String? =
            regex(pattern).matchEntire(text)?.let(block)
        fun tr(value: String) = lookup(dict, value)
        fun unit(value: String): String = when (value) {
            "книг" -> c("books", "книг")
            "стр." -> c("pages", "стор.")
            else -> tr(value)
        }

        // Reading status and progress.
        m("""^Стр\. (\d+) из (\d+)$""") { c("P. ${it.groupValues[1]} of ${it.groupValues[2]}", "Стор. ${it.groupValues[1]} з ${it.groupValues[2]}") }?.let { return it }
        m("""^Стр\. (\d+)$""") { c("P. ${it.groupValues[1]}", "Стор. ${it.groupValues[1]}") }?.let { return it }
        m("""^Стр\. (\d+) • всего страниц не указано$""") {
            c("P. ${it.groupValues[1]} • total pages not specified", "Стор. ${it.groupValues[1]} • загальну кількість сторінок не вказано")
        }?.let { return it }
        m("""^Страниц прочитано: (\d+)$""") { c("Pages read: ${it.groupValues[1]}", "Прочитано сторінок: ${it.groupValues[1]}") }?.let { return it }
        m("""^Страница (\d+)(?: из (\d+))?$""") {
            if (it.groupValues[2].isNotBlank()) c("Page ${it.groupValues[1]} of ${it.groupValues[2]}", "Сторінка ${it.groupValues[1]} з ${it.groupValues[2]}")
            else c("Page ${it.groupValues[1]}", "Сторінка ${it.groupValues[1]}")
        }?.let { return it }
        m("""^Начато (.+)$""") { c("Started ${it.groupValues[1]}", "Розпочато ${it.groupValues[1]}") }?.let { return it }
        m("""^Начало чтения: (.+)$""") { c("Started reading: ${it.groupValues[1]}", "Початок читання: ${it.groupValues[1]}") }?.let { return it }
        m("""^Завершено: (.+)$""") { c("Finished: ${it.groupValues[1]}", "Завершено: ${it.groupValues[1]}") }?.let { return it }
        m("""^Начат: (.+)$""") { c("Started: ${it.groupValues[1]}", "Розпочато: ${it.groupValues[1]}") }?.let { return it }
        m("""^Завершён: (.+)$""") { c("Finished: ${it.groupValues[1]}", "Завершено: ${it.groupValues[1]}") }?.let { return it }
        m("""^Прочитано страниц: (\d+)(?: • до стр\. (\d+))?$""") {
            val suffix = if (it.groupValues[2].isNotBlank()) c(" • up to p. ${it.groupValues[2]}", " • до стор. ${it.groupValues[2]}") else ""
            c("Pages read: ${it.groupValues[1]}", "Прочитано сторінок: ${it.groupValues[1]}") + suffix
        }?.let { return it }
        m("""^Прочитано книг: (\d+)(?: • ★ ([\d.,]+))?$""") {
            val suffix = if (it.groupValues[2].isNotBlank()) " • ★ ${it.groupValues[2]}" else ""
            c("Books read: ${it.groupValues[1]}", "Прочитано книг: ${it.groupValues[1]}") + suffix
        }?.let { return it }
        m("""^Написан (.+?)(?: • изменён (.+))?$""") {
            val suffix = if (it.groupValues[2].isNotBlank()) c(" • edited ${it.groupValues[2]}", " • змінено ${it.groupValues[2]}") else ""
            c("Written ${it.groupValues[1]}", "Написано ${it.groupValues[1]}") + suffix
        }?.let { return it }
        m("""^Было: (.+)$""") { c("Before: ${it.groupValues[1]}", "Було: ${it.groupValues[1]}") }?.let { return it }
        m("""^Стало: (.+)$""") { c("After: ${it.groupValues[1]}", "Стало: ${it.groupValues[1]}") }?.let { return it }
        m("""^Получено: (.+)$""") { c("Received: ${it.groupValues[1]}", "Отримано: ${it.groupValues[1]}") }?.let { return it }
        m("""^Добавлено: (.+)$""") { c("Added: ${it.groupValues[1]}", "Додано: ${it.groupValues[1]}") }?.let { return it }

        // Library counters, filter chips and sort labels.
        m("""^Книг: (\d+)$""") { c("Books: ${it.groupValues[1]}", "Книг: ${it.groupValues[1]}") }?.let { return it }
        m("""^Найдено: (\d+)$""") { c("Found: ${it.groupValues[1]}", "Знайдено: ${it.groupValues[1]}") }?.let { return it }
        m("""^Фильтров: (\d+)$""") { c("Filters: ${it.groupValues[1]}", "Фільтрів: ${it.groupValues[1]}") }?.let { return it }
        m("""^Все \((\d+)\)$""") { c("All (${it.groupValues[1]})", "Усі (${it.groupValues[1]})") }?.let { return it }
        m("""^Избранное \((\d+)\)$""") { c("Favorites (${it.groupValues[1]})", "Вибране (${it.groupValues[1]})") }?.let { return it }
        m("""^Версия (.+)$""") { c("Version ${it.groupValues[1]}", "Версія ${it.groupValues[1]}") }?.let { return it }
        m("""^Размер: (.+)$""") { c("Size: ${it.groupValues[1]}", "Розмір: ${it.groupValues[1]}") }?.let { return it }
        m("""^(Хочу прочитать|Читаю|Прочитано|Отложено|Не дочитано) \((\d+)\)$""") {
            "${tr(it.groupValues[1])} (${it.groupValues[2]})"
        }?.let { return it }
        m("""^Применить \((\d+)\)$""") { c("Apply (${it.groupValues[1]})", "Застосувати (${it.groupValues[1]})") }?.let { return it }
        m("""^(\d) ★ и выше$""") { c("${it.groupValues[1]} ★ and up", "${it.groupValues[1]} ★ і вище") }?.let { return it }

        // Book card details.
        m("""^Серия: (.+)$""") {
            val value = translateUnknown(it.groupValues[1], lang, dict)
            c("Series: $value", "Серія: $value")
        }?.let { return it }
        m("""^том ([\d.,]+)$""") { c("vol. ${it.groupValues[1]}", "том ${it.groupValues[1]}") }?.let { return it }
        m("""^Автор: (.+)$""") { c("Author: ${it.groupValues[1]}", "Автор: ${it.groupValues[1]}") }?.let { return it }
        m("""^Год: ([\d–-]+)$""") { c("Year: ${it.groupValues[1]}", "Рік: ${it.groupValues[1]}") }?.let { return it }
        m("""^Язык: (.+)$""") { c("Language: ${it.groupValues[1]}", "Мова: ${it.groupValues[1]}") }?.let { return it }
        m("""^Теги: (.+)$""") { c("Tags: ${it.groupValues[1]}", "Теги: ${it.groupValues[1]}") }?.let { return it }
        m("""^([\d\s\u00A0]+) знаков$""") { c("${it.groupValues[1].trim()} characters", "${it.groupValues[1].trim()} знаків") }?.let { return it }
        m("""^(\d+) знаков \(не страницы\)$""") { c("${it.groupValues[1]} characters (not pages)", "${it.groupValues[1]} знаків (не сторінки)") }?.let { return it }
        m("""^(\d+) знаков \(приблизительно, не страницы\)$""") {
            c("${it.groupValues[1]} characters (approximate, not pages)", "${it.groupValues[1]} знаків (приблизно, не сторінки)")
        }?.let { return it }
        m("""^Заметки \((\d+)\)$""") { c("Notes (${it.groupValues[1]})", "Нотатки (${it.groupValues[1]})") }?.let { return it }
        m("""^Цитаты \((\d+)\)$""") { c("Quotes (${it.groupValues[1]})", "Цитати (${it.groupValues[1]})") }?.let { return it }
        m("""^История метаданных: (\d+) записей$""") {
            c("Metadata history: ${it.groupValues[1]} entries", "Історія метаданих: ${it.groupValues[1]} записів")
        }?.let { return it }
        m("""^Сеансов: (\d+) • записей прогресса: (\d+)$""") {
            c("Sessions: ${it.groupValues[1]} • progress records: ${it.groupValues[2]}", "Сеансів: ${it.groupValues[1]} • записів прогресу: ${it.groupValues[2]}")
        }?.let { return it }
        m("""^Приблизительный объём: (.+)$""") { c("Approximate volume: ${it.groupValues[1]}", "Приблизний обсяг: ${it.groupValues[1]}") }?.let { return it }

        // Online search cards and page-enrichment states.
        m("""^Найдено карточек: (\d+)\. Выберите нужную — покажем предпросмотр, где всё можно изменить\.$""") {
            c("Cards found: ${it.groupValues[1]}. Choose one — the preview will let you edit everything.",
                "Знайдено карток: ${it.groupValues[1]}. Виберіть потрібну — у попередньому перегляді можна все змінити.")
        }?.let { return it }
        m("""^Загружаем полные страницы книг: обработано (\d+) из (\d+)…$""") {
            c("Loading full book pages: processed ${it.groupValues[1]} of ${it.groupValues[2]}…", "Завантажуємо повні сторінки книг: оброблено ${it.groupValues[1]} з ${it.groupValues[2]}…")
        }?.let { return it }
        m("""^Полные данные со страниц загружены для (\d+) из (\d+) карточек\. Для остальных книга откроется после загрузки её страницы\.$""") {
            c("Full page data loaded for ${it.groupValues[1]} of ${it.groupValues[2]} cards. For the rest, the book opens after its page is loaded.",
                "Повні дані зі сторінок завантажено для ${it.groupValues[1]} з ${it.groupValues[2]} карток. Для решти книга відкриється після завантаження її сторінки.")
        }?.let { return it }
        m("""^Не удалось загрузить полную страницу книги на (.+)\. Проверьте соединение с интернетом и повторите попытку\.$""") {
            c("Could not load the full book page on ${it.groupValues[1]}. Check your internet connection and try again.",
                "Не вдалося завантажити повну сторінку книги на ${it.groupValues[1]}. Перевірте з'єднання з інтернетом і повторіть спробу.")
        }?.let { return it }

        // Import preview.
        m("""^Прочитано из файла (.+)$""") { c("Read from file ${it.groupValues[1]}", "Прочитано з файлу ${it.groupValues[1]}") }?.let { return it }
        m("""^Открытая карточка (.+)\. Проверьте данные перед сохранением\.$""") {
            c("Public ${it.groupValues[1]} card. Check the data before saving.", "Відкрита картка ${it.groupValues[1]}. Перевірте дані перед збереженням.")
        }?.let { return it }
        m("""^Источник: (.+)$""") {
            val value = translateUnknown(it.groupValues[1], lang, dict)
            c("Source: $value", "Джерело: $value")
        }?.let { return it }
        m("""^Проверенные источники: (.+)$""") {
            val value = translateUnknown(it.groupValues[1], lang, dict)
            c("Checked sources: $value", "Перевірені джерела: $value")
        }?.let { return it }
        m("""^Не хватает: (.+)\. Ничего не перезаписываем без вашего подтверждения\.$""") {
            c("Missing: ${translateWords(it.groupValues[1], lang, dict)}. Nothing is overwritten without your confirmation.",
                "Бракує: ${translateWords(it.groupValues[1], lang, dict)}. Нічого не перезаписуємо без вашого підтвердження.")
        }?.let { return it }
        m("""^Файл: (.+)$""") { c("File: ${it.groupValues[1]}", "Файл: ${it.groupValues[1]}") }?.let { return it }

        // Batch import.
        m("""^Обработано (\d+) из (\d+)$""") { c("Processed ${it.groupValues[1]} of ${it.groupValues[2]}", "Оброблено ${it.groupValues[1]} з ${it.groupValues[2]}") }?.let { return it }
        m("""^Найдено: (\d+) • Ошибок: (\d+) • Дубликатов: (\d+)$""") {
            c("Found: ${it.groupValues[1]} • Errors: ${it.groupValues[2]} • Duplicates: ${it.groupValues[3]}", "Знайдено: ${it.groupValues[1]} • Помилок: ${it.groupValues[2]} • Дублікатів: ${it.groupValues[3]}")
        }?.let { return it }
        m("""^Выбрано для сохранения: (\d+) из (\d+)$""") {
            c("Selected to save: ${it.groupValues[1]} of ${it.groupValues[2]}", "Вибрано для збереження: ${it.groupValues[1]} з ${it.groupValues[2]}")
        }?.let { return it }
        m("""^Сохранено книг: (\d+)$""") { c("Books saved: ${it.groupValues[1]}", "Збережено книг: ${it.groupValues[1]}") }?.let { return it }
        m("""^Сохранить выбранные \((\d+)\)$""") { c("Save selected (${it.groupValues[1]})", "Зберегти вибрані (${it.groupValues[1]})") }?.let { return it }
        m("""^Ошибка: (.+)$""") { c("Error: ${tr(it.groupValues[1])}", "Помилка: ${tr(it.groupValues[1])}") }?.let { return it }

        // Backup reports and settings.
        m("""^Библиотека восстановлена: книг — (\d+), заметок — (\d+), цитат — (\d+), обложек — (\d+)\.$""") {
            c("Library restored: books — ${it.groupValues[1]}, notes — ${it.groupValues[2]}, quotes — ${it.groupValues[3]}, cover files — ${it.groupValues[4]}.",
                "Бібліотеку відновлено: книг — ${it.groupValues[1]}, нотаток — ${it.groupValues[2]}, цитат — ${it.groupValues[3]}, обкладинок — ${it.groupValues[4]}.")
        }?.let { return it }
        m("""^Добавлено книг: (\d+), пропущено дубликатов: (\d+)\. Заметок: (\d+), цитат: (\d+)\.$""") {
            c("Books added: ${it.groupValues[1]}, duplicates skipped: ${it.groupValues[2]}. Notes: ${it.groupValues[3]}, quotes: ${it.groupValues[4]}.",
                "Додано книг: ${it.groupValues[1]}, пропущено дублікатів: ${it.groupValues[2]}. Нотаток: ${it.groupValues[3]}, цитат: ${it.groupValues[4]}.")
        }?.let { return it }
        m("""^(\d+) • (.+)$""") { "${it.groupValues[1]} • ${tr(it.groupValues[2])}" }?.let { return it }
        m("""^(.+) включён$""") { c("${tr(it.groupValues[1])} enabled", "${tr(it.groupValues[1])} увімкнено") }?.let { return it }
        m("""^(.+) отключён$""") { c("${tr(it.groupValues[1])} disabled", "${tr(it.groupValues[1])} вимкнено") }?.let { return it }
        m("""^Читательский дневник • версия (.+)$""") { c("Reading diary • version ${it.groupValues[1]}", "Читацький щоденник • версія ${it.groupValues[1]}") }?.let { return it }

        // Goals, statistics and series counters.
        m("""^Всего в библиотеке: (\d+) • прочитано за всё время: (\d+)$""") {
            c("Total in library: ${it.groupValues[1]} • read all-time: ${it.groupValues[2]}", "Усього в бібліотеці: ${it.groupValues[1]} • прочитано за весь час: ${it.groupValues[2]}")
        }?.let { return it }
        m("""^Учитываются завершённые книги\. Максимум за месяц: (\d+)$""") {
            c("Completed books are counted. Maximum per month: ${it.groupValues[1]}", "Враховуються завершені книги. Максимум за місяць: ${it.groupValues[1]}")
        }?.let { return it }
        m("""^макс\. (\d+(?:[.,]\d+)?)$""") { c("max. ${it.groupValues[1]}", "макс. ${it.groupValues[1]}") }?.let { return it }
        m("""^В (\d+) году ещё нет прочитанных книг с указанными жанрами\. Выберите другой год или добавьте жанры в карточки\.$""") {
            c("No books with specified genres were read in ${it.groupValues[1]} yet. Choose another year or add genres to book cards.",
                "У ${it.groupValues[1]} році ще немає прочитаних книг із зазначеними жанрами. Виберіть інший рік або додайте жанри до карток.")
        }?.let { return it }
        m("""^Завершено серий: (\d+)$""") { c("Series completed: ${it.groupValues[1]}", "Завершено серій: ${it.groupValues[1]}") }?.let { return it }
        m("""^В библиотеке: (\d+)$""") { c("In library: ${it.groupValues[1]}", "У бібліотеці: ${it.groupValues[1]}") }?.let { return it }
        m("""^Прочитано: (\d+)$""") { c("Read: ${it.groupValues[1]}", "Прочитано: ${it.groupValues[1]}") }?.let { return it }
        m("""^Прочитано: (\d+) из (\d+)$""") { c("Read: ${it.groupValues[1]} of ${it.groupValues[2]}", "Прочитано: ${it.groupValues[1]} з ${it.groupValues[2]}") }?.let { return it }
        m("""^Томов: (\d+) из (\d+)$""") { c("Volumes: ${it.groupValues[1]} of ${it.groupValues[2]}", "Томів: ${it.groupValues[1]} з ${it.groupValues[2]}") }?.let { return it }
        m("""^Томов известно: (\d+)$""") { c("Known volumes: ${it.groupValues[1]}", "Відомо томів: ${it.groupValues[1]}") }?.let { return it }
        m("""^В библиотеке не хватает томов: (.+)\. Состав серии может быть неполным\.$""") {
            c("Missing volumes in the library: ${it.groupValues[1]}. The series may be incomplete.",
                "У бібліотеці бракує томів: ${it.groupValues[1]}. Склад серії може бути неповним.")
        }?.let { return it }
        m("""^В библиотеке собраны все известные тома серии \((\d+) из (\d+)\)\.$""") {
            c("The library contains all known volumes of the series (${it.groupValues[1]} of ${it.groupValues[2]}).",
                "У бібліотеці зібрано всі відомі томи серії (${it.groupValues[1]} з ${it.groupValues[2]}).")
        }?.let { return it }
        m("""^(\d+) год$""") { c("${it.groupValues[1]}", "${it.groupValues[1]} рік") }?.let { return it }
        m("""^Цель на (\d+) год$""") { c("Goal for ${it.groupValues[1]}", "Ціль на ${it.groupValues[1]} рік") }?.let { return it }
        m("""^Результат за (\d+) год$""") { c("Results for ${it.groupValues[1]}", "Результат за ${it.groupValues[1]} рік") }?.let { return it }
        m("""^Цель на (\d+) год сохранена$""") { c("Goal for ${it.groupValues[1]} saved", "Ціль на ${it.groupValues[1]} рік збережено") }?.let { return it }
        m("""^(.+): (\d+) из (\d+) (.+)$""") {
            c("${tr(it.groupValues[1])}: ${it.groupValues[2]} of ${it.groupValues[3]} ${unit(it.groupValues[4])}", "${tr(it.groupValues[1])}: ${it.groupValues[2]} з ${it.groupValues[3]} ${unit(it.groupValues[4])}")
        }?.let { return it }

        // Dynamic dialogue sentences.
        m("""^Обложка книги «(.+)»$""") { c("Book cover “${it.groupValues[1]}”", "Обкладинка книги «${it.groupValues[1]}»") }?.let { return it }
        m("""^Оценка (\d+)$""") { c("Rating ${it.groupValues[1]}", "Оцінка ${it.groupValues[1]}") }?.let { return it }
        m("""^Повысить приоритет (.+)$""") {
            c("Increase priority: ${it.groupValues[1]}", "Підвищити пріоритет: ${it.groupValues[1]}")
        }?.let { return it }
        m("""^Понизить приоритет (.+)$""") {
            c("Decrease priority: ${it.groupValues[1]}", "Знизити пріоритет: ${it.groupValues[1]}")
        }?.let { return it }
        m("""^«(.+)» будет удалена вместе с заметками, цитатами, отзывами и историей чтения\. Это действие нельзя отменить\.$""") {
            c("“${it.groupValues[1]}” will be deleted together with its notes, quotes, reviews and reading history. This cannot be undone.",
                "«${it.groupValues[1]}» буде видалена разом із нотатками, цитатами, відгуками та історією читання. Цю дію не можна скасувати.")
        }?.let { return it }
        m("""^Поставьте оценку и сохраните впечатление о «(.+)»\.$""") {
            c("Rate “${it.groupValues[1]}” and save your impressions.", "Поставте оцінку та збережіть враження про «${it.groupValues[1]}».")
        }?.let { return it }
        m("""^Отметить «(.+)» прочитанной\? Можно сразу поставить оценку и написать короткий отзыв\.$""") {
            c("Mark “${it.groupValues[1]}” as read? You can rate it and write a short review right away.",
                "Позначити «${it.groupValues[1]}» прочитаною? Можна одразу поставити оцінку й написати короткий відгук.")
        }?.let { return it }

        return null
    }
}
