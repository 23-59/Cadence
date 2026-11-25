package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.data.preferences.ReaderFontStyle
import com.example.network.TranscriptionStage
import com.example.ui.components.AppearanceSheet
import com.example.ui.components.BookCoverArt
import com.example.ui.components.BookmarksSheet
import com.example.ui.components.FloatingWordPopoverCard
import com.example.ui.components.FrostedGlassDefaults
import com.example.ui.components.FrostedGlassSurface
import com.example.ui.components.GeminiCompanionSheet
import com.example.ui.components.LiquidGradientButtonBox
import com.example.ui.components.LiquidMeshBackdrop
import com.example.ui.components.LocalHazeState
import com.example.ui.components.ParagraphSelectionRegistry
import com.example.ui.components.PlaybackSpeedSheet
import com.example.ui.components.ReactiveWaveformVisualizer
import com.example.ui.components.SavePassageSheet
import com.example.ui.components.SelectionDragHandle
import com.example.ui.components.SleepTimerSheet
import com.example.ui.components.SyncedParagraphText
import com.example.ui.components.formatDurationMs
import com.example.ui.components.formatLocalizedNumber
import com.example.ui.components.formatPlaybackSpeed
import com.example.ui.components.formatSecondsCountdown
import com.example.ui.components.formatWordCount
import com.example.ui.theme.FrauncesFontFamily
import com.example.ui.theme.JakartaFontFamily
import com.example.ui.theme.LiterataFontFamily
import com.example.ui.theme.LocalActiveLocale
import com.example.ui.theme.LocalAppThemeSpec
import com.example.ui.theme.LocalIsPersianLocale
import com.example.ui.theme.ReaderVisualColors
import com.example.ui.theme.VazirmatnFontFamily
import com.example.ui.theme.containsPersianOrArabic
import com.example.ui.theme.parseHexColor
import com.example.ui.theme.readerVisualColorsFor
import com.example.viewmodel.AttachAudioState
import com.example.viewmodel.ReaderUiState
import com.example.viewmodel.ReaderViewModel
import com.example.viewmodel.SleepTimerState
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.abs

