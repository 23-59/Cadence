package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.ui.theme.AppThemeSpec
import com.example.ui.theme.LocalAppThemeSpec
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.SunsetBaseDark
import com.example.ui.theme.appThemeSpecFor
import dev.chrisbanes.haze.HazeProgressive
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Provides the active [HazeState] backdrop source to descendant frosted glass surfaces and cards.
 * Null inside separate OS windows (such as ModalBottomSheet / AlertDialog), where [Modifier.frostedGlass]
 * automatically falls back to an optical frosted translucency layer without cross-window artifacts.
 */
val LocalHazeState = compositionLocalOf<HazeState?> { null }

/**
 * Reusable visual specification for Frosted Glass surfaces across the application.
 * Combines a semi-transparent surface tint, high background blur via Chris Banes' Haze library,
 * subtle micro-grain noise, an upper specular sheen, and a crisp directional light border.
 */
@Immutable
data class FrostedGlassStyle(
    val surfaceColor: Color,
    val backgroundColor: Color = SunsetBaseDark,
    val blurRadius: Dp = 28.dp,
    val noiseFactor: Float = 0.10f,
    val borderWidth: Dp = 1.dp,
    val borderTopColor: Color = Color.White.copy(alpha = 0.36f),
    val borderBottomColor: Color = Color.White.copy(alpha = 0.09f),
    val topSheenColor: Color = Color.White.copy(alpha = 0.14f),
    val fallbackSurfaceColor: Color = surfaceColor.copy(alpha = (surfaceColor.alpha + 0.24f).coerceAtMost(0.86f))
)

/**
 * Curated theme-aware frosted glass style presets applied across all cards, pills,
 * floating reader chrome, and the Haze-powered bottom navigation dock.
 */
object FrostedGlassDefaults {

    @Composable
    fun card(
        isDark: Boolean = LocalIsDarkTheme.current,
        accentBorderTint: Color? = null,
        blurRadius: Dp = if (isDark) 28.dp else 30.dp,
        themeSpec: AppThemeSpec = LocalAppThemeSpec.current
    ): FrostedGlassStyle {
        val resolvedSpec = if (themeSpec.isDark == isDark) themeSpec else appThemeSpecFor(themeSpec.palette, isDark)
        val baseSurface = if (isDark) {
            resolvedSpec.glassCardTint.copy(alpha = 0.42f)
        } else {
            resolvedSpec.glassCardTint.copy(alpha = 0.74f)
        }
        return FrostedGlassStyle(
            surfaceColor = baseSurface,
            backgroundColor = resolvedSpec.baseDark,
            blurRadius = blurRadius,
            noiseFactor = if (isDark) 0.10f else 0.05f,
            borderWidth = 1.dp,
            borderTopColor = accentBorderTint?.copy(alpha = if (isDark) 0.58f else 0.68f)
                ?: if (isDark) Color.White.copy(alpha = 0.34f) else Color.White.copy(alpha = 0.94f),
            borderBottomColor = accentBorderTint?.copy(alpha = if (isDark) 0.16f else 0.24f)
                ?: if (isDark) Color.White.copy(alpha = 0.08f) else resolvedSpec.primary.copy(alpha = 0.16f),
            topSheenColor = if (isDark) Color.White.copy(alpha = 0.13f) else Color.White.copy(alpha = 0.62f),
            fallbackSurfaceColor = if (isDark) {
                resolvedSpec.glassCardTint.copy(alpha = 0.68f)
            } else {
                resolvedSpec.glassCardTint.copy(alpha = 0.90f)
            }
        )
    }

