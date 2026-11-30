package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.ResolvedTextDirection
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.isSpecified
import androidx.compose.ui.unit.sp
import com.example.data.local.SyncedWordEntity
import com.example.data.preferences.ReaderHighlightStyle
import com.example.data.preferences.UserPreferences
import com.example.ui.theme.ReaderVisualColors
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

enum class SelectionDragHandle {
    START,
    END
}

data class WordCharSpan(
    val word: SyncedWordEntity,
    val startChar: Int,
    val endChar: Int
)

private data class ParagraphLayoutEntry(
    val paragraphIndex: Int,
    val coordinates: LayoutCoordinates,
    val textLayout: TextLayoutResult,
    val spans: List<WordCharSpan>
)

class ParagraphSelectionRegistry {
    private val entries = mutableStateMapOf<Int, ParagraphLayoutEntry>()

    var startHandleWindowOffset: Offset? by mutableStateOf(null)
    var endHandleWindowOffset: Offset? by mutableStateOf(null)

    internal fun updateEntry(
        paragraphIndex: Int,
        coordinates: LayoutCoordinates,
        textLayout: TextLayoutResult,
        spans: List<WordCharSpan>
    ) {
        entries[paragraphIndex] = ParagraphLayoutEntry(
            paragraphIndex = paragraphIndex,
            coordinates = coordinates,
            textLayout = textLayout,
            spans = spans
        )
    }

    internal fun removeEntry(paragraphIndex: Int) {
        entries.remove(paragraphIndex)
    }

    fun clearHandles() {
        startHandleWindowOffset = null
        endHandleWindowOffset = null
    }

    fun hitTestHandle(windowOffset: Offset, hitRadiusPx: Float): SelectionDragHandle? {
        val start = startHandleWindowOffset
        val end = endHandleWindowOffset
        val startDist = start?.let { (windowOffset - it).getDistance() } ?: Float.MAX_VALUE
        val endDist = end?.let { (windowOffset - it).getDistance() } ?: Float.MAX_VALUE
        val minDist = minOf(startDist, endDist)
        if (minDist > hitRadiusPx) return null
        return if (startDist <= endDist) SelectionDragHandle.START else SelectionDragHandle.END
    }

    fun findWordAtWindowOffset(windowOffset: Offset): SyncedWordEntity? {
        val attached = entries.values.filter { it.coordinates.isAttached && it.spans.isNotEmpty() }
        if (attached.isEmpty()) return null

        val targetEntry = attached.minByOrNull { entry ->
            val topLeft = entry.coordinates.localToWindow(Offset.Zero)
            val height = entry.coordinates.size.height.toFloat().coerceAtLeast(1f)
            val bottom = topLeft.y + height
            when {
                windowOffset.y < topLeft.y -> topLeft.y - windowOffset.y
                windowOffset.y > bottom -> windowOffset.y - bottom
                else -> 0f
            }
        } ?: return null

        val local = targetEntry.coordinates.windowToLocal(windowOffset)
        val w = targetEntry.coordinates.size.width.toFloat().coerceAtLeast(1f)
        val h = targetEntry.coordinates.size.height.toFloat().coerceAtLeast(1f)
        val clampedLocal = Offset(
            x = local.x.coerceIn(0f, w - 1f),
            y = local.y.coerceIn(0f, h - 1f)
        )
        val charOffset = targetEntry.textLayout.getOffsetForPosition(clampedLocal)
        return findSpanForOffset(targetEntry.spans, charOffset)?.word
    }

    fun findWordVerticalBoundsInWindow(paragraphIndex: Int, wordIndex: Int): Pair<Float, Float>? {
        val entry = entries[paragraphIndex] ?: entries.values.firstOrNull { candidate ->
            candidate.spans.any { it.word.wordIndex == wordIndex }
        } ?: return null
        if (!entry.coordinates.isAttached || entry.spans.isEmpty()) return null
        val span = entry.spans.firstOrNull { it.word.wordIndex == wordIndex } ?: return null
        val textLength = entry.textLayout.layoutInput.text.length
        if (textLength <= 0) return null
        val safeChar = span.startChar.coerceIn(0, textLength - 1)
        return runCatching {
            val box = entry.textLayout.getBoundingBox(safeChar)
            val topWindow = entry.coordinates.localToWindow(Offset(0f, box.top)).y
            val bottomWindow = entry.coordinates.localToWindow(Offset(0f, box.bottom)).y
            topWindow to bottomWindow
        }.getOrNull()
    }
}