@Composable
fun ReaderScreen(
    uiState: ReaderUiState,
    viewModel: ReaderViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val prefs = uiState.preferences
    val themeSpec = LocalAppThemeSpec.current
    val readerColors = readerVisualColorsFor(
        mode = prefs.themeMode,
        themeSpec = themeSpec,
        highlightTheme = prefs.highlightTheme,
        highlightStyle = prefs.highlightStyle,
        customHighlightColorHex = prefs.customHighlightColorHex,
        customHighlightTextColorHex = prefs.customHighlightTextColorHex
    )
    val book = uiState.book
    val playback = uiState.playback

    val listState = rememberLazyListState()
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val clipboardManager = LocalClipboardManager.current
    val context = LocalContext.current

    val copiedMessage = stringResource(R.string.popover_copied)
    val highlightedMessage = stringResource(R.string.popover_highlighted)

    BackHandler(enabled = uiState.wordPopover != null) {
        viewModel.dismissWordPopover()
    }

    // Full-bleed auto-hiding frosted chrome state
    var chromeVisible by remember { mutableStateOf(true) }
    var previousFirstVisibleItem by remember { mutableIntStateOf(0) }
    var previousScrollOffset by remember { mutableIntStateOf(0) }

    var showSpeedSheet by remember { mutableStateOf(false) }
    var showAppearanceSheet by remember { mutableStateOf(false) }
    var showSleepSheet by remember { mutableStateOf(false) }
    var showBookmarksSheet by remember { mutableStateOf(false) }
    var showAiCompanionSheet by remember { mutableStateOf(false) }
    var pendingPassagePair by remember { mutableStateOf<Pair<Int, String>?>(null) }

    var autoScrollPausedByUser by remember { mutableStateOf(false) }

    val audioAttachPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri -> uri?.let(viewModel::attachAudioFileToBook) }

    var hasRestoredInitialScroll by remember(book?.id) { mutableStateOf(false) }
    var userHasScrolledAfterRestore by remember(book?.id) { mutableStateOf(false) }

    LaunchedEffect(uiState.snackbarMessage) {
        uiState.snackbarMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.consumeSnackbar()
        }
    }

    // Restore exact saved reading position (or explicit bookmark jump) once paragraphs & position are ready
    LaunchedEffect(book?.id, uiState.isPositionReady, uiState.paragraphs.isNotEmpty()) {
        if (!hasRestoredInitialScroll && uiState.isPositionReady && book != null && uiState.paragraphs.isNotEmpty()) {
            val resumeWord = playback.activeWordIndex
            if (resumeWord > 0) {
                val pIdx = uiState.paragraphs.indexOfFirst {
                    resumeWord in it.startWordIndex..it.endWordIndex
                }
                if (pIdx >= 0) {
                    listState.scrollToItem(index = pIdx + 1, scrollOffset = -48)
                }
            }
            previousFirstVisibleItem = listState.firstVisibleItemIndex
            previousScrollOffset = listState.firstVisibleItemScrollOffset
            hasRestoredInitialScroll = true
        }
    }

    // Track foreground visibility and flush reading position when app stops or screen is disposed
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, book?.id) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> viewModel.setReaderForeground(true)
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> {
                    viewModel.setReaderForeground(false)
                    viewModel.flushReadingPosition()
                }
                else -> Unit
            }
        }
        if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
            viewModel.setReaderForeground(true)
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            viewModel.setReaderForeground(false)
            viewModel.flushReadingPosition()
        }
    }

    // Track manual scroll interruption, smooth auto-hide chrome, and text-only word position persistence
    val scrollPosition by remember {
        derivedStateOf { listState.firstVisibleItemIndex to listState.firstVisibleItemScrollOffset }
    }

    LaunchedEffect(scrollPosition, listState.isScrollInProgress, hasRestoredInitialScroll) {
        if (listState.isScrollInProgress) {
            if (hasRestoredInitialScroll) {
                userHasScrolledAfterRestore = true
            }
            if (playback.isPlaying && playback.hasAudio) {
                autoScrollPausedByUser = true
            }
            val (currIdx, currOff) = scrollPosition
            val scrollingDown = currIdx > previousFirstVisibleItem ||
                (currIdx == previousFirstVisibleItem && currOff > previousScrollOffset + 18)
            val scrollingUp = currIdx < previousFirstVisibleItem ||
                (currIdx == previousFirstVisibleItem && currOff < previousScrollOffset - 18)

            if (scrollingDown && currIdx >= 1 && uiState.wordPopover == null) {
                chromeVisible = false
            } else if (scrollingUp || currIdx == 0) {
                chromeVisible = true
            }
            previousFirstVisibleItem = currIdx
            previousScrollOffset = currOff
        }

        if (hasRestoredInitialScroll &&
            userHasScrolledAfterRestore &&
            !playback.hasAudio &&
            uiState.paragraphs.isNotEmpty()
        ) {
            val (currIdx, currOff) = scrollPosition
            val estimatedWordIdx = if (currIdx == 0 && currOff < 40) {
                0
            } else {
                val layoutInfo = listState.layoutInfo
                val focalThreshold = layoutInfo.viewportStartOffset + 110
                val focalItem = layoutInfo.visibleItemsInfo.firstOrNull { item ->
                    item.index >= 1 && (item.offset + item.size) > focalThreshold
                } ?: layoutInfo.visibleItemsInfo.lastOrNull { it.index >= 1 }

                if (focalItem != null) {
                    val paragraph = uiState.paragraphs.getOrNull(focalItem.index - 1)
                    if (paragraph != null) {
                        val scrolledIntoPara = (focalThreshold - focalItem.offset).coerceAtLeast(0)
                        val fraction = (scrolledIntoPara.toFloat() / focalItem.size.coerceAtLeast(1).toFloat())
                            .coerceIn(0f, 0.95f)
                        paragraph.startWordIndex + ((paragraph.words.size - 1) * fraction).toInt()
                    } else 0
                } else 0
            }
            viewModel.updateVisibleReadingWord(estimatedWordIdx)
        }
    }

    val activeParagraphIdx = remember(uiState.paragraphs, playback.activeWordIndex) {
        uiState.paragraphs.indexOfFirst {
            playback.activeWordIndex in it.startWordIndex..it.endWordIndex
        }
    }

    LaunchedEffect(activeParagraphIdx, playback.isPlaying, prefs.autoScrollEnabled, autoScrollPausedByUser) {
        if (playback.hasAudio &&
            playback.isPlaying &&
            prefs.autoScrollEnabled &&
            !autoScrollPausedByUser &&
            activeParagraphIdx >= 0
        ) {
            val itemIndex = activeParagraphIdx + 1
            val visibleItems = listState.layoutInfo.visibleItemsInfo
            val targetVisible = visibleItems.firstOrNull { it.index == itemIndex }
            val viewportHeight = listState.layoutInfo.viewportEndOffset - listState.layoutInfo.viewportStartOffset
            val needsScroll = targetVisible == null ||
                targetVisible.offset < (viewportHeight * 0.16f) ||
                targetVisible.offset > (viewportHeight * 0.56f)
            if (needsScroll) {
                listState.animateScrollToItem(
                    index = itemIndex,
                    scrollOffset = -(viewportHeight * 0.24f).toInt()
                )
            }
        }
    }

    val isPersianLocale = LocalIsPersianLocale.current
    val isPersianProse = remember(isPersianLocale, book?.id, uiState.words.size) {
        isPersianLocale ||
            containsPersianOrArabic(book?.title.orEmpty()) ||
            uiState.words.take(24).any { containsPersianOrArabic(it.text) }
    }
    val proseFontFamily = if (isPersianProse) {
        VazirmatnFontFamily
    } else {
        when (prefs.fontStyle) {
            ReaderFontStyle.SERIF -> LiterataFontFamily
            ReaderFontStyle.SANS -> JakartaFontFamily
        }
    }
    val proseTextStyle = remember(prefs.fontSizeSp, prefs.lineHeightMultiplier, proseFontFamily, isPersianProse) {
        TextStyle(
            fontFamily = proseFontFamily,
            fontSize = prefs.fontSizeSp.sp,
            lineHeight = (prefs.fontSizeSp * prefs.lineHeightMultiplier).sp,
            letterSpacing = if (isPersianProse) 0.sp else 0.15.sp
        )
    }

    // Dynamic Cover-Synced Mesh Orbs blended with active user theme palette
    val coverPrimary = book?.let { parseHexColor(it.accentColorHex, themeSpec.meshOrb1) } ?: themeSpec.meshOrb1
    val coverSecondary = book?.let { parseHexColor(it.secondaryColorHex, themeSpec.meshOrb4) } ?: themeSpec.meshOrb4
    val progressFraction = if (playback.hasAudio && playback.durationMs > 0L) {
        (playback.currentPositionMs.toFloat() / playback.durationMs.toFloat()).coerceIn(0f, 1f)
    } else if (book != null && book.wordCount > 1) {
        (playback.activeWordIndex.toFloat() / (book.wordCount - 1).toFloat()).coerceIn(0f, 1f)
    } else if (uiState.paragraphs.isNotEmpty()) {
        (listState.firstVisibleItemIndex.toFloat() / uiState.paragraphs.size.coerceAtLeast(1)).coerceIn(0f, 1f)
    } else 0f

    val savedHighlightRanges = remember(uiState.bookmarks, uiState.words) {
        if (uiState.bookmarks.isEmpty() || uiState.words.isEmpty()) {
            emptyList()
        } else {
            uiState.bookmarks
                .filter { !it.isBookmarkOnly && it.excerptText.isNotBlank() }
                .mapNotNull { passage ->
                    val tokens = passage.excerptText.trim()
                        .split(Regex("\\s+"))
                        .filter { it.isNotEmpty() }
                    if (tokens.isEmpty()) return@mapNotNull null
                    val anchorIdx = passage.wordIndex.coerceIn(0, uiState.words.lastIndex)
                    val firstToken = tokens.first()
                    val matchedStart = if (uiState.words.getOrNull(anchorIdx)?.text == firstToken) {
                        anchorIdx
                    } else {
                        val searchLow = (anchorIdx - 30).coerceAtLeast(0)
                        val searchHigh = (anchorIdx + 10).coerceAtMost(uiState.words.lastIndex)
                        (searchLow..searchHigh).lastOrNull { idx ->
                            uiState.words[idx].text == firstToken
                        } ?: anchorIdx
                    }
                    matchedStart..(matchedStart + tokens.size - 1).coerceAtMost(uiState.words.lastIndex)
                }
        }
    }

    // Dual-layer Haze states for Reader:
    // 1. readerBackdropHazeState: cover-synced mesh orbs behind masthead pills
    // 2. readerOverlayHazeState: mesh orbs + scrolling book prose behind floating top bar, popover, and player deck
    val readerBackdropHazeState = remember { HazeState() }
    val readerOverlayHazeState = remember { HazeState() }

    val selectionRegistry = remember { ParagraphSelectionRegistry() }
    var activeDragHandle by remember { mutableStateOf<SelectionDragHandle?>(null) }
    var dragPivotWordIndex by remember { mutableIntStateOf(0) }
    var activeDragWindowOffset by remember { mutableStateOf<Offset?>(null) }
    var listContainerCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    val density = LocalDensity.current
    val currentPopover by rememberUpdatedState(uiState.wordPopover)

    LaunchedEffect(uiState.wordPopover == null) {
        if (uiState.wordPopover == null) {
            selectionRegistry.clearHandles()
            activeDragHandle = null
            activeDragWindowOffset = null
        }
    }

    LaunchedEffect(activeDragHandle) {
        if (activeDragHandle == null) return@LaunchedEffect
        val topEdgePx = with(density) { 125.dp.toPx() }
        val bottomReservePx = with(density) { 285.dp.toPx() }
        val maxStepPx = with(density) { 14.dp.toPx() }
        while (isActive && activeDragHandle != null) {
            val dragPos = activeDragWindowOffset
            val coords = listContainerCoords
            if (dragPos != null && coords != null && coords.isAttached) {
                val containerTopWindow = coords.localToWindow(Offset.Zero).y
                val containerBottomWindow = containerTopWindow + coords.size.height.toFloat()
                val topTrigger = containerTopWindow + topEdgePx
                val bottomTrigger = (containerBottomWindow - bottomReservePx)
                    .coerceAtLeast(topTrigger + 80f)
                val scrollDelta = when {
                    dragPos.y < topTrigger -> {
                        val ratio = ((topTrigger - dragPos.y) / topEdgePx).coerceIn(0.15f, 1f)
                        -maxStepPx * ratio
                    }
                    dragPos.y > bottomTrigger -> {
                        val ratio = ((dragPos.y - bottomTrigger) / bottomReservePx).coerceIn(0.15f, 1f)
                        maxStepPx * ratio
                    }
                    else -> 0f
                }
                if (scrollDelta != 0f) {
                    val scrolled = listState.scrollBy(scrollDelta)
                    if (scrolled != 0f) {
                        selectionRegistry.findWordAtWindowOffset(dragPos)?.let { word ->
                            if (viewModel.setSelectionRange(dragPivotWordIndex, word.wordIndex)) {
                                activeDragHandle = when {
                                    word.wordIndex < dragPivotWordIndex -> SelectionDragHandle.START
                                    word.wordIndex > dragPivotWordIndex -> SelectionDragHandle.END
                                    else -> activeDragHandle
                                }
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                        }
                    }
                }
            }
            delay(16L)
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        // Haze Source Layer: Cover-Synced Living Mesh Backdrop + Full-Bleed Prose
        Box(
            modifier = Modifier
                .fillMaxSize()
                .hazeSource(state = readerOverlayHazeState)
        ) {
            LiquidMeshBackdrop(
                baseColor = readerColors.background,
                orb1Color = coverPrimary,
                orb2Color = themeSpec.meshOrb2,
                orb3Color = themeSpec.meshOrb3,
                orb4Color = coverSecondary,
                intensity = readerColors.meshIntensity,
                modifier = Modifier.hazeSource(state = readerBackdropHazeState)
            )

            if (uiState.isLoading || book == null) {
                CircularProgressIndicator(
                    color = readerColors.primaryAccent,
                    modifier = Modifier.align(Alignment.Center)
                )
            } else {
                // 1. Full-Bleed Edge-to-Edge Prose Layer (tapping empty area toggles frosted chrome)
                CompositionLocalProvider(LocalHazeState provides readerBackdropHazeState) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .onGloballyPositioned { listContainerCoords = it }
                            .pointerInput(uiState.wordPopover != null) {
                                if (uiState.wordPopover == null) return@pointerInput
                                val hitRadiusPx = 38.dp.toPx()
                                awaitEachGesture {
                                    val down = awaitFirstDown(
                                        requireUnconsumed = false,
                                        pass = PointerEventPass.Initial
                                    )
                                    val coords = listContainerCoords
                                    val popover = currentPopover
                                    if (coords == null || !coords.isAttached || popover == null) {
                                        return@awaitEachGesture
                                    }
                                    val downWindowPos = coords.localToWindow(down.position)
                                    val hitHandle = selectionRegistry.hitTestHandle(downWindowPos, hitRadiusPx)
                                        ?: return@awaitEachGesture

                                    down.consume()
                                    val pivotIdx = if (hitHandle == SelectionDragHandle.START) {
                                        popover.endWordIndex
                                    } else {
                                        popover.startWordIndex
                                    }
                                    dragPivotWordIndex = pivotIdx
                                    activeDragHandle = hitHandle
                                    activeDragWindowOffset = downWindowPos
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)

                                    while (true) {
                                        val event = awaitPointerEvent(PointerEventPass.Initial)
                                        val change = event.changes.firstOrNull { it.id == down.id }
                                            ?: event.changes.firstOrNull()
                                            ?: break
                                        if (change.changedToUpIgnoreConsumed() || !change.pressed) {
                                            change.consume()
                                            break
                                        }
                                        change.consume()
                                        val currentCoords = listContainerCoords
                                        if (currentCoords != null && currentCoords.isAttached) {
                                            val moveWindowPos = currentCoords.localToWindow(change.position)
                                            activeDragWindowOffset = moveWindowPos
                                            selectionRegistry.findWordAtWindowOffset(moveWindowPos)?.let { word ->
                                                if (viewModel.setSelectionRange(pivotIdx, word.wordIndex)) {
                                                    activeDragHandle = when {
                                                        word.wordIndex < pivotIdx -> SelectionDragHandle.START
                                                        word.wordIndex > pivotIdx -> SelectionDragHandle.END
                                                        else -> activeDragHandle
                                                    }
                                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                }
                                            }
                                        }
                                    }
                                    activeDragHandle = null
                                    activeDragWindowOffset = null
                                }
                            }
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) {
                                if (uiState.wordPopover != null) {
                                    viewModel.dismissWordPopover()
                                } else {
                                    chromeVisible = !chromeVisible
                                }
                            },
                        contentAlignment = Alignment.TopCenter
                    ) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 680.dp),
                    contentPadding = PaddingValues(
                        start = 24.dp,
                        end = 24.dp,
                        top = 104.dp,
                        bottom = 268.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(22.dp)
                ) {
                    item(key = "masthead") {
                        ReaderGlassMasthead(
                            title = book.title,
                            author = book.author,
                            wordCount = book.wordCount,
                            hasAudio = playback.hasAudio,
                            coverDrawableName = book.coverDrawableName,
                            customCoverPath = book.customCoverPath,
                            accentColorHex = book.accentColorHex,
                            secondaryColorHex = book.secondaryColorHex,
                            colors = readerColors
                        )
                    }

                    itemsIndexed(
                        items = uiState.paragraphs,
                        key = { _, p -> p.paragraphIndex }
                    ) { _, paragraph ->
                        SyncedParagraphText(
                            paragraphIndex = paragraph.paragraphIndex,
                            words = paragraph.words,
                            activeWordIndex = playback.activeWordIndex,
                            highlightActiveWord = playback.hasAudio,
                            selectedRange = uiState.wordPopover?.selectedRange,
                            activeDragHandle = activeDragHandle,
                            savedHighlightRanges = savedHighlightRanges,
                            selectionRegistry = selectionRegistry,
                            textStyle = proseTextStyle,
                            colors = readerColors,
                            onWordTap = { tappedWord ->
                                if (uiState.wordPopover != null) {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    viewModel.extendSelectionToWord(tappedWord)
                                } else if (playback.hasAudio) {
                                    autoScrollPausedByUser = false
                                    viewModel.seekToWord(tappedWord.wordIndex)
                                } else {
                                    chromeVisible = !chromeVisible
                                }
                            },
                            onWordLongPress = { pressedWord ->
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                viewModel.openWordPopover(pressedWord)
                            },
                            onWordSelectionDrag = { anchorWord, currentWord ->
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                viewModel.updateSelectionDrag(anchorWord, currentWord)
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
                }
                }
            }
        }

        if (!uiState.isLoading && book != null) {
            // Whisper-thin always-on top reading progress hairline (tap to reveal chrome if hidden)
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { chromeVisible = true }
            ) {
                LinearProgressIndicator(
                    progress = { progressFraction },
                    color = readerColors.primaryAccent,
                    trackColor = Color.Transparent,
                    strokeCap = StrokeCap.Round,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.5.dp)
                )
            }

            // 2. Auto-Hiding Floating Frosted Top Header
            AnimatedVisibility(
                visible = chromeVisible,
                enter = fadeIn() + slideInVertically { -it },
                exit = fadeOut() + slideOutVertically { -it },
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    FloatingFrostedTopBar(
                        title = book.title,
                        progressPercent = (progressFraction * 100).toInt(),
                        colors = readerColors,
                        hazeState = readerOverlayHazeState,
                        onBack = onBack,
                        onOpenAiCompanion = { showAiCompanionSheet = true },
                        onQuickBookmark = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            viewModel.addQuickBookmark()
                        },
                        onOpenAppearance = { showAppearanceSheet = true },
                        modifier = Modifier.widthIn(max = 680.dp)
                    )
                }
            }

            // 3. Floating Glass Text Selection & AI Toolbar (triggered by word long-press or drag)
            AnimatedVisibility(
                visible = uiState.wordPopover != null,
                enter = fadeIn() + slideInVertically { it / 3 },
                exit = fadeOut() + slideOutVertically { it / 3 },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(horizontal = 14.dp, vertical = 14.dp)
            ) {
                uiState.wordPopover?.let { popover ->
                    FloatingWordPopoverCard(
                        popover = popover,
                        totalWords = uiState.words.size,
                        hasAudio = playback.hasAudio,
                        isDarkSurface = readerColors.isDark,
                        hazeState = readerOverlayHazeState,
                        onJumpHere = {
                            autoScrollPausedByUser = false
                            viewModel.seekToWord(popover.startWordIndex)
                            viewModel.dismissWordPopover()
                        },
                        onExplainWithAi = viewModel::explainPopoverWordWithGemini,
                        onCopy = {
                            clipboardManager.setText(AnnotatedString(popover.selectedText))
                            viewModel.showSnackbar(copiedMessage)
                            viewModel.dismissWordPopover()
                        },
                        onQuickHighlight = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            viewModel.saveHighlightedPassage(
                                wordIndex = popover.startWordIndex,
                                excerptText = popover.selectedText,
                                note = "",
                                snackbarLabel = highlightedMessage
                            )
                            viewModel.dismissWordPopover()
                        },
                        onClipWithNote = {
                            pendingPassagePair = popover.startWordIndex to popover.selectedText
                            viewModel.dismissWordPopover()
                        },
                        onShare = {
                            val shareText = "“${popover.selectedText}”\n— ${book.title} (${book.author})"
                            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, shareText)
                            }
                            context.startActivity(Intent.createChooser(sendIntent, null))
                            viewModel.dismissWordPopover()
                        },
                        onBookmark = {
                            viewModel.addBookmarkAtWord(popover.anchorWord)
                            viewModel.dismissWordPopover()
                        },
                        onToggleSentence = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            viewModel.toggleSelectSentence()
                        },
                        onToggleParagraph = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            viewModel.toggleSelectParagraph()
                        },
                        onExpandStart = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            viewModel.adjustSelectionBoundary(expandEnd = false, delta = -1)
                        },
                        onShrinkStart = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            viewModel.adjustSelectionBoundary(expandEnd = false, delta = 1)
                        },
                        onShrinkEnd = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            viewModel.adjustSelectionBoundary(expandEnd = true, delta = -1)
                        },
                        onExpandEnd = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            viewModel.adjustSelectionBoundary(expandEnd = true, delta = 1)
                        },
                        onCopyAiExplanation = { explanation ->
                            clipboardManager.setText(AnnotatedString(explanation))
                            viewModel.showSnackbar(copiedMessage)
                        },
                        onDismiss = viewModel::dismissWordPopover,
                        modifier = Modifier.widthIn(max = 540.dp)
                    )
                }
            }

            // 4. Floating "Sync to Voice" pill when user scrolls away during playback
            AnimatedVisibility(
                visible = playback.hasAudio &&
                    autoScrollPausedByUser &&
                    activeParagraphIdx >= 0 &&
                    uiState.wordPopover == null,
                enter = fadeIn() + slideInVertically { it / 2 },
                exit = fadeOut() + slideOutVertically { it / 2 },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = if (chromeVisible) 244.dp else 26.dp)
            ) {
                LiquidGradientButtonBox(
                    onClick = {
                        autoScrollPausedByUser = false
                        if (activeParagraphIdx >= 0) {
                            coroutineScope.launch {
                                listState.animateScrollToItem(activeParagraphIdx + 1)
                            }
                        }
                    },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("sync_to_voice_pill")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.GraphicEq,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = stringResource(R.string.reader_sync_to_voice),
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White
                        )
                    }
                }
            }

            // 5. Auto-Hiding Floating Frosted Waveform Transport Deck (yields cleanly while text selection is active)
            AnimatedVisibility(
                visible = chromeVisible && uiState.wordPopover == null,
                enter = fadeIn() + slideInVertically { it },
                exit = fadeOut() + slideOutVertically { it },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 14.dp, vertical = 12.dp)
            ) {
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    if (playback.hasAudio) {
                        FrostedWaveformPlayerDeck(
                            bookSeed = abs(book.title.hashCode()),
                            currentMs = playback.currentPositionMs,
                            durationMs = playback.durationMs,
                            isPlaying = playback.isPlaying,
                            playbackSpeed = playback.playbackSpeed,
                            sleepTimer = uiState.sleepTimer,
                            bookmarkCount = uiState.bookmarks.size,
                            colors = readerColors,
                            hazeState = readerOverlayHazeState,
                            onSeekMs = viewModel::seekToPositionMs,
                            onSkipBack = viewModel::skipBack15s,
                            onTogglePlayPause = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                viewModel.togglePlayPause()
                            },
                            onSkipForward = viewModel::skipForward15s,
                            onSelectSpeed = { speed ->
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                viewModel.setPlaybackSpeed(speed)
                            },
                            onOpenSpeed = { showSpeedSheet = true },
                            onOpenSleep = { showSleepSheet = true },
                            onOpenBookmarks = { showBookmarksSheet = true },
                            modifier = Modifier.widthIn(max = 680.dp)
                        )
                    } else {
                        FrostedSilentAttachDeck(
                            attachState = uiState.attachAudioState,
                            bookmarkCount = uiState.bookmarks.size,
                            colors = readerColors,
                            hazeState = readerOverlayHazeState,
                            onAttachAudio = { audioAttachPicker.launch(arrayOf("audio/*")) },
                            onDismissError = viewModel::dismissAttachAudioError,
                            onOpenBookmarks = { showBookmarksSheet = true },
                            modifier = Modifier.widthIn(max = 680.dp)
                        )
                    }
                }
            }

            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 74.dp)
            )
        }
    }

    // Frosted Glass Bottom Sheets
    if (showAiCompanionSheet && book != null) {
        GeminiCompanionSheet(
            bookTitle = book.title,
            state = uiState.aiCompanionState,
            onDismiss = { showAiCompanionSheet = false },
            onRunAction = viewModel::runAiCompanionAction
        )
    }

    if (showSpeedSheet) {
        PlaybackSpeedSheet(
            currentSpeed = playback.playbackSpeed,
            onSelectSpeed = viewModel::setPlaybackSpeed,
            onDismiss = { showSpeedSheet = false }
        )
    }

    if (showAppearanceSheet) {
        AppearanceSheet(
            preferences = prefs,
            onSelectAppThemePalette = viewModel::setAppThemePalette,
            onSelectAppAppearanceMode = viewModel::setAppAppearanceMode,
            onSelectAppLanguage = viewModel::setAppLanguage,
            onSelectTheme = viewModel::setThemeMode,
            onSelectHighlightTheme = viewModel::setHighlightTheme,
            onSelectHighlightStyle = viewModel::setHighlightStyle,
            onSelectCustomHighlightColor = viewModel::setCustomHighlightColorHex,
            onSelectCustomHighlightTextColor = viewModel::setCustomHighlightTextColorHex,
            onSelectFont = viewModel::setFontStyle,
            onFontSizeChange = viewModel::setFontSizeSp,
            onLineHeightChange = viewModel::setLineHeightMultiplier,
            onAutoScrollChange = viewModel::setAutoScrollEnabled,
            onDismiss = { showAppearanceSheet = false }
        )
    }

    if (showSleepSheet) {
        SleepTimerSheet(
            sleepTimer = uiState.sleepTimer,
            onSelectOption = viewModel::setSleepTimer,
            onDismiss = { showSleepSheet = false }
        )
    }

    if (showBookmarksSheet) {
        BookmarksSheet(
            bookmarks = uiState.bookmarks,
            onJumpToWord = { wordIdx ->
                viewModel.selectReadingWord(wordIdx)
                val pIdx = uiState.paragraphs.indexOfFirst {
                    wordIdx in it.startWordIndex..it.endWordIndex
                }
                if (pIdx >= 0) {
                    coroutineScope.launch { listState.animateScrollToItem(pIdx + 1) }
                }
            },
            onDelete = viewModel::deleteSavedPassage,
            onDismiss = { showBookmarksSheet = false }
        )
    }

    pendingPassagePair?.let { (wordIndex, excerpt) ->
        SavePassageSheet(
            excerpt = excerpt,
            onSave = { note ->
                viewModel.saveHighlightedPassage(wordIndex, excerpt, note)
                pendingPassagePair = null
            },
            onDismiss = { pendingPassagePair = null }
        )
    }
}

