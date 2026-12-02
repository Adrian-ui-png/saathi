package com.saathi.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saathi.app.ui.theme.DeepTeal
import com.saathi.app.ui.theme.DeepTealContainer
import com.saathi.app.ui.theme.DeepTealDark
import com.saathi.app.ui.theme.SoftMint
import com.saathi.app.ui.theme.SoftMintAccent

@Composable
fun SaathiEmblem(
    modifier: Modifier = Modifier,
    size: Dp = 64.dp
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(size * 0.30f))
            .background(
                Brush.linearGradient(
                    colors = listOf(DeepTeal, DeepTealDark)
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(size * 0.68f)) {
            val w = this.size.width
            val h = this.size.height

            // Protective outer arc (warm embrace / shield)
            drawArc(
                color = SoftMint,
                startAngle = 140f,
                sweepAngle = 260f,
                useCenter = false,
                style = Stroke(width = w * 0.12f, cap = StrokeCap.Round)
            )

            // Central caring figure / lotus heart motif
            val heartPath = Path().apply {
                moveTo(w * 0.50f, h * 0.78f)
                cubicTo(
                    w * 0.16f, h * 0.56f,
                    w * 0.16f, h * 0.30f,
                    w * 0.36f, h * 0.28f
                )
                cubicTo(
                    w * 0.45f, h * 0.27f,
                    w * 0.50f, h * 0.36f,
                    w * 0.50f, h * 0.38f
                )
                cubicTo(
                    w * 0.50f, h * 0.36f,
                    w * 0.55f, h * 0.27f,
                    w * 0.64f, h * 0.28f
                )
                cubicTo(
                    w * 0.84f, h * 0.30f,
                    w * 0.84f, h * 0.56f,
                    w * 0.50f, h * 0.78f
                )
                close()
            }
            drawPath(
                path = heartPath,
                color = Color(0xFFA8E6C8),
                style = Stroke(width = w * 0.085f, join = StrokeJoin.Round)
            )

            // Warm sun dot above the heart
            drawCircle(
                color = Color(0xFFFFD88A),
                radius = w * 0.09f,
                center = Offset(w * 0.50f, h * 0.16f)
            )
        }
    }
}

@Composable
fun SaathiWordmarkHeader(
    modifier: Modifier = Modifier,
    compact: Boolean = false
) {
    if (compact) {
        Row(
            modifier = modifier,
            verticalAlignment = Alignment.CenterVertically
        ) {
            SaathiEmblem(size = 40.dp)
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(
                    text = "SAATHI",
                    style = MaterialTheme.typography.titleMedium.copy(
                        letterSpacing = 2.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = DeepTeal
                    )
                )
                Text(
                    text = "Care & Safety",
                    style = MaterialTheme.typography.bodySmall.copy(
                        color = SoftMintAccent,
                        fontWeight = FontWeight.Medium
                    )
                )
            }
        }
    } else {
        Column(
            modifier = modifier,
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(DeepTealContainer.copy(alpha = 0.6f))
                    .padding(10.dp)
            ) {
                SaathiEmblem(size = 76.dp)
            }
            Text(
                text = "SAATHI",
                style = MaterialTheme.typography.displaySmall.copy(
                    letterSpacing = 4.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = DeepTeal
                )
            )
        }
    }
}
