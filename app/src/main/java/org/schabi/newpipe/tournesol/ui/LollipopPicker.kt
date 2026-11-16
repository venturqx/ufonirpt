package org.schabi.newpipe.tournesol.ui

import android.view.View
import androidx.annotation.StringRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitTouchSlopOrCancellation
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.fromHtml
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs
import org.schabi.newpipe.R
import org.schabi.newpipe.tournesol.COMPACT_MAIN_CRITERION_ID
import org.schabi.newpipe.tournesol.CriteriaScore
import org.schabi.newpipe.tournesol.SCORE_MAX
import org.schabi.newpipe.tournesol.SCORE_MIN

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

private val SLIDER_BLUE = Color(0xFF4F9EFF)
private val SLIDER_RED = Color(0xFFFF5A5F)
private val SLIDER_SIDE_PADDING = 28.dp

@Composable
private fun LargelyRecommendedSlider(
    mainScore: Int,
    onMainScoreChange: (Int) -> Unit,
    scores: Map<String, Int>,
    onScoreChange: (String, Int) -> Unit,
    activeIndex: MutableIntState,
    touchedCriteria: MutableState<Set<String>>,
    allExtrasDone: MutableState<Boolean>,
    onSubmit1: (String, Int, () -> Unit) -> Unit,
    submitInProgress: Boolean,
    isMainSaved: Boolean,
    onSubmitExtrasBatch: (List<CriteriaScore>) -> Unit,
    submittedCriteria: MutableState<Set<String>>,
    submittedExtraScores: Map<String, Int>,
    modifier: Modifier = Modifier,
    hoistedDragScore: MutableState<Int?>? = null
) {
    val selectedCriterionId = criterionIdAt(activeIndex.intValue)
    val isMain = selectedCriterionId == COMPACT_MAIN_CRITERION_ID
    val currentScore = criterionScore(selectedCriterionId, mainScore, scores)

    val currentOnMainChange by rememberUpdatedState(onMainScoreChange)
    val currentOnExtraChange by rememberUpdatedState(onScoreChange)
    val currentOnSubmit1 by rememberUpdatedState(onSubmit1)
    val currentSubmitInProgress by rememberUpdatedState(submitInProgress)
    val currentIsMainSaved by rememberUpdatedState(isMainSaved)
    val latestScore by rememberUpdatedState(currentScore)
    val dispatchChange: (Int) -> Unit = { v ->
        if (isMain) currentOnMainChange(v) else currentOnExtraChange(selectedCriterionId, v)
    }

    var showCriteriaDesc by remember { mutableStateOf(false) }
    val isDragging = remember { mutableStateOf(false) }
    val isInCancelZone = remember { mutableStateOf(false) }
    LaunchedEffect(activeIndex.intValue) { showCriteriaDesc = false }

    Column(modifier = modifier.fillMaxWidth().padding(bottom = 8.dp)) {
        if (allExtrasDone.value) {
            val batch = touchedExtraScores(touchedCriteria.value, scores)
            SubmitExtrasChip(
                submitting = submitInProgress,
                submitted = batch.isNotEmpty() && batch.all { submittedExtraScores[it.criteria] == it.score },
                everSubmitted = submittedExtraScores.isNotEmpty(),
                onClick = { onSubmitExtrasBatch(batch) }
            )
            LollipopHeadsRow(
                scores = scores,
                mainScore = mainScore,
                activeIndex = activeIndex,
                submittedCriteria = submittedCriteria.value,
                touchedCriteria = touchedCriteria.value,
                modifier = Modifier.padding(top = 4.dp),
                onHeadClick = { idx ->
                    allExtrasDone.value = false
                    activeIndex.intValue = idx
                }
            )
        } else {
            val qualifierLine = buildQualifierLine(selectedCriterionId, currentScore)
            val qualifierText = AnnotatedString.fromHtml(stringResource(qualifierLine.textRes))
            CriterionScoreHeader(
                title = stringResource(criterionQuestionRes(selectedCriterionId)),
                score = currentScore
            )
            CriterionTrack(
                score = currentScore,
                line = qualifierLine,
                qualifier = qualifierText.text,
                dragController = SliderDragController(
                    criterionId = selectedCriterionId,
                    latestScore = { latestScore },
                    dispatchChange = dispatchChange,
                    onSubmit1 = { criterionId, value, onSaved -> currentOnSubmit1(criterionId, value, onSaved) },
                    isSubmitting = { currentSubmitInProgress },
                    isMainSaved = { currentIsMainSaved },
                    touchedCriteria = touchedCriteria,
                    activeIndex = activeIndex,
                    allExtrasDone = allExtrasDone,
                    isDragging = isDragging,
                    isInCancelZone = isInCancelZone,
                    dragScore = hoistedDragScore
                )
            )
            QualifierRow(
                line = qualifierLine,
                qualifier = qualifierText,
                showCancel = isDragging.value && isInCancelZone.value,
                descriptionShown = showCriteriaDesc,
                onToggleDescription = { showCriteriaDesc = !showCriteriaDesc }
            )
            LollipopHeadsRow(
                scores = scores,
                mainScore = mainScore,
                activeIndex = activeIndex,
                submittedCriteria = submittedCriteria.value,
                touchedCriteria = touchedCriteria.value,
                modifier = Modifier.padding(top = 12.dp)
            )
        }
        if (showCriteriaDesc) {
            LollipopDescriptionRow(activeIndex = activeIndex.intValue)
        }
    }
}

