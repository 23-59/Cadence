package com.example.ui.components

import android.graphics.Color as AndroidColor
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.AppThemeSpec
import com.example.ui.theme.colorToHexString
import com.example.ui.theme.deriveAutoContrastInk
import com.example.ui.theme.normalizeHexColorOrNull
import com.example.ui.theme.parseHexColorOrNull

enum class CustomHighlightColorTarget {
    HIGHLIGHT_PILL,
    TEXT_INK
}

private val QuickHighlightColorSwatches = listOf(
    "#FF6B6B",
    "#FFB648",
    "#FACC15",
    "#34D399",
    "#2DD4BF",
    "#38BDF8",
    "#818CF8",
    "#F472B6"
)

private val QuickInkColorSwatches = listOf(
    "#FFFFFF",
    "#FFF8E7",
    "#E0F7FF",
    "#FCE7F3",
    "#18121E",
    "#1E293B",
    "#7C2D12",
    "#4C1D95"
)

@Composable
fun CustomHighlightColorStudio(
    highlightColorHex: String,
    textColorHex: String?,
    isDarkReader: Boolean,
    themeSpec: AppThemeSpec,
    onHighlightColorChange: (String) -> Unit,
    onTextColorChange: (String?) -> Unit,
    modifier: Modifier = Modifier
) {
    val focusManager = LocalFocusManager.current
    var target by remember { mutableStateOf(CustomHighlightColorTarget.HIGHLIGHT_PILL) }

    val resolvedHighlightColor = parseHexColorOrNull(highlightColorHex) ?: Color(0xFFFFB648)
    val autoInkColor = deriveAutoContrastInk(resolvedHighlightColor, isDarkReader)
    val resolvedInkColor = parseHexColorOrNull(textColorHex) ?: autoInkColor

    val activeColor = if (target == CustomHighlightColorTarget.HIGHLIGHT_PILL) {
        resolvedHighlightColor
    } else {
        resolvedInkColor
    }
    val activeHex = colorToHexString(activeColor)

    val initialHsv = remember {
        FloatArray(3).also { AndroidColor.colorToHSV(activeColor.toArgb(), it) }
    }
    var hue by remember { mutableFloatStateOf(initialHsv[0]) }
    var saturation by remember { mutableFloatStateOf(initialHsv[1]) }
    var value by remember { mutableFloatStateOf(initialHsv[2]) }
    var hexInput by remember(target) { mutableStateOf(activeHex) }

    // Keep HSV & hex field synchronized when switching targets, tapping presets, or toggling Auto
    LaunchedEffect(target, activeHex) {
        val hsv = FloatArray(3)
        AndroidColor.colorToHSV(activeColor.toArgb(), hsv)
        if (hsv[1] > 0.01f && hsv[2] > 0.01f) {
            hue = hsv[0]
        }
        saturation = hsv[1]
        value = hsv[2]
        if (!hexInput.equals(activeHex, ignoreCase = true)) {
            hexInput = activeHex
        }
    }

    val emitCurrentHsv: (Float, Float, Float) -> Unit = { h, s, v ->
        val newColor = Color.hsv(
            hue = h.coerceIn(0f, 360f),
            saturation = s.coerceIn(0f, 1f),
            value = v.coerceIn(0f, 1f)
        )
        val newHex = colorToHexString(newColor)
        hexInput = newHex
        if (target == CustomHighlightColorTarget.HIGHLIGHT_PILL) {
            onHighlightColorChange(newHex)
        } else {
            onTextColorChange(newHex)
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(themeSpec.innerSurface)
            .border(1.dp, themeSpec.innerBorder, RoundedCornerShape(18.dp))
            .padding(12.dp)
            .testTag("custom_highlight_color_studio"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Target Switch: Highlight Color vs Text Ink Color (+ Auto Toggle)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ColorTargetChip(
                label = stringResource(R.string.highlight_target_pill),
                swatchColor = resolvedHighlightColor,
                selected = target == CustomHighlightColorTarget.HIGHLIGHT_PILL,
                accentColor = themeSpec.primary,
                themeSpec = themeSpec,
                onClick = { target = CustomHighlightColorTarget.HIGHLIGHT_PILL },
                testTag = "custom_color_target_highlight",
                modifier = Modifier.weight(1f)
            )
            ColorTargetChip(
                label = stringResource(R.string.highlight_target_ink),
                swatchColor = resolvedInkColor,
                selected = target == CustomHighlightColorTarget.TEXT_INK,
                accentColor = themeSpec.primary,
                themeSpec = themeSpec,
                onClick = { target = CustomHighlightColorTarget.TEXT_INK },
                testTag = "custom_color_target_text",
                modifier = Modifier.weight(1f)
            )
            if (target == CustomHighlightColorTarget.TEXT_INK) {
                val isAuto = textColorHex == null
                Surface(
                    shape = CircleShape,
                    color = if (isAuto) themeSpec.primary.copy(alpha = 0.22f) else themeSpec.containerHigh,
                    border = BorderStroke(
                        width = 1.dp,
                        color = if (isAuto) themeSpec.primary else themeSpec.innerBorder
                    ),
                    modifier = Modifier
                        .heightIn(min = 38.dp)
                        .clip(CircleShape)
                        .clickable {
                            if (isAuto) {
                                onTextColorChange(colorToHexString(autoInkColor))
                            } else {
                                onTextColorChange(null)
                            }
                        }
                        .testTag("custom_text_color_auto")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = if (isAuto) themeSpec.primary else themeSpec.textSecondary,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = stringResource(R.string.highlight_ink_auto),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (isAuto) FontWeight.Bold else FontWeight.Medium,
                            color = if (isAuto) themeSpec.primary else themeSpec.textSecondary,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        // 2D Saturation & Brightness Picker Canvas
        SaturationValueColorPanel(
            hue = hue,
            saturation = saturation,
            value = value,
            selectedColor = Color.hsv(hue.coerceIn(0f, 360f), saturation.coerceIn(0f, 1f), value.coerceIn(0f, 1f)),
            contentDesc = stringResource(R.string.highlight_sv_cd),
            onSvChanged = { newS, newV ->
                saturation = newS
                value = newV
                emitCurrentHsv(hue, newS, newV)
            }
        )

        // Full 360° Rainbow Hue Spectrum Bar
        HueSpectrumSlider(
            hue = hue,
            contentDesc = stringResource(R.string.highlight_hue_cd),
            onHueChanged = { newH ->
                hue = newH
                val bumpedS = if (saturation < 0.05f) 0.72f else saturation
                val bumpedV = if (value < 0.08f) 0.92f else value
                saturation = bumpedS
                value = bumpedV
                emitCurrentHsv(newH, bumpedS, bumpedV)
            }
        )

        // Hex Input + Live Preview Swatch Pill
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(13.dp))
                    .background(activeColor)
                    .border(1.5.dp, Color.White.copy(alpha = 0.75f), RoundedCornerShape(13.dp))
                    .testTag("custom_color_active_swatch")
            )

            OutlinedTextField(
                value = hexInput,
                onValueChange = { raw ->
                    val filtered = raw.uppercase()
                        .filterIndexed { idx, ch ->
                            (idx == 0 && ch == '#') || ch in '0'..'9' || ch in 'A'..'F'
                        }
                        .take(7)
                    hexInput = filtered
                    normalizeHexColorOrNull(filtered)?.let { validHex ->
                        if (target == CustomHighlightColorTarget.HIGHLIGHT_PILL) {
                            onHighlightColorChange(validHex)
                        } else {
                            onTextColorChange(validHex)
                        }
                    }
                },
                label = {
                    Text(
                        text = stringResource(R.string.highlight_hex_label),
                        style = MaterialTheme.typography.labelSmall
                    )
                },
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyMedium.copy(
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.SemiBold
                ),
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Characters,
                    imeAction = ImeAction.Done
                ),
                keyboardActions = KeyboardActions(
                    onDone = { focusManager.clearFocus() }
                ),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = themeSpec.primary,
                    unfocusedBorderColor = themeSpec.innerBorder,
                    focusedTextColor = themeSpec.textPrimary,
                    unfocusedTextColor = themeSpec.textPrimary
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(1f)
                    .testTag("custom_color_hex_input")
            )
        }

        // Quick Starter Swatches for fast 1-tap jumps
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = stringResource(R.string.highlight_quick_swatches),
                style = MaterialTheme.typography.labelSmall,
                color = themeSpec.textSecondary
            )
            val swatches = if (target == CustomHighlightColorTarget.HIGHLIGHT_PILL) {
                QuickHighlightColorSwatches
            } else {
                QuickInkColorSwatches
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                swatches.forEachIndexed { index, hex ->
                    val swatchColor = parseHexColorOrNull(hex) ?: Color.White
                    val isSelected = activeHex.equals(hex, ignoreCase = true) &&
                        !(target == CustomHighlightColorTarget.TEXT_INK && textColorHex == null)
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(swatchColor)
                            .border(
                                width = if (isSelected) 2.5.dp else 1.2.dp,
                                color = if (isSelected) themeSpec.textPrimary else Color.White.copy(alpha = 0.55f),
                                shape = CircleShape
                            )
                            .clickable {
                                if (target == CustomHighlightColorTarget.HIGHLIGHT_PILL) {
                                    onHighlightColorChange(hex)
                                } else {
                                    onTextColorChange(hex)
                                }
                            }
                            .testTag("custom_quick_swatch_$index"),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isSelected) {
                            val checkTint = if (swatchColor.red * 0.299f + swatchColor.green * 0.587f + swatchColor.blue * 0.114f > 0.65f) {
                                Color(0xFF18121E)
                            } else {
                                Color.White
                            }
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = hex,
                                tint = checkTint,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ColorTargetChip(
    label: String,
    swatchColor: Color,
    selected: Boolean,
    accentColor: Color,
    themeSpec: AppThemeSpec,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(13.dp),
        color = if (selected) accentColor.copy(alpha = 0.18f) else themeSpec.containerHigh.copy(alpha = 0.55f),
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) accentColor else themeSpec.innerBorder
        ),
        modifier = modifier
            .heightIn(min = 40.dp)
            .clip(RoundedCornerShape(13.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(14.dp)
                    .clip(CircleShape)
                    .background(swatchColor)
                    .border(1.dp, Color.White.copy(alpha = 0.75f), CircleShape)
            )
            Spacer(Modifier.width(7.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) themeSpec.textPrimary else themeSpec.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun SaturationValueColorPanel(
    hue: Float,
    saturation: Float,
    value: Float,
    selectedColor: Color,
    contentDesc: String,
    onSvChanged: (saturation: Float, value: Float) -> Unit
) {
    val latestOnSvChanged by rememberUpdatedState(onSvChanged)
    val pureHueColor = Color.hsv(hue.coerceIn(0f, 360f), 1f, 1f)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(144.dp)
            .clip(RoundedCornerShape(14.dp))
            .border(1.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(14.dp))
            .semantics { contentDescription = contentDesc }
            .testTag("custom_color_sv_panel")
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    val w = size.width.toFloat().coerceAtLeast(1f)
                    val h = size.height.toFloat().coerceAtLeast(1f)
                    latestOnSvChanged(
                        (down.position.x / w).coerceIn(0f, 1f),
                        (1f - down.position.y / h).coerceIn(0f, 1f)
                    )
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id }
                            ?: event.changes.firstOrNull()
                            ?: break
                        if (change.changedToUpIgnoreConsumed() || !change.pressed) {
                            change.consume()
                            break
                        }
                        change.consume()
                        latestOnSvChanged(
                            (change.position.x / w).coerceIn(0f, 1f),
                            (1f - change.position.y / h).coerceIn(0f, 1f)
                        )
                    }
                }
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawRect(
                brush = Brush.horizontalGradient(
                    colors = listOf(Color.White, pureHueColor)
                )
            )
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(Color.Transparent, Color.Black)
                )
            )

            val cx = (saturation.coerceIn(0f, 1f) * size.width)
            val cy = ((1f - value.coerceIn(0f, 1f)) * size.height)
            val radius = 10.dp.toPx()

            drawCircle(
                color = Color.Black.copy(alpha = 0.45f),
                radius = radius + 2.dp.toPx(),
                center = Offset(cx, cy),
                style = Stroke(width = 2.dp.toPx())
            )
            drawCircle(
                color = selectedColor,
                radius = radius,
                center = Offset(cx, cy)
            )
            drawCircle(
                color = Color.White,
                radius = radius,
                center = Offset(cx, cy),
                style = Stroke(width = 2.5.dp.toPx())
            )
        }
    }
}

