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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Save
import ru.chitatelsky.dnevnik.ui.i18n.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import ru.chitatelsky.dnevnik.ui.i18n.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import ru.chitatelsky.dnevnik.ui.components.DiaryCard
import ru.chitatelsky.dnevnik.ui.components.DiaryChip
import ru.chitatelsky.dnevnik.ui.components.DiaryTextField
import ru.chitatelsky.dnevnik.ui.components.DiaryTopBar
import ru.chitatelsky.dnevnik.ui.components.HorizontalChipRow
import ru.chitatelsky.dnevnik.ui.components.PrimaryButton
import ru.chitatelsky.dnevnik.ui.components.ProgressBar
import ru.chitatelsky.dnevnik.ui.components.label
import ru.chitatelsky.dnevnik.ui.theme.DiaryTheme
import ru.chitatelsky.dnevnik.ui.theme.Manrope
import ru.chitatelsky.dnevnik.ui.viewmodels.GoalsViewModel
import java.time.LocalDate
import kotlin.math.roundToInt

@Composable
fun GoalsScreen(
    onBack: () -> Unit,
    viewModel: GoalsViewModel = hiltViewModel(),
) {
    val p = DiaryTheme.palette
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val i18nContext = LocalContext.current
    val showLocalizedMessage: suspend (String) -> Unit = { snackbar.showSnackbar(AppTranslator.translate(i18nContext, it)) }
    val scope = rememberCoroutineScope()
    var booksText by remember { mutableStateOf("") }
    var pagesText by remember { mutableStateOf("") }
    var personalText by remember { mutableStateOf("") }
    val goalKey = state.selectedYear to state.goal?.updatedAt
    LaunchedEffect(goalKey) {
        booksText = state.goal?.targetBooks?.toString().orEmpty()
        pagesText = state.goal?.targetPages?.toString().orEmpty()
        personalText = state.goal?.personalGoal.orEmpty()
    }
    val years = (state.years + state.selectedYear + (LocalDate.now().year + 1)).distinct().sortedDescending()
    val stats = state.stats

    Column(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(p.background, p.background, p.backgroundWarm))).statusBarsPadding()) {
        DiaryTopBar("Читательские цели", onBack = onBack, subtitle = "Цели считаются автоматически по вашей библиотеке")
        LazyColumn(Modifier.fillMaxWidth().weight(1f), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                HorizontalChipRow(modifier = Modifier.padding(horizontal = 0.dp)) {
                    years.forEach { year ->
                        DiaryChip(year.toString(), selected = state.selectedYear == year) { viewModel.selectYear(year) }
                    }
                }
            }
            item {
                DiaryCard(shape = RoundedCornerShape(22.dp), contentPadding = PaddingValues(15.dp), color = p.card) {
                    Column {
                        Text("Результат за ${state.selectedYear} год", style = MaterialTheme.typography.titleLarge, color = p.ink)
                        Spacer(Modifier.height(11.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            ResultTile("Прочитано книг", stats?.booksReadInYear ?: 0, Modifier.weight(1f))
                            ResultTile("Прочитано страниц", stats?.pagesReadInYear ?: 0, Modifier.weight(1f))
                        }
                    }
                }
            }
            if (state.goal != null && stats != null) {
                val g = state.goal!!
                val reached = (g.targetBooks?.let { stats.booksReadInYear >= it } == true) || (g.targetPages?.let { stats.pagesReadInYear >= it } == true)
                if (reached) {
                    item {
                        DiaryCard(color = p.greenPale, border = false, shape = RoundedCornerShape(20.dp), contentPadding = PaddingValues(14.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.EmojiEvents, null, tint = p.gold, modifier = Modifier.size(28.dp))
                                Spacer(Modifier.width(10.dp))
                                Column {
                                    Text("Цель достигнута — поздравляем!", color = p.greenDeep, fontFamily = Manrope, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                    Text("Отличный результат. Можно поставить новую цель или сохранить эту и двигаться дальше.", color = p.greenDeep.copy(alpha = 0.8f), fontFamily = Manrope, fontSize = 11.5.sp, lineHeight = 16.sp)
                                }
                            }
                        }
                    }
                }
                item {
                    DiaryCard(shape = RoundedCornerShape(22.dp), contentPadding = PaddingValues(15.dp), color = p.card) {
                        Column {
                            Text("Текущий прогресс", style = MaterialTheme.typography.titleMedium, color = p.ink)
                            Spacer(Modifier.height(10.dp))
                            g.targetBooks?.let { GoalMiniProgress("Книги", stats.booksReadInYear, it, "книг") ; Spacer(Modifier.height(10.dp)) }
                            g.targetPages?.let { GoalMiniProgress("Страницы", stats.pagesReadInYear, it, "стр.") }
                        }
                    }
                }
            }
            item {
                DiaryCard(shape = RoundedCornerShape(22.dp), contentPadding = PaddingValues(15.dp), color = p.card) {
                    Column {
                        Text("Цель на ${state.selectedYear} год", style = MaterialTheme.typography.titleLarge, color = p.ink)
                        Spacer(Modifier.height(4.dp))
                        Text("Заполните то, что для вас важно. Пустое поле означает, что цель по этому показателю не задана.", color = p.inkSoft, fontFamily = Manrope, fontSize = 11.5.sp, lineHeight = 16.sp)
                        Spacer(Modifier.height(12.dp))
                        DiaryTextField(booksText, { booksText = it.filter(Char::isDigit).take(6) }, "Количество книг на год", placeholder = "Например, 20", keyboardType = KeyboardType.Number)
                        Spacer(Modifier.height(9.dp))
                        DiaryTextField(pagesText, { pagesText = it.filter(Char::isDigit).take(9) }, "Количество страниц на год", placeholder = "Например, 5000", keyboardType = KeyboardType.Number)
                        Spacer(Modifier.height(9.dp))
                        DiaryTextField(personalText, { personalText = it.take(600) }, "Личная цель", placeholder = "Например: читать 20 минут каждый вечер", singleLine = false, minLines = 3)
                        Spacer(Modifier.height(14.dp))
                        PrimaryButton(
                            "Сохранить цель",
                            {
                                val books = booksText.toIntOrNull()
                                val pages = pagesText.toIntOrNull()
                                if (books != null && books <= 0) { scope.launch { showLocalizedMessage("Количество книг должно быть больше нуля") }; return@PrimaryButton }
                                if (pages != null && pages <= 0) { scope.launch { showLocalizedMessage("Количество страниц должно быть больше нуля") }; return@PrimaryButton }
                                if (books == null && pages == null && personalText.isBlank()) { scope.launch { showLocalizedMessage("Заполните хотя бы одну цель") }; return@PrimaryButton }
                                viewModel.saveGoal(state.selectedYear, books, pages, personalText.ifBlank { null })
                                scope.launch { showLocalizedMessage("Цель на ${state.selectedYear} год сохранена") }
                            },
                            Modifier.fillMaxWidth(),
                            icon = Icons.Rounded.Save,
                        )
                    }
                }
            }
        }
        SnackbarHost(snackbar, modifier = Modifier.padding(bottom = 8.dp))
    }
}

