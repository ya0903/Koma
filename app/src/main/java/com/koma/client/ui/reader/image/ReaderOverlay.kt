package com.koma.client.ui.reader.image

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.FormatListBulleted
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Crop
import androidx.compose.material.icons.rounded.CropFree
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.ViewDay
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.koma.client.ui.reader.common.PageLayout
import com.koma.client.ui.reader.common.ReadingDirection
import com.koma.client.ui.theme.OverlineStyle

private val Chrome = Color(0xF2151A24)
private val ChromeHigh = Color(0xFF232A3A)

/** Komga exposes small page thumbnails — use them for the scrubber strip when we can. */
internal fun thumbnailUrlFor(pageUrl: String): String =
    if (Regex(".*/api/v1/books/[^/]+/pages/\\d+$").matches(pageUrl)) "$pageUrl/thumbnail" else pageUrl

@Composable
fun ReaderOverlay(
    visible: Boolean,
    seriesTitle: String,
    title: String,
    currentPage: Int,
    totalPages: Int,
    pageUrls: List<String>,
    isBookmarked: Boolean,
    isOffline: Boolean,
    direction: ReadingDirection,
    pageLayout: PageLayout,
    cropBorders: Boolean,
    brightness: Float,
    hasPrevBook: Boolean,
    hasNextBook: Boolean,
    onBack: () -> Unit,
    onJumpToPage: (Int) -> Unit,
    onToggleBookmark: () -> Unit,
    onBookmarksListClick: () -> Unit,
    onSettingsClick: () -> Unit,
    onDirectionChange: (ReadingDirection) -> Unit,
    onLayoutChange: (PageLayout) -> Unit,
    onToggleCrop: () -> Unit,
    onBrightnessChange: (Float) -> Unit,
    onPrevBook: () -> Unit,
    onNextBook: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var showBrightness by remember { mutableStateOf(false) }
    val rtl = direction == ReadingDirection.RTL

    Box(modifier.fillMaxSize()) {
        // ---- Top bar ----
        AnimatedVisibility(
            visible = visible,
            enter = slideInVertically { -it } + fadeIn(),
            exit = slideOutVertically { -it } + fadeOut(),
            modifier = Modifier.align(Alignment.TopCenter),
        ) {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = Chrome,
                contentColor = Color.White,
                modifier = Modifier
                    .statusBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 8.dp)
                    .fillMaxWidth(),
            ) {
                Row(
                    Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") }
                    Column(Modifier.weight(1f)) {
                        if (seriesTitle.isNotBlank()) {
                            Text(
                                seriesTitle.uppercase(),
                                style = OverlineStyle,
                                color = Color.White.copy(alpha = 0.6f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Text(
                            title,
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (isOffline) {
                        Icon(
                            Icons.Rounded.CloudOff,
                            contentDescription = "Reading offline copy",
                            tint = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier
                                .padding(horizontal = 6.dp)
                                .size(18.dp),
                        )
                    }
                    IconButton(onClick = onToggleBookmark) {
                        Icon(
                            if (isBookmarked) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                            contentDescription = if (isBookmarked) "Remove bookmark" else "Bookmark this page",
                            tint = if (isBookmarked) MaterialTheme.colorScheme.tertiary else Color.White,
                        )
                    }
                    IconButton(onClick = onBookmarksListClick) {
                        Icon(Icons.AutoMirrored.Rounded.FormatListBulleted, "Bookmarks")
                    }
                    IconButton(onClick = onSettingsClick) { Icon(Icons.Rounded.Tune, "Reader settings") }
                }
            }
        }

        // ---- Bottom dock ----
        AnimatedVisibility(
            visible = visible,
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            Column(
                Modifier
                    .navigationBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 8.dp)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (totalPages > 1) {
                    ThumbnailStrip(
                        pageUrls = pageUrls,
                        currentPage = currentPage,
                        rtl = rtl,
                        onJump = onJumpToPage,
                    )
                }

                Surface(shape = RoundedCornerShape(22.dp), color = Chrome, contentColor = Color.White) {
                    Column(Modifier.padding(horizontal = 6.dp, vertical = 6.dp)) {
                        AnimatedVisibility(showBrightness, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
                            Row(
                                Modifier.padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(Icons.Rounded.LightMode, null, modifier = Modifier.size(18.dp), tint = Color.White.copy(alpha = 0.7f))
                                Spacer(Modifier.width(8.dp))
                                Slider(
                                    value = if (brightness < 0f) 0.5f else brightness,
                                    onValueChange = onBrightnessChange,
                                    valueRange = 0.01f..1f,
                                    colors = sliderColors(),
                                    modifier = Modifier.weight(1f),
                                )
                                Text(
                                    "Auto",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (brightness < 0f) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.6f),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(50))
                                        .clickable { onBrightnessChange(-1f) }
                                        .padding(horizontal = 10.dp, vertical = 6.dp),
                                )
                            }
                        }

                        // Page scrubber — runs right-to-left for manga.
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = if (rtl) onNextBook else onPrevBook, enabled = if (rtl) hasNextBook else hasPrevBook) {
                                Icon(Icons.Rounded.SkipPrevious, if (rtl) "Next chapter" else "Previous chapter")
                            }
                            Text(
                                "${currentPage + 1}",
                                style = MaterialTheme.typography.labelLarge,
                                modifier = Modifier.widthIn(min = 28.dp),
                            )
                            if (totalPages > 1) {
                                var dragging by remember { mutableStateOf(false) }
                                var dragValue by remember { mutableFloatStateOf(currentPage.toFloat()) }
                                CompositionLocalProvider(LocalLayoutDirection provides if (rtl) LayoutDirection.Rtl else LayoutDirection.Ltr) {
                                    Slider(
                                        value = if (dragging) dragValue else currentPage.toFloat(),
                                        onValueChange = {
                                            dragging = true
                                            dragValue = it
                                        },
                                        onValueChangeFinished = {
                                            dragging = false
                                            onJumpToPage(dragValue.toInt())
                                        },
                                        valueRange = 0f..(totalPages - 1).toFloat(),
                                        colors = sliderColors(),
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            } else {
                                Spacer(Modifier.weight(1f))
                            }
                            Text(
                                "$totalPages",
                                style = MaterialTheme.typography.labelLarge,
                                color = Color.White.copy(alpha = 0.6f),
                                modifier = Modifier.widthIn(min = 28.dp),
                            )
                            IconButton(onClick = if (rtl) onPrevBook else onNextBook, enabled = if (rtl) hasPrevBook else hasNextBook) {
                                Icon(Icons.Rounded.SkipNext, if (rtl) "Previous chapter" else "Next chapter")
                            }
                        }

                        // Quick toggles
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp, vertical = 2.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                        ) {
                            QuickAction(
                                icon = when (direction) {
                                    ReadingDirection.LTR, ReadingDirection.RTL -> Icons.Rounded.SwapHoriz
                                    ReadingDirection.VERTICAL -> Icons.Rounded.SwapVert
                                    ReadingDirection.WEBTOON -> Icons.Rounded.ViewDay
                                },
                                label = when (direction) {
                                    ReadingDirection.LTR -> "Left → right"
                                    ReadingDirection.RTL -> "Manga ←"
                                    ReadingDirection.VERTICAL -> "Vertical"
                                    ReadingDirection.WEBTOON -> "Webtoon"
                                },
                                onClick = {
                                    val all = ReadingDirection.entries
                                    onDirectionChange(all[(direction.ordinal + 1) % all.size])
                                },
                            )
                            QuickAction(
                                icon = if (pageLayout == PageLayout.SINGLE) Icons.Rounded.AutoStories else Icons.Rounded.MenuBook,
                                label = when (pageLayout) {
                                    PageLayout.SINGLE -> "Single"
                                    PageLayout.DOUBLE -> "Spread"
                                    PageLayout.AUTO -> "Auto spread"
                                },
                                enabled = direction.isHorizontal,
                                onClick = {
                                    val all = PageLayout.entries
                                    onLayoutChange(all[(pageLayout.ordinal + 1) % all.size])
                                },
                            )
                            QuickAction(
                                icon = if (cropBorders) Icons.Rounded.Crop else Icons.Rounded.CropFree,
                                label = if (cropBorders) "Cropped" else "Crop",
                                active = cropBorders,
                                onClick = onToggleCrop,
                            )
                            QuickAction(
                                icon = Icons.Rounded.LightMode,
                                label = "Light",
                                active = showBrightness,
                                onClick = { showBrightness = !showBrightness },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun sliderColors() = SliderDefaults.colors(
    thumbColor = Color.White,
    activeTrackColor = MaterialTheme.colorScheme.primary,
    inactiveTrackColor = Color.White.copy(alpha = 0.18f),
)

@Composable
private fun QuickAction(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    active: Boolean = false,
    enabled: Boolean = true,
) {
    val tint = when {
        !enabled -> Color.White.copy(alpha = 0.3f)
        active -> MaterialTheme.colorScheme.primary
        else -> Color.White
    }
    Column(
        Modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(22.dp))
        Spacer(Modifier.height(2.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = tint.copy(alpha = if (enabled) 0.85f else 0.3f), maxLines = 1)
    }
}

@Composable
private fun ThumbnailStrip(
    pageUrls: List<String>,
    currentPage: Int,
    rtl: Boolean,
    onJump: (Int) -> Unit,
) {
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = (currentPage - 2).coerceAtLeast(0))
    LaunchedEffect(currentPage) {
        listState.animateScrollToItem((currentPage - 2).coerceAtLeast(0))
    }
    CompositionLocalProvider(LocalLayoutDirection provides if (rtl) LayoutDirection.Rtl else LayoutDirection.Ltr) {
        LazyRow(
            state = listState,
            contentPadding = PaddingValues(horizontal = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.Bottom,
            modifier = Modifier
                .fillMaxWidth()
                .height(92.dp),
        ) {
            itemsIndexed(pageUrls, key = { i, _ -> i }) { index, url ->
                val selected = index == currentPage
                Box(
                    Modifier
                        .height(if (selected) 92.dp else 80.dp)
                        .aspectRatio(0.68f)
                        .clip(RoundedCornerShape(8.dp))
                        .background(ChromeHigh)
                        .then(
                            if (selected) Modifier.border(BorderStroke(2.dp, MaterialTheme.colorScheme.primary), RoundedCornerShape(8.dp))
                            else Modifier,
                        )
                        .clickable { onJump(index) },
                ) {
                    AsyncImage(
                        model = thumbnailUrlFor(url),
                        contentDescription = "Page ${index + 1}",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                    Text(
                        "${index + 1}",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(3.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(Color.Black.copy(alpha = 0.6f))
                            .padding(horizontal = 4.dp),
                    )
                }
            }
        }
    }
}
