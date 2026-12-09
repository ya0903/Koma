package com.koma.client.ui.reader.image

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BrokenImage
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImagePainter
import coil3.compose.SubcomposeAsyncImage
import coil3.compose.SubcomposeAsyncImageContent
import coil3.request.ImageRequest
import coil3.request.transformations
import coil3.size.Size
import com.koma.client.ui.reader.common.FitMode

/**
 * One pager page: a single image, or two side-by-side forming a spread. In a spread the
 * images meet at the gutter (first page hugs the centre line), RTL swaps their order.
 */
@Composable
fun ReaderSpread(
    urls: List<String>,
    pageNumbers: List<Int>,
    fitMode: FitMode,
    cropBorders: Boolean,
    rtl: Boolean,
    background: Color,
    modifier: Modifier = Modifier,
) {
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        if (urls.size == 1) {
            FittedPage(urls[0], pageNumbers[0], fitMode, cropBorders, background)
        } else {
            val ordered = if (rtl) urls.zip(pageNumbers).reversed() else urls.zip(pageNumbers)
            Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.Center) {
                ordered.forEachIndexed { i, (url, num) ->
                    Box(
                        Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        contentAlignment = if (i == 0) Alignment.CenterEnd else Alignment.CenterStart,
                    ) {
                        PageImage(
                            url = url,
                            pageNumber = num,
                            contentScale = ContentScale.Fit,
                            cropBorders = cropBorders,
                            background = background,
                            alignment = if (i == 0) Alignment.CenterEnd else Alignment.CenterStart,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FittedPage(url: String, pageNumber: Int, fitMode: FitMode, cropBorders: Boolean, background: Color) {
    when (fitMode) {
        FitMode.SCREEN -> PageImage(url, pageNumber, ContentScale.Fit, cropBorders, background, modifier = Modifier.fillMaxSize())
        FitMode.WIDTH -> Box(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
            contentAlignment = Alignment.TopCenter,
        ) {
            PageImage(
                url, pageNumber, ContentScale.FillWidth, cropBorders, background,
                placeholderHeight = 600.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .wrapContentHeight(),
            )
        }
        FitMode.HEIGHT -> Box(
            Modifier
                .fillMaxSize()
                .horizontalScroll(rememberScrollState()),
            contentAlignment = Alignment.Center,
        ) {
            PageImage(
                url, pageNumber, ContentScale.FillHeight, cropBorders, background,
                modifier = Modifier
                    .fillMaxHeight()
                    .wrapContentWidth(),
            )
        }
        FitMode.ORIGINAL -> PageImage(url, pageNumber, ContentScale.None, cropBorders, background, modifier = Modifier.fillMaxSize())
    }
}

/**
 * A page image. Decodes at original resolution (so zoom stays sharp) unless [fullResolution]
 * is false (webtoon strips, where width-fit decoding saves a lot of memory).
 */
@Composable
fun PageImage(
    url: String,
    pageNumber: Int,
    contentScale: ContentScale,
    cropBorders: Boolean,
    background: Color,
    modifier: Modifier = Modifier,
    alignment: Alignment = Alignment.Center,
    fullResolution: Boolean = true,
    placeholderHeight: Dp? = null,
) {
    val context = LocalContext.current
    var retry by remember { mutableIntStateOf(0) }
    val fg = if (background.luminance() > 0.5f) Color.Black else Color.White
    val request = remember(url, cropBorders, fullResolution, retry) {
        ImageRequest.Builder(context)
            .data(url)
            .apply { if (fullResolution) size(Size.ORIGINAL) }
            .apply { if (cropBorders) transformations(CropBordersTransformation()) }
            .build()
    }
    SubcomposeAsyncImage(
        model = request,
        contentDescription = "Page ${pageNumber + 1}",
        contentScale = contentScale,
        alignment = alignment,
        modifier = modifier,
    ) {
        val s by painter.state.collectAsState()
        when (s) {
            is AsyncImagePainter.State.Success -> SubcomposeAsyncImageContent()
            is AsyncImagePainter.State.Error -> Box(
                Modifier
                    .fillMaxWidth()
                    .then(if (placeholderHeight != null) Modifier.height(placeholderHeight) else Modifier.fillMaxSize()),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Rounded.BrokenImage, null, tint = fg.copy(alpha = 0.5f), modifier = Modifier.size(36.dp))
                    Spacer(Modifier.height(8.dp))
                    Text("Page ${pageNumber + 1} didn't load", color = fg.copy(alpha = 0.7f), style = MaterialTheme.typography.bodyMedium)
                    TextButton(onClick = { retry++ }) { Text("Retry") }
                }
            }
            else -> Box(
                Modifier
                    .fillMaxWidth()
                    .then(if (placeholderHeight != null) Modifier.height(placeholderHeight) else Modifier.fillMaxSize())
                    .background(background),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        "${pageNumber + 1}",
                        style = MaterialTheme.typography.displayMedium,
                        color = fg.copy(alpha = 0.12f),
                    )
                    Spacer(Modifier.height(8.dp))
                    CircularProgressIndicator(
                        color = fg.copy(alpha = 0.5f),
                        strokeWidth = 2.dp,
                        modifier = Modifier
                            .size(22.dp)
                            .padding(0.dp),
                    )
                }
            }
        }
    }
}