@Composable
private fun ResultTile(label: String, value: Int, modifier: Modifier = Modifier) {
    val p = DiaryTheme.palette
    Column(modifier.background(p.cardWarm, RoundedCornerShape(16.dp)).padding(horizontal = 12.dp, vertical = 10.dp)) {
        Text(label, color = p.inkSoft, fontFamily = Manrope, fontSize = 10.5.sp)
        Text(if (value >= 1000) String.format("%,d", value).replace(',', ' ') else value.toString(), color = p.ink, fontFamily = ru.chitatelsky.dnevnik.ui.theme.Lora, fontWeight = FontWeight.Bold, fontSize = 23.sp)
    }
}

@Composable
private fun GoalMiniProgress(label: String, current: Int, target: Int, unit: String) {
    val p = DiaryTheme.palette
    val fraction = (current.toFloat() / target).coerceIn(0f, 1f)
    val percent = (current * 100f / target).roundToInt().coerceAtMost(100)
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("$label: $current из $target $unit", color = p.ink, fontFamily = Manrope, fontWeight = FontWeight.Medium, fontSize = 12.sp, modifier = Modifier.weight(1f))
            Text("$percent%", color = p.green, fontFamily = Manrope, fontWeight = FontWeight.Bold, fontSize = 12.sp)
        }
        Spacer(Modifier.height(6.dp))
        ProgressBar(fraction, height = 8.dp)
    }
}
