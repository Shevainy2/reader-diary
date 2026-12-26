package ru.chitatelsky.dnevnik.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.GpsFixed
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import ru.chitatelsky.dnevnik.ui.i18n.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import ru.chitatelsky.dnevnik.ui.i18n.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ru.chitatelsky.dnevnik.data.model.ReadingStatus
import ru.chitatelsky.dnevnik.domain.AuthorStat
import ru.chitatelsky.dnevnik.domain.GenreStat
import ru.chitatelsky.dnevnik.domain.ReadingStatistics
import ru.chitatelsky.dnevnik.ui.components.DiaryCard
import ru.chitatelsky.dnevnik.ui.components.DiaryTopBar
import ru.chitatelsky.dnevnik.ui.components.ProgressBar
import ru.chitatelsky.dnevnik.ui.components.SecondaryButton
import ru.chitatelsky.dnevnik.ui.theme.DiaryTheme
import ru.chitatelsky.dnevnik.ui.theme.Lora
import ru.chitatelsky.dnevnik.ui.theme.Manrope
import ru.chitatelsky.dnevnik.ui.viewmodels.StatsUiState
import ru.chitatelsky.dnevnik.ui.viewmodels.StatsViewModel
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.roundToInt

private val monthNames = listOf("Янв", "Фев", "Мар", "Апр", "Май", "Июн", "Июл", "Авг", "Сен", "Окт", "Ноя", "Дек")
private val chartColors = listOf(Color(0xFF35613A), Color(0xFF83B070), Color(0xFFD38C52), Color(0xFFE5BA5C), Color(0xFFC9BBA4))

