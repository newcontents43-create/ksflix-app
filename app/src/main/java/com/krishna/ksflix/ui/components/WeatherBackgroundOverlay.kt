package com.krishna.ksflix.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.dp
import com.krishna.ksflix.ui.theme.UkRed
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

enum class WeatherEffect(val id: Int, val label: String) {
    OFF(0, "Off"),
    SAKURA(1, "Sakura"),
    RAIN(2, "Rain"),
    SNOW(3, "Snow"),
    EMBERS(4, "Embers");

    companion object {
        fun fromId(id: Int): WeatherEffect = entries.firstOrNull { it.id == id } ?: OFF
    }
}

private class WeatherParticle(
    var x: Float,
    var y: Float,
    var speedY: Float,
    var speedX: Float,
    var size: Float,
    var alpha: Float,
    var angle: Float,
    var spin: Float
)

@Composable
fun WeatherBackgroundOverlay(
    effect: WeatherEffect,
    modifier: Modifier = Modifier
) {
    if (effect == WeatherEffect.OFF) return

    val particles = remember(effect) {
        val rng = Random(effect.id * 997 + 42)
        val count = if (effect == WeatherEffect.RAIN) 32 else 24
        List(count) {
            WeatherParticle(
                x = rng.nextFloat(),
                y = rng.nextFloat(),
                speedY = when (effect) {
                    WeatherEffect.RAIN -> 0.85f + rng.nextFloat() * 0.65f
                    WeatherEffect.SNOW -> 0.08f + rng.nextFloat() * 0.10f
                    WeatherEffect.SAKURA -> 0.09f + rng.nextFloat() * 0.11f
                    WeatherEffect.EMBERS -> -(0.07f + rng.nextFloat() * 0.12f)
                    WeatherEffect.OFF -> 0f
                },
                speedX = when (effect) {
                    WeatherEffect.RAIN -> -0.10f
                    WeatherEffect.SAKURA -> 0.05f + rng.nextFloat() * 0.06f
                    WeatherEffect.SNOW -> (rng.nextFloat() - 0.5f) * 0.04f
                    WeatherEffect.EMBERS -> (rng.nextFloat() - 0.5f) * 0.05f
                    WeatherEffect.OFF -> 0f
                },
                size = when (effect) {
                    WeatherEffect.RAIN -> 12f + rng.nextFloat() * 14f
                    WeatherEffect.SNOW -> 2.5f + rng.nextFloat() * 3.5f
                    WeatherEffect.SAKURA -> 5.5f + rng.nextFloat() * 4.5f
                    WeatherEffect.EMBERS -> 2.2f + rng.nextFloat() * 3.2f
                    WeatherEffect.OFF -> 0f
                },
                alpha = 0.35f + rng.nextFloat() * 0.50f,
                angle = rng.nextFloat() * 360f,
                spin = (rng.nextFloat() - 0.5f) * 90f
            )
        }
    }

    var frameTimeNanos by remember { mutableLongStateOf(0L) }

    LaunchedEffect(effect) {
        var lastNanos = withFrameNanos { it }
        while (true) {
            val now = withFrameNanos { it }
            val dt = ((now - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
            lastNanos = now

            for (p in particles) {
                p.y += p.speedY * dt
                val sway = if (effect == WeatherEffect.SAKURA || effect == WeatherEffect.SNOW) {
                    sin((p.y * 8f + p.angle * 0.05f).toDouble()).toFloat() * 0.03f * dt
                } else 0f
                p.x += p.speedX * dt + sway
                p.angle = (p.angle + p.spin * dt) % 360f

                if (effect == WeatherEffect.EMBERS) {
                    if (p.y < -0.05f) {
                        p.y = 1.05f
                        p.x = Random.nextFloat()
                    }
                } else if (p.y > 1.05f) {
                    p.y = -0.05f
                    p.x = Random.nextFloat()
                }
                if (p.x > 1.05f) p.x = -0.05f
                if (p.x < -0.05f) p.x = 1.05f
            }
            frameTimeNanos = now
        }
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        // Read tick to trigger redraw
        val _tick = frameTimeNanos
        val w = size.width
        val h = size.height

        // Subtle website-style ambient glow tint at top
        val glowColor = when (effect) {
            WeatherEffect.SAKURA -> Color(0x1AFF7EB3)
            WeatherEffect.RAIN -> Color(0x1660A5FA)
            WeatherEffect.SNOW -> Color(0x16E2E8F0)
            WeatherEffect.EMBERS -> Color(0x1CE50914)
            WeatherEffect.OFF -> Color.Transparent
        }
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(glowColor, Color.Transparent),
                startY = 0f,
                endY = h * 0.36f
            )
        )

        for (p in particles) {
            val px = p.x * w
            val py = p.y * h
            when (effect) {
                WeatherEffect.RAIN -> {
                    drawLine(
                        color = Color(0xFF93C5FD).copy(alpha = p.alpha * 0.65f),
                        start = Offset(px, py),
                        end = Offset(px - p.size * 0.16f, py + p.size * 1.4f),
                        strokeWidth = 1.6f,
                        cap = StrokeCap.Round
                    )
                }
                WeatherEffect.SNOW -> {
                    drawCircle(
                        color = Color.White.copy(alpha = p.alpha * 0.8f),
                        radius = p.size,
                        center = Offset(px, py)
                    )
                }
                WeatherEffect.SAKURA -> {
                    rotate(degrees = p.angle, pivot = Offset(px, py)) {
                        drawOval(
                            color = Color(0xFFFF9EBB).copy(alpha = p.alpha * 0.85f),
                            topLeft = Offset(px - p.size, py - p.size * 0.55f),
                            size = Size(p.size * 2f, p.size * 1.1f)
                        )
                    }
                }
                WeatherEffect.EMBERS -> {
                    drawCircle(
                        color = UkRed.copy(alpha = p.alpha * 0.40f),
                        radius = p.size * 2.1f,
                        center = Offset(px, py)
                    )
                    drawCircle(
                        color = Color(0xFFFACC15).copy(alpha = p.alpha * 0.90f),
                        radius = p.size * 0.95f,
                        center = Offset(px, py)
                    )
                }
                WeatherEffect.OFF -> {}
            }
        }
    }
}

