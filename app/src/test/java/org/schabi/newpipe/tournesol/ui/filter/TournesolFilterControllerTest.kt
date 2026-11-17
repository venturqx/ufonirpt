package org.schabi.newpipe.tournesol.ui.filter

import android.content.Context
import android.content.res.Resources
import android.util.DisplayMetrics
import android.view.ContextThemeWrapper
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentManager
import androidx.fragment.app.FragmentResultListener
import androidx.lifecycle.LifecycleOwner
import com.google.android.material.badge.BadgeDrawable
import com.google.android.material.badge.BadgeUtils
import com.google.android.material.chip.Chip
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.mockito.ArgumentCaptor
import org.mockito.ArgumentMatchers.any
import org.mockito.ArgumentMatchers.anyBoolean
import org.mockito.ArgumentMatchers.anyInt
import org.mockito.ArgumentMatchers.anyString
import org.mockito.ArgumentMatchers.eq
import org.mockito.MockedConstruction
import org.mockito.MockedStatic
import org.mockito.Mockito
import org.mockito.Mockito.mock
import org.mockito.Mockito.never
import org.mockito.Mockito.verify
import org.mockito.Mockito.`when`
import org.schabi.newpipe.InMemoryPrefs
import org.schabi.newpipe.R
import org.schabi.newpipe.tournesol.TournesolDateRange
import org.schabi.newpipe.tournesol.TournesolFilterConfig
import org.schabi.newpipe.tournesol.TournesolFilterStore

class TournesolFilterControllerTest {
    private val prefs = InMemoryPrefs()
    private val store = TournesolFilterStore(prefs)
    private val notified = mutableListOf<TournesolFilterConfig>()

    private val context = mock(Context::class.java)
    private val fragment = mock(Fragment::class.java)
    private val fragmentManager = mock(FragmentManager::class.java)
    private val viewLifecycleOwner = mock(LifecycleOwner::class.java)
    private val rootView = mock(View::class.java)
    private val headerContainer = mock(ViewGroup::class.java)
    private val header = mock(View::class.java)
    private val badge = mock(BadgeDrawable::class.java)

    private val chipIds = listOf(
        R.id.chip_day,
        R.id.chip_week,
        R.id.chip_month,
        R.id.chip_3_months,
        R.id.chip_year,
        R.id.chip_unsafe,
        R.id.chip_advanced
    )
    private val chips = chipIds.associateWith { mock(Chip::class.java) }
    private val checked = mutableMapOf<Int, Boolean>()
    private val clickListeners = mutableMapOf<Int, View.OnClickListener>()

    private lateinit var statics: List<MockedStatic<*>>
    private lateinit var badgeUtils: MockedStatic<BadgeUtils>
    private lateinit var constructions: List<MockedConstruction<*>>
    private lateinit var sheets: MockedConstruction<TournesolFilterFragment>

    private val controller = TournesolFilterController(fragment) { notified += it }

    @Before
    fun setUp() {
        val inflater = mock(LayoutInflater::class.java)
        `when`(inflater.inflate(R.layout.tournesol_header, headerContainer, false)).thenReturn(header)
        val inflaters = Mockito.mockStatic(LayoutInflater::class.java)
        inflaters.`when`<LayoutInflater> { LayoutInflater.from(any()) }.thenReturn(inflater)
        val badges = Mockito.mockStatic(BadgeDrawable::class.java)
        badges.`when`<BadgeDrawable> { BadgeDrawable.create(any()) }.thenReturn(badge)
        badgeUtils = Mockito.mockStatic(BadgeUtils::class.java)
        statics = listOf(inflaters, badges, badgeUtils)
        sheets = Mockito.mockConstruction(TournesolFilterFragment::class.java)
        constructions = listOf(sheets, Mockito.mockConstruction(ContextThemeWrapper::class.java))

        `when`(context.getSharedPreferences(anyString(), anyInt())).thenReturn(prefs)
        `when`(fragment.requireContext()).thenReturn(context)
        `when`(fragment.parentFragmentManager).thenReturn(fragmentManager)
        `when`(fragment.viewLifecycleOwner).thenReturn(viewLifecycleOwner)
        `when`(rootView.findViewById<ViewGroup>(R.id.kiosk_header_container)).thenReturn(headerContainer)

        val resources = mock(Resources::class.java)
        `when`(resources.displayMetrics).thenReturn(mock(DisplayMetrics::class.java))
        `when`(context.resources).thenReturn(resources)
        for ((id, chip) in chips) {
            `when`(header.findViewById<Chip>(id)).thenReturn(chip)
            `when`(chip.context).thenReturn(context)
            `when`(chip.resources).thenReturn(resources)
            Mockito.doAnswer { checked[id] = it.getArgument(0) }.`when`(chip).isChecked = anyBoolean()
            Mockito.doAnswer { clickListeners[id] = it.getArgument(0) }.`when`(chip).setOnClickListener(any())
        }
    }

    @After
    fun tearDown() {
        constructions.forEach { it.close() }
        statics.forEach { it.close() }
    }

    private fun click(chipId: Int) = clickListeners.getValue(chipId).onClick(chips.getValue(chipId))

    private fun checkedDateChips() = checked.filterValues { it }.keys - R.id.chip_unsafe

    private fun badgeVisible(): Boolean {
        val captor = ArgumentCaptor.forClass(Boolean::class.java)
        verify(badge, Mockito.atLeastOnce()).setVisible(captor.capture())
        return captor.value
    }

