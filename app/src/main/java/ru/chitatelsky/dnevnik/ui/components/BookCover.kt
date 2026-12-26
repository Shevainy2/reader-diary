package ru.chitatelsky.dnevnik.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import ru.chitatelsky.dnevnik.ui.i18n.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import ru.chitatelsky.dnevnik.ui.theme.DiaryTheme
import ru.chitatelsky.dnevnik.ui.theme.Lora
import ru.chitatelsky.dnevnik.ui.theme.Manrope
import java.io.File

/**
 * A large book cover with a designed fallback. Local files are preferred;
 * remote URLs (for online previews) are supported by Coil's disk cache.
 */
@Composable
fun BookCover(
    title: String,
    author: String,
    modifier: Modifier = Modifier,
    coverFile: String? = null,
    coverUrl: String? = null,
    radius: Dp = 12.dp,
    shadow: Boolean = false,
    aspectRatio: Float = 0.667f,
    onClick: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    val shape = RoundedCornerShape(radius)
    val file = remember(coverFile) {
        coverFile?.takeIf { it.isNotBlank() && File(it).name == it }?.let { File(context.filesDir, "covers/$it") }
    }
    val model: Any? = when {
        file != null && file.exists() -> file
        !coverUrl.isNullOrBlank() -> coverUrl
        else -> null
    }
    val shadowModifier = if (shadow) Modifier.shadow(8.dp, shape, clip = false, ambientColor = Color(0x40332211), spotColor = Color(0x40332211)) else Modifier
    Box(
        modifier = modifier
            .then(shadowModifier)
            .aspectRatio(aspectRatio)
            .clip(shape)
            .background(DiaryTheme.palette.cardWarm)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
    ) {
        FallbackBookCover(title = title, author = author, modifier = Modifier.fillMaxSize())
        if (model != null) {
            AsyncImage(
                model = model,
                contentDescription = "Обложка книги «$title»",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

@Composable
fun FallbackBookCover(title: String, author: String, modifier: Modifier = Modifier, seed: String = title) {
    val palette = DiaryTheme.palette
    val palettes = listOf(
        listOf(Color(0xFF153C43), Color(0xFF0A202D), Color(0xFFDAB46E)),
        listOf(Color(0xFF643A44), Color(0xFF2C1D2C), Color(0xFFF0CB97)),
        listOf(Color(0xFF385746), Color(0xFF172F29), Color(0xFFE7CE8C)),
        listOf(Color(0xFF4B466E), Color(0xFF232344), Color(0xFFE8C5AD)),
        listOf(Color(0xFF9B5D3F), Color(0xFF4A2C29), Color(0xFFF8DBA4)),
    )
    val colors = palettes[(seed.hashCode() and Int.MAX_VALUE) % palettes.size]
    val letters = title.trim().split(Regex("\\s+")).filter { it.isNotBlank() }.take(2).joinToString("") { it.first().uppercase() }.ifBlank { "К" }
    Box(modifier = modifier.background(Brush.linearGradient(listOf(colors[0], colors[1])))) {
        Canvas(Modifier.fillMaxSize()) {
            drawCircle(colors[2].copy(alpha = 0.18f), radius = size.width * 0.42f, center = Offset(size.width * 0.70f, size.height * 0.33f))
            drawCircle(colors[2].copy(alpha = 0.12f), radius = size.width * 0.25f, center = Offset(size.width * 0.27f, size.height * 0.70f))
            val path = Path().apply {
                moveTo(0f, size.height * 0.77f)
                cubicTo(size.width * 0.25f, size.height * 0.68f, size.width * 0.55f, size.height * 0.84f, size.width, size.height * 0.72f)
                lineTo(size.width, size.height)
                lineTo(0f, size.height)
                close()
            }
            drawPath(path, colors[2].copy(alpha = 0.11f))
            drawLine(colors[2].copy(alpha = 0.45f), Offset(size.width * 0.08f, size.height * 0.08f), Offset(size.width * 0.08f, size.height * 0.92f), strokeWidth = size.width * 0.012f)
            drawRect(color = colors[2].copy(alpha = 0.28f), topLeft = Offset(size.width * 0.06f, size.height * 0.06f), size = Size(size.width * 0.88f, size.height * 0.88f), style = Stroke(width = size.width * 0.006f))
        }
        Column(
            modifier = Modifier.fillMaxSize().padding(horizontal = 13.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = title.uppercase(),
                color = colors[2],
                fontFamily = Lora,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
                lineHeight = 17.sp,
                textAlign = TextAlign.Center,
                maxLines = 4,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.weight(1f))
            Text(letters, color = colors[2].copy(alpha = 0.65f), fontFamily = Lora, fontWeight = FontWeight.Bold, fontSize = 30.sp)
            Spacer(Modifier.weight(1f))
            Text(
                text = author.uppercase(),
                color = colors[2].copy(alpha = 0.86f),
                fontFamily = Manrope,
                fontWeight = FontWeight.SemiBold,
                fontSize = 8.sp,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
