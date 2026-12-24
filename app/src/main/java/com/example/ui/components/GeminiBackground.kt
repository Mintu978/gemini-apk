package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.GeminiBlack
import com.example.ui.theme.GeminiPeriwinkle
import com.example.ui.theme.GeminiPrimaryBlue
import com.example.ui.theme.GeminiSoftBlue
import com.example.ui.theme.GeminiTextPrimary

@Composable
fun GeminiAtmosphereBox(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    // Pure sleek OLED black background matching the reference Gemini screenshots.
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(GeminiBlack)
    ) {
        content()
    }
}

@Composable
fun TwoLineMenuIcon(
    modifier: Modifier = Modifier,
    tint: Color = GeminiTextPrimary
) {
    Canvas(modifier = modifier.size(22.dp)) {
        val stroke = 1.9.dp.toPx()
        val inset = 2.dp.toPx()
        drawLine(
            color = tint,
            start = Offset(inset, size.height * 0.37f),
            end = Offset(size.width - inset, size.height * 0.37f),
            strokeWidth = stroke,
            cap = StrokeCap.Round
        )
        drawLine(
            color = tint,
            start = Offset(inset, size.height * 0.63f),
            end = Offset(size.width - inset, size.height * 0.63f),
            strokeWidth = stroke,
            cap = StrokeCap.Round
        )
    }
}

@Composable
fun ComposeNewChatIcon(
    modifier: Modifier = Modifier,
    tint: Color = GeminiTextPrimary
) {
    // Clean rounded-square-with-pen icon matching the reference Gemini top bar.
    Canvas(modifier = modifier.size(22.dp)) {
        val stroke = 1.85.dp.toPx()
        val w = size.width
        val h = size.height

        val boxPath = Path().apply {
            moveTo(w * 0.56f, h * 0.16f)
            lineTo(w * 0.28f, h * 0.16f)
            quadraticTo(w * 0.14f, h * 0.16f, w * 0.14f, h * 0.30f)
            lineTo(w * 0.14f, h * 0.72f)
            quadraticTo(w * 0.14f, h * 0.86f, w * 0.28f, h * 0.86f)
            lineTo(w * 0.70f, h * 0.86f)
            quadraticTo(w * 0.84f, h * 0.86f, w * 0.84f, h * 0.72f)
            lineTo(w * 0.84f, h * 0.44f)
        }
        drawPath(
            path = boxPath,
            color = tint,
            style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )

        // Diagonal pen stroke
        drawLine(
            color = tint,
            start = Offset(w * 0.45f, h * 0.55f),
            end = Offset(w * 0.82f, h * 0.18f),
            strokeWidth = stroke * 1.15f,
            cap = StrokeCap.Round
        )
    }
}

@Composable
fun GeminiSparkIcon(
    modifier: Modifier = Modifier,
    size: Dp = 24.dp
) {
    Canvas(modifier = modifier.size(size)) {
        val cx = this.size.width / 2f
        val cy = this.size.height / 2f
        val r = minOf(this.size.width, this.size.height) * 0.46f
        val waist = r * 0.22f

        val path = Path().apply {
            moveTo(cx, cy - r)
            quadraticTo(cx + waist * 0.45f, cy - waist * 0.45f, cx + r, cy)
            quadraticTo(cx + waist * 0.45f, cy + waist * 0.45f, cx, cy + r)
            quadraticTo(cx - waist * 0.45f, cy + waist * 0.45f, cx - r, cy)
            quadraticTo(cx - waist * 0.45f, cy - waist * 0.45f, cx, cy - r)
            close()
        }

        drawPath(
            path = path,
            brush = Brush.linearGradient(
                colors = listOf(GeminiPrimaryBlue, GeminiSoftBlue, GeminiPeriwinkle),
                start = Offset(0f, 0f),
                end = Offset(this.size.width, this.size.height)
            )
        )
    }
}