@Composable
fun SyncedParagraphText(
    paragraphIndex: Int,
    words: List<SyncedWordEntity>,
    activeWordIndex: Int,
    highlightActiveWord: Boolean,
    selectedRange: IntRange? = null,
    activeDragHandle: SelectionDragHandle? = null,
    savedHighlightRanges: List<IntRange> = emptyList(),
    selectionRegistry: ParagraphSelectionRegistry? = null,
    textStyle: TextStyle,
    colors: ReaderVisualColors,
    onWordTap: (SyncedWordEntity) -> Unit,
    onWordLongPress: (SyncedWordEntity) -> Unit,
    onWordSelectionDrag: (anchorWord: SyncedWordEntity, currentWord: SyncedWordEntity) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val spans = remember(words) {
        val list = ArrayList<WordCharSpan>(words.size)
        var cursor = 0
        words.forEachIndexed { idx, w ->
            val start = cursor
            val end = start + w.text.length
            list.add(WordCharSpan(w, start, end))
            cursor = end + if (idx < words.lastIndex) 1 else 0
        }
        list
    }

    val paragraphFirstWord = words.firstOrNull()?.wordIndex ?: -1
    val paragraphLastWord = words.lastOrNull()?.wordIndex ?: -1

    val activeSpan = remember(spans, activeWordIndex, highlightActiveWord) {
        if (!highlightActiveWord) null
        else spans.firstOrNull { it.word.wordIndex == activeWordIndex }
    }

    val localSelectedSpanRange = remember(spans, selectedRange, paragraphFirstWord, paragraphLastWord) {
        if (selectedRange == null || spans.isEmpty()) return@remember null
        if (selectedRange.last < paragraphFirstWord || selectedRange.first > paragraphLastWord) {
            return@remember null
        }
        val firstSpan = spans.firstOrNull { it.word.wordIndex >= selectedRange.first } ?: return@remember null
        val lastSpan = spans.lastOrNull { it.word.wordIndex <= selectedRange.last } ?: return@remember null
        if (firstSpan.startChar <= lastSpan.endChar) {
            firstSpan to lastSpan
        } else null
    }

    val localSavedCharRanges = remember(spans, savedHighlightRanges, paragraphFirstWord, paragraphLastWord) {
        if (savedHighlightRanges.isEmpty() || spans.isEmpty()) return@remember emptyList()
        savedHighlightRanges.mapNotNull { range ->
            if (range.last < paragraphFirstWord || range.first > paragraphLastWord) {
                null
            } else {
                val firstSpan = spans.firstOrNull { it.word.wordIndex >= range.first }
                val lastSpan = spans.lastOrNull { it.word.wordIndex <= range.last }
                if (firstSpan != null && lastSpan != null && firstSpan.startChar < lastSpan.endChar) {
                    firstSpan.startChar to lastSpan.endChar
                } else null
            }
        }
    }

    val activeWordScale = colors.activeWordScale.coerceIn(
        UserPreferences.MIN_ACTIVE_WORD_SCALE,
        UserPreferences.MAX_ACTIVE_WORD_SCALE
    )
    val annotated = remember(
        spans,
        activeWordIndex,
        highlightActiveWord,
        selectedRange,
        colors,
        textStyle.fontSize,
        activeWordScale
    ) {
        buildAnnotatedString {
            spans.forEachIndexed { idx, span ->
                val wordIdx = span.word.wordIndex
                val isSelected = selectedRange != null && wordIdx in selectedRange
                val isActive = highlightActiveWord && wordIdx == activeWordIndex
                val isSpoken = highlightActiveWord && wordIdx < activeWordIndex
                val style = when {
                    isSelected -> SpanStyle(
                        color = colors.selectionTextColor,
                        fontWeight = FontWeight.Medium
                    )
                    isActive -> SpanStyle(
                        color = if (colors.highlightStyle == ReaderHighlightStyle.SOLID_CAPSULE) {
                            colors.proseColor
                        } else {
                            colors.activeWordColor
                        },
                        fontWeight = FontWeight.SemiBold,
                        fontSize = if (activeWordScale > 1.005f && textStyle.fontSize.isSpecified) {
                            textStyle.fontSize * activeWordScale
                        } else {
                            TextUnit.Unspecified
                        }
                    )
                    isSpoken -> SpanStyle(
                        color = colors.spokenProseColor
                    )
                    else -> SpanStyle(
                        color = colors.proseColor
                    )
                }
                withStyle(style) {
                    append(span.word.text)
                }
                if (idx < spans.lastIndex) {
                    append(" ")
                }
            }
        }
    }

    var layoutResult by remember(words) { mutableStateOf<TextLayoutResult?>(null) }
    var layoutCoordinates by remember { mutableStateOf<LayoutCoordinates?>(null) }

    val latestLayoutResult by rememberUpdatedState(layoutResult)
    val latestCoordinates by rememberUpdatedState(layoutCoordinates)
    val latestOnWordTap by rememberUpdatedState(onWordTap)
    val latestOnWordLongPress by rememberUpdatedState(onWordLongPress)
    val latestOnWordSelectionDrag by rememberUpdatedState(onWordSelectionDrag)

    val savedRects = remember(layoutResult, localSavedCharRanges, annotated.length) {
        val layout = layoutResult ?: return@remember emptyList()
        if (localSavedCharRanges.isEmpty()) return@remember emptyList()
        localSavedCharRanges.flatMap { (sChar, eChar) ->
            computeLineSegmentedRects(layout, sChar, eChar, annotated.length)
        }
    }

    val selectionRects = remember(layoutResult, localSelectedSpanRange, annotated.length) {
        val layout = layoutResult ?: return@remember emptyList()
        val (firstSpan, lastSpan) = localSelectedSpanRange ?: return@remember emptyList()
        computeLineSegmentedRects(layout, firstSpan.startChar, lastSpan.endChar, annotated.length)
    }

    val selectionHandles = remember(layoutResult, localSelectedSpanRange, selectedRange, annotated.length, density) {
        val layout = layoutResult ?: return@remember null
        val (firstSpan, lastSpan) = localSelectedSpanRange ?: return@remember null
        if (selectedRange == null || annotated.isEmpty()) return@remember null
        val showStartHandle = firstSpan.word.wordIndex == selectedRange.first
        val showEndHandle = lastSpan.word.wordIndex == selectedRange.last
        val stemEdgeOffsetPx = with(density) { 4.dp.toPx() }
        val handleVertOffsetPx = with(density) { 10.dp.toPx() }
        runCatching {
            val sChar = firstSpan.startChar.coerceIn(0, annotated.length - 1)
            val eChar = (lastSpan.endChar - 1).coerceIn(sChar, annotated.length - 1)
            val startBox = layout.getBoundingBox(sChar)
            val endBox = layout.getBoundingBox(eChar)
            val startIsRtl = layout.getBidiRunDirection(sChar) == ResolvedTextDirection.Rtl
            val endIsRtl = layout.getBidiRunDirection(eChar) == ResolvedTextDirection.Rtl
            val startEdgeX = if (startIsRtl) {
                startBox.right + stemEdgeOffsetPx
            } else {
                startBox.left - stemEdgeOffsetPx
            }
            val endEdgeX = if (endIsRtl) {
                endBox.left - stemEdgeOffsetPx
            } else {
                endBox.right + stemEdgeOffsetPx
            }
            SelectionHandlesInfo(
                showStart = showStartHandle,
                startX = startEdgeX,
                startTop = startBox.top,
                startBottom = startBox.bottom,
                startGripCenter = Offset(startEdgeX, startBox.top - handleVertOffsetPx),
                showEnd = showEndHandle,
                endX = endEdgeX,
                endTop = endBox.top,
                endBottom = endBox.bottom,
                endGripCenter = Offset(endEdgeX, endBox.bottom + handleVertOffsetPx)
            )
        }.getOrNull()
    }

    DisposableEffect(paragraphIndex, selectionRegistry) {
        onDispose {
            selectionRegistry?.removeEntry(paragraphIndex)
        }
    }

    LaunchedEffect(
        selectionRegistry,
        layoutResult,
        layoutCoordinates,
        selectionHandles,
        selectedRange
    ) {
        val reg = selectionRegistry ?: return@LaunchedEffect
        val coords = layoutCoordinates
        val layout = layoutResult
        if (coords != null && coords.isAttached && layout != null) {
            reg.updateEntry(paragraphIndex, coords, layout, spans)
            val handles = selectionHandles
            if (handles != null) {
                if (handles.showStart) {
                    reg.startHandleWindowOffset = coords.localToWindow(handles.startGripCenter)
                }
                if (handles.showEnd) {
                    reg.endHandleWindowOffset = coords.localToWindow(handles.endGripCenter)
                }
            }
        }
    }

    val startHandleScale by animateFloatAsState(
        targetValue = if (activeDragHandle == SelectionDragHandle.START) 1.28f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMedium, dampingRatio = 0.72f),
        label = "start_handle_scale"
    )
    val endHandleScale by animateFloatAsState(
        targetValue = if (activeDragHandle == SelectionDragHandle.END) 1.28f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMedium, dampingRatio = 0.72f),
        label = "end_handle_scale"
    )

    val baseFontSizePx = with(density) {
        if (textStyle.fontSize.isSpecified) textStyle.fontSize.toPx() else 18.sp.toPx()
    }
    val activeFontSizePx = baseFontSizePx * activeWordScale
    val hasActiveWord = activeSpan != null && colors.highlightStyle != ReaderHighlightStyle.ACCENT_INK
    val targetRect: Rect? = remember(layoutResult, annotated, activeSpan, activeFontSizePx) {
        val layout = layoutResult ?: return@remember null
        val span = activeSpan ?: return@remember null
        if (layout.layoutInput.text !== annotated) return@remember null
        computeTightWordRect(
            layout = layout,
            startChar = span.startChar,
            endChar = span.endChar,
            fontSizePx = activeFontSizePx
        )
    }

    val rectAnim = remember(words) { Animatable(Rect.Zero, Rect.VectorConverter) }
    val pillAlpha = remember(words) { Animatable(0f) }
    var hasInitializedPill by remember(words) { mutableStateOf(false) }
    var lastHighlightStyle by remember(words) { mutableStateOf(colors.highlightStyle) }

    LaunchedEffect(hasActiveWord, targetRect, colors.highlightStyle) {
        if (!hasActiveWord) {
            if (pillAlpha.value > 0f) {
                pillAlpha.animateTo(0f, tween(durationMillis = 70, easing = FastOutSlowInEasing))
            }
            hasInitializedPill = false
            rectAnim.snapTo(Rect.Zero)
            lastHighlightStyle = colors.highlightStyle
            return@LaunchedEffect
        }
        val target = targetRect ?: return@LaunchedEffect
        val styleChanged = lastHighlightStyle != colors.highlightStyle
        lastHighlightStyle = colors.highlightStyle
        val entryAlpha = activePillEntryAlpha(colors.highlightStyle)

        when (
            decidePillTransition(
                hasPlacedPill = hasInitializedPill && !styleChanged,
                currentAlpha = pillAlpha.value,
                currentRect = rectAnim.value,
                targetRect = target
            )
        ) {
            PillTransitionKind.FIRST_PLACEMENT -> {
                rectAnim.snapTo(target)
                hasInitializedPill = true
                pillAlpha.snapTo(entryAlpha)
                pillAlpha.animateTo(1f, tween(durationMillis = 65, easing = FastOutSlowInEasing))
            }
            PillTransitionKind.LINE_WRAP -> {
                rectAnim.snapTo(target)
                hasInitializedPill = true
                pillAlpha.snapTo(entryAlpha)
                pillAlpha.animateTo(1f, tween(durationMillis = 65, easing = FastOutSlowInEasing))
            }
            PillTransitionKind.SAME_LINE_GLIDE -> {
                val distancePx = abs(target.center.x - rectAnim.value.center.x)
                val distanceDp = with(density) { distancePx.toDp().value }
                val glideDurationMs = (68 + (distanceDp * 0.22f).toInt()).coerceIn(68, 105)
                coroutineScope {
                    if (pillAlpha.value < 0.99f) {
                        launch {
                            pillAlpha.animateTo(1f, tween(durationMillis = 60, easing = FastOutSlowInEasing))
                        }
                    }
                    launch {
                        rectAnim.animateTo(
                            targetValue = target,
                            animationSpec = tween(
                                durationMillis = glideDurationMs,
                                easing = ActiveWordGlideEasing
                            )
                        )
                    }
                }
            }
        }
    }
    val activeWavePath = remember { Path() }
    val solidPillPath = remember { Path() }
    val solidLayerPaint = remember { Paint() }

    Text(
        text = annotated,
        style = textStyle.copy(textDirection = TextDirection.Content),
        onTextLayout = { layout ->
            layoutResult = layout
            val coords = layoutCoordinates
            if (coords != null && coords.isAttached) {
                selectionRegistry?.updateEntry(paragraphIndex, coords, layout, spans)
            }
        },
        modifier = modifier
            .testTag("reader_paragraph_$paragraphIndex")
            .onGloballyPositioned { coords ->
                layoutCoordinates = coords
                val layout = layoutResult
                if (coords.isAttached && layout != null) {
                    selectionRegistry?.updateEntry(paragraphIndex, coords, layout, spans)
                    selectionHandles?.let { handles ->
                        if (handles.showStart) {
                            selectionRegistry?.startHandleWindowOffset = coords.localToWindow(handles.startGripCenter)
                        }
                        if (handles.showEnd) {
                            selectionRegistry?.endHandleWindowOffset = coords.localToWindow(handles.endGripCenter)
                        }
                    }
                }
            }
            .drawWithContent {
                // 1. Saved Highlights (Vault passages)
                if (savedRects.isNotEmpty()) {
                    val padH = 3.dp.toPx()
                    val padV = 1.dp.toPx()
                    val corner = 6.dp.toPx()
                    savedRects.forEach { rect ->
                        val left = (rect.left - padH).coerceAtLeast(-padH)
                        val top = rect.top - padV
                        val width = (rect.right - rect.left) + padH * 2f
                        val height = (rect.bottom - rect.top) + padV * 2f
                        if (width > 0f && height > 0f) {
                            drawRoundRect(
                                color = colors.savedHighlightFillColor,
                                topLeft = Offset(left, top),
                                size = Size(width, height),
                                cornerRadius = CornerRadius(corner, corner)
                            )
                            drawLine(
                                color = colors.activePillAccent.copy(alpha = 0.40f),
                                start = Offset(left + 2.dp.toPx(), top + height - 1.dp.toPx()),
                                end = Offset(left + width - 2.dp.toPx(), top + height - 1.dp.toPx()),
                                strokeWidth = 1.2.dp.toPx()
                            )
                        }
                    }
                }

                // 2. Active Text Selection Range + Tactile Teardrop Handles
                if (selectionRects.isNotEmpty()) {
                    val padH = 4.dp.toPx()
                    val padV = 2.dp.toPx()
                    val corner = 8.dp.toPx()
                    selectionRects.forEach { rect ->
                        val left = (rect.left - padH).coerceAtLeast(-padH)
                        val top = rect.top - padV
                        val width = (rect.right - rect.left) + padH * 2f
                        val height = (rect.bottom - rect.top) + padV * 2f
                        if (width > 0f && height > 0f) {
                            drawRoundRect(
                                color = colors.selectionFillColor,
                                topLeft = Offset(left, top),
                                size = Size(width, height),
                                cornerRadius = CornerRadius(corner, corner)
                            )
                            drawRoundRect(
                                color = colors.selectionBorderColor.copy(alpha = 0.45f),
                                topLeft = Offset(left, top),
                                size = Size(width, height),
                                cornerRadius = CornerRadius(corner, corner),
                                style = Stroke(width = 1.dp.toPx())
                            )
                        }
                    }

                    selectionHandles?.let { handles ->
                        val stemWidth = 2.6.dp.toPx()
                        val ringColor = if (colors.isDark) Color(0xEEFFFFFF) else Color(0xF0FFFFFF)
                        if (handles.showStart) {
                            val center = handles.startGripCenter
                            val bulbRadius = 7.dp.toPx() * startHandleScale
                            // Stem anchored cleanly at top-leading edge
                            drawLine(
                                color = colors.selectionBorderColor,
                                start = Offset(handles.startX, handles.startTop - 3.dp.toPx()),
                                end = Offset(handles.startX, handles.startBottom + 2.dp.toPx()),
                                strokeWidth = stemWidth
                            )
                            if (activeDragHandle == SelectionDragHandle.START) {
                                drawCircle(
                                    color = colors.selectionBorderColor.copy(alpha = 0.28f),
                                    radius = bulbRadius * 1.75f,
                                    center = center
                                )
                            }
                            // Teardrop pointer connecting bulb to stem
                            val dropPath = Path().apply {
                                moveTo(handles.startX, handles.startTop - 1.5.dp.toPx())
                                lineTo(center.x - bulbRadius * 0.72f, center.y + bulbRadius * 0.35f)
                                lineTo(center.x + bulbRadius * 0.72f, center.y + bulbRadius * 0.35f)
                                close()
                            }
                            drawPath(dropPath, color = colors.selectionBorderColor)
                            drawCircle(
                                color = colors.selectionBorderColor,
                                radius = bulbRadius,
                                center = center
                            )
                            drawCircle(
                                color = ringColor,
                                radius = bulbRadius,
                                center = center,
                                style = Stroke(width = 1.6.dp.toPx())
                            )
                            drawCircle(
                                color = ringColor.copy(alpha = 0.88f),
                                radius = 2.2.dp.toPx() * startHandleScale,
                                center = center
                            )
                        }
                        if (handles.showEnd) {
                            val center = handles.endGripCenter
                            val bulbRadius = 7.dp.toPx() * endHandleScale
                            // Stem anchored cleanly at bottom-trailing edge
                            drawLine(
                                color = colors.selectionBorderColor,
                                start = Offset(handles.endX, handles.endTop - 2.dp.toPx()),
                                end = Offset(handles.endX, handles.endBottom + 3.dp.toPx()),
                                strokeWidth = stemWidth
                            )
                            if (activeDragHandle == SelectionDragHandle.END) {
                                drawCircle(
                                    color = colors.selectionBorderColor.copy(alpha = 0.28f),
                                    radius = bulbRadius * 1.75f,
                                    center = center
                                )
                            }
                            val dropPath = Path().apply {
                                moveTo(handles.endX, handles.endBottom + 1.5.dp.toPx())
                                lineTo(center.x - bulbRadius * 0.72f, center.y - bulbRadius * 0.35f)
                                lineTo(center.x + bulbRadius * 0.72f, center.y - bulbRadius * 0.35f)
                                close()
                            }
                            drawPath(dropPath, color = colors.selectionBorderColor)
                            drawCircle(
                                color = colors.selectionBorderColor,
                                radius = bulbRadius,
                                center = center
                            )
                            drawCircle(
                                color = ringColor,
                                radius = bulbRadius,
                                center = center,
                                style = Stroke(width = 1.6.dp.toPx())
                            )
                            drawCircle(
                                color = ringColor.copy(alpha = 0.88f),
                                radius = 2.2.dp.toPx() * endHandleScale,
                                center = center
                            )
                        }
                    }
                }

                // 3. Active Audio / Playback Word Highlight (customizable style)
                val currentLayout = layoutResult
                val liveTarget = if (
                    hasActiveWord &&
                    currentLayout != null &&
                    currentLayout.layoutInput.text === annotated &&
                    activeSpan != null
                ) {
                    computeTightWordRect(
                        layout = currentLayout,
                        startChar = activeSpan.startChar,
                        endChar = activeSpan.endChar,
                        fontSizePx = activeFontSizePx
                    )
                } else {
                    null
                }
                val transitionAtDraw = if (hasActiveWord && liveTarget != null) {
                    decidePillTransition(
                        hasPlacedPill = hasInitializedPill && lastHighlightStyle == colors.highlightStyle,
                        currentAlpha = pillAlpha.value,
                        currentRect = rectAnim.value,
                        targetRect = liveTarget
                    )
                } else {
                    null
                }
                val entryAlpha = activePillEntryAlpha(colors.highlightStyle)
                val drawRect: Rect?
                val drawAlpha: Float
                when {
                    !hasActiveWord -> {
                        drawRect = if (hasInitializedPill && pillAlpha.value > 0.01f) rectAnim.value else null
                        drawAlpha = pillAlpha.value
                    }
                    transitionAtDraw == PillTransitionKind.FIRST_PLACEMENT ||
                        transitionAtDraw == PillTransitionKind.LINE_WRAP -> {
                        drawRect = liveTarget
                        drawAlpha = entryAlpha
                    }
                    else -> {
                        drawRect = if (hasInitializedPill) rectAnim.value else liveTarget
                        drawAlpha = pillAlpha.value
                    }
                }
                val validDrawRect = drawRect != null &&
                    drawAlpha > 0.01f &&
                    drawRect.right > drawRect.left &&
                    drawRect.bottom > drawRect.top

                if (colors.highlightStyle == ReaderHighlightStyle.SOLID_CAPSULE && validDrawRect) {
                    val box = computeHighlightBox(
                        rect = drawRect!!,
                        style = ReaderHighlightStyle.SOLID_CAPSULE,
                        cornerRadiusDp = colors.highlightCornerRadiusDp
                    )
                    solidPillPath.reset()
                    solidPillPath.addRoundRect(
                        RoundRect(
                            left = box.left,
                            top = box.top,
                            right = box.left + box.width,
                            bottom = box.top + box.height,
                            radiusX = box.corner,
                            radiusY = box.corner
                        )
                    )
                    clipPath(solidPillPath, clipOp = ClipOp.Difference) {
                        this@drawWithContent.drawContent()
                    }
                    drawActiveWordHighlight(
                        rect = drawRect,
                        style = ReaderHighlightStyle.SOLID_CAPSULE,
                        cornerRadiusDp = colors.highlightCornerRadiusDp,
                        activePillColor = colors.activePillColor,
                        activePillAccent = colors.activePillAccent,
                        isDark = colors.isDark,
                        alpha = drawAlpha,
                        wavePath = activeWavePath
                    )
                    clipPath(solidPillPath, clipOp = ClipOp.Intersect) {
                        val layerBounds = Rect(
                            left = box.left - 2f,
                            top = box.top - 2f,
                            right = box.left + box.width + 2f,
                            bottom = box.top + box.height + 2f
                        )
                        drawIntoCanvas { canvas ->
                            canvas.saveLayer(layerBounds, solidLayerPaint)
                            this@drawWithContent.drawContent()
                            drawRect(
                                color = lerp(colors.proseColor, colors.activeWordColor, drawAlpha),
                                topLeft = Offset(layerBounds.left, layerBounds.top),
                                size = Size(layerBounds.width, layerBounds.height),
                                blendMode = BlendMode.SrcIn
                            )
                            canvas.restore()
                        }
                    }
                } else {
                    if (validDrawRect) {
                        drawActiveWordHighlight(
                            rect = drawRect!!,
                            style = colors.highlightStyle,
                            cornerRadiusDp = colors.highlightCornerRadiusDp,
                            activePillColor = colors.activePillColor,
                            activePillAccent = colors.activePillAccent,
                            isDark = colors.isDark,
                            alpha = drawAlpha,
                            wavePath = activeWavePath
                        )
                    }
                    this@drawWithContent.drawContent()
                }
            }
            .pointerInput(spans, selectionRegistry) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val touchSlop = viewConfiguration.touchSlop
                    val longPressTimeout = viewConfiguration.longPressTimeoutMillis

                    var isScrollMove = false
                    var releasedUpChange: PointerInputChange? = null
                    var lastDownPosition = down.position

                    val timedOut = withTimeoutOrNull(longPressTimeout) {
                        while (true) {
                            val event = awaitPointerEvent(pass = PointerEventPass.Main)
                            val change = event.changes.firstOrNull { it.id == down.id }
                                ?: event.changes.firstOrNull()
                            if (change == null) {
                                break
                            }
                            if (change.changedToUpIgnoreConsumed()) {
                                releasedUpChange = change
                                break
                            }
                            lastDownPosition = change.position
                            val distance = (change.position - down.position).getDistance()
                            if (distance > touchSlop) {
                                isScrollMove = true
                                break
                            }
                        }
                        true
                    }

                    if (isScrollMove) {
                        return@awaitEachGesture
                    }

                    if (timedOut != null && releasedUpChange != null) {
                        val upChange = releasedUpChange!!
                        val layout = latestLayoutResult ?: return@awaitEachGesture
                        val charOffset = layout.getOffsetForPosition(upChange.position)
                        val tapped = findSpanForOffset(spans, charOffset)
                        if (tapped != null) {
                            upChange.consume()
                            latestOnWordTap(tapped.word)
                        }
                        return@awaitEachGesture
                    }

                    if (timedOut == null) {
                        // Long press fired while finger is still stationary
                        val layout = latestLayoutResult ?: return@awaitEachGesture
                        val anchorSpan = findSpanForOffset(
                            spans,
                            layout.getOffsetForPosition(lastDownPosition)
                        ) ?: return@awaitEachGesture

                        down.consume()
                        latestOnWordLongPress(anchorSpan.word)
                        var lastWordIdx = anchorSpan.word.wordIndex

                        while (true) {
                            val event = awaitPointerEvent(pass = PointerEventPass.Main)
                            val activeChange = event.changes.firstOrNull { it.id == down.id }
                                ?: event.changes.firstOrNull()
                                ?: break
                            if (activeChange.changedToUpIgnoreConsumed()) {
                                activeChange.consume()
                                break
                            }
                            if (activeChange.positionChange() != Offset.Zero) {
                                activeChange.consume()
                                val coords = latestCoordinates
                                val crossParagraphWord = if (selectionRegistry != null && coords != null && coords.isAttached) {
                                    selectionRegistry.findWordAtWindowOffset(
                                        coords.localToWindow(activeChange.position)
                                    )
                                } else {
                                    findSpanForOffset(
                                        spans,
                                        layout.getOffsetForPosition(activeChange.position)
                                    )?.word
                                }
                                if (crossParagraphWord != null && crossParagraphWord.wordIndex != lastWordIdx) {
                                    lastWordIdx = crossParagraphWord.wordIndex
                                    latestOnWordSelectionDrag(anchorSpan.word, crossParagraphWord)
                                }
                            }
                        }
                    }
                }
            }
    )
}

