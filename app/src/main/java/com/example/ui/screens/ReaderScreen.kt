package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.animateScrollBy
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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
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
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.audio.AudioSyncEngine
import com.example.data.local.SyncedWordEntity
import com.example.data.preferences.CadenceHapticMode
import com.example.network.TranscriptionStage
import com.example.service.TranscriptionEtaEstimator
import com.example.service.TranscriptionNotificationHelper
import com.example.ui.components.AppearanceSheet
import com.example.ui.components.AudioSyncActionSheet
import com.example.ui.components.BookCoverArt
import com.example.ui.components.BookmarksSheet
import com.example.ui.components.CadenceHaptics
import com.example.ui.components.FloatingWordPopoverCard
import com.example.ui.components.CadenceAlertDialog
import com.example.ui.components.FrostedGlassDefaults
import com.example.ui.components.FrostedGlassSurface
import com.example.ui.components.GeminiAiSettingsSheet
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
import com.example.ui.components.SpeechVoiceSheet
import com.example.ui.components.SyncedParagraphText
import com.example.ui.components.estimateReadingDurationMs
import com.example.ui.components.formatDurationMs
import com.example.ui.components.formatInsightDuration
import com.example.ui.components.formatLocalizedNumber
import com.example.ui.components.formatPlaybackSpeed
import com.example.ui.components.formatSecondsCountdown
import com.example.ui.components.formatSyncOffsetSeconds
import com.example.ui.components.formatWordCount
import com.example.ui.components.localizedDisplayName
import com.example.ui.theme.FrauncesFontFamily
import com.example.ui.theme.LiterataFontFamily
import com.example.ui.theme.LocalActiveLocale
import com.example.ui.theme.LocalAppThemeSpec
import com.example.ui.theme.LocalIsPersianLocale
import com.example.ui.theme.ReaderVisualColors
import com.example.ui.theme.VazirmatnFontFamily
import com.example.ui.theme.containsPersianOrArabic
import com.example.ui.theme.parseHexColor
import com.example.ui.theme.readerVisualColorsFor
import com.example.util.asString
import com.example.viewmodel.AttachAudioState
import com.example.viewmodel.ReaderUiState
import com.example.viewmodel.ReaderViewModel
import com.example.viewmodel.SleepTimerState
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToLong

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
        highlightCornerRadiusDp = prefs.highlightCornerRadiusDp,
        activeWordScale = prefs.activeWordScale,
        customHighlightColorHex = prefs.customHighlightColorHex,
        customHighlightTextColorHex = prefs.customHighlightTextColorHex
    )
    val book = uiState.book
    val playback = uiState.playback
    val isTtsDisabled = book?.isTtsDisabled == true
    val isVoiceActive = playback.hasActiveVoiceOrAudio
    val ttsCatalogState by viewModel.ttsCatalogState.collectAsStateWithLifecycle()
    val isSpeakingPreview by viewModel.isSpeakingPreview.collectAsStateWithLifecycle()
    val geminiPreviewingVoiceName by viewModel.geminiPreviewingVoiceName.collectAsStateWithLifecycle()
    val isPreviewingClip by viewModel.isPreviewingClip.collectAsStateWithLifecycle()
    val showPersianTtsAlert by viewModel.persianTtsUnavailablePrompt.collectAsStateWithLifecycle()

    val isPersianBookText = remember(book?.id, uiState.words.size) {
        containsPersianOrArabic(book?.title.orEmpty()) ||
            uiState.words.take(500).any { containsPersianOrArabic(it.text) }
    }
    val isPersianTtsUnavailable = !isTtsDisabled &&
        !prefs.useGeminiTts &&
        isPersianBookText &&
        ttsCatalogState.isReady &&
        !ttsCatalogState.isPersianSupported
    val isGeminiTtsKeyMissing = !isTtsDisabled &&
        prefs.useGeminiTts &&
        prefs.geminiApiKey.isBlank()

    val activeLocale = LocalActiveLocale.current
    val defaultVoiceLabel = stringResource(R.string.speech_engine_system_default)
    val geminiVoiceLabel = stringResource(
        R.string.speech_gemini_active_badge,
        prefs.geminiTtsVoiceName
    )
    val matchedSystemVoiceLabel = ttsCatalogState.voices
        .firstOrNull { it.name == prefs.ttsVoiceName }
        ?.localizedDisplayName(activeLocale)
    val activeVoiceLabel = remember(
        prefs.useGeminiTts,
        geminiVoiceLabel,
        prefs.activeCustomVoice,
        matchedSystemVoiceLabel,
        defaultVoiceLabel
    ) {
        if (prefs.useGeminiTts) {
            geminiVoiceLabel
        } else {
            prefs.activeCustomVoice?.name
                ?: matchedSystemVoiceLabel
                ?: defaultVoiceLabel
        }
    }

    val listState = rememberLazyListState()
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val view = LocalView.current
    val clipboardManager = LocalClipboardManager.current
    val context = LocalContext.current

    val copiedMessage = stringResource(R.string.popover_copied)
    val highlightedMessage = stringResource(R.string.popover_highlighted)
    val alreadyHighlightedMessage = stringResource(R.string.popover_already_highlighted_msg)
    val highlightRemovedMessage = stringResource(R.string.popover_highlight_removed)

    BackHandler(enabled = uiState.wordPopover != null) {
        viewModel.dismissWordPopover()
    }

    // Full-bleed auto-hiding frosted chrome state
    var chromeVisible by remember(book?.id) { mutableStateOf(!(playback.isPlaying && isVoiceActive)) }
    var wasVoicePlaying by remember(book?.id) { mutableStateOf(playback.isPlaying && isVoiceActive) }
    var previousFirstVisibleItem by remember { mutableIntStateOf(0) }
    var previousScrollOffset by remember { mutableIntStateOf(0) }

    LaunchedEffect(playback.isPlaying, isVoiceActive) {
        val isNowPlaying = playback.isPlaying && isVoiceActive
        if (isNowPlaying && !wasVoicePlaying) {
            chromeVisible = false
        }
        wasVoicePlaying = isNowPlaying
    }

    LaunchedEffect(book?.id, isPersianBookText, isTtsDisabled, prefs.useGeminiTts) {
        if (book != null && !isTtsDisabled && !prefs.useGeminiTts && isPersianBookText && !ttsCatalogState.isReady) {
            viewModel.refreshTtsCatalog()
        }
    }

    LaunchedEffect(showPersianTtsAlert, isTtsDisabled, prefs.useGeminiTts) {
        if (showPersianTtsAlert && !isTtsDisabled && !prefs.useGeminiTts) {
            chromeVisible = true
        }
    }

    var showSpeedSheet by remember { mutableStateOf(false) }
    var showAppearanceSheet by remember { mutableStateOf(false) }
    var showSpeechVoiceSheet by remember { mutableStateOf(false) }
    var showAudioSyncSheet by remember { mutableStateOf(false) }
    var showSyncOffsetBar by remember(book?.id) { mutableStateOf(false) }
    val canAdjustLiveSyncOffset = playback.hasAudio && !playback.isSpeechMode
    var pendingSyncAudioUri by remember(book?.id) { mutableStateOf<Uri?>(null) }
    var wasSyncRunningWhileSheetOpen by remember { mutableStateOf(false) }
    var showSleepSheet by remember { mutableStateOf(false) }
    var showBookmarksSheet by remember { mutableStateOf(false) }
    var showAiCompanionSheet by remember { mutableStateOf(false) }
    var showAiSettingsSheet by remember { mutableStateOf(false) }
    var pendingPassageTriple by remember { mutableStateOf<Triple<Int, Int, String>?>(null) }
    var renamingSpeakerLabel by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(isTtsDisabled) {
        if (isTtsDisabled) {
            showSpeechVoiceSheet = false
        }
    }

    LaunchedEffect(canAdjustLiveSyncOffset) {
        if (!canAdjustLiveSyncOffset) {
            showSyncOffsetBar = false
        }
    }

    LaunchedEffect(uiState.attachAudioState, showAudioSyncSheet) {
        when (uiState.attachAudioState) {
            is AttachAudioState.Running -> {
                if (showAudioSyncSheet) {
                    wasSyncRunningWhileSheetOpen = true
                }
            }
            AttachAudioState.Idle -> {
                if (wasSyncRunningWhileSheetOpen) {
                    wasSyncRunningWhileSheetOpen = false
                    pendingSyncAudioUri = null
                    showAudioSyncSheet = false
                }
            }
            is AttachAudioState.Error -> {
                wasSyncRunningWhileSheetOpen = false
            }
        }
    }

    var autoScrollPausedByUser by remember(book?.id) { mutableStateOf(false) }
    var isProgrammaticAutoScrolling by remember { mutableStateOf(false) }
    var activeAutoScrollJob by remember { mutableStateOf<Job?>(null) }

    val selectionRegistry = remember { ParagraphSelectionRegistry() }
    var listContainerCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    val density = LocalDensity.current
    val statusBarTopPx = WindowInsets.statusBars.getTop(density).toFloat()
    val navBarBottomPx = WindowInsets.navigationBars.getBottom(density).toFloat()

    val audioAttachPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri -> uri?.let(viewModel::attachAudioFileToBook) }

    val syncAudioFilePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            pendingSyncAudioUri = uri
        }
    }

    var pendingNotificationAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        pendingNotificationAction?.invoke()
        pendingNotificationAction = null
    }
    val runWithNotificationPermission: (() -> Unit) -> Unit = { action ->
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            pendingNotificationAction = action
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            action()
        }
    }

    var hasRestoredInitialScroll by remember(book?.id) { mutableStateOf(false) }
    var userHasScrolledAfterRestore by remember(book?.id) { mutableStateOf(false) }

    val latestHasRestored by rememberUpdatedState(hasRestoredInitialScroll)
    val latestCanPauseAutoScroll by rememberUpdatedState(
        playback.isPlaying && isVoiceActive && prefs.autoScrollEnabled
    )
    val latestChromeVisible by rememberUpdatedState(chromeVisible)
    val latestStatusBarTopPx by rememberUpdatedState(statusBarTopPx)
    val latestNavBarBottomPx by rememberUpdatedState(navBarBottomPx)

    val userScrollConnection = remember {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (source == NestedScrollSource.UserInput && abs(available.y) > 0.5f) {
                    if (latestHasRestored) {
                        userHasScrolledAfterRestore = true
                    }
                    if (latestCanPauseAutoScroll) {
                        autoScrollPausedByUser = true
                        activeAutoScrollJob?.cancel()
                        isProgrammaticAutoScrolling = false
                    }
                }
                return Offset.Zero
            }
        }
    }

    suspend fun scrollToActiveWord(
        targetParagraphIdx: Int,
        targetWordIdx: Int,
        forceCenter: Boolean = false
    ) {
        if (targetParagraphIdx < 0) return
        val viewportHeight = (listState.layoutInfo.viewportEndOffset - listState.layoutInfo.viewportStartOffset)
            .takeIf { it > 0 }?.toFloat() ?: return
        val coords = listContainerCoords
        val containerTopWindow = if (coords != null && coords.isAttached) {
            coords.localToWindow(Offset.Zero).y
        } else 0f
        val containerHeight = if (coords != null && coords.isAttached) {
            coords.size.height.toFloat()
        } else viewportHeight

        val chromeOpen = latestChromeVisible
        val topSafeInsetPx = with(density) { (if (chromeOpen) 104.dp else 44.dp).toPx() } + latestStatusBarTopPx
        val bottomSafeInsetPx = with(density) { (if (chromeOpen) 246.dp else 36.dp).toPx() } + latestNavBarBottomPx
        val safeTopWindow = containerTopWindow + topSafeInsetPx
        val safeBottomWindow = (containerTopWindow + containerHeight - bottomSafeInsetPx)
            .coerceAtLeast(safeTopWindow + with(density) { 120.dp.toPx() })
        val safeHeight = (safeBottomWindow - safeTopWindow).coerceAtLeast(1f)
        val targetCenterY = safeTopWindow + safeHeight * 0.34f
        val minDriftPx = with(density) { 18.dp.toPx() }

        val wordBounds = selectionRegistry.findWordVerticalBoundsInWindow(targetParagraphIdx, targetWordIdx)
        if (wordBounds != null) {
            val (wordTopY, wordBottomY) = wordBounds
            val wordCenterY = (wordTopY + wordBottomY) * 0.5f
            val outOfComfortBand = wordTopY < safeTopWindow + safeHeight * 0.06f ||
                wordBottomY > safeTopWindow + safeHeight * 0.68f
            if (forceCenter || outOfComfortBand) {
                val delta = wordCenterY - targetCenterY
                val canScrollInDirection = (delta > 0f && listState.canScrollForward) ||
                    (delta < 0f && listState.canScrollBackward)
                if (canScrollInDirection && abs(delta) > minDriftPx) {
                    isProgrammaticAutoScrolling = true
                    try {
                        listState.animateScrollBy(
                            value = delta,
                            animationSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing)
                        )
                    } finally {
                        isProgrammaticAutoScrolling = false
                    }
                }
            }
        } else {
            val itemIndex = targetParagraphIdx + 1
            isProgrammaticAutoScrolling = true
            try {
                listState.animateScrollToItem(
                    index = itemIndex,
                    scrollOffset = -(topSafeInsetPx + safeHeight * 0.14f).toInt()
                )
                delay(36L)
                val refinedBounds = selectionRegistry.findWordVerticalBoundsInWindow(targetParagraphIdx, targetWordIdx)
                if (refinedBounds != null) {
                    val wordCenterY = (refinedBounds.first + refinedBounds.second) * 0.5f
                    val delta = wordCenterY - targetCenterY
                    val canScrollInDirection = (delta > 0f && listState.canScrollForward) ||
                        (delta < 0f && listState.canScrollBackward)
                    if (canScrollInDirection && abs(delta) > minDriftPx) {
                        listState.animateScrollBy(
                            value = delta,
                            animationSpec = tween(durationMillis = 280, easing = FastOutSlowInEasing)
                        )
                    }
                }
            } finally {
                isProgrammaticAutoScrolling = false
            }
        }
    }

    val resolvedSnackbar = uiState.snackbarMessage?.asString()
    LaunchedEffect(uiState.snackbarMessage, resolvedSnackbar) {
        if (uiState.snackbarMessage != null && !resolvedSnackbar.isNullOrBlank()) {
            snackbarHostState.showSnackbar(resolvedSnackbar)
            viewModel.consumeSnackbar()
        }
    }

    val resolvedPlaybackError = playback.errorMessage?.asString()
    LaunchedEffect(playback.errorMessage, resolvedPlaybackError) {
        if (playback.errorMessage != null && !resolvedPlaybackError.isNullOrBlank()) {
            chromeVisible = true
            snackbarHostState.showSnackbar(resolvedPlaybackError)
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
                    val initialTopOffset = -(with(density) { 104.dp.toPx() }).toInt()
                    listState.scrollToItem(index = pIdx + 1, scrollOffset = initialTopOffset)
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
        if (listState.isScrollInProgress && !isProgrammaticAutoScrolling) {
            if (hasRestoredInitialScroll) {
                userHasScrolledAfterRestore = true
            }
            val (currIdx, currOff) = scrollPosition
            val scrollingDown = currIdx > previousFirstVisibleItem ||
                (currIdx == previousFirstVisibleItem && currOff > previousScrollOffset + 18)

            if (scrollingDown && currIdx >= 1 && uiState.wordPopover == null) {
                chromeVisible = false
            }
            previousFirstVisibleItem = currIdx
            previousScrollOffset = currOff
        }

        if (hasRestoredInitialScroll &&
            userHasScrolledAfterRestore &&
            !isVoiceActive &&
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

    val latestActiveWordIndex by rememberUpdatedState(playback.activeWordIndex)
    val latestActiveParagraphIdx by rememberUpdatedState(activeParagraphIdx)
    val latestIsVoiceActive by rememberUpdatedState(isVoiceActive)
    val latestIsPlaying by rememberUpdatedState(playback.isPlaying)
    val latestAutoScrollEnabled by rememberUpdatedState(prefs.autoScrollEnabled)
    val latestAutoScrollPaused by rememberUpdatedState(autoScrollPausedByUser)
    val latestPopoverNull by rememberUpdatedState(uiState.wordPopover == null)

    // Smooth word- and paragraph-synced auto-scroll following voice and current spoken text
    LaunchedEffect(book?.id) {
        snapshotFlow {
            Triple(
                latestActiveWordIndex,
                latestActiveParagraphIdx,
                Triple(
                    latestIsVoiceActive && latestHasRestored && latestAutoScrollEnabled && !latestAutoScrollPaused && latestPopoverNull,
                    latestIsPlaying,
                    latestChromeVisible
                )
            )
        }
            .conflate()
            .collect { (wordIdx, paraIdx, flags) ->
                val (canFollow, playing, _) = flags
                if (!canFollow || paraIdx < 0) return@collect
                val isItemVisible = listState.layoutInfo.visibleItemsInfo.any { it.index == paraIdx + 1 }
                if (!playing && isItemVisible) return@collect
                if (activeAutoScrollJob?.isActive == true) {
                    activeAutoScrollJob?.join()
                }
                if (latestAutoScrollPaused || !latestAutoScrollEnabled || !latestPopoverNull) {
                    return@collect
                }
                val job = coroutineScope.launch {
                    scrollToActiveWord(
                        targetParagraphIdx = paraIdx,
                        targetWordIdx = wordIdx,
                        forceCenter = false
                    )
                }
                activeAutoScrollJob = job
                job.join()
            }
    }

    var lastHapticWordIndex by remember(book?.id) { mutableIntStateOf(-1) }
    var lastHapticWallMs by remember(book?.id) { mutableLongStateOf(0L) }

    LaunchedEffect(
        playback.activeWordIndex,
        playback.isPlaying,
        isVoiceActive,
        prefs.cadenceHapticMode
    ) {
        if (!isVoiceActive || !playback.isPlaying || prefs.cadenceHapticMode == CadenceHapticMode.OFF) {
            lastHapticWordIndex = -1
            return@LaunchedEffect
        }
        val currentIdx = playback.activeWordIndex
        if (uiState.wordPopover != null) {
            lastHapticWordIndex = currentIdx
            return@LaunchedEffect
        }
        val prevIdx = lastHapticWordIndex
        if (prevIdx < 0) {
            lastHapticWordIndex = currentIdx
            val currentWord = uiState.words.getOrNull(currentIdx)
            if (currentWord != null) {
                val now = System.currentTimeMillis()
                if (CadenceHaptics.performWordCadenceTick(
                        view = view,
                        wordText = currentWord.text,
                        isParagraphStart = false,
                        mode = prefs.cadenceHapticMode
                    )
                ) {
                    lastHapticWallMs = now
                }
            }
            return@LaunchedEffect
        }
        if (currentIdx == prevIdx) return@LaunchedEffect

        lastHapticWordIndex = currentIdx
        // Skip noisy burst during scrubber/skip jumps (> 3 words); cadence fires on natural steps
        if (abs(currentIdx - prevIdx) > 3) return@LaunchedEffect

        val now = System.currentTimeMillis()
        val minInterval = CadenceHaptics.minCadenceIntervalMs(playback.playbackSpeed)
        if (now - lastHapticWallMs < minInterval) return@LaunchedEffect

        val currentWord = uiState.words.getOrNull(currentIdx) ?: return@LaunchedEffect
        val prevWord = uiState.words.getOrNull(prevIdx)
        val isParagraphStart = prevWord != null && currentWord.paragraphIndex != prevWord.paragraphIndex
        if (CadenceHaptics.performWordCadenceTick(
                view = view,
                wordText = currentWord.text,
                isParagraphStart = isParagraphStart,
                mode = prefs.cadenceHapticMode
            )
        ) {
            lastHapticWallMs = now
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
        LiterataFontFamily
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
    val progressFraction = if (isVoiceActive && playback.durationMs > 0L) {
        (playback.currentPositionMs.toFloat() / playback.durationMs.toFloat()).coerceIn(0f, 1f)
    } else if (book != null && book.wordCount > 1) {
        (playback.activeWordIndex.toFloat() / (book.wordCount - 1).toFloat()).coerceIn(0f, 1f)
    } else if (uiState.paragraphs.isNotEmpty()) {
        (listState.firstVisibleItemIndex.toFloat() / uiState.paragraphs.size.coerceAtLeast(1)).coerceIn(0f, 1f)
    } else 0f

    val savedHighlightRanges = uiState.savedHighlightRanges

    // Dual-layer Haze states for Reader:
    // 1. readerBackdropHazeState: cover-synced mesh orbs behind masthead pills
    // 2. readerOverlayHazeState: mesh orbs + scrolling book prose behind floating top bar, popover, and player deck
    val readerBackdropHazeState = remember { HazeState() }
    val readerOverlayHazeState = remember { HazeState() }

    var activeDragHandle by remember { mutableStateOf<SelectionDragHandle?>(null) }
    var dragPivotWordIndex by remember { mutableIntStateOf(0) }
    var activeDragWindowOffset by remember { mutableStateOf<Offset?>(null) }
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
                    val currentChromeVisible by rememberUpdatedState(chromeVisible)
                    val currentIsVoiceActive by rememberUpdatedState(isVoiceActive)
                    val currentHapticMode by rememberUpdatedState(prefs.cadenceHapticMode)
                    val onWordTapStable = remember(viewModel) {
                        { tappedWord: SyncedWordEntity ->
                            if (currentPopover != null) {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                viewModel.extendSelectionToWord(tappedWord)
                            } else if (!currentChromeVisible) {
                                chromeVisible = true
                            } else if (currentIsVoiceActive) {
                                if (currentHapticMode != CadenceHapticMode.OFF) {
                                    CadenceHaptics.performSubtleWordTick(view)
                                }
                                autoScrollPausedByUser = false
                                viewModel.seekToWord(tappedWord.wordIndex)
                            } else {
                                chromeVisible = false
                            }
                        }
                    }
                    val onWordLongPressStable = remember(viewModel) {
                        { pressedWord: SyncedWordEntity ->
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            viewModel.openWordPopover(pressedWord)
                        }
                    }
                    val onWordSelectionDragStable = remember(viewModel) {
                        { anchorWord: SyncedWordEntity, currentWord: SyncedWordEntity ->
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            viewModel.updateSelectionDrag(anchorWord, currentWord)
                        }
                    }

                    val hasSpeakerLabels = remember(uiState.paragraphs) {
                        uiState.paragraphs.any { !it.speakerLabel.isNullOrBlank() }
                    }
                    val speakerAccentMap = remember(uiState.paragraphs, readerColors, themeSpec) {
                        val accents = listOf(
                            readerColors.primaryAccent,
                            readerColors.secondaryAccent,
                            readerColors.aiAccent,
                            themeSpec.tertiary
                        )
                        val map = LinkedHashMap<String, Color>()
                        uiState.paragraphs.forEach { para ->
                            val lbl = para.speakerLabel
                            if (!lbl.isNullOrBlank() && !map.containsKey(lbl)) {
                                map[lbl] = accents[map.size % accents.size]
                            }
                        }
                        map
                    }

                    LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 680.dp)
                        .nestedScroll(userScrollConnection),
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
                            wordCount = if (book.wordCount > 0) book.wordCount else uiState.words.size,
                            audioDurationMs = if (playback.durationMs > 0L) playback.durationMs else book.durationMs,
                            hasAudio = isVoiceActive,
                            playbackSpeed = playback.playbackSpeed,
                            chromeVisible = chromeVisible,
                            coverDrawableName = book.coverDrawableName,
                            customCoverPath = book.customCoverPath,
                            accentColorHex = book.accentColorHex,
                            secondaryColorHex = book.secondaryColorHex,
                            colors = readerColors,
                            onOpenSpeed = { showSpeedSheet = true }
                        )
                    }

                    itemsIndexed(
                        items = uiState.paragraphs,
                        key = { _, p -> p.paragraphIndex }
                    ) { idx, paragraph ->
                        val activeWord = playback.activeWordIndex
                        val paragraphActiveWord = when {
                            activeWord < paragraph.startWordIndex -> -1
                            activeWord > paragraph.endWordIndex -> Int.MAX_VALUE
                            else -> activeWord
                        }
                        val rawSpeaker = paragraph.speakerLabel
                        val showSpeakerPill = hasSpeakerLabels &&
                            !rawSpeaker.isNullOrBlank() &&
                            (idx == 0 || uiState.paragraphs.getOrNull(idx - 1)?.speakerLabel != rawSpeaker)

                        if (showSpeakerPill && rawSpeaker != null) {
                            val speakerColor = speakerAccentMap[rawSpeaker] ?: readerColors.primaryAccent
                            val speakerNumber = Regex("^Speaker\\s+(\\d+)$", RegexOption.IGNORE_CASE)
                                .matchEntire(rawSpeaker.trim())
                                ?.groupValues
                                ?.getOrNull(1)
                                ?.toIntOrNull()
                            val speakerDisplayLabel = if (speakerNumber != null) {
                                stringResource(
                                    R.string.speaker_default_label,
                                    formatLocalizedNumber(speakerNumber, activeLocale)
                                )
                            } else {
                                rawSpeaker
                            }
                            val badgeCd = stringResource(R.string.speaker_badge_cd, speakerDisplayLabel)

                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = speakerColor.copy(alpha = 0.14f),
                                    border = BorderStroke(1.dp, speakerColor.copy(alpha = 0.42f)),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clip(CircleShape)
                                        .clickable { renamingSpeakerLabel = rawSpeaker }
                                        .semantics { contentDescription = badgeCd }
                                        .testTag("speaker_badge_${paragraph.paragraphIndex}")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.RecordVoiceOver,
                                            contentDescription = null,
                                            tint = speakerColor,
                                            modifier = Modifier.size(13.dp)
                                        )
                                        Text(
                                            text = speakerDisplayLabel,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = speakerColor,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Icon(
                                            imageVector = Icons.Rounded.Edit,
                                            contentDescription = null,
                                            tint = speakerColor.copy(alpha = 0.75f),
                                            modifier = Modifier.size(11.dp)
                                        )
                                    }
                                }

                                SyncedParagraphText(
                                    paragraphIndex = paragraph.paragraphIndex,
                                    words = paragraph.words,
                                    activeWordIndex = paragraphActiveWord,
                                    highlightActiveWord = isVoiceActive,
                                    selectedRange = uiState.wordPopover?.selectedRange,
                                    activeDragHandle = activeDragHandle,
                                    savedHighlightRanges = savedHighlightRanges,
                                    selectionRegistry = selectionRegistry,
                                    textStyle = proseTextStyle,
                                    colors = readerColors,
                                    onWordTap = onWordTapStable,
                                    onWordLongPress = onWordLongPressStable,
                                    onWordSelectionDrag = onWordSelectionDragStable,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        } else {
                            SyncedParagraphText(
                                paragraphIndex = paragraph.paragraphIndex,
                                words = paragraph.words,
                                activeWordIndex = paragraphActiveWord,
                                highlightActiveWord = isVoiceActive,
                                selectedRange = uiState.wordPopover?.selectedRange,
                                activeDragHandle = activeDragHandle,
                                savedHighlightRanges = savedHighlightRanges,
                                selectionRegistry = selectionRegistry,
                                textStyle = proseTextStyle,
                                colors = readerColors,
                                onWordTap = onWordTapStable,
                                onWordLongPress = onWordLongPressStable,
                                onWordSelectionDrag = onWordSelectionDragStable,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
                }
                }
            }
        }

        if (!uiState.isLoading && book != null) {
            // Auto-hiding top reading progress hairline
            AnimatedVisibility(
                visible = chromeVisible,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .statusBarsPadding()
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
                    val isAlreadyHighlighted = remember(popover.selectedRange, savedHighlightRanges) {
                        savedHighlightRanges.isNotEmpty() &&
                            popover.selectedRange.all { idx -> savedHighlightRanges.any { idx in it } }
                    }
                    val hasHighlightedInSelection = remember(popover.selectedRange, savedHighlightRanges) {
                        savedHighlightRanges.any { range ->
                            popover.selectedRange.first <= range.last && popover.selectedRange.last >= range.first
                        }
                    }
                    FloatingWordPopoverCard(
                        popover = popover,
                        totalWords = uiState.words.size,
                        hasAudio = isVoiceActive,
                        hasAudioFile = book.hasAudio,
                        isPreviewingClip = isPreviewingClip,
                        isTtsDisabled = isTtsDisabled,
                        isDarkSurface = readerColors.isDark,
                        isSelectionAlreadyHighlighted = isAlreadyHighlighted,
                        hasHighlightedInSelection = hasHighlightedInSelection,
                        hazeState = readerOverlayHazeState,
                        onJumpHere = {
                            autoScrollPausedByUser = false
                            viewModel.seekToWord(popover.startWordIndex)
                            viewModel.dismissWordPopover()
                        },
                        onReadAloudFromHere = {
                            autoScrollPausedByUser = false
                            if (!isPersianTtsUnavailable && !isGeminiTtsKeyMissing && !prefs.useGeminiTts) {
                                chromeVisible = false
                            }
                            viewModel.startSpeechPlayback(popover.startWordIndex)
                            viewModel.dismissWordPopover()
                        },
                        onPlayAudioClip = viewModel::playSelectionAudioPreview,
                        onEditWords = viewModel::editSelectedWords,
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
                                endWordIndex = popover.endWordIndex,
                                excerptText = popover.selectedText,
                                note = "",
                                snackbarLabel = highlightedMessage,
                                alreadyHighlightedLabel = alreadyHighlightedMessage
                            )
                            viewModel.dismissWordPopover()
                        },
                        onRemoveHighlight = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            viewModel.removeHighlightInRange(
                                startWordIndex = popover.startWordIndex,
                                endWordIndex = popover.endWordIndex,
                                removedLabel = highlightRemovedMessage
                            )
                            viewModel.dismissWordPopover()
                        },
                        onClipWithNote = {
                            pendingPassageTriple = Triple(
                                popover.startWordIndex,
                                popover.endWordIndex,
                                popover.selectedText
                            )
                            viewModel.dismissWordPopover()
                        },
                        onShare = {
                            val shareText = context.getString(
                                R.string.popover_share_template,
                                popover.selectedText,
                                book.title,
                                book.author
                            )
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
                        onOpenAiSettings = {
                            viewModel.dismissWordPopover()
                            showAiSettingsSheet = true
                        },
                        onDismiss = viewModel::dismissWordPopover,
                        modifier = Modifier.widthIn(max = 540.dp)
                    )
                }
            }

            // 4. Floating "Sync to Voice" pill when user scrolls away during playback (shown with UI chrome)
            val syncPillBottomPadding by animateDpAsState(
                targetValue = if (showSyncOffsetBar && canAdjustLiveSyncOffset) 396.dp else 244.dp,
                animationSpec = tween(durationMillis = 220),
                label = "sync_pill_bottom_pad"
            )
            AnimatedVisibility(
                visible = chromeVisible &&
                    isVoiceActive &&
                    autoScrollPausedByUser &&
                    activeParagraphIdx >= 0 &&
                    uiState.wordPopover == null,
                enter = fadeIn() + slideInVertically { it / 2 },
                exit = fadeOut() + slideOutVertically { it / 2 },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = syncPillBottomPadding)
            ) {
                LiquidGradientButtonBox(
                    onClick = {
                        autoScrollPausedByUser = false
                        if (activeParagraphIdx >= 0) {
                            activeAutoScrollJob?.cancel()
                            activeAutoScrollJob = coroutineScope.launch {
                                scrollToActiveWord(
                                    targetParagraphIdx = activeParagraphIdx,
                                    targetWordIdx = playback.activeWordIndex,
                                    forceCenter = true
                                )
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
                    if (isVoiceActive) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.widthIn(max = 680.dp)
                        ) {
                            AnimatedVisibility(
                                visible = canAdjustLiveSyncOffset && showSyncOffsetBar,
                                enter = fadeIn() + slideInVertically { it / 3 },
                                exit = fadeOut() + slideOutVertically { it / 3 }
                            ) {
                                LiveSyncOffsetBar(
                                    syncOffsetMs = playback.syncOffsetMs,
                                    colors = readerColors,
                                    hazeState = readerOverlayHazeState,
                                    onAdjustOffsetMs = { deltaMs ->
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        viewModel.adjustSyncOffsetMs(deltaMs)
                                    },
                                    onSetOffsetMs = { offsetMs ->
                                        viewModel.setSyncOffsetMs(offsetMs)
                                    },
                                    onResetOffsetMs = {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        viewModel.resetSyncOffsetMs()
                                    },
                                    onClose = { showSyncOffsetBar = false }
                                )
                            }

                            FrostedWaveformPlayerDeck(
                                bookSeed = abs(book.title.hashCode()),
                                currentMs = playback.currentPositionMs,
                                durationMs = playback.durationMs,
                                isPlaying = playback.isPlaying,
                                isBuffering = playback.isBuffering,
                                hasAudio = playback.hasAudio,
                                isSpeechMode = playback.isSpeechMode,
                                syncOffsetMs = playback.syncOffsetMs,
                                isSyncOffsetBarVisible = showSyncOffsetBar,
                                activeVoiceLabel = activeVoiceLabel,
                                playbackSpeed = playback.playbackSpeed,
                                sleepTimer = uiState.sleepTimer,
                                bookmarkCount = uiState.bookmarks.size,
                                isTtsDisabled = isTtsDisabled,
                                attachState = uiState.attachAudioState,
                                colors = readerColors,
                                hazeState = readerOverlayHazeState,
                                onSeekMs = { ms ->
                                    autoScrollPausedByUser = false
                                    viewModel.seekToPositionMs(ms)
                                },
                                onSkipBack = {
                                    autoScrollPausedByUser = false
                                    viewModel.skipBack15s()
                                },
                                onTogglePlayPause = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    if (!playback.isPlaying && !prefs.useGeminiTts) {
                                        autoScrollPausedByUser = false
                                        chromeVisible = false
                                    }
                                    viewModel.togglePlayPause()
                                },
                                onSkipForward = {
                                    autoScrollPausedByUser = false
                                    viewModel.skipForward15s()
                                },
                                onSelectSpeed = { speed ->
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    viewModel.setPlaybackSpeed(speed)
                                },
                                onOpenVoices = { showSpeechVoiceSheet = true },
                                onOpenAudioSync = { showAudioSyncSheet = true },
                                onToggleSyncOffsetBar = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    showSyncOffsetBar = !showSyncOffsetBar
                                },
                                onOpenSleep = { showSleepSheet = true },
                                onOpenBookmarks = { showBookmarksSheet = true },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    } else {
                        FrostedSilentAttachDeck(
                            attachState = uiState.attachAudioState,
                            bookmarkCount = uiState.bookmarks.size,
                            activeVoiceLabel = activeVoiceLabel,
                            isPersianTtsUnavailable = isPersianTtsUnavailable,
                            isTtsDisabled = isTtsDisabled,
                            colors = readerColors,
                            hazeState = readerOverlayHazeState,
                            onStartSpeech = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                autoScrollPausedByUser = false
                                if (!isPersianTtsUnavailable && !isGeminiTtsKeyMissing && !prefs.useGeminiTts) {
                                    chromeVisible = false
                                }
                                viewModel.startSpeechPlayback()
                            },
                            onOpenVoices = { showSpeechVoiceSheet = true },
                            onAttachAudio = {
                                runWithNotificationPermission {
                                    audioAttachPicker.launch(arrayOf("audio/*"))
                                }
                            },
                            onCancelSync = viewModel::cancelActiveAudioSync,
                            onDismissError = viewModel::dismissAttachAudioError,
                            onOpenAiSettings = { showAiSettingsSheet = true },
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
            geminiApiKeySet = prefs.geminiApiKey.isNotBlank(),
            currentModel = prefs.geminiModel,
            onOpenAiSettings = { showAiSettingsSheet = true },
            onDismiss = { showAiCompanionSheet = false },
            onRunAction = viewModel::runAiCompanionAction
        )
    }

    if (showAiSettingsSheet) {
        val connectionTestState by viewModel.geminiConnectionTestState.collectAsStateWithLifecycle()
        GeminiAiSettingsSheet(
            currentApiKey = prefs.geminiApiKey,
            currentModel = prefs.geminiModel,
            connectionTestState = connectionTestState,
            onSaveApiKey = viewModel::setGeminiApiKey,
            onSelectModel = viewModel::setGeminiModel,
            onTestConnection = viewModel::testGeminiConnection,
            onResetConnectionTest = viewModel::resetGeminiConnectionTest,
            onDismiss = { showAiSettingsSheet = false }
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
            onSelectTheme = viewModel::setThemeMode,
            onSelectHighlightTheme = viewModel::setHighlightTheme,
            onSelectHighlightStyle = viewModel::setHighlightStyle,
            onHighlightCornerRadiusChange = viewModel::setHighlightCornerRadiusDp,
            onActiveWordScaleChange = viewModel::setActiveWordScale,
            onSelectCustomHighlightColor = viewModel::setCustomHighlightColorHex,
            onSelectCustomHighlightTextColor = viewModel::setCustomHighlightTextColorHex,
            onFontSizeChange = viewModel::setFontSizeSp,
            onLineHeightChange = viewModel::setLineHeightMultiplier,
            onAutoScrollChange = viewModel::setAutoScrollEnabled,
            onSelectCadenceHapticMode = viewModel::setCadenceHapticMode,
            activeVoiceLabel = activeVoiceLabel,
            showSpeechSettings = !isTtsDisabled,
            onOpenSpeechSettings = {
                showAppearanceSheet = false
                if (!isTtsDisabled) {
                    showSpeechVoiceSheet = true
                }
            },
            onDismiss = { showAppearanceSheet = false }
        )
    }

    if (showSpeechVoiceSheet && book != null && !isTtsDisabled) {
        SpeechVoiceSheet(
            bookHasAudio = book.hasAudio,
            isSpeechMode = playback.isSpeechMode,
            isPlaying = playback.isPlaying,
            isPersianText = isPersianBookText,
            preferences = prefs,
            catalogState = ttsCatalogState,
            isSpeakingPreview = isSpeakingPreview,
            onRefreshCatalog = viewModel::refreshTtsCatalog,
            onSetUseSpeechSynthesis = viewModel::setUseSpeechSynthesis,
            onToggleSpeechPlayback = {
                if (playback.isSpeechMode) {
                    if (!playback.isPlaying && !isPersianTtsUnavailable && !isGeminiTtsKeyMissing) {
                        showSpeechVoiceSheet = false
                        if (!prefs.useGeminiTts) {
                            chromeVisible = false
                        }
                    }
                    viewModel.togglePlayPause()
                } else {
                    if (!isPersianTtsUnavailable && !isGeminiTtsKeyMissing) {
                        showSpeechVoiceSheet = false
                        if (!prefs.useGeminiTts) {
                            chromeVisible = false
                        }
                    }
                    viewModel.startSpeechPlayback()
                }
            },
            onSelectEngine = viewModel::selectTtsEngine,
            onSelectSystemVoice = viewModel::selectSystemVoice,
            onSetPitch = viewModel::setTtsPitch,
            onSelectCustomVoice = viewModel::selectCustomVoice,
            onSaveCustomVoice = viewModel::saveCustomVoice,
            onDeleteCustomVoice = viewModel::deleteCustomVoice,
            onPreviewVoice = viewModel::previewVoice,
            onStopPreview = viewModel::stopVoicePreview,
            onDismiss = { showSpeechVoiceSheet = false },
            isBuffering = playback.isBuffering,
            geminiPreviewingVoiceName = geminiPreviewingVoiceName,
            onSelectUseGeminiTts = viewModel::setUseGeminiTts,
            onSelectGeminiVoice = viewModel::selectGeminiTtsVoice,
            onSelectGeminiStyle = viewModel::selectGeminiTtsStyle,
            onPreviewGeminiVoice = viewModel::previewGeminiVoice,
            onOpenAiSettings = {
                showSpeechVoiceSheet = false
                showAiSettingsSheet = true
            }
        )
    }

    if (showAudioSyncSheet && book != null) {
        AudioSyncActionSheet(
            audioDurationMs = book.durationMs,
            wordCount = uiState.words.size,
            hasAudio = book.hasAudio,
            syncOffsetMs = playback.syncOffsetMs,
            attachState = uiState.attachAudioState,
            pendingNewAudioUri = pendingSyncAudioUri,
            onPickNewAudio = { syncAudioFilePicker.launch(arrayOf("audio/*")) },
            onClearPendingNewAudio = { pendingSyncAudioUri = null },
            onAdjustSyncOffsetMs = viewModel::adjustSyncOffsetMs,
            onResetSyncOffsetMs = viewModel::resetSyncOffsetMs,
            onResyncText = { newUri ->
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                runWithNotificationPermission {
                    viewModel.resyncExistingTextWithAudio(newUri)
                }
            },
            onRetranscribeAudio = { newUri, hints ->
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                runWithNotificationPermission {
                    viewModel.retranscribeBookFromAudio(newUri, hints)
                }
            },
            onCancelSync = viewModel::cancelActiveAudioSync,
            onDismissError = viewModel::dismissAttachAudioError,
            onOpenAiSettings = { showAiSettingsSheet = true },
            onDismiss = {
                showAudioSyncSheet = false
                if (uiState.attachAudioState !is AttachAudioState.Running) {
                    pendingSyncAudioUri = null
                }
            }
        )
    }

    if (showPersianTtsAlert && !isTtsDisabled && !prefs.useGeminiTts) {
        CadenceAlertDialog(
            onDismissRequest = viewModel::dismissPersianTtsUnavailablePrompt,
            containerColor = themeSpec.sheetBg,
            icon = {
                Icon(
                    imageVector = Icons.Rounded.WarningAmber,
                    contentDescription = null,
                    tint = Color(0xFFF59E0B)
                )
            },
            title = {
                Text(
                    text = stringResource(R.string.speech_persian_unavailable_title),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = stringResource(R.string.speech_persian_unavailable_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                TextButton(
                    onClick = viewModel::dismissPersianTtsUnavailablePrompt,
                    modifier = Modifier.testTag("persian_tts_dialog_close_button")
                ) {
                    Text(
                        text = stringResource(R.string.close),
                        color = themeSpec.primary,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            },
            modifier = Modifier.testTag("persian_tts_unavailable_dialog")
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

    pendingPassageTriple?.let { (wordIndex, endWordIndex, excerpt) ->
        SavePassageSheet(
            excerpt = excerpt,
            onSave = { note ->
                viewModel.saveHighlightedPassage(
                    wordIndex = wordIndex,
                    endWordIndex = endWordIndex,
                    excerptText = excerpt,
                    note = note,
                    snackbarLabel = highlightedMessage,
                    alreadyHighlightedLabel = alreadyHighlightedMessage
                )
                pendingPassageTriple = null
            },
            onDismiss = { pendingPassageTriple = null }
        )
    }

    renamingSpeakerLabel?.let { oldSpeaker ->
        var draftSpeakerName by remember(oldSpeaker) { mutableStateOf(oldSpeaker) }
        val trimmedDraft = draftSpeakerName.trim()
        CadenceAlertDialog(
            onDismissRequest = { renamingSpeakerLabel = null },
            containerColor = themeSpec.sheetBg,
            icon = {
                Icon(
                    imageVector = Icons.Rounded.RecordVoiceOver,
                    contentDescription = null,
                    tint = themeSpec.primary
                )
            },
            title = {
                Text(
                    text = stringResource(R.string.speaker_rename_title),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                OutlinedTextField(
                    value = draftSpeakerName,
                    onValueChange = { draftSpeakerName = it },
                    singleLine = true,
                    placeholder = {
                        Text(
                            text = stringResource(R.string.speaker_rename_placeholder),
                            style = MaterialTheme.typography.bodySmall
                        )
                    },
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = themeSpec.primary,
                        unfocusedBorderColor = themeSpec.innerBorder
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("speaker_rename_input")
                )
            },
            confirmButton = {
                TextButton(
                    enabled = trimmedDraft.isNotEmpty() && trimmedDraft != oldSpeaker,
                    onClick = {
                        viewModel.renameSpeakerLabel(oldSpeaker, trimmedDraft)
                        renamingSpeakerLabel = null
                    },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("speaker_rename_save")
                ) {
                    Text(
                        text = stringResource(R.string.speaker_rename_save),
                        color = if (trimmedDraft.isNotEmpty() && trimmedDraft != oldSpeaker) {
                            themeSpec.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                        },
                        fontWeight = FontWeight.SemiBold
                    )
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { renamingSpeakerLabel = null },
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Text(
                        text = stringResource(R.string.cancel),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            modifier = Modifier.testTag("speaker_rename_dialog")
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

            val appearanceCd = stringResource(R.string.reader_appearance)
            IconButton(
                onClick = onOpenAppearance,
                modifier = Modifier
                    .semantics { contentDescription = appearanceCd }
                    .testTag("reader_appearance_button")
            ) {
                Text(
                    text = stringResource(R.string.reader_appearance_glyph),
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
    audioDurationMs: Long,
    hasAudio: Boolean,
    playbackSpeed: Float,
    chromeVisible: Boolean,
    coverDrawableName: String?,
    customCoverPath: String?,
    accentColorHex: Long,
    secondaryColorHex: Long,
    colors: ReaderVisualColors,
    onOpenSpeed: () -> Unit
) {
    val uiChromeAlpha by animateFloatAsState(
        targetValue = if (chromeVisible) 1f else 0f,
        animationSpec = tween(durationMillis = 240, easing = FastOutSlowInEasing),
        label = "masthead_ui_alpha"
    )
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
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
                    .graphicsLayer { alpha = uiChromeAlpha }
            )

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
                if (author.isNotBlank()) {
                    Text(
                        text = author,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.spokenProseColor
                    )
                }
            }
        }

        ReaderTextSummaryCard(
            wordCount = wordCount,
            audioDurationMs = audioDurationMs,
            hasAudio = hasAudio,
            playbackSpeed = playbackSpeed,
            colors = colors,
            enabled = chromeVisible,
            onOpenSpeed = onOpenSpeed,
            modifier = Modifier.graphicsLayer { alpha = uiChromeAlpha }
        )

        FrostedGlassSurface(
            shape = CircleShape,
            isDark = colors.isDark,
            tintColor = if (colors.isDark) Color(0xFF281232) else Color(0xFFFFF8F5),
            alphaFill = if (colors.isDark) 0.48f else 0.72f,
            useLocalHaze = false,
            modifier = Modifier.graphicsLayer { alpha = uiChromeAlpha }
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
private fun ReaderTextSummaryCard(
    wordCount: Int,
    audioDurationMs: Long,
    hasAudio: Boolean,
    playbackSpeed: Float,
    colors: ReaderVisualColors,
    enabled: Boolean,
    onOpenSpeed: () -> Unit,
    modifier: Modifier = Modifier
) {
    val activeLocale = LocalActiveLocale.current
    val isPersianLocale = LocalIsPersianLocale.current
    val speedLabel = formatPlaybackSpeed(playbackSpeed, activeLocale)
    val speedCd = stringResource(R.string.reader_summary_speed_cd, speedLabel)
    val estimatedReadingMs = remember(wordCount, audioDurationMs, hasAudio, playbackSpeed) {
        estimateReadingDurationMs(
            wordCount = wordCount,
            audioDurationMs = audioDurationMs,
            hasAudio = hasAudio,
            playbackSpeed = playbackSpeed
        )
    }
    val durationText = formatInsightDuration(
        ms = estimatedReadingMs,
        isPersian = isPersianLocale,
        locale = activeLocale
    )

    Box(
        contentAlignment = Alignment.CenterStart,
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(CircleShape)
            .clickable(enabled = enabled, onClick = onOpenSpeed)
            .semantics { contentDescription = speedCd }
            .testTag("reader_text_summary_card")
    ) {
        FrostedGlassSurface(
            shape = CircleShape,
            isDark = colors.isDark,
            tintColor = if (colors.isDark) Color(0xFF281232) else Color(0xFFFFF8F5),
            alphaFill = if (colors.isDark) 0.42f else 0.66f,
            useLocalHaze = false
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.MenuBook,
                    contentDescription = null,
                    tint = colors.spokenProseColor.copy(alpha = 0.85f),
                    modifier = Modifier.size(13.dp)
                )
                Text(
                    text = stringResource(
                        R.string.library_words_count,
                        formatWordCount(wordCount, activeLocale)
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.spokenProseColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag("reader_summary_word_count")
                )

                Text(
                    text = "•",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.spokenProseColor.copy(alpha = 0.45f)
                )

                Icon(
                    imageVector = Icons.Rounded.Schedule,
                    contentDescription = null,
                    tint = colors.secondaryAccent.copy(alpha = 0.90f),
                    modifier = Modifier.size(13.dp)
                )
                Text(
                    text = stringResource(
                        R.string.reader_summary_time_compact,
                        durationText,
                        speedLabel
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Medium,
                    color = colors.spokenProseColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag("reader_summary_reading_time")
                )
            }
        }
    }
}

@Composable
private fun LiveSyncOffsetBar(
    syncOffsetMs: Long,
    colors: ReaderVisualColors,
    hazeState: HazeState,
    onAdjustOffsetMs: (Long) -> Unit,
    onSetOffsetMs: (Long) -> Unit,
    onResetOffsetMs: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val activeLocale = LocalActiveLocale.current
    val offsetLabel = formatSyncOffsetSeconds(syncOffsetMs, activeLocale)
    val sliderCd = stringResource(R.string.sync_offset_slider_cd)
    val decreaseCd = stringResource(R.string.sync_offset_decrease_cd)
    val increaseCd = stringResource(R.string.sync_offset_increase_cd)
    val hintText = when {
        syncOffsetMs < 0L -> stringResource(R.string.sync_offset_ahead_hint)
        syncOffsetMs > 0L -> stringResource(R.string.sync_offset_synced_hint)
        else -> stringResource(R.string.sync_offset_behind_hint)
    }

    FrostedGlassSurface(
        shape = RoundedCornerShape(24.dp),
        style = FrostedGlassDefaults.readerChrome(isDark = colors.isDark),
        hazeState = hazeState,
        modifier = modifier
            .fillMaxWidth()
            .testTag("reader_sync_offset_bar")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Tune,
                    contentDescription = null,
                    tint = colors.primaryAccent,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = stringResource(R.string.sync_offset_bar_title),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.proseColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Surface(
                    shape = CircleShape,
                    color = if (syncOffsetMs != 0L) {
                        colors.primaryAccent.copy(alpha = 0.20f)
                    } else {
                        colors.proseColor.copy(alpha = 0.08f)
                    },
                    border = BorderStroke(
                        1.dp,
                        if (syncOffsetMs != 0L) colors.primaryAccent.copy(alpha = 0.50f)
                        else colors.proseColor.copy(alpha = 0.16f)
                    )
                ) {
                    Text(
                        text = offsetLabel,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (syncOffsetMs != 0L) colors.primaryAccent else colors.proseColor,
                        modifier = Modifier
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                            .testTag("sync_offset_value_badge")
                    )
                }
                if (syncOffsetMs != 0L) {
                    TextButton(
                        onClick = onResetOffsetMs,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("sync_offset_reset_button")
                    ) {
                        Text(
                            text = stringResource(R.string.sync_offset_reset),
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.secondaryAccent,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
                IconButton(
                    onClick = onClose,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("sync_offset_close_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.close),
                        tint = colors.spokenProseColor,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Text(
                text = hintText,
                style = MaterialTheme.typography.labelSmall,
                color = colors.spokenProseColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val stepButtons = listOf(
                    Triple(-500L, R.string.sync_offset_step_minus_half, "minus_500"),
                    Triple(-100L, R.string.sync_offset_step_minus_tenth, "minus_100"),
                    Triple(100L, R.string.sync_offset_step_plus_tenth, "plus_100"),
                    Triple(500L, R.string.sync_offset_step_plus_half, "plus_500")
                )
                stepButtons.forEach { (deltaMs, labelRes, tagSuffix) ->
                    val buttonCd = if (deltaMs < 0L) decreaseCd else increaseCd
                    Surface(
                        shape = CircleShape,
                        color = if (deltaMs > 0L) {
                            colors.primaryAccent.copy(alpha = 0.14f)
                        } else {
                            colors.proseColor.copy(alpha = 0.08f)
                        },
                        border = BorderStroke(
                            1.dp,
                            if (deltaMs > 0L) colors.primaryAccent.copy(alpha = 0.42f)
                            else colors.proseColor.copy(alpha = 0.16f)
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .clip(CircleShape)
                            .clickable { onAdjustOffsetMs(deltaMs) }
                            .semantics { contentDescription = buttonCd }
                            .testTag("sync_offset_$tagSuffix")
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 10.dp)
                        ) {
                            Text(
                                text = stringResource(labelRes),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = if (deltaMs > 0L) colors.primaryAccent else colors.proseColor,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            Slider(
                value = syncOffsetMs.toFloat(),
                onValueChange = { raw ->
                    val snapped = (raw / 100f).roundToLong() * 100L
                    onSetOffsetMs(snapped)
                },
                valueRange = AudioSyncEngine.MIN_SYNC_OFFSET_MS.toFloat()..AudioSyncEngine.MAX_SYNC_OFFSET_MS.toFloat(),
                colors = SliderDefaults.colors(
                    thumbColor = colors.secondaryAccent,
                    activeTrackColor = colors.primaryAccent,
                    inactiveTrackColor = colors.proseColor.copy(alpha = 0.22f)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics { contentDescription = sliderCd }
                    .testTag("sync_offset_slider")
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
    isBuffering: Boolean = false,
    hasAudio: Boolean,
    isSpeechMode: Boolean,
    syncOffsetMs: Long,
    isSyncOffsetBarVisible: Boolean,
    activeVoiceLabel: String,
    playbackSpeed: Float,
    sleepTimer: SleepTimerState,
    bookmarkCount: Int,
    isTtsDisabled: Boolean,
    attachState: AttachAudioState,
    colors: ReaderVisualColors,
    hazeState: HazeState,
    onSeekMs: (Long) -> Unit,
    onSkipBack: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipForward: () -> Unit,
    onSelectSpeed: (Float) -> Unit,
    onOpenVoices: () -> Unit,
    onOpenAudioSync: () -> Unit,
    onToggleSyncOffsetBar: () -> Unit,
    onOpenSleep: () -> Unit,
    onOpenBookmarks: () -> Unit,
    modifier: Modifier = Modifier
) {
    val activeLocale = LocalActiveLocale.current
    val safeDuration = durationMs.coerceAtLeast(1L)
    val progress = (currentMs.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f)
    val voicesCd = stringResource(R.string.reader_voices_cd)
    val audioSyncCd = stringResource(R.string.audio_sync_button_cd)
    val syncOffsetCd = stringResource(R.string.sync_offset_button_cd)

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
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = formatDurationMs(currentMs, activeLocale),
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.secondaryAccent
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (isTtsDisabled) {
                        val isSyncRunning = attachState is AttachAudioState.Running
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(CircleShape)
                                .clickable(onClick = onOpenAudioSync)
                                .semantics { contentDescription = audioSyncCd }
                                .testTag("reader_audio_sync_button")
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = if (isSyncRunning) {
                                    colors.primaryAccent.copy(alpha = 0.18f)
                                } else {
                                    colors.proseColor.copy(alpha = 0.08f)
                                },
                                border = BorderStroke(
                                    1.dp,
                                    if (isSyncRunning) colors.primaryAccent.copy(alpha = 0.55f)
                                    else colors.proseColor.copy(alpha = 0.16f)
                                )
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    if (isSyncRunning) {
                                        CircularProgressIndicator(
                                            color = colors.primaryAccent,
                                            strokeWidth = 1.8.dp,
                                            modifier = Modifier.size(12.dp)
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Rounded.Sync,
                                            contentDescription = null,
                                            tint = colors.primaryAccent,
                                            modifier = Modifier.size(13.dp)
                                        )
                                    }
                                    Text(
                                        text = stringResource(R.string.audio_sync_button_label),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Medium,
                                        color = colors.proseColor,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.widthIn(max = 112.dp)
                                    )
                                }
                            }
                        }
                    } else {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(CircleShape)
                                .clickable(onClick = onOpenVoices)
                                .semantics { contentDescription = voicesCd }
                                .testTag("reader_voices_button")
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = if (isSpeechMode) {
                                    colors.primaryAccent.copy(alpha = 0.16f)
                                } else {
                                    colors.proseColor.copy(alpha = 0.08f)
                                },
                                border = BorderStroke(
                                    1.dp,
                                    if (isSpeechMode) colors.primaryAccent.copy(alpha = 0.45f)
                                    else colors.proseColor.copy(alpha = 0.16f)
                                )
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.RecordVoiceOver,
                                        contentDescription = null,
                                        tint = if (isSpeechMode) colors.primaryAccent else colors.secondaryAccent,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text(
                                        text = if (isSpeechMode) {
                                            activeVoiceLabel
                                        } else {
                                            stringResource(R.string.speech_button_label)
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Medium,
                                        color = colors.proseColor,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.widthIn(max = 112.dp)
                                    )
                                }
                            }
                        }
                    }

                    if (hasAudio && !isSpeechMode) {
                        val isActiveOffset = isSyncOffsetBarVisible || syncOffsetMs != 0L
                        val chipLabel = if (syncOffsetMs != 0L) {
                            formatSyncOffsetSeconds(syncOffsetMs, activeLocale)
                        } else {
                            stringResource(R.string.sync_offset_button_label)
                        }
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(CircleShape)
                                .clickable(onClick = onToggleSyncOffsetBar)
                                .semantics { contentDescription = syncOffsetCd }
                                .testTag("reader_sync_offset_button")
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = if (isActiveOffset) {
                                    colors.primaryAccent.copy(alpha = 0.18f)
                                } else {
                                    colors.proseColor.copy(alpha = 0.08f)
                                },
                                border = BorderStroke(
                                    1.dp,
                                    if (isActiveOffset) colors.primaryAccent.copy(alpha = 0.55f)
                                    else colors.proseColor.copy(alpha = 0.16f)
                                )
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Tune,
                                        contentDescription = null,
                                        tint = if (isActiveOffset) colors.primaryAccent else colors.secondaryAccent,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text(
                                        text = chipLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = if (isActiveOffset) FontWeight.SemiBold else FontWeight.Medium,
                                        color = if (isActiveOffset) colors.primaryAccent else colors.proseColor,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }

                Text(
                    text = formatDurationMs(durationMs, activeLocale),
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.spokenProseColor
                )
            }

            // Evenly Distributed Symmetrical Transport Row (Play/Pause strictly centered)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.Center
                ) {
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

                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.Center
                ) {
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
                }

                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    // Luminous Sunset Gradient Play/Pause Medallion
                    LiquidGradientButtonBox(
                        onClick = onTogglePlayPause,
                        modifier = Modifier
                            .size(58.dp)
                            .testTag("reader_play_pause_button")
                    ) {
                        if (isSpeechMode && isBuffering) {
                            CircularProgressIndicator(
                                color = Color.White,
                                strokeWidth = 2.6.dp,
                                modifier = Modifier
                                    .align(Alignment.Center)
                                    .size(26.dp)
                            )
                        } else {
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
                    }
                }

                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.Center
                ) {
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
                }

                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    IconButton(
                        onClick = onOpenSleep,
                        modifier = Modifier.testTag("reader_sleep_button")
                    ) {
                        if (sleepTimer.isActive && sleepTimer.remainingSeconds > 0) {
                            Text(
                                text = formatSecondsCountdown(sleepTimer.remainingSeconds, activeLocale),
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.secondaryAccent,
                                maxLines = 1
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
    0.5f to "0_5x",
    1.0f to "1x",
    1.5f to "1_5x",
    2.0f to "2x"
)

@Composable
private fun PlaybackSpeedToggleBar(
    currentSpeed: Float,
    colors: ReaderVisualColors,
    onSelectSpeed: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val activeLocale = LocalActiveLocale.current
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
        QuickPlaybackSpeedSteps.forEach { (speed, tagSlug) ->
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
            val label = formatPlaybackSpeed(speed, activeLocale)
            val optionCd = stringResource(R.string.reader_speed_option_cd, label)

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
    activeVoiceLabel: String,
    isPersianTtsUnavailable: Boolean,
    isTtsDisabled: Boolean = false,
    colors: ReaderVisualColors,
    hazeState: HazeState,
    onStartSpeech: () -> Unit,
    onOpenVoices: () -> Unit,
    onAttachAudio: () -> Unit,
    onCancelSync: () -> Unit = {},
    onDismissError: () -> Unit,
    onOpenAiSettings: () -> Unit = {},
    onOpenBookmarks: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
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
                    val activeLocale = LocalActiveLocale.current
                    val showChunkProgress =
                        (attachState.stage == TranscriptionStage.TRANSCRIBING ||
                            attachState.stage == TranscriptionStage.AUDITING) &&
                            attachState.totalChunks > 1
                    val stageText = when {
                        attachState.stage == TranscriptionStage.AUDITING && attachState.totalChunks > 1 -> stringResource(
                            R.string.import_status_auditing_progress,
                            formatLocalizedNumber(
                                (attachState.completedChunks + 1).coerceAtMost(attachState.totalChunks),
                                activeLocale
                            ),
                            formatLocalizedNumber(attachState.totalChunks, activeLocale)
                        )
                        attachState.stage == TranscriptionStage.AUDITING -> stringResource(R.string.import_status_auditing)
                        showChunkProgress -> stringResource(
                            R.string.import_status_transcribing_progress,
                            formatLocalizedNumber(
                                (attachState.completedChunks + 1).coerceAtMost(attachState.totalChunks),
                                activeLocale
                            ),
                            formatLocalizedNumber(attachState.totalChunks, activeLocale)
                        )
                        attachState.stage == TranscriptionStage.PREPARING -> stringResource(R.string.import_status_preparing)
                        attachState.stage == TranscriptionStage.UPLOADING -> stringResource(R.string.import_status_uploading)
                        attachState.stage == TranscriptionStage.TRANSCRIBING -> stringResource(R.string.import_status_transcribing)
                        else -> stringResource(R.string.import_status_saving)
                    }
                    val etaText = remember(
                        attachState.estimatedRemainingMs,
                        attachState.estimatedFinishTimeMs,
                        activeLocale
                    ) {
                        TranscriptionNotificationHelper.formatEstimatedFinishText(
                            localizedContext = context,
                            locale = activeLocale,
                            estimatedRemainingMs = attachState.estimatedRemainingMs,
                            estimatedFinishTimeMs = attachState.estimatedFinishTimeMs
                        )
                    }
                    val progressFraction = TranscriptionEtaEstimator.computeProgressFraction(
                        stage = attachState.stage,
                        completedChunks = attachState.completedChunks,
                        totalChunks = attachState.totalChunks,
                        isRetranscribeMode = attachState.isRetranscribeMode
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator(
                            color = colors.primaryAccent,
                            strokeWidth = 2.5.dp,
                            modifier = Modifier.size(18.dp)
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = stageText,
                                style = MaterialTheme.typography.titleSmall,
                                color = colors.proseColor
                            )
                            if (!etaText.isNullOrBlank()) {
                                Text(
                                    text = etaText,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.primaryAccent
                                )
                            }
                        }
                        if (attachState.stage != TranscriptionStage.SAVING) {
                            TextButton(
                                onClick = onCancelSync,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("silent_attach_cancel_button")
                            ) {
                                Text(
                                    text = stringResource(R.string.import_cancel_transcription),
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                    if (progressFraction != null) {
                        LinearProgressIndicator(
                            progress = { progressFraction },
                            color = colors.primaryAccent,
                            trackColor = colors.proseColor.copy(alpha = 0.14f),
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else {
                        LinearProgressIndicator(
                            color = colors.primaryAccent,
                            trackColor = colors.proseColor.copy(alpha = 0.14f),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    Text(
                        text = stringResource(R.string.import_background_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.spokenProseColor
                    )
                }

                is AttachAudioState.Error -> {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = attachState.message.asString(),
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
                        if (attachState.isMissingApiKey) {
                            TextButton(
                                onClick = onOpenAiSettings,
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                modifier = Modifier.testTag("silent_attach_configure_key_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Key,
                                    contentDescription = null,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(stringResource(R.string.ai_api_key_configure_cta))
                            }
                        }
                    }
                }

                AttachAudioState.Idle -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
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
                            if (!isTtsDisabled) {
                                Text(
                                    text = activeVoiceLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.secondaryAccent,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        if (!isTtsDisabled) {
                            Surface(
                                shape = CircleShape,
                                color = colors.proseColor.copy(alpha = 0.08f),
                                border = BorderStroke(1.dp, colors.proseColor.copy(alpha = 0.16f)),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(CircleShape)
                                    .clickable(onClick = onOpenVoices)
                                    .testTag("silent_voices_button")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.RecordVoiceOver,
                                        contentDescription = null,
                                        tint = colors.secondaryAccent,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = stringResource(R.string.speech_button_label),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = colors.proseColor,
                                        maxLines = 1
                                    )
                                }
                            }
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
                    }

                    if (isPersianTtsUnavailable && !isTtsDisabled) {
                        val warnColor = Color(0xFFF59E0B)
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = warnColor.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, warnColor.copy(alpha = 0.42f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("silent_persian_tts_notice")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(7.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.WarningAmber,
                                    contentDescription = null,
                                    tint = warnColor,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = stringResource(R.string.speech_persian_unavailable_default_msg),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.proseColor,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (!isTtsDisabled) {
                            LiquidGradientButtonBox(
                                onClick = onStartSpeech,
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .testTag("reader_start_speech_button")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.PlayArrow,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(5.dp))
                                    Text(
                                        text = stringResource(R.string.speech_listen_action),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }

                        Surface(
                            shape = CircleShape,
                            color = colors.proseColor.copy(alpha = 0.08f),
                            border = BorderStroke(1.dp, colors.proseColor.copy(alpha = 0.18f)),
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .clip(CircleShape)
                                .clickable(onClick = onAttachAudio)
                                .testTag("reader_attach_audio_button")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AudioFile,
                                    contentDescription = null,
                                    tint = colors.primaryAccent,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(5.dp))
                                Text(
                                    text = stringResource(R.string.reader_attach_audio_action),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = colors.proseColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
