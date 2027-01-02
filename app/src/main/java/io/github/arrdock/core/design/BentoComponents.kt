package io.github.arrdock.core.design

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.arrdock.core.model.ActivityStatus
import io.github.arrdock.core.model.BackgroundActivity

@Composable
fun BentoCard(
    modifier: Modifier = Modifier,
    borderColor: Color = ObsidianTokens.CardBorder,
    accentGlow: Color? = null,
    containerColor: Color? = null,
    onClick: (() -> Unit)? = null,
    contentPadding: Dp = 16.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(ObsidianTokens.CardRadius)
    val isPureBlack = LocalOledPureBlack.current
    val baseSurface = containerColor ?: when {
        isPureBlack -> Color(0xFF0A0C10)
        accentGlow != null -> ObsidianTokens.CardSurfaceSolid
        else -> ObsidianTokens.CardSurfaceSolid
    }
    val bgBrush = if (accentGlow != null && containerColor == null) {
        Brush.verticalGradient(
            colors = listOf(
                accentGlow.copy(alpha = if (isPureBlack) 0.08f else 0.10f),
                baseSurface
            )
        )
    } else {
        Brush.verticalGradient(colors = listOf(baseSurface, baseSurface))
    }
    val subtleBorder = if (isPureBlack) Color(0x14FFFFFF) else borderColor

    Box(
        modifier = modifier
            .clip(shape)
            .background(bgBrush)
            .border(BorderStroke(0.8.dp, subtleBorder), shape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(contentPadding)
    ) {
        Column(content = content)
    }
}

@Composable
fun CircularStorageGauge(
    progress: Float,
    label: String,
    accentColor: Color = ObsidianTokens.Cyan,
    size: Dp = 84.dp,
    strokeWidth: Dp = 8.dp,
    modifier: Modifier = Modifier
) {
    val animated by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 550),
        label = "storage_ring"
    )
    Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.size(size)) {
            val stroke = strokeWidth.toPx()
            val inset = stroke / 2f
            val arcSize = androidx.compose.ui.geometry.Size(this.size.width - stroke, this.size.height - stroke)
            val topLeft = Offset(inset, inset)
            drawArc(
                color = Color(0x1FFFFFFF),
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = stroke, cap = StrokeCap.Round)
            )
            if (animated > 0.005f) {
                drawArc(
                    color = accentColor,
                    startAngle = -90f,
                    sweepAngle = 360f * animated,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = stroke, cap = StrokeCap.Round)
                )
            }
        }
        TabularText(
            text = label,
            style = TextStyle(
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = accentColor
            )
        )
    }
}

@Composable
fun ServiceBrandBadge(
    service: io.github.arrdock.core.model.ServiceType,
    size: Dp = 36.dp,
    dimmed: Boolean = false
) {
    val (bg, fg, tag) = when (service) {
        io.github.arrdock.core.model.ServiceType.SONARR -> Triple(Color(0xFF1A2B36), Color(0xFF60C8F5), "SN")
        io.github.arrdock.core.model.ServiceType.RADARR -> Triple(Color(0xFF2D2518), Color(0xFFFBBF24), "RD")
        io.github.arrdock.core.model.ServiceType.QBITTORRENT -> Triple(Color(0xFF1B2B40), Color(0xFF60A5FA), "qb")
        io.github.arrdock.core.model.ServiceType.JELLYFIN -> Triple(Color(0xFF241E38), Color(0xFFA78BFA), "JF")
        io.github.arrdock.core.model.ServiceType.PROWLARR -> Triple(Color(0xFF332018), Color(0xFFFB923C), "PR")
        io.github.arrdock.core.model.ServiceType.JELLYSEERR -> Triple(Color(0xFF1D223A), Color(0xFF818CF8), "SR")
        io.github.arrdock.core.model.ServiceType.BAZARR -> Triple(Color(0xFF1A2E2A), Color(0xFF5EEAD4), "BZ")
        io.github.arrdock.core.model.ServiceType.SABNZBD -> Triple(Color(0xFF302617), Color(0xFFFACC15), "SB")
        io.github.arrdock.core.model.ServiceType.TRANSMISSION -> Triple(Color(0xFF331D22), Color(0xFFFB7185), "TR")
        io.github.arrdock.core.model.ServiceType.ROMARR -> Triple(Color(0xFF2E261A), Color(0xFFFCD34D), "RM")
        io.github.arrdock.core.model.ServiceType.LIDARR -> Triple(Color(0xFF182E24), Color(0xFF6EE7B7), "LD")
        io.github.arrdock.core.model.ServiceType.READARR -> Triple(Color(0xFF1B2732), Color(0xFF7DD3FC), "RE")
    }
    val finalBg = if (dimmed) Color(0xFF1D2129) else bg
    val finalFg = if (dimmed) ObsidianTokens.TextMuted else fg
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(finalBg)
            .border(0.8.dp, finalFg.copy(alpha = if (dimmed) 0.12f else 0.28f), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = tag,
            fontSize = (size.value * 0.34f).sp,
            fontWeight = FontWeight.ExtraBold,
            color = finalFg,
            letterSpacing = (-0.5).sp
        )
    }
}

