package ru.chitatelsky.dnevnik.ui.screens

import ru.chitatelsky.dnevnik.ui.i18n.AppTranslator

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Public
import ru.chitatelsky.dnevnik.ui.i18n.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import ru.chitatelsky.dnevnik.ui.i18n.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ru.chitatelsky.dnevnik.data.model.SourceType
import ru.chitatelsky.dnevnik.ui.components.DiaryCard
import ru.chitatelsky.dnevnik.ui.components.DiaryTopBar
import ru.chitatelsky.dnevnik.ui.components.SoftIconButton
import ru.chitatelsky.dnevnik.ui.components.label
import ru.chitatelsky.dnevnik.ui.theme.DiaryTheme
import ru.chitatelsky.dnevnik.ui.theme.Lora
import ru.chitatelsky.dnevnik.ui.theme.Manrope
import ru.chitatelsky.dnevnik.ui.viewmodels.AppViewModel

@Composable
fun SourcesScreen(
    onBack: () -> Unit,
    appViewModel: AppViewModel = hiltViewModel(),
) {
    val p = DiaryTheme.palette
    val settings by appViewModel.settings.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val i18nContext = LocalContext.current
    val showLocalizedMessage: suspend (String) -> Unit = { snackbar.showSnackbar(AppTranslator.translate(i18nContext, it)) }
    var notice by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(notice) { notice?.let { showLocalizedMessage(it); notice = null } }
    Column(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(p.background, p.background, p.backgroundWarm))).statusBarsPadding()) {
        DiaryTopBar("Источники метаданных", onBack = onBack, subtitle = "Приоритет при объединении сведений")
        LazyColumn(Modifier.fillMaxWidth().weight(1f), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(11.dp)) {
            item {
                DiaryCard(shape = RoundedCornerShape(22.dp), color = p.greenPale.copy(alpha = 0.7f), border = false, contentPadding = PaddingValues(15.dp)) {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Hub, null, tint = p.greenDeep, modifier = Modifier.size(21.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Как объединяются данные", style = MaterialTheme.typography.titleMedium, color = p.ink)
                        }
                        Spacer(Modifier.height(5.dp))
                        Text("Сначала сохраняются ваши ручные правки, затем значения из FB2, затем — из сетевых источников в выбранном ниже порядке. Пустые поля заполняются автоматически только после вашего подтверждения; личные данные не перезаписываются.", color = p.inkSoft, fontFamily = Manrope, fontSize = 11.5.sp, lineHeight = 17.sp)
                    }
                }
            }
            item {
                DiaryCard(shape = RoundedCornerShape(20.dp), contentPadding = PaddingValues(12.dp), color = p.card) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(shape = CircleShape, color = p.goldSoft, modifier = Modifier.size(34.dp)) {
                            Box(contentAlignment = Alignment.Center) { Icon(Icons.Rounded.Lock, null, tint = Color(0xFF7A571F), modifier = Modifier.size(17.dp)) }
                        }
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text("1 • Ручные правки — всегда в приоритете", color = p.ink, fontFamily = Manrope, fontWeight = FontWeight.SemiBold, fontSize = 12.5.sp)
                            Text("Не изменяются автоматически и не требуют настройки", color = p.inkSoft, fontFamily = Manrope, fontSize = 10.5.sp)
                        }
                    }
                }
            }
            item {
                Text("ПОРЯДОК ИСТОЧНИКОВ", color = p.inkSoft, fontFamily = Manrope, fontWeight = FontWeight.Bold, fontSize = 10.sp, letterSpacing = 0.9.sp, modifier = Modifier.padding(start = 4.dp, top = 4.dp))
            }
            items(settings.sourcePriority.size) { index ->
                val source = settings.sourcePriority[index]
                SourceRow(
                    rank = index + 2, source = source, enabled = source in settings.enabledSources,
                    canUp = index > 0, canDown = index < settings.sourcePriority.lastIndex,
                    onEnabled = { enabled -> appViewModel.setSourceEnabled(source, enabled); notice = if (enabled) "${source.label()} включён" else "${source.label()} отключён" },
                    onUp = {
                        val list = settings.sourcePriority.toMutableList()
                        val item = list.removeAt(index); list.add(index - 1, item)
                        appViewModel.setSourcePriority(list); notice = "Приоритет обновлён"
                    },
                    onDown = {
                        val list = settings.sourcePriority.toMutableList()
                        val item = list.removeAt(index); list.add(index + 1, item)
                        appViewModel.setSourcePriority(list); notice = "Приоритет обновлён"
                    },
                )
            }
            item {
                DiaryCard(shape = RoundedCornerShape(18.dp), color = p.cardWarm, border = false, contentPadding = PaddingValues(13.dp)) {
                    Text("Приложение запрашивает только публичные страницы и не обходит авторизацию, платный доступ или технические ограничения. Если сайт временно недоступен или изменил разметку, появится понятное сообщение, а карточку можно заполнить вручную.", color = p.inkSoft, fontFamily = Manrope, fontSize = 11.sp, lineHeight = 16.sp)
                }
            }
        }
        SnackbarHost(snackbar, modifier = Modifier.padding(bottom = 8.dp))
    }
}