    @Composable
    fun elevatedCard(
        isDark: Boolean = LocalIsDarkTheme.current,
        accentBorderTint: Color? = null,
        themeSpec: AppThemeSpec = LocalAppThemeSpec.current
    ): FrostedGlassStyle {
        val resolvedSpec = if (themeSpec.isDark == isDark) themeSpec else appThemeSpecFor(themeSpec.palette, isDark)
        val baseSurface = if (isDark) {
            resolvedSpec.glassElevatedTint.copy(alpha = 0.48f)
        } else {
            resolvedSpec.glassElevatedTint.copy(alpha = 0.82f)
        }
        return FrostedGlassStyle(
            surfaceColor = baseSurface,
            backgroundColor = resolvedSpec.baseDark,
            blurRadius = if (isDark) 32.dp else 34.dp,
            noiseFactor = if (isDark) 0.12f else 0.06f,
            borderWidth = 1.15.dp,
            borderTopColor = accentBorderTint?.copy(alpha = if (isDark) 0.68f else 0.74f)
                ?: if (isDark) Color.White.copy(alpha = 0.42f) else Color.White.copy(alpha = 0.96f),
            borderBottomColor = accentBorderTint?.copy(alpha = if (isDark) 0.18f else 0.28f)
                ?: if (isDark) Color.White.copy(alpha = 0.10f) else resolvedSpec.primary.copy(alpha = 0.20f),
            topSheenColor = if (isDark) Color.White.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.72f),
            fallbackSurfaceColor = if (isDark) {
                resolvedSpec.glassElevatedTint.copy(alpha = 0.74f)
            } else {
                resolvedSpec.glassElevatedTint.copy(alpha = 0.94f)
            }
        )
    }

    @Composable
    fun navigationDock(
        isDark: Boolean = LocalIsDarkTheme.current,
        themeSpec: AppThemeSpec = LocalAppThemeSpec.current
    ): FrostedGlassStyle {
        val resolvedSpec = if (themeSpec.isDark == isDark) themeSpec else appThemeSpecFor(themeSpec.palette, isDark)
        return FrostedGlassStyle(
            surfaceColor = if (isDark) resolvedSpec.glassNavTint.copy(alpha = 0.56f) else resolvedSpec.glassNavTint.copy(alpha = 0.84f),
            backgroundColor = resolvedSpec.baseDark,
            blurRadius = 24.dp,
            noiseFactor = if (isDark) 0.04f else 0.02f,
            borderWidth = 1.1.dp,
            borderTopColor = if (isDark) Color.White.copy(alpha = 0.40f) else Color.White.copy(alpha = 0.96f),
            borderBottomColor = if (isDark) Color.White.copy(alpha = 0.11f) else resolvedSpec.primary.copy(alpha = 0.20f),
            topSheenColor = if (isDark) Color.White.copy(alpha = 0.15f) else Color.White.copy(alpha = 0.68f),
            fallbackSurfaceColor = if (isDark) resolvedSpec.glassNavTint.copy(alpha = 0.82f) else resolvedSpec.glassNavTint.copy(alpha = 0.94f)
        )
    }

    @Composable
    fun miniPlayer(
        isDark: Boolean = LocalIsDarkTheme.current,
        accentBorderTint: Color? = null,
        themeSpec: AppThemeSpec = LocalAppThemeSpec.current
    ): FrostedGlassStyle {
        val resolvedSpec = if (themeSpec.isDark == isDark) themeSpec else appThemeSpecFor(themeSpec.palette, isDark)
        return FrostedGlassStyle(
            surfaceColor = if (isDark) {
                resolvedSpec.glassMiniPlayerTint.copy(alpha = 0.60f)
            } else {
                resolvedSpec.glassMiniPlayerTint.copy(alpha = 0.86f)
            },
            backgroundColor = resolvedSpec.baseDark,
            blurRadius = 22.dp,
            noiseFactor = if (isDark) 0.04f else 0.02f,
            borderWidth = 1.dp,
            borderTopColor = accentBorderTint?.copy(alpha = if (isDark) 0.62f else 0.72f)
                ?: if (isDark) Color.White.copy(alpha = 0.38f) else Color.White.copy(alpha = 0.96f),
            borderBottomColor = accentBorderTint?.copy(alpha = if (isDark) 0.16f else 0.26f)
                ?: if (isDark) Color.White.copy(alpha = 0.10f) else resolvedSpec.primary.copy(alpha = 0.18f),
            topSheenColor = if (isDark) Color.White.copy(alpha = 0.15f) else Color.White.copy(alpha = 0.70f),
            fallbackSurfaceColor = if (isDark) {
                resolvedSpec.glassMiniPlayerTint.copy(alpha = 0.84f)
            } else {
                resolvedSpec.glassMiniPlayerTint.copy(alpha = 0.95f)
            }
        )
    }

    @Composable
    fun readerChrome(
        isDark: Boolean = LocalIsDarkTheme.current,
        accentBorderTint: Color? = null,
        themeSpec: AppThemeSpec = LocalAppThemeSpec.current
    ): FrostedGlassStyle {
        val resolvedSpec = if (themeSpec.isDark == isDark) themeSpec else appThemeSpecFor(themeSpec.palette, isDark)
        return FrostedGlassStyle(
            surfaceColor = if (isDark) {
                resolvedSpec.glassChromeTint.copy(alpha = 0.62f)
            } else {
                Color(0xFFFFF8F5).copy(alpha = 0.86f)
            },
            backgroundColor = if (isDark) resolvedSpec.baseDark else Color(0xFFFFF8F5),
            blurRadius = 22.dp,
            noiseFactor = if (isDark) 0.04f else 0.02f,
            borderWidth = 1.dp,
            borderTopColor = accentBorderTint?.copy(alpha = if (isDark) 0.64f else 0.72f)
                ?: if (isDark) Color.White.copy(alpha = 0.36f) else Color.White.copy(alpha = 0.95f),
            borderBottomColor = accentBorderTint?.copy(alpha = if (isDark) 0.16f else 0.25f)
                ?: if (isDark) Color.White.copy(alpha = 0.09f) else resolvedSpec.primary.copy(alpha = 0.18f),
            topSheenColor = if (isDark) Color.White.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.68f),
            fallbackSurfaceColor = if (isDark) {
                resolvedSpec.glassChromeTint.copy(alpha = 0.84f)
            } else {
                Color(0xFFFFF8F5).copy(alpha = 0.94f)
            }
        )
    }

    @Composable
    fun pill(
        isDark: Boolean = LocalIsDarkTheme.current,
        accentBorderTint: Color? = null,
        themeSpec: AppThemeSpec = LocalAppThemeSpec.current
    ): FrostedGlassStyle {
        val resolvedSpec = if (themeSpec.isDark == isDark) themeSpec else appThemeSpecFor(themeSpec.palette, isDark)
        return FrostedGlassStyle(
            surfaceColor = if (isDark) {
                resolvedSpec.glassPillTint.copy(alpha = 0.46f)
            } else {
                resolvedSpec.glassPillTint.copy(alpha = 0.76f)
            },
            backgroundColor = resolvedSpec.baseDark,
            blurRadius = 22.dp,
            noiseFactor = if (isDark) 0.08f else 0.04f,
            borderWidth = 1.dp,
            borderTopColor = accentBorderTint?.copy(alpha = if (isDark) 0.62f else 0.72f)
                ?: if (isDark) Color.White.copy(alpha = 0.34f) else Color.White.copy(alpha = 0.92f),
            borderBottomColor = accentBorderTint?.copy(alpha = if (isDark) 0.18f else 0.26f)
                ?: if (isDark) Color.White.copy(alpha = 0.09f) else resolvedSpec.primary.copy(alpha = 0.16f),
            topSheenColor = if (isDark) Color.White.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.60f),
            fallbackSurfaceColor = if (isDark) {
                resolvedSpec.glassPillTint.copy(alpha = 0.72f)
            } else {
                resolvedSpec.glassPillTint.copy(alpha = 0.90f)
            }
        )
    }

    @Composable
    fun errorCard(
        isDark: Boolean = LocalIsDarkTheme.current,
        themeSpec: AppThemeSpec = LocalAppThemeSpec.current
    ): FrostedGlassStyle = if (isDark) {
        FrostedGlassStyle(
            surfaceColor = Color(0xFF471222).copy(alpha = 0.56f),
            backgroundColor = themeSpec.baseDark,
            blurRadius = 28.dp,
            noiseFactor = 0.09f,
            borderWidth = 1.dp,
            borderTopColor = Color(0xFFFF8A8A).copy(alpha = 0.62f),
            borderBottomColor = Color(0xFFFF6B6B).copy(alpha = 0.22f),
            topSheenColor = Color(0xFFFFC1C1).copy(alpha = 0.14f),
            fallbackSurfaceColor = Color(0xFF471222).copy(alpha = 0.84f)
        )
    } else {
        FrostedGlassStyle(
            surfaceColor = Color(0xFFFFEBEF).copy(alpha = 0.86f),
            backgroundColor = themeSpec.baseDark,
            blurRadius = 28.dp,
            noiseFactor = 0.05f,
            borderWidth = 1.dp,
            borderTopColor = Color(0xFFE11D48).copy(alpha = 0.55f),
            borderBottomColor = Color(0xFFE11D48).copy(alpha = 0.22f),
            topSheenColor = Color.White.copy(alpha = 0.70f),
            fallbackSurfaceColor = Color(0xFFFFEBEF).copy(alpha = 0.95f)
        )
    }
}

