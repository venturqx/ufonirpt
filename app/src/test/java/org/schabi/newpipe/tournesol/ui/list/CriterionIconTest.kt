package org.schabi.newpipe.tournesol.ui.list

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.schabi.newpipe.tournesol.ui.EXTRA_CRITERIA

class CriterionIconTest {
    @Test
    fun `no criterion has no icon`() {
        assertNull(criterionIcon(null))
    }

    @Test
    fun `an unknown criterion has no icon`() {
        assertNull(criterionIcon("unknown_criterion"))
    }

    @Test
    fun `each extra criterion shows its own icon`() {
        for (criterion in EXTRA_CRITERIA) {
            assertEquals(criterion.iconRes, criterionIcon(criterion.id))
        }
    }
}
