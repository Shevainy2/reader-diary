package ru.chitatelsky.dnevnik.ui.screens

import android.content.Context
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
import androidx.compose.material.icons.rounded.History
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.gson.Gson
import ru.chitatelsky.dnevnik.BuildConfig
import ru.chitatelsky.dnevnik.ui.components.DiaryCard
import ru.chitatelsky.dnevnik.ui.components.DiaryTopBar
import ru.chitatelsky.dnevnik.ui.i18n.AppTranslator
import ru.chitatelsky.dnevnik.ui.i18n.Icon
import ru.chitatelsky.dnevnik.ui.i18n.Text
import ru.chitatelsky.dnevnik.ui.theme.DiaryTheme
import ru.chitatelsky.dnevnik.ui.theme.Lora
import ru.chitatelsky.dnevnik.ui.theme.Manrope

private data class UpdateHistoryFile(val versions: List<UpdateVersionDto> = emptyList())
private data class UpdateVersionDto(
    val version: String = "",
    val changes: Map<String, List<String>> = emptyMap(),
)

data class UpdateEntry(val version: String, val changes: List<String>)

/** Reads the localized release notes bundled in assets/updates.json. */
object UpdateHistory {
    fun load(context: Context): List<UpdateEntry> {
        val language = AppTranslator.currentLanguage(context)
        val json = context.assets.open("updates.json").bufferedReader(Charsets.UTF_8).use { it.readText() }
        val parsed = Gson().fromJson(json, UpdateHistoryFile::class.java)
        return parsed?.versions.orEmpty().map { entry ->
            UpdateEntry(entry.version, entry.changes[language] ?: entry.changes["ru"].orEmpty())
        }
    }
}

@Composable
fun UpdateHistoryScreen(onBack: () -> Unit) {
    val p = DiaryTheme.palette
    val context = LocalContext.current
    val history = remember(context.resources.configuration) { UpdateHistory.load(context) }
    Column(
        Modifier.fillMaxSize()
            .background(Brush.verticalGradient(listOf(p.background, p.background, p.backgroundWarm)))
            .statusBarsPadding()
    ) {
        DiaryTopBar(
            title = "История обновлений",
            subtitle = "Что менялось в приложении от версии к версии",
            onBack = onBack,
        )
        LazyColumn(
            modifier = Modifier.fillMaxWidth().weight(1f),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(11.dp),
        ) {
            item {
                DiaryCard(
                    shape = RoundedCornerShape(22.dp),
                    color = p.greenPale.copy(alpha = 0.7f),
                    border = false,
                    contentPadding = PaddingValues(14.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(shape = CircleShape, color = p.goldSoft, modifier = Modifier.size(42.dp)) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Rounded.History, null, tint = p.greenDeep, modifier = Modifier.size(22.dp))
                            }
                        }
                        Spacer(Modifier.width(11.dp))
                        Column(Modifier.weight(1f)) {
                            Text("Что нового", color = p.ink, fontFamily = Lora, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                            Text("v${BuildConfig.VERSION_NAME}", color = p.inkSoft, fontFamily = Manrope, fontWeight = FontWeight.Medium, fontSize = 11.sp)
                        }
                    }
                }
            }
            items(history, key = { it.version }) { entry ->
                UpdateVersionCard(entry = entry, current = entry.version == BuildConfig.VERSION_NAME)
            }
        }
    }
}

@Composable
private fun UpdateVersionCard(entry: UpdateEntry, current: Boolean) {
    val p = DiaryTheme.palette
    DiaryCard(
        shape = RoundedCornerShape(20.dp),
        color = if (current) p.card else p.cardWarm.copy(alpha = 0.65f),
        border = current,
        contentPadding = PaddingValues(14.dp),
    ) {
        Column(Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "v${entry.version}",
                    color = p.ink,
                    fontFamily = Lora,
                    fontWeight = FontWeight.Bold,
                    fontSize = 19.sp,
                    modifier = Modifier.weight(1f),
                )
                if (current) {
                    Surface(shape = RoundedCornerShape(50), color = p.greenPale) {
                        Text(
                            "Текущая версия",
                            color = p.greenDeep,
                            fontFamily = Manrope,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 10.sp,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                        )
                    }
                }
            }
            Spacer(Modifier.height(9.dp))
            entry.changes.forEachIndexed { index, change ->
                Row(Modifier.fillMaxWidth().padding(bottom = if (index == entry.changes.lastIndex) 0.dp else 7.dp)) {
                    Box(
                        Modifier.padding(top = 6.dp).size(5.dp).clip(CircleShape)
                            .background(if (current) p.green else p.inkFaint)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        change,
                        color = p.inkSoft,
                        fontFamily = Manrope,
                        fontSize = 12.sp,
                        lineHeight = 17.sp,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
fun WhatsNewDialog(version: String, onDismiss: () -> Unit, onOpenHistory: () -> Unit) {
    val p = DiaryTheme.palette
    val context = LocalContext.current
    val history = remember(context.resources.configuration) { UpdateHistory.load(context) }
    val entry = history.firstOrNull { it.version == version } ?: history.firstOrNull()
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = p.card,
        title = {
            Text(
                "Что нового",
                style = MaterialTheme.typography.headlineSmall,
                color = p.ink,
            )
        },
        text = {
            Column {
                Text("v$version", color = p.greenDeep, fontFamily = Manrope, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                Spacer(Modifier.height(8.dp))
                entry?.changes.orEmpty().forEachIndexed { index, change ->
                    Row(Modifier.fillMaxWidth().padding(bottom = if (index == entry?.changes.orEmpty().lastIndex) 0.dp else 7.dp)) {
                        Box(Modifier.padding(top = 6.dp).size(5.dp).clip(CircleShape).background(p.green))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            change,
                            color = p.inkSoft,
                            fontFamily = Manrope,
                            fontSize = 12.5.sp,
                            lineHeight = 18.sp,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onOpenHistory) {
                Text("Посмотреть все обновления", color = p.green, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Понятно", color = p.inkSoft)
            }
        },
    )
}