@Composable
private fun FloatingFrostedTopBar(
    title: String,
    progressPercent: Int,
    colors: ReaderVisualColors,
    hazeState: HazeState,
    onBack: () -> Unit,
    onOpenAiCompanion: () -> Unit,
    onQuickBookmark: () -> Unit,
    onOpenAppearance: () -> Unit,
    modifier: Modifier = Modifier
) {
    FrostedGlassSurface(
        shape = CircleShape,
        style = FrostedGlassDefaults.readerChrome(isDark = colors.isDark),
        hazeState = hazeState,
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.testTag("reader_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = stringResource(R.string.reader_back),
                    tint = colors.proseColor
                )
            }

            val activeLocale = LocalActiveLocale.current
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 4.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.proseColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = stringResource(
                        R.string.reader_progress_complete,
                        formatLocalizedNumber(progressPercent, activeLocale)
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.secondaryAccent
                )
            }

            Surface(
                shape = CircleShape,
                color = colors.aiAccent.copy(alpha = 0.18f),
                border = BorderStroke(1.dp, colors.aiAccent.copy(alpha = 0.45f)),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(CircleShape)
                    .clickable(onClick = onOpenAiCompanion)
                    .testTag("reader_ai_companion_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = stringResource(R.string.reader_ai_companion),
                        tint = colors.aiAccent,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = stringResource(R.string.reader_ai_chip),
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.aiAccent
                    )
                }
            }

            IconButton(
                onClick = onQuickBookmark,
                modifier = Modifier.testTag("reader_bookmark_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.BookmarkAdd,
                    contentDescription = stringResource(R.string.reader_bookmark),
                    tint = colors.proseColor
                )
            }

            IconButton(
                onClick = onOpenAppearance,
                modifier = Modifier.testTag("reader_appearance_button")
            ) {
                Text(
                    text = "Aa",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = colors.proseColor
                )
            }
        }
    }
}

