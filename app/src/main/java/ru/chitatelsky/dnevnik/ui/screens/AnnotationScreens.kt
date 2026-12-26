package ru.chitatelsky.dnevnik.ui.screens

import ru.chitatelsky.dnevnik.ui.i18n.AppTranslator

import android.content.Intent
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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FormatQuote
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Notes
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import ru.chitatelsky.dnevnik.ui.i18n.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import ru.chitatelsky.dnevnik.ui.i18n.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ru.chitatelsky.dnevnik.data.db.MetadataHistoryEntity
import ru.chitatelsky.dnevnik.data.db.NoteEntity
import ru.chitatelsky.dnevnik.data.db.QuoteEntity
import ru.chitatelsky.dnevnik.data.model.EnrichmentField
import ru.chitatelsky.dnevnik.ui.components.DiaryCard
import ru.chitatelsky.dnevnik.ui.components.DiaryChip
import ru.chitatelsky.dnevnik.ui.components.DiaryTextField
import ru.chitatelsky.dnevnik.ui.components.DiaryTopBar
import ru.chitatelsky.dnevnik.ui.components.EmptyState
import ru.chitatelsky.dnevnik.ui.components.PrimaryButton
import ru.chitatelsky.dnevnik.ui.components.RatingStars
import ru.chitatelsky.dnevnik.ui.components.SoftIconButton
import ru.chitatelsky.dnevnik.ui.components.label
import ru.chitatelsky.dnevnik.ui.theme.DiaryTheme
import ru.chitatelsky.dnevnik.ui.theme.Lora
import ru.chitatelsky.dnevnik.ui.theme.Manrope
import ru.chitatelsky.dnevnik.ui.viewmodels.AnnotationsViewModel
import ru.chitatelsky.dnevnik.ui.viewmodels.BookDetailViewModel
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private fun formatDateTime(ms: Long): String =
    DateTimeFormatter.ofPattern("d MMM yyyy, HH:mm", Locale.getDefault()).format(Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()))

@Composable
fun NotesScreen(onBack: () -> Unit, viewModel: AnnotationsViewModel = hiltViewModel()) {
    val p = DiaryTheme.palette
    val notes by viewModel.notes.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val i18nContext = LocalContext.current
    val showLocalizedMessage: suspend (String) -> Unit = { snackbar.showSnackbar(AppTranslator.translate(i18nContext, it)) }
    var editing by remember { mutableStateOf<NoteEntity?>(null) }
    var showEditor by remember { mutableStateOf(false) }
    val startAdd = { editing = null; showEditor = true }
    LaunchedEffect(Unit) { viewModel.messages.collect { showLocalizedMessage(it) } }
    Box(Modifier.fillMaxSize().background(p.background).statusBarsPadding()) {
        Column(Modifier.fillMaxSize()) {
            DiaryTopBar("Заметки", onBack = onBack, subtitle = "Мысли, страницы и главы")
            if (notes.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    EmptyState(Icons.Rounded.Notes, "Заметок пока нет", "Записывайте важные мысли и указывайте страницу или главу — всё останется на устройстве.", actionLabel = "Добавить заметку", onAction = startAdd)
                }
            } else {
                LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 100.dp), verticalArrangement = Arrangement.spacedBy(11.dp)) {
                    items(notes, key = { it.id }) { note ->
                        NoteCard(note, onEdit = { editing = note; showEditor = true }, onDelete = { viewModel.deleteNote(note) })
                    }
                }
            }
        }
        FloatingActionButton(
            onClick = startAdd, shape = CircleShape, containerColor = p.green, contentColor = p.onGreen,
            modifier = Modifier.align(Alignment.BottomEnd).navigationBarsPadding().padding(end = 20.dp, bottom = 18.dp),
        ) { Icon(Icons.Rounded.Add, "Добавить заметку") }
        SnackbarHost(snackbar, modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 80.dp))
    }
    if (showEditor) {
        NoteDialog(note = editing, onDismiss = { showEditor = false }, onSave = { text, page, chapter ->
            viewModel.saveNote(editing?.id ?: 0, text, page, chapter)
            showEditor = false
        })
    }
}

