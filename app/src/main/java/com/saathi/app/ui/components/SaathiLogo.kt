package com.saathi.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saathi.app.ui.theme.DeepTeal
import com.saathi.app.ui.theme.DeepTealDark
import com.saathi.app.ui.theme.SageWave
import com.saathi.app.ui.theme.SoftMintAccent

@Composable
fun SaathiEmblem(
    modifier: Modifier = Modifier,
    size: Dp = 64.dp
) {
    // Two sprouting leaves matching the target UI emblem
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height

        // Left smaller leaf
        val leftLeaf = Path().apply {
            moveTo(w * 0.48f, h * 0.78f)
            cubicTo(
                w * 0.16f, h * 0.72f,
                w * 0.12f, h * 0.34f,
                w * 0.24f, h * 0.24f
            )
            cubicTo(
                w * 0.42f, h * 0.30f,
                w * 0.50f, h * 0.56f,
                w * 0.48f, h * 0.78f
            )
            close()
        }
        drawPath(path = leftLeaf, color = SoftMintAccent)

        // Right larger leaf
        val rightLeaf = Path().apply {
            moveTo(w * 0.46f, h * 0.80f)
            cubicTo(
                w * 0.44f, h * 0.44f,
                w * 0.62f, h * 0.18f,
                w * 0.88f, h * 0.12f
            )
            cubicTo(
                w * 0.88f, h * 0.48f,
                w * 0.72f, h * 0.74f,
                w * 0.46f, h * 0.80f
            )
            close()
        }
        drawPath(path = rightLeaf, color = DeepTeal)

        // Subtle midrib vein on right leaf
        val vein = Path().apply {
            moveTo(w * 0.48f, h * 0.78f)
            quadraticTo(w * 0.64f, h * 0.48f, w * 0.82f, h * 0.20f)
        }
        drawPath(
            path = vein,
            color = Color.White.copy(alpha = 0.45f),
            style = Stroke(width = w * 0.03f, cap = StrokeCap.Round)
        )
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
            SaathiEmblem(size = 34.dp)
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "Saathi",
                style = MaterialTheme.typography.titleLarge.copy(
                    fontWeight = FontWeight.ExtraBold,
                    color = DeepTealDark
                )
            )
        }
    } else {
        Column(
            modifier = modifier,
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            SaathiEmblem(size = 64.dp)
            Text(
                text = "Saathi",
                style = MaterialTheme.typography.displaySmall.copy(
                    fontSize = 38.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = DeepTealDark,
                    letterSpacing = (-0.5).sp
                )
            )
        }
    }
}

@Composable
fun SaathiBottomWave(
    modifier: Modifier = Modifier,
    waveColor: Color = SageWave
) {
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(92.dp)
    ) {
        val w = size.width
        val h = size.height
        val backWave = Path().apply {
            moveTo(0f, h * 0.48f)
            cubicTo(w * 0.28f, h * 0.10f, w * 0.65f, h * 0.85f, w, h * 0.34f)
            lineTo(w, h)
            lineTo(0f, h)
            close()
        }
        drawPath(path = backWave, color = waveColor.copy(alpha = 0.7f))

        val frontWave = Path().apply {
            moveTo(0f, h * 0.72f)
            cubicTo(w * 0.34f, h * 0.35f, w * 0.68f, h * 0.95f, w, h * 0.56f)
            lineTo(w, h)
            lineTo(0f, h)
            close()
        }
        drawPath(path = frontWave, color = waveColor)
    }
}
