package ru.chitatelsky.dnevnik.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Sort
import androidx.compose.material.icons.rounded.ViewList
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import ru.chitatelsky.dnevnik.ui.i18n.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import ru.chitatelsky.dnevnik.ui.i18n.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.chitatelsky.dnevnik.data.model.BookFormat
import ru.chitatelsky.dnevnik.data.model.LibraryBook
import ru.chitatelsky.dnevnik.data.model.LibraryFilter
import ru.chitatelsky.dnevnik.data.model.LibraryViewMode
import ru.chitatelsky.dnevnik.data.model.ReadingStatus
import ru.chitatelsky.dnevnik.data.model.SortMode
import ru.chitatelsky.dnevnik.ui.components.BookCover
import ru.chitatelsky.dnevnik.ui.components.DiaryCard
import ru.chitatelsky.dnevnik.ui.components.DiaryChip
import ru.chitatelsky.dnevnik.ui.components.DiaryTextField
import ru.chitatelsky.dnevnik.ui.components.EmptyState
import ru.chitatelsky.dnevnik.ui.components.HorizontalChipRow
import ru.chitatelsky.dnevnik.ui.components.PrimaryButton
import ru.chitatelsky.dnevnik.ui.components.ProgressBar
import ru.chitatelsky.dnevnik.ui.components.SecondaryButton
import ru.chitatelsky.dnevnik.ui.components.SoftIconButton
import ru.chitatelsky.dnevnik.ui.components.StatusPill
import ru.chitatelsky.dnevnik.ui.components.label
import ru.chitatelsky.dnevnik.ui.theme.DiaryTheme
import ru.chitatelsky.dnevnik.ui.theme.Lora
import ru.chitatelsky.dnevnik.ui.theme.Manrope
import ru.chitatelsky.dnevnik.ui.viewmodels.LibraryUiState
import kotlin.math.roundToInt