private data class SelectionHandlesInfo(
    val showStart: Boolean,
    val startX: Float,
    val startTop: Float,
    val startBottom: Float,
    val startGripCenter: Offset,
    val showEnd: Boolean,
    val endX: Float,
    val endTop: Float,
    val endBottom: Float,
    val endGripCenter: Offset
)

private fun computeLineSegmentedRects(
    layout: TextLayoutResult,
    startChar: Int,
    endChar: Int,
    textLength: Int
): List<Rect> {
    if (textLength <= 0 || startChar >= endChar) return emptyList()
    val safeStart = startChar.coerceIn(0, textLength - 1)
    val safeEndExclusive = endChar.coerceIn(safeStart + 1, textLength)
    return runCatching {
        val firstLine = layout.getLineForOffset(safeStart)
        val lastLine = layout.getLineForOffset(safeEndExclusive - 1)
        val rects = ArrayList<Rect>(lastLine - firstLine + 1)
        for (line in firstLine..lastLine) {
            val lineStart = maxOf(safeStart, layout.getLineStart(line))
            val lineEndExclusive = minOf(safeEndExclusive, layout.getLineEnd(line, visibleEnd = true))
            if (lineEndExclusive > lineStart) {
                val firstBox = layout.getBoundingBox(lineStart)
                val lastBox = layout.getBoundingBox((lineEndExclusive - 1).coerceAtLeast(lineStart))
                rects.add(
                    Rect(
                        left = minOf(firstBox.left, lastBox.left),
                        top = minOf(firstBox.top, lastBox.top),
                        right = maxOf(firstBox.right, lastBox.right),
                        bottom = maxOf(firstBox.bottom, lastBox.bottom)
                    )
                )
            }
        }
        rects
    }.getOrDefault(emptyList())
}