@Composable
fun StatusDot(
    color: Color,
    size: Dp = 8.dp,
    modifier: Modifier = Modifier,
    glow: Boolean = false
) {
    if (glow) {
        Box(modifier = modifier, contentAlignment = Alignment.Center) {
            Box(
                modifier = Modifier
                    .size(size * 1.9f)
                    .clip(CircleShape)
                    .background(color.copy(alpha = 0.24f))
            )
            Box(
                modifier = Modifier
                    .size(size)
                    .clip(CircleShape)
                    .background(color)
            )
        }
    } else {
        Box(
            modifier = modifier
                .size(size)
                .clip(CircleShape)
                .background(color)
        )
    }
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
            if (online) dotColor.copy(alpha = 0.38f) else ObsidianTokens.CardBorder
        )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            StatusDot(color = dotColor, size = 7.dp, glow = online)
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
    trackColor: Color = Color(0xFF172033),
    height: Dp = 6.dp,
    modifier: Modifier = Modifier
) {
    val animated by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 360),
        label = "bento_progress"
    )
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(height))
            .background(trackColor)
    ) {
        if (animated > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(animated)
                    .height(height)
                    .clip(RoundedCornerShape(height))
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(color.copy(alpha = 0.78f), color)
                        )
                    )
            )
        }
    }
}

