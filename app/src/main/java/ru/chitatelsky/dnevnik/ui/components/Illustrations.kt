package ru.chitatelsky.dnevnik.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.dp
import ru.chitatelsky.dnevnik.ui.theme.DiaryTheme

@Composable
fun BookLogo(modifier: Modifier = Modifier, tint: Color = DiaryTheme.palette.green) {
    val p = DiaryTheme.palette
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        // Sun and warm glow
        drawCircle(Color(0xFFE7B65A), radius = w * 0.105f, center = Offset(w * 0.5f, h * 0.21f))
        // Cover
        val cover = Path().apply {
            moveTo(w * 0.11f, h * 0.37f)
            quadraticBezierTo(w * 0.31f, h * 0.25f, w * 0.5f, h * 0.39f)
            quadraticBezierTo(w * 0.69f, h * 0.25f, w * 0.89f, h * 0.37f)
            lineTo(w * 0.89f, h * 0.83f)
            quadraticBezierTo(w * 0.69f, h * 0.70f, w * 0.5f, h * 0.86f)
            quadraticBezierTo(w * 0.31f, h * 0.70f, w * 0.11f, h * 0.83f)
            close()
        }
        drawPath(cover, tint)
        // Left pages
        val left = Path().apply {
            moveTo(w * 0.16f, h * 0.35f)
            quadraticBezierTo(w * 0.32f, h * 0.28f, w * 0.49f, h * 0.40f)
            lineTo(w * 0.49f, h * 0.78f)
            quadraticBezierTo(w * 0.32f, h * 0.66f, w * 0.16f, h * 0.75f)
            close()
        }
        drawPath(left, Color(0xFFFFF7E6))
        val right = Path().apply {
            moveTo(w * 0.51f, h * 0.40f)
            quadraticBezierTo(w * 0.68f, h * 0.28f, w * 0.84f, h * 0.35f)
            lineTo(w * 0.84f, h * 0.75f)
            quadraticBezierTo(w * 0.68f, h * 0.66f, w * 0.51f, h * 0.78f)
            close()
        }
        drawPath(right, Color(0xFFF5E7CC))
        // Page lines
        val lineColor = Color(0xFFB89A66).copy(alpha = 0.55f)
        listOf(0.45f, 0.51f, 0.57f, 0.63f).forEachIndexed { i, y ->
            drawLine(lineColor, Offset(w * 0.23f, h * (y + 0.015f) - i * h * 0.012f), Offset(w * 0.43f, h * (y + 0.045f)), strokeWidth = w * 0.018f, cap = StrokeCap.Round)
            drawLine(lineColor, Offset(w * 0.58f, h * (y + 0.045f)), Offset(w * 0.77f, h * (y + 0.015f) - i * h * 0.012f), strokeWidth = w * 0.018f, cap = StrokeCap.Round)
        }
        // Bookmark
        val bm = Path().apply {
            moveTo(w * 0.64f, h * 0.33f)
            lineTo(w * 0.73f, h * 0.31f)
            lineTo(w * 0.73f, h * 0.53f)
            lineTo(w * 0.685f, h * 0.49f)
            lineTo(w * 0.64f, h * 0.55f)
            close()
        }
        drawPath(bm, Color(0xFFE2B052))
    }
}