internal fun isSameLineRect(
    prevTop: Float,
    prevBottom: Float,
    nextTop: Float,
    nextBottom: Float
): Boolean {
    val prevCenterY = (prevTop + prevBottom) * 0.5f
    val nextCenterY = (nextTop + nextBottom) * 0.5f
    val lineHeightRef = maxOf(prevBottom - prevTop, nextBottom - nextTop).coerceAtLeast(12f)
    return abs(nextCenterY - prevCenterY) <= lineHeightRef * 0.65f
}

internal fun computeTightVerticalBounds(
    lineTop: Float,
    lineBottom: Float,
    baseline: Float,
    fontSizePx: Float
): Pair<Float, Float> {
    if (lineBottom <= lineTop) return lineTop to lineBottom
    val effectiveFontSize = if (fontSizePx > 0f) fontSizePx else (lineBottom - lineTop) * 0.72f
    val clampedBaseline = baseline.coerceIn(lineTop, lineBottom)
    val tightTop = (clampedBaseline - effectiveFontSize * 0.86f).coerceIn(lineTop, clampedBaseline)
    val tightBottom = (clampedBaseline + effectiveFontSize * 0.28f).coerceIn(clampedBaseline, lineBottom)
    return if (tightBottom > tightTop) tightTop to tightBottom else lineTop to lineBottom
}

