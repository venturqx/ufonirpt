package org.schabi.newpipe.tournesol.ui.detail

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.schabi.newpipe.InMemoryPrefs

class DetailTabsTest {
    private val prefs = InMemoryPrefs()

    @Test
    fun `tournesol is the default tab when the setting is unset`() {
        assertTrue(DetailTabs.isTournesolDefaultTab(prefs, KEY))
    }

    @Test
    fun `tournesol is the default tab when chosen`() {
        prefs.values[KEY] = "TOURNESOL"
        assertTrue(DetailTabs.isTournesolDefaultTab(prefs, KEY))
    }

    @Test
    fun `another default tab is not tournesol`() {
        prefs.values[KEY] = "FEED"
        assertFalse(DetailTabs.isTournesolDefaultTab(prefs, KEY))
    }

    private companion object {
        const val KEY = "default_tab_key"
    }
}
