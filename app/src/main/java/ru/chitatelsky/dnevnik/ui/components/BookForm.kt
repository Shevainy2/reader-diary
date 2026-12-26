package ru.chitatelsky.dnevnik.ui.components

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import ru.chitatelsky.dnevnik.ui.i18n.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import ru.chitatelsky.dnevnik.ui.i18n.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.chitatelsky.dnevnik.data.model.BookDraft
import ru.chitatelsky.dnevnik.data.model.BookFormat
import ru.chitatelsky.dnevnik.data.model.ReadingStatus
import ru.chitatelsky.dnevnik.ui.theme.DiaryTheme
import ru.chitatelsky.dnevnik.ui.theme.Manrope

@Composable
fun BookForm(
    draft: BookDraft,
    onDraftChange: (BookDraft) -> Unit,
    onPickCover: (Uri) -> Unit,
    onRemoveCover: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val p = DiaryTheme.palette
    var authorsText by remember { mutableStateOf(draft.authors.joinToString(", ")) }
    var genresText by remember { mutableStateOf(draft.genres.joinToString(", ")) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) onPickCover(uri)
    }
    Column(modifier = modifier.fillMaxWidth()) {
        FormSection("Обложка")
        Row(verticalAlignment = Alignment.CenterVertically) {
            BookCover(
                title = draft.title.ifBlank { "Новая книга" },
                author = draft.authors.firstOrNull().orEmpty(),
                coverFile = draft.coverFile,
                coverUrl = draft.coverRemoteUrl,
                modifier = Modifier.width(90.dp),
                radius = 12.dp,
                shadow = true,
            )
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SecondaryButton("Выбрать обложку", { picker.launch("image/*") }, Modifier.fillMaxWidth(), icon = Icons.Rounded.AddPhotoAlternate)
                if (!draft.coverFile.isNullOrBlank() || !draft.coverRemoteUrl.isNullOrBlank()) {
                    SecondaryButton("Удалить обложку", onRemoveCover, Modifier.fillMaxWidth(), icon = Icons.Rounded.DeleteOutline)
                }
                Text("JPG, PNG, WebP или GIF, до 8 МБ. Хранится локально.", color = p.inkFaint, fontFamily = Manrope, fontSize = 10.sp, lineHeight = 14.sp)
            }
        }

        FormSection("Основное")
        DiaryTextField(draft.title, { onDraftChange(draft.copy(title = it.take(300))) }, "Название *")
        Spacer(Modifier.height(10.dp))
        DiaryTextField(authorsText, {
            authorsText = it
            onDraftChange(draft.copy(authors = splitNames(it)))
        }, "Авторы", placeholder = "Имя Фамилия, ещё один автор")
        Spacer(Modifier.height(10.dp))
        DiaryTextField(draft.subtitle.orEmpty(), { onDraftChange(draft.copy(subtitle = it.take(300).ifBlank { null })) }, "Подзаголовок")
        Spacer(Modifier.height(10.dp))
        DiaryTextField(draft.annotation.orEmpty(), { onDraftChange(draft.copy(annotation = it.take(50_000).ifBlank { null })) }, "Аннотация", singleLine = false, minLines = 4)
        Spacer(Modifier.height(10.dp))
        DiaryTextField(genresText, {
            genresText = it
            onDraftChange(draft.copy(genres = splitNames(it)))
        }, "Жанры", placeholder = "Фэнтези, Приключения")
        Spacer(Modifier.height(10.dp))
        DiaryTextField(draft.keywords.orEmpty(), { onDraftChange(draft.copy(keywords = it.take(2000).ifBlank { null })) }, "Ключевые слова", placeholder = "через запятую")

        FormSection("Серия и издание")
        DiaryTextField(draft.seriesName.orEmpty(), { onDraftChange(draft.copy(seriesName = it.take(200).ifBlank { null })) }, "Серия")
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            DiaryTextField(
                draft.seriesNumber?.toCleanNumber().orEmpty(),
                { value -> onDraftChange(draft.copy(seriesNumber = value.replace(',', '.').toFloatOrNull()?.takeIf { it >= 0f })) },
                "Номер в серии", modifier = Modifier.weight(1f), keyboardType = KeyboardType.Decimal,
            )
            DiaryTextField(
                draft.publicationYear?.toString().orEmpty(),
                { value -> onDraftChange(draft.copy(publicationYear = value.filter(Char::isDigit).take(4).toIntOrNull()?.takeIf { it in 1..9999 })) },
                "Год публикации", modifier = Modifier.weight(1f), keyboardType = KeyboardType.Number,
            )
        }
        Spacer(Modifier.height(10.dp))
        DiaryTextField(draft.publisher.orEmpty(), { onDraftChange(draft.copy(publisher = it.take(200).ifBlank { null })) }, "Издательство")
        Spacer(Modifier.height(10.dp))
        DiaryTextField(draft.isbn.orEmpty(), { onDraftChange(draft.copy(isbn = it.take(32).ifBlank { null })) }, "ISBN")
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            DiaryTextField(draft.language.orEmpty(), { onDraftChange(draft.copy(language = it.take(32).ifBlank { null })) }, "Язык", modifier = Modifier.weight(1f), placeholder = "ru")
            DiaryTextField(draft.originalLanguage.orEmpty(), { onDraftChange(draft.copy(originalLanguage = it.take(32).ifBlank { null })) }, "Язык оригинала", modifier = Modifier.weight(1f))
        }
        Spacer(Modifier.height(10.dp))
        DiaryTextField(draft.translators.orEmpty(), { onDraftChange(draft.copy(translators = it.take(500).ifBlank { null })) }, "Переводчики")
        Spacer(Modifier.height(10.dp))
        DiaryTextField(draft.publicationStatus.orEmpty(), { onDraftChange(draft.copy(publicationStatus = it.take(80).ifBlank { null })) }, "Статус публикации", placeholder = "Завершено / в процессе")

        FormSection("Чтение")
        FormDropdown(
            label = "Статус",
            value = draft.status.label(),
            options = ReadingStatus.entries.map { it to it.label() },
            onSelect = { status ->
                val wasRead = draft.status == ReadingStatus.READ
                onDraftChange(
                    draft.copy(
                        status = status,
                        finishedAt = if (status == ReadingStatus.READ) draft.finishedAt else null,
                        startedAt = if (wasRead && status == ReadingStatus.READING) null else draft.startedAt,
                    )
                )
            },
        )
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ReadingDateField(
                label = "Дата начала",
                epochMs = draft.startedAt,
                enabled = true,
                onDateSelected = { date -> onDraftChange(draft.copy(startedAt = date)) },
                modifier = Modifier.weight(1f),
            )
            ReadingDateField(
                label = "Дата окончания",
                epochMs = draft.finishedAt,
                enabled = draft.status == ReadingStatus.READ,
                onDateSelected = { date -> onDraftChange(draft.copy(finishedAt = date)) },
                modifier = Modifier.weight(1f),
            )
        }
        if (draft.status != ReadingStatus.READ) {
            Spacer(Modifier.height(6.dp))
            Text(
                "Дата окончания доступна для книг со статусом «Прочитано».",
                color = p.inkFaint,
                fontFamily = Manrope,
                fontSize = 10.5.sp,
                lineHeight = 15.sp,
            )
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            DiaryTextField(
                draft.currentPage?.toString().orEmpty(),
                { value -> onDraftChange(draft.copy(currentPage = value.filter(Char::isDigit).take(6).toIntOrNull())) },
                "Текущая страница", modifier = Modifier.weight(1f), keyboardType = KeyboardType.Number,
            )
            DiaryTextField(
                draft.totalPages?.toString().orEmpty(),
                { value -> onDraftChange(draft.copy(totalPages = value.filter(Char::isDigit).take(6).toIntOrNull())) },
                "Всего страниц", modifier = Modifier.weight(1f), keyboardType = KeyboardType.Number,
            )
        }
        Spacer(Modifier.height(10.dp))
        Text("Если точное число страниц неизвестно, оставьте поле пустым. Приблизительный объём текста: ${draft.textCharacters?.let { "$it знаков" } ?: "неизвестен"}.", color = p.inkFaint, fontSize = 10.5.sp, lineHeight = 15.sp, fontFamily = Manrope)
        Spacer(Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Моя оценка", color = p.inkSoft, fontFamily = Manrope, fontWeight = FontWeight.Medium, fontSize = 12.sp)
            Spacer(Modifier.width(8.dp))
            RatingStars(draft.rating, starSize = 22.dp, onChange = { value -> onDraftChange(draft.copy(rating = value.takeIf { it in 1..5 })) })
        }
        Spacer(Modifier.height(10.dp))
        FormDropdown(
            label = "Формат книги",
            value = draft.format.label(),
            options = BookFormat.entries.map { it to it.label() },
            onSelect = { format -> onDraftChange(draft.copy(format = format)) },
        )

        FormSection("Источник")
        DiaryTextField(draft.sourceUrl.orEmpty(), { onDraftChange(draft.copy(sourceUrl = it.take(2048).ifBlank { null })) }, "Ссылка на источник", placeholder = "https://…")
        Spacer(Modifier.height(24.dp))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReadingDateField(
    label: String,
    epochMs: Long?,
    enabled: Boolean,
    onDateSelected: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val p = DiaryTheme.palette
    var showPicker by remember { mutableStateOf(false) }
    Column(modifier) {
        Text(
            label,
            color = p.inkSoft,
            fontFamily = Manrope,
            fontWeight = FontWeight.Medium,
            fontSize = 11.sp,
            modifier = Modifier.padding(start = 4.dp, bottom = 4.dp),
        )
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = if (enabled) p.card else p.cardWarm.copy(alpha = 0.6f),
            border = BorderStroke(1.dp, p.border),
            modifier = Modifier.fillMaxWidth().then(if (enabled) Modifier.clickable { showPicker = true } else Modifier),
        ) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 13.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    epochMs?.let { formatBookDate(it) } ?: "Не указана",
                    color = if (enabled) p.ink else p.inkFaint,
                    fontFamily = Manrope,
                    fontSize = 12.5.sp,
                    maxLines = 1,
                    modifier = Modifier.weight(1f),
                )
                Icon(
                    Icons.Rounded.CalendarMonth,
                    contentDescription = null,
                    tint = if (enabled) p.inkSoft else p.inkFaint,
                    modifier = Modifier.padding(start = 4.dp).size(17.dp),
                )
            }
        }
    }
    if (showPicker) {
        val state = rememberDatePickerState(initialSelectedDateMillis = epochMs?.let(::epochMillisToPickerDate))
        DatePickerDialog(
            onDismissRequest = { showPicker = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { onDateSelected(pickerDateToEpochMillis(it)) }
                    showPicker = false
                }) {
                    Text("Выбрать", color = p.green, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showPicker = false }) {
                    Text("Отмена", color = p.inkSoft)
                }
            },
        ) {
            DatePicker(state = state)
        }
    }
}