internal fun computeTightWordRect(
    layout: TextLayoutResult,
    startChar: Int,
    endChar: Int,
    fontSizePx: Float
): Rect? {
    val textLength = layout.layoutInput.text.length
    if (textLength <= 0 || startChar < 0 || startChar >= endChar || endChar > textLength) return null
    return runCatching {
        val line = layout.getLineForOffset(startChar)
        val lineEndExclusive = layout.getLineEnd(line, visibleEnd = true)
        val clampedEndExclusive = minOf(endChar, lineEndExclusive).coerceAtLeast(startChar + 1)

        var minLeft = Float.POSITIVE_INFINITY
        var maxRight = Float.NEGATIVE_INFINITY
        for (c in startChar until clampedEndExclusive) {
            val box = layout.getBoundingBox(c)
            if (box.right > box.left) {
                if (box.left < minLeft) minLeft = box.left
                if (box.right > maxRight) maxRight = box.right
            }
        }
        if (!minLeft.isFinite() || !maxRight.isFinite() || maxRight <= minLeft) {
            val fallback = layout.getBoundingBox(startChar)
            if (fallback.right <= fallback.left) return@runCatching null
            minLeft = fallback.left
            maxRight = fallback.right
        }

        val (tightTop, tightBottom) = computeTightVerticalBounds(
            lineTop = layout.getLineTop(line),
            lineBottom = layout.getLineBottom(line),
            baseline = layout.getLineBaseline(line),
            fontSizePx = fontSizePx
        )
        Rect(
            left = minLeft,
            top = tightTop,
            right = maxRight,
            bottom = tightBottom
        )
    }.getOrNull()
}