@Composable
private fun NoteCard(note: NoteEntity, onEdit: () -> Unit, onDelete: () -> Unit) {
    val p = DiaryTheme.palette
    DiaryCard(color = p.card, shape = RoundedCornerShape(20.dp), contentPadding = PaddingValues(14.dp)) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Notes, null, tint = p.green, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                if (note.chapter != null || note.page != null) {
                    if (!note.chapter.isNullOrBlank()) DiaryChip(note.chapter, modifier = Modifier.padding(end = 6.dp))
                    if (note.page != null) DiaryChip("Стр. ${note.page}")
                } else Text("Заметка", color = p.inkSoft, fontFamily = Manrope, fontWeight = FontWeight.SemiBold, fontSize = 11.sp)
                Spacer(Modifier.weight(1f))
                SoftIconButton(Icons.Rounded.Edit, "Редактировать заметку", onEdit, modifier = Modifier.size(34.dp), tint = p.green)
                SoftIconButton(Icons.Rounded.DeleteOutline, "Удалить заметку", onDelete, modifier = Modifier.size(34.dp), tint = p.inkSoft)
            }
            Spacer(Modifier.height(8.dp))
            Text(note.text, color = p.ink, fontFamily = Manrope, fontSize = 14.sp, lineHeight = 21.sp)
            Spacer(Modifier.height(8.dp))
            Text(formatDateTime(note.createdAt) + if (note.updatedAt > note.createdAt + 1000) " • изменено" else "", color = p.inkFaint, fontFamily = Manrope, fontSize = 10.sp)
        }
    }
}

@Composable
private fun NoteDialog(note: NoteEntity?, onDismiss: () -> Unit, onSave: (String, Int?, String?) -> Unit) {
    val p = DiaryTheme.palette
    var text by remember(note) { mutableStateOf(note?.text.orEmpty()) }
    var page by remember(note) { mutableStateOf(note?.page?.toString().orEmpty()) }
    var chapter by remember(note) { mutableStateOf(note?.chapter.orEmpty()) }
    var error by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss, containerColor = p.card,
        title = { Text(if (note == null) "Новая заметка" else "Редактировать заметку", style = MaterialTheme.typography.headlineSmall, color = p.ink) },
        text = {
            Column {
                DiaryTextField(text, { text = it.take(10_000); error = null }, "Текст заметки", singleLine = false, minLines = 4)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DiaryTextField(page, { page = it.filter(Char::isDigit).take(6) }, "Страница", modifier = Modifier.weight(0.8f), keyboardType = KeyboardType.Number)
                    DiaryTextField(chapter, { chapter = it.take(150) }, "Глава", modifier = Modifier.weight(1.2f))
                }
                error?.let { Spacer(Modifier.height(6.dp)); Text(it, color = p.danger, fontFamily = Manrope, fontSize = 11.5.sp) }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (text.isBlank()) error = "Введите текст заметки" else onSave(text, page.toIntOrNull(), chapter.ifBlank { null })
            }) { Text("Сохранить", color = p.green, fontWeight = FontWeight.Bold) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена", color = p.inkSoft) } },
    )
}