@Composable
private fun ReaderGlassMasthead(
    title: String,
    author: String,
    wordCount: Int,
    hasAudio: Boolean,
    coverDrawableName: String?,
    customCoverPath: String?,
    accentColorHex: Long,
    secondaryColorHex: Long,
    colors: ReaderVisualColors
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            BookCoverArt(
                title = title,
                author = author,
                coverDrawableName = coverDrawableName,
                customCoverPath = customCoverPath,
                accentColorHex = accentColorHex,
                secondaryColorHex = secondaryColorHex,
                showTextOverlay = false,
                modifier = Modifier
                    .width(58.dp)
                    .height(80.dp)
            )

            val activeLocale = LocalActiveLocale.current
            val isPersianTitle = LocalIsPersianLocale.current || containsPersianOrArabic(title)
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = title,
                    fontFamily = if (isPersianTitle) VazirmatnFontFamily else FrauncesFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 25.sp,
                    lineHeight = if (isPersianTitle) 35.sp else 31.sp,
                    letterSpacing = 0.sp,
                    color = colors.proseColor
                )
                Text(
                    text = stringResource(
                        R.string.reader_masthead_meta,
                        author,
                        formatWordCount(wordCount, activeLocale)
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.spokenProseColor
                )
            }
        }

        FrostedGlassSurface(
            shape = CircleShape,
            isDark = colors.isDark,
            tintColor = if (colors.isDark) Color(0xFF281232) else Color(0xFFFFF8F5),
            alphaFill = if (colors.isDark) 0.48f else 0.72f
        ) {
            Text(
                text = if (hasAudio) {
                    stringResource(R.string.reader_tap_word_hint)
                } else {
                    stringResource(R.string.reader_silent_hint)
                },
                style = MaterialTheme.typography.labelSmall,
                color = colors.spokenProseColor,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
            )
        }
    }
}

