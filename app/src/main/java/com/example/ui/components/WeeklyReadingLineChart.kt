package com.example.ui.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material3.MaterialTheme
import com.example.R
import com.example.ui.theme.LocalActiveLocale
import com.example.ui.theme.LocalAppThemeSpec
import com.example.ui.theme.LocalIsDarkTheme
import com.example.viewmodel.DailyReadingStat
import com.patrykandpatrick.vico.compose.cartesian.CartesianChartHost
import com.patrykandpatrick.vico.compose.cartesian.axis.rememberAxisGuidelineComponent
import com.patrykandpatrick.vico.compose.cartesian.axis.rememberAxisLabelComponent
import com.patrykandpatrick.vico.compose.cartesian.axis.rememberBottom
import com.patrykandpatrick.vico.compose.cartesian.axis.rememberStart
import com.patrykandpatrick.vico.compose.cartesian.layer.point
import com.patrykandpatrick.vico.compose.cartesian.layer.rememberLine
import com.patrykandpatrick.vico.compose.cartesian.layer.rememberLineCartesianLayer
import com.patrykandpatrick.vico.compose.cartesian.rememberCartesianChart
import com.patrykandpatrick.vico.compose.cartesian.rememberVicoScrollState
import com.patrykandpatrick.vico.compose.common.component.rememberShapeComponent
import com.patrykandpatrick.vico.compose.common.fill
import com.patrykandpatrick.vico.compose.common.shader.verticalGradient
import com.patrykandpatrick.vico.compose.common.shape.toVicoShape
import com.patrykandpatrick.vico.core.cartesian.axis.HorizontalAxis
import com.patrykandpatrick.vico.core.cartesian.axis.VerticalAxis
import com.patrykandpatrick.vico.core.cartesian.data.CartesianChartModelProducer
import com.patrykandpatrick.vico.core.cartesian.data.CartesianLayerRangeProvider
import com.patrykandpatrick.vico.core.cartesian.data.CartesianValueFormatter
import com.patrykandpatrick.vico.core.cartesian.data.lineSeries
import com.patrykandpatrick.vico.core.cartesian.layer.LineCartesianLayer
import com.patrykandpatrick.vico.core.common.shader.ShaderProvider
import androidx.compose.foundation.shape.CircleShape
import java.text.SimpleDateFormat
import java.util.Date
import kotlin.math.ceil
import kotlin.math.roundToInt

/**
 * Native Jetpack Compose weekly reading habits line chart powered by Vico,
 * visualizing daily minutes spent reading over the last 7 days.
 */
@Composable
fun WeeklyReadingLineChart(
    dailyActivity: List<DailyReadingStat>,
    modifier: Modifier = Modifier,
    chartHeight: Dp = 152.dp
) {
    val themeSpec = LocalAppThemeSpec.current
    val activeLocale = LocalActiveLocale.current
    val todayLabel = stringResource(R.string.insights_today)
    val minuteUnitSuffix = stringResource(R.string.insights_minutes_short, "")
    val weekdayFormatter = remember(activeLocale) { SimpleDateFormat("EEE", activeLocale) }

    val safeDays = remember(dailyActivity) {
        if (dailyActivity.isNotEmpty()) dailyActivity else emptyList()
    }
    if (safeDays.isEmpty()) return

    val minutesSeries = remember(safeDays) {
        safeDays.map { stat ->
            (stat.durationMs.toDouble() / 60_000.0).coerceAtLeast(0.0)
        }
    }

    val maxMinutes = remember(minutesSeries) {
        val peak = minutesSeries.maxOrNull() ?: 0.0
        when {
            peak <= 0.0 -> 10.0
            peak < 4.0 -> 5.0
            else -> ceil(peak * 1.25).coerceAtLeast(5.0)
        }
    }

    val dayLabels = remember(safeDays, activeLocale, todayLabel) {
        safeDays.map { stat ->
            if (stat.isToday) todayLabel else weekdayFormatter.format(Date(stat.dayKey))
        }
    }

    val modelProducer = remember { CartesianChartModelProducer() }
    LaunchedEffect(minutesSeries) {
        modelProducer.runTransaction {
            lineSeries {
                series(x = safeDays.indices.toList(), y = minutesSeries)
            }
        }
    }

    val bottomFormatter = remember(dayLabels) {
        CartesianValueFormatter { _, value, _ ->
            dayLabels.getOrElse(value.roundToInt()) { "" }
        }
    }
    val startFormatter = remember(activeLocale, minuteUnitSuffix) {
        CartesianValueFormatter { _, value, _ ->
            val rounded = if (value in 0.01..0.99) {
                formatLocalizedNumber(1, activeLocale)
            } else {
                formatLocalizedNumber(value.roundToInt(), activeLocale)
            }
            "$rounded$minuteUnitSuffix"
        }
    }

    val rangeProvider = remember(maxMinutes) {
        CartesianLayerRangeProvider.fixed(minY = 0.0, maxY = maxMinutes)
    }

    val isDark = LocalIsDarkTheme.current
    val axisLabel = rememberAxisLabelComponent(
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textSize = 11.sp
    )
    val startGuideline = rememberAxisGuidelineComponent(
        fill = fill(themeSpec.dividerColor),
        thickness = 1.dp
    )

    val line = LineCartesianLayer.rememberLine(
        fill = LineCartesianLayer.LineFill.single(fill(themeSpec.secondary)),
        stroke = LineCartesianLayer.LineStroke.Continuous(thicknessDp = 2.6f),
        areaFill = LineCartesianLayer.AreaFill.single(
            fill = fill(
                ShaderProvider.verticalGradient(
                    arrayOf(
                        themeSpec.primary.copy(alpha = if (isDark) 0.36f else 0.28f),
                        themeSpec.secondary.copy(alpha = if (isDark) 0.14f else 0.10f),
                        Color.Transparent
                    )
                )
            )
        ),
        pointConnector = LineCartesianLayer.PointConnector.cubic(curvature = 0.35f),
        pointProvider = LineCartesianLayer.PointProvider.single(
            LineCartesianLayer.point(
                component = rememberShapeComponent(
                    fill = fill(themeSpec.secondary),
                    shape = CircleShape.toVicoShape(),
                    strokeFill = fill(if (isDark) Color.White else themeSpec.baseDark),
                    strokeThickness = 1.5.dp
                ),
                size = 7.dp
            )
        )
    )

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        CartesianChartHost(
            chart = rememberCartesianChart(
                rememberLineCartesianLayer(
                    lineProvider = LineCartesianLayer.LineProvider.series(line),
                    rangeProvider = rangeProvider
                ),
                startAxis = VerticalAxis.rememberStart(
                    label = axisLabel,
                    line = null,
                    tick = null,
                    guideline = startGuideline,
                    valueFormatter = startFormatter,
                    itemPlacer = VerticalAxis.ItemPlacer.count({ 4 })
                ),
                bottomAxis = HorizontalAxis.rememberBottom(
                    label = axisLabel,
                    line = rememberAxisGuidelineComponent(
                        fill = fill(themeSpec.innerBorder),
                        thickness = 1.dp
                    ),
                    tick = null,
                    guideline = null,
                    valueFormatter = bottomFormatter,
                    itemPlacer = HorizontalAxis.ItemPlacer.aligned()
                )
            ),
            modelProducer = modelProducer,
            scrollState = rememberVicoScrollState(scrollEnabled = false),
            modifier = modifier
                .fillMaxWidth()
                .height(chartHeight)
        )
    }
}