@Composable
fun QuotesScreen(onBack: () -> Unit, viewModel: AnnotationsViewModel = hiltViewModel()) {
    val p = DiaryTheme.palette
    val quotes by viewModel.quotes.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val i18nContext = LocalContext.current
    val showLocalizedMessage: suspend (String) -> Unit = { snackbar.showSnackbar(AppTranslator.translate(i18nContext, it)) }
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    var editing by remember { mutableStateOf<QuoteEntity?>(null) }
    var showEditor by remember { mutableStateOf(false) }
    val startAdd = { editing = null; showEditor = true }
    LaunchedEffect(Unit) { viewModel.messages.collect { showLocalizedMessage(it) } }
    Box(Modifier.fillMaxSize().background(p.background).statusBarsPadding()) {
        Column(Modifier.fillMaxSize()) {
            DiaryTopBar("Цитаты", onBack = onBack, subtitle = "Любимые фразы из книг")
            if (quotes.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    EmptyState(Icons.Rounded.FormatQuote, "Цитат пока нет", "Сохраняйте яркие фразы. Их можно редактировать, копировать и отправлять через меню «Поделиться».", actionLabel = "Добавить цитату", onAction = startAdd)
                }
            } else {
                LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 100.dp), verticalArrangement = Arrangement.spacedBy(11.dp)) {
                    items(quotes, key = { it.id }) { quote ->
                        QuoteCard(
                            quote = quote,
                            onEdit = { editing = quote; showEditor = true },
                            onDelete = { viewModel.deleteQuote(quote) },
                            onCopy = {
                                clipboard.setText(AnnotatedString(quote.text))
                                scope.launch { showLocalizedMessage("Цитата скопирована") }
                            },
                            onShare = {
                                runCatching {
                                    context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"; putExtra(Intent.EXTRA_TEXT, "«${quote.text}»")
                                    }, "Поделиться цитатой"))
                                }
                            },
                        )
                    }
                }
            }
        }
        FloatingActionButton(
            onClick = startAdd, shape = CircleShape, containerColor = p.green, contentColor = p.onGreen,
            modifier = Modifier.align(Alignment.BottomEnd).navigationBarsPadding().padding(end = 20.dp, bottom = 18.dp),
        ) { Icon(Icons.Rounded.Add, "Добавить цитату") }
        SnackbarHost(snackbar, modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 80.dp))
    }
    if (showEditor) {
        QuoteDialog(quote = editing, onDismiss = { showEditor = false }, onSave = { text, page, chapter ->
            viewModel.saveQuote(editing?.id ?: 0, text, page, chapter)
            showEditor = false
        })
    }
}

@Composable
private fun QuoteCard(quote: QuoteEntity, onEdit: () -> Unit, onDelete: () -> Unit, onCopy: () -> Unit, onShare: () -> Unit) {
    val p = DiaryTheme.palette
    DiaryCard(color = p.card, shape = RoundedCornerShape(20.dp), contentPadding = PaddingValues(14.dp)) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("“", color = p.gold, fontFamily = Lora, fontWeight = FontWeight.Bold, fontSize = 34.sp, lineHeight = 30.sp)
                Spacer(Modifier.width(5.dp))
                if (quote.chapter != null || quote.page != null) {
                    if (!quote.chapter.isNullOrBlank()) DiaryChip(quote.chapter, modifier = Modifier.padding(end = 6.dp))
                    if (quote.page != null) DiaryChip("Стр. ${quote.page}")
                }
                Spacer(Modifier.weight(1f))
                SoftIconButton(Icons.Rounded.ContentCopy, "Скопировать цитату", onCopy, modifier = Modifier.size(34.dp), tint = p.green)
                SoftIconButton(Icons.Rounded.Share, "Поделиться цитатой", onShare, modifier = Modifier.size(34.dp), tint = p.green)
            }
            Text(quote.text, color = p.ink, fontFamily = Lora, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, lineHeight = 23.sp, modifier = Modifier.padding(top = 4.dp))
            Spacer(Modifier.height(9.dp))
            HorizontalDivider(color = p.divider)
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(formatDateTime(quote.createdAt), color = p.inkFaint, fontFamily = Manrope, fontSize = 10.sp, modifier = Modifier.weight(1f))
                SoftIconButton(Icons.Rounded.Edit, "Редактировать цитату", onEdit, modifier = Modifier.size(32.dp), tint = p.inkSoft)
                SoftIconButton(Icons.Rounded.DeleteOutline, "Удалить цитату", onDelete, modifier = Modifier.size(32.dp), tint = p.inkSoft)
            }
        }
    }
}

