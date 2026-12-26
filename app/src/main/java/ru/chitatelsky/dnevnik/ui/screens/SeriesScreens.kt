package ru.chitatelsky.dnevnik.ui.screens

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.CollectionsBookmark
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material3.AlertDialog
import ru.chitatelsky.dnevnik.ui.i18n.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import ru.chitatelsky.dnevnik.ui.i18n.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import ru.chitatelsky.dnevnik.data.db.SeriesBookRow
import ru.chitatelsky.dnevnik.ui.components.BookCover
import ru.chitatelsky.dnevnik.ui.components.DiaryCard
import ru.chitatelsky.dnevnik.ui.components.DiaryChip
import ru.chitatelsky.dnevnik.ui.components.DiaryTextField
import ru.chitatelsky.dnevnik.ui.components.DiaryTopBar
import ru.chitatelsky.dnevnik.ui.components.EmptyState
import ru.chitatelsky.dnevnik.ui.components.PrimaryButton
import ru.chitatelsky.dnevnik.ui.components.ProgressBar
import ru.chitatelsky.dnevnik.ui.components.SecondaryButton
import ru.chitatelsky.dnevnik.ui.components.StatusPill
import ru.chitatelsky.dnevnik.ui.components.label
import ru.chitatelsky.dnevnik.ui.components.toCleanNumber
import ru.chitatelsky.dnevnik.ui.theme.DiaryTheme
import ru.chitatelsky.dnevnik.ui.theme.Lora
import ru.chitatelsky.dnevnik.ui.theme.Manrope
import ru.chitatelsky.dnevnik.ui.viewmodels.SeriesDetailViewModel
import ru.chitatelsky.dnevnik.ui.viewmodels.SeriesListViewModel

