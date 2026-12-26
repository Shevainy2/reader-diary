package ru.chitatelsky.dnevnik.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import ru.chitatelsky.dnevnik.ui.i18n.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import ru.chitatelsky.dnevnik.ui.i18n.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.chitatelsky.dnevnik.data.model.LibraryBook
import ru.chitatelsky.dnevnik.data.model.HomeBackground
import ru.chitatelsky.dnevnik.data.model.ReadingStatus
import ru.chitatelsky.dnevnik.ui.components.BookCover
import ru.chitatelsky.dnevnik.ui.components.BookLogo
import ru.chitatelsky.dnevnik.ui.components.DiaryCard
import ru.chitatelsky.dnevnik.ui.components.ProgressBar
import ru.chitatelsky.dnevnik.ui.components.SectionTitle
import ru.chitatelsky.dnevnik.ui.components.SoftIconButton
import ru.chitatelsky.dnevnik.ui.theme.DiaryTheme
import ru.chitatelsky.dnevnik.ui.theme.Lora
import ru.chitatelsky.dnevnik.ui.theme.Manrope
import ru.chitatelsky.dnevnik.ui.theme.drawableRes
import ru.chitatelsky.dnevnik.ui.theme.cropAlignment
import ru.chitatelsky.dnevnik.ui.theme.isDarkScene
import ru.chitatelsky.dnevnik.ui.viewmodels.HomeUiState
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun HomeScreen(
    state: HomeUiState,
    background: HomeBackground,
    onBookClick: (Long) -> Unit,
    onProgressClick: (Long) -> Unit,
    onSearch: () -> Unit,
    onSettings: () -> Unit,
    onGoals: () -> Unit,
    onSummaryClick: (ReadingStatus?) -> Unit,
) {
    val p = DiaryTheme.palette
    val darkScene = background.isDarkScene
    val heroContent = if (darkScene) Color(0xFFFFF6E8) else Color(0xFF2E2924)
    val heroChip = if (darkScene) Color(0xFF0B1210).copy(alpha = 0.42f) else Color(0xFFFFF8EC).copy(alpha = 0.72f)
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(p.background, p.background, p.backgroundWarm)))
            .statusBarsPadding(),
        contentPadding = PaddingValues(bottom = 28.dp),
    ) {
        item {
            Box(Modifier.fillMaxWidth().height(136.dp)) {
                Image(
                    painter = painterResource(background.drawableRes),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    alignment = background.cropAlignment,
                    modifier = Modifier.matchParentSize(),
                )
                Box(
                    Modifier.matchParentSize().background(
                        Brush.verticalGradient(
                            0f to if (darkScene) Color(0xFF0C1311).copy(alpha = 0.72f) else Color(0xFFFFF8EA).copy(alpha = 0.82f),
                            0.56f to if (darkScene) Color(0xFF0C1311).copy(alpha = 0.32f) else Color(0xFFFFF8EA).copy(alpha = 0.52f),
                            0.92f to Color.Transparent,
                        )
                    )
                )
                Row(
                    modifier = Modifier.fillMaxWidth().padding(start = 17.dp, end = 10.dp, top = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.size(40.dp).clip(CircleShape).background(heroChip), contentAlignment = Alignment.Center) {
                        BookLogo(Modifier.size(31.dp), tint = heroContent)
                    }
                    Spacer(Modifier.width(9.dp))
                    Text(
                        text = "Читательский\nдневник",
                        color = heroContent,
                        fontFamily = Lora,
                        fontWeight = FontWeight.Bold,
                        fontSize = 19.sp,
                        lineHeight = 22.sp,
                        modifier = Modifier.weight(1f),
                    )
                    SoftIconButton(Icons.Outlined.NotificationsNone, "Читательские цели", onGoals, tint = heroContent, background = heroChip)
                    SoftIconButton(Icons.Rounded.Search, "Поиск по библиотеке", onSearch, tint = heroContent, background = heroChip)
                    SoftIconButton(Icons.Rounded.Settings, "Профиль и настройки", onSettings, tint = heroContent, background = heroChip)
                }
            }
        }
        item {
            SummaryStatsRow(
                total = state.total,
                read = state.read,
                reading = state.reading,
                want = state.want,
                onSummaryClick = onSummaryClick,
                modifier = Modifier.padding(horizontal = 14.dp).offset(y = (-15).dp),
            )
        }
        item {
            Column(Modifier.padding(horizontal = 18.dp).offset(y = (-2).dp)) {
                SectionTitle("Сейчас читаю")
                Spacer(Modifier.height(10.dp))
                if (state.currentlyReading.isEmpty()) {
                    DiaryCard(color = p.cardWarm, border = false, contentPadding = PaddingValues(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Surface(shape = CircleShape, color = p.greenPale) {
                                Icon(Icons.Rounded.AutoStories, null, tint = p.green, modifier = Modifier.padding(11.dp).size(22.dp))
                            }
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text("Здесь появится книга, которую вы читаете", style = MaterialTheme.typography.titleMedium, color = p.ink)
                                Text("Откройте карточку книги и выберите статус «Читаю».", style = MaterialTheme.typography.bodySmall, color = p.inkSoft)
                            }
                        }
                    }
                } else {
                    state.currentlyReading.forEach { item ->
                        ReadingNowCard(item, onClick = { onBookClick(item.book.id) }, onProgress = { onProgressClick(item.book.id) })
                        Spacer(Modifier.height(10.dp))
                    }
                }
            }
        }
        item {
            SectionTitle(
                "Недавно добавленные",
                modifier = Modifier.padding(start = 18.dp, end = 18.dp, top = 10.dp, bottom = 10.dp),
            )
        }
        item {
            if (state.recent.isEmpty()) {
                Text(
                    "Добавьте первую книгу — вручную или из FB2.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = p.inkSoft,
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                )
            } else {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 18.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(state.recent, key = { it.book.id }) { item ->
                        RecentBookTile(item, onClick = { onBookClick(item.book.id) })
                    }
                }
            }
        }
    }
}

