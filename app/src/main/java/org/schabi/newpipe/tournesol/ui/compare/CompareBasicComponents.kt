package org.schabi.newpipe.tournesol.ui.compare

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.schabi.newpipe.R
import org.schabi.newpipe.tournesol.ui.login.messageRes
import org.schabi.newpipe.ui.components.common.LoadingIndicator

private const val WEEKLY_GOAL = 2500
private const val DAILY_GOAL = 2
private const val GOAL_RING_MAX_FONT_GROWTH = 1.4f

@Composable
private fun GoalRing(
    current: Int?,
    goal: Int,
    label: String,
    ringColor: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.primary,
    modifier: Modifier = Modifier
) {
    val progress = (current ?: 0).toFloat() / goal

    val scale = LocalCompareScale.current
    val animatedProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 600, easing = LinearOutSlowInEasing),
        label = "goalRing"
    )
    val trackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)
    val density = LocalDensity.current
    val ringSize = 44.dp * scale * density.fontScale.coerceIn(1f, GOAL_RING_MAX_FONT_GROWTH)
    val valueSize = with(density) { (ringSize * 0.3f).toSp() }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier.semantics(mergeDescendants = true) {}
    ) {
        Box(contentAlignment = Alignment.Center) {
            Canvas(modifier = Modifier.size(ringSize)) {
                val stroke = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round)
                val arcTopLeft = Offset(stroke.width / 2, stroke.width / 2)
                val arcSize = Size(size.width - stroke.width, size.height - stroke.width)
                drawArc(
                    color = trackColor,
                    startAngle = -90f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = arcTopLeft,
                    size = arcSize,
                    style = stroke
                )
                drawArc(
                    color = ringColor,
                    startAngle = -90f,
                    sweepAngle = animatedProgress * 360f,
                    useCenter = false,
                    topLeft = arcTopLeft,
                    size = arcSize,
                    style = stroke
                )
            }
            Text(
                text = current?.toString() ?: "\u2013",
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = FontWeight.SemiBold
                ),
                color = if (progress >= 1f) ringColor else MaterialTheme.colorScheme.onSurface,
                fontSize = valueSize,
                maxLines = 1
            )
        }
        Spacer(modifier = Modifier.height(4.dp * scale))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
    }
}

@Composable
internal fun UserGreetingBanner(
    username: String?,
    comparisonCount: Int?,
    weeklyComparisons: Int?,
    dailyComparisons: Int?,
    onLogin: () -> Unit,
    onRegister: () -> Unit
) {
    val scale = LocalCompareScale.current
    if (username != null) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp * scale),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp * scale)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.compare_greeting, username),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (comparisonCount != null) {
                    Text(
                        text = stringResource(R.string.compare_greeting_comparisons, comparisonCount),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(16.dp * scale)
            ) {
                GoalRing(
                    current = dailyComparisons,
                    goal = DAILY_GOAL,
                    label = stringResource(R.string.compare_goal_daily),
                    ringColor = MaterialTheme.colorScheme.tertiary
                )
                GoalRing(
                    current = weeklyComparisons,
                    goal = WEEKLY_GOAL,
                    label = stringResource(R.string.compare_goal_weekly)
                )
            }
        }
    } else {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp * scale),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp * scale)
        ) {
            Text(
                text = stringResource(R.string.compare_login_prompt),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
                modifier = Modifier.weight(1f)
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp * scale)) {
                Button(
                    onClick = onLogin,
                    contentPadding = PaddingValues(horizontal = 16.dp * scale, vertical = 6.dp * scale)
                ) {
                    Text(text = stringResource(R.string.tournesol_login_button))
                }
                OutlinedButton(
                    onClick = onRegister,
                    contentPadding = PaddingValues(horizontal = 16.dp * scale, vertical = 6.dp * scale)
                ) {
                    Text(text = stringResource(R.string.tournesol_register_button))
                }
            }
        }
    }
}

@Composable
internal fun CompareStatusPanel(
    status: CompareScreenStatus,
    onRetry: () -> Unit
) {
    if (status == CompareScreenStatus.NeedsLogin || status == CompareScreenStatus.Ready) {
        return
    }
    val scale = LocalCompareScale.current
    val textColor = MaterialTheme.colorScheme.onSurfaceVariant
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp * scale, vertical = 32.dp * scale),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp * scale)
    ) {
        if (status is CompareScreenStatus.NoPair) {
            Text(
                text = stringResource(status.messageRes),
                style = MaterialTheme.typography.bodyMedium,
                color = textColor,
                textAlign = TextAlign.Center
            )
            OutlinedButton(onClick = onRetry) {
                Text(text = stringResource(R.string.retry))
            }
        } else {
            LoadingIndicator()
        }
    }
}

@Composable
internal fun CompactInitialPromptHeader(
    modifier: Modifier = Modifier
) {
    val scale = LocalCompareScale.current
    val template = stringResource(R.string.compare_compact_initial_prompt)
    val parts = template.split("%1\$s", limit = 2)
    val prefix = parts.getOrNull(0).orEmpty()
    val suffix = parts.getOrNull(1).orEmpty()
    val textStyle = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp)
    val textColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.72f)
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Start,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (prefix.isNotEmpty()) {
            Text(
                text = prefix,
                style = textStyle,
                color = textColor,
                textAlign = TextAlign.Start
            )
        }
        Image(
            painter = painterResource(R.drawable.logo_small),
            contentDescription = null,
            modifier = Modifier
                .padding(horizontal = 4.dp * scale)
                .size(16.dp * scale)
        )
        if (suffix.isNotEmpty()) {
            Text(
                text = suffix,
                style = textStyle,
                color = textColor,
                textAlign = TextAlign.Start,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
internal fun compareMetaTitleColor(): Color {
    return MaterialTheme.colorScheme.onSurface.copy(alpha = 0.94f)
}

@Composable
internal fun compareMetaUploaderColor(): Color {
    return lerp(
        MaterialTheme.colorScheme.onSurfaceVariant,
        MaterialTheme.colorScheme.primary,
        0.26f
    ).copy(alpha = 0.82f)
}

@Composable
internal fun shadedAccent(accent: Color): Color {
    return colorResource(R.color.tournesol_accent_shade).compositeOver(accent)
}

@Composable
internal fun rememberPlayingPulse(): State<Float> = rememberInfiniteTransition(label = "playing").animateFloat(
    initialValue = 1f,
    targetValue = 1f,
    animationSpec = infiniteRepeatable(
        keyframes {
            durationMillis = 2400
            1f at 1400 using FastOutSlowInEasing
            0.8f at 1900 using FastOutSlowInEasing
        }
    ),
    label = "playingAlpha"
)