    private fun applySheet() {
        val captor = ArgumentCaptor.forClass(FragmentResultListener::class.java)
        verify(fragmentManager).setFragmentResultListener(
            eq(TournesolFilterFragment.REQUEST_KEY),
            eq(viewLifecycleOwner),
            captor.capture()
        )
        captor.value.onFragmentResult(TournesolFilterFragment.REQUEST_KEY, mock(android.os.Bundle::class.java))
    }

    // Setup

    @Test
    fun `init shows the header with the stored filters selected`() {
        store.save(TournesolFilterConfig(dateRange = TournesolDateRange.WEEK, includeLowScoreVideos = true))

        controller.init(rootView)

        assertEquals(TournesolDateRange.WEEK, controller.currentConfig.dateRange)
        assertTrue(controller.currentConfig.includeLowScoreVideos)
        assertEquals(setOf(R.id.chip_week), checkedDateChips())
        assertTrue(checked.getValue(R.id.chip_unsafe))
        verify(headerContainer).addView(header)
        verify(headerContainer).visibility = View.VISIBLE
        assertTrue(notified.isEmpty())
    }

    @Test
    fun `default filters select three months and hide unsafe videos`() {
        controller.init(rootView)

        assertEquals(setOf(R.id.chip_3_months), checkedDateChips())
        assertFalse(checked.getValue(R.id.chip_unsafe))
        assertFalse(badgeVisible())
    }

    @Test
    fun `init without a header container only loads the filters`() {
        `when`(rootView.findViewById<ViewGroup>(R.id.kiosk_header_container)).thenReturn(null)
        store.save(TournesolFilterConfig(dateRange = TournesolDateRange.DAY))

        controller.init(rootView)

        assertEquals(TournesolDateRange.DAY, controller.currentConfig.dateRange)
        assertTrue(clickListeners.isEmpty())
    }

    // Quick chips

    @Test
    fun `picking a date saves it, selects its chip and notifies`() {
        controller.init(rootView)

        click(R.id.chip_year)

        assertEquals(TournesolDateRange.YEAR, store.load().dateRange)
        assertEquals(setOf(R.id.chip_year), checkedDateChips())
        assertEquals(listOf(TournesolDateRange.YEAR), notified.map { it.dateRange })
    }

    @Test
    fun `every quick date chip selects its own range`() {
        controller.init(rootView)

        val picked = listOf(R.id.chip_day, R.id.chip_week, R.id.chip_month, R.id.chip_year, R.id.chip_3_months)
            .map { chipId ->
                click(chipId)
                controller.currentConfig.dateRange
            }

        assertEquals(
            listOf(
                TournesolDateRange.DAY,
                TournesolDateRange.WEEK,
                TournesolDateRange.MONTH,
                TournesolDateRange.YEAR,
                TournesolDateRange.THREE_MONTHS
            ),
            picked
        )
    }

    @Test
    fun `picking the date that is already selected does nothing`() {
        controller.init(rootView)

        click(R.id.chip_3_months)

        assertTrue(notified.isEmpty())
        assertTrue(prefs.values.isEmpty())
    }

    @Test
    fun `the unsafe chip toggles low score videos`() {
        controller.init(rootView)

        click(R.id.chip_unsafe)
        assertTrue(store.load().includeLowScoreVideos)
        assertTrue(checked.getValue(R.id.chip_unsafe))

        click(R.id.chip_unsafe)
        assertFalse(store.load().includeLowScoreVideos)
        assertFalse(checked.getValue(R.id.chip_unsafe))

        assertEquals(listOf(true, false), notified.map { it.includeLowScoreVideos })
    }

    @Test
    fun `the advanced chip opens the filter sheet`() {
        controller.init(rootView)

        click(R.id.chip_advanced)

        verify(sheets.constructed().single()).show(fragmentManager, "TournesolFilters")
        assertTrue(notified.isEmpty())
    }

    // Changes made elsewhere

    @Test
    fun `resuming with unchanged filters does not notify`() {
        controller.init(rootView)

        controller.onResume()

        assertTrue(notified.isEmpty())
    }

    @Test
    fun `resuming after the filters changed elsewhere updates the header and notifies`() {
        controller.init(rootView)
        store.save(TournesolFilterConfig(dateRange = TournesolDateRange.FOREVER, durationMinSeconds = 600))

        controller.onResume()

        assertEquals(600, notified.single().durationMinSeconds)
        assertEquals(emptySet<Int>(), checkedDateChips())
        assertTrue(badgeVisible())
    }

    @Test
    fun `applying the filter sheet reloads the filters and always notifies`() {
        controller.init(rootView)
        controller.onResume()
        store.save(TournesolFilterConfig(dateRange = TournesolDateRange.MONTH, durationMaxSeconds = 1200))

        applySheet()
        applySheet()

        assertEquals(listOf(1200, 1200), notified.map { it.durationMaxSeconds })
        assertEquals(setOf(R.id.chip_month), checkedDateChips())
        assertTrue(badgeVisible())
    }

    // Teardown

    @Test
    fun `destroying the view detaches the badge`() {
        controller.init(rootView)

        controller.onDestroyView()
        controller.onDestroyView()

        badgeUtils.verify({ BadgeUtils.detachBadgeDrawable(badge, chips.getValue(R.id.chip_advanced)) }, Mockito.times(1))
    }

    @Test
    fun `the header is built again after the view was destroyed`() {
        controller.init(rootView)
        controller.onDestroyView()

        controller.init(rootView)

        verify(headerContainer, Mockito.times(2)).addView(header)
    }

    @Test
    fun `a second init reuses the header`() {
        controller.init(rootView)
        `when`(header.parent).thenReturn(headerContainer)

        controller.init(rootView)

        verify(headerContainer, Mockito.times(1)).addView(header)
        verify(headerContainer, never()).removeView(any())
    }
}