/**
 * Custom Compose [Modifier] for 'frosted glass' surfaces powered by Chris Banes' Haze library.
 *
 * Applies:
 * 1. Clean shape clipping
 * 2. High-radius live backdrop blur + subtle micro-grain + semi-transparent surface tint via [hazeEffect]
 *    (falling back gracefully to a layered optical translucent surface when no [HazeState] is in scope)
 * 3. Subtle upper specular highlight catching light along the glass edge
 * 4. Crisp subtle light border rim
 */
fun Modifier.frostedGlass(
    shape: Shape = RoundedCornerShape(26.dp),
    style: FrostedGlassStyle? = null,
    hazeState: HazeState? = null,
    useLocalHaze: Boolean = true,
    progressive: HazeProgressive? = null
): Modifier = composed {
    val resolvedStyle = style ?: FrostedGlassDefaults.card()
    val activeHazeState = hazeState ?: if (useLocalHaze) LocalHazeState.current else null

    val hazeStyle = remember(resolvedStyle) {
        HazeStyle(
            backgroundColor = resolvedStyle.backgroundColor,
            tints = listOf(HazeTint(color = resolvedStyle.surfaceColor)),
            blurRadius = resolvedStyle.blurRadius,
            noiseFactor = resolvedStyle.noiseFactor
        )
    }

    val blurLayerModifier = if (activeHazeState != null) {
        Modifier.hazeEffect(
            state = activeHazeState,
            style = hazeStyle
        ) {
            if (progressive != null) {
                this.progressive = progressive
            }
        }
    } else {
        Modifier.background(
            brush = Brush.verticalGradient(
                colors = listOf(
                    resolvedStyle.fallbackSurfaceColor,
                    resolvedStyle.fallbackSurfaceColor.copy(
                        alpha = (resolvedStyle.fallbackSurfaceColor.alpha + 0.10f).coerceAtMost(0.95f)
                    )
                )
            ),
            shape = shape
        )
    }

    this
        .clip(shape)
        .then(blurLayerModifier)
        .drawWithContent {
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(resolvedStyle.topSheenColor, Color.Transparent),
                    startY = 0f,
                    endY = size.height * 0.38f
                )
            )
            drawContent()
        }
        .border(
            width = resolvedStyle.borderWidth,
            brush = Brush.verticalGradient(
                colors = listOf(resolvedStyle.borderTopColor, resolvedStyle.borderBottomColor)
            ),
            shape = shape
        )
}