@Composable
private fun FrostedWaveformPlayerDeck(
    bookSeed: Int,
    currentMs: Long,
    durationMs: Long,
    isPlaying: Boolean,
    playbackSpeed: Float,
    sleepTimer: SleepTimerState,
    bookmarkCount: Int,
    colors: ReaderVisualColors,
    hazeState: HazeState,
    onSeekMs: (Long) -> Unit,
    onSkipBack: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipForward: () -> Unit,
    onSelectSpeed: (Float) -> Unit,
    onOpenSpeed: () -> Unit,
    onOpenSleep: () -> Unit,
    onOpenBookmarks: () -> Unit,
    modifier: Modifier = Modifier
) {
    val safeDuration = durationMs.coerceAtLeast(1L)
    val progress = (currentMs.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f)
    val fineTuneCd = stringResource(
        R.string.reader_speed_fine_tune_cd,
        formatPlaybackSpeed(playbackSpeed)
    )

    FrostedGlassSurface(
        shape = RoundedCornerShape(30.dp),
        style = FrostedGlassDefaults.readerChrome(isDark = colors.isDark),
        hazeState = hazeState,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Live Reactive Audio Waveform Scrubber
            ReactiveWaveformVisualizer(
                progress = progress,
                isPlaying = isPlaying,
                playbackSpeed = playbackSpeed,
                bookSeed = bookSeed,
                activeStartColor = colors.primaryAccent,
                activeEndColor = colors.secondaryAccent,
                inactiveColor = colors.proseColor.copy(alpha = 0.20f),
                onSeekFraction = { frac ->
                    onSeekMs((frac * safeDuration).toLong())
                },
                modifier = Modifier.testTag("reader_scrubber")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = formatDurationMs(currentMs),
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.secondaryAccent
                )
                Text(
                    text = formatDurationMs(durationMs),
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.spokenProseColor
                )
            }

            // Primary Transport Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = CircleShape,
                    color = colors.proseColor.copy(alpha = 0.08f),
                    border = BorderStroke(1.dp, colors.proseColor.copy(alpha = 0.16f)),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(CircleShape)
                        .clickable(onClick = onOpenSpeed)
                        .semantics { contentDescription = fineTuneCd }
                        .testTag("reader_speed_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Speed,
                            contentDescription = null,
                            tint = colors.primaryAccent,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = formatPlaybackSpeed(playbackSpeed),
                            style = MaterialTheme.typography.labelMedium,
                            letterSpacing = 0.sp,
                            color = colors.proseColor
                        )
                    }
                }

                IconButton(
                    onClick = onSkipBack,
                    modifier = Modifier.testTag("reader_skip_back_15")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Replay10,
                        contentDescription = stringResource(R.string.reader_skip_back_15),
                        tint = colors.proseColor,
                        modifier = Modifier.size(28.dp)
                    )
                }

                // Luminous Sunset Gradient Play/Pause Medallion
                LiquidGradientButtonBox(
                    onClick = onTogglePlayPause,
                    modifier = Modifier
                        .size(58.dp)
                        .testTag("reader_play_pause_button")
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (isPlaying) {
                            stringResource(R.string.reader_pause)
                        } else {
                            stringResource(R.string.reader_play)
                        },
                        tint = Color.White,
                        modifier = Modifier
                            .align(Alignment.Center)
                            .size(32.dp)
                    )
                }

                IconButton(
                    onClick = onSkipForward,
                    modifier = Modifier.testTag("reader_skip_forward_15")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Forward10,
                        contentDescription = stringResource(R.string.reader_skip_forward_15),
                        tint = colors.proseColor,
                        modifier = Modifier.size(28.dp)
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onOpenSleep,
                        modifier = Modifier.testTag("reader_sleep_button")
                    ) {
                        if (sleepTimer.isActive && sleepTimer.remainingSeconds > 0) {
                            Text(
                                text = formatSecondsCountdown(sleepTimer.remainingSeconds),
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.secondaryAccent
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Bedtime,
                                contentDescription = stringResource(R.string.reader_sleep_timer),
                                tint = if (sleepTimer.isActive) colors.secondaryAccent else colors.proseColor,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                    }

                    IconButton(
                        onClick = onOpenBookmarks,
                        modifier = Modifier.testTag("reader_bookmarks_drawer_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Bookmarks,
                            contentDescription = stringResource(R.string.reader_bookmarks_list),
                            tint = if (bookmarkCount > 0) colors.primaryAccent else colors.proseColor,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                }
            }

            // Inline Quick Playback Speed Toggle (0.5x, 1x, 1.5x, 2x)
            PlaybackSpeedToggleBar(
                currentSpeed = playbackSpeed,
                colors = colors,
                onSelectSpeed = onSelectSpeed
            )
        }
    }
}

