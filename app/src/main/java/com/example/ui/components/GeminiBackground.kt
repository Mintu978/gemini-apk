package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.GeminiBlack
import com.example.ui.theme.GeminiDeepNight
import com.example.ui.theme.GeminiGlowBlue
import com.example.ui.theme.GeminiGlowIndigo
import com.example.ui.theme.GeminiPeriwinkle
import com.example.ui.theme.GeminiPrimaryBlue
import com.example.ui.theme.GeminiSoftBlue
import com.example.ui.theme.GeminiTextPrimary

@Composable
fun GeminiAtmosphereBox(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .drawBehind {
                // Deep black fading subtly into midnight dark-blue toward the bottom.
                drawRect(
                    brush = Brush.verticalGradient(
                        colorStops = arrayOf(
                            0.0f to GeminiBlack,
                            0.55f to GeminiBlack,
                            0.85f to GeminiDeepNight,
                            1.0f to Color(0xFF0A1734)
                        )
                    )
                )
                // Bottom radial sapphire glow matching the sleek dark-mode Gemini aesthetic.
                val centerX = size.width * 0.5f
                val centerY = size.height * 1.02f
                val radius = maxOf(size.width, size.height) * 0.72f
                drawCircle(
                    brush = Brush.radialGradient(
                        colorStops = arrayOf(
                            0.0f to GeminiGlowIndigo.copy(alpha = 0.62f),
                            0.35f to GeminiGlowBlue.copy(alpha = 0.36f),
                            0.72f to GeminiDeepNight.copy(alpha = 0.12f),
                            1.0f to Color.Transparent
                        ),
                        center = Offset(centerX, centerY),
                        radius = radius
                    ),
                    center = Offset(centerX, centerY),
                    radius = radius
                )
            }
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
        val stroke = 2.dp.toPx()
        val inset = 2.dp.toPx()
        drawLine(
            color = tint,
            start = Offset(inset, size.height * 0.36f),
            end = Offset(size.width - inset, size.height * 0.36f),
            strokeWidth = stroke,
            cap = StrokeCap.Round
        )
        drawLine(
            color = tint,
            start = Offset(inset, size.height * 0.64f),
            end = Offset(size.width * 0.76f, size.height * 0.64f),
            strokeWidth = stroke,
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
