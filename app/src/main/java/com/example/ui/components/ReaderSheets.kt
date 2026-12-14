package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.BlurOn
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.BorderColor
import androidx.compose.material.icons.rounded.BrightnessAuto
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.CropFree
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FormatColorText
import androidx.compose.material.icons.rounded.FormatQuote
import androidx.compose.material.icons.rounded.FormatSize
import androidx.compose.material.icons.rounded.FormatUnderlined
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.HighlightOff
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Label
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.RoundedCorner
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.ShortText
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.Waves
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.isSpecified
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.local.SavedPassageEntity
import com.example.data.preferences.AppAppearanceMode
import com.example.data.preferences.AppLanguage
import com.example.data.preferences.AppThemePalette
import com.example.data.preferences.CadenceHapticMode
import com.example.data.preferences.GeminiModelOption
import com.example.data.preferences.NarrationTempoPresets
import com.example.data.preferences.ReaderHighlightStyle
import com.example.data.preferences.ReaderHighlightTheme
import com.example.data.preferences.ReaderThemeMode
import com.example.data.preferences.UserPreferences
import com.example.ui.theme.AppThemeSpec
import com.example.ui.theme.LocalActiveLocale
import com.example.ui.theme.LocalAppThemeSpec
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.ParchmentReaderBg
import com.example.ui.theme.ParchmentReaderInk
import com.example.ui.theme.PearlReaderBg
import com.example.ui.theme.PearlReaderInk
import com.example.ui.theme.SunsetReaderInk
import com.example.ui.theme.appThemeSpecFor
import com.example.ui.theme.highlightThemeSwatchColors
import com.example.ui.theme.parseHexColorOrNull
import com.example.ui.theme.readerVisualColorsFor
import com.example.util.asString
import kotlin.math.roundToInt
import com.example.viewmodel.AiCompanionAction
import com.example.viewmodel.AiCompanionState
import com.example.viewmodel.SleepTimerOption
import com.example.viewmodel.SleepTimerState
import com.example.viewmodel.WordExplainState
import com.example.viewmodel.WordPopoverState
import dev.chrisbanes.haze.HazeState

/**
 * Floating Frosted Glass Selection & Word Popover Card triggered on long-press / drag selection.
 * Offers fine range refinement (-/+ word, Sentence, Paragraph), Copy, Instant Highlight,
 * Add Note, Share, Audio Jump, Bookmark, and inline streaming Gemini AI Explain.
 */
