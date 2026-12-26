package ru.chitatelsky.dnevnik.ui.screens

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.PersonOutline
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import ru.chitatelsky.dnevnik.ui.i18n.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import ru.chitatelsky.dnevnik.ui.i18n.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import ru.chitatelsky.dnevnik.data.cover.CoverStorage
import ru.chitatelsky.dnevnik.data.importer.ImportCoordinator
import ru.chitatelsky.dnevnik.data.importer.ImportFailure
import ru.chitatelsky.dnevnik.data.importer.ImportPreviewData
import ru.chitatelsky.dnevnik.data.importer.SavePreviewOutcome
import ru.chitatelsky.dnevnik.data.importer.toDraft
import ru.chitatelsky.dnevnik.data.model.BookDraft
import ru.chitatelsky.dnevnik.data.model.EnrichmentField
import ru.chitatelsky.dnevnik.data.model.FieldCandidate
import ru.chitatelsky.dnevnik.data.model.SourceType
import ru.chitatelsky.dnevnik.ui.components.BookCover
import ru.chitatelsky.dnevnik.ui.components.BookForm
import ru.chitatelsky.dnevnik.ui.components.DiaryCard
import ru.chitatelsky.dnevnik.ui.components.DiaryChip
import ru.chitatelsky.dnevnik.ui.components.DiaryTopBar
import ru.chitatelsky.dnevnik.ui.components.PrimaryButton
import ru.chitatelsky.dnevnik.ui.components.SecondaryButton
import ru.chitatelsky.dnevnik.ui.components.SoftIconButton
import ru.chitatelsky.dnevnik.ui.components.label
import ru.chitatelsky.dnevnik.ui.components.toCleanNumber
import ru.chitatelsky.dnevnik.ui.theme.DiaryTheme
import ru.chitatelsky.dnevnik.ui.theme.Lora
import ru.chitatelsky.dnevnik.ui.theme.Manrope
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

@HiltViewModel
class ImportViewModel @Inject constructor(
    private val coordinator: ImportCoordinator,
    private val coverStorage: CoverStorage,
) : ViewModel() {
    val preview: StateFlow<ImportPreviewData?> = coordinator.preview
    val batch = coordinator.batch
    private val _savedId = MutableStateFlow<Long?>(null)
    val savedId: StateFlow<Long?> = _savedId.asStateFlow()
    private val _duplicateWarning = MutableStateFlow<List<Long>?>(null)
    val duplicateWarning: StateFlow<List<Long>?> = _duplicateWarning.asStateFlow()
    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    fun updateDraft(draft: BookDraft) = coordinator.updateDraft(draft)
    fun setEditing(editing: Boolean) = coordinator.setEditing(editing)
    fun chooseCandidate(field: EnrichmentField, candidate: FieldCandidate) = coordinator.chooseCandidate(field, candidate)
    fun enrichMissing() = viewModelScope.launch { coordinator.enrichMissing() }
    fun clearPreview() = coordinator.clearPreview()
    fun consumeSaved() { _savedId.value = null }
    fun dismissDuplicateWarning() { _duplicateWarning.value = null }
    fun consumeMessage() { _message.value = null }

    fun save(confirmDuplicate: Boolean = false) = viewModelScope.launch {
        when (val result = coordinator.savePreview(confirmDuplicate)) {
            is SavePreviewOutcome.Saved -> _savedId.value = result.bookId
            is SavePreviewOutcome.DuplicateWarning -> _duplicateWarning.value = result.ids
            is SavePreviewOutcome.Error -> _message.value = result.message
        }
    }

    fun pickCover(uri: Uri) = viewModelScope.launch {
        val saved = coverStorage.saveFromUri(uri)
        val draft = preview.value?.draft
        if (saved != null && draft != null) coordinator.updateDraft(draft.copy(coverFile = saved, coverRemoteUrl = null))
        else _message.value = "Не удалось прочитать изображение. Поддерживаются JPG, PNG, GIF и WebP до 8 МБ"
    }

    fun removeCover() {
        preview.value?.draft?.let { coordinator.updateDraft(it.copy(coverFile = null, coverRemoteUrl = null)) }
    }

    fun startBatch(uris: List<Uri>) = coordinator.startBatch(uris)
    fun toggleBatch(index: Int) = coordinator.toggleBatchItem(index)
    fun setAllBatch(include: Boolean) = coordinator.setAllBatch(include)
    fun saveBatch() = coordinator.saveBatch()
    fun resetBatch() = coordinator.resetBatch()
    fun cancelBatch() = coordinator.cancelBatch()
    fun prepareSingle(uri: Uri, onReady: (Boolean) -> Unit) = viewModelScope.launch {
        val ok = coordinator.prepareFromUri(uri)
        onReady(ok)
    }
}

