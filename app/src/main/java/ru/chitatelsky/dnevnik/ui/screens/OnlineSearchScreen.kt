package ru.chitatelsky.dnevnik.ui.screens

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import ru.chitatelsky.dnevnik.ui.i18n.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import ru.chitatelsky.dnevnik.ui.i18n.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import ru.chitatelsky.dnevnik.data.model.RemoteBook
import ru.chitatelsky.dnevnik.data.remote.SourceError
import ru.chitatelsky.dnevnik.data.remote.SourceFailure
import ru.chitatelsky.dnevnik.ui.components.BookCover
import ru.chitatelsky.dnevnik.ui.components.DiaryCard
import ru.chitatelsky.dnevnik.ui.components.DiaryChip
import ru.chitatelsky.dnevnik.ui.components.DiaryTextField
import ru.chitatelsky.dnevnik.ui.components.DiaryTopBar
import ru.chitatelsky.dnevnik.ui.components.EmptyState
import ru.chitatelsky.dnevnik.ui.components.PrimaryButton
import ru.chitatelsky.dnevnik.ui.components.label
import ru.chitatelsky.dnevnik.ui.components.toCleanNumber
import ru.chitatelsky.dnevnik.ui.theme.DiaryTheme
import ru.chitatelsky.dnevnik.ui.theme.Manrope
import ru.chitatelsky.dnevnik.ui.viewmodels.OnlineSearchViewModel

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OnlineSearchScreen(
    onBack: () -> Unit,
    onPreviewReady: () -> Unit,
    viewModel: OnlineSearchViewModel = hiltViewModel(),
) {
    val p = DiaryTheme.palette
    val state by viewModel.state.collectAsStateWithLifecycle()
    val previewReady by viewModel.previewReady.collectAsStateWithLifecycle()
    LaunchedEffect(previewReady) {
        if (previewReady) { viewModel.consumePreviewReady(); onPreviewReady() }
    }
    Column(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(p.background, p.background, p.backgroundWarm))).statusBarsPadding()) {
        DiaryTopBar(
            title = if (viewModel.bookId > 0) "Обновить информацию" else "Поиск в интернете",
            subtitle = if (viewModel.bookId > 0) "Найдём недостающие сведения, не меняя ручные правки" else "Публичные каталоги • только открытые данные",
            onBack = onBack,
        )
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            DiaryTextField(
                value = state.query,
                onValueChange = viewModel::setQuery,
                label = "",
                placeholder = "Название, автор, ISBN или ссылка…",
                modifier = Modifier.weight(1f),
                trailingIcon = if (state.query.isNotEmpty()) {
                    {
                        Box(
                            Modifier.size(36.dp).clip(CircleShape).clickable { viewModel.clearQuery() },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Rounded.Close, "Очистить поиск", tint = p.inkSoft, modifier = Modifier.size(19.dp))
                        }
                    }
                } else null,
            )
            Surface(
                shape = CircleShape, color = p.green,
                modifier = Modifier.size(50.dp).clip(CircleShape).clickable(enabled = !state.loading) { viewModel.search() },
            ) {
                Box(contentAlignment = Alignment.Center) {
                    if (state.loading) CircularProgressIndicator(Modifier.size(22.dp), color = p.onGreen, strokeWidth = 2.dp)
                    else Icon(Icons.Rounded.Search, "Искать", tint = p.onGreen, modifier = Modifier.size(23.dp))
                }
            }
        }
        LazyColumn(Modifier.fillMaxWidth().weight(1f), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 28.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (!state.searched && !state.loading) {
                item {
                    DiaryCard(color = p.cardWarm, border = false, shape = RoundedCornerShape(20.dp), contentPadding = PaddingValues(14.dp)) {
                        Column {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.Public, null, tint = p.green, modifier = Modifier.size(19.dp))
                                Spacer(Modifier.width(7.dp))
                                Text("Как это работает", style = MaterialTheme.typography.titleMedium, color = p.ink)
                            }
                            Spacer(Modifier.height(5.dp))
                            Text("Приложение читает открытые страницы книжных каталогов без входа в аккаунт. Пароли не запрашиваются и не сохраняются. Если сайт недоступен, библиотека продолжает работать офлайн.", color = p.inkSoft, fontFamily = Manrope, fontSize = 12.sp, lineHeight = 18.sp)
                            Spacer(Modifier.height(10.dp))
                            Text("Попробуйте запрос", color = p.inkSoft, fontFamily = Manrope, fontWeight = FontWeight.SemiBold, fontSize = 11.sp)
                            Spacer(Modifier.height(6.dp))
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                                listOf("приключения и магия", "детектив и тайна", "фантастика и космос", "https://author.today/work/652417").forEach { example ->
                                    DiaryChip(example, onClick = { viewModel.chooseExample(example) })
                                }
                            }
                        }
                    }
                }
                item {
                    EmptyState(Icons.Rounded.Search, "Найдите книгу в каталогах", "Введите название, автора, серию, ISBN или прямую ссылку на книгу с Author.Today, Searchfloor, Litmir, Litnet, RoyalLib, Flibusta или Fantasy Worlds.")
                }
            }
            if (state.errors.isNotEmpty() && !state.loading) {
                item {
                    DiaryCard(color = p.goldSoft, border = false, shape = RoundedCornerShape(18.dp), contentPadding = PaddingValues(13.dp)) {
                        Column {
                            state.errors.forEach { error -> Text(sourceErrorText(error), color = Color(0xFF664815), fontFamily = Manrope, fontSize = 11.5.sp, lineHeight = 16.sp, modifier = Modifier.padding(vertical = 2.dp)) }
                        }
                    }
                }
            }
            state.message?.let { message ->
                item { Text(message, color = p.danger, fontFamily = Manrope, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 5.dp)) }
            }
            if (state.loading) {
                item {
                    Column(Modifier.fillMaxWidth().padding(top = 42.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator(color = p.green, strokeWidth = 3.dp)
                        Spacer(Modifier.height(12.dp))
                        Text("Ищем в публичных каталогах…", color = p.inkSoft, fontFamily = Manrope, fontSize = 12.5.sp)
                    }
                }
            }
            if (state.searched && !state.loading && state.results.isEmpty()) {
                item {
                    EmptyState(Icons.Rounded.Public, "Ничего подходящего не нашли", "Проверьте запрос или попробуйте другое название. Можно также добавить книгу вручную и заполнить поля без интернета.")
                }
            }
            if (state.results.isNotEmpty()) {
                item {
                    Text("Найдено карточек: ${state.results.size}. Выберите нужную — покажем предпросмотр, где всё можно изменить.", color = p.inkSoft, fontFamily = Manrope, fontSize = 11.5.sp, lineHeight = 16.sp, modifier = Modifier.padding(horizontal = 4.dp, vertical = 3.dp))
                }
                if (state.detailProgressTotal > 0) {
                    item {
                        val allFull = state.results.count { it.detailLoaded }
                        val text = if (state.detailLoadingKeys.isNotEmpty()) {
                            "Загружаем полные страницы книг: обработано ${state.detailProgressDone} из ${state.detailProgressTotal}…"
                        } else {
                            "Полные данные со страниц загружены для $allFull из ${state.results.size} карточек. Для остальных книга откроется после загрузки её страницы."
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)) {
                            if (state.detailLoadingKeys.isNotEmpty()) {
                                CircularProgressIndicator(Modifier.size(14.dp), color = p.green, strokeWidth = 2.dp)
                                Spacer(Modifier.width(7.dp))
                            }
                            Text(text, color = if (state.detailLoadingKeys.isNotEmpty()) p.greenDeep else p.inkSoft, fontFamily = Manrope, fontSize = 10.5.sp, lineHeight = 15.sp, modifier = Modifier.weight(1f))
                        }
                    }
                }
                items(state.results, key = { "${it.source}:${it.externalId}" }) { remote ->
                    RemoteResultCard(
                        remote = remote,
                        busy = state.selectingId == remote.source.name + ":" + remote.externalId,
                        loadingDetails = remote.sourceKey in state.detailLoadingKeys && state.selectingId != remote.sourceKey,
                        onClick = { viewModel.select(remote) },
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RemoteResultCard(remote: RemoteBook, busy: Boolean, loadingDetails: Boolean, onClick: () -> Unit) {
    val p = DiaryTheme.palette
    DiaryCard(color = p.card, shape = RoundedCornerShape(20.dp), contentPadding = PaddingValues(11.dp), onClick = onClick) {
        Row(verticalAlignment = Alignment.Top) {
            Box(Modifier.width(70.dp)) {
                BookCover(
                    title = remote.title,
                    author = remote.authorText,
                    coverUrl = remote.coverUrl,
                    modifier = Modifier.width(70.dp),
                    radius = 10.dp,
                    shadow = true,
                )
                if (busy || loadingDetails) {
                    Box(
                        Modifier.matchParentSize().clip(RoundedCornerShape(10.dp)).background(Color.Black.copy(alpha = 0.34f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(Modifier.size(22.dp), color = Color.White, strokeWidth = 2.dp)
                    }
                }
            }
            Spacer(Modifier.width(11.dp))
            Column(Modifier.weight(1f)) {
                Text(remote.title, color = p.ink, fontFamily = Manrope, fontWeight = FontWeight.Bold, fontSize = 13.sp, lineHeight = 17.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(remote.authorText, color = p.inkSoft, fontFamily = Manrope, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (!remote.series.isNullOrBlank()) Text("Серия: ${remote.series}" + (remote.seriesNumber?.let { " • том ${it.toCleanNumber()}" } ?: ""), color = p.inkFaint, fontFamily = Manrope, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (!remote.annotation.isNullOrBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text(remote.annotation!!, color = p.inkSoft, fontFamily = Manrope, fontSize = 10.5.sp, lineHeight = 14.5.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
                val extra = buildList {
                    remote.publicationYear?.let { add("Год: $it") }
                    remote.textCharacters?.let { add("${String.format("%,d", it).replace(',', ' ')} знаков") }
                    remote.language?.let { add("Язык: $it") }
                    remote.publisher?.let { add(it) }
                    remote.isbn?.let { add("ISBN: $it") }
                }.take(3)
                if (extra.isNotEmpty()) {
                    Spacer(Modifier.height(3.dp))
                    Text(extra.joinToString(" • "), color = p.inkFaint, fontFamily = Manrope, fontSize = 10.sp, lineHeight = 14.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
                if (remote.tags.isNotEmpty()) {
                    Spacer(Modifier.height(2.dp))
                    Text("Теги: ${remote.tags.joinToString(", ")}", color = p.inkFaint, fontFamily = Manrope, fontSize = 10.sp, lineHeight = 14.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
                Spacer(Modifier.height(6.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    DiaryChip(remote.source.label(), selected = true, modifier = Modifier.padding(0.dp))
                    if (!remote.publicationStatus.isNullOrBlank()) DiaryChip(remote.publicationStatus, modifier = Modifier.padding(0.dp))
                    if (remote.detailLoaded) DiaryChip("Полная карточка", selected = true, modifier = Modifier.padding(0.dp))
                    if (remote.score >= 0.7f) DiaryChip("Точное совпадение", modifier = Modifier.padding(0.dp))
                }
            }
        }
    }
}

fun sourceErrorText(error: SourceError): String {
    val source = error.source.label()
    val detail = when (error.reason) {
        SourceFailure.OFFLINE -> "нет подключения к интернету или сайт недоступен."
        SourceFailure.TIMEOUT -> "сайт не ответил вовремя."
        SourceFailure.RESTRICTED -> "источник временно ограничил доступ (HTTP ${error.httpCode ?: "403/429"})."
        SourceFailure.NOT_FOUND -> "страница не найдена (HTTP 404)."
        SourceFailure.HTTP_ERROR -> "сервер вернул ошибку${error.httpCode?.let { " HTTP $it" } ?: ""}."
        SourceFailure.PARSE_ERROR -> "не удалось разобрать публичную страницу — возможно, сайт изменил разметку."
        SourceFailure.UNSUPPORTED_URL -> "поддерживаются ссылки Author.Today, Searchfloor, Litmir, Litnet, RoyalLib, Flibusta и Fantasy Worlds."
        SourceFailure.DISABLED -> "источник отключён в настройках."
        SourceFailure.NO_QUERY -> "пустой поисковый запрос."
    }
    return "$source: $detail"
}
