@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package com.koma.client.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ImageNotSupported
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.SubcomposeAsyncImage
import coil3.compose.SubcomposeAsyncImageContent
import coil3.compose.AsyncImagePainter
import com.koma.client.domain.model.Book
import com.koma.client.domain.model.Series
import com.koma.client.ui.theme.OverlineStyle

val CoverShape = RoundedCornerShape(10.dp)

/** Animated placeholder used while covers/pages load. */
@Composable
fun ShimmerBox(modifier: Modifier = Modifier, shape: Shape = CoverShape) {
    val base = MaterialTheme.colorScheme.surfaceContainerHigh
    val hi = MaterialTheme.colorScheme.surfaceContainerHighest
    val t = rememberInfiniteTransition(label = "shimmer")
    val x by t.animateFloat(
        initialValue = -1f,
        targetValue = 2f,
        animationSpec = infiniteRepeatable(tween(1300, easing = LinearEasing), RepeatMode.Restart),
        label = "shimmerX",
    )
    Box(
        modifier
            .clip(shape)
            .background(
                Brush.linearGradient(
                    colors = listOf(base, hi, base),
                    start = androidx.compose.ui.geometry.Offset(x * 400f, 0f),
                    end = androidx.compose.ui.geometry.Offset(x * 400f + 400f, 400f),
                ),
            ),
    )
}

/**
 * A cover image with shimmer placeholder, rounded corners and a hairline border so
 * white covers don't bleed into light surfaces.
 */
@Composable
fun CoverImage(
    url: String?,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    shape: Shape = CoverShape,
    blurred: Boolean = false,
    overlay: @Composable BoxScope.() -> Unit = {},
) {
    Box(
        modifier
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .border(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f), shape),
    ) {
        SubcomposeAsyncImage(
            model = url,
            contentDescription = contentDescription,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .then(if (blurred) Modifier.blur(14.dp) else Modifier),
        ) {
            when (painter.state.collectAsStateCompat()) {
                is AsyncImagePainter.State.Loading, is AsyncImagePainter.State.Empty ->
                    ShimmerBox(Modifier.fillMaxSize(), RoundedCornerShape(0.dp))
                is AsyncImagePainter.State.Error -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Icon(
                        Icons.Filled.ImageNotSupported,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                    )
                }
                else -> SubcomposeAsyncImageContent()
            }
        }
        overlay()
    }
}

@Composable
private fun kotlinx.coroutines.flow.StateFlow<AsyncImagePainter.State>.collectAsStateCompat(): AsyncImagePainter.State {
    val s by this.collectAsState()
    return s
}

/** Thin rounded progress bar laid over the bottom of a cover. */
@Composable
fun BoxScope.CoverProgressBar(fraction: Float, color: Color = MaterialTheme.colorScheme.tertiary) {
    if (fraction <= 0f) return
    Box(
        Modifier
            .align(Alignment.BottomCenter)
            .fillMaxWidth()
            .height(4.dp)
            .background(Color.Black.copy(alpha = 0.45f)),
    ) {
        Box(
            Modifier
                .fillMaxHeight()
                .fillMaxWidth(fraction.coerceIn(0f, 1f))
                .background(color),
        )
    }
}

/** Small pill badge pinned to a cover's corner (unread count / NEW / ✓). */
@Composable
fun BoxScope.CoverBadge(text: String? = null, read: Boolean = false, alignment: Alignment = Alignment.TopEnd) {
    if (text == null && !read) return
    Surface(
        shape = RoundedCornerShape(50),
        color = if (read) Color.Black.copy(alpha = 0.6f) else MaterialTheme.colorScheme.tertiary,
        contentColor = if (read) Color.White else MaterialTheme.colorScheme.onTertiary,
        modifier = Modifier
            .align(alignment)
            .padding(6.dp),
    ) {
        if (read) {
            Icon(Icons.Filled.Check, contentDescription = "Read", modifier = Modifier.padding(3.dp).size(12.dp))
        } else {
            Text(
                text!!,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.ExtraBold,
                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
            )
        }
    }
}

fun Book.progressFraction(): Float {
    val p = readProgress ?: return 0f
    if (p.completed) return 1f
    if (pageCount <= 0) return 0f
    return ((p.page + 1).toFloat() / pageCount).coerceIn(0f, 1f)
}

fun Book.isRead(): Boolean = readProgress?.completed == true

fun Book.displayTitle(): String =
    number?.let { n -> if (title.isBlank() || title.trim() == n.toString()) "Chapter $n" else title } ?: title