@Composable
fun FloatingWordPopoverCard(
    popover: WordPopoverState,
    totalWords: Int,
    hasAudio: Boolean,
    hasAudioFile: Boolean = hasAudio,
    isPreviewingClip: Boolean = false,
    isTtsDisabled: Boolean = false,
    isDarkSurface: Boolean,
    isSelectionAlreadyHighlighted: Boolean = false,
    hasHighlightedInSelection: Boolean = false,
    hazeState: HazeState? = null,
    onJumpHere: () -> Unit,
    onReadAloudFromHere: () -> Unit = {},
    onPlayAudioClip: () -> Unit = {},
    onEditWords: (String) -> Unit = {},
    onExplainWithAi: () -> Unit,
    onCopy: () -> Unit,
    onQuickHighlight: () -> Unit,
    onRemoveHighlight: () -> Unit = {},
    onClipWithNote: () -> Unit,
    onShare: () -> Unit,
    onBookmark: () -> Unit,
    onToggleSentence: () -> Unit,
    onToggleParagraph: () -> Unit,
    onExpandStart: () -> Unit,
    onShrinkStart: () -> Unit,
    onShrinkEnd: () -> Unit,
    onExpandEnd: () -> Unit,
    onCopyAiExplanation: (String) -> Unit,
    onOpenAiSettings: () -> Unit = {},
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val themeSpec = LocalAppThemeSpec.current
    val surfaceSpec = appThemeSpecFor(themeSpec.palette, isDark = isDarkSurface)
    val activeLocale = LocalActiveLocale.current
    var isEditing by remember(popover.startWordIndex, popover.endWordIndex, popover.selectedText) {
        mutableStateOf(false)
    }
    var editDraft by remember(popover.startWordIndex, popover.endWordIndex, popover.selectedText) {
        mutableStateOf(popover.selectedText)
    }

    FrostedGlassSurface(
        shape = RoundedCornerShape(26.dp),
        style = FrostedGlassDefaults.readerChrome(
            isDark = isDarkSurface,
            accentBorderTint = surfaceSpec.tertiary,
            themeSpec = surfaceSpec
        ),
        hazeState = hazeState,
        modifier = modifier
            .fillMaxWidth()
            .testTag("floating_word_popover")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 15.dp, vertical = 13.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Header: Selection count + timestamp + Sentence/Paragraph scope pills + Close
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(
                            Brush.horizontalGradient(listOf(surfaceSpec.meshOrb2, surfaceSpec.primary))
                        )
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    val countLabel = if (popover.wordCount <= 1) {
                        stringResource(R.string.popover_single_word)
                    } else {
                        stringResource(
                            R.string.popover_words_count,
                            formatLocalizedNumber(popover.wordCount, activeLocale)
                        )
                    }
                    Text(
                        text = countLabel,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White,
                        maxLines = 1
                    )
                }

                if (hasAudio && popover.startTimestampMs > 0L) {
                    Text(
                        text = formatDurationMs(popover.startTimestampMs, activeLocale),
                        style = MaterialTheme.typography.labelSmall,
                        color = surfaceSpec.secondary
                    )
                }

                Spacer(Modifier.weight(1f))

                SelectionScopeChip(
                    label = stringResource(R.string.popover_sentence),
                    selected = popover.isFullSentenceSelected,
                    surfaceSpec = surfaceSpec,
                    onClick = onToggleSentence,
                    testTag = "popover_scope_sentence"
                )
                SelectionScopeChip(
                    label = stringResource(R.string.popover_paragraph),
                    selected = popover.isParagraphSelected,
                    surfaceSpec = surfaceSpec,
                    onClick = onToggleParagraph,
                    testTag = "popover_scope_paragraph"
                )

                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .size(34.dp)
                        .testTag("word_popover_close")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.close),
                        tint = surfaceSpec.textSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            // Selected Text Excerpt Preview + Dual Start/End Boundary Refinement Controls
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(surfaceSpec.innerSurface)
                    .border(1.dp, surfaceSpec.innerBorder, RoundedCornerShape(16.dp))
                    .padding(horizontal = 10.dp, vertical = 9.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "“${popover.selectedText}”",
                    style = MaterialTheme.typography.bodySmall.copy(textDirection = TextDirection.Content),
                    fontWeight = FontWeight.Medium,
                    color = surfaceSpec.textPrimary,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth()
                )

                val canExpandStart = popover.startWordIndex > 0
                val canShrink = popover.wordCount > 1
                val canExpandEnd = totalWords <= 0 || popover.endWordIndex < totalWords - 1

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        BoundaryAdjustPill(
                            label = stringResource(R.string.popover_prev_word),
                            contentDesc = stringResource(R.string.popover_expand_start_cd),
                            enabled = canExpandStart,
                            accentTint = surfaceSpec.primary,
                            surfaceSpec = surfaceSpec,
                            onClick = onExpandStart,
                            testTag = "popover_expand_start"
                        )
                        BoundaryIconPill(
                            icon = Icons.Rounded.Remove,
                            contentDesc = stringResource(R.string.popover_shrink_start_cd),
                            enabled = canShrink,
                            surfaceSpec = surfaceSpec,
                            onClick = onShrinkStart,
                            testTag = "popover_shrink_start"
                        )
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        BoundaryIconPill(
                            icon = Icons.Rounded.Remove,
                            contentDesc = stringResource(R.string.popover_shrink_end_cd),
                            enabled = canShrink,
                            surfaceSpec = surfaceSpec,
                            onClick = onShrinkEnd,
                            testTag = "popover_shrink_end"
                        )
                        BoundaryAdjustPill(
                            label = stringResource(R.string.popover_next_word),
                            contentDesc = stringResource(R.string.popover_expand_end_cd),
                            enabled = canExpandEnd,
                            accentTint = surfaceSpec.primary,
                            surfaceSpec = surfaceSpec,
                            onClick = onExpandEnd,
                            testTag = "popover_expand_end"
                        )
                    }
                }
            }

            // Primary 4 Quick Frosted Action Pills
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                PopoverActionPill(
                    label = stringResource(R.string.popover_ai_explain),
                    icon = Icons.Rounded.AutoAwesome,
                    tint = surfaceSpec.tertiary,
                    surfaceSpec = surfaceSpec,
                    onClick = onExplainWithAi,
                    testTag = "popover_action_ai",
                    modifier = Modifier.weight(1f)
                )
                PopoverActionPill(
                    label = stringResource(R.string.popover_copy),
                    icon = Icons.Rounded.ContentCopy,
                    tint = surfaceSpec.textPrimary,
                    surfaceSpec = surfaceSpec,
                    onClick = onCopy,
                    testTag = "popover_action_copy",
                    modifier = Modifier.weight(1f)
                )
                PopoverActionPill(
                    label = stringResource(
                        if (isSelectionAlreadyHighlighted) R.string.popover_already_highlighted
                        else R.string.popover_highlight
                    ),
                    icon = if (isSelectionAlreadyHighlighted) Icons.Rounded.Check else Icons.Rounded.BorderColor,
                    tint = if (isSelectionAlreadyHighlighted) surfaceSpec.textSecondary.copy(alpha = 0.65f) else surfaceSpec.primary,
                    surfaceSpec = surfaceSpec,
                    enabled = !isSelectionAlreadyHighlighted,
                    onClick = onQuickHighlight,
                    testTag = "popover_action_highlight",
                    modifier = Modifier.weight(1f)
                )
                if (hasAudio) {
                    PopoverActionPill(
                        label = stringResource(R.string.popover_jump),
                        icon = Icons.Rounded.GraphicEq,
                        tint = surfaceSpec.secondary,
                        surfaceSpec = surfaceSpec,
                        onClick = onJumpHere,
                        testTag = "popover_action_jump",
                        modifier = Modifier.weight(1f)
                    )
                } else {
                    PopoverActionPill(
                        label = stringResource(R.string.popover_mark),
                        icon = Icons.Rounded.BookmarkAdd,
                        tint = surfaceSpec.secondary,
                        surfaceSpec = surfaceSpec,
                        onClick = onBookmark,
                        testTag = "popover_action_mark",
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Secondary Utility Strip (Remove Highlight if highlighted, Add Note, Share, Bookmark if audio)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (hasHighlightedInSelection) {
                    SecondaryPopoverChip(
                        label = stringResource(R.string.popover_remove_highlight),
                        icon = Icons.Rounded.HighlightOff,
                        tint = MaterialTheme.colorScheme.error,
                        surfaceSpec = surfaceSpec,
                        onClick = onRemoveHighlight,
                        testTag = "popover_action_remove_highlight"
                    )
                }
                SecondaryPopoverChip(
                    label = stringResource(R.string.popover_edit),
                    icon = Icons.Rounded.Edit,
                    tint = if (isEditing) surfaceSpec.tertiary else surfaceSpec.primary,
                    surfaceSpec = surfaceSpec,
                    onClick = {
                        isEditing = !isEditing
                        if (isEditing) {
                            editDraft = popover.selectedText
                        }
                    },
                    testTag = "popover_action_edit"
                )
                SecondaryPopoverChip(
                    label = stringResource(R.string.popover_note),
                    icon = Icons.Rounded.EditNote,
                    tint = surfaceSpec.primary,
                    surfaceSpec = surfaceSpec,
                    onClick = onClipWithNote,
                    testTag = "popover_action_clip"
                )
                SecondaryPopoverChip(
                    label = stringResource(R.string.popover_share),
                    icon = Icons.Rounded.Share,
                    tint = surfaceSpec.secondary,
                    surfaceSpec = surfaceSpec,
                    onClick = onShare,
                    testTag = "popover_action_share"
                )
                if (hasAudio || isTtsDisabled) {
                    SecondaryPopoverChip(
                        label = stringResource(R.string.popover_mark),
                        icon = Icons.Rounded.BookmarkAdd,
                        tint = surfaceSpec.textPrimary,
                        surfaceSpec = surfaceSpec,
                        onClick = onBookmark,
                        testTag = "popover_action_mark"
                    )
                } else {
                    SecondaryPopoverChip(
                        label = stringResource(R.string.popover_read_from_here),
                        icon = Icons.Rounded.RecordVoiceOver,
                        tint = surfaceSpec.secondary,
                        surfaceSpec = surfaceSpec,
                        onClick = onReadAloudFromHere,
                        testTag = "popover_action_read_aloud"
                    )
                }
            }

            // Inline Transcript Word Editor + Audio Snippet Replay
            AnimatedVisibility(visible = isEditing) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(surfaceSpec.innerSurface)
                        .border(1.dp, surfaceSpec.innerBorder, RoundedCornerShape(16.dp))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = stringResource(R.string.popover_edit_title),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = surfaceSpec.textPrimary
                        )
                        if (hasAudioFile && popover.endTimestampMs > 0L) {
                            Surface(
                                shape = CircleShape,
                                color = if (isPreviewingClip) surfaceSpec.secondary.copy(alpha = 0.22f)
                                else surfaceSpec.primary.copy(alpha = 0.14f),
                                border = BorderStroke(
                                    1.dp,
                                    if (isPreviewingClip) surfaceSpec.secondary.copy(alpha = 0.55f)
                                    else surfaceSpec.primary.copy(alpha = 0.45f)
                                ),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(CircleShape)
                                    .clickable(onClick = onPlayAudioClip)
                                    .testTag("popover_edit_play_clip")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = if (isPreviewingClip) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                                        contentDescription = null,
                                        tint = if (isPreviewingClip) surfaceSpec.secondary else surfaceSpec.primary,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = stringResource(
                                            if (isPreviewingClip) R.string.popover_edit_stop_clip
                                            else R.string.popover_edit_play_clip
                                        ),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (isPreviewingClip) surfaceSpec.secondary else surfaceSpec.primary
                                    )
                                }
                            }
                        }
                    }

                    OutlinedTextField(
                        value = editDraft,
                        onValueChange = { editDraft = it },
                        placeholder = {
                            Text(
                                text = stringResource(R.string.popover_edit_placeholder),
                                color = surfaceSpec.textSecondary
                            )
                        },
                        textStyle = MaterialTheme.typography.bodyMedium.copy(
                            textDirection = TextDirection.Content,
                            color = surfaceSpec.textPrimary
                        ),
                        minLines = 1,
                        maxLines = 4,
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = surfaceSpec.primary,
                            unfocusedBorderColor = surfaceSpec.innerBorder,
                            focusedTextColor = surfaceSpec.textPrimary,
                            unfocusedTextColor = surfaceSpec.textPrimary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("popover_edit_input")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(
                            onClick = { isEditing = false },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("popover_edit_cancel")
                        ) {
                            Text(
                                text = stringResource(R.string.cancel),
                                color = surfaceSpec.textSecondary
                            )
                        }
                        Spacer(Modifier.width(6.dp))
                        val canSave = editDraft.trim().isNotEmpty() &&
                            editDraft.trim() != popover.selectedText.trim()
                        FilledTonalButton(
                            onClick = {
                                isEditing = false
                                onEditWords(editDraft)
                            },
                            enabled = canSave,
                            shape = CircleShape,
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = surfaceSpec.primary.copy(alpha = 0.22f),
                                contentColor = surfaceSpec.primary
                            ),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("popover_edit_save")
                        ) {
                            Text(
                                text = stringResource(R.string.popover_edit_save),
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }

            // Inline Streaming Gemini Explanation Area
            AnimatedVisibility(visible = popover.explainState !is WordExplainState.Idle) {
                when (val ex = popover.explainState) {
                    WordExplainState.Idle -> Unit
                    WordExplainState.Loading -> {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(surfaceSpec.innerSurface)
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CircularProgressIndicator(
                                color = surfaceSpec.tertiary,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = stringResource(R.string.ai_thinking),
                                style = MaterialTheme.typography.bodySmall,
                                color = surfaceSpec.textSecondary
                            )
                        }
                    }

                    is WordExplainState.Streaming -> {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 165.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(surfaceSpec.innerSurface)
                                .verticalScroll(rememberScrollState())
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.popover_gemini_explain_badge),
                                style = MaterialTheme.typography.labelSmall,
                                color = surfaceSpec.tertiary
                            )
                            Text(
                                text = ex.text,
                                style = MaterialTheme.typography.bodySmall.copy(textDirection = TextDirection.Content),
                                color = surfaceSpec.textPrimary
                            )
                        }
                    }

                    is WordExplainState.Success -> {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 165.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(surfaceSpec.innerSurface)
                                .verticalScroll(rememberScrollState())
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = stringResource(R.string.popover_gemini_explain_badge),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = surfaceSpec.secondary
                                )
                                IconButton(
                                    onClick = { onCopyAiExplanation(ex.text) },
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.ContentCopy,
                                        contentDescription = stringResource(R.string.popover_copy_ai_cd),
                                        tint = surfaceSpec.textSecondary,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }
                            Text(
                                text = ex.text,
                                style = MaterialTheme.typography.bodySmall.copy(textDirection = TextDirection.Content),
                                color = surfaceSpec.textPrimary
                            )
                        }
                    }

                    is WordExplainState.Error -> {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(MaterialTheme.colorScheme.errorContainer)
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ErrorOutline,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = ex.message.asString(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            if (ex.isMissingApiKey) {
                                TextButton(
                                    onClick = onOpenAiSettings,
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                    modifier = Modifier.testTag("popover_configure_api_key_button")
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
                }
            }
        }
    }
}

