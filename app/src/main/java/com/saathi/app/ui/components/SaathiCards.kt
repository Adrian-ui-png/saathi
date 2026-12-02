package com.saathi.app.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saathi.app.ui.theme.BorderSoft
import com.saathi.app.ui.theme.CardWhite
import com.saathi.app.ui.theme.DeepTeal
import com.saathi.app.ui.theme.TextPrimary

@Composable
fun SaathiSurfaceCard(
    modifier: Modifier = Modifier,
    containerColor: Color = CardWhite,
    borderColor: Color = BorderSoft,
    borderBrush: Brush? = null,
    backgroundBrush: Brush? = null,
    cornerRadius: Dp = 24.dp,
    elevation: Dp = 3.dp,
    contentPadding: PaddingValues = PaddingValues(18.dp),
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (onClick != null && isPressed) 0.975f else 1f,
        label = "card_press_scale"
    )

    val shape = RoundedCornerShape(cornerRadius)
    val cardModifier = modifier.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
    val stroke = if (borderBrush != null) {
        BorderStroke(1.1.dp, borderBrush)
    } else {
        BorderStroke(1.dp, borderColor)
    }
    val effectiveColor = if (backgroundBrush != null) Color.Transparent else containerColor
    val effectiveElevation = if (backgroundBrush != null || effectiveColor.alpha < 0.99f) 0.dp else elevation

    val innerColumn: @Composable () -> Unit = {
        val colMod = if (backgroundBrush != null) {
            Modifier.background(backgroundBrush).padding(contentPadding)
        } else {
            Modifier.padding(contentPadding)
        }
        Column(modifier = colMod, content = content)
    }

    if (onClick != null) {
        Surface(
            onClick = onClick,
            modifier = cardModifier,
            shape = shape,
            color = effectiveColor,
            shadowElevation = effectiveElevation,
            border = stroke,
            interactionSource = interactionSource
        ) {
            innerColumn()
        }
    } else {
        Surface(
            modifier = cardModifier,
            shape = shape,
            color = effectiveColor,
            shadowElevation = effectiveElevation,
            border = stroke
        ) {
            innerColumn()
        }
    }
}

@Composable
fun StatusPill(
    text: String,
    backgroundColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
    showDot: Boolean = true
) {
    Row(
        modifier = modifier
            .clip(CircleShape)
            .background(backgroundColor)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (showDot) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(contentColor)
            )
            Spacer(modifier = Modifier.width(6.dp))
        }
        Text(
            text = text,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.labelMedium.copy(
                fontSize = 13.sp,
                lineHeight = 17.sp,
                color = contentColor,
                fontWeight = FontWeight.SemiBold
            )
        )
    }
}

@Composable
fun SectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    actionText: String? = null,
    onActionClick: (() -> Unit)? = null
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge.copy(
                color = TextPrimary,
                fontWeight = FontWeight.Bold
            )
        )
        if (actionText != null && onActionClick != null) {
            Surface(
                onClick = onActionClick,
                shape = RoundedCornerShape(12.dp),
                color = Color.Transparent
            ) {
                Text(
                    text = actionText,
                    style = MaterialTheme.typography.labelLarge.copy(
                        color = DeepTeal,
                        fontWeight = FontWeight.SemiBold
                    ),
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                )
            }
        }
    }
}
