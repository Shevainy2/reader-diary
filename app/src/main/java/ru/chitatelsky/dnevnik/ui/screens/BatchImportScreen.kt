package ru.chitatelsky.dnevnik.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import ru.chitatelsky.dnevnik.ui.i18n.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import ru.chitatelsky.dnevnik.ui.i18n.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ru.chitatelsky.dnevnik.data.importer.BatchItem
import ru.chitatelsky.dnevnik.data.importer.BatchState
import ru.chitatelsky.dnevnik.ui.components.BookCover
import ru.chitatelsky.dnevnik.ui.components.DiaryCard
import ru.chitatelsky.dnevnik.ui.components.DiaryTopBar
import ru.chitatelsky.dnevnik.ui.components.PrimaryButton
import ru.chitatelsky.dnevnik.ui.components.ProgressBar
import ru.chitatelsky.dnevnik.ui.components.SecondaryButton
import ru.chitatelsky.dnevnik.ui.components.StatusPill
import ru.chitatelsky.dnevnik.ui.theme.DiaryTheme
import ru.chitatelsky.dnevnik.ui.theme.Manrope

@Composable
fun BatchImportScreen(
    onBack: () -> Unit,
    onPickFiles: () -> Unit,
    onOpenLibrary: () -> Unit,
    viewModel: ImportViewModel = hiltViewModel(),
) {
    val p = DiaryTheme.palette
    val state by viewModel.batch.collectAsStateWithLifecycle()
    val importable = state.items.count { it.imported != null && !it.saved }
    val selected = state.items.count { it.include && !it.saved && it.imported != null }
    val errors = state.items.count { it.failure != null }
    val duplicates = state.items.count { it.isDuplicate && !it.saved }
    Column(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(p.background, p.background, p.backgroundWarm))).statusBarsPadding()) {
        DiaryTopBar("Массовый импорт FB2", onBack = {
            if (state.isImporting) viewModel.cancelBatch()
            if (!state.isSaving) viewModel.resetBatch()
            onBack()
        })
        if (state.total == 0) {
            Column(Modifier.fillMaxSize().padding(18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Spacer(Modifier.weight(1f))
                Surface(shape = CircleShape, color = p.greenPale, modifier = Modifier.size(92.dp)) {
                    Box(contentAlignment = Alignment.Center) { Icon(Icons.Rounded.CloudUpload, null, tint = p.green, modifier = Modifier.size(45.dp)) }
                }
                Spacer(Modifier.height(18.dp))
                Text("Импорт нескольких книг", style = MaterialTheme.typography.headlineMedium, color = p.ink, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                Spacer(Modifier.height(8.dp))
                Text("Выберите сразу несколько файлов FB2 или FB2.ZIP. Приложение прочитает метаданные, извлечёт встроенные обложки и проверит дубликаты. Интерфейс не блокируется.", color = p.inkSoft, fontFamily = Manrope, fontSize = 13.sp, lineHeight = 20.sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center, modifier = Modifier.padding(horizontal = 14.dp))
                Spacer(Modifier.height(22.dp))
                PrimaryButton("Выбрать файлы", onPickFiles, Modifier.fillMaxWidth(), icon = Icons.Rounded.CloudUpload)
                Spacer(Modifier.weight(1.2f))
            }
        } else {
            LazyColumn(Modifier.fillMaxWidth().weight(1f), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                item {
                    DiaryCard(color = p.card, shape = RoundedCornerShape(22.dp), contentPadding = PaddingValues(15.dp)) {
                        Column {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (state.isImporting) CircularProgressIndicator(Modifier.size(22.dp), color = p.green, strokeWidth = 2.dp)
                                else Icon(Icons.Rounded.CheckCircle, null, tint = p.green, modifier = Modifier.size(23.dp))
                                Spacer(Modifier.width(9.dp))
                                Text(
                                    if (state.isImporting) "Читаем файлы…" else if (state.isSaving) "Сохраняем выбранные книги…" else "Файлы обработаны",
                                    style = MaterialTheme.typography.titleLarge, color = p.ink, modifier = Modifier.weight(1f),
                                )
                                if (state.isImporting) {
                                    Text("Отменить", color = p.danger, fontFamily = Manrope, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { viewModel.cancelBatch() }.padding(6.dp))
                                }
                            }
                            Spacer(Modifier.height(10.dp))
                            ProgressBar(if (state.total == 0) 0f else state.processed.toFloat() / state.total, height = 8.dp)
                            Spacer(Modifier.height(7.dp))
                            Row(Modifier.fillMaxWidth()) {
                                Text("Обработано ${state.processed} из ${state.total}", color = p.inkSoft, fontFamily = Manrope, fontSize = 11.5.sp)
                                Spacer(Modifier.weight(1f))
                                Text("Найдено: ${state.items.count { it.imported != null }} • Ошибок: $errors • Дубликатов: $duplicates", color = p.inkSoft, fontFamily = Manrope, fontSize = 11.sp)
                            }
                        }
                    }
                }
                if (state.isImporting) {
                    item { Text("Можно продолжать импорт в фоне. Не закрывайте приложение до окончания обработки.", color = p.inkFaint, fontFamily = Manrope, fontSize = 11.sp, modifier = Modifier.padding(horizontal = 5.dp)) }
                }
                if (!state.isImporting && importable > 0) {
                    item {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(horizontal = 3.dp)) {
                            Text("Выбрано для сохранения: $selected из $importable", color = p.ink, fontFamily = Manrope, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, modifier = Modifier.weight(1f))
                            TextButton(onClick = { viewModel.setAllBatch(true) }, enabled = !state.isSaving) { Text("Все", color = p.green, fontSize = 12.sp) }
                            TextButton(onClick = { viewModel.setAllBatch(false) }, enabled = !state.isSaving) { Text("Ничего", color = p.inkSoft, fontSize = 12.sp) }
                        }
                    }
                }
                if (state.savedBooks > 0) {
                    item {
                        DiaryCard(color = p.greenPale, border = false, shape = RoundedCornerShape(18.dp), contentPadding = PaddingValues(14.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.CheckCircle, null, tint = p.greenDeep, modifier = Modifier.size(22.dp))
                                Spacer(Modifier.width(9.dp))
                                Column(Modifier.weight(1f)) {
                                    Text("Сохранено книг: ${state.savedBooks}", color = p.greenDeep, fontFamily = Manrope, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                                    Text("Они уже доступны в библиотеке и статистике.", color = p.greenDeep.copy(alpha = 0.75f), fontFamily = Manrope, fontSize = 11.sp)
                                }
                                Text("В библиотеку", color = p.greenDeep, fontFamily = Manrope, fontWeight = FontWeight.Bold, fontSize = 11.5.sp, modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable(onClick = onOpenLibrary).padding(7.dp))
                            }
                        }
                    }
                }
                items(state.items, key = { it.index }) { item -> BatchItemCard(item, state.isSaving, onToggle = { viewModel.toggleBatch(item.index) }) }
                if (!state.isImporting && !state.isSaving) {
                    item {
                        Spacer(Modifier.height(3.dp))
                        SecondaryButton("Добавить ещё файлы", onPickFiles, Modifier.fillMaxWidth(), icon = Icons.Rounded.CloudUpload)
                    }
                }
            }
            if (importable > 0 || state.isSaving) {
                Surface(color = p.card, shadowElevation = 12.dp, modifier = Modifier.fillMaxWidth()) {
                    Row(Modifier.navigationBarsPadding().padding(horizontal = 16.dp, vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        SecondaryButton("Очистить", {
                            if (state.isImporting) viewModel.cancelBatch()
                            if (!state.isSaving) viewModel.resetBatch()
                        }, Modifier.weight(0.8f), enabled = !state.isSaving, icon = Icons.Rounded.DeleteSweep)
                        PrimaryButton(
                            text = if (state.isSaving) "Сохраняем…" else "Сохранить выбранные ($selected)",
                            onClick = viewModel::saveBatch,
                            modifier = Modifier.weight(1.6f),
                            enabled = selected > 0 && !state.isSaving,
                            loading = state.isSaving,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BatchItemCard(item: BatchItem, saving: Boolean, onToggle: () -> Unit) {
    val p = DiaryTheme.palette
    val imported = item.imported
    DiaryCard(
        color = when { item.saved -> p.greenPale.copy(alpha = 0.55f); item.isDuplicate && !item.saved -> p.goldSoft.copy(alpha = 0.55f); else -> p.card },
        shape = RoundedCornerShape(18.dp),
        contentPadding = PaddingValues(10.dp),
        onClick = if (imported != null && !item.saved && !saving) onToggle else null,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (imported != null) {
                Checkbox(
                    checked = item.include || item.saved,
                    onCheckedChange = { if (!item.saved && !saving) onToggle() },
                    enabled = !item.saved && !saving,
                    colors = CheckboxDefaults.colors(checkedColor = p.green, checkmarkColor = p.onGreen, uncheckedColor = p.border),
                )
            } else {
                Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.WarningAmber, null, tint = p.danger, modifier = Modifier.size(25.dp))
                }
            }
            if (imported != null) {
                BookCover(
                    title = imported.draft.title,
                    author = imported.draft.authors.firstOrNull().orEmpty(),
                    modifier = Modifier.width(50.dp),
                    radius = 7.dp,
                    aspectRatio = 0.667f,
                )
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(imported.draft.title, color = p.ink, fontFamily = Manrope, fontWeight = FontWeight.SemiBold, fontSize = 12.5.sp, lineHeight = 16.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(imported.draft.authors.joinToString(", ").ifBlank { "Автор не указан" }, color = p.inkSoft, fontFamily = Manrope, fontSize = 10.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Spacer(Modifier.height(4.dp))
                    if (item.saved) {
                        Text("Сохранено", color = p.greenDeep, fontFamily = Manrope, fontWeight = FontWeight.SemiBold, fontSize = 10.sp)
                    } else if (item.isDuplicate) {
                        Text("Похожая книга уже есть — по умолчанию пропущена", color = Color(0xFF806021), fontFamily = Manrope, fontWeight = FontWeight.Medium, fontSize = 9.5.sp, lineHeight = 13.sp)
                    } else {
                        StatusPill(ru.chitatelsky.dnevnik.data.model.ReadingStatus.WANT, compact = true)
                    }
                }
            } else {
                Column(Modifier.weight(1f)) {
                    Text(item.fileName, color = p.ink, fontFamily = Manrope, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Spacer(Modifier.height(2.dp))
                    Text("Ошибка: ${item.failure?.let(::importFailureText) ?: "не удалось обработать файл"}", color = p.danger, fontFamily = Manrope, fontSize = 10.5.sp, lineHeight = 14.sp, maxLines = 3, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}