fun SortMode.label(): String = when (this) {
    SortMode.TITLE -> "По названию"
    SortMode.AUTHOR -> "По автору"
    SortMode.ADDED -> "По дате добавления"
    SortMode.FINISHED -> "По дате прочтения"
    SortMode.RATING -> "По оценке"
    SortMode.SERIES_ORDER -> "По номеру в серии"
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun LibraryScreen(
    state: LibraryUiState,
    openSearchInitially: Boolean = false,
    onQueryChange: (String) -> Unit,
    onStatusFilter: (ReadingStatus?) -> Unit,
    onApplyFilter: (LibraryFilter) -> Unit,
    onClearFilters: () -> Unit,
    onSort: (SortMode) -> Unit,
    onViewMode: (LibraryViewMode) -> Unit,
    onLoadMore: () -> Unit,
    onBookClick: (Long) -> Unit,
    onAdd: () -> Unit,
) {
    val p = DiaryTheme.palette
    var searchOpen by remember { mutableStateOf(false) }
    var showFilters by remember { mutableStateOf(false) }
    var showSort by remember { mutableStateOf(false) }
    var filterDraft by remember { mutableStateOf(state.filter) }
    LaunchedEffect(openSearchInitially) { if (openSearchInitially) searchOpen = true }

    Box(Modifier.fillMaxSize().background(p.background)) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            if (!searchOpen) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(start = 18.dp, end = 8.dp, top = 10.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Библиотека", style = androidx.compose.material3.MaterialTheme.typography.headlineLarge, color = p.ink, modifier = Modifier.weight(1f))
                    SoftIconButton(Icons.Rounded.Search, "Поиск", { searchOpen = true })
                    Box {
                        SoftIconButton(Icons.Rounded.FilterList, "Фильтры", { filterDraft = state.filter; showFilters = true }, tint = if (state.filter.activeFilterCount > 0) p.green else p.ink)
                        if (state.filter.activeFilterCount > 0) {
                            Box(Modifier.align(Alignment.TopEnd).padding(5.dp).size(8.dp).clip(CircleShape).background(p.gold))
                        }
                    }
                    SoftIconButton(Icons.Rounded.Sort, "Сортировка", { showSort = true })
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(start = 14.dp, end = 10.dp, top = 10.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SoftIconButton(Icons.Rounded.Close, "Закрыть поиск", { searchOpen = false; onQueryChange("") })
                    DiaryTextField(
                        value = state.query,
                        onValueChange = onQueryChange,
                        label = "",
                        placeholder = "Название, автор, серия, жанр, ISBN…",
                        leadingIcon = Icons.Rounded.Search,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    when {
                        state.query.isNotBlank() -> "Найдено: ${state.books.size}"
                        state.filter.hasAnyFilter -> "Фильтров: ${state.filter.activeFilterCount}"
                        else -> "Книг: ${state.facets.total}"
                    },
                    color = p.inkSoft,
                    fontFamily = Manrope,
                    fontSize = 11.sp,
                    modifier = Modifier.weight(1f),
                )
                if (state.filter.activeFilterCount > 0) {
                    Text(
                        "Сбросить",
                        color = p.green,
                        fontFamily = Manrope,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 11.sp,
                        modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { onClearFilters() }.padding(horizontal = 6.dp, vertical = 3.dp),
                    )
                }
                ViewModeToggle(state.viewMode, onViewMode)
            }
            HorizontalChipRow(modifier = Modifier.padding(top = 8.dp, bottom = 4.dp)) {
                DiaryChip("Все (${state.facets.total})", selected = state.filter.statuses.isEmpty() && !state.filter.favoriteOnly) { onStatusFilter(null) }
                DiaryChip(
                    text = "Избранное (${state.facets.favoriteCount})",
                    selected = state.filter.favoriteOnly,
                    leading = {
                        Icon(
                            Icons.Rounded.Favorite, null,
                            tint = if (state.filter.favoriteOnly) p.onGreen else p.gold,
                            modifier = Modifier.size(14.dp),
                        )
                    },
                ) {
                    onApplyFilter(
                        if (state.filter.favoriteOnly) state.filter.copy(favoriteOnly = false)
                        else state.filter.copy(favoriteOnly = true, statuses = emptySet())
                    )
                }
                listOf(ReadingStatus.READING, ReadingStatus.READ, ReadingStatus.WANT, ReadingStatus.POSTPONED, ReadingStatus.UNFINISHED).forEach { status ->
                    DiaryChip("${status.label()} (${state.facets.statusCounts[status] ?: 0})", selected = !state.filter.favoriteOnly && state.filter.statuses == setOf(status)) { onStatusFilter(status) }
                }
            }

            when {
                state.loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = p.green) }
                state.books.isEmpty() && state.facets.total > 0 -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    EmptyState(Icons.Rounded.Search, "Ничего не найдено", "Попробуйте изменить запрос или сбросить фильтры.", actionLabel = "Сбросить фильтры", onAction = onClearFilters)
                }
                state.books.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    EmptyState(Icons.Rounded.Search, "Библиотека пока пуста", "Добавьте книгу вручную или импортируйте FB2 — всё сохранится на устройстве.", actionLabel = "Добавить книгу", onAction = onAdd)
                }
                else -> androidx.compose.runtime.key(state.filter, state.sort, state.viewMode) {
                    if (state.viewMode == LibraryViewMode.GRID) LibraryGrid(state, onBookClick, onLoadMore)
                    else LibraryList(state, onBookClick, onLoadMore)
                }
            }
        }
    }

    if (showFilters) {
        ModalBottomSheet(
            onDismissRequest = { showFilters = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = p.background,
        ) {
            FilterSheetContent(
                initial = filterDraft,
                state = state,
                onApply = { onApplyFilter(it); showFilters = false },
                onReset = { onClearFilters(); showFilters = false },
            )
        }
    }
    if (showSort) {
        ModalBottomSheet(
            onDismissRequest = { showSort = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = p.background,
        ) {
            Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 24.dp).navigationBarsPadding()) {
                Text("Сортировка", style = androidx.compose.material3.MaterialTheme.typography.headlineMedium, color = p.ink)
                Spacer(Modifier.height(10.dp))
                SortMode.entries.forEach { mode ->
                    Row(
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { onSort(mode); showSort = false }.padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(
                            selected = state.sort == mode,
                            onClick = { onSort(mode); showSort = false },
                            colors = RadioButtonDefaults.colors(selectedColor = p.green),
                        )
                        Text(mode.label(), color = p.ink, fontFamily = Manrope, fontSize = 14.sp, fontWeight = if (state.sort == mode) FontWeight.SemiBold else FontWeight.Normal)
                    }
                }
            }
        }
    }
}