@Composable
private fun SelectionScopeChip(
    label: String,
    selected: Boolean,
    surfaceSpec: AppThemeSpec,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        shape = CircleShape,
        color = if (selected) surfaceSpec.primary.copy(alpha = 0.22f) else surfaceSpec.innerSurface,
        border = BorderStroke(
            width = 1.dp,
            color = if (selected) surfaceSpec.primary.copy(alpha = 0.72f) else surfaceSpec.innerBorder
        ),
        modifier = Modifier
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) surfaceSpec.primary else surfaceSpec.textSecondary,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
            maxLines = 1
        )
    }
}

@Composable
private fun BoundaryAdjustPill(
    label: String,
    contentDesc: String,
    enabled: Boolean,
    accentTint: Color,
    surfaceSpec: AppThemeSpec,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        shape = CircleShape,
        color = if (enabled) accentTint.copy(alpha = 0.14f) else surfaceSpec.innerSurface.copy(alpha = 0.45f),
        border = BorderStroke(
            width = 1.dp,
            color = if (enabled) accentTint.copy(alpha = 0.48f) else surfaceSpec.innerBorder.copy(alpha = 0.4f)
        ),
        modifier = Modifier
            .heightIn(min = 34.dp)
            .clip(CircleShape)
            .clickable(enabled = enabled, onClick = onClick)
            .semantics { contentDescription = contentDesc }
            .testTag(testTag)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = if (enabled) accentTint else surfaceSpec.textSecondary.copy(alpha = 0.35f),
                maxLines = 1
            )
        }
    }
}