@Composable
private fun QuoteDialog(quote: QuoteEntity?, onDismiss: () -> Unit, onSave: (String, Int?, String?) -> Unit) {
    val p = DiaryTheme.palette
    var text by remember(quote) { mutableStateOf(quote?.text.orEmpty()) }
    var page by remember(quote) { mutableStateOf(quote?.page?.toString().orEmpty()) }
    var chapter by remember(quote) { mutableStateOf(quote?.chapter.orEmpty()) }
    var error by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss, containerColor = p.card,
        title = { Text(if (quote == null) "Новая цитата" else "Редактировать цитату", style = MaterialTheme.typography.headlineSmall, color = p.ink) },
        text = {
            Column {
                DiaryTextField(text, { text = it.take(10_000); error = null }, "Текст цитаты", singleLine = false, minLines = 4)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DiaryTextField(page, { page = it.filter(Char::isDigit).take(6) }, "Страница", modifier = Modifier.weight(0.8f), keyboardType = KeyboardType.Number)
                    DiaryTextField(chapter, { chapter = it.take(150) }, "Глава", modifier = Modifier.weight(1.2f))
                }
                error?.let { Spacer(Modifier.height(6.dp)); Text(it, color = p.danger, fontFamily = Manrope, fontSize = 11.5.sp) }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (text.isBlank()) error = "Введите текст цитаты" else onSave(text, page.toIntOrNull(), chapter.ifBlank { null })
            }) { Text("Сохранить", color = p.green, fontWeight = FontWeight.Bold) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена", color = p.inkSoft) } },
    )
}

@Composable
fun ReviewScreen(onBack: () -> Unit, viewModel: AnnotationsViewModel = hiltViewModel()) {
    val p = DiaryTheme.palette
    val reviews by viewModel.reviews.collectAsStateWithLifecycle()
    val latest = reviews.firstOrNull()
    val snackbar = remember { SnackbarHostState() }
    val i18nContext = LocalContext.current
    val showLocalizedMessage: suspend (String) -> Unit = { snackbar.showSnackbar(AppTranslator.translate(i18nContext, it)) }
    var text by remember { mutableStateOf("") }
    var rating by remember { mutableStateOf(0) }
    var loadedKey by remember { mutableStateOf<Long?>(null) }
    LaunchedEffect(latest) {
        if (loadedKey != (latest?.updatedAt ?: 0L)) {
            text = latest?.text.orEmpty()
            rating = latest?.rating ?: 0
            loadedKey = latest?.updatedAt ?: 0L
        }
    }
    LaunchedEffect(Unit) { viewModel.messages.collect { showLocalizedMessage(it) } }
    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(p.background, p.backgroundWarm))).statusBarsPadding()) {
        Column(Modifier.fillMaxSize()) {
            DiaryTopBar("Мой отзыв", onBack = onBack, subtitle = "Личное впечатление и оценка")
            Column(Modifier.fillMaxWidth().weight(1f).padding(horizontal = 18.dp).padding(top = 10.dp)) {
                DiaryCard(color = p.card, shape = RoundedCornerShape(22.dp), contentPadding = PaddingValues(16.dp)) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Ваша оценка", color = p.inkSoft, fontFamily = Manrope, fontWeight = FontWeight.Medium, fontSize = 12.sp)
                        Spacer(Modifier.height(3.dp))
                        RatingStars(rating.takeIf { it in 1..5 }, starSize = 32.dp, onChange = { rating = if (it in 1..5) it else 0 })
                        Text(
                            when (rating) { 0 -> "Нажмите на звёзды"; 1 -> "Не моё"; 2 -> "Есть к чему придраться"; 3 -> "Неплохо"; 4 -> "Очень хорошо"; else -> "Великолепно!" },
                            color = p.inkSoft, fontFamily = Manrope, fontSize = 11.5.sp,
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                DiaryTextField(
                    text, { text = it.take(5000) },
                    label = "Текст отзыва", placeholder = "Что запомнилось? Кому порекомендуете книгу?",
                    singleLine = false, minLines = 7, modifier = Modifier.weight(1f),
                )
                if (latest != null) {
                    Spacer(Modifier.height(6.dp))
                    Text("Написан ${formatDateTime(latest.createdAt)}" + if (latest.updatedAt > latest.createdAt + 1000) " • изменён ${formatDateTime(latest.updatedAt)}" else "", color = p.inkFaint, fontFamily = Manrope, fontSize = 10.5.sp)
                }
                Spacer(Modifier.height(12.dp))
                PrimaryButton(
                    "Сохранить отзыв", { viewModel.saveReview(text, rating.takeIf { it in 1..5 }) }, Modifier.fillMaxWidth(), icon = Icons.Rounded.Save,
                )
                if (latest != null && text.isNotBlank()) {
                    Spacer(Modifier.height(7.dp))
                    TextButton(onClick = { text = ""; viewModel.saveReview("", null) }, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                        Text("Удалить отзыв", color = p.danger, fontFamily = Manrope, fontWeight = FontWeight.Medium, fontSize = 12.sp)
                    }
                }
                Spacer(Modifier.height(12.dp))
            }
        }
        SnackbarHost(snackbar, modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 16.dp))
    }
}

