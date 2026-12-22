package io.github.arrdock.core.design

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun BentoCard(
    modifier: Modifier = Modifier,
    borderColor: Color = ObsidianTokens.CardBorder,
    accentGlow: Color? = null,
    onClick: (() -> Unit)? = null,
    contentPadding: Dp = 14.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(ObsidianTokens.CardRadius)
    val bgBrush = if (accentGlow != null) {
        Brush.verticalGradient(
            colors = listOf(
                accentGlow.copy(alpha = 0.14f),
                ObsidianTokens.CardSurface
            )
        )
    } else {
        Brush.verticalGradient(
            colors = listOf(
                ObsidianTokens.CardSurfaceElevated,
                ObsidianTokens.CardSurface
            )
        )
    }

    Box(
        modifier = modifier
            .clip(shape)
            .background(bgBrush)
            .border(BorderStroke(1.dp, borderColor), shape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(contentPadding)
    ) {
        Column(content = content)
    }
}

@Composable
fun StatusDot(
    color: Color,
    size: Dp = 8.dp,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(color)
    )
}

@Composable
fun ServiceStatusPill(
    name: String,
    online: Boolean,
    configured: Boolean,
    latencyMs: Long?,
    accentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val dotColor = when {
        !configured -> ObsidianTokens.TextMuted
        online -> accentColor
        else -> ObsidianTokens.Rose
    }
    val statusText = when {
        !configured -> "Off"
        online && latencyMs != null -> "${latencyMs}ms"
        online -> "OK"
        else -> "Err"
    }

    Surface(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(ObsidianTokens.PillRadius),
        color = ObsidianTokens.CardSurfaceSolid,
        border = BorderStroke(
            1.dp,
            if (online) dotColor.copy(alpha = 0.35f) else ObsidianTokens.CardBorder
        )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            StatusDot(color = dotColor, size = 7.dp)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = name,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = ObsidianTokens.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                TabularText(
                    text = statusText,
                    style = TextStyle(
                        fontSize = 10.sp,
                        color = if (configured && !online) ObsidianTokens.Rose else ObsidianTokens.TextSecondary
                    )
                )
            }
        }
    }
}

@Composable
fun TabularText(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = LocalTextStyle.current,
    maxLines: Int = 1,
    overflow: TextOverflow = TextOverflow.Ellipsis
) {
    Text(
        text = text,
        modifier = modifier,
        style = style.copy(fontFeatureSettings = "tnum"),
        maxLines = maxLines,
        overflow = overflow
    )
}

@Composable
fun BentoProgressBar(
    progress: Float,
    color: Color,
    trackColor: Color = Color(0xFF1A2233),
    height: Dp = 6.dp,
    modifier: Modifier = Modifier
) {
    val animated by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 350),
        label = "bento_progress"
    )
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(height))
            .background(trackColor)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(animated)
                .height(height)
                .clip(RoundedCornerShape(height))
                .background(color)
        )
    }
}

@Composable
fun SpeedSparkline(
    downSamples: List<Long>,
    upSamples: List<Long>,
    modifier: Modifier = Modifier
) {
    val maxVal = maxOf(
        downSamples.maxOrNull() ?: 0L,
        upSamples.maxOrNull() ?: 0L,
        1024L
    ).toFloat()

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(30.dp)
    ) {
        val w = size.width
        val h = size.height

        fun drawSeries(samples: List<Long>, color: Color, fillAlpha: Float) {
            if (samples.size < 2) return
            val step = w / (samples.size - 1).coerceAtLeast(1)
            val linePath = Path()
            val fillPath = Path()
            samples.forEachIndexed { idx, value ->
                val x = idx * step
                val y = h - ((value.toFloat() / maxVal).coerceIn(0f, 1f) * (h - 4f)) - 2f
                if (idx == 0) {
                    linePath.moveTo(x, y)
                    fillPath.moveTo(x, h)
                    fillPath.lineTo(x, y)
                } else {
                    linePath.lineTo(x, y)
                    fillPath.lineTo(x, y)
                }
            }
            fillPath.lineTo((samples.size - 1) * step, h)
            fillPath.close()

            drawPath(
                path = fillPath,
                brush = Brush.verticalGradient(
                    colors = listOf(color.copy(alpha = fillAlpha), Color.Transparent)
                )
            )
            drawPath(
                path = linePath,
                color = color,
                style = Stroke(width = 2.5f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
        }

        drawSeries(upSamples, ObsidianTokens.Emerald, 0.12f)
        drawSeries(downSamples, ObsidianTokens.Cyan, 0.22f)
    }
}

@Composable
fun BackgroundActivityBanner(
    activities: List<io.github.arrdock.core.model.BackgroundActivity>,
    onDismiss: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    if (activities.isEmpty()) return
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        activities.take(3).forEach { act ->
            val accent = when (act.status) {
                io.github.arrdock.core.model.ActivityStatus.RUNNING -> ObsidianTokens.Cyan
                io.github.arrdock.core.model.ActivityStatus.DONE -> ObsidianTokens.Emerald
                io.github.arrdock.core.model.ActivityStatus.ERROR -> ObsidianTokens.Rose
            }
            val badge = when (act.status) {
                io.github.arrdock.core.model.ActivityStatus.RUNNING -> "RUNNING"
                io.github.arrdock.core.model.ActivityStatus.DONE -> "DONE"
                io.github.arrdock.core.model.ActivityStatus.ERROR -> "FAILED"
            }
            BentoCard(
                accentGlow = accent,
                borderColor = accent.copy(alpha = 0.4f),
                contentPadding = 10.dp,
                onClick = { onDismiss(act.id) }
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        StatusDot(color = accent, size = 7.dp)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = act.label,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = ObsidianTokens.TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (act.detail.isNotBlank()) {
                                Text(
                                    text = act.detail,
                                    fontSize = 10.sp,
                                    color = ObsidianTokens.TextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                    Text(
                        text = badge,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        color = accent,
                        modifier = Modifier.padding(start = 8.dp)
                    )
                }
                if (act.status == io.github.arrdock.core.model.ActivityStatus.RUNNING) {
                    androidx.compose.foundation.layout.Spacer(Modifier.height(6.dp))
                    androidx.compose.material3.LinearProgressIndicator(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .clip(RoundedCornerShape(4.dp)),
                        color = accent,
                        trackColor = Color(0xFF1A2233)
                    )
                } else if (act.status == io.github.arrdock.core.model.ActivityStatus.DONE) {
                    androidx.compose.foundation.layout.Spacer(Modifier.height(6.dp))
                    BentoProgressBar(progress = 1f, color = ObsidianTokens.Emerald, height = 4.dp)
                }
            }
        }
    }
}