@Composable
fun StatsScreen(
    onGoals: () -> Unit,
    viewModel: StatsViewModel = hiltViewModel(),
) {
    val p = DiaryTheme.palette
    val state by viewModel.state.collectAsStateWithLifecycle()
    val stats = state.stats
    var yearMenu by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(p.background, p.background, p.backgroundWarm))).statusBarsPadding()) {
        DiaryTopBar(
            title = "Статистика",
            actions = {
                Box {
                    Surface(shape = RoundedCornerShape(13.dp), color = p.card, border = BorderStroke(1.dp, p.border), modifier = Modifier.clickable { yearMenu = true }) {
                        Row(Modifier.padding(start = 13.dp, end = 7.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(state.selectedYear.toString(), color = p.ink, fontFamily = Manrope, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                            Icon(Icons.Rounded.ArrowDropDown, null, tint = p.inkSoft, modifier = Modifier.size(18.dp))
                        }
                    }
                    DropdownMenu(expanded = yearMenu, onDismissRequest = { yearMenu = false }, containerColor = p.card) {
                        (stats?.availableYears ?: listOf(state.selectedYear)).forEach { year ->
                            DropdownMenuItem(
                                text = { Text(year.toString(), color = if (year == state.selectedYear) p.green else p.ink, fontFamily = Manrope, fontWeight = if (year == state.selectedYear) FontWeight.Bold else FontWeight.Normal) },
                                onClick = { viewModel.selectYear(year); yearMenu = false },
                            )
                        }
                    }
                }
            },
        )
        if (state.loading || stats == null) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = p.green) }
            return@Column
        }
        LazyColumn(
            modifier = Modifier.fillMaxWidth().weight(1f),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TopStatCard("Прочитано", stats.booksReadInYear.toString(), Icons.Rounded.AutoStories, p.green, Modifier.weight(1f))
                    TopStatCard("Страниц", formatNumber(stats.pagesReadInYear), Icons.Rounded.MenuBook, p.green, Modifier.weight(1f))
                    TopStatCard("Средняя оценка", stats.averageRating?.let { String.format(Locale.getDefault(), "%.1f", it) } ?: "—", Icons.Rounded.Star, p.gold, Modifier.weight(1f))
                }
                Spacer(Modifier.height(9.dp))
                Row(Modifier.fillMaxWidth().padding(horizontal = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.CheckCircle, null, tint = p.green, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("Всего в библиотеке: ${stats.totalBooks} • прочитано за всё время: ${stats.readBooksTotal}", color = p.inkSoft, fontFamily = Manrope, fontSize = 11.sp, lineHeight = 15.sp)
                }
            }
            item {
                DiaryCard(shape = RoundedCornerShape(22.dp), contentPadding = PaddingValues(15.dp)) {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Прочитано книг по месяцам", style = MaterialTheme.typography.titleMedium, color = p.ink, modifier = Modifier.weight(1f))
                            Text("${stats.year}", color = p.inkFaint, fontFamily = Manrope, fontSize = 11.sp)
                        }
                        Spacer(Modifier.height(3.dp))
                        Text("Учитываются завершённые книги. Максимум за месяц: ${stats.booksByMonth.maxOrNull() ?: 0}", color = p.inkSoft, fontFamily = Manrope, fontSize = 10.5.sp)
                        Spacer(Modifier.height(10.dp))
                        MonthBarChart(stats.booksByMonth)
                    }
                }
            }
            item {
                DiaryCard(shape = RoundedCornerShape(22.dp), contentPadding = PaddingValues(15.dp)) {
                    Column {
                        Text("По жанрам", style = MaterialTheme.typography.titleMedium, color = p.ink)
                        Spacer(Modifier.height(10.dp))
                        if (stats.genres.isEmpty()) {
                            Text("В ${stats.year} году ещё нет прочитанных книг с указанными жанрами. Выберите другой год или добавьте жанры в карточки.", color = p.inkSoft, fontFamily = Manrope, fontSize = 12.sp, lineHeight = 18.sp)
                        } else {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                GenreDonut(stats.genres, stats.booksReadInYear, Modifier.size(146.dp))
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    stats.genres.forEachIndexed { index, genre ->
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Box(Modifier.size(8.dp).clip(CircleShape).background(chartColors[index % chartColors.size]))
                                            Spacer(Modifier.width(7.dp))
                                            Text(genre.name, color = p.ink, fontFamily = Manrope, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                                            Text("${genre.percent}%", color = p.inkSoft, fontFamily = Manrope, fontWeight = FontWeight.SemiBold, fontSize = 11.sp)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            item {
                GoalCard(state, stats, onGoals)
            }
            item {
                DiaryCard(shape = RoundedCornerShape(22.dp), contentPadding = PaddingValues(15.dp)) {
                    Column {
                        Text("Любимые авторы", style = MaterialTheme.typography.titleMedium, color = p.ink)
                        Spacer(Modifier.height(8.dp))
                        if (stats.favoriteAuthors.isEmpty()) Text("Пока нет прочитанных книг за этот год — авторы появятся здесь автоматически.", color = p.inkSoft, fontFamily = Manrope, fontSize = 12.sp)
                        else stats.favoriteAuthors.forEachIndexed { index, author -> AuthorRow(index + 1, author) }
                    }
                }
            }
            item {
                DiaryCard(shape = RoundedCornerShape(22.dp), contentPadding = PaddingValues(15.dp)) {
                    Column {
                        Text("Распределение оценок", style = MaterialTheme.typography.titleMedium, color = p.ink)
                        Spacer(Modifier.height(10.dp))
                        val maxRating = (stats.ratingDistribution.values.maxOrNull() ?: 0).coerceAtLeast(1)
                        (5 downTo 1).forEach { star ->
                            val count = stats.ratingDistribution[star] ?: 0
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 4.dp)) {
                                Text("$star ★", color = p.gold, fontFamily = Manrope, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, modifier = Modifier.width(36.dp))
                                ProgressBar(count.toFloat() / maxRating, Modifier.weight(1f), height = 7.dp, color = p.gold, track = p.goldSoft)
                                Spacer(Modifier.width(8.dp))
                                Text(count.toString(), color = p.inkSoft, fontFamily = Manrope, fontSize = 11.sp, modifier = Modifier.width(22.dp), textAlign = TextAlign.End)
                            }
                        }
                        if (stats.ratingDistribution.isEmpty()) Text("Оценок за выбранный год пока нет.", color = p.inkFaint, fontFamily = Manrope, fontSize = 11.sp, modifier = Modifier.padding(top = 4.dp))
                    }
                }
            }
            item {
                DiaryCard(shape = RoundedCornerShape(22.dp), contentPadding = PaddingValues(15.dp)) {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Книги по годам", style = MaterialTheme.typography.titleMedium, color = p.ink, modifier = Modifier.weight(1f))
                            Surface(shape = RoundedCornerShape(50), color = p.greenPale) {
                                Text("Завершено серий: ${stats.completedSeries}", color = p.greenDeep, fontFamily = Manrope, fontWeight = FontWeight.SemiBold, fontSize = 10.sp, modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp))
                            }
                        }
                        Spacer(Modifier.height(9.dp))
                        if (stats.booksByYear.isEmpty()) Text("Нет завершённых книг за всё время.", color = p.inkSoft, fontFamily = Manrope, fontSize = 12.sp)
                        else {
                            val maxYear = (stats.booksByYear.values.maxOrNull() ?: 1).coerceAtLeast(1)
                            stats.booksByYear.entries.toList().sortedByDescending { it.key }.take(8).forEach { (year, count) ->
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 4.dp)) {
                                    Text(year.toString(), color = p.ink, fontFamily = Manrope, fontWeight = FontWeight.Medium, fontSize = 12.sp, modifier = Modifier.width(48.dp))
                                    ProgressBar(count.toFloat() / maxYear, Modifier.weight(1f), height = 8.dp, color = p.green, track = p.greenPale)
                                    Spacer(Modifier.width(8.dp))
                                    Text(count.toString(), color = p.inkSoft, fontFamily = Manrope, fontSize = 11.sp, modifier = Modifier.width(26.dp), textAlign = TextAlign.End)
                                }
                            }
                        }
                    }
                }
            }
            item {
                DiaryCard(shape = RoundedCornerShape(20.dp), color = p.cardWarm, border = false, contentPadding = PaddingValues(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Учитывать повторные прочтения", color = p.ink, fontFamily = Manrope, fontWeight = FontWeight.SemiBold, fontSize = 12.5.sp)
                            Spacer(Modifier.height(2.dp))
                            Text("По умолчанию одна книга учитывается в году один раз. Включите режим, чтобы считать каждый завершённый сеанс.", color = p.inkSoft, fontFamily = Manrope, fontSize = 10.5.sp, lineHeight = 15.sp)
                        }
                        Spacer(Modifier.width(10.dp))
                        Switch(
                            checked = state.includeRereads,
                            onCheckedChange = viewModel::setIncludeRereads,
                            colors = SwitchDefaults.colors(checkedThumbColor = p.onGreen, checkedTrackColor = p.green, uncheckedThumbColor = p.inkSoft, uncheckedTrackColor = p.cardWarm, uncheckedBorderColor = p.border),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TopStatCard(label: String, value: String, icon: ImageVector, tint: Color, modifier: Modifier = Modifier) {
    val p = DiaryTheme.palette
    DiaryCard(modifier = modifier, shape = RoundedCornerShape(20.dp), contentPadding = PaddingValues(vertical = 10.dp, horizontal = 4.dp)) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(icon, null, tint = tint, modifier = Modifier.size(25.dp))
            Spacer(Modifier.height(4.dp))
            Text(label, color = p.inkSoft, fontFamily = Manrope, fontWeight = FontWeight.Medium, fontSize = 9.5.sp, maxLines = 1)
            Text(value, color = p.ink, fontFamily = Lora, fontWeight = FontWeight.Bold, fontSize = 23.sp, lineHeight = 27.sp, maxLines = 1)
        }
    }
}

@Composable
private fun MonthBarChart(values: List<Int>) {
    val p = DiaryTheme.palette
    val maxValue = (values.maxOrNull() ?: 0).coerceAtLeast(1)
    val axisMax = maxOf(ceil(maxValue / 2f).toInt() * 2, 2)
    Column {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 2.dp, bottom = 4.dp)) {
            Text("Книг", color = p.inkFaint, fontFamily = Manrope, fontSize = 9.sp)
            Spacer(Modifier.weight(1f))
            Text("макс. $axisMax", color = p.inkFaint, fontFamily = Manrope, fontSize = 9.sp)
        }
        Box(Modifier.fillMaxWidth().height(142.dp).semantics { contentDescription = "Столбчатый график прочитанных книг по месяцам: " + values.joinToString(", ") }) {
            Canvas(Modifier.fillMaxSize()) {
                repeat(4) { index ->
                    val y = size.height * (1f - index / 3f) * (108f / 142f) + 2f
                    drawLine(p.divider, Offset(0f, y), Offset(size.width, y), strokeWidth = 1.dp.toPx())
                }
            }
            Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.Bottom) {
                values.forEachIndexed { index, count ->
                    Column(Modifier.weight(1f).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Bottom) {
                        Box(Modifier.fillMaxWidth().height(108.dp), contentAlignment = Alignment.BottomCenter) {
                            if (count > 0) {
                                Box(
                                    Modifier.width(12.dp).fillMaxHeight(count.toFloat() / axisMax).clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp)).background(if (index == values.indices.maxByOrNull { values[it] }) p.greenDeep else p.green.copy(alpha = 0.82f)),
                                )
                            } else {
                                Box(Modifier.width(6.dp).height(2.dp).clip(RoundedCornerShape(1.dp)).background(p.border))
                            }
                        }
                        Spacer(Modifier.height(5.dp))
                        Text(monthNames.getOrElse(index) { "" }, color = p.inkSoft, fontFamily = Manrope, fontSize = 9.sp, maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
private fun GenreDonut(genres: List<GenreStat>, booksRead: Int, modifier: Modifier = Modifier) {
    val p = DiaryTheme.palette
    val total = genres.sumOf { it.count }.coerceAtLeast(1)
    Box(modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = 23.dp.toPx()
            val inset = stroke / 2 + 1.dp.toPx()
            val arcSize = Size(size.width - inset * 2, size.height - inset * 2)
            drawArc(p.divider, 0f, 360f, false, Offset(inset, inset), arcSize, style = Stroke(stroke, cap = StrokeCap.Butt))
            var start = -90f
            genres.forEachIndexed { index, genre ->
                val sweep = 360f * genre.count / total
                drawArc(
                    color = chartColors[index % chartColors.size],
                    startAngle = start + 1.2f,
                    sweepAngle = (sweep - 2.4f).coerceAtLeast(1f),
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = arcSize,
                    style = Stroke(stroke, cap = StrokeCap.Butt),
                )
                start += sweep
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(booksRead.toString(), color = p.ink, fontFamily = Lora, fontWeight = FontWeight.Bold, fontSize = 27.sp, lineHeight = 30.sp)
            Text("книг", color = p.inkSoft, fontFamily = Manrope, fontSize = 11.sp)
        }
    }
}

@Composable
private fun GoalCard(state: StatsUiState, stats: ReadingStatistics, onGoals: () -> Unit) {
    val p = DiaryTheme.palette
    val goal = state.goal
    DiaryCard(shape = RoundedCornerShape(23.dp), contentPadding = PaddingValues(15.dp)) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(shape = CircleShape, color = p.goldSoft, modifier = Modifier.size(39.dp)) {
                    Box(contentAlignment = Alignment.Center) { Icon(Icons.Rounded.GpsFixed, null, tint = p.greenDeep, modifier = Modifier.size(21.dp)) }
                }
                Spacer(Modifier.width(9.dp))
                Column(Modifier.weight(1f)) {
                    Text("Читательская цель", style = MaterialTheme.typography.titleLarge, color = p.ink)
                    Text("${state.selectedYear} год", color = p.inkSoft, fontFamily = Manrope, fontSize = 10.5.sp)
                }
                if (goal != null && ((goal.targetBooks != null && stats.booksReadInYear >= goal.targetBooks) || (goal.targetPages != null && stats.pagesReadInYear >= goal.targetPages))) {
                    Icon(Icons.Rounded.EmojiEvents, "Цель достигнута", tint = p.gold, modifier = Modifier.size(27.dp))
                }
            }
            Spacer(Modifier.height(11.dp))
            if (goal == null || (goal.targetBooks == null && goal.targetPages == null && goal.personalGoal.isNullOrBlank())) {
                Text("Цель на этот год ещё не задана. Поставьте цель по книгам или страницам — прогресс будет считаться автоматически.", color = p.inkSoft, fontFamily = Manrope, fontSize = 12.sp, lineHeight = 18.sp)
                Spacer(Modifier.height(11.dp))
                SecondaryButton("Поставить цель", onGoals, Modifier.fillMaxWidth(), icon = Icons.Rounded.GpsFixed)
            } else {
                goal.targetBooks?.let { target ->
                    GoalProgressRow("Прочитать книг", stats.booksReadInYear, target, "книг")
                    Spacer(Modifier.height(10.dp))
                }
                goal.targetPages?.let { target ->
                    GoalProgressRow("Прочитать страниц", stats.pagesReadInYear, target, "стр.")
                    Spacer(Modifier.height(10.dp))
                }
                if (!goal.personalGoal.isNullOrBlank()) {
                    Surface(shape = RoundedCornerShape(12.dp), color = p.cardWarm) {
                        Text("«${goal.personalGoal}»", color = p.inkSoft, fontFamily = Lora, fontSize = 12.sp, lineHeight = 18.sp, modifier = Modifier.padding(horizontal = 11.dp, vertical = 9.dp))
                    }
                    Spacer(Modifier.height(10.dp))
                }
                val reachedBooks = goal.targetBooks?.let { stats.booksReadInYear >= it } ?: false
                val reachedPages = goal.targetPages?.let { stats.pagesReadInYear >= it } ?: false
                if ((goal.targetBooks != null && reachedBooks) || (goal.targetPages != null && reachedPages)) {
                    Surface(shape = RoundedCornerShape(12.dp), color = p.greenPale) {
                        Row(Modifier.fillMaxWidth().padding(horizontal = 11.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.EmojiEvents, null, tint = p.green, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(7.dp))
                            Text("Поздравляем! Цель достигнута — отличная работа.", color = p.greenDeep, fontFamily = Manrope, fontWeight = FontWeight.SemiBold, fontSize = 11.5.sp)
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                }
                SecondaryButton("Изменить цель", onGoals, Modifier.fillMaxWidth(), icon = Icons.Rounded.GpsFixed)
            }
        }
    }
}

@Composable
private fun GoalProgressRow(label: String, current: Int, target: Int, unit: String) {
    val p = DiaryTheme.palette
    val fraction = (current.toFloat() / target).coerceIn(0f, 1f)
    val percent = (current * 100f / target).roundToInt().coerceAtMost(100)
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("$label: $current из $target $unit", color = p.ink, fontFamily = Manrope, fontWeight = FontWeight.Medium, fontSize = 12.sp, modifier = Modifier.weight(1f))
            Text("$percent%", color = if (fraction >= 1f) p.green else p.ink, fontFamily = Manrope, fontWeight = FontWeight.Bold, fontSize = 12.sp)
        }
        Spacer(Modifier.height(6.dp))
        ProgressBar(fraction, height = 8.dp)
    }
}

@Composable
private fun AuthorRow(rank: Int, author: AuthorStat) {
    val p = DiaryTheme.palette
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Surface(shape = CircleShape, color = p.greenPale, modifier = Modifier.size(29.dp)) {
            Box(contentAlignment = Alignment.Center) { Text(rank.toString(), color = p.greenDeep, fontFamily = Lora, fontWeight = FontWeight.Bold, fontSize = 13.sp) }
        }
        Spacer(Modifier.width(9.dp))
        Column(Modifier.weight(1f)) {
            Text(author.name, color = p.ink, fontFamily = Manrope, fontWeight = FontWeight.SemiBold, fontSize = 12.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("Прочитано книг: ${author.count}" + (author.averageRating?.let { " • ★ ${String.format(Locale.getDefault(), "%.1f", it)}" } ?: ""), color = p.inkSoft, fontFamily = Manrope, fontSize = 10.5.sp)
        }
    }
}

private fun formatNumber(value: Int): String = NumberFormat.getIntegerInstance(Locale.getDefault()).format(value).replace('\u00A0', ' ').replace('\u202F', ' ')