private data class HighlightBoxMetrics(
    val left: Float,
    val top: Float,
    val width: Float,
    val height: Float,
    val corner: Float
)

private fun DrawScope.computeHighlightBox(
    rect: Rect,
    style: ReaderHighlightStyle,
    cornerRadiusDp: Float
): HighlightBoxMetrics {
    val padH = when (style) {
        ReaderHighlightStyle.HALO_GLOW -> 4.5.dp.toPx()
        ReaderHighlightStyle.GLOW_UNDERLINE,
        ReaderHighlightStyle.WAVE_UNDERLINE -> 0.5.dp.toPx()
        ReaderHighlightStyle.SOLID_CAPSULE -> 2.5.dp.toPx()
        else -> 2.dp.toPx()
    }
    val padV = when (style) {
        ReaderHighlightStyle.HALO_GLOW -> 2.dp.toPx()
        ReaderHighlightStyle.OUTLINE_FRAME -> 1.5.dp.toPx()
        ReaderHighlightStyle.GLASS_PILL -> 1.dp.toPx()
        ReaderHighlightStyle.SOLID_CAPSULE,
        ReaderHighlightStyle.SOFT_MARKER -> 1.dp.toPx()
        ReaderHighlightStyle.GLOW_UNDERLINE,
        ReaderHighlightStyle.WAVE_UNDERLINE,
        ReaderHighlightStyle.ACCENT_INK -> 0f
    }
    val left = rect.left - padH
    val top = rect.top - padV
    val width = (rect.right - rect.left) + padH * 2f
    val height = (rect.bottom - rect.top) + padV * 2f
    val maxCorner = (minOf(width, height) / 2f).coerceAtLeast(0f)
    val corner = cornerRadiusDp.coerceIn(0f, 16f).dp.toPx().coerceAtMost(maxCorner)
    return HighlightBoxMetrics(
        left = left,
        top = top,
        width = width,
        height = height,
        corner = corner
    )
}

