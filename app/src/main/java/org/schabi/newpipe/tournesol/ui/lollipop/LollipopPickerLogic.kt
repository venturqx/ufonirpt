package org.schabi.newpipe.tournesol.ui.lollipop

import androidx.compose.runtime.MutableIntState
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import org.schabi.newpipe.tournesol.COMPACT_MAIN_CRITERION_ID
import org.schabi.newpipe.tournesol.ui.CompareCriterion
import org.schabi.newpipe.tournesol.ui.EXTRA_CRITERIA

internal enum class LollipopHeadVariant { BAR, TAB }

internal data class LollipopHeadState(
    val score: Int,
    val selected: Boolean,
    val submitted: Boolean = false,
    val touched: Boolean = true
) {
    fun hasHalo(variant: LollipopHeadVariant): Boolean = selected && variant == LollipopHeadVariant.BAR

    // Three-state opacity: untouched → edited → submitted.
    fun ringAlpha(lightSurface: Boolean): Float = when {
        submitted -> 1f
        touched -> if (lightSurface) 0.8f else 0.65f
        else -> untouchedAlpha(lightSurface)
    }

    fun iconAlpha(lightSurface: Boolean, variant: LollipopHeadVariant): Float {
        val iconHighlighted = selected && variant == LollipopHeadVariant.TAB
        return if (touched || iconHighlighted) 1f else untouchedAlpha(lightSurface)
    }
}

private fun untouchedAlpha(lightSurface: Boolean): Float = if (lightSurface) 0.55f else 0.30f

internal class LollipopHeadMetrics(
    val circleRadius: Float,
    val strokeWidth: Float,
    val iconSize: Float,
    val textSizePx: Float,
    val textGap: Float,
    val scale: Float
) {
    fun iconHalfSize(fit: LollipopIconFit): Float = (iconSize / 2f - strokeWidth / 2f) * fit.scale

    fun labelY(cy: Float, score: Int, variant: LollipopHeadVariant): Float = if (score >= 0 && variant == LollipopHeadVariant.BAR) {
        cy - circleRadius - textGap
    } else {
        cy + circleRadius + textSizePx + textGap * 0.3f
    }
}

internal fun headsRowDescriptionIndex(rowIndex: Int): Int = if (rowIndex == 0) EXTRA_CRITERIA.size else rowIndex - 1

internal class LollipopBarAxis(val top: Float, val bottom: Float) {
    val zeroY: Float
        get() = (top + bottom) / 2f

    fun scoreAt(y: Float): Int = positionToScore(y, minScoreAt = bottom, maxScoreAt = top)

    fun positionOf(score: Int): Float = scoreToPosition(score, minScoreAt = bottom, maxScoreAt = top)
}

internal fun lollipopBarAxis(height: Float, topPadding: Float, bottomPadding: Float, headRadius: Float): LollipopBarAxis = LollipopBarAxis(
    top = topPadding + headRadius,
    bottom = height - bottomPadding - headRadius
)

internal class LollipopBarController(
    private val criteria: List<CompareCriterion>,
    private val activeIndex: MutableIntState,
    private val dragScore: MutableState<Int?>,
    private val pendingTap: MutableState<PendingTap?>,
    private val onMainScoreChange: (Int) -> Unit,
    private val onScoreChange: (String, Int) -> Unit
) {
    fun press(x: Float, width: Float): Int {
        val index = slotIndexAt(x, width, criteria.size)
        activeIndex.intValue = index
        return index
    }

    fun startDrag(index: Int, score: Int) {
        // Drag: clear any pending single-tap so a subsequent
        // tap on same bar isn't misread as double-tap.
        pendingTap.value = null
        drag(index, score)
    }

    fun drag(index: Int, score: Int) {
        setScoreAt(index, score)
        dragScore.value = score
    }

    fun endDrag() {
        dragScore.value = null
    }

    fun tap(index: Int, uptimeMs: Long) {
        // Tap: handle single/double-tap reset.
        val tap = registerTap(pendingTap.value, index, uptimeMs)
        pendingTap.value = tap.pending
        if (tap.isDoubleTap) {
            setScoreAt(index, 0)
        }
    }

    private fun setScoreAt(index: Int, value: Int) {
        if (criteria[index].id == COMPACT_MAIN_CRITERION_ID) {
            onMainScoreChange(value)
        } else {
            onScoreChange(criteria[index].id, value)
        }
    }
}

@Stable
internal class ComparePickerProgress {
    var pairKey: Any? = null
    val activeIndex = mutableIntStateOf(EXTRA_CRITERIA.size)
    val touchedCriteria = mutableStateOf(setOf<String>())
    val allExtrasDone = mutableStateOf(false)
    val submittedCriteria = mutableStateOf(setOf<String>())
    val submittedExtraScores = mutableStateOf(mapOf<String, Int>())
    val mainUnsaved = mutableStateOf(false)
}