@Composable
private fun SubmitExtrasChip(
    submitting: Boolean,
    submitted: Boolean,
    everSubmitted: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 16.dp, bottom = 8.dp),
        horizontalArrangement = Arrangement.Center
    ) {
        val label = when {
            submitted -> stringResource(R.string.compare_submitted_extras)
            submitting -> stringResource(R.string.compare_submitting_extras)
            everSubmitted -> stringResource(R.string.compare_resubmit_extras)
            else -> stringResource(R.string.compare_submit_extras)
        }
        FilterChip(
            selected = !submitted,
            onClick = onClick,
            enabled = !submitting && !submitted,
            label = { Text(text = label) },
            colors = FilterChipDefaults.filterChipColors(),
            shape = RoundedCornerShape(8.dp),
            border = null
        )
    }
}

@Composable
private fun CriterionScoreHeader(title: String, score: Int) {
    val contentColor = colorResource(R.color.tournesol_content)
    val scoreColor = when {
        score < 0 -> shadedAccent(SLIDER_BLUE)
        score > 0 -> shadedAccent(SLIDER_RED)
        else -> contentColor.copy(alpha = 0.55f)
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp, start = 16.dp, end = 16.dp),
        horizontalArrangement = Arrangement.Center
    ) {
        CenteredWithTrailing(
            trailing = {
                Box(modifier = Modifier.width(48.dp)) {
                    Text(
                        text = score.toString(),
                        color = scoreColor,
                        fontSize = 13.sp,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .padding(start = 6.dp)
                    )
                }
            }
        ) {
            Text(
                text = title,
                color = contentColor.copy(alpha = 0.75f),
                fontSize = 13.sp,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
            )
        }
    }
}

@Composable
private fun CenteredWithTrailing(
    trailing: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Layout(contents = listOf(content, trailing), modifier = modifier) { (contentMeasurables, trailingMeasurables), constraints ->
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val trailingPlaceable = trailingMeasurables.first().measure(loose)
        val side = trailingPlaceable.width
        val contentConstraints = if (loose.hasBoundedWidth) {
            loose.copy(maxWidth = (loose.maxWidth - 2 * side).coerceAtLeast(0))
        } else {
            loose
        }
        val contentPlaceable = contentMeasurables.first().measure(contentConstraints)
        val width = contentPlaceable.width + 2 * side
        val height = maxOf(contentPlaceable.height, trailingPlaceable.height)
        layout(width, height) {
            contentPlaceable.placeRelative(side, (height - contentPlaceable.height) / 2)
            trailingPlaceable.placeRelative(side + contentPlaceable.width, (height - trailingPlaceable.height) / 2)
        }
    }
}

@Composable
private fun CriterionTrack(
    score: Int,
    line: QualifierLine,
    qualifier: String,
    dragController: SliderDragController
) {
    val hostView = LocalView.current
    val label = stringResource(criterionLabelRes(dragController.criterionId))
    val state = when {
        line.leftArrow.isNotEmpty() -> stringResource(R.string.compare_score_state_left, score, qualifier)
        line.rightArrow.isNotEmpty() -> stringResource(R.string.compare_score_state_right, score, qualifier)
        else -> stringResource(R.string.compare_score_state_even, score, qualifier)
    }
    val confirmLabel = stringResource(R.string.compare_score_confirm)
    val contentColor = colorResource(R.color.tournesol_content)
    val leftColor = shadedAccent(SLIDER_BLUE)
    val rightColor = shadedAccent(SLIDER_RED)
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(32.dp)
            .sliderDragGesture(hostView, dragController)
            .semantics {
                contentDescription = label
                stateDescription = state
                progressBarRangeInfo = ProgressBarRangeInfo(
                    current = score.toFloat(),
                    range = SCORE_MIN.toFloat()..SCORE_MAX.toFloat()
                )
                setProgress { target ->
                    dragController.adjust(target)
                    true
                }
                onClick(label = confirmLabel) {
                    dragController.confirm()
                    true
                }
            }
    ) {
        drawCriterionTrack(score, contentColor, leftColor, rightColor)
    }
}