@Composable
fun ProgressHistoryScreen(onBack: () -> Unit, viewModel: BookDetailViewModel = hiltViewModel()) {
    val p = DiaryTheme.palette
    val state by viewModel.state.collectAsStateWithLifecycle()
    val details = state.details
    LazyColumn(Modifier.fillMaxSize().background(p.background).statusBarsPadding(), contentPadding = PaddingValues(bottom = 30.dp)) {
        item { DiaryTopBar("История чтения", onBack = onBack, subtitle = details?.book?.title) }
        if (state.sessions.isEmpty()) {
            item { EmptyState(Icons.Rounded.History, "История пока пуста", "Начните читать книгу и обновляйте прогресс — здесь появятся сеансы и все изменения страницы.") }
        } else {
            item {
                Text("СЕАНСЫ ЧТЕНИЯ", color = p.inkSoft, fontFamily = Manrope, fontWeight = FontWeight.Bold, fontSize = 10.sp, letterSpacing = 0.8.sp, modifier = Modifier.padding(start = 18.dp, top = 8.dp, bottom = 8.dp))
            }
            items(state.sessions, key = { it.id }) { session ->
                DiaryCard(modifier = Modifier.padding(horizontal = 16.dp, vertical = 5.dp), shape = RoundedCornerShape(18.dp), contentPadding = PaddingValues(13.dp)) {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(if (session.kind == ru.chitatelsky.dnevnik.data.model.ReadingKind.REREAD) "Повторное чтение" else "Первое чтение", color = p.ink, fontFamily = Manrope, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, modifier = Modifier.weight(1f))
                            Text(if (session.finishedAt == null) "Сейчас читается" else "Завершён", color = if (session.finishedAt == null) p.green else p.inkSoft, fontFamily = Manrope, fontWeight = FontWeight.Medium, fontSize = 10.5.sp)
                        }
                        Spacer(Modifier.height(5.dp))
                        Text("Начат: ${formatDateTime(session.startedAt)}", color = p.inkSoft, fontFamily = Manrope, fontSize = 11.5.sp)
                        session.finishedAt?.let { Text("Завершён: ${formatDateTime(it)}", color = p.inkSoft, fontFamily = Manrope, fontSize = 11.5.sp) }
                        Text("Прочитано страниц: ${session.pagesRead}" + (session.endPage?.let { " • до стр. $it" } ?: ""), color = p.inkSoft, fontFamily = Manrope, fontSize = 11.5.sp)
                    }
                }
            }
            item {
                Text("ИЗМЕНЕНИЯ ПРОГРЕССА", color = p.inkSoft, fontFamily = Manrope, fontWeight = FontWeight.Bold, fontSize = 10.sp, letterSpacing = 0.8.sp, modifier = Modifier.padding(start = 18.dp, top = 16.dp, bottom = 8.dp))
            }
            items(state.progress.sortedByDescending { it.recordedAt }, key = { it.id }) { progress ->
                Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                    Surface(shape = CircleShape, color = p.greenPale, modifier = Modifier.size(9.dp)) { Box(Modifier.fillMaxSize()) }
                    Spacer(Modifier.width(10.dp))
                    Text("Страница ${progress.page}" + (progress.totalPages?.let { " из $it" } ?: ""), color = p.ink, fontFamily = Manrope, fontSize = 12.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
                    Text(formatDateTime(progress.recordedAt), color = p.inkFaint, fontFamily = Manrope, fontSize = 10.sp)
                }
            }
        }
    }
}

