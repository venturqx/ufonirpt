package org.schabi.newpipe.tournesol.ui.lollipop

import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.schabi.newpipe.R
import org.schabi.newpipe.tournesol.COMPACT_MAIN_CRITERION_ID
import org.schabi.newpipe.tournesol.SCORE_MAX
import org.schabi.newpipe.tournesol.SCORE_MIN
import org.schabi.newpipe.tournesol.ui.compare.CompareCriterion
import org.schabi.newpipe.tournesol.ui.compare.EXTRA_CRITERIA

class LollipopPickerLogicTest {
    private val delta = 1e-4f
    private val variants = LollipopHeadVariant.entries
    private val metrics = LollipopHeadMetrics(
        circleRadius = 28f,
        strokeWidth = 7f,
        iconSize = 36f,
        textSizePx = 20f,
        textGap = 12f,
        scale = 1f
    )

    @Test
    fun `only a selected bar head gets a halo`() {
        assertTrue(LollipopHeadState(score = 0, selected = true).hasHalo(LollipopHeadVariant.BAR))
        assertFalse(LollipopHeadState(score = 0, selected = false).hasHalo(LollipopHeadVariant.BAR))
        assertFalse(LollipopHeadState(score = 0, selected = true).hasHalo(LollipopHeadVariant.TAB))
        assertFalse(LollipopHeadState(score = 0, selected = false).hasHalo(LollipopHeadVariant.TAB))
    }

    @Test
    fun `a head is unsubmitted and touched by default`() {
        val state = LollipopHeadState(score = 4, selected = false)

        assertFalse(state.submitted)
        assertTrue(state.touched)
    }

    @Test
    fun `submitted ring is opaque on any surface`() {
        for (touched in listOf(true, false)) {
            val state = LollipopHeadState(score = 0, selected = false, submitted = true, touched = touched)
            assertEquals(1f, state.ringAlpha(lightSurface = true), delta)
            assertEquals(1f, state.ringAlpha(lightSurface = false), delta)
        }
    }

    @Test
    fun `touched ring is stronger on a light surface`() {
        val state = LollipopHeadState(score = 0, selected = false)

        assertEquals(0.8f, state.ringAlpha(lightSurface = true), delta)
        assertEquals(0.65f, state.ringAlpha(lightSurface = false), delta)
    }

    @Test
    fun `untouched ring is faint`() {
        val state = LollipopHeadState(score = 0, selected = false, touched = false)

        assertEquals(0.55f, state.ringAlpha(lightSurface = true), delta)
        assertEquals(0.30f, state.ringAlpha(lightSurface = false), delta)
    }

    @Test
    fun `selection does not change the ring`() {
        for (touched in listOf(true, false)) {
            for (lightSurface in listOf(true, false)) {
                assertEquals(
                    LollipopHeadState(score = 0, selected = false, touched = touched).ringAlpha(lightSurface),
                    LollipopHeadState(score = 0, selected = true, touched = touched).ringAlpha(lightSurface),
                    delta
                )
            }
        }
    }

    @Test
    fun `touched icon is opaque`() {
        for (variant in variants) {
            for (selected in listOf(true, false)) {
                val state = LollipopHeadState(score = 0, selected = selected)
                assertEquals(1f, state.iconAlpha(lightSurface = true, variant), delta)
                assertEquals(1f, state.iconAlpha(lightSurface = false, variant), delta)
            }
        }
    }

    @Test
    fun `untouched icon is faint`() {
        for (variant in variants) {
            val state = LollipopHeadState(score = 0, selected = false, touched = false)
            assertEquals(0.55f, state.iconAlpha(lightSurface = true, variant), delta)
            assertEquals(0.30f, state.iconAlpha(lightSurface = false, variant), delta)
        }
    }

    @Test
    fun `selection lights an untouched icon only in the tab row`() {
        val state = LollipopHeadState(score = 0, selected = true, touched = false)

        assertEquals(1f, state.iconAlpha(lightSurface = true, LollipopHeadVariant.TAB), delta)
        assertEquals(1f, state.iconAlpha(lightSurface = false, LollipopHeadVariant.TAB), delta)
        assertEquals(0.55f, state.iconAlpha(lightSurface = true, LollipopHeadVariant.BAR), delta)
        assertEquals(0.30f, state.iconAlpha(lightSurface = false, LollipopHeadVariant.BAR), delta)
    }

    @Test
    fun `submitting does not light an untouched icon`() {
        val state = LollipopHeadState(score = 0, selected = false, submitted = true, touched = false)

        assertEquals(0.55f, state.iconAlpha(lightSurface = true, LollipopHeadVariant.TAB), delta)
        assertEquals(0.30f, state.iconAlpha(lightSurface = false, LollipopHeadVariant.TAB), delta)
    }

