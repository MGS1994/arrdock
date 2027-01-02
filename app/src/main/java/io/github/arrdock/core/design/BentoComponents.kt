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
    size: Dp = 32.dp,
    dimmed: Boolean = false
) {
    val alphaMod = if (dimmed) 0.42f else 1f
    Box(
        modifier = Modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        when (service) {
            io.github.arrdock.core.model.ServiceType.SONARR -> {
                Canvas(modifier = Modifier.size(size)) {
                    val c = Offset(this.size.width / 2f, this.size.height / 2f)
                    val r = this.size.minDimension * 0.42f
                    val ringStroke = this.size.minDimension * 0.13f
                    // Outer white radar ring
                    drawCircle(
                        color = Color(0xFFE2E8F0).copy(alpha = alphaMod),
                        radius = r,
                        center = c,
                        style = Stroke(width = ringStroke)
                    )
                    // 4 crisp dark cutouts creating the iconic Sonarr aperture ring
                    val gapW = this.size.minDimension * 0.10f
                    val bgCut = Color(0xFF151921)
                    drawLine(bgCut, Offset(c.x, c.y - r - ringStroke), Offset(c.x, c.y - r + ringStroke), strokeWidth = gapW)
                    drawLine(bgCut, Offset(c.x, c.y + r - ringStroke), Offset(c.x, c.y + r + ringStroke), strokeWidth = gapW)
                    drawLine(bgCut, Offset(c.x - r - ringStroke, c.y), Offset(c.x - r + ringStroke, c.y), strokeWidth = gapW)
                    drawLine(bgCut, Offset(c.x + r - ringStroke, c.y), Offset(c.x + r + ringStroke, c.y), strokeWidth = gapW)
                    // Center sky-blue core dot
                    drawCircle(
                        color = Color(0xFF38BDF8).copy(alpha = alphaMod),
                        radius = this.size.minDimension * 0.19f,
                        center = c
                    )
                }
            }
            io.github.arrdock.core.model.ServiceType.RADARR -> {
                Canvas(modifier = Modifier.size(size)) {
                    val w = this.size.width
                    val h = this.size.height
                    val outer = Path().apply {
                        moveTo(w * 0.25f, h * 0.16f)
                        lineTo(w * 0.84f, h * 0.50f)
                        lineTo(w * 0.25f, h * 0.84f)
                        close()
                    }
                    val inner = Path().apply {
                        moveTo(w * 0.36f, h * 0.32f)
                        lineTo(w * 0.67f, h * 0.50f)
                        lineTo(w * 0.36f, h * 0.68f)
                        close()
                    }
                    drawPath(
                        outer,
                        color = Color(0xFFF1F5F9).copy(alpha = alphaMod),
                        style = Stroke(width = w * 0.085f, join = StrokeJoin.Round, cap = StrokeCap.Round)
                    )
                    drawPath(inner, color = Color(0xFFFBBF24).copy(alpha = alphaMod))
                }
            }
            io.github.arrdock.core.model.ServiceType.QBITTORRENT -> {
                Box(
                    modifier = Modifier
                        .size(size * 0.90f)
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(
                                colors = listOf(
                                    Color(0xFF60A5FA).copy(alpha = alphaMod),
                                    Color(0xFF2563EB).copy(alpha = alphaMod)
                                )
                            )
                        )
                        .border(0.9.dp, Color.White.copy(alpha = 0.35f * alphaMod), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "qb",
                        fontSize = (size.value * 0.38f).sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White.copy(alpha = alphaMod),
                        letterSpacing = (-0.6).sp
                    )
                }
            }
            io.github.arrdock.core.model.ServiceType.JELLYFIN -> {
                Canvas(modifier = Modifier.size(size)) {
                    val w = this.size.width
                    val h = this.size.height
                    val jfBrush = Brush.linearGradient(
                        colors = listOf(
                            Color(0xFFA78BFA).copy(alpha = alphaMod),
                            Color(0xFF38BDF8).copy(alpha = alphaMod)
                        )
                    )
                    val outer = Path().apply {
                        moveTo(w * 0.50f, h * 0.14f)
                        lineTo(w * 0.87f, h * 0.81f)
                        lineTo(w * 0.13f, h * 0.81f)
                        close()
                    }
                    val inner = Path().apply {
                        moveTo(w * 0.50f, h * 0.37f)
                        lineTo(w * 0.67f, h * 0.69f)
                        lineTo(w * 0.33f, h * 0.69f)
                        close()
                    }
                    drawPath(
                        outer,
                        brush = jfBrush,
                        style = Stroke(width = w * 0.11f, join = StrokeJoin.Round, cap = StrokeCap.Round)
                    )
                    drawPath(inner, brush = jfBrush)
                }
            }
            else -> {
                val (bg, fg, tag) = when (service) {
                    io.github.arrdock.core.model.ServiceType.PROWLARR -> Triple(Color(0xFF362116), Color(0xFFFB923C), "PR")
                    io.github.arrdock.core.model.ServiceType.JELLYSEERR -> Triple(Color(0xFF1D223C), Color(0xFF818CF8), "SR")
                    io.github.arrdock.core.model.ServiceType.BAZARR -> Triple(Color(0xFF18302B), Color(0xFF5EEAD4), "BZ")
                    io.github.arrdock.core.model.ServiceType.SABNZBD -> Triple(Color(0xFF332714), Color(0xFFFACC15), "SB")
                    io.github.arrdock.core.model.ServiceType.TRANSMISSION -> Triple(Color(0xFF351B22), Color(0xFFFB7185), "TR")
                    io.github.arrdock.core.model.ServiceType.ROMARR -> Triple(Color(0xFF2F2616), Color(0xFFFCD34D), "RM")
                    io.github.arrdock.core.model.ServiceType.LIDARR -> Triple(Color(0xFF172F24), Color(0xFF6EE7B7), "LD")
                    io.github.arrdock.core.model.ServiceType.READARR -> Triple(Color(0xFF1A2835), Color(0xFF7DD3FC), "RE")
                    else -> Triple(Color(0xFF1E222B), ObsidianTokens.TextSecondary, "•")
                }
                Box(
                    modifier = Modifier
                        .size(size * 0.90f)
                        .clip(CircleShape)
                        .background(if (dimmed) Color(0xFF1D2129) else bg)
                        .border(0.8.dp, (if (dimmed) ObsidianTokens.TextMuted else fg).copy(alpha = 0.28f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = tag,
                        fontSize = (size.value * 0.34f).sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (dimmed) ObsidianTokens.TextMuted else fg,
                        letterSpacing = (-0.5).sp
                    )
                }
            }
        }
    }
}

@Composable
fun MinimalWaveSparkline(
    samples: List<Long>,
    accentColor: Color = ObsidianTokens.Emerald,
    modifier: Modifier = Modifier
) {
    val maxVal = maxOf(samples.maxOrNull() ?: 0L, 1024L).toFloat()
    Canvas(modifier = modifier.fillMaxWidth()) {
        val w = size.width
        val h = size.height
        val safe = if (samples.size >= 2) samples else listOf(0L, 0L)
        val step = w / (safe.size - 1).coerceAtLeast(1)
        val points = safe.mapIndexed { idx, value ->
            val x = idx * step
            val normalized = (value.toFloat() / maxVal).coerceIn(0f, 1f)
            val y = h - (normalized * (h - 6f)) - 3f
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
                colors = listOf(accentColor.copy(alpha = 0.28f), Color.Transparent)
            )
        )
        drawPath(
            path = linePath,
            color = accentColor,
            style = Stroke(width = 2.6f, cap = StrokeCap.Round, join = StrokeJoin.Round)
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