@Composable
private fun SummaryStatsRow(
    total: Int, read: Int, reading: Int, want: Int,
    onSummaryClick: (ReadingStatus?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val p = DiaryTheme.palette
    DiaryCard(
        modifier = modifier,
        shape = RoundedCornerShape(24.dp),
        contentPadding = PaddingValues(7.dp),
        color = p.card,
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            StatCell("Всего книг", total, Icons.Rounded.AutoStories, p.green, onClick = { onSummaryClick(null) }, modifier = Modifier.weight(1f))
            StatCell("Прочитано", read, Icons.Rounded.CheckCircle, p.green, onClick = { onSummaryClick(ReadingStatus.READ) }, modifier = Modifier.weight(1f))
            StatCell("Читаю", reading, Icons.Rounded.MenuBook, p.lavender, onClick = { onSummaryClick(ReadingStatus.READING) }, modifier = Modifier.weight(1f))
            StatCell("Планирую", want, Icons.Rounded.BookmarkBorder, p.gold, onClick = { onSummaryClick(ReadingStatus.WANT) }, modifier = Modifier.weight(1f))
        }
    }
}

@Composable
private fun StatCell(
    label: String, value: Int, icon: ImageVector, tint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val p = DiaryTheme.palette
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(p.cardWarm.copy(alpha = 0.55f))
            .clickable(onClick = onClick)
            .padding(vertical = 9.dp, horizontal = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(24.dp))
        Spacer(Modifier.height(4.dp))
        Text(label, color = p.inkSoft, fontFamily = Manrope, fontWeight = FontWeight.Medium, fontSize = 9.5.sp, maxLines = 1)
        Text(value.toString(), color = p.ink, fontFamily = Lora, fontWeight = FontWeight.Bold, fontSize = 25.sp, lineHeight = 28.sp)
    }
}