/**
 * Composable container for Frosted Glass UI cards and floating surfaces.
 * Built directly on [Modifier.frostedGlass] so every card shares identical Haze blur optics,
 * semi-transparent surface tinting, specular edge sheen, and subtle light border.
 */
@Composable
fun FrostedGlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(26.dp),
    isDark: Boolean = LocalIsDarkTheme.current,
    tintColor: Color? = null,
    alphaFill: Float? = null,
    blurRadius: Dp = 28.dp,
    accentBorderTint: Color? = null,
    borderWidth: Dp = 1.dp,
    style: FrostedGlassStyle? = null,
    hazeState: HazeState? = null,
    useLocalHaze: Boolean = true,
    progressive: HazeProgressive? = null,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val resolvedStyle = style ?: run {
        val base = FrostedGlassDefaults.card(
            isDark = isDark,
            accentBorderTint = accentBorderTint,
            blurRadius = blurRadius
        )
        val effectiveSurface = when {
            tintColor != null && alphaFill != null -> tintColor.copy(alpha = alphaFill.coerceIn(0.18f, 0.72f))
            tintColor != null -> tintColor.copy(alpha = base.surfaceColor.alpha)
            alphaFill != null -> base.surfaceColor.copy(alpha = alphaFill.coerceIn(0.18f, 0.72f))
            else -> base.surfaceColor
        }
        base.copy(
            surfaceColor = effectiveSurface,
            borderWidth = borderWidth,
            fallbackSurfaceColor = effectiveSurface.copy(
                alpha = (effectiveSurface.alpha + 0.24f).coerceAtMost(0.88f)
            )
        )
    }

    val finalModifier = modifier
        .frostedGlass(
            shape = shape,
            style = resolvedStyle,
            hazeState = hazeState,
            useLocalHaze = useLocalHaze,
            progressive = progressive
        )
        .let { mod ->
            if (onClick != null) mod.clickable(onClick = onClick) else mod
        }

    Box(modifier = finalModifier, content = content)
}

