package com.saathi.app.ui.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saathi.app.R
import com.saathi.app.ui.theme.EmergencyRed
import com.saathi.app.ui.theme.EmergencyRedDark

@Composable
fun SirenBeaconIcon(
    color: Color,
    modifier: Modifier = Modifier,
    size: Dp = 54.dp
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height

        // Radiating alert rays around the top
        val strokeWidth = w * 0.065f
        drawLine(
            color = color,
            start = Offset(w * 0.50f, h * 0.08f),
            end = Offset(w * 0.50f, h * 0.19f),
            strokeWidth = strokeWidth,
            cap = StrokeCap.Round
        )
        drawLine(
            color = color,
            start = Offset(w * 0.22f, h * 0.22f),
            end = Offset(w * 0.30f, h * 0.30f),
            strokeWidth = strokeWidth,
            cap = StrokeCap.Round
        )
        drawLine(
            color = color,
            start = Offset(w * 0.78f, h * 0.22f),
            end = Offset(w * 0.70f, h * 0.30f),
            strokeWidth = strokeWidth,
            cap = StrokeCap.Round
        )

        // Beacon dome outline
        val dome = Path().apply {
            moveTo(w * 0.30f, h * 0.72f)
            lineTo(w * 0.34f, h * 0.44f)
            cubicTo(
                w * 0.35f, h * 0.28f,
                w * 0.65f, h * 0.28f,
                w * 0.66f, h * 0.44f
            )
            lineTo(w * 0.70f, h * 0.72f)
            close()
        }
        drawPath(
            path = dome,
            color = color,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
        )

        // Base bar
        drawRoundRect(
            color = color,
            topLeft = Offset(w * 0.22f, h * 0.74f),
            size = Size(w * 0.56f, h * 0.12f),
            cornerRadius = CornerRadius(w * 0.06f, w * 0.06f)
        )
    }
}

@Composable
fun SosHeroBannerButton(
    isSosActive: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    containerAlpha: Float = 1f,
    borderStroke: BorderStroke? = null
) {
    val infiniteTransition = rememberInfiniteTransition(label = "sos_pulse")
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.03f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200),
            repeatMode = RepeatMode.Reverse
        ),
        label = "sos_pulse_scale"
    )

    val baseColor = if (isSosActive) EmergencyRedDark else EmergencyRed
    Surface(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 166.dp),
        shape = RoundedCornerShape(28.dp),
        color = baseColor.copy(alpha = containerAlpha.coerceIn(0.6f, 1f)),
        shadowElevation = if (containerAlpha < 0.99f) 0.dp else 6.dp,
        border = borderStroke
    ) {
        Column(
            modifier = Modifier
                .padding(vertical = 18.dp, horizontal = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(modifier = Modifier.scale(pulseScale)) {
                SirenBeaconIcon(color = Color.White, size = 56.dp)
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = stringResource(if (isSosActive) R.string.home_sos_active else R.string.home_sos),
                fontSize = if (isSosActive) 34.sp else 42.sp,
                lineHeight = 46.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = if (isSosActive) 0.5.sp else 2.sp,
                textAlign = TextAlign.Center,
                color = Color.White
            )
            if (isSosActive) {
                Text(
                    text = stringResource(R.string.home_sos_tap_status),
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        color = Color.White.copy(alpha = 0.9f)
                    )
                )
            }
        }
    }
}

@Composable
fun SosLargeTriggerButton(
    isSosActive: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "sos_ring")
    val ringScale by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = if (isSosActive) 1.12f else 1.05f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (isSosActive) 800 else 1500),
            repeatMode = RepeatMode.Reverse
        ),
        label = "sos_ring_scale"
    )

    Box(
        modifier = modifier.size(200.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(192.dp)
                .scale(ringScale)
                .clip(CircleShape)
                .background(EmergencyRed.copy(alpha = if (isSosActive) 0.22f else 0.14f))
        )
        Surface(
            onClick = onClick,
            modifier = Modifier.size(162.dp),
            shape = CircleShape,
            color = if (isSosActive) EmergencyRedDark else EmergencyRed,
            shadowElevation = 8.dp,
            border = BorderStroke(5.dp, Color.White)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                SirenBeaconIcon(color = Color.White, size = 48.dp)
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = if (isSosActive) "ACTIVE" else "SOS",
                    style = MaterialTheme.typography.headlineMedium.copy(
                        color = Color.White,
                        fontWeight = FontWeight.ExtraBold
                    )
                )
            }
        }
    }
}