@Composable
private fun ReadingNowCard(item: LibraryBook, onClick: () -> Unit, onProgress: () -> Unit) {
    val p = DiaryTheme.palette
    val book = item.book
    val total = book.totalPages
    val current = book.currentPage ?: 0
    val fraction = if (total != null && total > 0) current.toFloat() / total else null
    DiaryCard(
        onClick = onClick,
        shape = RoundedCornerShape(22.dp),
        contentPadding = PaddingValues(11.dp),
        color = p.card,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            BookCover(
                title = book.title,
                author = item.author,
                coverFile = book.coverFile,
                coverUrl = book.coverRemoteUrl,
                modifier = Modifier.width(86.dp),
                radius = 12.dp,
                shadow = true,
            )
            Spacer(Modifier.width(13.dp))
            Column(Modifier.weight(1f).padding(vertical = 2.dp)) {
                Text(
                    book.title,
                    color = p.ink,
                    fontFamily = Lora,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 16.sp,
                    lineHeight = 19.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(3.dp))
                Text(item.author, color = p.inkSoft, fontFamily = Manrope, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(11.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
                            Text(
                                if (total != null) "Стр. $current из $total" else if (current > 0) "Стр. $current" else "Страниц прочитано: $current",
                                color = p.ink,
                                fontFamily = Manrope,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 11.sp,
                                maxLines = 1,
                                modifier = Modifier.weight(1f),
                            )
                            if (fraction != null) {
                                Text("${(fraction.coerceIn(0f, 1f) * 100).roundToInt()}%", color = p.ink, fontFamily = Manrope, fontWeight = FontWeight.SemiBold, fontSize = 11.sp)
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        if (fraction != null) ProgressBar(fraction, height = 7.dp, color = p.green, track = p.greenPale)
                        else Text("Общее число страниц не указано", color = p.inkFaint, fontSize = 10.sp, fontFamily = Manrope)
                    }
                    Spacer(Modifier.width(9.dp))
                    Surface(
                        shape = CircleShape,
                        color = p.cardWarm,
                        border = androidx.compose.foundation.BorderStroke(1.dp, p.border),
                        modifier = Modifier.size(38.dp).clip(CircleShape).clickable(onClick = onProgress),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.Edit, contentDescription = "Изменить прогресс чтения", tint = p.green, modifier = Modifier.size(17.dp))
                        }
                    }
                }
                val started = book.startedAt
                if (started != null) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Начато ${formatShortDate(started)}",
                        color = p.inkFaint,
                        fontFamily = Manrope,
                        fontSize = 10.sp,
                    )
                }
            }
        }
    }
}

@Composable
private fun RecentBookTile(item: LibraryBook, onClick: () -> Unit) {
    val p = DiaryTheme.palette
    Column(modifier = Modifier.width(112.dp).clip(RoundedCornerShape(14.dp)).clickable(onClick = onClick)) {
        BookCover(
            title = item.book.title,
            author = item.author,
            coverFile = item.book.coverFile,
            coverUrl = item.book.coverRemoteUrl,
            modifier = Modifier.fillMaxWidth(),
            radius = 13.dp,
            shadow = true,
        )
        Spacer(Modifier.height(7.dp))
        Text(
            item.book.title,
            color = p.ink,
            fontFamily = Manrope,
            fontWeight = FontWeight.SemiBold,
            fontSize = 11.5.sp,
            lineHeight = 15.sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            minLines = 2,
        )
        Spacer(Modifier.height(2.dp))
        Text(item.author, color = p.inkSoft, fontFamily = Manrope, fontSize = 9.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

fun formatShortDate(epochMs: Long): String =
    DateTimeFormatter.ofPattern("d MMM yyyy", Locale.getDefault()).format(Instant.ofEpochMilli(epochMs).atZone(ZoneId.systemDefault()))
