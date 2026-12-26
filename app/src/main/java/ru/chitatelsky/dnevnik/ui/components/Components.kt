package ru.chitatelsky.dnevnik.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.HourglassBottom
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.PauseCircle
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import ru.chitatelsky.dnevnik.ui.i18n.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import ru.chitatelsky.dnevnik.ui.i18n.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.text.KeyboardOptions
import ru.chitatelsky.dnevnik.data.model.BookFormat
import ru.chitatelsky.dnevnik.data.model.ReadingStatus
import ru.chitatelsky.dnevnik.data.model.SourceType
import ru.chitatelsky.dnevnik.ui.theme.DiaryTheme
import ru.chitatelsky.dnevnik.ui.theme.Manrope

fun ReadingStatus.label(): String = when (this) {
    ReadingStatus.WANT -> "Хочу прочитать"
    ReadingStatus.READING -> "Читаю"
    ReadingStatus.READ -> "Прочитано"
    ReadingStatus.POSTPONED -> "Отложено"
    ReadingStatus.UNFINISHED -> "Не дочитано"
}

fun ReadingStatus.shortLabel(): String = when (this) {
    ReadingStatus.WANT -> "Хочу прочитать"
    ReadingStatus.READING -> "Читаю"
    ReadingStatus.READ -> "Прочитано"
    ReadingStatus.POSTPONED -> "Отложено"
    ReadingStatus.UNFINISHED -> "Не дочитано"
}

fun ReadingStatus.icon(): ImageVector = when (this) {
    ReadingStatus.WANT -> Icons.Rounded.MenuBook
    ReadingStatus.READING -> Icons.Rounded.AutoStories
    ReadingStatus.READ -> Icons.Rounded.CheckCircle
    ReadingStatus.POSTPONED -> Icons.Rounded.PauseCircle
    ReadingStatus.UNFINISHED -> Icons.Rounded.HourglassBottom
}

fun BookFormat.label(): String = when (this) {
    BookFormat.PAPER -> "Бумажная книга"
    BookFormat.FB2 -> "FB2"
    BookFormat.FB2_ZIP -> "FB2.ZIP"
    BookFormat.EPUB -> "EPUB"
    BookFormat.PDF -> "PDF"
    BookFormat.AUDIO -> "Аудиокнига"
    BookFormat.OTHER -> "Другое"
}

fun SourceType.label(): String = when (this) {
    SourceType.MANUAL -> "Вручную"
    SourceType.FB2 -> "FB2"
    SourceType.AUTHOR_TODAY -> "Author.Today"
    SourceType.SEARCHFLOOR -> "Searchfloor"
    SourceType.LITMIR -> "Litmir"
    SourceType.LITNET -> "Litnet"
    SourceType.ROYALLIB -> "RoyalLib"
    SourceType.FLIBUSTA -> "Flibusta"
    SourceType.FANTASY_WORLDS -> "Fantasy Worlds"
    SourceType.URL -> "Ссылка"
    SourceType.BACKUP -> "Резервная копия"
}

@Composable
fun DiaryCard(
    modifier: Modifier = Modifier,
    color: Color = DiaryTheme.palette.card,
    shape: RoundedCornerShape = RoundedCornerShape(22.dp),
    border: Boolean = true,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val palette = DiaryTheme.palette
    val base = modifier
        .fillMaxWidth()
        .shadow(6.dp, shape, clip = false, ambientColor = palette.shadow, spotColor = palette.shadow)
        .clip(shape)
        .background(color)
        .then(if (border) Modifier.border(1.dp, palette.divider, shape) else Modifier)
        .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
        .padding(contentPadding)
    Box(modifier = base, content = content)
}