private val QuickPlaybackSpeedSteps = listOf(
    0.5f to "0.5x",
    1.0f to "1x",
    1.5f to "1.5x",
    2.0f to "2x"
)

@Composable
private fun PlaybackSpeedToggleBar(
    currentSpeed: Float,
    colors: ReaderVisualColors,
    onSelectSpeed: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(CircleShape)
            .background(colors.proseColor.copy(alpha = 0.06f))
            .border(1.dp, colors.proseColor.copy(alpha = 0.14f), CircleShape)
            .padding(3.dp)
            .selectableGroup()
            .testTag("reader_speed_toggle_bar"),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        QuickPlaybackSpeedSteps.forEach { (speed, label) ->
            val selected = abs(currentSpeed - speed) < 0.03f
            val bgStart by animateColorAsState(
                targetValue = if (selected) colors.primaryAccent else Color.Transparent,
                animationSpec = tween(durationMillis = 200),
                label = "speed_pill_bg_start"
            )
            val bgEnd by animateColorAsState(
                targetValue = if (selected) colors.secondaryAccent else Color.Transparent,
                animationSpec = tween(durationMillis = 200),
                label = "speed_pill_bg_end"
            )
            val labelColor by animateColorAsState(
                targetValue = if (selected) Color.White else colors.proseColor.copy(alpha = 0.78f),
                animationSpec = tween(durationMillis = 200),
                label = "speed_pill_label"
            )
            val optionCd = stringResource(R.string.reader_speed_option_cd, label)
            val tagSlug = label.replace(".", "_")

            Box(
                modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
                    .clip(CircleShape)
                    .background(
                        brush = Brush.horizontalGradient(listOf(bgStart, bgEnd)),
                        shape = CircleShape
                    )
                    .then(
                        if (selected) {
                            Modifier.border(1.dp, Color.White.copy(alpha = 0.42f), CircleShape)
                        } else {
                            Modifier
                        }
                    )
                    .selectable(
                        selected = selected,
                        role = Role.RadioButton,
                        onClick = { onSelectSpeed(speed) }
                    )
                    .semantics { contentDescription = optionCd }
                    .padding(vertical = 8.dp)
                    .testTag("speed_toggle_$tagSlug"),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    letterSpacing = 0.sp,
                    color = labelColor,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun FrostedSilentAttachDeck(
    attachState: AttachAudioState,
    bookmarkCount: Int,
    colors: ReaderVisualColors,
    hazeState: HazeState,
    onAttachAudio: () -> Unit,
    onDismissError: () -> Unit,
    onOpenBookmarks: () -> Unit,
    modifier: Modifier = Modifier
) {
    FrostedGlassSurface(
        shape = RoundedCornerShape(28.dp),
        style = FrostedGlassDefaults.readerChrome(isDark = colors.isDark),
        hazeState = hazeState,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            when (attachState) {
                is AttachAudioState.Running -> {
                    val stageText = when (attachState.stage) {
                        TranscriptionStage.PREPARING -> stringResource(R.string.import_status_preparing)
                        TranscriptionStage.UPLOADING -> stringResource(R.string.import_status_uploading)
                        TranscriptionStage.TRANSCRIBING -> stringResource(R.string.import_status_transcribing)
                        TranscriptionStage.SAVING -> stringResource(R.string.import_status_saving)
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator(
                            color = colors.primaryAccent,
                            strokeWidth = 2.5.dp,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = stageText,
                            style = MaterialTheme.typography.titleSmall,
                            color = colors.proseColor
                        )
                    }
                    LinearProgressIndicator(
                        color = colors.primaryAccent,
                        trackColor = colors.proseColor.copy(alpha = 0.14f),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                is AttachAudioState.Error -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = attachState.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = onDismissError) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = stringResource(R.string.close),
                                tint = colors.spokenProseColor
                            )
                        }
                    }
                }

                AttachAudioState.Idle -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.reader_silent_mode_label),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.proseColor
                            )
                            Text(
                                text = stringResource(R.string.reader_silent_mode_sub),
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.spokenProseColor,
                                maxLines = 2
                            )
                        }

                        IconButton(
                            onClick = onOpenBookmarks,
                            modifier = Modifier.testTag("silent_bookmarks_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Bookmarks,
                                contentDescription = stringResource(R.string.reader_bookmarks_list),
                                tint = if (bookmarkCount > 0) colors.primaryAccent else colors.proseColor
                            )
                        }

                        LiquidGradientButtonBox(
                            onClick = onAttachAudio,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("reader_attach_audio_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AudioFile,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = stringResource(R.string.reader_attach_audio_action),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = Color.White
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
