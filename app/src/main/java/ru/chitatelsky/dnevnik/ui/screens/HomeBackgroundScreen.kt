package ru.chitatelsky.dnevnik.ui.screens

import androidx.compose.foundation.Image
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
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ru.chitatelsky.dnevnik.data.model.HomeBackground
import ru.chitatelsky.dnevnik.data.model.HomeBackgroundMode
import ru.chitatelsky.dnevnik.data.model.HomeBackgroundSchedule
import ru.chitatelsky.dnevnik.ui.components.DiaryCard
import ru.chitatelsky.dnevnik.ui.components.DiaryTopBar
import ru.chitatelsky.dnevnik.ui.components.rememberTodayDate
import ru.chitatelsky.dnevnik.ui.i18n.Icon
import ru.chitatelsky.dnevnik.ui.i18n.Text
import ru.chitatelsky.dnevnik.ui.theme.DiaryTheme
import ru.chitatelsky.dnevnik.ui.theme.Lora
import ru.chitatelsky.dnevnik.ui.theme.Manrope
import ru.chitatelsky.dnevnik.ui.theme.drawableRes
import ru.chitatelsky.dnevnik.ui.theme.cropAlignment
import ru.chitatelsky.dnevnik.ui.theme.optionLabel
import ru.chitatelsky.dnevnik.ui.theme.scheduleLabel
import ru.chitatelsky.dnevnik.ui.viewmodels.AppViewModel

@Composable
fun HomeBackgroundScreen(
    appViewModel: AppViewModel = hiltViewModel(),
    onBack: () -> Unit,
) {
    val p = DiaryTheme.palette
    val settings by appViewModel.settings.collectAsStateWithLifecycle()
    val today by rememberTodayDate()
    val autoSelected = settings.homeBackgroundMode == HomeBackgroundMode.AUTO
    val current = HomeBackgroundSchedule.resolve(today, settings.homeBackgroundMode, settings.homeBackground)

    Column(
        Modifier.fillMaxSize()
            .background(Brush.verticalGradient(listOf(p.background, p.background, p.backgroundWarm)))
            .statusBarsPadding(),
    ) {
        DiaryTopBar(title = "Фон главного экрана", onBack = onBack)
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 30.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Text(
                    "Выберите, что показывать в верхней части главного экрана. Можно включить автоматическую смену по праздникам или закрепить один фон.",
                    color = p.inkSoft, fontFamily = Manrope, fontSize = 12.sp, lineHeight = 18.sp,
                )
            }
            item {
                DiaryCard(
                    onClick = { appViewModel.setHomeBackgroundAuto() },
                    color = if (autoSelected) p.greenPale.copy(alpha = 0.72f) else p.card,
                    shape = RoundedCornerShape(22.dp),
                    contentPadding = PaddingValues(14.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(shape = CircleShape, color = p.goldSoft, modifier = Modifier.size(42.dp)) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Rounded.CalendarMonth, null, tint = p.greenDeep, modifier = Modifier.size(22.dp))
                            }
                        }
                        Spacer(Modifier.width(11.dp))
                        Column(Modifier.weight(1f)) {
                            Text("Автоматически по праздникам", color = p.ink, fontFamily = Manrope, fontWeight = FontWeight.Bold, fontSize = 13.5.sp)
                            Spacer(Modifier.height(2.dp))
                            Text(
                                "За 7 дней до праздника и до его окончания. В обычные дни — повседневный фон.",
                                color = p.inkSoft, fontFamily = Manrope, fontSize = 10.5.sp, lineHeight = 15.sp,
                            )
                        }
                        Spacer(Modifier.width(6.dp))
                        Icon(
                            if (autoSelected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                            null,
                            tint = if (autoSelected) p.green else p.inkFaint,
                            modifier = Modifier.size(23.dp),
                        )
                    }
                }
            }
            item {
                Text(
                    "ИЛИ ВЫБЕРИТЕ ФОН ВРУЧНУЮ", color = p.inkSoft, fontFamily = Manrope, fontWeight = FontWeight.Bold,
                    fontSize = 10.sp, letterSpacing = 1.sp, modifier = Modifier.padding(start = 4.dp, top = 4.dp),
                )
            }
            items(HomeBackground.entries, key = { it.name }) { background ->
                BackgroundOptionCard(
                    background = background,
                    selected = !autoSelected && settings.homeBackground == background,
                    current = current == background,
                    onClick = { appViewModel.setHomeBackground(background) },
                )
            }
            item {
                Text(
                    "Отметка «Сейчас» показывает фон, который будет на главной сегодня. Автоматический выбор включается за 7 дней до праздника и возвращает повседневный фон на следующий день после него.",
                    color = p.inkFaint, fontFamily = Manrope, fontSize = 10.5.sp, lineHeight = 15.sp,
                    modifier = Modifier.padding(start = 4.dp, end = 4.dp, top = 2.dp),
                )
            }
        }
    }
}

@Composable
private fun BackgroundOptionCard(
    background: HomeBackground,
    selected: Boolean,
    current: Boolean,
    onClick: () -> Unit,
) {
    val p = DiaryTheme.palette
    DiaryCard(
        onClick = onClick,
        color = if (selected) p.greenPale.copy(alpha = 0.72f) else p.card,
        shape = RoundedCornerShape(22.dp),
        contentPadding = PaddingValues(10.dp),
    ) {
        Column {
            Box(Modifier.fillMaxWidth().height(92.dp).clip(RoundedCornerShape(16.dp))) {
                Image(
                    painter = painterResource(background.drawableRes),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    alignment = background.cropAlignment,
                    modifier = Modifier.matchParentSize(),
                )
                Box(
                    Modifier.matchParentSize().background(
                        Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.64f)))
                    )
                )
                Text(
                    background.optionLabel,
                    color = Color(0xFFFFF8EC), fontFamily = Lora, fontWeight = FontWeight.Bold, fontSize = 14.sp,
                    modifier = Modifier.align(Alignment.BottomStart).padding(start = 10.dp, end = 10.dp, bottom = 8.dp),
                )
                if (current) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = Color(0xFF214A34).copy(alpha = 0.92f),
                        modifier = Modifier.align(Alignment.TopEnd).padding(8.dp),
                    ) {
                        Text(
                            "Сейчас",
                            color = Color(0xFFFFF8EC), fontFamily = Manrope, fontWeight = FontWeight.SemiBold,
                            fontSize = 9.5.sp, modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        )
                    }
                }
            }
            Spacer(Modifier.height(7.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    background.scheduleLabel,
                    color = p.inkSoft, fontFamily = Manrope, fontSize = 10.5.sp,
                    modifier = Modifier.weight(1f).padding(start = 4.dp),
                )
                Icon(
                    if (selected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                    null,
                    tint = if (selected) p.green else p.inkFaint,
                    modifier = Modifier.size(22.dp),
                )
                Spacer(Modifier.width(3.dp))
            }
        }
    }
}