fun importFailureText(failure: ImportFailure): String = when (failure) {
    ImportFailure.EMPTY_FILE -> "Файл пуст."
    ImportFailure.FILE_TOO_LARGE -> "Файл превышает безопасный лимит (40 МБ для архива и 32 МБ для XML)."
    ImportFailure.ARCHIVE_CORRUPTED -> "ZIP-архив повреждён или имеет неверную структуру."
    ImportFailure.ARCHIVE_UNSAFE -> "Архив отклонён: недопустимые пути или слишком много вложений."
    ImportFailure.ARCHIVE_NO_FB2 -> "В ZIP-архиве не найден файл FB2."
    ImportFailure.UNSUPPORTED_ENCODING -> "Кодировка XML не поддерживается. Попробуйте пересохранить FB2 в UTF-8 или Windows-1251."
    ImportFailure.INVALID_XML -> "Файл не является корректным XML. Возможно, он повреждён или содержит небезопасные инструкции DTD."
    ImportFailure.INVALID_FB2 -> "В файле нет обязательной структуры FictionBook (title-info / название)."
    ImportFailure.UNSUPPORTED_FORMAT -> "Формат не поддерживается. Импортируйте FB2 или FB2.ZIP; EPUB пока только запланирован архитектурой импортёров."
    ImportFailure.READ_ERROR -> "Не удалось открыть документ. Проверьте разрешение на чтение и повторите выбор файла."
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ImportPreviewScreen(
    onBack: () -> Unit,
    onSaved: (Long) -> Unit,
    viewModel: ImportViewModel = hiltViewModel(),
) {
    val p = DiaryTheme.palette
    val preview by viewModel.preview.collectAsStateWithLifecycle()
    val savedId by viewModel.savedId.collectAsStateWithLifecycle()
    val duplicateWarning by viewModel.duplicateWarning.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    LaunchedEffect(savedId) {
        savedId?.let { viewModel.consumeSaved(); onSaved(it) }
    }
    if (preview == null) {
        Box(Modifier.fillMaxSize().background(p.background).statusBarsPadding(), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                CircularProgressIndicator(color = p.green)
                Spacer(Modifier.height(10.dp))
                Text("Подготавливаем карточку…", color = p.inkSoft, fontFamily = Manrope)
            }
        }
        return
    }
    val data = preview!!
    val importError = data.warnings.firstOrNull()?.takeIf { it.startsWith("IMPORT_ERROR:") }
    val networkSources = setOf(
        SourceType.AUTHOR_TODAY, SourceType.SEARCHFLOOR, SourceType.LITMIR,
        SourceType.LITNET, SourceType.ROYALLIB, SourceType.FLIBUSTA, SourceType.FANTASY_WORLDS,
    )
    if (importError != null || (data.draft.title.isBlank() && !data.editing && data.baseSource != SourceType.MANUAL && data.baseSource !in networkSources)) {
        val failure = importError?.substringAfter(':')?.let { runCatching { ImportFailure.valueOf(it) }.getOrNull() }
        ImportFailureScreen(
            message = failure?.let(::importFailureText) ?: "Не удалось получить метаданные книги.",
            fileName = data.sourceName,
            onBack = { viewModel.clearPreview(); onBack() },
        )
        return
    }
    Column(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(p.background, p.background, p.backgroundWarm))).statusBarsPadding()) {
        DiaryTopBar(
            title = when {
                data.editing -> "Редактирование"
                data.existingBookId != null -> "Дополнить книгу"
                data.baseSource == SourceType.FB2 -> "Импорт из FB2"
                else -> "Информация о книге"
            },
            onBack = {
                if (data.editing) viewModel.setEditing(false) else { viewModel.clearPreview(); onBack() }
            },
            actions = {
                if (!data.editing) {
                    TextButton(onClick = { viewModel.clearPreview(); onBack() }) {
                        Text("Отмена", color = p.inkSoft, fontFamily = Manrope, fontWeight = FontWeight.Medium, fontSize = 12.sp)
                    }
                }
            },
        )
        if (data.editing) {
            LazyColumn(Modifier.fillMaxWidth().weight(1f), contentPadding = PaddingValues(horizontal = 18.dp, vertical = 6.dp)) {
                item {
                    BookForm(
                        draft = data.draft,
                        onDraftChange = viewModel::updateDraft,
                        onPickCover = viewModel::pickCover,
                        onRemoveCover = viewModel::removeCover,
                    )
                }
            }
        } else {
            LazyColumn(Modifier.fillMaxWidth().weight(1f), contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 6.dp, bottom = 20.dp)) {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(shape = CircleShape, color = p.green, modifier = Modifier.size(30.dp)) {
                            Box(contentAlignment = Alignment.Center) { Icon(Icons.Rounded.Check, null, tint = p.onGreen, modifier = Modifier.size(19.dp)) }
                        }
                        Spacer(Modifier.width(9.dp))
                        Column {
                            Text(
                                if (data.existingBookId != null) "Найдены дополнительные сведения" else "Найдена информация о книге",
                                style = MaterialTheme.typography.titleMedium,
                                color = p.ink,
                            )
                            Text(
                                when (data.baseSource) {
                                    SourceType.FB2 -> "Прочитано из файла ${data.sourceName.removePrefix("FB2 • ")}"
                                    in networkSources -> "Открытая карточка ${data.baseSource.label()}. Проверьте данные перед сохранением."
                                    else -> data.sourceName
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = p.inkSoft,
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                }
                if (data.duplicateIds.isNotEmpty()) {
                    item {
                        DiaryCard(color = p.goldSoft, border = false, shape = RoundedCornerShape(16.dp), contentPadding = PaddingValues(12.dp)) {
                            Row(verticalAlignment = Alignment.Top) {
                                Icon(Icons.Rounded.WarningAmber, null, tint = Color(0xFF8A6325), modifier = Modifier.size(19.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Похожая книга уже есть в библиотеке. При сохранении спросим, добавить ли её ещё раз.", color = Color(0xFF664815), fontFamily = Manrope, fontSize = 11.5.sp, lineHeight = 16.sp)
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                    }
                }
                item {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                        BookCover(
                            title = data.draft.title,
                            author = data.draft.authors.firstOrNull().orEmpty(),
                            coverFile = data.draft.coverFile,
                            coverUrl = data.draft.coverRemoteUrl,
                            modifier = Modifier.width(106.dp),
                            radius = 14.dp,
                            shadow = true,
                        )
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f).padding(top = 2.dp)) {
                            Text(data.draft.title, color = p.ink, fontFamily = Lora, fontWeight = FontWeight.Bold, fontSize = 20.sp, lineHeight = 23.sp, maxLines = 4, overflow = TextOverflow.Ellipsis)
                            Spacer(Modifier.height(9.dp))
                            InfoLine(Icons.Rounded.PersonOutline, data.draft.authors.joinToString(", ").ifBlank { "Автор не указан" })
                            if (!data.draft.seriesName.isNullOrBlank()) {
                                Spacer(Modifier.height(5.dp))
                                InfoLine(Icons.Rounded.Layers, "Серия: ${data.draft.seriesName}" + (data.draft.seriesNumber?.let { " • том ${it.toCleanNumber()}" } ?: ""))
                            }
                            Spacer(Modifier.height(9.dp))
                            Surface(shape = RoundedCornerShape(50), color = p.greenPale, border = androidx.compose.foundation.BorderStroke(1.dp, p.greenSoft)) {
                                Text(
                                    "Источник: ${data.baseSource.label()}" + if (data.baseSource == SourceType.FB2) " • метаданные файла" else "",
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                                    color = p.greenDeep,
                                    fontFamily = Manrope,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 9.5.sp,
                                    lineHeight = 12.sp,
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                }
                item {
                    Text("Аннотация", style = MaterialTheme.typography.titleMedium, color = p.ink)
                    Spacer(Modifier.height(5.dp))
                    ExpandableText(
                        text = data.draft.annotation ?: "Аннотация не указана. Её можно добавить вручную или найти в интернете.",
                        empty = data.draft.annotation.isNullOrBlank(),
                    )
                    Spacer(Modifier.height(14.dp))
                }
                item {
                    Text("Жанры", style = MaterialTheme.typography.titleMedium, color = p.ink)
                    Spacer(Modifier.height(7.dp))
                    if (data.draft.genres.isEmpty()) Text("Не указаны", color = p.inkFaint, fontFamily = Manrope, fontSize = 12.sp)
                    else FlowRow(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        data.draft.genres.forEach { genre -> DiaryChip(genre, selected = false) }
                    }
                    Spacer(Modifier.height(10.dp))
                    HorizontalDivider(color = p.divider)
                }
                val infoRows = buildList {
                    data.draft.publisher?.let { add("Издательство" to it) }
                    data.draft.publicationYear?.let { add("Год публикации" to it.toString()) }
                    data.draft.isbn?.let { add("ISBN" to it) }
                    add("Формат" to data.draft.format.label())
                    data.draft.language?.let { add("Язык произведения" to it) }
                    data.draft.originalLanguage?.let { add("Язык оригинала" to it) }
                    data.draft.translators?.let { add("Переводчики" to it) }
                    data.draft.keywords?.let { add("Ключевые слова" to it) }
                    data.draft.publicationStatus?.let { add("Статус публикации" to it) }
                    data.draft.textCharacters?.let { add("Приблизительный объём" to "$it знаков (не страницы)") }
                    data.draft.sourceUrl?.let { add("Ссылка на источник" to it) }
                }
                items(infoRows.size) { index ->
                    val (label, value) = infoRows[index]
                    InfoRow(label, value)
                }
                if (data.notes.isNotEmpty() || data.warnings.isNotEmpty()) {
                    item {
                        Spacer(Modifier.height(14.dp))
                        DiaryCard(color = p.cardWarm, border = false, shape = RoundedCornerShape(18.dp), contentPadding = PaddingValues(14.dp)) {
                            Column {
                                Text("Дополнительные сведения", style = MaterialTheme.typography.titleMedium, color = p.ink)
                                Spacer(Modifier.height(7.dp))
                                data.notes.forEach { note -> Text("• $note", color = p.inkSoft, fontFamily = Manrope, fontSize = 11.5.sp, lineHeight = 17.sp, modifier = Modifier.padding(bottom = 4.dp)) }
                                data.warnings.forEach { warning -> Text(warning, color = p.terracotta, fontFamily = Manrope, fontSize = 11.5.sp, lineHeight = 17.sp, modifier = Modifier.padding(bottom = 4.dp)) }
                            }
                        }
                    }
                }
                item {
                    val missing = data.missingFields.filter { it != EnrichmentField.COVER || data.remoteCandidates.isEmpty() }
                    if (missing.isNotEmpty()) {
                        Spacer(Modifier.height(14.dp))
                        DiaryCard(color = p.goldSoft, border = false, shape = RoundedCornerShape(18.dp), contentPadding = PaddingValues(14.dp)) {
                            Column {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.Public, null, tint = p.greenDeep, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(7.dp))
                                    Text("Можно дополнить из интернета", style = MaterialTheme.typography.titleMedium, color = p.ink)
                                }
                                Spacer(Modifier.height(4.dp))
                                Text("Не хватает: ${missing.joinToString(", ") { it.labelRu() }}. Ничего не перезаписываем без вашего подтверждения.", color = Color(0xFF664815), fontFamily = Manrope, fontSize = 11.5.sp, lineHeight = 16.sp)
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    SecondaryButton(
                        text = if (data.enrichBusy) "Ищем в публичных каталогах…" else "Найти другие данные",
                        onClick = viewModel::enrichMissing,
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !data.enrichBusy,
                        icon = Icons.Rounded.Public,
                    )
                    if (data.enrichBusy) {
                        Spacer(Modifier.height(7.dp))
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 6.dp)) {
                            CircularProgressIndicator(Modifier.size(15.dp), color = p.green, strokeWidth = 2.dp)
                            Spacer(Modifier.width(8.dp))
                            Text("Читаем только публичные страницы. Это может занять несколько секунд.", color = p.inkSoft, fontSize = 10.5.sp, fontFamily = Manrope)
                        }
                    }
                    data.enrichMessage?.let { message ->
                        Spacer(Modifier.height(8.dp))
                        Text(message, color = p.inkSoft, fontSize = 11.5.sp, lineHeight = 16.sp, fontFamily = Manrope, modifier = Modifier.padding(horizontal = 5.dp))
                    }
                    data.remoteCandidates.map { it.source }.distinct().takeIf { it.isNotEmpty() }?.let { sources ->
                        Spacer(Modifier.height(8.dp))
                        Text("Проверенные источники: ${sources.joinToString(" • ") { it.label() }}", color = p.inkFaint, fontSize = 10.5.sp, fontFamily = Manrope, modifier = Modifier.padding(horizontal = 5.dp))
                    }
                }
                if (data.conflicts.isNotEmpty()) {
                    item {
                        Spacer(Modifier.height(14.dp))
                        Text("Разногласия источников", style = MaterialTheme.typography.titleMedium, color = p.ink)
                        Spacer(Modifier.height(3.dp))
                        Text("Выберите вариант для каждого поля. По умолчанию сохранён приоритет из настроек.", style = MaterialTheme.typography.bodySmall, color = p.inkSoft)
                    }
                    data.conflicts.forEach { (field, candidates) ->
                        item(key = "conflict_${field.key}") {
                            ConflictCard(field, candidates, onChoose = { viewModel.chooseCandidate(field, it) })
                        }
                    }
                }
                message?.let { error ->
                    item {
                        Spacer(Modifier.height(10.dp))
                        Text(error, color = p.danger, fontFamily = Manrope, fontSize = 12.sp)
                    }
                }
            }
        }
        Surface(color = p.card, shadowElevation = 12.dp, tonalElevation = 0.dp, modifier = Modifier.fillMaxWidth()) {
            if (data.editing) {
                Column(
                    modifier = Modifier.navigationBarsPadding().padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    SecondaryButton(
                        text = "Вернуться к просмотру",
                        onClick = { viewModel.setEditing(false) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    PrimaryButton(
                        text = "Сохранить",
                        onClick = { viewModel.save(false) },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = data.draft.title.isNotBlank() && !data.saveBusy,
                        icon = Icons.Rounded.Check,
                        loading = data.saveBusy,
                    )
                }
            } else {
                Row(
                    modifier = Modifier.navigationBarsPadding().padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SecondaryButton("Редактировать", { viewModel.setEditing(true) }, Modifier.weight(1f), icon = Icons.Rounded.Edit)
                    PrimaryButton(
                        text = "Сохранить",
                        onClick = { viewModel.save(false) },
                        modifier = Modifier.weight(1.15f),
                        enabled = data.draft.title.isNotBlank() && !data.saveBusy,
                        icon = Icons.Rounded.Check,
                        loading = data.saveBusy,
                    )
                }
            }
        }
    }
    duplicateWarning?.let { _ ->
        AlertDialog(
            onDismissRequest = viewModel::dismissDuplicateWarning,
            containerColor = p.card,
            title = { Text("Похожая книга уже есть", style = MaterialTheme.typography.headlineSmall, color = p.ink) },
            text = { Text("В библиотеке найдена книга с таким же названием или ISBN. Добавить ещё одну запись?", color = p.inkSoft, fontFamily = Manrope) },
            confirmButton = {
                TextButton(onClick = { viewModel.dismissDuplicateWarning(); viewModel.save(true) }) { Text("Добавить всё равно", color = p.green, fontWeight = FontWeight.SemiBold) }
            },
            dismissButton = { TextButton(onClick = viewModel::dismissDuplicateWarning) { Text("Не добавлять", color = p.inkSoft) } },
        )
    }
}

private fun EnrichmentField.labelRu(): String = when (this) {
    EnrichmentField.TITLE -> "название"
    EnrichmentField.AUTHORS -> "авторы"
    EnrichmentField.ANNOTATION -> "Аннотация"
    EnrichmentField.SERIES -> "серия"
    EnrichmentField.SERIES_NUMBER -> "номер тома"
    EnrichmentField.GENRES -> "жанры"
    EnrichmentField.YEAR -> "год публикации"
    EnrichmentField.PUBLISHER -> "издательство"
    EnrichmentField.ISBN -> "ISBN"
    EnrichmentField.COVER -> "обложка"
    EnrichmentField.TAGS -> "ключевые слова"
    EnrichmentField.PUBLICATION_STATUS -> "статус публикации"
}

@Composable
private fun InfoLine(icon: androidx.compose.ui.graphics.vector.ImageVector, text: String) {
    val p = DiaryTheme.palette
    Row(verticalAlignment = Alignment.Top) {
        Icon(icon, null, tint = p.inkSoft, modifier = Modifier.size(17.dp))
        Spacer(Modifier.width(6.dp))
        Text(text, color = p.inkSoft, fontFamily = Manrope, fontSize = 12.sp, lineHeight = 16.sp, modifier = Modifier.weight(1f))
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    val p = DiaryTheme.palette
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Text(label, color = p.inkSoft, fontFamily = Manrope, fontSize = 12.sp, modifier = Modifier.weight(0.42f))
        Text(value, color = p.ink, fontFamily = Manrope, fontWeight = FontWeight.Medium, fontSize = 12.sp, modifier = Modifier.weight(0.58f))
    }
    HorizontalDivider(color = p.divider)
}

@Composable
private fun ExpandableText(text: String, empty: Boolean) {
    val p = DiaryTheme.palette
    var expanded by remember { mutableStateOf(false) }
    Column {
        Text(
            text = text,
            color = if (empty) p.inkFaint else p.inkSoft,
            fontFamily = Manrope,
            fontSize = 12.5.sp,
            lineHeight = 19.sp,
            maxLines = if (expanded) Int.MAX_VALUE else 5,
            overflow = TextOverflow.Ellipsis,
        )
        if (text.length > 180) {
            Row(Modifier.padding(top = 3.dp).clickable { expanded = !expanded }, verticalAlignment = Alignment.CenterVertically) {
                Text(if (expanded) "Свернуть" else "Читать далее", color = p.green, fontFamily = Manrope, fontWeight = FontWeight.SemiBold, fontSize = 11.5.sp)
                Icon(if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, null, tint = p.green, modifier = Modifier.size(17.dp))
            }
        }
    }
}

@Composable
private fun ConflictCard(field: EnrichmentField, candidates: List<FieldCandidate>, onChoose: (FieldCandidate) -> Unit) {
    val p = DiaryTheme.palette
    DiaryCard(modifier = Modifier.padding(top = 10.dp), color = p.card, shape = RoundedCornerShape(18.dp), contentPadding = PaddingValues(13.dp)) {
        Column {
            Text(field.labelRu().replaceFirstChar { it.uppercase() }, style = MaterialTheme.typography.titleMedium, color = p.ink)
            Spacer(Modifier.height(7.dp))
            candidates.forEachIndexed { index, candidate ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = p.cardWarm,
                    border = androidx.compose.foundation.BorderStroke(1.dp, p.border),
                    modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp).clickable { onChoose(candidate) },
                ) {
                    Column(Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
                        Text(candidate.source.label(), color = p.green, fontFamily = Manrope, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        Text(candidate.value, color = p.ink, fontFamily = Manrope, fontSize = 11.5.sp, lineHeight = 16.sp, maxLines = 3, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

@Composable
private fun ImportFailureScreen(message: String, fileName: String, onBack: () -> Unit) {
    val p = DiaryTheme.palette
    Column(Modifier.fillMaxSize().background(p.background).statusBarsPadding().padding(18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        DiaryTopBar("Импорт из FB2", onBack = onBack, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.weight(1f))
        Surface(shape = CircleShape, color = p.dangerSoft, modifier = Modifier.size(84.dp)) {
            Box(contentAlignment = Alignment.Center) { Icon(Icons.Rounded.WarningAmber, null, tint = p.danger, modifier = Modifier.size(42.dp)) }
        }
        Spacer(Modifier.height(18.dp))
        Text("Не удалось импортировать файл", style = MaterialTheme.typography.headlineSmall, color = p.ink, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        Spacer(Modifier.height(8.dp))
        Text(message, style = MaterialTheme.typography.bodyLarge, color = p.inkSoft, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        if (fileName.isNotBlank()) {
            Spacer(Modifier.height(8.dp))
            Text("Файл: $fileName", style = MaterialTheme.typography.bodySmall, color = p.inkFaint)
        }
        Spacer(Modifier.weight(1f))
        PrimaryButton("Выбрать другой файл", onBack, Modifier.fillMaxWidth())
        Spacer(Modifier.height(16.dp))
    }
}
