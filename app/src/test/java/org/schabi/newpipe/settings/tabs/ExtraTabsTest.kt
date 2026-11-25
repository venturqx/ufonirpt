package org.schabi.newpipe.settings.tabs

import android.content.Context
import com.grack.nanojson.JsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test
import org.mockito.Mockito.mock
import org.schabi.newpipe.R

class ExtraTabsTest {
    private val context = mock(Context::class.java)

    @Test
    fun `saved tab ids never change`() {
        assertEquals(
            mapOf(
                Tab.Type.TRENDING_GAMING to 20,
                Tab.Type.TRENDING_MUSIC to 21,
                Tab.Type.TRENDING_MOVIES to 22,
                Tab.Type.TRENDING_PODCASTS to 23,
                Tab.Type.TOURNESOL to 24,
                Tab.Type.LIVE to 25,
                Tab.Type.COMPARE to 26,
                Tab.Type.MANIFESTO to 27
            ),
            EXTRA_TYPES.associateWith { it.tabId }
        )
    }

    @Test
    fun `each tab shows its own icon`() {
        assertEquals(
            mapOf(
                Tab.Type.TRENDING_GAMING to R.drawable.ic_videogame_asset,
                Tab.Type.TRENDING_MUSIC to R.drawable.ic_music_note,
                Tab.Type.TRENDING_MOVIES to R.drawable.ic_movie,
                Tab.Type.TRENDING_PODCASTS to R.drawable.ic_podcasts,
                Tab.Type.TOURNESOL to R.drawable.ic_explore,
                Tab.Type.LIVE to R.drawable.ic_live_tv,
                Tab.Type.COMPARE to R.drawable.ic_shuffle,
                Tab.Type.MANIFESTO to R.drawable.ic_campaign
            ),
            EXTRA_TYPES.associateWith { it.tab.getTabIconRes(context) }
        )
    }

    @Test
    fun `a saved tab reads back as the shared instance`() {
        for (type in EXTRA_TYPES) {
            val json = JsonObject().apply { put("tab_id", type.tabId) }
            assertSame(type.tab, Tab.from(json))
        }
    }

    private companion object {
        val EXTRA_TYPES = listOf(
            Tab.Type.TRENDING_GAMING,
            Tab.Type.TRENDING_MUSIC,
            Tab.Type.TRENDING_MOVIES,
            Tab.Type.TRENDING_PODCASTS,
            Tab.Type.TOURNESOL,
            Tab.Type.LIVE,
            Tab.Type.COMPARE,
            Tab.Type.MANIFESTO
        )
    }
}