private fun Modifier.sliderDragGesture(hostView: View, controller: SliderDragController): Modifier = pointerInput(controller.criterionId) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        if (controller.isSubmitting()) {
            return@awaitEachGesture
        }
        val left = SLIDER_SIDE_PADDING.toPx()
        val right = size.width - left
        fun xToScore(x: Float): Int = positionToScore(x, left, right)
        var verticalLocked = false
        val slopChange = awaitTouchSlopOrCancellation(down.id) { change, overSlop ->
            if (!verticalLocked && abs(overSlop.x) > abs(overSlop.y)) {
                change.consume()
            } else {
                verticalLocked = true
            }
        }
        val isTap = slopChange == null && !verticalLocked &&
            currentEvent.changes.any { it.id == down.id && it.changedToUp() }
        if (slopChange == null && !isTap) {
            return@awaitEachGesture
        }
        val scoreBeforeDrag = controller.latestScore()
        var finalScore = xToScore((slopChange ?: down).position.x)
        val newTouched = controller.start(finalScore)
        if (slopChange != null) {
            hostView.parent?.requestDisallowInterceptTouchEvent(true)
            drag(slopChange.id) { change ->
                finalScore = xToScore(change.position.x)
                controller.move(finalScore, inCancelZone = change.position.y < 0f)
                change.consume()
            }
        }
        controller.release(scoreBeforeDrag, finalScore, newTouched)
    }
}

private fun DrawScope.drawCriterionTrack(
    score: Int,
    contentColor: Color,
    leftColor: Color,
    rightColor: Color
) {
    val trackHeightPx = 6.dp.toPx()
    val thumbWidthPx = 4.dp.toPx()
    val thumbHeightPx = 22.dp.toPx()
    val left = SLIDER_SIDE_PADDING.toPx()
    val right = size.width - left
    val centerX = (left + right) / 2f
    val cy = size.height / 2f
    val trackTop = cy - trackHeightPx / 2f
    val trackRadius = CornerRadius(trackHeightPx / 2f, trackHeightPx / 2f)

    // Background track
    drawRoundRect(
        color = contentColor.copy(alpha = 0.10f),
        topLeft = Offset(left, trackTop),
        size = Size(right - left, trackHeightPx),
        cornerRadius = trackRadius
    )

    // Fill from center toward thumb, stopping short to leave a gap
    val thumbX = scoreToPosition(score, minScoreAt = left, maxScoreAt = right)
    trackFill(score, thumbX, centerX, thumbGap = 5.dp.toPx())?.let { fill ->
        clipRect(
            left = fill.left,
            top = trackTop,
            right = fill.right,
            bottom = trackTop + trackHeightPx
        ) {
            drawRoundRect(
                color = if (score < 0) leftColor else rightColor,
                topLeft = Offset(left, trackTop),
                size = Size(right - left, trackHeightPx),
                cornerRadius = trackRadius
            )
        }
    }

    // Thumb: tall pill
    drawRoundRect(
        color = contentColor,
        topLeft = Offset(thumbX - thumbWidthPx / 2f, cy - thumbHeightPx / 2f),
        size = Size(thumbWidthPx, thumbHeightPx),
        cornerRadius = CornerRadius(thumbWidthPx / 2f, thumbWidthPx / 2f)
    )
}

@Composable
private fun QualifierRow(
    line: QualifierLine,
    qualifier: AnnotatedString,
    showCancel: Boolean,
    descriptionShown: Boolean,
    onToggleDescription: () -> Unit
) {
    val contentColor = colorResource(R.color.tournesol_content)
    val leftColor = shadedAccent(SLIDER_BLUE)
    val rightColor = shadedAccent(SLIDER_RED)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 32.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .alpha(if (showCancel) 0f else 1f)
        ) {
            Text(
                text = line.leftArrow,
                color = leftColor,
                fontSize = 13.sp,
                modifier = Modifier.align(Alignment.CenterStart)
            )
            CenteredWithTrailing(
                modifier = Modifier.align(Alignment.Center),
                trailing = {
                    Text(
                        text = "ⓘ",
                        color = contentColor.copy(alpha = if (descriptionShown) 0.85f else 0.45f),
                        fontSize = 12.sp,
                        modifier = Modifier
                            .padding(start = 2.dp)
                            .clip(CircleShape)
                            .clickable(enabled = !showCancel, onClick = onToggleDescription)
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            ) {
                Text(
                    text = qualifier,
                    color = contentColor.copy(alpha = 0.9f),
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center
                )
            }
            Text(
                text = line.rightArrow,
                color = rightColor,
                fontSize = 13.sp,
                modifier = Modifier.align(Alignment.CenterEnd)
            )
        }
        if (showCancel) {
            Text(
                text = stringResource(R.string.compare_cancel),
                color = rightColor,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
        }
    }
}

@StringRes
private fun criterionQuestionRes(criterionId: String): Int = when (criterionId) {
    "reliability" -> R.string.compare_question_reliability
    "pedagogy" -> R.string.compare_question_pedagogy
    "importance" -> R.string.compare_question_importance
    "layman_friendly" -> R.string.compare_question_layman_friendly
    "entertaining_relaxing" -> R.string.compare_question_entertaining_relaxing
    "engaging" -> R.string.compare_question_engaging
    "diversity_inclusion" -> R.string.compare_question_diversity_inclusion
    "better_habits" -> R.string.compare_question_better_habits
    "backfire_risk" -> R.string.compare_question_backfire_risk
    else -> R.string.compare_question_largely_recommended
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