@Composable
fun HomeHeroArt(modifier: Modifier = Modifier) {
    val p = DiaryTheme.palette
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        // warm sun glow
        drawCircle(p.heroCream.copy(alpha = 0.65f), radius = w * 0.36f, center = Offset(w * 0.55f, h * 0.18f))
        drawCircle(Color(0xFFF2DCAF).copy(alpha = 0.45f), radius = w * 0.27f, center = Offset(w * 0.86f, h * 0.2f))
        // shelf
        drawRoundRect(Color(0xFFBD8B62).copy(alpha = 0.65f), Offset(w * 0.33f, h * 0.69f), Size(w * 0.67f, h * 0.075f), CornerRadius(6f, 6f))
        drawLine(Color(0xFF8C6348).copy(alpha = 0.45f), Offset(w * 0.38f, h * 0.745f), Offset(w * 0.98f, h * 0.745f), strokeWidth = h * 0.02f)

        // Plant on the left
        drawRoundRect(Color(0xFFB87451), Offset(w * 0.0f, h * 0.53f), Size(w * 0.105f, h * 0.19f), CornerRadius(12f, 12f))
        drawRoundRect(Color(0xFF995D42), Offset(w * 0.0f, h * 0.53f), Size(w * 0.105f, h * 0.045f), CornerRadius(8f, 8f))
        val leafDark = Color(0xFF315B48).copy(alpha = 0.92f)
        val leafMid = Color(0xFF588163).copy(alpha = 0.90f)
        val leafLight = Color(0xFF7EA280).copy(alpha = 0.78f)
        val stems = listOf(
            Triple(0.050f, 0.53f, 0.095f),
            Triple(0.080f, 0.53f, 0.190f),
            Triple(0.025f, 0.53f, 0.005f),
            Triple(0.055f, 0.53f, 0.035f),
        )
        stems.forEachIndexed { index, (x, y, peak) ->
            val path = Path().apply {
                moveTo(w * x, h * y)
                quadraticBezierTo(w * (x + (peak - x) * 0.3f), h * (y - 0.22f), w * peak, h * (0.12f + index * 0.035f))
            }
            drawPath(path, leafDark, style = Stroke(width = w * 0.009f, cap = StrokeCap.Round))
            val count = if (index == 1) 6 else 4
            repeat(count) { i ->
                val t = 0.2f + i * (0.62f / count)
                val bx = w * (x + (peak - x) * t)
                val by = h * (y - (y - (0.12f + index * 0.035f)) * (1f - (1f - t) * (1f - t)))
                val side = if (i % 2 == 0) -1 else 1
                val leafW = w * (0.070f + index * 0.006f)
                val leafH = h * 0.058f
                rotate(degrees = side * (38f + i * 4f), pivot = Offset(bx, by)) {
                    drawOval(
                        color = when ((i + index) % 3) { 0 -> leafDark; 1 -> leafMid; else -> leafLight },
                        topLeft = Offset(bx - leafW * 0.45f, by - leafH * 0.52f),
                        size = Size(leafW, leafH),
                    )
                }
            }
        }

        // Row of standing books on the right
        data class Spine(val x: Float, val top: Float, val gw: Float, val color: Color, val accent: Color)
        val spines = listOf(
            Spine(0.672f, 0.31f, 0.030f, Color(0xFF435B50), Color(0xFFD9C194)),
            Spine(0.704f, 0.25f, 0.036f, Color(0xFFC5A472), Color(0xFF7F5E46)),
            Spine(0.742f, 0.33f, 0.029f, Color(0xFF9A5D46), Color(0xFFE6C99A)),
            Spine(0.773f, 0.22f, 0.041f, Color(0xFF2D4B40), Color(0xFFDBC38F)),
            Spine(0.817f, 0.29f, 0.034f, Color(0xFFD4BA8C), Color(0xFF996E4E)),
            Spine(0.853f, 0.24f, 0.045f, Color(0xFF7D4B3C), Color(0xFFE4BD7A)),
            Spine(0.902f, 0.35f, 0.032f, Color(0xFF475C55), Color(0xFFC5A879)),
        )
        spines.forEach { s ->
            val top = h * s.top
            val bottom = h * 0.69f
            drawRoundRect(s.color, Offset(w * s.x, top), Size(w * s.gw, bottom - top), CornerRadius(w * 0.005f, w * 0.005f))
            drawLine(Color.White.copy(alpha = 0.13f), Offset(w * (s.x + s.gw * 0.15f), top + 4f), Offset(w * (s.x + s.gw * 0.15f), bottom - 4f), strokeWidth = w * 0.004f)
            drawLine(s.accent.copy(alpha = 0.65f), Offset(w * s.x, top + h * 0.028f), Offset(w * (s.x + s.gw), top + h * 0.028f), strokeWidth = h * 0.011f)
            drawLine(s.accent.copy(alpha = 0.5f), Offset(w * s.x, bottom - h * 0.036f), Offset(w * (s.x + s.gw), bottom - h * 0.036f), strokeWidth = h * 0.008f)
            if (s.gw > 0.038f) drawRoundRect(s.accent.copy(alpha = 0.28f), Offset(w * (s.x + s.gw * 0.26f), top + h * 0.085f), Size(w * s.gw * 0.48f, h * 0.055f), CornerRadius(3f, 3f), style = Stroke(width = 1.2f))
        }
        // Stack of horizontal books in the middle
        val stack = listOf(
            Triple(0.515f, 0.63f, Color(0xFF793F33)),
            Triple(0.525f, 0.588f, Color(0xFFC2A170)),
            Triple(0.507f, 0.548f, Color(0xFF365247)),
        )
        stack.forEachIndexed { i, (x, y, col) ->
            drawRoundRect(col, Offset(w * x, h * y), Size(w * (0.165f - i * 0.008f), h * 0.041f), CornerRadius(w * 0.009f, w * 0.009f))
            drawRoundRect(Color(0xFFF2E3C8), Offset(w * (x + 0.007f), h * (y + 0.008f)), Size(w * (0.151f - i * 0.008f), h * 0.022f), CornerRadius(2f, 2f))
            drawLine(Color(0xFFDFCDAA), Offset(w * (x + 0.02f), h * (y + 0.015f)), Offset(w * (x + 0.145f - i * 0.008f), h * (y + 0.015f)), strokeWidth = 1f)
        }
        // Coffee cup on the shelf left of the books
        drawOval(Color(0xFFB99267).copy(alpha = 0.50f), Offset(w * 0.39f, h * 0.654f), Size(w * 0.106f, h * 0.04f))
        val cupX = w * 0.402f
        val cupY = h * 0.55f
        val cupW = w * 0.078f
        val cupH = h * 0.095f
        drawRoundRect(Color(0xFFF5E7CF), Offset(cupX, cupY), Size(cupW, cupH), CornerRadius(w * 0.016f, w * 0.016f))
        drawOval(Color(0xFF553A2C), Offset(cupX + cupW * 0.07f, cupY + 1f), Size(cupW * 0.86f, h * 0.026f))
        drawArc(Color(0xFFF5E7CF), -80f, 170f, false, Offset(cupX + cupW * 0.70f, cupY + cupH * 0.18f), Size(cupW * 0.48f, cupH * 0.55f), style = Stroke(width = w * 0.012f, cap = StrokeCap.Round))
        // steam
        val steam = Color(0xFFF8F1E3).copy(alpha = 0.62f)
        listOf(-0.008f, 0.010f).forEachIndexed { i, offset ->
            val path = Path().apply {
                moveTo(cupX + cupW * 0.5f + w * offset, cupY - h * 0.015f)
                cubicTo(cupX + cupW * 0.35f + w * offset, cupY - h * 0.075f, cupX + cupW * 0.62f + w * offset, cupY - h * 0.11f, cupX + cupW * 0.48f + w * offset, cupY - h * 0.18f)
            }
            drawPath(path, steam, style = Stroke(width = w * (i + 1) * 0.010f, cap = StrokeCap.Round))
        }
        // a few drifting leaves / light specks
        val specks = listOf(0.18f to 0.16f, 0.24f to 0.25f, 0.60f to 0.10f, 0.93f to 0.16f, 0.15f to 0.42f, 0.48f to 0.47f)
        specks.forEachIndexed { i, (x, y) ->
            drawCircle(Color(0xFFD9B77B).copy(alpha = 0.22f + i * 0.025f), radius = w * (0.006f + i % 3 * 0.003f), center = Offset(w * x, h * y))
        }
    }
}

