package ru.chitatelsky.dnevnik.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.gson.Gson
import ru.chitatelsky.dnevnik.ui.components.DiaryCard
import ru.chitatelsky.dnevnik.ui.components.DiaryTopBar
import ru.chitatelsky.dnevnik.ui.i18n.AppTranslator
import ru.chitatelsky.dnevnik.ui.i18n.Icon
import ru.chitatelsky.dnevnik.ui.i18n.Text
import ru.chitatelsky.dnevnik.ui.theme.DiaryTheme
import ru.chitatelsky.dnevnik.ui.theme.Manrope

private data class HelpGuideDto(
    val subtitle: String = "",
    val intro: String = "",
    val sections: List<HelpSectionDto> = emptyList(),
)

private data class HelpSectionDto(
    val title: String = "",
    val paragraphs: List<String> = emptyList(),
    val steps: List<String> = emptyList(),
)

private object HelpGuideLoader {
    private val gson = Gson()

    fun load(context: android.content.Context, language: String): HelpGuideDto {
        val localized = runCatching {
            context.assets.open("help/guide_$language.json").bufferedReader(Charsets.UTF_8).use { it.readText() }
        }.getOrNull()
        val raw = localized ?: context.assets.open("help/guide_ru.json").bufferedReader(Charsets.UTF_8).use { it.readText() }
        return runCatching { gson.fromJson(raw, HelpGuideDto::class.java) }.getOrNull()
            ?.takeIf { it.sections.isNotEmpty() }
            ?: HelpGuideDto(subtitle = "Читательский дневник", intro = "Не удалось загрузить инструкцию.")
    }
}

@Composable
fun HelpScreen(onBack: () -> Unit) {
    val p = DiaryTheme.palette
    val context = LocalContext.current
    val language = AppTranslator.currentLanguage(context)
    val guide = remember(language) { HelpGuideLoader.load(context, language) }
    var expanded by remember { mutableStateOf(setOf(0)) }

    Column(
        Modifier.fillMaxSize()
            .background(Brush.verticalGradient(listOf(p.background, p.background, p.backgroundWarm)))
            .statusBarsPadding(),
    ) {
        DiaryTopBar(title = "Инструкция", subtitle = guide.subtitle, onBack = onBack)
        LazyColumn(
            modifier = Modifier.fillMaxWidth().weight(1f),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 28.dp),
        ) {
            item {
                DiaryCard(
                    shape = RoundedCornerShape(20.dp),
                    color = p.greenPale.copy(alpha = 0.72f),
                    border = false,
                    contentPadding = PaddingValues(16.dp),
                ) {
                    Text(
                        guide.intro,
                        color = p.greenDeep,
                        fontFamily = Manrope,
                        fontSize = 12.5.sp,
                        lineHeight = 18.sp,
                    )
                }
                Spacer(Modifier.height(10.dp))
            }
            itemsIndexed(guide.sections) { index, section ->
                val isExpanded = index in expanded
                DiaryCard(
                    shape = RoundedCornerShape(20.dp),
                    contentPadding = PaddingValues(0.dp),
                    onClick = {
                        expanded = if (isExpanded) expanded - index else expanded + index
                    },
                ) {
                    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                section.title,
                                color = p.ink,
                                fontFamily = Manrope,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                lineHeight = 19.sp,
                                modifier = Modifier.weight(1f),
                            )
                            Icon(
                                if (isExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                null,
                                tint = p.green,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                        if (isExpanded) {
                            Spacer(Modifier.height(10.dp))
                            section.paragraphs.forEach { paragraph ->
                                Text(
                                    paragraph,
                                    color = p.inkSoft,
                                    fontFamily = Manrope,
                                    fontSize = 12.5.sp,
                                    lineHeight = 19.sp,
                                    modifier = Modifier.padding(bottom = 8.dp),
                                )
                            }
                            section.steps.forEachIndexed { stepIndex, step ->
                                Row(Modifier.fillMaxWidth().padding(bottom = 9.dp), verticalAlignment = Alignment.Top) {
                                    Surface(shape = CircleShape, color = p.greenPale, modifier = Modifier.size(24.dp)) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                "${stepIndex + 1}",
                                                color = p.greenDeep,
                                                fontFamily = Manrope,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 11.sp,
                                            )
                                        }
                                    }
                                    Spacer(Modifier.width(9.dp))
                                    Text(
                                        step,
                                        color = p.inkSoft,
                                        fontFamily = Manrope,
                                        fontSize = 12.5.sp,
                                        lineHeight = 19.sp,
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(9.dp))
            }
        }
    }
}