/**
 * Full-bleed static Mesh Gradient canvas driven by the active [AppThemeSpec] (or cover-synced orbs).
 */
@Composable
fun LiquidMeshBackdrop(
    modifier: Modifier = Modifier,
    baseColor: Color = LocalAppThemeSpec.current.baseDark,
    orb1Color: Color = LocalAppThemeSpec.current.meshOrb1,
    orb2Color: Color = LocalAppThemeSpec.current.meshOrb2,
    orb3Color: Color = LocalAppThemeSpec.current.meshOrb3,
    orb4Color: Color = LocalAppThemeSpec.current.meshOrb4,
    intensity: Float = 1f
) {
    val animBase by animateColorAsState(baseColor, tween(650), label = "mesh_base")
    val animOrb1 by animateColorAsState(orb1Color, tween(700), label = "mesh_orb1")
    val animOrb2 by animateColorAsState(orb2Color, tween(700), label = "mesh_orb2")
    val animOrb3 by animateColorAsState(orb3Color, tween(700), label = "mesh_orb3")
    val animOrb4 by animateColorAsState(orb4Color, tween(700), label = "mesh_orb4")

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .background(animBase)
    ) {
        val w = size.width
        val h = size.height
        val safeIntensity = intensity.coerceIn(0f, 1.2f)

        val c1 = Offset(x = w * 0.84f, y = h * 0.14f)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    animOrb1.copy(alpha = 0.48f * safeIntensity),
                    animOrb1.copy(alpha = 0.16f * safeIntensity),
                    Color.Transparent
                ),
                center = c1,
                radius = w * 0.85f
            ),
            radius = w * 0.85f,
            center = c1
        )

        val c2 = Offset(x = w * 0.16f, y = h * 0.32f)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    animOrb2.copy(alpha = 0.40f * safeIntensity),
                    animOrb2.copy(alpha = 0.12f * safeIntensity),
                    Color.Transparent
                ),
                center = c2,
                radius = w * 0.78f
            ),
            radius = w * 0.78f,
            center = c2
        )

        val c3 = Offset(x = w * 0.78f, y = h * 0.78f)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    animOrb3.copy(alpha = 0.38f * safeIntensity),
                    animOrb3.copy(alpha = 0.10f * safeIntensity),
                    Color.Transparent
                ),
                center = c3,
                radius = w * 0.82f
            ),
            radius = w * 0.82f,
            center = c3
        )

        val c4 = Offset(x = w * 0.18f, y = h * 0.86f)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    animOrb4.copy(alpha = 0.34f * safeIntensity),
                    animOrb4.copy(alpha = 0.09f * safeIntensity),
                    Color.Transparent
                ),
                center = c4,
                radius = w * 0.74f
            ),
            radius = w * 0.74f,
            center = c4
        )
    }
}

