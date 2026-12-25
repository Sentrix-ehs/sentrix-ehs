package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.media.PhotoProcessor
import com.example.ui.theme.SentinelColors

/**
 * Decodes Base64 images off the UI thread on [kotlinx.coroutines.Dispatchers.Default] with
 * an instant O(1) LRU cache fast-path so scrolling lists never block the main thread or flicker.
 */
@Composable
fun rememberDecodedBase64Image(
    base64: String?,
    maxDimensionPx: Int = 512
): ImageBitmap? {
    val cached = remember(base64, maxDimensionPx) {
        PhotoProcessor.getCachedImageBitmap(base64, maxDimensionPx)
    }
    val decoded by produceState(initialValue = cached, key1 = base64, key2 = maxDimensionPx) {
        value = if (cached != null) {
            cached
        } else {
            PhotoProcessor.decodeBase64ToImageBitmapAsync(base64, maxDimensionPx)
        }
    }
    return decoded
}

@Composable
fun UserAvatar(
    displayName: String,
    photoBase64: String?,
    modifier: Modifier = Modifier,
    size: Dp = 36.dp,
    borderColor: Color = SentinelColors.current.emeraldHeader.copy(alpha = 0.25f)
) {
    val imageBitmap = rememberDecodedBase64Image(photoBase64, maxDimensionPx = 160)
    val initials = remember(displayName) {
        val parts = displayName.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
        when {
            parts.size >= 2 -> "${parts[0].first()}${parts[1].first()}".uppercase()
            parts.size == 1 -> parts[0].take(2).uppercase()
            else -> "SS"
        }
    }
    val colors = SentinelColors.current

    Surface(
        modifier = modifier.size(size),
        shape = CircleShape,
        color = colors.emeraldSoft,
        border = BorderStroke(1.2.dp, borderColor)
    ) {
        if (imageBitmap != null) {
            Image(
                bitmap = imageBitmap,
                contentDescription = "$displayName profile photo",
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape),
                contentScale = ContentScale.Crop
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(colors.emeraldSoft),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = initials,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontSize = (size.value * 0.36f).coerceIn(10f, 22f).sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = colors.emeraldHeader
                )
            }
        }
    }
}

@Composable
fun CompanyLogoBadge(
    companyName: String,
    logoBase64: String?,
    modifier: Modifier = Modifier,
    size: Dp = 38.dp
) {
    val imageBitmap = rememberDecodedBase64Image(logoBase64, maxDimensionPx = 192)
    val colors = SentinelColors.current
    val initials = remember(companyName) {
        companyName.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
            .take(2).joinToString("") { it.first().uppercase() }.ifBlank { "SS" }
    }

    Surface(
        modifier = modifier.size(size),
        shape = MaterialTheme.shapes.small,
        color = Color.White,
        border = BorderStroke(1.dp, colors.cardBorder)
    ) {
        if (imageBitmap != null) {
            Image(
                bitmap = imageBitmap,
                contentDescription = "$companyName logo",
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
        } else {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                Text(
                    text = initials,
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.emeraldHeader,
                    fontWeight = FontWeight.ExtraBold
                )
            }
        }
    }
}