@Composable
fun SpeedSparkline(
    downSamples: List<Long>,
    upSamples: List<Long>,
    modifier: Modifier = Modifier,
    onScrubIndex: ((Int?) -> Unit)? = null
) {
    val count = maxOf(downSamples.size, upSamples.size)
    val maxVal = maxOf(
        downSamples.maxOrNull() ?: 0L,
        upSamples.maxOrNull() ?: 0L,
        1024L
    ).toFloat()
    var scrubIdx by remember(count) { mutableStateOf<Int?>(null) }

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(42.dp)
            .then(
                if (onScrubIndex != null && count >= 2) {
                    Modifier
                        .pointerInput(count) {
                            detectTapGestures(
                                onPress = { offset ->
                                    val idx = ((offset.x / size.width.coerceAtLeast(1)) * (count - 1))
                                        .toInt()
                                        .coerceIn(0, count - 1)
                                    scrubIdx = idx
                                    onScrubIndex(idx)
                                    tryAwaitRelease()
                                    scrubIdx = null
                                    onScrubIndex(null)
                                }
                            )
                        }
                        .pointerInput(count) {
                            detectHorizontalDragGestures(
                                onDragEnd = {
                                    scrubIdx = null
                                    onScrubIndex(null)
                                },
                                onDragCancel = {
                                    scrubIdx = null
                                    onScrubIndex(null)
                                },
                                onHorizontalDrag = { change, _ ->
                                    val idx = ((change.position.x / size.width.coerceAtLeast(1)) * (count - 1))
                                        .toInt()
                                        .coerceIn(0, count - 1)
                                    scrubIdx = idx
                                    onScrubIndex(idx)
                                }
                            )
                        }
                } else Modifier
            )
    ) {
        val w = size.width
        val h = size.height

        fun drawSeries(samples: List<Long>, color: Color, fillAlpha: Float) {
            if (samples.size < 2) return
            val step = w / (samples.size - 1).coerceAtLeast(1)
            val points = samples.mapIndexed { idx, value ->
                val x = idx * step
                val y = h - ((value.toFloat() / maxVal).coerceIn(0f, 1f) * (h - 10f)) - 5f
                Offset(x, y)
            }

            val linePath = Path().apply { moveTo(points.first().x, points.first().y) }
            val fillPath = Path().apply {
                moveTo(points.first().x, h)
                lineTo(points.first().x, points.first().y)
            }

            for (i in 1 until points.size) {
                val prev = points[i - 1]
                val curr = points[i]
                val midX = (prev.x + curr.x) / 2f
                linePath.cubicTo(midX, prev.y, midX, curr.y, curr.x, curr.y)
                fillPath.cubicTo(midX, prev.y, midX, curr.y, curr.x, curr.y)
            }
            fillPath.lineTo(points.last().x, h)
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
                style = Stroke(width = 3f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
            val activeIdx = scrubIdx?.coerceIn(0, points.lastIndex) ?: points.lastIndex
            val tip = points[activeIdx]
            drawCircle(color = color.copy(alpha = 0.30f), radius = 7.5f, center = tip)
            drawCircle(color = color, radius = 3.5f, center = tip)
        }

        drawSeries(upSamples, ObsidianTokens.Emerald, 0.14f)
        drawSeries(downSamples, ObsidianTokens.Cyan, 0.25f)

        val active = scrubIdx
        if (active != null && count >= 2) {
            val x = (active.toFloat() / (count - 1).toFloat()) * w
            drawLine(
                color = ObsidianTokens.TextPrimary.copy(alpha = 0.45f),
                start = Offset(x, 0f),
                end = Offset(x, h),
                strokeWidth = 2f,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
            )
        }
    }
}

@Composable
fun BackgroundActivityBanner(
    activities: List<BackgroundActivity>,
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
                ActivityStatus.RUNNING -> ObsidianTokens.Cyan
                ActivityStatus.DONE -> ObsidianTokens.Emerald
                ActivityStatus.ERROR -> ObsidianTokens.Rose
            }
            val badge = when (act.status) {
                ActivityStatus.RUNNING -> "RUNNING"
                ActivityStatus.DONE -> "DONE"
                ActivityStatus.ERROR -> "FAILED"
            }
            BentoCard(
                accentGlow = accent,
                borderColor = accent.copy(alpha = 0.42f),
                contentPadding = 11.dp,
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
                        StatusDot(color = accent, size = 7.dp, glow = act.status == ActivityStatus.RUNNING)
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
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = accent.copy(alpha = 0.16f),
                        modifier = Modifier.padding(start = 8.dp)
                    ) {
                        Text(
                            text = badge,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            color = accent,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
                if (act.status == ActivityStatus.RUNNING) {
                    Spacer(Modifier.height(6.dp))
                    LinearProgressIndicator(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .clip(RoundedCornerShape(4.dp)),
                        color = accent,
                        trackColor = Color(0xFF172033)
                    )
                } else if (act.status == ActivityStatus.DONE) {
                    Spacer(Modifier.height(6.dp))
                    BentoProgressBar(progress = 1f, color = ObsidianTokens.Emerald, height = 4.dp)
                }
            }
        }
    }
}