    @Test
    fun `icon fills the head inside the stroke`() {
        assertEquals(14.5f, metrics.iconHalfSize(LollipopIconFit.STANDARD), delta)
        assertEquals(14.5f, metrics.iconHalfSize(LollipopIconFit.NUDGED_DOWN), delta)
    }

    @Test
    fun `shrunk icon is scaled down`() {
        assertEquals(12.76f, metrics.iconHalfSize(LollipopIconFit.SHRUNK), delta)
    }

    @Test
    fun `bar label sits above a non-negative score`() {
        assertEquals(60f, metrics.labelY(cy = 100f, score = 5, LollipopHeadVariant.BAR), delta)
        assertEquals(60f, metrics.labelY(cy = 100f, score = 0, LollipopHeadVariant.BAR), delta)
    }

    @Test
    fun `bar label sits below a negative score`() {
        assertEquals(151.6f, metrics.labelY(cy = 100f, score = -1, LollipopHeadVariant.BAR), delta)
    }

    @Test
    fun `tab label always sits below`() {
        for (score in listOf(-5, 0, 5)) {
            assertEquals(151.6f, metrics.labelY(cy = 100f, score = score, LollipopHeadVariant.TAB), delta)
        }
    }

    @Test
    fun `main head leads the row and maps to the last description index`() {
        assertEquals(EXTRA_CRITERIA.size, headsRowDescriptionIndex(0))
        assertEquals(COMPACT_MAIN_CRITERION_ID, criterionIdAt(headsRowDescriptionIndex(0)))
    }

    @Test
    fun `extra heads follow in criteria order`() {
        EXTRA_CRITERIA.forEachIndexed { index, criterion ->
            assertEquals(index, headsRowDescriptionIndex(index + 1))
            assertEquals(criterion.id, criterionIdAt(headsRowDescriptionIndex(index + 1)))
        }
    }

    @Test
    fun `bar axis keeps the heads inside the paddings`() {
        val axis = lollipopBarAxis(height = 320f, topPadding = 44f, bottomPadding = 40f, headRadius = 28f)

        assertEquals(72f, axis.top, delta)
        assertEquals(252f, axis.bottom, delta)
        assertEquals(162f, axis.zeroY, delta)
    }

    @Test
    fun `bar axis maps its ends to the score bounds`() {
        val axis = LollipopBarAxis(top = 50f, bottom = 250f)

        assertEquals(SCORE_MAX, axis.scoreAt(50f))
        assertEquals(SCORE_MIN, axis.scoreAt(250f))
        assertEquals(0, axis.scoreAt(150f))
        assertEquals(SCORE_MAX, axis.scoreAt(-20f))
        assertEquals(SCORE_MIN, axis.scoreAt(900f))
        assertEquals(50f, axis.positionOf(SCORE_MAX), delta)
        assertEquals(250f, axis.positionOf(SCORE_MIN), delta)
        assertEquals(axis.zeroY, axis.positionOf(0), delta)
    }

    private class BarHarness {
        val criteria = EXTRA_CRITERIA + CompareCriterion(
            id = COMPACT_MAIN_CRITERION_ID,
            labelRes = R.string.compare_criteria_largely_recommended,
            iconRes = R.drawable.logo_small
        )
        val mainIndex = EXTRA_CRITERIA.size
        val mainChanges = mutableListOf<Int>()
        val extraChanges = mutableListOf<Pair<String, Int>>()
        val activeIndex = mutableIntStateOf(-1)
        val dragScore = mutableStateOf<Int?>(null)
        val pendingTap = mutableStateOf<PendingTap?>(null)
        val controller = LollipopBarController(
            criteria = criteria,
            activeIndex = activeIndex,
            dragScore = dragScore,
            pendingTap = pendingTap,
            onMainScoreChange = { mainChanges += it },
            onScoreChange = { id, value -> extraChanges += id to value }
        )
    }

    @Test
    fun `press selects the bar under the finger`() {
        val harness = BarHarness()

        assertEquals(0, harness.controller.press(x = 10f, width = 1000f))
        assertEquals(0, harness.activeIndex.intValue)
        assertEquals(3, harness.controller.press(x = 350f, width = 1000f))
        assertEquals(3, harness.activeIndex.intValue)
        assertEquals(harness.mainIndex, harness.controller.press(x = 999f, width = 1000f))
        assertEquals(harness.mainIndex, harness.activeIndex.intValue)
    }