@Composable
private fun HueSpectrumSlider(
    hue: Float,
    contentDesc: String,
    onHueChanged: (Float) -> Unit
) {
    val latestOnHueChanged by rememberUpdatedState(onHueChanged)
    val rainbowColors = remember {
        listOf(
            Color.hsv(0f, 1f, 1f),
            Color.hsv(60f, 1f, 1f),
            Color.hsv(120f, 1f, 1f),
            Color.hsv(180f, 1f, 1f),
            Color.hsv(240f, 1f, 1f),
            Color.hsv(300f, 1f, 1f),
            Color.hsv(360f, 1f, 1f)
        )
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 44.dp)
            .semantics { contentDescription = contentDesc }
            .testTag("custom_color_hue_slider")
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    val w = size.width.toFloat().coerceAtLeast(1f)
                    latestOnHueChanged(((down.position.x / w).coerceIn(0f, 1f)) * 360f)
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id }
                            ?: event.changes.firstOrNull()
                            ?: break
                        if (change.changedToUpIgnoreConsumed() || !change.pressed) {
                            change.consume()
                            break
                        }
                        change.consume()
                        latestOnHueChanged(((change.position.x / w).coerceIn(0f, 1f)) * 360f)
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(24.dp)
                .clip(CircleShape)
                .border(1.dp, Color.White.copy(alpha = 0.30f), CircleShape)
        ) {
            drawRect(brush = Brush.horizontalGradient(rainbowColors))

            val thumbRadius = (size.height / 2f) - 2.dp.toPx()
            val thumbX = ((hue.coerceIn(0f, 360f) / 360f) * (size.width - thumbRadius * 2f)) + thumbRadius
            val center = Offset(thumbX, size.height / 2f)

            drawCircle(
                color = Color.Black.copy(alpha = 0.4f),
                radius = thumbRadius + 1.5.dp.toPx(),
                center = center,
                style = Stroke(width = 2.dp.toPx())
            )
            drawCircle(
                color = Color.hsv(hue.coerceIn(0f, 360f), 1f, 1f),
                radius = thumbRadius,
                center = center
            )
            drawCircle(
                color = Color.White,
                radius = thumbRadius,
                center = center,
                style = Stroke(width = 2.5.dp.toPx())
            )
        }
    }
}
