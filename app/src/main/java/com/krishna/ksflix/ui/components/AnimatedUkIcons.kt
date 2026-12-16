package com.krishna.ksflix.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.krishna.ksflix.ui.theme.UkRed
import com.krishna.ksflix.ui.theme.UkTextSecondary
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun AnimatedFireIcon(modifier: Modifier = Modifier.size(20.dp)) {
    val transition = rememberInfiniteTransition(label = "fire")
    val flicker by transition.animateFloat(
        initialValue = 0.90f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(520, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "fireFlicker"
    )
    val sway by transition.animateFloat(
        initialValue = -4f,
        targetValue = 4f,
        animationSpec = infiniteRepeatable(
            animation = tween(700, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "fireSway"
    )

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height

        rotate(degrees = sway, pivot = Offset(w * 0.5f, h * 0.9f)) {
            scale(scaleX = 1f, scaleY = flicker, pivot = Offset(w * 0.5f, h * 0.92f)) {
                val outer = Path().apply {
                    moveTo(w * 0.50f, h * 0.08f)
                    cubicTo(w * 0.78f, h * 0.30f, w * 0.90f, h * 0.56f, w * 0.80f, h * 0.78f)
                    cubicTo(w * 0.72f, h * 0.92f, w * 0.28f, h * 0.92f, w * 0.20f, h * 0.78f)
                    cubicTo(w * 0.10f, h * 0.58f, w * 0.22f, h * 0.38f, w * 0.36f, h * 0.28f)
                    cubicTo(w * 0.36f, h * 0.40f, w * 0.44f, h * 0.44f, w * 0.46f, h * 0.34f)
                    cubicTo(w * 0.48f, h * 0.24f, w * 0.46f, h * 0.14f, w * 0.50f, h * 0.08f)
                    close()
                }
                drawPath(
                    path = outer,
                    brush = Brush.verticalGradient(
                        colors = listOf(Color(0xFFFF6B00), UkRed)
                    )
                )

                val inner = Path().apply {
                    moveTo(w * 0.50f, h * 0.44f)
                    cubicTo(w * 0.65f, h * 0.56f, w * 0.68f, h * 0.74f, w * 0.50f, h * 0.84f)
                    cubicTo(w * 0.32f, h * 0.74f, w * 0.35f, h * 0.56f, w * 0.50f, h * 0.44f)
                    close()
                }
                drawPath(path = inner, color = Color(0xFFFACC15))
            }
        }
    }
}

@Composable
fun AnimatedStarIcon(
    modifier: Modifier = Modifier.size(15.dp),
    animated: Boolean = true
) {
    val pulse = if (animated) {
        val transition = rememberInfiniteTransition(label = "star")
        transition.animateFloat(
            initialValue = 0.90f,
            targetValue = 1.12f,
            animationSpec = infiniteRepeatable(
                animation = tween(950, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "starPulse"
        ).value
    } else 1f

    Canvas(modifier = modifier) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val outerR = size.minDimension * 0.46f * pulse
        val innerR = outerR * 0.45f

        val path = Path()
        for (i in 0 until 10) {
            val angleRad = ((-90.0 + i * 36.0) * PI / 180.0)
            val r = if (i % 2 == 0) outerR else innerR
            val x = cx + (r * cos(angleRad)).toFloat()
            val y = cy + (r * sin(angleRad)).toFloat()
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
        drawPath(path = path, color = Color(0xFFFACC15))
    }
}

@Composable
fun AnimatedBookmarkBadge(
    isBookmarked: Boolean,
    modifier: Modifier = Modifier.size(22.dp)
) {
    val popScale = remember { Animatable(1f) }
    var firstRender by remember { mutableStateOf(true) }

    LaunchedEffect(isBookmarked) {
        if (firstRender) {
            firstRender = false
            return@LaunchedEffect
        }
        popScale.snapTo(0.82f)
        popScale.animateTo(
            targetValue = 1.24f,
            animationSpec = tween(120, easing = FastOutSlowInEasing)
        )
        popScale.animateTo(
            targetValue = 1f,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessMedium
            )
        )
    }

    Canvas(
        modifier = modifier.graphicsLayer {
            scaleX = popScale.value
            scaleY = popScale.value
        }
    ) {
        val w = size.width
        val h = size.height
        val path = Path().apply {
            moveTo(w * 0.22f, h * 0.14f)
            lineTo(w * 0.78f, h * 0.14f)
            lineTo(w * 0.78f, h * 0.88f)
            lineTo(w * 0.50f, h * 0.67f)
            lineTo(w * 0.22f, h * 0.88f)
            close()
        }
        if (isBookmarked) {
            drawPath(path = path, color = UkRed)
        } else {
            drawPath(
                path = path,
                color = Color.White,
                style = Stroke(width = w * 0.095f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
        }
    }
}

@Composable
fun AnimatedDownloadIcon(
    isDownloading: Boolean,
    modifier: Modifier = Modifier.size(20.dp)
) {
    val bounce = if (isDownloading) {
        val transition = rememberInfiniteTransition(label = "dl")
        transition.animateFloat(
            initialValue = -0.10f,
            targetValue = 0.08f,
            animationSpec = infiniteRepeatable(
                animation = tween(550, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "dlBounce"
        ).value
    } else 0f

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val strokeW = w * 0.10f
        val tint = if (isDownloading) UkRed else Color.White

        // Tray at bottom
        val tray = Path().apply {
            moveTo(w * 0.18f, h * 0.66f)
            lineTo(w * 0.18f, h * 0.84f)
            lineTo(w * 0.82f, h * 0.84f)
            lineTo(w * 0.82f, h * 0.66f)
        }
        drawPath(
            path = tray,
            color = tint,
            style = Stroke(width = strokeW, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )

        // Bouncing arrow
        translate(top = h * bounce) {
            drawLine(
                color = tint,
                start = Offset(w * 0.50f, h * 0.16f),
                end = Offset(w * 0.50f, h * 0.62f),
                strokeWidth = strokeW,
                cap = StrokeCap.Round
            )
            val head = Path().apply {
                moveTo(w * 0.30f, h * 0.44f)
                lineTo(w * 0.50f, h * 0.64f)
                lineTo(w * 0.70f, h * 0.44f)
            }
            drawPath(
                path = head,
                color = tint,
                style = Stroke(width = strokeW, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
        }
    }
}

@Composable
fun AnimatedVerifiedSeal(modifier: Modifier = Modifier.size(20.dp)) {
    val transition = rememberInfiniteTransition(label = "verified")
    val angle by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(8000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "verifiedSpin"
    )

    Canvas(modifier = modifier) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val outerR = size.minDimension * 0.48f
        val innerR = size.minDimension * 0.37f

        // Rotating 10-point scalloped crest
        rotate(degrees = angle) {
            val seal = Path()
            val pts = 20
            for (i in 0 until pts) {
                val rad = (i * (360.0 / pts) * PI / 180.0)
                val r = if (i % 2 == 0) outerR else innerR
                val x = cx + (r * cos(rad)).toFloat()
                val y = cy + (r * sin(rad)).toFloat()
                if (i == 0) seal.moveTo(x, y) else seal.lineTo(x, y)
            }
            seal.close()
            drawPath(path = seal, color = UkRed)
        }

        // Steady crisp checkmark in center
        val w = size.width
        val h = size.height
        val check = Path().apply {
            moveTo(w * 0.32f, h * 0.51f)
            lineTo(w * 0.45f, h * 0.64f)
            lineTo(w * 0.70f, h * 0.37f)
        }
        drawPath(
            path = check,
            color = Color.White,
            style = Stroke(width = w * 0.11f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }
}

@Composable
fun AnimatedUpdateIcon(modifier: Modifier = Modifier.size(28.dp)) {
    val transition = rememberInfiniteTransition(label = "ota")
    val spin by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(2200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "otaSpin"
    )
    val floatY by transition.animateFloat(
        initialValue = 0.06f,
        targetValue = -0.06f,
        animationSpec = infiniteRepeatable(
            animation = tween(700, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "otaFloat"
    )

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val sw = w * 0.09f

        rotate(degrees = spin) {
            drawArc(
                color = UkRed,
                startAngle = 0f,
                sweepAngle = 250f,
                useCenter = false,
                topLeft = Offset(sw, sw),
                size = Size(w - sw * 2, h - sw * 2),
                style = Stroke(width = sw, cap = StrokeCap.Round)
            )
        }

        translate(top = h * floatY) {
            drawLine(
                color = Color.White,
                start = Offset(w * 0.50f, h * 0.70f),
                end = Offset(w * 0.50f, h * 0.30f),
                strokeWidth = sw,
                cap = StrokeCap.Round
            )
            val tip = Path().apply {
                moveTo(w * 0.34f, h * 0.46f)
                lineTo(w * 0.50f, h * 0.29f)
                lineTo(w * 0.66f, h * 0.46f)
            }
            drawPath(
                path = tip,
                color = Color.White,
                style = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
        }
    }
}

@Composable
fun AnimatedNoticeIcon(modifier: Modifier = Modifier.size(26.dp)) {
    val transition = rememberInfiniteTransition(label = "notice")
    val waveAlpha by transition.animateFloat(
        initialValue = 0.25f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(750, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "waveAlpha"
    )
    val tilt by transition.animateFloat(
        initialValue = -6f,
        targetValue = 6f,
        animationSpec = infiniteRepeatable(
            animation = tween(900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "megaphoneTilt"
    )

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val sw = w * 0.085f

        rotate(degrees = tilt, pivot = Offset(w * 0.35f, h * 0.55f)) {
            val cone = Path().apply {
                moveTo(w * 0.16f, h * 0.42f)
                lineTo(w * 0.60f, h * 0.22f)
                lineTo(w * 0.60f, h * 0.74f)
                lineTo(w * 0.16f, h * 0.56f)
                close()
            }
            drawPath(path = cone, color = UkRed)

            // Handle
            drawLine(
                color = Color.White,
                start = Offset(w * 0.28f, h * 0.58f),
                end = Offset(w * 0.34f, h * 0.84f),
                strokeWidth = sw,
                cap = StrokeCap.Round
            )
        }

        // Pulsing sound wave arcs
        drawArc(
            color = Color.White.copy(alpha = waveAlpha),
            startAngle = -42f,
            sweepAngle = 84f,
            useCenter = false,
            topLeft = Offset(w * 0.54f, h * 0.30f),
            size = Size(w * 0.26f, h * 0.36f),
            style = Stroke(width = sw * 0.85f, cap = StrokeCap.Round)
        )
        drawArc(
            color = UkRed.copy(alpha = 1.15f - waveAlpha),
            startAngle = -46f,
            sweepAngle = 92f,
            useCenter = false,
            topLeft = Offset(w * 0.60f, h * 0.20f),
            size = Size(w * 0.34f, h * 0.56f),
            style = Stroke(width = sw * 0.85f, cap = StrokeCap.Round)
        )
    }
}

@Composable
fun AnimatedEmptyStateVisual(
    message: String,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "empty")
    val floatY by transition.animateFloat(
        initialValue = -5f,
        targetValue = 5f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "emptyFloat"
    )
    val glowAlpha by transition.animateFloat(
        initialValue = 0.25f,
        targetValue = 0.70f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "emptyGlow"
    )

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Canvas(
            modifier = Modifier
                .size(64.dp)
                .graphicsLayer { translationY = floatY }
        ) {
            val w = size.width
            val h = size.height
            drawCircle(
                color = UkRed.copy(alpha = glowAlpha * 0.22f),
                radius = w * 0.46f
            )
            drawRoundRect(
                color = Color(0xFF1A1A1A),
                topLeft = Offset(w * 0.16f, h * 0.24f),
                size = Size(w * 0.68f, h * 0.52f),
                cornerRadius = CornerRadius(w * 0.14f, w * 0.14f)
            )
            drawRoundRect(
                color = UkRed.copy(alpha = glowAlpha),
                topLeft = Offset(w * 0.16f, h * 0.24f),
                size = Size(w * 0.68f, h * 0.52f),
                cornerRadius = CornerRadius(w * 0.14f, w * 0.14f),
                style = Stroke(width = w * 0.045f)
            )
            val playTri = Path().apply {
                moveTo(w * 0.43f, h * 0.39f)
                lineTo(w * 0.62f, h * 0.50f)
                lineTo(w * 0.43f, h * 0.61f)
                close()
            }
            drawPath(path = playTri, color = Color.White.copy(alpha = 0.85f))
        }
        Spacer(modifier = Modifier.height(10.dp))
        Text(text = message, color = UkTextSecondary, fontSize = 13.sp)
    }
}