/**
 * Interactive Reactive Liquid Audio Waveform Visualizer + Scrubber.
 */
@Composable
fun ReactiveWaveformVisualizer(
    progress: Float,
    isPlaying: Boolean,
    playbackSpeed: Float,
    bookSeed: Int,
    activeStartColor: Color = LocalAppThemeSpec.current.primary,
    activeEndColor: Color = LocalAppThemeSpec.current.secondary,
    inactiveColor: Color = Color.White.copy(alpha = 0.22f),
    onSeekFraction: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val themeSpec = LocalAppThemeSpec.current
    val layoutDirection = LocalLayoutDirection.current
    val isRtl = layoutDirection == LayoutDirection.Rtl
    val barCount = 40
    val baseProfile = remember(bookSeed) {
        List(barCount) { idx ->
            val t = idx.toFloat() / barCount.toFloat()
            val wave1 = sin((t * 14f + (bookSeed % 7)) * 1.1f)
            val wave2 = cos((t * 29f + (bookSeed % 13)) * 0.85f)
            val envelope = sin(t * PI).toFloat().coerceIn(0.28f, 1f)
            (0.26f + 0.56f * abs(wave1 * 0.65f + wave2 * 0.35f) * envelope).coerceIn(0.18f, 0.96f)
        }
    }

    val animPhase = if (isPlaying) {
        val infiniteTransition = rememberInfiniteTransition(label = "waveform_pulse")
        val phaseValue by infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = (2f * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(
                    durationMillis = (1100f / playbackSpeed.coerceIn(0.5f, 2.0f)).toInt().coerceIn(450, 2200),
                    easing = LinearEasing
                ),
                repeatMode = RepeatMode.Restart
            ),
            label = "waveform_phase"
        )
        phaseValue
    } else {
        0f
    }

    var dragFraction by remember { mutableFloatStateOf(-1f) }
    val displayFraction = if (dragFraction >= 0f) dragFraction else progress.coerceIn(0f, 1f)

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(44.dp)
            .pointerInput(isRtl) {
                detectTapGestures { offset ->
                    val raw = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                    onSeekFraction(if (isRtl) 1f - raw else raw)
                }
            }
            .pointerInput(isRtl) {
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        val raw = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                        dragFraction = if (isRtl) 1f - raw else raw
                    },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        val raw = (change.position.x / size.width.toFloat()).coerceIn(0f, 1f)
                        dragFraction = if (isRtl) 1f - raw else raw
                    },
                    onDragEnd = {
                        if (dragFraction >= 0f) {
                            onSeekFraction(dragFraction)
                            dragFraction = -1f
                        }
                    },
                    onDragCancel = {
                        dragFraction = -1f
                    }
                )
            }
    ) {
        val gap = 3.5.dp.toPx()
        val barWidth = ((size.width - gap * (barCount - 1)) / barCount).coerceAtLeast(2.dp.toPx())
        val activeBrush = Brush.horizontalGradient(
            colors = if (isRtl) {
                listOf(activeEndColor, activeStartColor, themeSpec.meshOrb2)
            } else {
                listOf(themeSpec.meshOrb2, activeStartColor, activeEndColor)
            }
        )

        for (i in 0 until barCount) {
            val rawFraction = i.toFloat() / (barCount - 1).toFloat()
            val barFraction = if (isRtl) 1f - rawFraction else rawFraction
            val isPlayed = barFraction <= displayFraction
            val baseHeight = baseProfile[if (isRtl) (barCount - 1 - i) else i]

            val dynamicMod = if (isPlaying) {
                val distFromHead = abs(barFraction - displayFraction)
                val headBoost = (1f - (distFromHead * 7f).coerceIn(0f, 1f)) * 0.34f
                val pulse = 0.80f + 0.24f * sin(animPhase + i * 0.55f)
                (baseHeight * pulse + headBoost).coerceIn(0.18f, 1.0f)
            } else {
                baseHeight * 0.72f
            }

            val barH = size.height * dynamicMod
            val top = (size.height - barH) / 2f
            val left = i * (barWidth + gap)

            if (isPlayed) {
                drawRoundRect(
                    brush = activeBrush,
                    topLeft = Offset(left, top),
                    size = Size(barWidth, barH),
                    cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
                )
            } else {
                drawRoundRect(
                    color = inactiveColor,
                    topLeft = Offset(left, top),
                    size = Size(barWidth, barH),
                    cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
                )
            }
        }
    }
}