internal fun DrawScope.drawActiveWordHighlight(
    rect: Rect,
    style: ReaderHighlightStyle,
    cornerRadiusDp: Float = 6f,
    activePillColor: Color,
    activePillAccent: Color,
    isDark: Boolean,
    alpha: Float,
    wavePath: Path
) {
    if (alpha <= 0.01f || rect.right <= rect.left || rect.bottom <= rect.top) return
    val box = computeHighlightBox(rect, style, cornerRadiusDp)
    val left = box.left
    val top = box.top
    val width = box.width
    val height = box.height
    val corner = box.corner

    when (style) {
        ReaderHighlightStyle.GLASS_PILL -> {
            drawRoundRect(
                color = activePillColor.copy(alpha = activePillColor.alpha * alpha),
                topLeft = Offset(left, top),
                size = Size(width, height),
                cornerRadius = CornerRadius(corner, corner)
            )
            val strokeWidth = 1.dp.toPx()
            val halfStroke = strokeWidth / 2f
            val insetCorner = (corner - halfStroke).coerceAtLeast(0f)
            drawRoundRect(
                color = activePillAccent.copy(alpha = 0.52f * alpha),
                topLeft = Offset(left + halfStroke, top + halfStroke),
                size = Size(
                    (width - strokeWidth).coerceAtLeast(1f),
                    (height - strokeWidth).coerceAtLeast(1f)
                ),
                cornerRadius = CornerRadius(insetCorner, insetCorner),
                style = Stroke(width = strokeWidth)
            )
        }

        ReaderHighlightStyle.SOFT_MARKER -> {
            drawRoundRect(
                color = activePillColor.copy(alpha = activePillColor.alpha * alpha),
                topLeft = Offset(left, top),
                size = Size(width, height),
                cornerRadius = CornerRadius(corner, corner)
            )
        }

        ReaderHighlightStyle.SOLID_CAPSULE -> {
            drawRoundRect(
                color = activePillColor.copy(alpha = activePillColor.alpha * alpha),
                topLeft = Offset(left, top),
                size = Size(width, height),
                cornerRadius = CornerRadius(corner, corner)
            )
            val strokeWidth = 0.9.dp.toPx()
            val halfStroke = strokeWidth / 2f
            val insetCorner = (corner - halfStroke).coerceAtLeast(0f)
            drawRoundRect(
                color = Color.White.copy(alpha = 0.25f * alpha),
                topLeft = Offset(left + halfStroke, top + halfStroke),
                size = Size(
                    (width - strokeWidth).coerceAtLeast(1f),
                    (height - strokeWidth).coerceAtLeast(1f)
                ),
                cornerRadius = CornerRadius(insetCorner, insetCorner),
                style = Stroke(width = strokeWidth)
            )
        }

        ReaderHighlightStyle.OUTLINE_FRAME -> {
            val strokeWidth = 1.35.dp.toPx()
            val halfStroke = strokeWidth / 2f
            val insetCorner = (corner - halfStroke).coerceAtLeast(0f)
            drawRoundRect(
                color = activePillAccent.copy(alpha = 0.92f * alpha),
                topLeft = Offset(left + halfStroke, top + halfStroke),
                size = Size(
                    (width - strokeWidth).coerceAtLeast(1f),
                    (height - strokeWidth).coerceAtLeast(1f)
                ),
                cornerRadius = CornerRadius(insetCorner, insetCorner),
                style = Stroke(width = strokeWidth)
            )
        }

        ReaderHighlightStyle.GLOW_UNDERLINE -> {
            val lineHeight = 2.4.dp.toPx()
            val lineTop = rect.bottom + 0.5.dp.toPx()
            drawRoundRect(
                color = activePillAccent.copy(alpha = 0.22f * alpha),
                topLeft = Offset(left, lineTop - 1.5.dp.toPx()),
                size = Size(width, lineHeight + 3.dp.toPx()),
                cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
            )
            drawRoundRect(
                color = activePillAccent.copy(alpha = 0.95f * alpha),
                topLeft = Offset(left + 0.5.dp.toPx(), lineTop),
                size = Size((width - 1.dp.toPx()).coerceAtLeast(4f), lineHeight),
                cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
            )
        }

        ReaderHighlightStyle.WAVE_UNDERLINE -> {
            val startX = left + 0.5.dp.toPx()
            val endX = (left + width - 0.5.dp.toPx()).coerceAtLeast(startX + 4f)
            val waveCenterY = rect.bottom + 1.5.dp.toPx()
            val amplitude = 1.6.dp.toPx()
            val periodPx = 7.5.dp.toPx()
            val steps = ((endX - startX) / 2.dp.toPx()).toInt().coerceIn(8, 64)
            wavePath.reset()
            for (i in 0..steps) {
                val t = i.toFloat() / steps.toFloat()
                val x = startX + (endX - startX) * t
                val y = waveCenterY + sin(((x - startX) / periodPx) * (2f * PI.toFloat())) * amplitude
                if (i == 0) wavePath.moveTo(x, y) else wavePath.lineTo(x, y)
            }
            drawPath(
                path = wavePath,
                color = activePillAccent.copy(alpha = 0.24f * alpha),
                style = Stroke(width = 4.2.dp.toPx(), cap = StrokeCap.Round)
            )
            drawPath(
                path = wavePath,
                color = activePillAccent.copy(alpha = 0.96f * alpha),
                style = Stroke(width = 1.9.dp.toPx(), cap = StrokeCap.Round)
            )
        }

        ReaderHighlightStyle.HALO_GLOW -> {
            val center = Offset(left + width / 2f, top + height / 2f)
            val radius = (maxOf(width, height) * 0.78f).coerceAtLeast(1f)
            drawRoundRect(
                brush = Brush.radialGradient(
                    colors = listOf(
                        activePillAccent.copy(alpha = (if (isDark) 0.44f else 0.34f) * alpha),
                        activePillColor.copy(alpha = 0.18f * alpha),
                        Color.Transparent
                    ),
                    center = center,
                    radius = radius
                ),
                topLeft = Offset(left, top),
                size = Size(width, height),
                cornerRadius = CornerRadius(corner, corner)
            )
        }

        ReaderHighlightStyle.ACCENT_INK -> Unit
    }
}