@Composable
fun MetadataHistoryScreen(onBack: () -> Unit, viewModel: BookDetailViewModel = hiltViewModel()) {
    val p = DiaryTheme.palette
    val state by viewModel.state.collectAsStateWithLifecycle()
    val history = state.history
    LazyColumn(Modifier.fillMaxSize().background(p.background).statusBarsPadding(), contentPadding = PaddingValues(bottom = 30.dp)) {
        item { DiaryTopBar("История метаданных", onBack = onBack, subtitle = state.details?.book?.title) }
        if (history.isEmpty()) {
            item { EmptyState(Icons.Rounded.Sync, "Автоматических дополнений не было", "Когда вы подтвердите данные из Author.Today или Searchfloor, здесь появится источник, дата, исходное и текущее значение каждого поля.") }
        } else {
            items(history, key = { it.id }) { item -> HistoryCard(item) }
        }
    }
}

@Composable
private fun HistoryCard(item: MetadataHistoryEntity) {
    val p = DiaryTheme.palette
    DiaryCard(modifier = Modifier.padding(horizontal = 16.dp, vertical = 5.dp), shape = RoundedCornerShape(18.dp), contentPadding = PaddingValues(14.dp)) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(fieldName(item.fieldName), color = p.ink, fontFamily = Manrope, fontWeight = FontWeight.Bold, fontSize = 13.sp, modifier = Modifier.weight(1f))
                Surface(shape = RoundedCornerShape(50), color = p.greenPale) {
                    Text(item.sourceType.label(), color = p.greenDeep, fontFamily = Manrope, fontWeight = FontWeight.SemiBold, fontSize = 10.sp, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
                }
            }
            Spacer(Modifier.height(8.dp))
            Text("Было: ${item.originalValue ?: "поле было пустым"}", color = p.inkSoft, fontFamily = Manrope, fontSize = 11.5.sp, lineHeight = 16.sp)
            Spacer(Modifier.height(3.dp))
            Text("Стало: ${item.currentValue.orEmpty()}", color = p.ink, fontFamily = Manrope, fontSize = 12.sp, lineHeight = 17.sp)
            Spacer(Modifier.height(7.dp))
            Text("Получено: ${formatDateTime(item.fetchedAt)}" + (item.sourceUrl?.let { " • ${it.take(80)}" } ?: ""), color = p.inkFaint, fontFamily = Manrope, fontSize = 10.sp, lineHeight = 14.sp)
        }
    }
}

private fun fieldName(key: String): String = when (key) {
    EnrichmentField.TITLE.key -> "Название"
    EnrichmentField.AUTHORS.key -> "Авторы"
    EnrichmentField.ANNOTATION.key -> "Аннотация"
    EnrichmentField.SERIES.key -> "Серия"
    EnrichmentField.SERIES_NUMBER.key -> "Номер тома"
    EnrichmentField.GENRES.key -> "Жанры"
    EnrichmentField.YEAR.key -> "Год публикации"
    EnrichmentField.PUBLISHER.key -> "Издательство"
    EnrichmentField.ISBN.key -> "ISBN"
    EnrichmentField.COVER.key -> "Обложка"
    EnrichmentField.TAGS.key -> "Ключевые слова"
    EnrichmentField.PUBLICATION_STATUS.key -> "Статус публикации"
    else -> key
}