@Composable
fun SeriesListScreen(
    onBack: () -> Unit,
    onSeriesClick: (Long) -> Unit,
    viewModel: SeriesListViewModel = hiltViewModel(),
) {
    val p = DiaryTheme.palette
    val series by viewModel.series.collectAsStateWithLifecycle()
    Column(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(p.background, p.background, p.backgroundWarm))).statusBarsPadding()) {
        DiaryTopBar("Книжные серии", onBack = onBack, subtitle = "Порядок томов и чтение по порядку")
        if (series.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                EmptyState(Icons.Rounded.CollectionsBookmark, "Серий пока нет", "Укажите серию и номер тома в карточке книги — серия появится здесь автоматически. Состав серии в библиотеке всегда виден точно, а известное число томов — только если вы его указали.")
            }
            return@Column
        }
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 28.dp), verticalArrangement = Arrangement.spacedBy(11.dp)) {
            item {
                Text("Состав серии отображается по вашей библиотеке. Если известное число томов не указано, приложение честно отмечает, что информация о серии может быть неполной.", color = p.inkSoft, fontFamily = Manrope, fontSize = 11.5.sp, lineHeight = 17.sp, modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp))
            }
            items(series, key = { it.summary.series.id }) { item ->
                val s = item.summary
                DiaryCard(onClick = { onSeriesClick(s.series.id) }, shape = RoundedCornerShape(21.dp), contentPadding = PaddingValues(14.dp)) {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Surface(shape = RoundedCornerShape(13.dp), color = p.greenPale, modifier = Modifier.size(42.dp)) {
                                Box(contentAlignment = Alignment.Center) { Icon(Icons.Rounded.CollectionsBookmark, null, tint = p.green, modifier = Modifier.size(22.dp)) }
                            }
                            Spacer(Modifier.width(11.dp))
                            Column(Modifier.weight(1f)) {
                                Text(s.series.name, color = p.ink, fontFamily = Lora, fontWeight = FontWeight.Bold, fontSize = 17.sp, lineHeight = 21.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                Text(item.authors.joinToString(", ").ifBlank { "Авторы не указаны" }, color = p.inkSoft, fontFamily = Manrope, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            Icon(Icons.Rounded.ChevronRight, null, tint = p.inkFaint)
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            DiaryChip("В библиотеке: ${s.ownedCount}")
                            DiaryChip("Прочитано: ${s.readCount} из ${s.ownedCount}")
                            if (s.series.isCompleted) DiaryChip("Завершена", selected = true)
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            ProgressBar(if (s.ownedCount == 0) 0f else s.readCount.toFloat() / s.ownedCount, Modifier.weight(1f), height = 6.dp)
                            Spacer(Modifier.width(9.dp))
                            Text(s.series.totalVolumes?.let { "Томов: ${s.ownedCount} из $it" } ?: "Известное число томов не указано", color = p.inkSoft, fontFamily = Manrope, fontSize = 10.5.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SeriesDetailScreen(
    onBack: () -> Unit,
    onBookClick: (Long) -> Unit,
    onSearchSeries: (String) -> Unit,
    viewModel: SeriesDetailViewModel = hiltViewModel(),
) {
    val p = DiaryTheme.palette
    val state by viewModel.state.collectAsStateWithLifecycle()
    val series = state.series
    var showTotalDialog by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(p.background, p.background, p.backgroundWarm))).statusBarsPadding()) {
        DiaryTopBar("Книжная серия", onBack = onBack, subtitle = series?.name)
        if (series == null) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text("Серия не найдена", color = p.inkSoft, fontFamily = Manrope) }
            return@Column
        }
        val books = state.books
        val authors = books.flatMap { it.authorsText.orEmpty().split(", ") }.map { it.trim() }.filter { it.isNotBlank() }.distinct()
        val readCount = books.count { it.book.status == ru.chitatelsky.dnevnik.data.model.ReadingStatus.READ }
        val knownNumbers = books.mapNotNull { it.book.seriesNumber?.toInt() }.toSet()
        val total = series.totalVolumes
        val missing = if (total != null && knownNumbers.isNotEmpty()) (1..total).filter { it !in knownNumbers } else emptyList()
        LazyColumn(Modifier.fillMaxWidth().weight(1f), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 28.dp), verticalArrangement = Arrangement.spacedBy(11.dp)) {
            item {
                DiaryCard(shape = RoundedCornerShape(24.dp), contentPadding = PaddingValues(16.dp)) {
                    Column {
                        Text(series.name, color = p.ink, fontFamily = Lora, fontWeight = FontWeight.Bold, fontSize = 23.sp, lineHeight = 27.sp)
                        Spacer(Modifier.height(4.dp))
                        Text(authors.joinToString(", ").ifBlank { "Авторы не указаны" }, color = p.inkSoft, fontFamily = Manrope, fontSize = 12.sp)
                        Spacer(Modifier.height(12.dp))
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                            DiaryChip("В библиотеке: ${books.size}")
                            DiaryChip("Прочитано: $readCount")
                        }
                        Spacer(Modifier.height(11.dp))
                        ProgressBar(if (books.isEmpty()) 0f else readCount.toFloat() / books.size, height = 7.dp)
                        Spacer(Modifier.height(12.dp))
                        Surface(shape = RoundedCornerShape(14.dp), color = p.cardWarm) {
                            Text(
                                when {
                                    total == null -> "Информация о серии неполная: известное число томов не указано. Ниже — все книги серии, которые есть в вашей библиотеке."
                                    missing.isNotEmpty() -> "В библиотеке не хватает томов: ${missing.joinToString(", ")}. Состав серии может быть неполным."
                                    else -> "В библиотеке собраны все известные тома серии (${books.size} из $total)."
                                },
                                color = p.inkSoft, fontFamily = Manrope, fontSize = 11.5.sp, lineHeight = 17.sp, modifier = Modifier.padding(horizontal = 11.dp, vertical = 9.dp),
                            )
                        }
                        Spacer(Modifier.height(12.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("Серия завершена", color = p.ink, fontFamily = Manrope, fontWeight = FontWeight.SemiBold, fontSize = 12.5.sp)
                                Text("Отметьте, если все запланированные тома уже вышли", color = p.inkSoft, fontFamily = Manrope, fontSize = 10.5.sp)
                            }
                            Switch(
                                checked = series.isCompleted,
                                onCheckedChange = { viewModel.updateMeta(series.totalVolumes, it) },
                                colors = SwitchDefaults.colors(checkedThumbColor = p.onGreen, checkedTrackColor = p.green, uncheckedThumbColor = p.inkSoft, uncheckedTrackColor = p.cardWarm, uncheckedBorderColor = p.border),
                            )
                        }
                        Spacer(Modifier.height(9.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                            SecondaryButton("Указать число томов", { showTotalDialog = true }, Modifier.weight(1f), icon = Icons.Rounded.Edit)
                            PrimaryButton("Искать продолжение", { onSearchSeries(series.name) }, Modifier.weight(1.2f), icon = Icons.Rounded.Public)
                        }
                    }
                }
            }
            item {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(start = 3.dp, end = 3.dp, top = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("ТОМЫ В БИБЛИОТЕКЕ", color = p.inkSoft, fontFamily = Manrope, fontWeight = FontWeight.Bold, fontSize = 10.sp, letterSpacing = 0.9.sp)
                    Spacer(Modifier.weight(1f))
                    Surface(shape = RoundedCornerShape(50), color = p.greenPale) {
                        Text(
                            books.size.toString(), color = p.greenDeep, fontFamily = Manrope,
                            fontWeight = FontWeight.Bold, fontSize = 11.sp,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 2.dp),
                        )
                    }
                }
            }
            if (books.isEmpty()) {
                item { Text("В этой серии пока нет книг.", color = p.inkSoft, fontFamily = Manrope, fontSize = 12.sp, modifier = Modifier.padding(8.dp)) }
            }
            items(books, key = { it.book.id }) { row ->
                SeriesBookCard(row, onClick = { onBookClick(row.book.id) })
            }
        }
    }
    if (showTotalDialog && series != null) {
        var text by remember(series.totalVolumes) { mutableStateOf(series.totalVolumes?.toString().orEmpty()) }
        AlertDialog(
            onDismissRequest = { showTotalDialog = false }, containerColor = p.card,
            title = { Text("Сколько томов в серии?", style = MaterialTheme.typography.headlineSmall, color = p.ink) },
            text = {
                Column {
                    DiaryTextField(text, { text = it.filter(Char::isDigit).take(6) }, "Известное число томов", placeholder = "Оставьте пустым, если неизвестно")
                    Spacer(Modifier.height(7.dp))
                    Text("Указывайте только известное вам значение. Приложение не будет придумывать недостающие тома.", color = p.inkSoft, fontFamily = Manrope, fontSize = 11.sp, lineHeight = 15.sp)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val value = text.toIntOrNull()
                    if (text.isNotBlank() && (value == null || value <= 0)) return@TextButton
                    viewModel.updateMeta(value, series.isCompleted); showTotalDialog = false
                }) { Text("Сохранить", color = p.green, fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { showTotalDialog = false }) { Text("Отмена", color = p.inkSoft) } },
        )
    }
}

@Composable
private fun SeriesBookCard(row: SeriesBookRow, onClick: () -> Unit) {
    val p = DiaryTheme.palette
    val b = row.book
    DiaryCard(onClick = onClick, shape = RoundedCornerShape(19.dp), contentPadding = PaddingValues(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            BookCover(title = b.title, author = row.authorsText.orEmpty(), coverFile = b.coverFile, coverUrl = b.coverRemoteUrl, modifier = Modifier.width(48.dp), radius = 8.dp, shadow = true)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(b.title, color = p.ink, fontFamily = Manrope, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, lineHeight = 17.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        row.authorsText.orEmpty().ifBlank { "Автор не указан" }, color = p.inkSoft, fontFamily = Manrope,
                        fontSize = 10.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
                    )
                    b.seriesNumber?.let { number ->
                        Spacer(Modifier.width(6.dp))
                        Text("том ${number.toCleanNumber()}", color = p.green, fontFamily = Manrope, fontWeight = FontWeight.SemiBold, fontSize = 10.sp)
                    }
                }
                Spacer(Modifier.height(5.dp))
                StatusPill(b.status, compact = true)
            }
            Icon(Icons.Rounded.ChevronRight, null, tint = p.inkFaint)
        }
    }
}
