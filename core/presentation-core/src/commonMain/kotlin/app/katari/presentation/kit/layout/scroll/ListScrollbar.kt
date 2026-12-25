package app.katari.presentation.kit.layout.scroll

/*
 * MIT License
 *
 * Copyright (c) 2022 Albert Chang
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be included in all
 * copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
 * LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
 * OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
 * SOFTWARE.
 */

/*
 * Code taken from https://gist.github.com/mxalbert1996/33a360fcab2105a31e5355af98216f5a
 * with some modifications to handle contentPadding.
 *
 * Modifiers for regular scrollable list is omitted.
 */

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.util.fastFirstOrNull
import androidx.compose.ui.util.fastSumBy
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.sample
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

/**
 * Draws a scrollbar along the end of a lazy list while it scrolls, [positionOffsetPx] in from the edge. A sticky
 * header's key starts with [STICKY_HEADER_KEY_PREFIX].
 */
@Composable
internal fun Modifier.drawVerticalScrollbar(state: LazyListState, positionOffsetPx: Float = 0f): Modifier {
    val scrolled = remember {
        MutableSharedFlow<Unit>(
            extraBufferCapacity = 1,
            onBufferOverflow = BufferOverflow.DROP_OLDEST,
        )
    }
    val nestedScrollConnection = remember(scrolled) {
        object : NestedScrollConnection {
            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource,
            ): Offset {
                if (consumed.y != 0f) scrolled.tryEmit(Unit)
                return Offset.Zero
            }
        }
    }

    val alpha = remember { Animatable(0f) }
    LaunchedEffect(scrolled, alpha) {
        scrolled
            .sample(0.1.seconds)
            .collectLatest {
                alpha.snapTo(1f)
                delay(ScrollbarFadeDelayMillis.milliseconds)
                alpha.animateTo(0f, animationSpec = FadeOutSpec)
            }
    }

    val isLtr = LocalLayoutDirection.current == LayoutDirection.Ltr
    val thickness = scrollbarThickness()
    val color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.364f)
    return nestedScroll(nestedScrollConnection)
        .drawWithContent {
            drawContent()
            val thumb = state.thumb() ?: return@drawWithContent
            drawRect(
                color = color,
                topLeft = Offset(
                    if (isLtr) size.width - positionOffsetPx - thickness else positionOffsetPx,
                    thumb.start,
                ),
                size = Size(thickness, thumb.length),
                alpha = alpha.value,
            )
        }
}

private class Thumb(val start: Float, val length: Float)

/** Where the thumb sits in pixels, or null when everything shows. Items not laid out count at the average height. */
private fun LazyListState.thumb(): Thumb? {
    val layoutInfo = layoutInfo
    val viewportSize = layoutInfo.viewportSize.height - layoutInfo.beforeContentPadding - layoutInfo.afterContentPadding
    val items = layoutInfo.visibleItemsInfo
    val itemsSize = items.fastSumBy { it.size }
    if (items.isEmpty() || (items.size == layoutInfo.totalItemsCount && itemsSize <= viewportSize)) return null
    val estimatedItemSize = itemsSize.toFloat() / items.size
    val totalSize = estimatedItemSize * layoutInfo.totalItemsCount
    val start = items
        .fastFirstOrNull { (it.key as? String)?.startsWith(STICKY_HEADER_KEY_PREFIX)?.not() ?: true }
        ?.run { layoutInfo.beforeContentPadding + (estimatedItemSize * index - offset) / totalSize * viewportSize }
        ?: 0f
    return Thumb(start, length = viewportSize / totalSize * viewportSize)
}

private val FadeOutSpec = tween<Float>(durationMillis = ScrollbarFadeDurationMillis)