    @Test
    fun `press alone changes no score`() {
        val harness = BarHarness()

        harness.controller.press(x = 350f, width = 1000f)

        assertEquals(emptyList<Int>(), harness.mainChanges)
        assertEquals(emptyList<Pair<String, Int>>(), harness.extraChanges)
        assertNull(harness.dragScore.value)
        assertNull(harness.pendingTap.value)
    }

    @Test
    fun `drag start drops the pending tap and publishes the score`() {
        val harness = BarHarness()
        harness.pendingTap.value = PendingTap(2, 1000L)

        harness.controller.startDrag(index = 2, score = 40)

        assertNull(harness.pendingTap.value)
        assertEquals(40, harness.dragScore.value)
        assertEquals(listOf(EXTRA_CRITERIA[2].id to 40), harness.extraChanges)
        assertEquals(emptyList<Int>(), harness.mainChanges)
    }

    @Test
    fun `drag keeps publishing to the bar it started on`() {
        val harness = BarHarness()
        harness.controller.startDrag(index = 2, score = 40)

        harness.controller.drag(index = 2, score = 55)
        harness.controller.drag(index = 2, score = -10)

        assertEquals(-10, harness.dragScore.value)
        assertEquals(
            listOf(EXTRA_CRITERIA[2].id to 40, EXTRA_CRITERIA[2].id to 55, EXTRA_CRITERIA[2].id to -10),
            harness.extraChanges
        )
    }

    @Test
    fun `the last bar drives the main score`() {
        val harness = BarHarness()

        harness.controller.startDrag(index = harness.mainIndex, score = 40)
        harness.controller.drag(index = harness.mainIndex, score = 60)

        assertEquals(listOf(40, 60), harness.mainChanges)
        assertEquals(emptyList<Pair<String, Int>>(), harness.extraChanges)
        assertEquals(60, harness.dragScore.value)
    }

    @Test
    fun `drag end hides the drag score and keeps the selection`() {
        val harness = BarHarness()
        val index = harness.controller.press(x = 350f, width = 1000f)
        harness.controller.startDrag(index, score = 40)

        harness.controller.endDrag()

        assertNull(harness.dragScore.value)
        assertEquals(3, harness.activeIndex.intValue)
        assertEquals(listOf(EXTRA_CRITERIA[3].id to 40), harness.extraChanges)
    }

    @Test
    fun `a single tap is remembered without changing the score`() {
        val harness = BarHarness()

        harness.controller.tap(index = 2, uptimeMs = 1000L)

        assertEquals(PendingTap(2, 1000L), harness.pendingTap.value)
        assertEquals(emptyList<Pair<String, Int>>(), harness.extraChanges)
        assertEquals(emptyList<Int>(), harness.mainChanges)
    }

    @Test
    fun `a double tap resets the bar to zero`() {
        val harness = BarHarness()

        harness.controller.tap(index = 2, uptimeMs = 1000L)
        harness.controller.tap(index = 2, uptimeMs = 1200L)

        assertNull(harness.pendingTap.value)
        assertEquals(listOf(EXTRA_CRITERIA[2].id to 0), harness.extraChanges)
    }

    @Test
    fun `a double tap on the last bar resets the main score`() {
        val harness = BarHarness()

        harness.controller.tap(index = harness.mainIndex, uptimeMs = 1000L)
        harness.controller.tap(index = harness.mainIndex, uptimeMs = 1200L)

        assertEquals(listOf(0), harness.mainChanges)
        assertEquals(emptyList<Pair<String, Int>>(), harness.extraChanges)
    }

    @Test
    fun `taps on different bars or too far apart do not reset`() {
        val harness = BarHarness()

        harness.controller.tap(index = 2, uptimeMs = 1000L)
        harness.controller.tap(index = 3, uptimeMs = 1100L)
        harness.controller.tap(index = 3, uptimeMs = 1400L)

        assertEquals(PendingTap(3, 1400L), harness.pendingTap.value)
        assertEquals(emptyList<Pair<String, Int>>(), harness.extraChanges)
    }

    @Test
    fun `a drag between two taps prevents the reset`() {
        val harness = BarHarness()

        harness.controller.tap(index = 2, uptimeMs = 1000L)
        harness.controller.startDrag(index = 2, score = 40)
        harness.controller.endDrag()
        harness.controller.tap(index = 2, uptimeMs = 1100L)

        assertEquals(PendingTap(2, 1100L), harness.pendingTap.value)
        assertEquals(listOf(EXTRA_CRITERIA[2].id to 40), harness.extraChanges)
    }
}
