package ru.chitatelsky.dnevnik.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ru.chitatelsky.dnevnik.data.db.AuthorBookRow
import ru.chitatelsky.dnevnik.data.model.ReadingStatus
import ru.chitatelsky.dnevnik.ui.components.BookCover
import ru.chitatelsky.dnevnik.ui.components.DiaryCard
import ru.chitatelsky.dnevnik.ui.components.DiaryChip
import ru.chitatelsky.dnevnik.ui.components.DiaryTopBar
import ru.chitatelsky.dnevnik.ui.components.ProgressBar
import ru.chitatelsky.dnevnik.ui.components.StatusPill
import ru.chitatelsky.dnevnik.ui.i18n.Icon
import ru.chitatelsky.dnevnik.ui.i18n.Text
import ru.chitatelsky.dnevnik.ui.theme.DiaryTheme
import ru.chitatelsky.dnevnik.ui.theme.Lora
import ru.chitatelsky.dnevnik.ui.theme.Manrope
import ru.chitatelsky.dnevnik.ui.viewmodels.AuthorDetailViewModel

@Composable
fun AuthorDetailScreen(
    onBack: () -> Unit,
    onBookClick: (Long) -> Unit,
    viewModel: AuthorDetailViewModel = hiltViewModel(),
) {
    val p = DiaryTheme.palette
    val state by viewModel.state.collectAsStateWithLifecycle()
    val author = state.author
    Column(
        Modifier.fillMaxSize()
            .background(Brush.verticalGradient(listOf(p.background, p.background, p.backgroundWarm)))
            .statusBarsPadding(),
    ) {
        DiaryTopBar("Книги автора", onBack = onBack, subtitle = author?.name)
        if (author == null) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("Автор не найден", color = p.inkSoft, fontFamily = Manrope)
            }
            return@Column
        }
        val books = state.books
        val readCount = books.count { it.book.status == ReadingStatus.READ }
        LazyColumn(
            modifier = Modifier.fillMaxWidth().weight(1f),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(11.dp),
        ) {
            item {
                DiaryCard(shape = RoundedCornerShape(24.dp), contentPadding = PaddingValues(16.dp)) {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Surface(shape = CircleShape, color = p.greenPale, modifier = Modifier.size(54.dp)) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.Rounded.Person, null, tint = p.green, modifier = Modifier.size(28.dp))
                                }
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text("АВТОР", color = p.inkSoft, fontFamily = Manrope, fontWeight = FontWeight.Bold, fontSize = 10.sp, letterSpacing = 1.sp)
                                Spacer(Modifier.height(3.dp))
                                Text(author.name, color = p.ink, fontFamily = Lora, fontWeight = FontWeight.Bold, fontSize = 23.sp, lineHeight = 27.sp)
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                            DiaryChip("В библиотеке: ${books.size}")
                            DiaryChip("Прочитано: $readCount")
                        }
                        Spacer(Modifier.height(11.dp))
                        ProgressBar(if (books.isEmpty()) 0f else readCount.toFloat() / books.size, height = 7.dp)
                        if (books.isNotEmpty()) {
                            Spacer(Modifier.height(8.dp))
                            Text(
                                "Все книги этого автора в вашей библиотеке. Нажмите на книгу, чтобы открыть её карточку.",
                                color = p.inkSoft, fontFamily = Manrope, fontSize = 11.5.sp, lineHeight = 17.sp,
                            )
                        }
                    }
                }
            }
            item {
                Text(
                    "КНИГИ АВТОРА", color = p.inkSoft, fontFamily = Manrope, fontWeight = FontWeight.Bold,
                    fontSize = 10.sp, letterSpacing = 0.9.sp, modifier = Modifier.padding(start = 3.dp, top = 4.dp),
                )
            }
            if (books.isEmpty()) {
                item {
                    Text("В библиотеке пока нет книг этого автора.", color = p.inkSoft, fontFamily = Manrope, fontSize = 12.sp, modifier = Modifier.padding(8.dp))
                }
            }
            items(books, key = { it.book.id }) { row ->
                AuthorBookCard(row, onClick = { onBookClick(row.book.id) })
            }
        }
    }
}

@Composable
private fun AuthorBookCard(row: AuthorBookRow, onClick: () -> Unit) {
    val p = DiaryTheme.palette
    val b = row.book
    DiaryCard(onClick = onClick, shape = RoundedCornerShape(19.dp), contentPadding = PaddingValues(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            BookCover(
                title = b.title,
                author = row.authorsText.orEmpty(),
                coverFile = b.coverFile,
                coverUrl = b.coverRemoteUrl,
                modifier = Modifier.width(54.dp),
                radius = 9.dp,
                shadow = true,
            )
            Spacer(Modifier.width(11.dp))
            Column(Modifier.weight(1f)) {
                Text(b.title, color = p.ink, fontFamily = Manrope, fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp, lineHeight = 18.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(row.authorsText.orEmpty().ifBlank { "Автор не указан" }, color = p.inkSoft, fontFamily = Manrope, fontSize = 10.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(5.dp))
                StatusPill(b.status, compact = true)
            }
            Icon(Icons.Rounded.ChevronRight, null, tint = p.inkFaint)
        }
    }
}
