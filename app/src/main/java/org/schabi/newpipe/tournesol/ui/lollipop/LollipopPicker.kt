package org.schabi.newpipe.tournesol.ui.lollipop

import android.view.View
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitTouchSlopOrCancellation
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableIntState
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.schabi.newpipe.R
import org.schabi.newpipe.tournesol.COMPACT_MAIN_CRITERION_ID
import org.schabi.newpipe.tournesol.CriteriaScore
import org.schabi.newpipe.tournesol.ui.CompareCriterion
import org.schabi.newpipe.tournesol.ui.EXTRA_CRITERIA
import org.schabi.newpipe.tournesol.ui.LocalCompareScale
import org.schabi.newpipe.tournesol.ui.compactDescriptionRes

@Composable
internal fun LollipopPicker(
    scores: Map<String, Int>,
    onScoreChange: (String, Int) -> Unit,
    mainScore: Int,
    onMainScoreChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
    hoistedActiveIndex: MutableIntState? = null,
    hoistedDragScore: MutableState<Int?>? = null,
    showDescription: Boolean = true
) {
    val density = LocalDensity.current
    val hostView = LocalView.current
    val dimensions = remember {
        EXTRA_CRITERIA + CompareCriterion(
            id = COMPACT_MAIN_CRITERION_ID,
            labelRes = R.string.compare_criteria_largely_recommended,
            iconRes = R.drawable.logo_small
        )
    }
    val bars = dimensions.map { lollipopDimension(it) }
    val currentOnScoreChange by rememberUpdatedState(onScoreChange)
    val currentOnMainScoreChange by rememberUpdatedState(onMainScoreChange)
    val style = LollipopBarStyle(
        barWidth = with(density) { 12.dp.toPx() },
        topPaddingPx = with(density) { 22.dp.toPx() },
        bottomPaddingPx = with(density) { 22.dp.toPx() },
        zeroLineColor = colorResource(R.color.tournesol_content),
        head = lollipopHeadStyle(LollipopHeadVariant.BAR)
    )
    val totalHeight = 160.dp
    val activeIndex = hoistedActiveIndex ?: remember { mutableIntStateOf(-1) }
    val dragScore = hoistedDragScore ?: remember { mutableStateOf<Int?>(null) }
    val pendingTap = remember { mutableStateOf<PendingTap?>(null) }
    val controller = LollipopBarController(
        criteria = dimensions,
        activeIndex = activeIndex,
        dragScore = dragScore,
        pendingTap = pendingTap,
        onMainScoreChange = { currentOnMainScoreChange(it) },
        onScoreChange = { criterionId, value -> currentOnScoreChange(criterionId, value) }
    )

    Column(modifier = modifier.fillMaxWidth()) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(totalHeight)
                .lollipopBarGesture(hostView, controller, style)
        ) {
            drawLollipopBars(
                bars = bars,
                scoreOf = { criterionScore(it, mainScore, scores) },
                activeIndex = activeIndex.intValue,
                style = style
            )
        }
        if (showDescription) {
            LollipopDescriptionRow(activeIndex = activeIndex.intValue)
        }
    }
}

private class LollipopBarStyle(
    val barWidth: Float,
    val topPaddingPx: Float,
    val bottomPaddingPx: Float,
    val zeroLineColor: Color,
    val head: LollipopHeadStyle
) {
    fun axis(height: Float): LollipopBarAxis = lollipopBarAxis(height, topPaddingPx, bottomPaddingPx, head.metrics.circleRadius)
}

private fun Modifier.lollipopBarGesture(
    hostView: View,
    controller: LollipopBarController,
    style: LollipopBarStyle
): Modifier = pointerInput(Unit) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        hostView.parent?.requestDisallowInterceptTouchEvent(true)
        val axis = style.axis(size.height.toFloat())
        val i = controller.press(down.position.x, size.width.toFloat())

        // Wait for either touch slop (→ drag) or release (→ tap).
        val slopChange = awaitTouchSlopOrCancellation(down.id) { c, _ ->
            c.consume()
        }
        if (slopChange != null) {
            controller.startDrag(i, axis.scoreAt(slopChange.position.y))
            drag(slopChange.id) { change ->
                controller.drag(i, axis.scoreAt(change.position.y))
                change.consume()
            }
            controller.endDrag()
        } else {
            val releasedAt = currentEvent.changes
                .firstOrNull { it.id == down.id }
                ?.uptimeMillis
                ?: down.uptimeMillis
            controller.tap(i, releasedAt)
        }
    }
}

