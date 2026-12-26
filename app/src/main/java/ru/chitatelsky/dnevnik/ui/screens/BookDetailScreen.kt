package ru.chitatelsky.dnevnik.ui.screens

import ru.chitatelsky.dnevnik.ui.i18n.AppTranslator

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Notes
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.PersonOutline
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.RateReview
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.FormatQuote
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ru.chitatelsky.dnevnik.data.model.BookWithDetails
import ru.chitatelsky.dnevnik.data.model.ReadingStatus
import ru.chitatelsky.dnevnik.data.share.BookShareFormatter
import ru.chitatelsky.dnevnik.ui.components.BookCover
import ru.chitatelsky.dnevnik.ui.components.BookCoverViewer
import ru.chitatelsky.dnevnik.ui.components.DiaryCard
import ru.chitatelsky.dnevnik.ui.components.DiaryTextField
import ru.chitatelsky.dnevnik.ui.components.DiaryTopBar
import ru.chitatelsky.dnevnik.ui.components.PrimaryButton
import ru.chitatelsky.dnevnik.ui.components.ProgressBar
import ru.chitatelsky.dnevnik.ui.components.RatingStars
import ru.chitatelsky.dnevnik.ui.components.SecondaryButton
import ru.chitatelsky.dnevnik.ui.components.SoftIconButton
import ru.chitatelsky.dnevnik.ui.components.label
import ru.chitatelsky.dnevnik.ui.components.icon
import ru.chitatelsky.dnevnik.ui.components.shortLabel
import ru.chitatelsky.dnevnik.ui.components.toCleanNumber
import ru.chitatelsky.dnevnik.ui.theme.DiaryTheme
import ru.chitatelsky.dnevnik.ui.theme.Lora
import ru.chitatelsky.dnevnik.ui.theme.Manrope
import ru.chitatelsky.dnevnik.ui.viewmodels.BookDetailUiState
import ru.chitatelsky.dnevnik.ui.viewmodels.BookDetailViewModel
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BookDetailScreen(
    openProgressInitially: Boolean = false,
    onBack: () -> Unit,
    onEdit: (Long) -> Unit,
    onNotes: (Long) -> Unit,
    onQuotes: (Long) -> Unit,
    onReview: (Long) -> Unit,
    onOnlineSearch: (Long) -> Unit,
    onMetadataHistory: (Long) -> Unit,
    onProgressHistory: (Long) -> Unit,
    onAuthor: (Long) -> Unit,
    onSeries: (Long) -> Unit,
    viewModel: BookDetailViewModel = hiltViewModel(),
) {
    val p = DiaryTheme.palette
    val state by viewModel.state.collectAsStateWithLifecycle()
    val finishPrompt by viewModel.finishPrompt.collectAsStateWithLifecycle()
    val deleted by viewModel.deleted.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val i18nContext = LocalContext.current
    val showLocalizedMessage: suspend (String) -> Unit = { snackbar.showSnackbar(AppTranslator.translate(i18nContext, it)) }
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    var showProgressDialog by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var showMore by remember { mutableStateOf(false) }
    var showStatusMenu by remember { mutableStateOf(false) }
    var annotationExpanded by remember { mutableStateOf(false) }
    var detailsExpanded by remember { mutableStateOf(false) }
    var showCoverViewer by remember { mutableStateOf(false) }

    LaunchedEffect(openProgressInitially) { if (openProgressInitially) showProgressDialog = true }
    LaunchedEffect(deleted) { if (deleted) onBack() }
    LaunchedEffect(Unit) { viewModel.messages.collect { showLocalizedMessage(it) } }

    val details = state.details
    if (state.loading) {
        Box(Modifier.fillMaxSize().background(p.background), contentAlignment = Alignment.Center) { Text("Загружаем книгу…", color = p.inkSoft, fontFamily = Manrope) }
        return
    }
    if (details == null) {
        Column(Modifier.fillMaxSize().background(p.background).statusBarsPadding()) {
            DiaryTopBar("Книга не найдена", onBack = onBack)
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text("Возможно, запись была удалена.", color = p.inkSoft, fontFamily = Manrope) }
        }
        return
    }
    val book = details.book
    val total = book.totalPages
    val current = book.currentPage ?: 0
    val progress = details.progress

    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(p.background, p.background, p.backgroundWarm)))) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            DiaryTopBar(
                title = "",
                onBack = onBack,
                actions = {
                    SoftIconButton(Icons.Rounded.Share, "Поделиться книгой", onClick = {
                        val text = BookShareFormatter.format(
                            details = details,
                            reviewText = state.latestReview?.text,
                            language = AppTranslator.currentLanguage(context),
                        )
                        runCatching {
                            context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, text)
                                putExtra(Intent.EXTRA_SUBJECT, details.book.title)
                            }, AppTranslator.translate(context, "Поделиться книгой")))
                        }
                    })
                    Box {
                        SoftIconButton(Icons.Rounded.MoreVert, "Действия с книгой", onClick = { showMore = true })
                        DropdownMenu(expanded = showMore, onDismissRequest = { showMore = false }, containerColor = p.card) {
                            MenuAction("Редактировать", Icons.Rounded.Edit) { showMore = false; onEdit(book.id) }
                            MenuAction("Обновить из интернета", Icons.Rounded.Sync) { showMore = false; onOnlineSearch(book.id) }
                            if (!book.sourceUrl.isNullOrBlank()) {
                                MenuAction("Открыть страницу книги", Icons.Rounded.OpenInNew) {
                                    showMore = false
                                    runCatching { uriHandler.openUri(book.sourceUrl!!) }
                                }
                            }
                            MenuAction("История чтения", Icons.Rounded.History) { showMore = false; onProgressHistory(book.id) }
                            MenuAction("История метаданных", Icons.Rounded.Notes) { showMore = false; onMetadataHistory(book.id) }
                            MenuAction(if (book.favorite) "Убрать из избранного" else "В избранное", if (book.favorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder) {
                                showMore = false; viewModel.toggleFavorite()
                            }
                            HorizontalDivider(color = p.divider)
                            MenuAction("Удалить книгу", Icons.Rounded.DeleteOutline, color = p.danger) { showMore = false; showDeleteDialog = true }
                        }
                    }
                },
            )
            LazyColumn(
                modifier = Modifier.fillMaxWidth().weight(1f),
                contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 2.dp, bottom = 104.dp),
            ) {
                item {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                        BookCover(
                            title = book.title,
                            author = details.authors.joinToString(", "),
                            coverFile = book.coverFile,
                            coverUrl = book.coverRemoteUrl,
                            modifier = Modifier.width(124.dp),
                            radius = 15.dp,
                            shadow = true,
                            onClick = { showCoverViewer = true },
                        )
                        Spacer(Modifier.width(15.dp))
                        Column(Modifier.weight(1f).padding(top = 3.dp)) {
                            Text(book.title, color = p.ink, fontFamily = Lora, fontWeight = FontWeight.Bold, fontSize = 21.sp, lineHeight = 24.sp, maxLines = 4, overflow = TextOverflow.Ellipsis)
                            Spacer(Modifier.height(9.dp))
                            if (details.authorRefs.isNotEmpty()) {
                                Row(verticalAlignment = Alignment.Top) {
                                    Icon(Icons.Rounded.PersonOutline, null, tint = p.inkSoft, modifier = Modifier.size(17.dp))
                                    Spacer(Modifier.width(6.dp))
                                    FlowRow(
                                        modifier = Modifier.weight(1f),
                                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                                        verticalArrangement = Arrangement.spacedBy(2.dp),
                                    ) {
                                        details.authorRefs.forEach { author ->
                                            Row(
                                                modifier = Modifier.clip(RoundedCornerShape(6.dp)).clickable { onAuthor(author.id) }.padding(vertical = 1.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                Text(
                                                    author.name, color = p.green, fontFamily = Manrope,
                                                    fontWeight = FontWeight.Medium, fontSize = 11.5.sp, lineHeight = 16.sp,
                                                )
                                                Icon(Icons.Rounded.ChevronRight, null, tint = p.green.copy(alpha = 0.65f), modifier = Modifier.size(13.dp))
                                            }
                                        }
                                    }
                                }
                            } else {
                                MiniInfo(Icons.Rounded.PersonOutline, details.authors.joinToString(", ").ifBlank { "Автор не указан" })
                            }
                            details.series?.let { series ->
                                Spacer(Modifier.height(6.dp))
                                MiniInfo(
                                    Icons.Rounded.Layers,
                                    "Серия: ${series.name}" + (book.seriesNumber?.let { " • том ${it.toCleanNumber()}" } ?: ""),
                                    onClick = { onSeries(series.id) },
                                )
                            }
                            if (details.genres.isNotEmpty()) {
                                Spacer(Modifier.height(9.dp))
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                    details.genres.take(4).forEach { genre -> GenreTag(genre) }
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                }
                item {
                    Box {
                        Surface(
                            shape = RoundedCornerShape(15.dp),
                            color = p.card,
                            border = BorderStroke(1.dp, p.border),
                            modifier = Modifier.fillMaxWidth().clickable { showStatusMenu = true },
                        ) {
                            Row(Modifier.padding(horizontal = 13.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(book.status.icon(), null, tint = if (book.status == ReadingStatus.READ) p.green else p.inkSoft, modifier = Modifier.size(20.dp))
                                Spacer(Modifier.width(9.dp))
                                Text(book.status.shortLabel(), color = p.ink, fontFamily = Manrope, fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp, modifier = Modifier.weight(1f))
                                Icon(Icons.Rounded.ArrowDropDown, null, tint = p.inkSoft)
                            }
                        }
                        DropdownMenu(expanded = showStatusMenu, onDismissRequest = { showStatusMenu = false }, containerColor = p.card) {
                            ReadingStatus.entries.forEach { status ->
                                DropdownMenuItem(
                                    text = { Text(status.shortLabel(), color = p.ink, fontFamily = Manrope) },
                                    leadingIcon = { Icon(status.icon(), null, tint = if (status == book.status) p.green else p.inkSoft, modifier = Modifier.size(19.dp)) },
                                    onClick = { showStatusMenu = false; if (status != book.status) viewModel.changeStatus(status) },
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                }
                item {
                    DiaryCard(color = p.card, shape = RoundedCornerShape(20.dp), contentPadding = PaddingValues(14.dp), border = true) {
                        Column {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text("Прогресс чтения", style = MaterialTheme.typography.titleMedium, color = p.ink)
                                    Spacer(Modifier.height(3.dp))
                                    Text(
                                        when {
                                            total != null -> "Стр. $current из $total"
                                            current > 0 -> "Стр. $current • всего страниц не указано"
                                            else -> "Страницы ещё не указаны"
                                        },
                                        color = p.inkSoft, fontFamily = Manrope, fontSize = 12.sp,
                                    )
                                }
                                if (progress != null) Text("${(progress * 100).roundToInt()}%", color = p.ink, fontFamily = Manrope, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                Spacer(Modifier.width(9.dp))
                                Surface(
                                    shape = CircleShape, color = p.cardWarm, border = BorderStroke(1.dp, p.border),
                                    modifier = Modifier.size(36.dp).clip(CircleShape).clickable { showProgressDialog = true },
                                ) {
                                    Box(contentAlignment = Alignment.Center) { Icon(Icons.Rounded.Edit, "Изменить прогресс", tint = p.green, modifier = Modifier.size(17.dp)) }
                                }
                            }
                            if (progress != null) {
                                Spacer(Modifier.height(10.dp))
                                ProgressBar(progress, height = 8.dp)
                            }
                            if (book.status == ReadingStatus.READ) {
                                Spacer(Modifier.height(9.dp))
                                Text(if (book.favorite) "В избранном • книга прочитана" else "Книга прочитана", color = p.inkFaint, fontFamily = Manrope, fontSize = 10.5.sp)
                            }
                        }
                    }
                    Spacer(Modifier.height(11.dp))
                }
                if (book.startedAt != null || book.finishedAt != null) {
                    item {
                        Surface(shape = RoundedCornerShape(18.dp), color = p.card, border = BorderStroke(1.dp, p.divider)) {
                            Row(Modifier.fillMaxWidth().padding(horizontal = 13.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.CalendarMonth, null, tint = p.inkSoft, modifier = Modifier.size(19.dp))
                                Spacer(Modifier.width(9.dp))
                                Column(Modifier.weight(1f)) {
                                    book.startedAt?.let { Text("Начало чтения: ${formatLongDate(it)}", color = p.ink, fontFamily = Manrope, fontSize = 11.5.sp) }
                                    if (book.finishedAt != null && book.status == ReadingStatus.READ) {
                                        Spacer(Modifier.height(2.dp))
                                        Text("Завершено: ${formatLongDate(book.finishedAt)}", color = p.inkSoft, fontFamily = Manrope, fontSize = 11.5.sp)
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(11.dp))
                    }
                }
                item {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp, vertical = 2.dp)) {
                        Text("Моя оценка", color = p.ink, fontFamily = Manrope, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                        Spacer(Modifier.width(9.dp))
                        RatingStars(book.rating, starSize = 23.dp, onChange = { viewModel.updateRating(it.takeIf { r -> r in 1..5 }) })
                        Spacer(Modifier.weight(1f))
                        if (book.rating != null) Text("${book.rating}/5", color = p.gold, fontFamily = Manrope, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                    Spacer(Modifier.height(8.dp))
                    HorizontalDivider(color = p.divider)
                }
                item {
                    DetailActionRow(
                        icon = Icons.Rounded.AutoStories, title = "Аннотация",
                        subtitle = book.annotation?.let { if (annotationExpanded) it else it.take(110) + if (it.length > 110) "…" else "" } ?: "Добавить описание книги",
                        expanded = annotationExpanded, onClick = if (book.annotation.isNullOrBlank()) ({ onEdit(book.id) }) else ({ annotationExpanded = !annotationExpanded }),
                    )
                }
                item {
                    DetailActionRow(
                        icon = Icons.Rounded.RateReview, title = "Мой отзыв",
                        subtitle = state.latestReview?.text?.take(120)?.let { if (state.latestReview!!.text.length > 120) "$it…" else it } ?: "Поделитесь впечатлением о книге",
                        onClick = { onReview(book.id) }, showChevron = true,
                    )
                }
                item {
                    DetailActionRow(
                        icon = Icons.Rounded.Notes, title = "Заметки (${state.notes.size})",
                        subtitle = state.notes.firstOrNull()?.text?.take(90) ?: "Сохраняйте мысли, страницы и главы",
                        onClick = { onNotes(book.id) }, showChevron = true,
                    )
                }
                item {
                    DetailActionRow(
                        icon = Icons.Rounded.FormatQuote, title = "Цитаты (${state.quotes.size})",
                        subtitle = state.quotes.firstOrNull()?.text?.take(90) ?: "Собирайте любимые фразы и делитесь ими",
                        onClick = { onQuotes(book.id) }, showChevron = true,
                    )
                }
                item {
                    DetailActionRow(
                        icon = Icons.Rounded.Layers, title = "Подробные сведения",
                        subtitle = listOfNotNull(book.publicationYear?.toString(), book.publisher, book.isbn).joinToString(" • ").ifBlank { "Издательство, ISBN, формат и другое" },
                        expanded = detailsExpanded, onClick = { detailsExpanded = !detailsExpanded },
                    )
                    if (detailsExpanded) {
                        DetailedInfoCard(details)
                    }
                }
                item {
                    DetailActionRow(
                        icon = Icons.Rounded.History, title = "История чтения",
                        subtitle = "Сеансов: ${state.sessions.size} • записей прогресса: ${state.progress.size}",
                        onClick = { onProgressHistory(book.id) }, showChevron = true,
                    )
                }
                if (state.sources.isNotEmpty()) {
                    item {
                        Spacer(Modifier.height(4.dp))
                        Text("ИСТОЧНИКИ ИНФОРМАЦИИ", color = p.inkSoft, fontFamily = Manrope, fontWeight = FontWeight.Bold, fontSize = 10.sp, letterSpacing = 0.8.sp, modifier = Modifier.padding(start = 3.dp, top = 8.dp, bottom = 6.dp))
                        DiaryCard(color = p.cardWarm, border = false, shape = RoundedCornerShape(18.dp), contentPadding = PaddingValues(13.dp)) {
                            Column {
                                state.sources.forEach { source ->
                                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                                        Icon(Icons.Rounded.Public, null, tint = p.green, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(7.dp))
                                        Column(Modifier.weight(1f)) {
                                            Text(source.title?.take(100) ?: source.url ?: source.sourceType.label(), color = p.ink, fontFamily = Manrope, fontWeight = FontWeight.Medium, fontSize = 11.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text(if (source.isPrimary) "Основной источник" else source.sourceType.label(), color = p.inkFaint, fontFamily = Manrope, fontSize = 9.5.sp)
                                        }
                                        if (!source.url.isNullOrBlank()) {
                                            SoftIconButton(Icons.Rounded.OpenInNew, "Открыть источник", { runCatching { uriHandler.openUri(source.url!!) } }, modifier = Modifier.size(34.dp), tint = p.green)
                                        }
                                    }
                                }
                                if (state.history.isNotEmpty()) {
                                    Spacer(Modifier.height(5.dp))
                                    Text("История метаданных: ${state.history.size} записей", color = p.greenDeep, fontFamily = Manrope, fontWeight = FontWeight.SemiBold, fontSize = 11.sp, modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { onMetadataHistory(book.id) }.padding(horizontal = 4.dp, vertical = 5.dp))
                                }
                            }
                        }
                    }
                }
                if (book.status == ReadingStatus.READ || state.sessions.any { it.finishedAt != null }) {
                    item {
                        Spacer(Modifier.height(14.dp))
                        SecondaryButton("Перечитать книгу", { viewModel.startReread() }, Modifier.fillMaxWidth(), icon = Icons.Rounded.Replay)
                        Spacer(Modifier.height(4.dp))
                        Text("Начнётся новый сеанс чтения с первой страницы. Прошлые сеансы и заметки сохранятся.", color = p.inkFaint, fontFamily = Manrope, fontSize = 10.5.sp, lineHeight = 15.sp, modifier = Modifier.padding(horizontal = 5.dp))
                    }
                }
            }
        }
        FloatingActionButton(
            onClick = { onEdit(book.id) },
            shape = CircleShape,
            containerColor = p.green,
            contentColor = p.onGreen,
            modifier = Modifier.align(Alignment.BottomEnd).navigationBarsPadding().padding(end = 20.dp, bottom = 18.dp).size(56.dp),
        ) {
            Icon(Icons.Rounded.Edit, contentDescription = "Редактировать книгу", modifier = Modifier.size(24.dp))
        }
        SnackbarHost(snackbar, modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 82.dp))
        if (showCoverViewer) {
            BookCoverViewer(
                title = book.title,
                author = details.authors.joinToString(", "),
                coverFile = book.coverFile,
                coverUrl = book.coverRemoteUrl,
                onDismiss = { showCoverViewer = false },
            )
        }
    }
    if (showProgressDialog) {
        ProgressDialog(details, onDismiss = { showProgressDialog = false }, onConfirm = { page, totalPages ->
            showProgressDialog = false; viewModel.updateProgress(page, totalPages)
        })
    }
    if (finishPrompt) {
        FinishPromptDialog(
            bookTitle = book.title,
            alreadyRead = book.status == ReadingStatus.READ,
            initialRating = book.rating ?: 0,
            initialReview = state.latestReview?.text.orEmpty(),
            onDismiss = viewModel::dismissFinishPrompt,
            onConfirm = { rating, review -> viewModel.finishBook(rating?.takeIf { it in 1..5 }, review) },
        )
    }
    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            containerColor = p.card,
            title = { Text("Удалить книгу?", style = MaterialTheme.typography.headlineSmall, color = p.ink) },
            text = { Text("«${book.title}» будет удалена вместе с заметками, цитатами, отзывами и историей чтения. Это действие нельзя отменить.", color = p.inkSoft, fontFamily = Manrope, fontSize = 13.sp, lineHeight = 19.sp) },
            confirmButton = { TextButton(onClick = { showDeleteDialog = false; viewModel.deleteBook() }) { Text("Удалить", color = p.danger, fontWeight = FontWeight.Bold) } },
            dismissButton = { TextButton(onClick = { showDeleteDialog = false }) { Text("Отмена", color = p.inkSoft) } },
        )
    }
}

@Composable
private fun MenuAction(text: String, icon: ImageVector, color: Color = DiaryTheme.palette.ink, onClick: () -> Unit) {
    DropdownMenuItem(
        text = { Text(text, color = color, fontFamily = Manrope, fontSize = 13.sp) },
        leadingIcon = { Icon(icon, null, tint = color, modifier = Modifier.size(19.dp)) },
        onClick = onClick,
    )
}

@Composable
private fun GenreTag(text: String) {
    val p = DiaryTheme.palette
    val shape = RoundedCornerShape(50)
    Text(
        text = text,
        color = p.inkSoft,
        fontFamily = Manrope,
        fontWeight = FontWeight.Medium,
        fontSize = 10.5.sp,
        lineHeight = 14.sp,
        maxLines = 3,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier
            .clip(shape)
            .background(p.card)
            .border(1.dp, p.border, shape)
            .padding(horizontal = 9.dp, vertical = 5.dp),
    )
}

@Composable
private fun MiniInfo(icon: ImageVector, text: String, onClick: (() -> Unit)? = null) {
    val p = DiaryTheme.palette
    Row(
        modifier = Modifier.then(
            if (onClick != null) Modifier.clip(RoundedCornerShape(6.dp)).clickable(onClick = onClick).padding(vertical = 1.dp)
            else Modifier
        ),
        verticalAlignment = Alignment.Top,
    ) {
        Icon(icon, null, tint = p.inkSoft, modifier = Modifier.size(17.dp))
        Spacer(Modifier.width(6.dp))
        Text(
            text,
            color = if (onClick != null) p.green else p.inkSoft,
            fontFamily = Manrope,
            fontWeight = if (onClick != null) FontWeight.Medium else null,
            fontSize = 11.5.sp,
            lineHeight = 16.sp,
            modifier = Modifier.weight(1f),
        )
        if (onClick != null) {
            Icon(Icons.Rounded.ChevronRight, null, tint = p.green.copy(alpha = 0.65f), modifier = Modifier.size(16.dp))
        }
    }
}

@Composable
private fun DetailActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    expanded: Boolean? = null,
    showChevron: Boolean = false,
) {
    val p = DiaryTheme.palette
    Row(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable(onClick = onClick).padding(horizontal = 2.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = p.green, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = p.ink, fontFamily = Manrope, fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp)
            if (subtitle.isNotBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(subtitle, color = p.inkSoft, fontFamily = Manrope, fontSize = 11.sp, lineHeight = 16.sp, maxLines = if (expanded == true) 40 else 2, overflow = TextOverflow.Ellipsis)
            }
        }
        if (showChevron) Icon(Icons.Rounded.ChevronRight, null, tint = p.inkFaint, modifier = Modifier.size(20.dp))
        else if (expanded != null) Icon(if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, null, tint = p.inkFaint, modifier = Modifier.size(20.dp))
    }
    HorizontalDivider(color = p.divider)
}

@Composable
private fun DetailedInfoCard(details: BookWithDetails) {
    val p = DiaryTheme.palette
    val b = details.book
    val rows = buildList {
        details.series?.let { add("Серия" to it.name + (b.seriesNumber?.let { num -> " • том ${num.toCleanNumber()}" } ?: "")) }
        b.publisher?.let { add("Издательство" to it) }
        b.publicationYear?.let { add("Год публикации" to it.toString()) }
        b.isbn?.let { add("ISBN" to it) }
        add("Формат" to b.format.label())
        b.language?.let { add("Язык произведения" to it) }
        b.originalLanguage?.let { add("Язык оригинала" to it) }
        b.translators?.let { add("Переводчики" to it) }
        b.publicationStatus?.let { add("Статус публикации" to it) }
        b.keywords?.let { add("Ключевые слова" to it) }
        b.textCharacters?.let { add("Объём текста" to "$it знаков (приблизительно, не страницы)") }
        add("Добавлено" to formatLongDate(b.addedAt))
    }
    DiaryCard(color = p.cardWarm, border = false, shape = RoundedCornerShape(18.dp), contentPadding = PaddingValues(horizontal = 14.dp, vertical = 5.dp), modifier = Modifier.padding(bottom = 6.dp)) {
        Column {
            rows.forEach { (label, value) ->
                Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.Top) {
                    Text(label, color = p.inkSoft, fontFamily = Manrope, fontSize = 11.5.sp, modifier = Modifier.weight(0.4f))
                    Text(value, color = p.ink, fontFamily = Manrope, fontWeight = FontWeight.Medium, fontSize = 11.5.sp, lineHeight = 16.sp, modifier = Modifier.weight(0.6f))
                }
                if (label != rows.last().first) HorizontalDivider(color = p.divider)
            }
        }
    }
}

@Composable
private fun ProgressDialog(details: BookWithDetails, onDismiss: () -> Unit, onConfirm: (Int, Int?) -> Unit) {
    val p = DiaryTheme.palette
    var pageText by remember { mutableStateOf(details.book.currentPage?.toString().orEmpty()) }
    var totalText by remember { mutableStateOf(details.book.totalPages?.toString().orEmpty()) }
    var error by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = p.card,
        title = { Text("Прогресс чтения", style = MaterialTheme.typography.headlineSmall, color = p.ink) },
        text = {
            Column {
                Text(details.book.title, color = p.inkSoft, fontFamily = Manrope, fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(12.dp))
                DiaryTextField(pageText, { pageText = it.filter(Char::isDigit).take(6); error = null }, "Текущая страница", keyboardType = KeyboardType.Number)
                Spacer(Modifier.height(8.dp))
                DiaryTextField(totalText, { totalText = it.filter(Char::isDigit).take(6); error = null }, "Всего страниц (если известно)", keyboardType = KeyboardType.Number)
                error?.let { Spacer(Modifier.height(6.dp)); Text(it, color = p.danger, fontFamily = Manrope, fontSize = 11.5.sp) }
                Spacer(Modifier.height(4.dp))
                Text("Если точное число страниц неизвестно, оставьте второе поле пустым. Процент считаться не будет.", color = p.inkFaint, fontFamily = Manrope, fontSize = 10.5.sp, lineHeight = 15.sp)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val page = pageText.toIntOrNull()
                val total = totalText.toIntOrNull()
                if (page == null) { error = "Введите текущую страницу"; return@TextButton }
                if (totalText.isNotBlank() && (total == null || total <= 0)) { error = "Общее число страниц должно быть больше нуля"; return@TextButton }
                if (total != null && page > total) { error = "Текущая страница не может быть больше общего числа страниц"; return@TextButton }
                onConfirm(page, total)
            }) { Text("Сохранить", color = p.green, fontWeight = FontWeight.Bold) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена", color = p.inkSoft) } },
    )
}

@Composable
private fun FinishPromptDialog(
    bookTitle: String, alreadyRead: Boolean, initialRating: Int, initialReview: String,
    onDismiss: () -> Unit, onConfirm: (Int?, String) -> Unit,
) {
    val p = DiaryTheme.palette
    var rating by remember { mutableStateOf(initialRating) }
    var review by remember { mutableStateOf(initialReview) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = p.card,
        title = { Text(if (alreadyRead) "Книга прочитана!" else "Вы дошли до конца!", style = MaterialTheme.typography.headlineSmall, color = p.ink) },
        text = {
            Column {
                Text(if (alreadyRead) "Поставьте оценку и сохраните впечатление о «$bookTitle»." else "Отметить «$bookTitle» прочитанной? Можно сразу поставить оценку и написать короткий отзыв.", color = p.inkSoft, fontFamily = Manrope, fontSize = 13.sp, lineHeight = 19.sp)
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Оценка", color = p.ink, fontFamily = Manrope, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                    Spacer(Modifier.width(8.dp))
                    RatingStars(rating.takeIf { it in 1..5 }, starSize = 23.dp, onChange = { rating = if (it in 1..5) it else 0 })
                }
                Spacer(Modifier.height(8.dp))
                DiaryTextField(review, { review = it.take(5000) }, "Отзыв (необязательно)", singleLine = false, minLines = 3)
            }
        },
        confirmButton = { TextButton(onClick = { onConfirm(rating.takeIf { it in 1..5 }, review) }) { Text(if (alreadyRead) "Сохранить" else "Отметить прочитанной", color = p.green, fontWeight = FontWeight.Bold) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(if (alreadyRead) "Закрыть" else "Позже", color = p.inkSoft) } },
    )
}

fun formatLongDate(epochMs: Long): String =
    DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.getDefault()).format(Instant.ofEpochMilli(epochMs).atZone(ZoneId.systemDefault()))