@Composable
private fun FormSection(title: String) {
    val p = DiaryTheme.palette
    Text(
        title.uppercase(),
        color = p.green,
        fontFamily = Manrope,
        fontWeight = FontWeight.Bold,
        fontSize = 10.5.sp,
        letterSpacing = 1.1.sp,
        modifier = Modifier.padding(top = 20.dp, bottom = 9.dp),
    )
}

@Composable
private fun <T> FormDropdown(label: String, value: String, options: List<Pair<T, String>>, onSelect: (T) -> Unit) {
    val p = DiaryTheme.palette
    var expanded by remember { mutableStateOf(false) }
    Column {
        Text(label, color = p.inkSoft, fontFamily = Manrope, fontWeight = FontWeight.Medium, fontSize = 11.sp, modifier = Modifier.padding(start = 4.dp, bottom = 4.dp))
        Box {
            Surface(
                shape = RoundedCornerShape(14.dp), color = p.card, border = BorderStroke(1.dp, p.border),
                modifier = Modifier.fillMaxWidth().clickable { expanded = true },
            ) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(value, color = p.ink, fontFamily = Manrope, fontSize = 14.sp, modifier = Modifier.weight(1f))
                    Icon(Icons.Rounded.ArrowDropDown, contentDescription = null, tint = p.inkSoft)
                }
            }
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }, containerColor = p.card) {
                options.forEach { (item, text) ->
                    DropdownMenuItem(
                        text = { Text(text, color = p.ink, fontFamily = Manrope) },
                        onClick = { onSelect(item); expanded = false },
                    )
                }
            }
        }
    }
}

fun splitNames(value: String): List<String> =
    value.split(Regex("[,;\\n]")).map { it.trim() }.filter { it.isNotBlank() }.distinctBy { it.lowercase() }

fun Float.toCleanNumber(): String = if (this == toLong().toFloat()) toLong().toString() else toString().trimEnd('0').trimEnd('.')
