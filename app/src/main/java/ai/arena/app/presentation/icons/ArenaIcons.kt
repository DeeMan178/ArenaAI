package ai.arena.app.presentation.icons

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import ai.arena.app.presentation.theme.AccentBlue
import ai.arena.app.presentation.theme.AccentViolet

/** Кнопка меню: две горизонтальные линии. */
val MenuLinesIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "MenuLines",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply {
        path(stroke = SolidColor(Color.Black), strokeLineWidth = 2f, strokeLineCap = StrokeCap.Round) {
            moveTo(4f, 9f)
            lineTo(20f, 9f)
            moveTo(4f, 15f)
            lineTo(15f, 15f)
        }
    }.build()
}

/** Звуковая волна — запуск голосового диалога (Live-режим). */
val WaveIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "Wave",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply {
        path(stroke = SolidColor(Color.Black), strokeLineWidth = 2.2f, strokeLineCap = StrokeCap.Round) {
            moveTo(4f, 10f); lineTo(4f, 14f)
            moveTo(8f, 7f); lineTo(8f, 17f)
            moveTo(12f, 3.5f); lineTo(12f, 20.5f)
            moveTo(16f, 7f); lineTo(16f, 17f)
            moveTo(20f, 10f); lineTo(20f, 14f)
        }
    }.build()
}

/** Искра — значок ИИ рядом с ответами модели. */
val SparkleIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "Sparkle",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply {
        path(fill = SolidColor(Color.Black)) {
            moveTo(12f, 2f)
            quadTo(12.6f, 10.4f, 22f, 12f)
            quadTo(12.6f, 13.6f, 12f, 22f)
            quadTo(11.4f, 13.6f, 2f, 12f)
            quadTo(11.4f, 10.4f, 12f, 2f)
            close()
        }
    }.build()
}

/** Логотип ИИ: четырёхлучевая искра с сине-фиолетовым градиентом и мягким «дыханием». */
@Composable
fun SparkleLogo(
    modifier: Modifier = Modifier,
    animated: Boolean = true,
) {
    val transition = rememberInfiniteTransition(label = "sparkle")
    val pulse by transition.animateFloat(
        initialValue = 0.92f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(2000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "pulse",
    )
    val scale = if (animated) pulse else 1f
    val brush = remember { Brush.linearGradient(listOf(AccentBlue, AccentViolet)) }

    Canvas(modifier) {
        val radius = size.minDimension / 2f * 0.94f * scale
        val cx = size.width / 2f
        val cy = size.height / 2f
        val k = radius * 0.14f
        val path = Path().apply {
            moveTo(cx, cy - radius)
            quadraticTo(cx + k, cy - k, cx + radius, cy)
            quadraticTo(cx + k, cy + k, cx, cy + radius)
            quadraticTo(cx - k, cy + k, cx - radius, cy)
            quadraticTo(cx - k, cy - k, cx, cy - radius)
            close()
        }
        drawPath(path, brush)
    }
}

/** Иконка временного (приватного) чата: пунктирный кружок с карандашом. */
@Composable
fun TemporaryChatIcon(
    active: Boolean,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    iconSize: Dp = 24.dp,
) {
    val color = if (active) AccentBlue else Color(0xFFE3E3E3)
    Box(modifier.size(iconSize), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(iconSize)) {
            val stroke = iconSize.toPx() / 24f * 1.8f
            drawCircle(
                color = color,
                radius = this.size.minDimension / 2f - stroke,
                style = Stroke(
                    width = stroke,
                    pathEffect = PathEffect.dashPathEffect(
                        floatArrayOf(stroke * 2.4f, stroke * 2.2f),
                        0f,
                    ),
                ),
            )
        }
        Icon(
            imageVector = Icons.Outlined.Edit,
            contentDescription = contentDescription,
            tint = color,
            modifier = Modifier.size(iconSize * 0.5f),
        )
    }
}
