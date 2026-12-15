package com.example.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DirectionsBike
import androidx.compose.material.icons.automirrored.rounded.DirectionsRun
import androidx.compose.material.icons.automirrored.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Pool
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.material.icons.rounded.SportsScore
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.WeightLog
import com.example.data.model.WorkoutCategory
import com.example.ui.theme.LocalMetricColors
import com.example.ui.viewmodel.DailyTrendPoint
import com.example.ui.viewmodel.TrendMetric
import kotlin.math.max
import kotlin.math.roundToInt

fun WorkoutCategory.icon(): ImageVector = when (this) {
    WorkoutCategory.RUNNING -> Icons.AutoMirrored.Rounded.DirectionsRun
    WorkoutCategory.CYCLING -> Icons.AutoMirrored.Rounded.DirectionsBike
    WorkoutCategory.STRENGTH -> Icons.Rounded.FitnessCenter
    WorkoutCategory.HIIT -> Icons.Rounded.Bolt
    WorkoutCategory.YOGA -> Icons.Rounded.SelfImprovement
    WorkoutCategory.SWIMMING -> Icons.Rounded.Pool
    WorkoutCategory.WALKING -> Icons.AutoMirrored.Rounded.DirectionsWalk
    WorkoutCategory.OTHER -> Icons.Rounded.SportsScore
}

@Composable
fun WorkoutCategory.tintColor(): Color {
    val metrics = LocalMetricColors.current
    return when (this) {
        WorkoutCategory.RUNNING -> metrics.steps
        WorkoutCategory.CYCLING -> metrics.activeMinutes
        WorkoutCategory.STRENGTH -> metrics.calories
        WorkoutCategory.HIIT -> metrics.streakAmber
        WorkoutCategory.YOGA -> metrics.hydration
        WorkoutCategory.SWIMMING -> metrics.activeMinutes
        WorkoutCategory.WALKING -> metrics.steps
        WorkoutCategory.OTHER -> MaterialTheme.colorScheme.primary
    }
}

