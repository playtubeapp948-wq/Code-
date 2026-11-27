package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import com.example.model.CodeLanguage
import com.example.ui.theme.CyanNeon
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.JetBrainsMonoFontFamily
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun CodeSpaceHexLogo(
    modifier: Modifier = Modifier,
    size: Dp = 64.dp,
) {
    Canvas(modifier = modifier.size(size)) {
        val cx = this.size.width / 2f
        val cy = this.size.height / 2f
        val radius = this.size.minDimension * 0.44f

        val hexPath = Path().apply {
            for (i in 0 until 6) {
                val angleRad = Math.toRadians((60.0 * i - 90.0))
                val x = cx + (radius * cos(angleRad)).toFloat()
                val y = cy + (radius * sin(angleRad)).toFloat()
                if (i == 0) moveTo(x, y) else lineTo(x, y)
            }
            close()
        }

        drawPath(
            path = hexPath,
            brush = Brush.linearGradient(
                colors = listOf(Color(0xFF152248), Color(0xFF2B1459)),
                start = Offset.Zero,
                end = Offset(this.size.width, this.size.height),
            ),
        )
        drawPath(
            path = hexPath,
            brush = Brush.linearGradient(
                colors = listOf(CyanNeon, ElectricViolet),
                start = Offset.Zero,
                end = Offset(this.size.width, this.size.height),
            ),
            style = Stroke(width = this.size.minDimension * 0.06f, join = StrokeJoin.Round),
        )

        val strokeW = this.size.minDimension * 0.07f
        val leftX = cx - radius * 0.24f
        val rightX = cx + radius * 0.24f
        val arm = radius * 0.22f

        // '<'
        drawPath(
            path = Path().apply {
                moveTo(leftX, cy - arm)
                lineTo(leftX - arm * 0.9f, cy)
                lineTo(leftX, cy + arm)
            },
            color = CyanNeon,
            style = Stroke(width = strokeW, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
        // '>'
        drawPath(
            path = Path().apply {
                moveTo(rightX, cy - arm)
                lineTo(rightX + arm * 0.9f, cy)
                lineTo(rightX, cy + arm)
            },
            color = Color(0xFFC084FC),
            style = Stroke(width = strokeW, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
        // '/'
        drawLine(
            color = Color.White,
            start = Offset(cx + radius * 0.1f, cy - arm * 1.1f),
            end = Offset(cx - radius * 0.1f, cy + arm * 1.1f),
            strokeWidth = strokeW * 0.9f,
            cap = StrokeCap.Round,
        )
    }
}

@Composable
fun GradientActionButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    leadingIcon: (@Composable () -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
) {
    val shape = RoundedCornerShape(14.dp)
    val brush = if (enabled) {
        Brush.horizontalGradient(listOf(CyanNeon, ElectricViolet))
    } else {
        Brush.horizontalGradient(
            listOf(
                MaterialTheme.colorScheme.surfaceVariant,
                MaterialTheme.colorScheme.surfaceVariant,
            )
        )
    }

    Box(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(shape)
            .background(brush)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(contentPadding),
        contentAlignment = Alignment.Center,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (leadingIcon != null) {
                leadingIcon()
                Spacer(Modifier.width(8.dp))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = if (enabled) Color(0xFF050A14) else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
fun LanguageBadgePill(
    language: CodeLanguage,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        color = language.badgeColor.copy(alpha = 0.16f),
        shape = RoundedCornerShape(8.dp),
    ) {
        Text(
            text = language.shortCode,
            modifier = Modifier
                .border(1.dp, language.badgeColor.copy(alpha = 0.55f), RoundedCornerShape(8.dp))
                .padding(horizontal = 8.dp, vertical = 3.dp),
            fontFamily = JetBrainsMonoFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 11.sp,
            color = language.badgeColor,
        )
    }
}