@Composable
fun AddHeroArt(modifier: Modifier = Modifier) {
    val p = DiaryTheme.palette
    Box(modifier = modifier.clip(RoundedCornerShape(26.dp)).background(Brush.verticalGradient(listOf(Color(0xFFF3E7D3), Color(0xFFE6D0AE))))) {
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            // sun-washed wall shadow
            drawCircle(Color(0xFFFFF5DD).copy(alpha = 0.65f), radius = w * 0.33f, center = Offset(w * 0.60f, h * 0.38f))
            drawOval(Color(0x33745A3E), Offset(w * 0.06f, h * 0.83f), Size(w * 0.88f, h * 0.115f))

            // left plant
            val stemCol = Color(0xFF506A46)
            val leafCols = listOf(Color(0xFF3D6141), Color(0xFF628256), Color(0xFF889D68), Color(0xFF36573D))
            listOf(0.14f to 0.07f, 0.08f to 0.21f, 0.19f to 0.25f, 0.04f to 0.40f, 0.26f to 0.11f).forEachIndexed { index, (cx, top) ->
                val base = Offset(w * 0.17f, h * 0.74f)
                val target = Offset(w * cx, h * (0.16f + top))
                val ctrl = Offset(w * (0.17f + (cx - 0.17f) * 0.15f), h * (0.48f - index * 0.02f))
                val path = Path().apply { moveTo(base.x, base.y); quadraticBezierTo(ctrl.x, ctrl.y, target.x, target.y) }
                drawPath(path, stemCol, style = Stroke(width = w * 0.008f, cap = StrokeCap.Round))
                val steps = if (index == 0) 6 else 4
                repeat(steps) { i ->
                    val t = (i + 1f) / (steps + 1f)
                    val x = (1 - t) * (1 - t) * base.x + 2 * (1 - t) * t * ctrl.x + t * t * target.x
                    val y = (1 - t) * (1 - t) * base.y + 2 * (1 - t) * t * ctrl.y + t * t * target.y
                    val side = if ((i + index) % 2 == 0) -1 else 1
                    val lw = w * (0.074f + (1 - t) * 0.035f)
                    val lh = h * 0.070f
                    rotate(side * (50f - t * 10f), Offset(x, y)) {
                        drawOval(leafCols[(i + index) % leafCols.size], Offset(x - lw * 0.2f, y - lh * 0.5f), Size(lw, lh))
                        drawLine(Color(0xFFDCE0B8).copy(alpha = 0.30f), Offset(x, y), Offset(x - lw * 0.2f, y), strokeWidth = 1.3f)
                    }
                }
            }
            drawRoundRect(Color(0xFFA66A4E), Offset(w * 0.105f, h * 0.71f), Size(w * 0.13f, h * 0.135f), CornerRadius(w * 0.018f, w * 0.018f))
            drawRoundRect(Color(0xFF8E5741), Offset(w * 0.105f, h * 0.71f), Size(w * 0.13f, h * 0.033f), CornerRadius(w * 0.015f, w * 0.015f))

            // Stacked hardcover books, left middle
            val bottomBookTop = h * 0.60f
            drawRoundRect(Color(0xFF8C4C32), Offset(w * 0.24f, bottomBookTop), Size(w * 0.42f, h * 0.17f), CornerRadius(w * 0.016f, w * 0.016f))
            drawRoundRect(Color(0xFFF4E4C5), Offset(w * 0.257f, bottomBookTop + h * 0.018f), Size(w * 0.403f, h * 0.125f), CornerRadius(w * 0.006f, w * 0.006f))
            repeat(5) { i ->
                drawLine(Color(0xFFD2BE9D), Offset(w * 0.269f, bottomBookTop + h * (0.043f + i * 0.019f)), Offset(w * 0.652f, bottomBookTop + h * (0.043f + i * 0.019f)), strokeWidth = 1.2f)
            }
            drawRoundRect(Color(0xFF9B5437), Offset(w * 0.24f, bottomBookTop), Size(w * 0.42f, h * 0.039f), CornerRadius(w * 0.014f, w * 0.014f))
            drawRoundRect(Color(0xFFD7A25D), Offset(w * 0.243f, bottomBookTop + h * 0.012f), Size(w * 0.012f, h * 0.142f), CornerRadius(2f, 2f))
            drawLine(Color(0xFFE0B273).copy(alpha = 0.6f), Offset(w * 0.262f, bottomBookTop + h * 0.025f), Offset(w * 0.648f, bottomBookTop + h * 0.025f), strokeWidth = 2f)

            val topBookTop = h * 0.44f
            drawRoundRect(Color(0xFF3D594C), Offset(w * 0.265f, topBookTop), Size(w * 0.38f, h * 0.16f), CornerRadius(w * 0.016f, w * 0.016f))
            drawRoundRect(Color(0xFFF2E2C3), Offset(w * 0.282f, topBookTop + h * 0.020f), Size(w * 0.362f, h * 0.116f), CornerRadius(w * 0.005f, w * 0.005f))
            repeat(5) { i ->
                drawLine(Color(0xFFD0BA96), Offset(w * 0.295f, topBookTop + h * (0.043f + i * 0.018f)), Offset(w * 0.627f, topBookTop + h * (0.043f + i * 0.018f)), strokeWidth = 1.2f)
            }
            drawRoundRect(Color(0xFF365144), Offset(w * 0.265f, topBookTop), Size(w * 0.38f, h * 0.040f), CornerRadius(w * 0.014f, w * 0.014f))
            drawRoundRect(Color(0xFFD5A456), Offset(w * 0.268f, topBookTop + h * 0.012f), Size(w * 0.013f, h * 0.137f), CornerRadius(2f, 2f))
            // ribbon bookmark
            val ribbon = Path().apply {
                moveTo(w * 0.54f, topBookTop + h * 0.075f)
                lineTo(w * 0.565f, topBookTop + h * 0.075f)
                lineTo(w * 0.572f, topBookTop + h * 0.235f)
                lineTo(w * 0.553f, topBookTop + h * 0.210f)
                lineTo(w * 0.536f, topBookTop + h * 0.245f)
                close()
            }
            drawPath(ribbon, Color(0xFFD5A146))

            // Coffee cup and saucer on the right
            drawOval(Color(0xFFF0D7AF), Offset(w * 0.675f, h * 0.752f), Size(w * 0.27f, h * 0.075f))
            drawOval(Color(0xFFCBA774), Offset(w * 0.675f, h * 0.775f), Size(w * 0.27f, h * 0.050f))
            drawOval(Color(0xFFBD9968), Offset(w * 0.704f, h * 0.778f), Size(w * 0.21f, h * 0.035f))
            val cx = w * 0.728f
            val cy = h * 0.54f
            val cw = w * 0.165f
            val ch = h * 0.20f
            // handle
            drawArc(Color(0xFFD9AE7A), -90f, 210f, false, Offset(cx + cw * 0.78f, cy + ch * 0.24f), Size(cw * 0.50f, ch * 0.46f), style = Stroke(width = w * 0.022f, cap = StrokeCap.Round))
            drawRoundRect(Color(0xFFD8AA74), Offset(cx, cy), Size(cw, ch), CornerRadius(w * 0.036f, w * 0.036f))
            drawOval(Color(0xFF4D2F23), Offset(cx + cw * 0.045f, cy - h * 0.003f), Size(cw * 0.91f, h * 0.065f))
            drawOval(Color(0xFF9B6A43), Offset(cx + cw * 0.10f, cy + h * 0.008f), Size(cw * 0.80f, h * 0.040f))
            drawArc(Color(0xFFF1D5A8).copy(alpha = 0.5f), 190f, 70f, false, Offset(cx + cw * 0.05f, cy + ch * 0.30f), Size(cw * 0.12f, ch * 0.35f), style = Stroke(width = w * 0.012f, cap = StrokeCap.Round))
            // steam
            listOf(-0.018f, 0.012f, 0.038f).forEachIndexed { i, off ->
                val path = Path().apply {
                    moveTo(cx + cw * 0.52f + w * off, cy - h * 0.035f)
                    cubicTo(cx + cw * 0.35f + w * off, cy - h * 0.14f, cx + cw * 0.72f + w * off, cy - h * 0.20f, cx + cw * 0.48f + w * off, cy - h * 0.31f)
                }
                drawPath(path, Color(0xFFFFF7E8).copy(alpha = 0.60f), style = Stroke(width = w * (0.009f + i * 0.002f), cap = StrokeCap.Round))
            }
            // small floating botanical accents
            listOf(0.61f to 0.22f, 0.93f to 0.36f, 0.69f to 0.37f, 0.95f to 0.52f).forEachIndexed { i, (x, y) ->
                rotate(30f + i * 24f, Offset(w * x, h * y)) {
                    drawOval(Color(0xFFA3AE79).copy(alpha = 0.70f), Offset(w * x, h * y), Size(w * 0.030f, h * 0.022f))
                }
            }
        }
    }
}