@Composable
fun WeatherModeIcon(
    effect: WeatherEffect,
    modifier: Modifier = Modifier.size(18.dp)
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val sw = w * 0.11f

        when (effect) {
            WeatherEffect.OFF -> {
                // Minimal cloud outline
                val cloud = Path().apply {
                    moveTo(w * 0.25f, h * 0.72f)
                    lineTo(w * 0.76f, h * 0.72f)
                    cubicTo(w * 0.92f, h * 0.72f, w * 0.92f, h * 0.46f, w * 0.74f, h * 0.46f)
                    cubicTo(w * 0.70f, h * 0.24f, w * 0.36f, h * 0.24f, w * 0.34f, h * 0.46f)
                    cubicTo(w * 0.14f, h * 0.46f, w * 0.12f, h * 0.72f, w * 0.25f, h * 0.72f)
                    close()
                }
                drawPath(cloud, color = Color(0xFFBDBDBD), style = Stroke(width = sw, cap = StrokeCap.Round))
            }
            WeatherEffect.SAKURA -> {
                val cx = w / 2f
                val cy = h / 2f
                for (i in 0 until 5) {
                    val ang = (i * 72.0 * PI / 180.0)
                    val px = cx + (w * 0.22f * cos(ang)).toFloat()
                    val py = cy + (h * 0.22f * sin(ang)).toFloat()
                    drawCircle(Color(0xFFFF85B3), radius = w * 0.16f, center = Offset(px, py))
                }
                drawCircle(Color(0xFFFACC15), radius = w * 0.10f, center = Offset(cx, cy))
            }
            WeatherEffect.RAIN -> {
                drawLine(Color(0xFF60A5FA), Offset(w * 0.30f, h * 0.22f), Offset(w * 0.20f, h * 0.56f), sw, StrokeCap.Round)
                drawLine(Color(0xFF93C5FD), Offset(w * 0.56f, h * 0.16f), Offset(w * 0.44f, h * 0.62f), sw, StrokeCap.Round)
                drawLine(Color(0xFF60A5FA), Offset(w * 0.80f, h * 0.28f), Offset(w * 0.68f, h * 0.72f), sw, StrokeCap.Round)
            }
            WeatherEffect.SNOW -> {
                val cx = w / 2f
                val cy = h / 2f
                for (i in 0 until 3) {
                    rotate(degrees = i * 60f, pivot = Offset(cx, cy)) {
                        drawLine(Color.White, Offset(cx, h * 0.14f), Offset(cx, h * 0.86f), sw * 0.9f, StrokeCap.Round)
                    }
                }
            }
            WeatherEffect.EMBERS -> {
                drawCircle(UkRed, radius = w * 0.20f, center = Offset(w * 0.42f, h * 0.62f))
                drawCircle(Color(0xFFFACC15), radius = w * 0.14f, center = Offset(w * 0.68f, h * 0.34f))
                drawCircle(Color(0xFFFF6B00), radius = w * 0.11f, center = Offset(w * 0.32f, h * 0.28f))
            }
        }
    }
}