@Composable
fun StatusPill(status: ReadingStatus, modifier: Modifier = Modifier, compact: Boolean = false) {
    val p = DiaryTheme.palette
    val (bg, fg) = when (status) {
        ReadingStatus.READING -> p.greenPale to p.greenDeep
        ReadingStatus.READ -> p.green to p.onGreen
        ReadingStatus.WANT -> p.lavenderSoft to p.lavender
        ReadingStatus.POSTPONED -> p.goldSoft to Color(0xFF8A6325)
        ReadingStatus.UNFINISHED -> p.dangerSoft to p.danger
    }
    Surface(modifier = modifier, color = bg, shape = RoundedCornerShape(50)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = if (compact) 8.dp else 10.dp, vertical = if (compact) 4.dp else 5.dp),
        ) {
            Icon(status.icon(), contentDescription = null, tint = fg, modifier = Modifier.size(if (compact) 12.dp else 14.dp))
            Spacer(Modifier.width(4.dp))
            Text(status.shortLabel(), color = fg, fontFamily = Manrope, fontWeight = FontWeight.SemiBold, fontSize = if (compact) 10.sp else 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
fun RatingStars(
    rating: Int?,
    modifier: Modifier = Modifier,
    starSize: Dp = 24.dp,
    onChange: ((Int) -> Unit)? = null,
) {
    val p = DiaryTheme.palette
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        (1..5).forEach { index ->
            val active = rating != null && index <= rating
            Icon(
                imageVector = if (active) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                contentDescription = if (onChange != null) "Оценка $index" else null,
                tint = if (active) p.gold else p.starEmpty,
                modifier = Modifier
                    .size(starSize + 8.dp)
                    .then(
                        if (onChange != null) Modifier.clickable(
                            interactionSource = remember { MutableInteractionSource() }, indication = null,
                        ) { onChange(if (rating == index) 0 else index) } else Modifier
                    )
                    .padding(4.dp),
            )
        }
    }
}

@Composable
fun DiaryChip(
    text: String,
    selected: Boolean = false,
    modifier: Modifier = Modifier,
    leading: (@Composable () -> Unit)? = null,
    onClick: (() -> Unit)? = null,
) {
    val p = DiaryTheme.palette
    val shape = RoundedCornerShape(50)
    val bg = if (selected) p.green else p.card
    val fg = if (selected) p.onGreen else p.inkSoft
    val borderColor = if (selected) p.green else p.border
    Row(
        modifier = modifier
            .clip(shape)
            .background(bg)
            .border(1.dp, borderColor, shape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 13.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leading != null) {
            leading()
            Spacer(Modifier.width(5.dp))
        }
        Text(text, color = fg, fontFamily = Manrope, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium, fontSize = 12.sp, maxLines = 1)
    }
}

@Composable
fun ProgressBar(
    progress: Float,
    modifier: Modifier = Modifier,
    height: Dp = 8.dp,
    color: Color = DiaryTheme.palette.green,
    track: Color = DiaryTheme.palette.greenPale,
) {
    Box(modifier = modifier.fillMaxWidth().height(height).clip(RoundedCornerShape(50)).background(track)) {
        Box(
            Modifier
                .fillMaxWidth(progress.coerceIn(0f, 1f))
                .height(height)
                .clip(RoundedCornerShape(50))
                .background(color)
        )
    }
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier, action: (@Composable () -> Unit)? = null) {
    Row(modifier = modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = text,
            style = MaterialTheme.typography.titleLarge,
            color = DiaryTheme.palette.ink,
            modifier = Modifier.weight(1f),
        )
        if (action != null) action()
    }
}

@Composable
fun SoftIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    filled: Boolean = false,
    tint: Color = DiaryTheme.palette.ink,
    background: Color = Color.Transparent,
) {
    val p = DiaryTheme.palette
    IconButton(
        onClick = onClick,
        modifier = modifier.size(40.dp).clip(CircleShape).background(if (filled) p.card else background),
    ) {
        Icon(icon, contentDescription = contentDescription, tint = tint, modifier = Modifier.size(22.dp))
    }
}

