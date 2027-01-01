package com.kitabikeeda.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.kitabikeeda.app.model.Book
import kotlin.math.abs

private val coverPalettes = listOf(
    listOf(Color(0xFF8C4A32), Color(0xFF562819)),
    listOf(Color(0xFF4F6D56), Color(0xFF2B3F30)),
    listOf(Color(0xFF4A5E7A), Color(0xFF283548)),
    listOf(Color(0xFF7D5A44), Color(0xFF4A3121)),
    listOf(Color(0xFF6B5B7B), Color(0xFF3E3249)),
    listOf(Color(0xFF916C3A), Color(0xFF583E1B)),
)

private val BookCoverShape = RoundedCornerShape(
    topStart = 3.dp,
    bottomStart = 3.dp,
    topEnd = 10.dp,
    bottomEnd = 10.dp,
)

@Composable
fun BookCoverArt(
    book: Book,
    modifier: Modifier = Modifier,
    elevation: Dp = 4.dp,
) {
    val palette = coverPalettes[abs(book.title.hashCode()) % coverPalettes.size]
    Box(
        modifier = modifier
            .shadow(elevation = elevation, shape = BookCoverShape, clip = false)
            .clip(BookCoverShape)
            .background(Brush.verticalGradient(palette)),
        contentAlignment = Alignment.Center,
    ) {
        // Warm clothbound fallback behind cover image
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = 12.dp, end = 10.dp, top = 12.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(
                imageVector = Icons.Rounded.AutoStories,
                contentDescription = null,
                tint = Color(0xFFF9EFE1).copy(alpha = 0.45f),
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = book.title,
                color = Color(0xFFFDF7EE),
                style = MaterialTheme.typography.labelLarge.copy(
                    fontFamily = FontFamily.Serif,
                    fontWeight = FontWeight.SemiBold,
                ),
                textAlign = TextAlign.Center,
                maxLines = 4,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = book.authorText,
                color = Color(0xFFF2E2CC).copy(alpha = 0.85f),
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = FontFamily.Serif,
                    fontStyle = FontStyle.Italic,
                ),
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        if (!book.coverUrl.isNullOrBlank()) {
            AsyncImage(
                model = book.coverUrl,
                contentDescription = book.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }

        // Tactile book-spine crease shadow + paper ridge highlight on left edge
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .width(10.dp)
                .align(Alignment.CenterStart)
                .background(
                    Brush.horizontalGradient(
                        0f to Color.Black.copy(alpha = 0.28f),
                        0.28f to Color.White.copy(alpha = 0.16f),
                        0.52f to Color.Black.copy(alpha = 0.18f),
                        1f to Color.Transparent,
                    )
                )
        )
    }
}

@Composable
fun BookGridCard(
    book: Book,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    progress: Float? = null,
    isDownloaded: Boolean = false,
    inLibrary: Boolean = false,
    badgeText: String? = null,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(bottom = 4.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(0.68f),
        ) {
            BookCoverArt(
                book = book,
                elevation = 5.dp,
                modifier = Modifier.fillMaxSize(),
            )

            Row(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(6.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                if (isDownloaded) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.94f),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CloudDone,
                            contentDescription = "Downloaded",
                            tint = MaterialTheme.colorScheme.onSecondary,
                            modifier = Modifier
                                .padding(4.dp)
                                .size(12.dp),
                        )
                    }
                } else if (inLibrary) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.92f),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = "In Library",
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier
                                .padding(4.dp)
                                .size(12.dp),
                        )
                    }
                }
            }

            if (!badgeText.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = Color(0xFF1F1713).copy(alpha = 0.78f),
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(start = 10.dp, bottom = 6.dp),
                ) {
                    Text(
                        text = badgeText,
                        color = Color(0xFFFDF7EE),
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }
            }
        }

        if (progress != null && progress > 0f) {
            LinearProgressIndicator(
                progress = { progress.coerceIn(0f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 7.dp)
                    .height(2.5.dp)
                    .clip(RoundedCornerShape(2.dp)),
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            )
        }

        Text(
            text = book.title,
            style = MaterialTheme.typography.titleMedium.copy(
                fontFamily = FontFamily.Serif,
                fontWeight = FontWeight.Medium,
            ),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 7.dp),
        )
        Text(
            text = book.authorText,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontFamily = FontFamily.Serif,
                fontStyle = FontStyle.Italic,
            ),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
