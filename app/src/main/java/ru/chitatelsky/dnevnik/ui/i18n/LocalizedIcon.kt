package ru.chitatelsky.dnevnik.ui.i18n

import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext

/** Material Icon with its accessibility contentDescription localized as well. */
@Composable
fun Icon(
    imageVector: ImageVector,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    tint: Color = LocalContentColor.current,
) {
    val context = LocalContext.current
    val localizedDescription = remember(contentDescription, context.resources.configuration) {
        contentDescription?.let { AppTranslator.translate(context, it) }
    }
    androidx.compose.material3.Icon(
        imageVector = imageVector,
        contentDescription = localizedDescription,
        modifier = modifier,
        tint = tint,
    )
}