private fun DrawScope.drawLollipopBars(
    bars: List<LollipopDimension>,
    scoreOf: (String) -> Int,
    activeIndex: Int,
    style: LollipopBarStyle
) {
    val n = bars.size
    val w = size.width
    val axis = style.axis(size.height)
    val zeroY = axis.zeroY
    val slotWidth = w / n

    // Zero line
    drawLine(
        color = style.zeroLineColor.copy(alpha = 0.25f),
        start = Offset(slotWidth * 0.3f, zeroY),
        end = Offset(w - slotWidth * 0.3f, zeroY),
        strokeWidth = 1.dp.toPx()
    )

    for (i in 0 until n) {
        val score = scoreOf(bars[i].id)
        val color = bars[i].color
        val cx = slotWidth * (i + 0.5f)
        val cy = axis.positionOf(score)

        // Bar
        drawLine(
            color = color,
            start = Offset(cx, zeroY),
            end = Offset(cx, cy),
            strokeWidth = style.barWidth,
            cap = StrokeCap.Butt
        )

        drawLollipopHead(
            center = Offset(cx, cy),
            dimension = bars[i],
            state = LollipopHeadState(score = score, selected = i == activeIndex),
            style = style.head
        )
    }
}

@Composable
internal fun LollipopPickerWithIntro(
    pairKey: Any?,
    scores: Map<String, Int>,
    onScoreChange: (String, Int) -> Unit,
    mainScore: Int,
    onMainScoreChange: (Int) -> Unit,
    mainSubmitted: Boolean,
    submitInProgress: Boolean,
    modifier: Modifier = Modifier,
    hoistedDragScore: MutableState<Int?>? = null,
    hoistedPhase: MutableIntState? = null,
    progress: ComparePickerProgress = remember { ComparePickerProgress() },
    showDescription: Boolean = true,
    onSubmit1Request: ((String, Int, () -> Unit) -> Unit)? = null,
    onSubmitExtrasBatch: ((List<CriteriaScore>, () -> Unit) -> Unit)? = null
) {
    val phase = hoistedPhase ?: remember { mutableIntStateOf(1) }
    val phase1ActiveIndex = progress.activeIndex
    val touchedCriteria = progress.touchedCriteria
    val allExtrasDone = progress.allExtrasDone
    val submittedCriteria = progress.submittedCriteria
    val submittedExtraScores = progress.submittedExtraScores
    val mainUnsaved = progress.mainUnsaved
    LaunchedEffect(pairKey) {
        if (progress.pairKey != pairKey) {
            progress.pairKey = pairKey
            phase.intValue = 1
            phase1ActiveIndex.intValue = EXTRA_CRITERIA.size
            touchedCriteria.value = emptySet()
            allExtrasDone.value = false
            submittedCriteria.value = emptySet()
            submittedExtraScores.value = emptyMap()
            mainUnsaved.value = false
        }
    }

    if (phase.intValue == 1) {
        LargelyRecommendedSlider(
            mainScore = mainScore,
            onMainScoreChange = onMainScoreChange,
            scores = scores,
            onScoreChange = onScoreChange,
            activeIndex = phase1ActiveIndex,
            touchedCriteria = touchedCriteria,
            allExtrasDone = allExtrasDone,
            onSubmit1 = { criterionId, value, onSaved ->
                mainUnsaved.value = true
                submittedCriteria.value = submittedCriteria.value - criterionId
                onSubmit1Request?.invoke(criterionId, value) {
                    mainUnsaved.value = false
                    submittedCriteria.value = submittedCriteria.value + criterionId
                    onSaved()
                }
            },
            submitInProgress = submitInProgress,
            isMainSaved = mainSubmitted && !mainUnsaved.value,
            onSubmitExtrasBatch = { batch ->
                onSubmitExtrasBatch?.invoke(batch) {
                    submittedCriteria.value =
                        submittedCriteria.value + batch.map { it.criteria }
                    submittedExtraScores.value =
                        submittedExtraScores.value + batch.associate { it.criteria to it.score }
                }
            },
            submittedCriteria = submittedCriteria,
            submittedExtraScores = submittedExtraScores.value,
            hoistedDragScore = hoistedDragScore,
            modifier = modifier
        )
    } else {
        LollipopPicker(
            scores = scores,
            onScoreChange = onScoreChange,
            mainScore = mainScore,
            onMainScoreChange = onMainScoreChange,
            modifier = modifier,
            hoistedActiveIndex = phase1ActiveIndex,
            hoistedDragScore = hoistedDragScore,
            showDescription = showDescription
        )
    }
}

@Composable
internal fun LollipopDescriptionRow(
    activeIndex: Int,
    modifier: Modifier = Modifier
) {
    val dimensions = remember {
        EXTRA_CRITERIA + CompareCriterion(
            id = COMPACT_MAIN_CRITERION_ID,
            labelRes = R.string.compare_criteria_largely_recommended,
            iconRes = R.drawable.logo_small
        )
    }
    if (activeIndex !in dimensions.indices) {
        CompactInitialPromptHeader(
            modifier = modifier.padding(horizontal = 12.dp, vertical = 6.dp)
        )
        return
    }
    val criterion = dimensions[activeIndex]
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Image(
            painter = painterResource(criterion.iconRes),
            contentDescription = null,
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(criterion.labelRes),
                style = MaterialTheme.typography.labelMedium.copy(fontSize = 11.sp, lineHeight = 14.sp),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = stringResource(compactDescriptionRes(criterion.id)),
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp, lineHeight = 14.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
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
