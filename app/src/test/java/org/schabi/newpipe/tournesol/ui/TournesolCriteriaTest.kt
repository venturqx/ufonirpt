package org.schabi.newpipe.tournesol.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.schabi.newpipe.tournesol.MAIN_CRITERION_ID

private const val CRITERIA_COUNT = 9
private const val ALPHA_SHIFT = 24
private const val OPAQUE_ALPHA = 0xFF

class TournesolCriteriaTest {
    private val catalogIds = EXTRA_CRITERIA.map { it.id }

    @Test
    fun `table has nine unique ids`() {
        assertEquals(CRITERIA_COUNT, catalogIds.size)
        assertEquals(CRITERIA_COUNT, catalogIds.toSet().size)
    }

    @Test
    fun `every colour keeps full alpha`() {
        (EXTRA_CRITERIA + MAIN_CRITERION).forEach { criterion ->
            assertEquals(criterion.id, OPAQUE_ALPHA, criterion.color ushr ALPHA_SHIFT)
        }
    }

    @Test
    fun `find returns the criterion of every known id`() {
        EXTRA_CRITERIA.forEach { criterion ->
            assertSame(criterion, findExtraCriterion(criterion.id))
        }
    }

    @Test
    fun `find returns null for an unknown id`() {
        assertNull(findExtraCriterion("unknown_criterion"))
    }

    @Test
    fun `find returns null for the main criterion`() {
        assertNull(findExtraCriterion(MAIN_CRITERION_ID))
    }

    @Test
    fun `sort restores catalog order`() {
        val sorted = sortedByCatalogOrder(catalogIds.reversed()) { it }

        assertEquals(catalogIds, sorted)
    }

    @Test
    fun `sort puts unknown ids last and keeps equal ids stable`() {
        val items = listOf(
            "zeta" to 1,
            "pedagogy" to 2,
            "alpha" to 3,
            "reliability" to 4,
            "pedagogy" to 5
        )

        val sorted = sortedByCatalogOrder(items) { it.first }

        assertEquals(
            listOf(
                "reliability" to 4,
                "pedagogy" to 2,
                "pedagogy" to 5,
                "zeta" to 1,
                "alpha" to 3
            ),
            sorted
        )
    }

    @Test
    fun `sort of an empty list is empty`() {
        val sorted = sortedByCatalogOrder(emptyList<String>()) { it }

        assertTrue(sorted.isEmpty())
    }
}