@Composable
private fun ViewModeToggle(mode: LibraryViewMode, onChange: (LibraryViewMode) -> Unit) {
    val p = DiaryTheme.palette
    Row(Modifier.clip(RoundedCornerShape(12.dp)).background(p.cardWarm).padding(3.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        listOf(LibraryViewMode.GRID to Icons.Rounded.GridView, LibraryViewMode.LIST to Icons.Rounded.ViewList).forEach { (item, icon) ->
            val active = mode == item
            Box(
                Modifier.size(width = 34.dp, height = 28.dp).clip(RoundedCornerShape(9.dp)).background(if (active) p.card else Color.Transparent).clickable { onChange(item) },
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = if (item == LibraryViewMode.GRID) "Сетка обложек" else "Списком", tint = if (active) p.green else p.inkSoft, modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
private fun LibraryGrid(state: LibraryUiState, onBookClick: (Long) -> Unit, onLoadMore: () -> Unit) {
    val p = DiaryTheme.palette
    LazyVerticalGrid(
        columns = GridCells.Fixed(3),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 128.dp),
        horizontalArrangement = Arrangement.spacedBy(11.dp),
        verticalArrangement = Arrangement.spacedBy(17.dp),
    ) {
        itemsIndexed(state.books, key = { _, item -> item.book.id }) { _, item ->
            GridBookTile(item) { onBookClick(item.book.id) }
        }
        if (state.hasMore) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                LaunchedEffect(state.books.size) { onLoadMore() }
                Box(Modifier.fillMaxWidth().padding(12.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(Modifier.size(24.dp), color = p.green, strokeWidth = 2.dp)
                }
            }
        }
    }
}

@Composable
private fun GridBookTile(item: LibraryBook, onClick: () -> Unit) {
    val p = DiaryTheme.palette
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable(onClick = onClick)) {
        BookCover(
            title = item.book.title,
            author = item.author,
            coverFile = item.book.coverFile,
            coverUrl = item.book.coverRemoteUrl,
            modifier = Modifier.fillMaxWidth(),
            radius = 12.dp,
            shadow = true,
        )
        Spacer(Modifier.height(7.dp))
        Text(
            item.book.title,
            color = p.ink,
            fontFamily = Manrope,
            fontWeight = FontWeight.SemiBold,
            fontSize = 11.5.sp,
            lineHeight = 14.5.sp,
            maxLines = 2,
            minLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(5.dp))
        StatusPill(item.book.status, compact = true)
    }
}

@Composable
private fun LibraryList(state: LibraryUiState, onBookClick: (Long) -> Unit, onLoadMore: () -> Unit) {
    val p = DiaryTheme.palette
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 128.dp),
        verticalArrangement = Arrangement.spacedBy(11.dp),
    ) {
        items(state.books, key = { it.book.id }) { item ->
            DiaryCard(onClick = { onBookClick(item.book.id) }, contentPadding = PaddingValues(10.dp), shape = RoundedCornerShape(20.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    BookCover(
                        title = item.book.title,
                        author = item.author,
                        coverFile = item.book.coverFile,
                        coverUrl = item.book.coverRemoteUrl,
                        modifier = Modifier.width(68.dp),
                        radius = 10.dp,
                        shadow = true,
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(item.book.title, color = p.ink, fontFamily = Lora, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, lineHeight = 18.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Spacer(Modifier.height(2.dp))
                        Text(item.author, color = p.inkSoft, fontFamily = Manrope, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (!item.seriesName.isNullOrBlank()) Text("Серия: ${item.seriesName}", color = p.inkFaint, fontFamily = Manrope, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Spacer(Modifier.height(6.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            StatusPill(item.book.status, compact = true)
                            if (item.book.rating != null) {
                                Spacer(Modifier.width(8.dp))
                                Text("★ ${item.book.rating}/5", color = p.gold, fontFamily = Manrope, fontWeight = FontWeight.SemiBold, fontSize = 11.sp)
                            }
                        }
                        val progress = item.progress
                        if (progress != null && item.book.status == ReadingStatus.READING) {
                            Spacer(Modifier.height(7.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                ProgressBar(progress, Modifier.weight(1f), height = 5.dp)
                                Spacer(Modifier.width(7.dp))
                                Text("${(progress * 100).roundToInt()}%", color = p.inkSoft, fontSize = 10.sp, fontFamily = Manrope)
                            }
                        }
                    }
                }
            }
        }
        if (state.hasMore) {
            item {
                LaunchedEffect(state.books.size) { onLoadMore() }
                Box(Modifier.fillMaxWidth().padding(12.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(Modifier.size(24.dp), color = p.green, strokeWidth = 2.dp)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FilterSheetContent(
    initial: LibraryFilter,
    state: LibraryUiState,
    onApply: (LibraryFilter) -> Unit,
    onReset: () -> Unit,
) {
    val p = DiaryTheme.palette
    var draft by remember(initial, state.facets) { mutableStateOf(initial) }
    Column(Modifier.fillMaxWidth().navigationBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Фильтры", style = androidx.compose.material3.MaterialTheme.typography.headlineMedium, color = p.ink)
                Text("Отметьте подходящие значения", style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = p.inkSoft)
            }
            SoftIconButton(Icons.Rounded.Close, "Закрыть фильтры", { onApply(draft) })
        }
        Column(
            Modifier.fillMaxWidth().heightIn(max = 540.dp).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 12.dp),
        ) {
            FilterSection("Избранное") {
                DiaryChip("Только избранные", selected = draft.favoriteOnly) {
                    draft = draft.copy(favoriteOnly = !draft.favoriteOnly)
                }
            }
            FilterSection("Статус") {
                ReadingStatus.entries.forEach { status ->
                    val selected = status in draft.statuses
                    DiaryChip(status.label(), selected = selected) {
                        draft = draft.copy(statuses = if (selected) draft.statuses - status else draft.statuses + status)
                    }
                }
            }
            if (state.facets.authors.isNotEmpty()) FilterSection("Автор") {
                state.facets.authors.forEach { author ->
                    val selected = author in draft.authors
                    DiaryChip(author, selected = selected) {
                        draft = draft.copy(authors = if (selected) draft.authors - author else draft.authors + author)
                    }
                }
            }
            if (state.facets.genres.isNotEmpty()) FilterSection("Жанр") {
                state.facets.genres.forEach { genre ->
                    val selected = genre in draft.genres
                    DiaryChip(genre, selected = selected) {
                        draft = draft.copy(genres = if (selected) draft.genres - genre else draft.genres + genre)
                    }
                }
            }
            if (state.facets.series.isNotEmpty()) FilterSection("Серия") {
                state.facets.series.forEach { series ->
                    val selected = series in draft.series
                    DiaryChip(series, selected = selected) {
                        draft = draft.copy(series = if (selected) draft.series - series else draft.series + series)
                    }
                }
            }
            if (state.facets.publicationYears.isNotEmpty()) FilterSection("Год публикации") {
                DiaryChip("Любой", selected = draft.publicationYear == null) { draft = draft.copy(publicationYear = null) }
                state.facets.publicationYears.forEach { year ->
                    DiaryChip(year.toString(), selected = draft.publicationYear == year) { draft = draft.copy(publicationYear = if (draft.publicationYear == year) null else year) }
                }
            }
            if (state.facets.readingYears.isNotEmpty()) FilterSection("Год прочтения") {
                DiaryChip("Любой", selected = draft.readingYear == null) { draft = draft.copy(readingYear = null) }
                state.facets.readingYears.forEach { year ->
                    DiaryChip(year.toString(), selected = draft.readingYear == year) { draft = draft.copy(readingYear = if (draft.readingYear == year) null else year) }
                }
            }
            FilterSection("Оценка") {
                DiaryChip("Любая", selected = draft.rating == null) { draft = draft.copy(rating = null) }
                (5 downTo 1).forEach { rating ->
                    DiaryChip("$rating ★ и выше", selected = draft.rating == rating) { draft = draft.copy(rating = if (draft.rating == rating) null else rating) }
                }
            }
            FilterSection("Формат книги") {
                BookFormat.entries.forEach { format ->
                    val selected = format in draft.formats
                    DiaryChip(format.label(), selected = selected) {
                        draft = draft.copy(formats = if (selected) draft.formats - format else draft.formats + format)
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            SecondaryButton("Сбросить", onReset, Modifier.weight(1f))
            PrimaryButton("Применить${if (draft.activeFilterCount > 0) " (${draft.activeFilterCount})" else ""}", { onApply(draft) }, Modifier.weight(1.25f), icon = Icons.Rounded.Check)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FilterSection(title: String, content: @Composable () -> Unit) {
    val p = DiaryTheme.palette
    Column(Modifier.fillMaxWidth().padding(top = 14.dp)) {
        Text(title.uppercase(), color = p.inkSoft, fontFamily = Manrope, fontWeight = FontWeight.Bold, fontSize = 10.sp, letterSpacing = 0.8.sp)
        Spacer(Modifier.height(8.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) { content() }
    }
}

private fun LibraryScreenChipsScroll() = Unit