/** Poster card for a book: cover with progress overlay, series overline and title. */
@Composable
fun BookPoster(
    book: Book,
    width: Dp,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    showSeries: Boolean = true,
    blurUnread: Boolean = false,
    onLongClick: (() -> Unit)? = null,
) {
    Column(
        modifier
            .width(width)
            .clip(MaterialTheme.shapes.small)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick),
    ) {
        CoverImage(
            url = book.thumbUrl,
            contentDescription = book.title,
            blurred = blurUnread && book.readProgress == null,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f),
        ) {
            CoverProgressBar(if (book.isRead()) 0f else book.progressFraction())
            CoverBadge(read = book.isRead())
        }
        Spacer(Modifier.height(8.dp))
        if (showSeries && book.seriesTitle.isNotBlank()) {
            Text(
                book.seriesTitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Text(
            book.displayTitle(),
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Poster card for a series with unread badge. [width] null = fill the grid cell. */
@Composable
fun SeriesPoster(
    series: Series,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    width: Dp? = null,
    showTitle: Boolean = true,
    blurUnread: Boolean = false,
) {
    Column(
        modifier
            .then(if (width != null) Modifier.width(width) else Modifier.fillMaxWidth())
            .clip(MaterialTheme.shapes.small)
            .clickable(onClick = onClick),
    ) {
        val allRead = series.bookCount > 0 && series.readBookCount >= series.bookCount
        CoverImage(
            url = series.thumbUrl,
            contentDescription = series.title,
            blurred = blurUnread && series.readBookCount == 0,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f),
        ) {
            if (series.unreadCount > 0) CoverBadge(text = series.unreadCount.toString())
            else CoverBadge(read = allRead)
            if (series.bookCount > 0 && series.readBookCount in 1 until series.bookCount) {
                CoverProgressBar(series.readBookCount.toFloat() / series.bookCount)
            }
        }
        if (showTitle) {
            Spacer(Modifier.height(8.dp))
            Text(
                series.title,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** Section title with optional overline and "See all" affordance. */
@Composable
fun SectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    overline: String? = null,
    onSeeAll: (() -> Unit)? = null,
) {
    Row(
        modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        Column(Modifier.weight(1f)) {
            if (overline != null) {
                Text(
                    overline.uppercase(),
                    style = OverlineStyle,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            Text(title, style = MaterialTheme.typography.titleLarge)
        }
        if (onSeeAll != null) {
            TextButton(onClick = onSeeAll, contentPadding = PaddingValues(horizontal = 12.dp)) {
                Text("See all")
                Spacer(Modifier.width(4.dp))
                Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(16.dp))
            }
        }
    }
}

/**
 * Wide "keep reading" hero: blurred cover backdrop washed with the cover's own colour,
 * sharp cover on the left, progress and a cover-tinted resume button.
 */
@Composable
fun ContinueHeroCard(
    book: Book,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = rememberCoverColors(book.thumbUrl)
    val wash by animateColorAsState(
        colors?.muted ?: MaterialTheme.colorScheme.surfaceContainerHigh,
        label = "wash",
    )
    val accent by animateColorAsState(colors?.accent ?: MaterialTheme.colorScheme.primary, label = "accent")
    val onAccent = colors?.onAccent ?: MaterialTheme.colorScheme.onPrimary
    val fraction = book.progressFraction()
    val page = (book.readProgress?.page ?: 0) + 1

    Box(
        modifier
            .clip(MaterialTheme.shapes.large)
            .background(wash)
            .clickable(onClick = onClick),
    ) {
        // Backdrop: oversized blurred cover, then a gradient wash for legibility.
        SubcomposeAsyncImage(
            model = book.thumbUrl,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .matchParentSize()
                .blur(28.dp),
            alpha = 0.55f,
        )
        Box(
            Modifier
                .matchParentSize()
                .background(
                    Brush.horizontalGradient(
                        0f to wash.copy(alpha = 0.35f),
                        1f to wash.copy(alpha = 0.92f),
                    ),
                ),
        )
        Row(
            Modifier
                .fillMaxWidth()
                .padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CoverImage(
                url = book.thumbUrl,
                contentDescription = book.title,
                modifier = Modifier
                    .width(104.dp)
                    .aspectRatio(2f / 3f),
            )
            Column(Modifier.weight(1f)) {
                Text(
                    "CONTINUE",
                    style = OverlineStyle,
                    color = Color.White.copy(alpha = 0.75f),
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    book.seriesTitle.ifBlank { book.title },
                    style = MaterialTheme.typography.titleLarge,
                    color = Color.White,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (book.seriesTitle.isNotBlank()) {
                    Text(
                        book.displayTitle(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.8f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.height(12.dp))
                // progress
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.22f)),
                ) {
                    Box(
                        Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(fraction)
                            .clip(CircleShape)
                            .background(accent),
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    if (book.pageCount > 0) "Page $page of ${book.pageCount} · ${(fraction * 100).toInt()}%" else "In progress",
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White.copy(alpha = 0.75f),
                )
                Spacer(Modifier.height(12.dp))
                Surface(
                    onClick = onClick,
                    shape = RoundedCornerShape(50),
                    color = accent,
                    contentColor = onAccent,
                ) {
                    Row(
                        Modifier.padding(start = 12.dp, end = 16.dp, top = 8.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Resume", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
    }
}