/**
 * Compact 5-bar live reactive visualizer used inside the Persistent Frosted Mini-Player.
 */
@Composable
fun MiniWaveformBars(
    isPlaying: Boolean,
    barColor: Color = LocalAppThemeSpec.current.primary,
    secondaryBarColor: Color = LocalAppThemeSpec.current.secondary,
    modifier: Modifier = Modifier
) {
    val phase = if (isPlaying) {
        val infiniteTransition = rememberInfiniteTransition(label = "mini_wave")
        val phaseValue by infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = (2f * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 950, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "mini_wave_phase"
        )
        phaseValue
    } else {
        0f
    }

    Canvas(modifier = modifier) {
        val count = 5
        val gap = 2.5.dp.toPx()
        val bw = ((size.width - gap * (count - 1)) / count).coerceAtLeast(2.dp.toPx())
        for (i in 0 until count) {
            val hFrac = if (isPlaying) {
                0.28f + 0.72f * ((sin(phase + i * 0.9f) + 1f) / 2f)
            } else {
                listOf(0.35f, 0.65f, 0.45f, 0.72f, 0.35f)[i]
            }
            val bh = size.height * hFrac
            val top = (size.height - bh) / 2f
            drawRoundRect(
                color = if (i % 2 == 0) barColor else secondaryBarColor,
                topLeft = Offset(i * (bw + gap), top),
                size = Size(bw, bh),
                cornerRadius = CornerRadius(bw / 2f, bw / 2f)
            )
        }
    }
}

/**
 * Glowing theme-reactive gradient circular pill button for primary Cadence actions.
 */
@Composable
fun LiquidGradientButtonBox(
    modifier: Modifier = Modifier,
    shape: Shape = CircleShape,
    enabled: Boolean = true,
    onClick: () -> Unit,
    content: @Composable BoxScope.() -> Unit
) {
    val themeSpec = LocalAppThemeSpec.current
    val gradient = if (enabled) {
        Brush.horizontalGradient(
            colors = listOf(themeSpec.meshOrb2, themeSpec.primary, themeSpec.secondary)
        )
    } else {
        Brush.horizontalGradient(colors = listOf(Color(0x44FFFFFF), Color(0x33FFFFFF)))
    }
    Box(
        modifier = modifier
            .clip(shape)
            .background(gradient, shape)
            .border(1.dp, Color.White.copy(alpha = if (enabled) 0.38f else 0.12f), shape)
            .clickable(enabled = enabled, onClick = onClick),
        content = content
    )
}