@Composable
private fun SourceRow(
    rank: Int, source: SourceType, enabled: Boolean, canUp: Boolean, canDown: Boolean,
    onEnabled: (Boolean) -> Unit, onUp: () -> Unit, onDown: () -> Unit,
) {
    val p = DiaryTheme.palette
    val icon: ImageVector = when (source) {
        SourceType.FB2 -> Icons.Rounded.Description
        SourceType.AUTHOR_TODAY, SourceType.SEARCHFLOOR, SourceType.LITMIR, SourceType.LITNET, SourceType.ROYALLIB, SourceType.FLIBUSTA, SourceType.FANTASY_WORLDS -> Icons.Rounded.Public
        else -> Icons.Rounded.Hub
    }
    val title = when (source) { SourceType.FB2 -> "Метаданные файла FB2"; SourceType.AUTHOR_TODAY -> "Author.Today"; SourceType.SEARCHFLOOR -> "Searchfloor"; else -> source.label() }
    val subtitle = when (source) {
        SourceType.FB2 -> "Название, авторы, серия, аннотация и обложка из выбранного файла. Работает без интернета."
        SourceType.AUTHOR_TODAY -> "Публичная карточка произведения: описание, жанры, теги, цикл, статус, обложка."
        SourceType.SEARCHFLOOR -> "Публичный каталог: название, авторы, серия, жанры, статус, число знаков, аннотация, обложка."
        SourceType.LITMIR -> "Публичный каталог: название, авторы, серия, жанры, год, язык, страницы, статус, аннотация, обложка и ключевые слова."
        SourceType.LITNET -> "Публичный каталог: название, авторы, аннотация, жанры, теги, серия/том, год, статус, страницы, обложка."
        SourceType.ROYALLIB -> "Публичный каталог: название, авторы, жанр, обложка; дополнительные сведения — если они опубликованы на странице книги."
        SourceType.FLIBUSTA -> "Публичная карточка книги: название, авторы, аннотация, жанры, серия/том, год, страницы, обложка."
        SourceType.FANTASY_WORLDS -> "Публичный каталог: название, авторы, аннотация, серия/том, год, язык, ISBN, теги и обложка."
        else -> ""
    }
    DiaryCard(shape = RoundedCornerShape(20.dp), color = if (enabled) p.card else p.cardWarm.copy(alpha = 0.7f), contentPadding = PaddingValues(12.dp)) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(shape = CircleShape, color = if (enabled) p.greenPale else p.cardWarm, modifier = Modifier.size(36.dp)) {
                    Box(contentAlignment = Alignment.Center) { Icon(icon, null, tint = if (enabled) p.green else p.inkFaint, modifier = Modifier.size(19.dp)) }
                }
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text("$rank • $title", color = if (enabled) p.ink else p.inkSoft, fontFamily = Manrope, fontWeight = FontWeight.SemiBold, fontSize = 12.5.sp)
                    Text(if (enabled) "Включён" else "Отключён", color = if (enabled) p.green else p.inkFaint, fontFamily = Manrope, fontWeight = FontWeight.Medium, fontSize = 10.sp)
                }
                Switch(
                    checked = enabled, onCheckedChange = onEnabled,
                    colors = SwitchDefaults.colors(checkedThumbColor = p.onGreen, checkedTrackColor = p.green, uncheckedThumbColor = p.inkSoft, uncheckedTrackColor = p.cardWarm, uncheckedBorderColor = p.border),
                )
            }
            Spacer(Modifier.height(5.dp))
            Text(subtitle, color = p.inkSoft, fontFamily = Manrope, fontSize = 11.sp, lineHeight = 16.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(top = 4.dp)) {
                Text("Приоритет", color = p.inkFaint, fontFamily = Manrope, fontSize = 10.sp, modifier = Modifier.weight(1f))
                SoftIconButton(Icons.Rounded.ArrowUpward, "Повысить приоритет $title", onUp, modifier = Modifier.size(34.dp), tint = if (canUp) p.green else p.border)
                SoftIconButton(Icons.Rounded.ArrowDownward, "Понизить приоритет $title", onDown, modifier = Modifier.size(34.dp), tint = if (canDown) p.green else p.border)
            }
        }
    }
}