@Composable
fun ActivityRingsCanvas(
    stepsProgress: Float,
    caloriesProgress: Float,
    minutesProgress: Float,
    overallPercent: Int,
    modifier: Modifier = Modifier
) {
    val metrics = LocalMetricColors.current
    val animatedSteps by animateFloatAsState(
        targetValue = stepsProgress.coerceIn(0f, 1.25f),
        animationSpec = spring(stiffness = Spring.StiffnessLow),
        label = "steps_ring"
    )
    val animatedCalories by animateFloatAsState(
        targetValue = caloriesProgress.coerceIn(0f, 1.25f),
        animationSpec = spring(stiffness = Spring.StiffnessLow),
        label = "calories_ring"
    )
    val animatedMinutes by animateFloatAsState(
        targetValue = minutesProgress.coerceIn(0f, 1.25f),
        animationSpec = spring(stiffness = Spring.StiffnessLow),
        label = "minutes_ring"
    )

    Box(
        modifier = modifier.size(156.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokeWidth = size.minDimension * 0.088f
            val ringGap = strokeWidth * 1.32f
            val center = Offset(size.width / 2f, size.height / 2f)

            val rings = listOf(
                Triple(animatedSteps, metrics.steps, 0),
                Triple(animatedCalories, metrics.calories, 1),
                Triple(animatedMinutes, metrics.activeMinutes, 2)
            )

            rings.forEach { (progress, color, index) ->
                val radius = (size.minDimension / 2f) - strokeWidth / 2f - (index * ringGap)
                if (radius > 4f) {
                    val topLeft = Offset(center.x - radius, center.y - radius)
                    val arcSize = Size(radius * 2f, radius * 2f)
                    drawArc(
                        color = metrics.trackBackground,
                        startAngle = -90f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                    )
                    if (progress > 0.005f) {
                        val sweep = (progress.coerceAtMost(1f)) * 360f
                        drawArc(
                            color = color,
                            startAngle = -90f,
                            sweepAngle = sweep,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                        )
                    }
                }
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "$overallPercent%",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "GOAL",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun WeeklyBarChartCanvas(
    points: List<DailyTrendPoint>,
    metric: TrendMetric,
    goalValue: Float,
    selectedIndex: Int,
    onSelectIndex: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val metrics = LocalMetricColors.current
    val accentColor = when (metric) {
        TrendMetric.MINUTES -> metrics.activeMinutes
        TrendMetric.CALORIES -> metrics.calories
        TrendMetric.STEPS -> metrics.steps
        TrendMetric.HYDRATION -> metrics.hydration
    }
    val trackColor = metrics.trackBackground
    val mutedBarColor = accentColor.copy(alpha = 0.42f)
    val guideLineColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)

    val values = points.map { point ->
        when (metric) {
            TrendMetric.MINUTES -> point.activeMinutes.toFloat()
            TrendMetric.CALORIES -> point.calories.toFloat()
            TrendMetric.STEPS -> point.steps.toFloat()
            TrendMetric.HYDRATION -> point.waterMl / 1000f
        }
    }
    val maxVal = max(values.maxOrNull() ?: 1f, goalValue).coerceAtLeast(1f) * 1.15f

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(180.dp)
            .pointerInput(points.size) {
                detectTapGestures { offset ->
                    if (points.isNotEmpty()) {
                        val bucketWidth = size.width / points.size.toFloat()
                        val tapped = (offset.x / bucketWidth).toInt().coerceIn(0, points.lastIndex)
                        onSelectIndex(tapped)
                    }
                }
            }
    ) {
        if (points.isEmpty()) return@Canvas

        val count = points.size
        val slotWidth = size.width / count
        val barWidth = (slotWidth * 0.46f).coerceAtMost(38.dp.toPx())
        val topPad = 12.dp.toPx()
        val bottomPad = 10.dp.toPx()
        val chartHeight = (size.height - topPad - bottomPad).coerceAtLeast(10f)

        // Goal dashed reference line
        val goalRatio = (goalValue / maxVal).coerceIn(0f, 1f)
        val goalY = topPad + chartHeight * (1f - goalRatio)
        drawLine(
            color = guideLineColor,
            start = Offset(0f, goalY),
            end = Offset(size.width, goalY),
            strokeWidth = 1.5.dp.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
        )

        values.forEachIndexed { index, value ->
            val left = index * slotWidth + (slotWidth - barWidth) / 2f
            val corner = CornerRadius(barWidth / 2f, barWidth / 2f)

            // Background slot pill
            drawRoundRect(
                color = trackColor.copy(alpha = 0.55f),
                topLeft = Offset(left, topPad),
                size = Size(barWidth, chartHeight),
                cornerRadius = corner
            )

            val ratio = (value / maxVal).coerceIn(0f, 1f)
            val barH = (chartHeight * ratio).coerceAtLeast(if (value > 0f) 6.dp.toPx() else 0f)
            if (barH > 0f) {
                val barTop = topPad + chartHeight - barH
                drawRoundRect(
                    color = if (index == selectedIndex) accentColor else mutedBarColor,
                    topLeft = Offset(left, barTop),
                    size = Size(barWidth, barH),
                    cornerRadius = corner
                )
            }
        }
    }
}

@Composable
fun WeightSparklineCanvas(
    logs: List<WeightLog>,
    targetWeightKg: Double,
    modifier: Modifier = Modifier
) {
    val lineColor = MaterialTheme.colorScheme.secondary
    val fillTop = lineColor.copy(alpha = 0.30f)
    val fillBottom = lineColor.copy(alpha = 0.0f)
    val targetLineColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f)
    val dotCenterColor = MaterialTheme.colorScheme.surface

    val chronological = logs.reversed()

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(130.dp)
    ) {
        if (chronological.isEmpty()) return@Canvas
        val weights = chronological.map { it.weightKg }
        val minW = (minOf(weights.min(), targetWeightKg) - 1.5)
        val maxW = (maxOf(weights.max(), targetWeightKg) + 1.5)
        val span = (maxW - minW).coerceAtLeast(1.0)

        val padH = 14.dp.toPx()
        val padV = 16.dp.toPx()
        val drawW = (size.width - padH * 2f).coerceAtLeast(10f)
        val drawH = (size.height - padV * 2f).coerceAtLeast(10f)

        fun yFor(kg: Double): Float {
            val norm = ((kg - minW) / span).toFloat().coerceIn(0f, 1f)
            return padV + drawH * (1f - norm)
        }

        val targetY = yFor(targetWeightKg)
        drawLine(
            color = targetLineColor,
            start = Offset(padH, targetY),
            end = Offset(size.width - padH, targetY),
            strokeWidth = 1.5.dp.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f)
        )

        val coords = chronological.mapIndexed { idx, entry ->
            val x = if (chronological.size == 1) {
                size.width / 2f
            } else {
                padH + drawW * (idx.toFloat() / chronological.lastIndex.toFloat())
            }
            Offset(x, yFor(entry.weightKg))
        }

        if (coords.size >= 2) {
            val linePath = Path().apply {
                moveTo(coords.first().x, coords.first().y)
                for (i in 1 until coords.size) {
                    val prev = coords[i - 1]
                    val cur = coords[i]
                    val midX = (prev.x + cur.x) / 2f
                    cubicTo(midX, prev.y, midX, cur.y, cur.x, cur.y)
                }
            }
            val fillPath = Path().apply {
                addPath(linePath)
                lineTo(coords.last().x, size.height - padV)
                lineTo(coords.first().x, size.height - padV)
                close()
            }
            drawPath(
                path = fillPath,
                brush = Brush.verticalGradient(listOf(fillTop, fillBottom))
            )
            drawPath(
                path = linePath,
                color = lineColor,
                style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
            )
        }

        coords.forEach { point ->
            drawCircle(color = lineColor, radius = 5.dp.toPx(), center = point)
            drawCircle(color = dotCenterColor, radius = 2.4.dp.toPx(), center = point)
        }
    }
}

fun formatMetricValue(point: DailyTrendPoint, metric: TrendMetric): String = when (metric) {
    TrendMetric.MINUTES -> "${point.activeMinutes} min"
    TrendMetric.CALORIES -> "${point.calories} kcal"
    TrendMetric.STEPS -> "%,d steps".format(point.steps)
    TrendMetric.HYDRATION -> String.format("%.2f L", point.waterMl / 1000.0)
}

fun computeOverallGoalPercent(
    steps: Int,
    stepGoal: Int,
    calories: Int,
    calorieGoal: Int,
    minutes: Int,
    minuteGoal: Int
): Int {
    val s = (steps.toFloat() / stepGoal.coerceAtLeast(1)).coerceIn(0f, 1f)
    val c = (calories.toFloat() / calorieGoal.coerceAtLeast(1)).coerceIn(0f, 1f)
    val m = (minutes.toFloat() / minuteGoal.coerceAtLeast(1)).coerceIn(0f, 1f)
    return (((s + c + m) / 3f) * 100f).roundToInt()
}
