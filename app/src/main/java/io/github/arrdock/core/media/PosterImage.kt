package io.github.arrdock.core.media

import android.graphics.Bitmap
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.arrdock.core.design.ObsidianTokens

@Composable
fun PosterImage(
    loader: PosterLoader,
    url: String?,
    title: String,
    fallbackUrl: String? = null,
    apiKey: String? = null,
    allowSelfSignedTls: Boolean = false,
    cornerRadius: Dp = 12.dp,
    accentColor: Color = ObsidianTokens.Cyan,
    modifier: Modifier = Modifier
) {
    var bitmap by remember(url, fallbackUrl) { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(url, fallbackUrl, apiKey, allowSelfSignedTls) {
        bitmap = if (!url.isNullOrBlank() || !fallbackUrl.isNullOrBlank()) {
            loader.load(
                url = url.orEmpty(),
                fallbackUrl = fallbackUrl,
                apiKey = apiKey,
                allowSelfSignedTls = allowSelfSignedTls
            )
        } else {
            null
        }
    }

    val shape = RoundedCornerShape(cornerRadius)
    Box(
        modifier = modifier
            .clip(shape)
            .background(Color(0xFF151C2C))
            .border(BorderStroke(1.dp, ObsidianTokens.CardBorder), shape),
        contentAlignment = Alignment.Center
    ) {
        if (bitmap == null) {
            Text(
                text = title.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "?",
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = accentColor.copy(alpha = 0.65f)
            )
        }
        AnimatedVisibility(
            visible = bitmap != null,
            enter = fadeIn()
        ) {
            bitmap?.let { bmp ->
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }
}
