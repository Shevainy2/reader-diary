package ru.chitatelsky.dnevnik.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.PersonOutline
import ru.chitatelsky.dnevnik.ui.i18n.Icon
import androidx.compose.material3.Surface
import ru.chitatelsky.dnevnik.ui.i18n.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.chitatelsky.dnevnik.ui.navigation.Routes
import ru.chitatelsky.dnevnik.ui.theme.DiaryTheme
import ru.chitatelsky.dnevnik.ui.theme.Manrope

private data class BottomItem(val route: String, val label: String, val icon: ImageVector)

@Composable
fun ReaderBottomBar(
    selectedRoute: String,
    onNavigate: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val p = DiaryTheme.palette
    val items = listOf(
        BottomItem(Routes.HOME, "Главная", Icons.Rounded.Home),
        BottomItem(Routes.LIBRARY, "Библиотека", Icons.Rounded.AutoStories),
        BottomItem(Routes.STATS, "Статистика", Icons.Rounded.BarChart),
        BottomItem(Routes.PROFILE, "Профиль", Icons.Rounded.PersonOutline),
    )
    Box(modifier.fillMaxWidth().background(p.card).navigationBarsPadding()) {
        Surface(
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            color = p.card,
            shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp),
            border = BorderStroke(1.dp, p.divider),
            shadowElevation = 14.dp,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().height(64.dp).padding(horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                BottomTab(items[0], selectedRoute, onNavigate, Modifier.weight(1f))
                BottomTab(items[1], selectedRoute, onNavigate, Modifier.weight(1f))
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    Box(
                        modifier = Modifier
                            .size(58.dp)
                            .shadow(12.dp, CircleShape, clip = false, ambientColor = p.green.copy(alpha = 0.45f), spotColor = p.green.copy(alpha = 0.45f))
                            .clip(CircleShape)
                            .background(p.green)
                            .clickable { onNavigate(Routes.ADD) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = "Добавить книгу", tint = p.onGreen, modifier = Modifier.size(31.dp))
                    }
                }
                BottomTab(items[2], selectedRoute, onNavigate, Modifier.weight(1f))
                BottomTab(items[3], selectedRoute, onNavigate, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun BottomTab(item: BottomItem, selectedRoute: String, onNavigate: (String) -> Unit, modifier: Modifier = Modifier) {
    val p = DiaryTheme.palette
    val selected = selectedRoute == item.route
    Column(
        modifier = modifier
            .padding(horizontal = 2.dp, vertical = 3.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(if (selected) p.greenPale else Color.Transparent)
            .clickable { onNavigate(item.route) }
            .padding(vertical = 5.dp, horizontal = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            imageVector = item.icon,
            contentDescription = item.label,
            tint = if (selected) p.greenDeep else p.inkSoft,
            modifier = Modifier.size(22.dp),
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = item.label,
            color = if (selected) p.greenDeep else p.inkSoft,
            fontFamily = Manrope,
            fontSize = 10.sp,
            lineHeight = 12.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1,
        )
    }
}
