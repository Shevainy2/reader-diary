package ru.chitatelsky.dnevnik.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material3.HorizontalDivider
import ru.chitatelsky.dnevnik.ui.i18n.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import ru.chitatelsky.dnevnik.ui.i18n.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.chitatelsky.dnevnik.ui.components.AddHeroArt
import ru.chitatelsky.dnevnik.ui.components.DiaryCard
import ru.chitatelsky.dnevnik.ui.components.DiaryTopBar
import ru.chitatelsky.dnevnik.ui.theme.DiaryTheme
import ru.chitatelsky.dnevnik.ui.theme.Manrope

@Composable
fun AddScreen(
    onBack: () -> Unit,
    onImportFb2: () -> Unit,
    onBatchImport: () -> Unit,
    onOnlineSearch: () -> Unit,
    onAddByLink: () -> Unit,
    onManualAdd: () -> Unit,
) {
    val p = DiaryTheme.palette
    LazyColumn(
        modifier = Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(p.background, p.background, p.backgroundWarm))).statusBarsPadding(),
        contentPadding = PaddingValues(bottom = 22.dp),
    ) {
        item { DiaryTopBar("Добавить книгу", onBack = onBack) }
        item {
            DiaryCard(
                modifier = Modifier.padding(horizontal = 16.dp),
                contentPadding = PaddingValues(vertical = 4.dp, horizontal = 2.dp),
                shape = RoundedCornerShape(24.dp),
            ) {
                Column {
                    AddOptionRow(
                        icon = Icons.Outlined.Description,
                        title = "Импорт из файла FB2",
                        subtitle = "Загрузите книгу и получите название, автора, обложку и серию",
                        onClick = onImportFb2,
                    )
                    OptionDivider()
                    AddOptionRow(
                        icon = Icons.Outlined.Public,
                        title = "Поиск в интернете",
                        subtitle = "Найдите книгу по названию, автору, серии или ISBN",
                        onClick = onOnlineSearch,
                    )
                    OptionDivider()
                    AddOptionRow(
                        icon = Icons.Outlined.Link,
                        title = "Добавить по ссылке",
                        subtitle = "Вставьте прямую ссылку на книгу — прочитаем публичные данные из поддерживаемого каталога",
                        onClick = onAddByLink,
                    )
                    OptionDivider()
                    AddOptionRow(
                        icon = Icons.Outlined.Edit,
                        title = "Добавить вручную",
                        subtitle = "Заполните карточку сами — только самые важные поля",
                        onClick = onManualAdd,
                    )
                }
            }
        }
        item {
            Text(
                "Быстрый импорт",
                style = MaterialTheme.typography.titleLarge,
                color = p.ink,
                modifier = Modifier.padding(start = 18.dp, end = 18.dp, top = 22.dp, bottom = 10.dp),
            )
        }
        item {
            DiaryCard(
                modifier = Modifier.padding(horizontal = 16.dp),
                contentPadding = PaddingValues(4.dp),
                shape = RoundedCornerShape(22.dp),
                onClick = onBatchImport,
            ) {
                AddOptionRow(
                    icon = Icons.Rounded.Inventory2,
                    title = "Массовый импорт FB2",
                    subtitle = "Выберите сразу несколько файлов — проверим дубликаты и покажем прогресс",
                    onClick = onBatchImport,
                )
            }
        }
        item {
            AddHeroArt(
                Modifier
                    .padding(start = 14.dp, end = 14.dp, top = 16.dp)
                    .fillMaxWidth()
                    .height(220.dp)
            )
        }
    }
}

@Composable
private fun AddOptionRow(icon: ImageVector, title: String, subtitle: String, onClick: () -> Unit) {
    val p = DiaryTheme.palette
    Row(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).clickable(onClick = onClick).padding(horizontal = 13.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Surface(shape = CircleShape, color = p.greenPale, modifier = Modifier.size(44.dp)) {
            Box(contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription = null, tint = p.green, modifier = Modifier.size(23.dp))
            }
        }
        Spacer(Modifier.width(13.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = p.ink, fontFamily = Manrope, fontWeight = FontWeight.Bold, fontSize = 14.5.sp, lineHeight = 19.sp)
            Spacer(Modifier.height(2.dp))
            Text(subtitle, color = p.inkSoft, fontFamily = Manrope, fontWeight = FontWeight.Normal, fontSize = 11.5.sp, lineHeight = 16.sp)
        }
    }
}

@Composable
private fun OptionDivider() {
    val p = DiaryTheme.palette
    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), thickness = 1.dp, color = p.divider)
}
