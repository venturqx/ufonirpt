package org.schabi.newpipe.util

import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneOffset
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.ocpsoft.prettytime.PrettyTime
import org.ocpsoft.prettytime.TimeFormat
import org.ocpsoft.prettytime.TimeUnit
import org.schabi.newpipe.extractor.localization.DateWrapper

class LocalizationTest {
    @Test(expected = NullPointerException::class)
    fun `relativeTime() must fail without initializing pretty time`() {
        Localization.relativeTime(OffsetDateTime.of(2021, 1, 6, 0, 0, 0, 0, ZoneOffset.UTC))
    }

    @Test
    fun `relativeTime() with a OffsetDateTime must work`() {
        val prettyTime = PrettyTime(LocalDate.of(2021, 1, 1), ZoneOffset.UTC)
        prettyTime.locale = Locale.ENGLISH
        Localization.initPrettyTime(prettyTime)

        val offset = OffsetDateTime.of(2021, 1, 6, 0, 0, 0, 0, ZoneOffset.UTC)
        val actual = Localization.relativeTime(offset)

        assertEquals("5 days from now", actual)
    }

    @Test
    fun `initPrettyTime() removes decades before publishing the instance`() {
        val date = OffsetDateTime.of(2041, 1, 1, 0, 0, 0, 0, ZoneOffset.UTC)
        val previous = PrettyTime(LocalDate.of(2021, 1, 1), ZoneOffset.UTC)
        previous.locale = Locale.ENGLISH
        Localization.initPrettyTime(previous)

        var seenDuringConfiguration: String? = null
        val next = object : PrettyTime(LocalDate.of(2031, 1, 1), ZoneOffset.UTC) {
            override fun <UNIT : TimeUnit> removeUnit(unit: Class<UNIT>): TimeFormat? {
                seenDuringConfiguration = Localization.relativeTime(date)
                return super.removeUnit(unit)
            }
        }
        next.locale = Locale.ENGLISH
        Localization.initPrettyTime(next)

        assertEquals("20 years from now", seenDuringConfiguration)
        assertEquals("10 years from now", Localization.relativeTime(date))
    }

    @Test
    fun `getAppLocale() follows the default locale when no custom locale is set`() {
        val original = Locale.getDefault()
        try {
            Locale.setDefault(Locale.FRENCH)
            assertEquals(Locale.FRENCH, Localization.getAppLocale())

            Locale.setDefault(Locale.GERMAN)
            assertEquals(Locale.GERMAN, Localization.getAppLocale())
        } finally {
            Locale.setDefault(original)
        }
    }

    @Test
    fun `compactRelativeTime() uses the largest unit that fits`() {
        val now = OffsetDateTime.now()

        assertEquals("now", Localization.compactRelativeTime(now.minusSeconds(30)))
        assertEquals("30min", Localization.compactRelativeTime(now.minusMinutes(30)))
        assertEquals("5hr", Localization.compactRelativeTime(now.minusHours(5)))
        assertEquals("3d", Localization.compactRelativeTime(now.minusDays(3)))
        assertEquals("2mo", Localization.compactRelativeTime(now.minusDays(60)))
        assertEquals("2yr", Localization.compactRelativeTime(now.minusDays(800)))
    }

    @Test
    fun `compactRelativeTime() switches units at 30 and 365 days`() {
        val now = OffsetDateTime.now()

        assertEquals("23hr", Localization.compactRelativeTime(now.minusHours(23)))
        assertEquals("1d", Localization.compactRelativeTime(now.minusHours(24)))
        assertEquals("29d", Localization.compactRelativeTime(now.minusDays(29)))
        assertEquals("1mo", Localization.compactRelativeTime(now.minusDays(30)))
        assertEquals("12mo", Localization.compactRelativeTime(now.minusDays(364)))
        assertEquals("1yr", Localization.compactRelativeTime(now.minusDays(365)))
    }

    @Test
    fun `compactRelativeTime() is empty for a date in the future`() {
        assertEquals("", Localization.compactRelativeTime(OffsetDateTime.now().plusHours(1)))
    }

    @Test
    fun `compactRelativeTimeOrTextual() falls back to the textual date`() {
        assertEquals("2 days ago", Localization.compactRelativeTimeOrTextual(null, "2 days ago"))
        assertNull(Localization.compactRelativeTimeOrTextual(null, null))
    }

    @Test
    fun `compactRelativeTimeOrTextual() prefers the parsed date`() {
        val parsed = DateWrapper(OffsetDateTime.now().minusDays(3))

        assertEquals("3d", Localization.compactRelativeTimeOrTextual(parsed, "2 days ago"))
    }
}