@Composable
fun DiaryTopBar(
    title: String,
    onBack: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    actions: @Composable RowScope.() -> Unit = {},
    subtitle: String? = null,
) {
    val p = DiaryTheme.palette
    Row(
        modifier = modifier.fillMaxWidth().padding(start = if (onBack != null) 6.dp else 18.dp, end = 10.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBack != null) {
            SoftIconButton(Icons.Rounded.ArrowBack, "Назад", onBack)
            Spacer(Modifier.width(2.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.headlineLarge, color = p.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (!subtitle.isNullOrBlank()) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = p.inkSoft)
        }
        actions()
    }
}

@Composable
fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    loading: Boolean = false,
) {
    Button(
        onClick = onClick,
        enabled = enabled && !loading,
        modifier = modifier.height(50.dp),
        shape = RoundedCornerShape(15.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = DiaryTheme.palette.green,
            contentColor = DiaryTheme.palette.onGreen,
            disabledContainerColor = DiaryTheme.palette.greenSoft.copy(alpha = 0.6f),
            disabledContentColor = DiaryTheme.palette.onGreen.copy(alpha = 0.65f),
        ),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
        elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp),
    ) {
        if (loading) CircularProgressIndicator(Modifier.size(18.dp), color = DiaryTheme.palette.onGreen, strokeWidth = 2.dp)
        else if (icon != null) Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
        if (loading || icon != null) Spacer(Modifier.width(8.dp))
        Text(text, fontFamily = Manrope, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, maxLines = 1)
    }
}

@Composable
fun SecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
) {
    val p = DiaryTheme.palette
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.height(50.dp),
        shape = RoundedCornerShape(15.dp),
        border = BorderStroke(1.dp, p.border),
        colors = ButtonDefaults.outlinedButtonColors(containerColor = p.card, contentColor = p.ink, disabledContentColor = p.inkFaint),
        contentPadding = PaddingValues(horizontal = 15.dp, vertical = 10.dp),
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(7.dp))
        }
        Text(text, fontFamily = Manrope, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, maxLines = 1)
    }
}

@Composable
fun DiaryTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
    singleLine: Boolean = true,
    minLines: Int = 1,
    keyboardType: KeyboardType = KeyboardType.Text,
    errorText: String? = null,
    leadingIcon: ImageVector? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
    enabled: Boolean = true,
) {
    val p = DiaryTheme.palette
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label, fontFamily = Manrope) },
        placeholder = placeholder?.let { { Text(it, color = p.inkFaint, fontFamily = Manrope) } },
        modifier = modifier.fillMaxWidth(),
        enabled = enabled,
        singleLine = singleLine,
        minLines = minLines,
        textStyle = MaterialTheme.typography.bodyLarge.copy(color = p.ink),
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        leadingIcon = leadingIcon?.let { { Icon(it, contentDescription = null, tint = p.green) } },
        trailingIcon = trailingIcon,
        isError = errorText != null,
        supportingText = errorText?.let { { Text(it, color = p.danger, fontSize = 11.sp) } },
        shape = RoundedCornerShape(14.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = p.green,
            unfocusedBorderColor = p.border,
            disabledBorderColor = p.divider,
            focusedLabelColor = p.green,
            unfocusedLabelColor = p.inkSoft,
            cursorColor = p.green,
            focusedContainerColor = p.card,
            unfocusedContainerColor = p.card,
            disabledContainerColor = p.cardWarm,
            errorBorderColor = p.danger,
        ),
    )
}

@Composable
fun EmptyState(
    icon: ImageVector,
    title: String,
    text: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    val p = DiaryTheme.palette
    Column(modifier = modifier.fillMaxWidth().padding(28.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(84.dp).clip(CircleShape).background(p.greenPale), contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = null, tint = p.green, modifier = Modifier.size(38.dp))
        }
        Spacer(Modifier.height(16.dp))
        Text(title, style = MaterialTheme.typography.headlineSmall, color = p.ink, textAlign = TextAlign.Center)
        Spacer(Modifier.height(6.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium, color = p.inkSoft, textAlign = TextAlign.Center)
        if (actionLabel != null && onAction != null) {
            Spacer(Modifier.height(18.dp))
            PrimaryButton(actionLabel, onAction)
        }
    }
}

@Composable
fun HorizontalChipRow(
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit,
) {
    Row(
        modifier = modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 18.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}

@Composable
fun CloseIconButton(onClick: () -> Unit, contentDescription: String = "Закрыть") {
    SoftIconButton(Icons.Rounded.Close, contentDescription, onClick, filled = true)
}