private val ActiveWordGlideEasing = CubicBezierEasing(0.18f, 0.92f, 0.28f, 1.0f)

internal fun activePillEntryAlpha(style: ReaderHighlightStyle): Float = when (style) {
    ReaderHighlightStyle.SOLID_CAPSULE -> 0.82f
    else -> 0.36f
}

internal enum class PillTransitionKind {
    FIRST_PLACEMENT,
    LINE_WRAP,
    SAME_LINE_GLIDE
}

internal fun decidePillTransition(
    hasPlacedPill: Boolean,
    currentAlpha: Float,
    currentRect: Rect,
    targetRect: Rect
): PillTransitionKind {
    if (!hasPlacedPill || currentAlpha <= 0.02f || currentRect == Rect.Zero) {
        return PillTransitionKind.FIRST_PLACEMENT
    }
    return if (
        !isSameLineRect(
            prevTop = currentRect.top,
            prevBottom = currentRect.bottom,
            nextTop = targetRect.top,
            nextBottom = targetRect.bottom
        )
    ) {
        PillTransitionKind.LINE_WRAP
    } else {
        PillTransitionKind.SAME_LINE_GLIDE
    }
}

private fun findSpanForOffset(spans: List<WordCharSpan>, charOffset: Int): WordCharSpan? {
    if (spans.isEmpty()) return null
    spans.firstOrNull { charOffset in it.startChar..it.endChar }?.let { return it }
    return spans.minByOrNull { span ->
        when {
            charOffset < span.startChar -> span.startChar - charOffset
            charOffset > span.endChar -> charOffset - span.endChar
            else -> 0
        }
    }
}