@Composable
private fun BoundaryIconPill(
    icon: ImageVector,
    contentDesc: String,
    enabled: Boolean,
    surfaceSpec: AppThemeSpec,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        shape = CircleShape,
        color = if (enabled) surfaceSpec.innerSurface else surfaceSpec.innerSurface.copy(alpha = 0.45f),
        border = BorderStroke(
            width = 1.dp,
            color = if (enabled) surfaceSpec.innerBorder else surfaceSpec.innerBorder.copy(alpha = 0.4f)
        ),
        modifier = Modifier
            .size(width = 36.dp, height = 34.dp)
            .clip(CircleShape)
            .clickable(enabled = enabled, onClick = onClick)
            .semantics { contentDescription = contentDesc }
            .testTag(testTag)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (enabled) surfaceSpec.textPrimary else surfaceSpec.textSecondary.copy(alpha = 0.35f),
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

@Composable
private fun SecondaryPopoverChip(
    label: String,
    icon: ImageVector,
    tint: Color,
    surfaceSpec: AppThemeSpec,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        shape = CircleShape,
        color = surfaceSpec.innerSurface,
        border = BorderStroke(1.dp, surfaceSpec.innerBorder),
        modifier = Modifier
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(15.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = surfaceSpec.textPrimary,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun PopoverActionPill(
    label: String,
    icon: ImageVector,
    tint: Color,
    surfaceSpec: AppThemeSpec,
    onClick: () -> Unit,
    testTag: String,
    enabled: Boolean = true,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(16.dp))
            .background(
                if (enabled) surfaceSpec.innerSurface else surfaceSpec.innerSurface.copy(alpha = 0.55f)
            )
            .border(
                width = 1.dp,
                color = if (enabled) surfaceSpec.innerBorder else surfaceSpec.innerBorder.copy(alpha = 0.45f),
                shape = RoundedCornerShape(16.dp)
            )
            .clickable(enabled = enabled, onClick = onClick)
            .padding(vertical = 9.dp, horizontal = 4.dp)
            .testTag(testTag),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = tint,
            modifier = Modifier.size(18.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (enabled) surfaceSpec.textPrimary else surfaceSpec.textSecondary.copy(alpha = 0.65f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GeminiCompanionSheet(
    bookTitle: String,
    state: AiCompanionState,
    geminiApiKeySet: Boolean = false,
    currentModel: GeminiModelOption = GeminiModelOption.GEMINI_2_5_FLASH,
    onSelectModel: (GeminiModelOption) -> Unit = {},
    onOpenAiSettings: () -> Unit = {},
    onDismiss: () -> Unit,
    onRunAction: (AiCompanionAction, String) -> Unit
) {
    val themeSpec = LocalAppThemeSpec.current
    val isDark = LocalIsDarkTheme.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var questionText by remember { mutableStateOf("") }
    var lastAction by remember { mutableStateOf(AiCompanionAction.SUMMARY) }
    var lastQuestion by remember { mutableStateOf("") }
    var showModelPicker by remember { mutableStateOf(false) }

    CadenceModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = themeSpec.sheetBg,
        contentColor = MaterialTheme.colorScheme.onSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 22.dp, vertical = 8.dp)
                .padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(themeSpec.meshOrb2, themeSpec.primary, themeSpec.secondary)
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.ai_companion_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = bookTitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                FrostedGlassSurface(
                    shape = CircleShape,
                    style = FrostedGlassDefaults.pill(
                        accentBorderTint = if (showModelPicker) themeSpec.primary else themeSpec.tertiary
                    ),
                    useLocalHaze = false,
                    onClick = { showModelPicker = !showModelPicker },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("ai_companion_model_picker_toggle")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = currentModel.localizedShortName(),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = if (showModelPicker) themeSpec.primary else MaterialTheme.colorScheme.onSurface,
                            maxLines = 1
                        )
                        Icon(
                            imageVector = if (showModelPicker) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                            contentDescription = stringResource(R.string.ai_companion_model_picker_cd),
                            tint = if (showModelPicker) themeSpec.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }

                FrostedGlassSurface(
                    shape = CircleShape,
                    style = FrostedGlassDefaults.pill(
                        accentBorderTint = if (geminiApiKeySet) themeSpec.secondary else MaterialTheme.colorScheme.error
                    ),
                    useLocalHaze = false,
                    onClick = onOpenAiSettings,
                    modifier = Modifier
                        .size(40.dp)
                        .minimumInteractiveComponentSize()
                        .testTag("ai_companion_settings_button")
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxWidth().height(40.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.Key,
                            contentDescription = stringResource(R.string.ai_settings_button_cd),
                            tint = if (geminiApiKeySet) themeSpec.secondary else MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            AnimatedVisibility(visible = showModelPicker) {
                FrostedGlassSurface(
                    shape = RoundedCornerShape(20.dp),
                    style = FrostedGlassDefaults.elevatedCard(
                        isDark = isDark,
                        accentBorderTint = themeSpec.primary.copy(alpha = 0.55f)
                    ),
                    useLocalHaze = false,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ai_companion_model_picker_panel")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = stringResource(R.string.ai_companion_model_picker_title),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = stringResource(R.string.ai_companion_model_picker_subtitle),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        GeminiModelOption.entries.forEach { model ->
                            val selected = model == currentModel
                            val modelAccent = when (model) {
                                GeminiModelOption.GEMINI_2_5_FLASH -> themeSpec.primary
                                GeminiModelOption.GEMINI_2_5_FLASH_LITE -> themeSpec.secondary
                                GeminiModelOption.GEMINI_2_5_PRO -> themeSpec.tertiary
                                GeminiModelOption.GEMINI_2_0_FLASH -> themeSpec.secondary
                                GeminiModelOption.HYDROGEN -> themeSpec.meshOrb2
                                GeminiModelOption.FLASH_LITE -> themeSpec.primary
                            }
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (selected) modelAccent.copy(alpha = 0.14f) else themeSpec.innerSurface,
                                border = BorderStroke(
                                    1.dp,
                                    if (selected) modelAccent.copy(alpha = 0.65f) else themeSpec.innerBorder
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable {
                                        onSelectModel(model)
                                        showModelPicker = false
                                    }
                                    .testTag("ai_companion_model_${model.storageKey}")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = model.localizedDisplayName(),
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Surface(
                                                shape = CircleShape,
                                                color = modelAccent.copy(alpha = 0.16f),
                                                border = BorderStroke(1.dp, modelAccent.copy(alpha = 0.40f))
                                            ) {
                                                Text(
                                                    text = model.localizedTierLabel(),
                                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                                    fontWeight = FontWeight.Bold,
                                                    color = modelAccent,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                                )
                                            }
                                        }
                                        Text(
                                            text = "${model.modelId} • ${model.localizedDescription()}",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontFamily = FontFamily.Monospace
                                            ),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    if (selected) {
                                        Box(
                                            modifier = Modifier
                                                .size(22.dp)
                                                .clip(CircleShape)
                                                .background(modelAccent),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Check,
                                                contentDescription = stringResource(R.string.selected),
                                                tint = Color.White,
                                                modifier = Modifier.size(14.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val actions = listOf(
                    Triple(AiCompanionAction.SUMMARY, R.string.ai_action_summary, Icons.Rounded.ShortText),
                    Triple(AiCompanionAction.EXPLAIN_PASSAGE, R.string.ai_action_explain, Icons.Rounded.AutoAwesome),
                    Triple(AiCompanionAction.KEY_TAKEAWAYS, R.string.ai_action_takeaways, Icons.Rounded.Lightbulb)
                )
                actions.forEach { (action, labelRes, icon) ->
                    FrostedGlassSurface(
                        shape = CircleShape,
                        style = FrostedGlassDefaults.pill(accentBorderTint = themeSpec.tertiary),
                        useLocalHaze = false,
                        onClick = {
                            lastAction = action
                            lastQuestion = ""
                            onRunAction(action, "")
                        },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("ai_chip_${action.name.lowercase()}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = themeSpec.tertiary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = stringResource(labelRes),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            when (state) {
                AiCompanionState.Idle -> {
                    FrostedGlassSurface(
                        shape = RoundedCornerShape(20.dp),
                        style = FrostedGlassDefaults.card(),
                        useLocalHaze = false,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = stringResource(R.string.ai_companion_empty_hint),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }

                is AiCompanionState.Loading -> {
                    FrostedGlassSurface(
                        shape = RoundedCornerShape(20.dp),
                        style = FrostedGlassDefaults.elevatedCard(accentBorderTint = themeSpec.tertiary),
                        useLocalHaze = false,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ai_companion_loading")
                    ) {
                        Row(
                            modifier = Modifier.padding(18.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CircularProgressIndicator(
                                color = themeSpec.tertiary,
                                strokeWidth = 2.5.dp,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "${state.heading.asString()} — ${stringResource(R.string.ai_thinking)}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                is AiCompanionState.Streaming -> {
                    FrostedGlassSurface(
                        shape = RoundedCornerShape(20.dp),
                        style = FrostedGlassDefaults.elevatedCard(accentBorderTint = themeSpec.tertiary),
                        useLocalHaze = false,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 280.dp)
                            .testTag("ai_companion_streaming")
                    ) {
                        Column(
                            modifier = Modifier
                                .verticalScroll(rememberScrollState())
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = state.heading.asString().uppercase(LocalActiveLocale.current),
                                style = MaterialTheme.typography.labelSmall,
                                color = themeSpec.tertiary
                            )
                            Text(
                                text = state.text,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                is AiCompanionState.Success -> {
                    FrostedGlassSurface(
                        shape = RoundedCornerShape(20.dp),
                        style = FrostedGlassDefaults.elevatedCard(accentBorderTint = themeSpec.secondary),
                        useLocalHaze = false,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 280.dp)
                            .testTag("ai_companion_result")
                    ) {
                        Column(
                            modifier = Modifier
                                .verticalScroll(rememberScrollState())
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = state.heading.asString().uppercase(LocalActiveLocale.current),
                                style = MaterialTheme.typography.labelSmall,
                                color = themeSpec.secondary
                            )
                            Text(
                                text = state.text,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                is AiCompanionState.Error -> {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ai_companion_error")
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ErrorOutline,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = state.message.asString(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (state.isMissingApiKey) {
                                    TextButton(
                                        onClick = onOpenAiSettings,
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                        modifier = Modifier.testTag("ai_companion_configure_key_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Key,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Text(stringResource(R.string.ai_api_key_configure_cta))
                                    }
                                }
                                TextButton(
                                    onClick = { onRunAction(lastAction, lastQuestion) },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Refresh,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(stringResource(R.string.retry))
                                }
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = questionText,
                    onValueChange = { questionText = it },
                    placeholder = { Text(stringResource(R.string.ai_ask_placeholder)) },
                    singleLine = true,
                    shape = CircleShape,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = themeSpec.tertiary,
                        unfocusedBorderColor = themeSpec.innerBorder,
                        focusedContainerColor = themeSpec.innerSurface,
                        unfocusedContainerColor = themeSpec.innerSurface
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("ai_companion_question_input")
                )

                LiquidGradientButtonBox(
                    enabled = questionText.isNotBlank(),
                    onClick = {
                        val q = questionText.trim()
                        lastAction = AiCompanionAction.CUSTOM_QUESTION
                        lastQuestion = q
                        questionText = ""
                        onRunAction(AiCompanionAction.CUSTOM_QUESTION, q)
                    },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("ai_companion_send_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Send,
                        contentDescription = stringResource(R.string.ai_ask_send),
                        tint = Color.White,
                        modifier = Modifier
                            .align(Alignment.Center)
                            .size(20.dp)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlaybackSpeedSheet(
    currentSpeed: Float,
    onSelectSpeed: (Float) -> Unit,
    onDismiss: () -> Unit
) {
    val themeSpec = LocalAppThemeSpec.current
    val activeLocale = LocalActiveLocale.current
    val presets = NarrationTempoPresets
    CadenceModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = themeSpec.sheetBg,
        contentColor = MaterialTheme.colorScheme.onSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 10.dp)
                .padding(bottom = 22.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.reader_speed_title),
                        style = MaterialTheme.typography.titleLarge
                    )
                    Text(
                        text = stringResource(R.string.reader_speed_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(
                            Brush.horizontalGradient(
                                listOf(themeSpec.meshOrb2, themeSpec.primary, themeSpec.secondary)
                            )
                        )
                        .padding(horizontal = 14.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = formatPlaybackSpeed(currentSpeed, activeLocale),
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White
                    )
                }
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                presets.chunked(4).forEach { rowPresets ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        rowPresets.forEach { speed ->
                            val selected = kotlin.math.abs(currentSpeed - speed) < 0.03f
                            val label = formatPlaybackSpeed(speed, activeLocale)
                            val optionCd = stringResource(R.string.reader_speed_option_cd, label)
                            Surface(
                                shape = CircleShape,
                                color = if (selected) themeSpec.primary else themeSpec.innerSurface,
                                border = BorderStroke(
                                    width = if (selected) 1.5.dp else 1.dp,
                                    color = if (selected) themeSpec.secondary.copy(alpha = 0.7f) else themeSpec.innerBorder
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .clip(CircleShape)
                                    .clickable { onSelectSpeed(speed) }
                                    .semantics { contentDescription = optionCd }
                                    .testTag("speed_preset_${(speed * 100).toInt()}")
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 12.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AppThemePalette.localizedDisplayName(): String = when (this) {
    AppThemePalette.LIQUID_SUNSET -> stringResource(R.string.palette_liquid_sunset_name)
    AppThemePalette.AURORA_MINT -> stringResource(R.string.palette_aurora_mint_name)
    AppThemePalette.MIDNIGHT_OCEAN -> stringResource(R.string.palette_midnight_ocean_name)
    AppThemePalette.VELVET_ORCHID -> stringResource(R.string.palette_velvet_orchid_name)
    AppThemePalette.GOLDEN_AMBER -> stringResource(R.string.palette_golden_amber_name)
}

@Composable
fun AppThemePalette.localizedSubtitle(): String = when (this) {
    AppThemePalette.LIQUID_SUNSET -> stringResource(R.string.palette_liquid_sunset_sub)
    AppThemePalette.AURORA_MINT -> stringResource(R.string.palette_aurora_mint_sub)
    AppThemePalette.MIDNIGHT_OCEAN -> stringResource(R.string.palette_midnight_ocean_sub)
    AppThemePalette.VELVET_ORCHID -> stringResource(R.string.palette_velvet_orchid_sub)
    AppThemePalette.GOLDEN_AMBER -> stringResource(R.string.palette_golden_amber_sub)
}

@Composable
fun SleepTimerOption.localizedLabel(): String = when (this) {
    SleepTimerOption.OFF -> stringResource(R.string.sleep_opt_off)
    SleepTimerOption.MIN_5 -> stringResource(R.string.sleep_opt_5m)
    SleepTimerOption.MIN_15 -> stringResource(R.string.sleep_opt_15m)
    SleepTimerOption.MIN_30 -> stringResource(R.string.sleep_opt_30m)
    SleepTimerOption.MIN_45 -> stringResource(R.string.sleep_opt_45m)
    SleepTimerOption.END_OF_BOOK -> stringResource(R.string.sleep_opt_end)
}

@Composable
fun AppAppearanceModeSelectorSection(
    currentMode: AppAppearanceMode,
    onSelectMode: (AppAppearanceMode) -> Unit,
    modifier: Modifier = Modifier
) {
    val activeSpec = LocalAppThemeSpec.current
    val hintRes = when (currentMode) {
        AppAppearanceMode.DARK -> R.string.appearance_mode_dark_hint
        AppAppearanceMode.LIGHT -> R.string.appearance_mode_light_hint
        AppAppearanceMode.SYSTEM -> R.string.appearance_mode_system_hint
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = if (LocalIsDarkTheme.current) Icons.Rounded.DarkMode else Icons.Rounded.LightMode,
                contentDescription = null,
                tint = activeSpec.primary,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = stringResource(R.string.appearance_section_title),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val options = listOf(
                Triple(AppAppearanceMode.DARK, R.string.appearance_mode_dark, Icons.Rounded.DarkMode),
                Triple(AppAppearanceMode.LIGHT, R.string.appearance_mode_light, Icons.Rounded.LightMode),
                Triple(AppAppearanceMode.SYSTEM, R.string.appearance_mode_system, Icons.Rounded.BrightnessAuto)
            )
            options.forEach { (mode, labelRes, icon) ->
                val selected = currentMode == mode
                FrostedGlassSurface(
                    shape = RoundedCornerShape(14.dp),
                    style = FrostedGlassDefaults.card(
                        accentBorderTint = if (selected) activeSpec.primary else null
                    ),
                    useLocalHaze = false,
                    onClick = { onSelectMode(mode) },
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("appearance_mode_${mode.storageKey}")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 10.dp, horizontal = 6.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = if (selected) activeSpec.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = stringResource(labelRes),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = if (selected) activeSpec.primary else MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        Text(
            text = stringResource(hintRes),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
fun AppLanguageSelectorSection(
    currentLanguage: AppLanguage,
    onSelectLanguage: (AppLanguage) -> Unit,
    modifier: Modifier = Modifier
) {
    val activeSpec = LocalAppThemeSpec.current
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Language,
                contentDescription = null,
                tint = activeSpec.secondary,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = stringResource(R.string.language_section_title),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val options = listOf(
                AppLanguage.SYSTEM to R.string.language_system,
                AppLanguage.ENGLISH to R.string.language_english,
                AppLanguage.PERSIAN to R.string.language_persian
            )
            options.forEach { (lang, labelRes) ->
                val selected = currentLanguage == lang
                FrostedGlassSurface(
                    shape = RoundedCornerShape(14.dp),
                    style = FrostedGlassDefaults.card(
                        accentBorderTint = if (selected) activeSpec.secondary else null
                    ),
                    useLocalHaze = false,
                    onClick = { onSelectLanguage(lang) },
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("language_option_${lang.storageKey}")
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 10.dp, horizontal = 6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = stringResource(labelRes),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = if (selected) activeSpec.secondary else MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppearanceSheet(
    preferences: UserPreferences,
    onSelectTheme: (ReaderThemeMode) -> Unit,
    onSelectHighlightTheme: (ReaderHighlightTheme) -> Unit,
    onSelectHighlightStyle: (ReaderHighlightStyle) -> Unit,
    onHighlightCornerRadiusChange: (Float) -> Unit = {},
    onActiveWordScaleChange: (Float) -> Unit = {},
    onSelectCustomHighlightColor: (String) -> Unit,
    onSelectCustomHighlightTextColor: (String?) -> Unit,
    onFontSizeChange: (Float) -> Unit,
    onLineHeightChange: (Float) -> Unit,
    onAutoScrollChange: (Boolean) -> Unit,
    onSelectCadenceHapticMode: (CadenceHapticMode) -> Unit,
    activeVoiceLabel: String = "",
    showSpeechSettings: Boolean = true,
    onOpenSpeechSettings: () -> Unit = {},
    onDismiss: () -> Unit
) {
    val activeSpec = LocalAppThemeSpec.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    CadenceModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = activeSpec.sheetBg,
        contentColor = MaterialTheme.colorScheme.onSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 8.dp)
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Text(
                text = stringResource(R.string.reader_theme_title),
                style = MaterialTheme.typography.titleLarge
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                val darkSpec = appThemeSpecFor(preferences.appThemePalette, isDark = true)
                val themes = listOf(
                    Triple(ReaderThemeMode.DEEP_NIGHT, R.string.reader_theme_night, darkSpec.baseDark to SunsetReaderInk),
                    Triple(ReaderThemeMode.VIBRANT_LIGHT, R.string.reader_theme_light, PearlReaderBg to PearlReaderInk),
                    Triple(ReaderThemeMode.WARM_PAPER, R.string.reader_theme_paper, ParchmentReaderBg to ParchmentReaderInk)
                )
                themes.forEach { (mode, labelRes, palette) ->
                    val selected = preferences.themeMode == mode
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(18.dp))
                            .background(palette.first)
                            .border(
                                width = if (selected) 2.5.dp else 1.dp,
                                color = if (selected) activeSpec.primary else activeSpec.innerBorder,
                                shape = RoundedCornerShape(18.dp)
                            )
                            .clickable { onSelectTheme(mode) }
                            .padding(vertical = 14.dp, horizontal = 6.dp)
                            .testTag("theme_option_${mode.storageKey}"),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.reader_appearance_glyph),
                            style = MaterialTheme.typography.titleLarge,
                            color = palette.second
                        )
                        Text(
                            text = stringResource(labelRes),
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.second.copy(alpha = 0.85f),
                            maxLines = 1
                        )
                    }
                }
            }

            ActiveHighlightCustomizationSection(
                preferences = preferences,
                themeSpec = activeSpec,
                onSelectHighlightTheme = onSelectHighlightTheme,
                onSelectHighlightStyle = onSelectHighlightStyle,
                onHighlightCornerRadiusChange = onHighlightCornerRadiusChange,
                onActiveWordScaleChange = onActiveWordScaleChange,
                onSelectCustomHighlightColor = onSelectCustomHighlightColor,
                onSelectCustomHighlightTextColor = onSelectCustomHighlightTextColor
            )

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = stringResource(R.string.reader_font_size),
                        style = MaterialTheme.typography.labelLarge
                    )
                    val activeLocale = LocalActiveLocale.current
                    Text(
                        text = stringResource(
                            R.string.reader_font_size_pt,
                            formatLocalizedNumber(preferences.fontSizeSp.toInt(), activeLocale)
                        ),
                        style = MaterialTheme.typography.labelMedium,
                        color = activeSpec.secondary
                    )
                }
                Slider(
                    value = preferences.fontSizeSp,
                    onValueChange = onFontSizeChange,
                    valueRange = 16f..28f,
                    colors = SliderDefaults.colors(
                        thumbColor = activeSpec.secondary,
                        activeTrackColor = activeSpec.primary
                    ),
                    modifier = Modifier.testTag("font_size_slider")
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = stringResource(R.string.reader_line_spacing),
                        style = MaterialTheme.typography.labelLarge
                    )
                    Text(
                        text = formatLineSpacing(
                            preferences.lineHeightMultiplier,
                            LocalActiveLocale.current
                        ),
                        style = MaterialTheme.typography.labelMedium,
                        color = activeSpec.secondary
                    )
                }
                Slider(
                    value = preferences.lineHeightMultiplier,
                    onValueChange = onLineHeightChange,
                    valueRange = 1.3f..2.0f,
                    colors = SliderDefaults.colors(
                        thumbColor = activeSpec.secondary,
                        activeTrackColor = activeSpec.primary
                    ),
                    modifier = Modifier.testTag("line_spacing_slider")
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.reader_auto_scroll),
                    style = MaterialTheme.typography.titleSmall
                )
                Switch(
                    checked = preferences.autoScrollEnabled,
                    onCheckedChange = onAutoScrollChange,
                    modifier = Modifier.testTag("auto_scroll_switch")
                )
            }

            CadenceHapticsSelectorSection(
                currentMode = preferences.cadenceHapticMode,
                themeSpec = activeSpec,
                onSelectMode = onSelectCadenceHapticMode
            )

            if (showSpeechSettings) {
                FrostedGlassSurface(
                    shape = RoundedCornerShape(18.dp),
                    style = FrostedGlassDefaults.card(accentBorderTint = activeSpec.secondary.copy(alpha = 0.45f)),
                    useLocalHaze = false,
                    onClick = onOpenSpeechSettings,
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("appearance_speech_voice_row")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.RecordVoiceOver,
                            contentDescription = null,
                            tint = activeSpec.secondary,
                            modifier = Modifier.size(20.dp)
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.speech_appearance_row_title),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = activeVoiceLabel.ifBlank {
                                    stringResource(R.string.speech_appearance_row_sub)
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun CadenceHapticsSelectorSection(
    currentMode: CadenceHapticMode,
    themeSpec: AppThemeSpec,
    onSelectMode: (CadenceHapticMode) -> Unit
) {
    val view = LocalView.current
    val options = listOf(
        CadenceHapticMode.WORD_BY_WORD to R.string.cadence_haptic_word,
        CadenceHapticMode.PHRASE_BEATS to R.string.cadence_haptic_phrase,
        CadenceHapticMode.OFF to R.string.cadence_haptic_off
    )
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Vibration,
                contentDescription = null,
                tint = if (currentMode != CadenceHapticMode.OFF) themeSpec.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.reader_cadence_haptics),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = stringResource(R.string.reader_cadence_haptics_sub),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            options.forEach { (mode, labelRes) ->
                val selected = currentMode == mode
                FrostedGlassSurface(
                    shape = RoundedCornerShape(16.dp),
                    style = FrostedGlassDefaults.card(
                        accentBorderTint = if (selected) themeSpec.primary else null
                    ),
                    useLocalHaze = false,
                    onClick = {
                        onSelectMode(mode)
                        when (mode) {
                            CadenceHapticMode.WORD_BY_WORD -> CadenceHaptics.performSubtleWordTick(view)
                            CadenceHapticMode.PHRASE_BEATS -> CadenceHaptics.performAccentTick(view)
                            CadenceHapticMode.OFF -> Unit
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("cadence_haptic_${mode.storageKey}")
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 11.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = stringResource(labelRes),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = if (selected) themeSpec.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ReaderHighlightTheme.localizedLabel(): String = when (this) {
    ReaderHighlightTheme.THEME_SYNCED -> stringResource(R.string.highlight_theme_sync)
    ReaderHighlightTheme.SOLAR_AMBER -> stringResource(R.string.highlight_theme_amber)
    ReaderHighlightTheme.AURORA_CYAN -> stringResource(R.string.highlight_theme_cyan)
    ReaderHighlightTheme.ROSE_QUARTZ -> stringResource(R.string.highlight_theme_rose)
    ReaderHighlightTheme.EMERALD_MINT -> stringResource(R.string.highlight_theme_mint)
    ReaderHighlightTheme.VIOLET_PULSE -> stringResource(R.string.highlight_theme_violet)
    ReaderHighlightTheme.CUSTOM -> stringResource(R.string.highlight_theme_custom)
}

@Composable
private fun ReaderHighlightStyle.localizedLabel(): String = when (this) {
    ReaderHighlightStyle.GLASS_PILL -> stringResource(R.string.highlight_style_pill)
    ReaderHighlightStyle.SOFT_MARKER -> stringResource(R.string.highlight_style_marker)
    ReaderHighlightStyle.SOLID_CAPSULE -> stringResource(R.string.highlight_style_solid)
    ReaderHighlightStyle.OUTLINE_FRAME -> stringResource(R.string.highlight_style_outline)
    ReaderHighlightStyle.GLOW_UNDERLINE -> stringResource(R.string.highlight_style_underline)
    ReaderHighlightStyle.WAVE_UNDERLINE -> stringResource(R.string.highlight_style_wave)
    ReaderHighlightStyle.HALO_GLOW -> stringResource(R.string.highlight_style_halo)
    ReaderHighlightStyle.ACCENT_INK -> stringResource(R.string.highlight_style_ink)
}

@Composable
fun ActiveHighlightCustomizationSection(
    preferences: UserPreferences,
    themeSpec: AppThemeSpec,
    onSelectHighlightTheme: (ReaderHighlightTheme) -> Unit,
    onSelectHighlightStyle: (ReaderHighlightStyle) -> Unit,
    onHighlightCornerRadiusChange: (Float) -> Unit = {},
    onActiveWordScaleChange: (Float) -> Unit = {},
    onSelectCustomHighlightColor: (String) -> Unit,
    onSelectCustomHighlightTextColor: (String?) -> Unit,
    modifier: Modifier = Modifier
) {
    val previewColors = readerVisualColorsFor(
        mode = preferences.themeMode,
        themeSpec = themeSpec,
        highlightTheme = preferences.highlightTheme,
        highlightStyle = preferences.highlightStyle,
        highlightCornerRadiusDp = preferences.highlightCornerRadiusDp,
        activeWordScale = preferences.activeWordScale,
        customHighlightColorHex = preferences.customHighlightColorHex,
        customHighlightTextColorHex = preferences.customHighlightTextColorHex
    )

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.BorderColor,
                    contentDescription = null,
                    tint = previewColors.activePillAccent,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = stringResource(R.string.highlight_section_title),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            val activeSummaryLabel = if (preferences.highlightTheme == ReaderHighlightTheme.CUSTOM) {
                "${preferences.customHighlightColorHex} • ${preferences.highlightStyle.localizedLabel()}"
            } else {
                "${preferences.highlightTheme.localizedLabel()} • ${preferences.highlightStyle.localizedLabel()}"
            }
            Text(
                text = activeSummaryLabel,
                style = MaterialTheme.typography.labelSmall,
                color = previewColors.activePillAccent
            )
        }

        // Live Interactive Highlight Preview on the active reader surface
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(previewColors.background)
                .border(1.dp, themeSpec.innerBorder, RoundedCornerShape(16.dp))
                .padding(horizontal = 14.dp, vertical = 12.dp)
                .testTag("highlight_live_preview"),
            contentAlignment = Alignment.CenterStart
        ) {
            val previewDensity = LocalDensity.current
            val previewActiveText = stringResource(R.string.highlight_preview_active)
            val basePreviewStyle = MaterialTheme.typography.bodyMedium
            val previewScale = previewColors.activeWordScale.coerceIn(
                UserPreferences.MIN_ACTIVE_WORD_SCALE,
                UserPreferences.MAX_ACTIVE_WORD_SCALE
            )
            val previewStyle = basePreviewStyle.copy(
                fontWeight = FontWeight.SemiBold,
                fontSize = if (basePreviewStyle.fontSize.isSpecified) {
                    basePreviewStyle.fontSize * previewScale
                } else {
                    14.sp * previewScale
                }
            )
            var previewLayout by remember(previewActiveText) { mutableStateOf<TextLayoutResult?>(null) }
            val previewTightRect = remember(previewLayout, previewActiveText, previewStyle, previewDensity) {
                val layout = previewLayout ?: return@remember null
                val fontSizePx = with(previewDensity) {
                    if (previewStyle.fontSize.isSpecified) previewStyle.fontSize.toPx() else 14.sp.toPx() * previewScale
                }
                computeTightWordRect(
                    layout = layout,
                    startChar = 0,
                    endChar = previewActiveText.length,
                    fontSizePx = fontSizePx
                )
            }
            val previewWavePath = remember { Path() }
            Row(
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Text(
                    text = stringResource(R.string.highlight_preview_before),
                    style = basePreviewStyle,
                    color = previewColors.spokenProseColor,
                    modifier = Modifier.alignByBaseline()
                )
                Text(
                    text = previewActiveText,
                    style = previewStyle,
                    color = previewColors.activeWordColor,
                    onTextLayout = { previewLayout = it },
                    modifier = Modifier
                        .alignByBaseline()
                        .drawBehind {
                            val rect = previewTightRect ?: return@drawBehind
                            drawActiveWordHighlight(
                                rect = rect,
                                style = previewColors.highlightStyle,
                                cornerRadiusDp = previewColors.highlightCornerRadiusDp,
                                activePillColor = previewColors.activePillColor,
                                activePillAccent = previewColors.activePillAccent,
                                isDark = previewColors.isDark,
                                alpha = 1f,
                                wavePath = previewWavePath
                            )
                        }
                )
                Text(
                    text = stringResource(R.string.highlight_preview_after),
                    style = basePreviewStyle,
                    color = previewColors.proseColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.alignByBaseline()
                )
            }
        }

        // Quick Preset Swatches (excluding CUSTOM which has its own Color Studio card below)
        val presetThemes = remember {
            ReaderHighlightTheme.entries.filter { it != ReaderHighlightTheme.CUSTOM }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            presetThemes.forEach { hlTheme ->
                val selected = preferences.highlightTheme == hlTheme
                val (swatchAccent, _) = highlightThemeSwatchColors(
                    highlightTheme = hlTheme,
                    isDark = previewColors.isDark,
                    themeSpec = themeSpec
                )
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                            if (selected) swatchAccent.copy(alpha = 0.16f) else themeSpec.innerSurface
                        )
                        .border(
                            width = if (selected) 1.6.dp else 1.dp,
                            color = if (selected) swatchAccent else themeSpec.innerBorder,
                            shape = RoundedCornerShape(14.dp)
                        )
                        .clickable { onSelectHighlightTheme(hlTheme) }
                        .padding(vertical = 8.dp, horizontal = 2.dp)
                        .testTag("highlight_theme_${hlTheme.storageKey}"),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(22.dp)
                            .clip(CircleShape)
                            .background(swatchAccent)
                            .border(
                                width = 1.5.dp,
                                color = Color.White.copy(alpha = 0.72f),
                                shape = CircleShape
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        if (selected) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = hlTheme.localizedLabel(),
                                tint = Color.White,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                    }
                    Text(
                        text = hlTheme.localizedLabel(),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        color = if (selected) swatchAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // User-Defined Custom Highlight & Text Ink Color Studio
        val isCustomSelected = preferences.highlightTheme == ReaderHighlightTheme.CUSTOM
        val customAccentPreview = parseHexColorOrNull(preferences.customHighlightColorHex) ?: Color(0xFFFFB648)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(16.dp))
                    .background(
                        if (isCustomSelected) {
                            customAccentPreview.copy(alpha = 0.16f)
                        } else {
                            themeSpec.innerSurface
                        }
                    )
                    .border(
                        width = if (isCustomSelected) 1.6.dp else 1.dp,
                        color = if (isCustomSelected) customAccentPreview else themeSpec.innerBorder,
                        shape = RoundedCornerShape(16.dp)
                    )
                    .clickable { onSelectHighlightTheme(ReaderHighlightTheme.CUSTOM) }
                    .padding(horizontal = 12.dp, vertical = 10.dp)
                    .testTag("highlight_theme_custom"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.sweepGradient(
                                listOf(
                                    Color(0xFFFF6B6B),
                                    Color(0xFFFFB648),
                                    Color(0xFF2DD4BF),
                                    Color(0xFF38BDF8),
                                    Color(0xFFC084FC),
                                    Color(0xFFFF6B6B)
                                )
                            )
                        )
                        .border(1.5.dp, Color.White.copy(alpha = 0.8f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    if (isCustomSelected) {
                        Box(
                            modifier = Modifier
                                .size(16.dp)
                                .clip(CircleShape)
                                .background(customAccentPreview),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = stringResource(R.string.highlight_theme_custom),
                                tint = Color.White,
                                modifier = Modifier.size(11.dp)
                            )
                        }
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Palette,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.highlight_custom_title),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = if (isCustomSelected) FontWeight.Bold else FontWeight.SemiBold,
                        color = if (isCustomSelected) themeSpec.textPrimary else MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = stringResource(R.string.highlight_custom_subtitle),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Surface(
                    shape = CircleShape,
                    color = customAccentPreview.copy(alpha = 0.22f),
                    border = BorderStroke(1.dp, customAccentPreview.copy(alpha = 0.7f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .clip(CircleShape)
                                .background(customAccentPreview)
                        )
                        Text(
                            text = preferences.customHighlightColorHex,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = if (isCustomSelected) themeSpec.textPrimary else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            AnimatedVisibility(visible = isCustomSelected) {
                CustomHighlightColorStudio(
                    highlightColorHex = preferences.customHighlightColorHex,
                    textColorHex = preferences.customHighlightTextColorHex,
                    isDarkReader = previewColors.isDark,
                    themeSpec = themeSpec,
                    onHighlightColorChange = onSelectCustomHighlightColor,
                    onTextColorChange = onSelectCustomHighlightTextColor
                )
            }
        }

        // 8 Highlight Visual Style Chips in a 2x4 Grid
        val styles = listOf(
            ReaderHighlightStyle.GLASS_PILL to Icons.Rounded.AutoAwesome,
            ReaderHighlightStyle.SOFT_MARKER to Icons.Rounded.BorderColor,
            ReaderHighlightStyle.SOLID_CAPSULE to Icons.Rounded.Label,
            ReaderHighlightStyle.OUTLINE_FRAME to Icons.Rounded.CropFree,
            ReaderHighlightStyle.GLOW_UNDERLINE to Icons.Rounded.FormatUnderlined,
            ReaderHighlightStyle.WAVE_UNDERLINE to Icons.Rounded.Waves,
            ReaderHighlightStyle.HALO_GLOW to Icons.Rounded.BlurOn,
            ReaderHighlightStyle.ACCENT_INK to Icons.Rounded.FormatColorText
        )
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            styles.chunked(4).forEach { rowStyles ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    rowStyles.forEach { (style, icon) ->
                        val selected = preferences.highlightStyle == style
                        FrostedGlassSurface(
                            shape = RoundedCornerShape(14.dp),
                            style = FrostedGlassDefaults.card(
                                accentBorderTint = if (selected) previewColors.activePillAccent else null
                            ),
                            useLocalHaze = false,
                            onClick = { onSelectHighlightStyle(style) },
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .testTag("highlight_style_${style.storageKey}")
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 8.dp, horizontal = 4.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = null,
                                    tint = if (selected) previewColors.activePillAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = style.localizedLabel(),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (selected) previewColors.activePillAccent else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        // Active Word Size Slider
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FormatSize,
                        contentDescription = null,
                        tint = previewColors.activePillAccent,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = stringResource(R.string.highlight_active_word_size_title),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Text(
                    text = formatPlaybackSpeed(
                        preferences.activeWordScale,
                        LocalActiveLocale.current
                    ),
                    style = MaterialTheme.typography.labelMedium,
                    color = previewColors.activePillAccent
                )
            }
            Slider(
                value = preferences.activeWordScale,
                onValueChange = { value ->
                    val snapped = ((value * 20f).roundToInt() / 20f)
                        .coerceIn(
                            UserPreferences.MIN_ACTIVE_WORD_SCALE,
                            UserPreferences.MAX_ACTIVE_WORD_SCALE
                        )
                    onActiveWordScaleChange(snapped)
                },
                valueRange = UserPreferences.MIN_ACTIVE_WORD_SCALE..UserPreferences.MAX_ACTIVE_WORD_SCALE,
                colors = SliderDefaults.colors(
                    thumbColor = previewColors.activePillAccent,
                    activeTrackColor = previewColors.activePillAccent
                ),
                modifier = Modifier.testTag("highlight_active_word_size_slider")
            )
        }

        // Active Word Box Corner Radius Slider
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.RoundedCorner,
                        contentDescription = null,
                        tint = previewColors.activePillAccent,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = stringResource(R.string.highlight_corner_radius_title),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Text(
                    text = stringResource(
                        R.string.highlight_corner_radius_dp,
                        formatLocalizedNumber(
                            preferences.highlightCornerRadiusDp.roundToInt(),
                            LocalActiveLocale.current
                        )
                    ),
                    style = MaterialTheme.typography.labelMedium,
                    color = previewColors.activePillAccent
                )
            }
            Slider(
                value = preferences.highlightCornerRadiusDp,
                onValueChange = { value -> onHighlightCornerRadiusChange(value.roundToInt().toFloat()) },
                valueRange = UserPreferences.MIN_HIGHLIGHT_CORNER_RADIUS_DP..UserPreferences.MAX_HIGHLIGHT_CORNER_RADIUS_DP,
                colors = SliderDefaults.colors(
                    thumbColor = previewColors.activePillAccent,
                    activeTrackColor = previewColors.activePillAccent
                ),
                modifier = Modifier.testTag("highlight_corner_radius_slider")
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SleepTimerSheet(
    sleepTimer: SleepTimerState,
    onSelectOption: (SleepTimerOption) -> Unit,
    onDismiss: () -> Unit
) {
    val activeSpec = LocalAppThemeSpec.current
    CadenceModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = activeSpec.sheetBg,
        contentColor = MaterialTheme.colorScheme.onSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 10.dp)
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Bedtime,
                    contentDescription = null,
                    tint = activeSpec.secondary
                )
                Text(
                    text = stringResource(R.string.reader_sleep_title),
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.weight(1f)
                )
                if (sleepTimer.isActive && sleepTimer.remainingSeconds > 0) {
                    Text(
                        text = formatSecondsCountdown(
                            sleepTimer.remainingSeconds,
                            LocalActiveLocale.current
                        ),
                        style = MaterialTheme.typography.titleMedium,
                        color = activeSpec.primary
                    )
                }
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SleepTimerOption.entries.chunked(3).forEach { rowOptions ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        rowOptions.forEach { option ->
                            val selected = sleepTimer.option == option
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    onSelectOption(option)
                                    onDismiss()
                                },
                                shape = CircleShape,
                                label = {
                                    Text(
                                        text = option.localizedLabel(),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = activeSpec.primary,
                                    selectedLabelColor = Color.White,
                                    containerColor = activeSpec.innerSurface,
                                    labelColor = MaterialTheme.colorScheme.onSurface
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("sleep_option_${option.name.lowercase()}")
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BookmarksSheet(
    bookmarks: List<SavedPassageEntity>,
    onJumpToWord: (Int) -> Unit,
    onDelete: (Long) -> Unit,
    onDismiss: () -> Unit
) {
    val activeSpec = LocalAppThemeSpec.current
    CadenceModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = activeSpec.sheetBg,
        contentColor = MaterialTheme.colorScheme.onSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 22.dp, vertical = 8.dp)
                .padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = stringResource(R.string.reader_bookmarks_list),
                style = MaterialTheme.typography.titleLarge
            )

            if (bookmarks.isEmpty()) {
                Text(
                    text = stringResource(R.string.bookmarks_sheet_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 18.dp)
                )
            } else {
                LazyColumn(
                    modifier = Modifier.heightIn(max = 360.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(bookmarks, key = { it.id }) { item ->
                        FrostedGlassSurface(
                            shape = RoundedCornerShape(18.dp),
                            style = FrostedGlassDefaults.card(),
                            useLocalHaze = false,
                            onClick = {
                                onJumpToWord(item.wordIndex)
                                onDismiss()
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = if (item.isBookmarkOnly) Icons.Rounded.Bookmark else Icons.Rounded.FormatQuote,
                                    contentDescription = null,
                                    tint = if (item.isBookmarkOnly) activeSpec.secondary else activeSpec.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = item.excerptText,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 3,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (item.note.isNotBlank()) {
                                        Text(
                                            text = item.note,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = activeSpec.secondary
                                        )
                                    }
                                    if (item.timestampMs > 0L) {
                                        Text(
                                            text = formatDurationMs(item.timestampMs, LocalActiveLocale.current),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = activeSpec.primary
                                        )
                                    }
                                }
                                IconButton(onClick = { onDelete(item.id) }) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = stringResource(R.string.saved_delete),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SavePassageSheet(
    excerpt: String,
    onSave: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val activeSpec = LocalAppThemeSpec.current
    var note by remember { mutableStateOf("") }
    CadenceModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = activeSpec.sheetBg,
        contentColor = MaterialTheme.colorScheme.onSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 10.dp)
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = stringResource(R.string.reader_save_passage_title),
                style = MaterialTheme.typography.titleLarge
            )

            FrostedGlassSurface(
                shape = RoundedCornerShape(18.dp),
                style = FrostedGlassDefaults.elevatedCard(accentBorderTint = activeSpec.primary),
                useLocalHaze = false,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "“$excerpt”",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(14.dp)
                )
            }

            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                placeholder = { Text(stringResource(R.string.reader_save_passage_note_hint)) },
                minLines = 2,
                maxLines = 4,
                shape = RoundedCornerShape(18.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = activeSpec.primary,
                    unfocusedBorderColor = activeSpec.innerBorder,
                    focusedContainerColor = activeSpec.innerSurface,
                    unfocusedContainerColor = activeSpec.innerSurface
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("save_passage_note_input")
            )

            LiquidGradientButtonBox(
                onClick = { onSave(note) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("confirm_save_passage_button")
            ) {
                Text(
                    text = stringResource(R.string.reader_save_passage_action),
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White,
                    modifier = Modifier.align(Alignment.Center)
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ThemePaletteSheet(
    currentPalette: AppThemePalette,
    currentAppearanceMode: AppAppearanceMode,
    currentLanguage: AppLanguage,
    onSelectPalette: (AppThemePalette) -> Unit,
    onSelectAppearanceMode: (AppAppearanceMode) -> Unit,
    onSelectLanguage: (AppLanguage) -> Unit,
    onDismiss: () -> Unit
) {
    val activeSpec = LocalAppThemeSpec.current
    val isDark = LocalIsDarkTheme.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    CadenceModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = activeSpec.sheetBg,
        contentColor = MaterialTheme.colorScheme.onSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 22.dp, vertical = 10.dp)
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(activeSpec.meshOrb2, activeSpec.primary, activeSpec.secondary)
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Palette,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.theme_picker_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = stringResource(R.string.theme_picker_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            AppAppearanceModeSelectorSection(
                currentMode = currentAppearanceMode,
                onSelectMode = onSelectAppearanceMode
            )

            AppLanguageSelectorSection(
                currentLanguage = currentLanguage,
                onSelectLanguage = onSelectLanguage
            )

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                AppThemePalette.entries.forEach { palette ->
                    val spec = appThemeSpecFor(palette, isDark = isDark)
                    val selected = palette == currentPalette

                    FrostedGlassSurface(
                        shape = RoundedCornerShape(22.dp),
                        style = FrostedGlassDefaults.elevatedCard(
                            isDark = isDark,
                            accentBorderTint = if (selected) spec.primary else null,
                            themeSpec = spec
                        ),
                        useLocalHaze = false,
                        onClick = { onSelectPalette(palette) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("theme_palette_option_${palette.storageKey}")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            // Live 4-Orb Mesh Swatch Capsule
                            Box(
                                modifier = Modifier
                                    .size(54.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(spec.baseDark)
                                    .border(
                                        1.dp,
                                        if (selected) spec.primary else spec.innerBorder,
                                        RoundedCornerShape(16.dp)
                                    )
                            ) {
                                Box(
                                    modifier = Modifier
                                        .matchParentSize()
                                        .background(
                                            Brush.radialGradient(
                                                colors = listOf(spec.meshOrb1.copy(alpha = 0.85f), Color.Transparent),
                                                radius = 85f
                                            )
                                        )
                                )
                                Box(
                                    modifier = Modifier
                                        .matchParentSize()
                                        .background(
                                            Brush.linearGradient(
                                                colors = listOf(
                                                    spec.meshOrb2.copy(alpha = 0.55f),
                                                    Color.Transparent,
                                                    spec.meshOrb3.copy(alpha = 0.65f)
                                                )
                                            )
                                        )
                                )
                                Row(
                                    modifier = Modifier
                                        .align(Alignment.Center)
                                        .padding(4.dp),
                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    listOf(spec.meshOrb1, spec.meshOrb2, spec.meshOrb3).forEach { orb ->
                                        Box(
                                            modifier = Modifier
                                                .size(9.dp)
                                                .clip(CircleShape)
                                                .background(orb)
                                                .border(0.7.dp, Color.White.copy(alpha = 0.72f), CircleShape)
                                        )
                                    }
                                }
                            }

                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = palette.localizedDisplayName(),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = palette.localizedSubtitle(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            if (selected) {
                                Box(
                                    modifier = Modifier
                                        .size(30.dp)
                                        .clip(CircleShape)
                                        .background(
                                            Brush.linearGradient(
                                                listOf(spec.meshOrb2, spec.primary, spec.secondary)
                                            )
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = stringResource(R.string.selected),
                                        tint = Color.White,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
