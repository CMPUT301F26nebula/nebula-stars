package com.example.stars

/**
 * tests for date formats. written by AI then reviewed.
 */

import org.junit.Assert.assertEquals
import org.junit.Test
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/*
function created from claude prompt: "make files for them in the android test spot and create tests."
claude opus 5.5 2026-11-30
https://claude.ai/code/cshk_01V7kgqrBGU1Kmunw7sHP8m4BmNPwQGWcbBsx2o5ZFaa6i
 */
/**
 * Tests for FuzzyDateFormat, which labels chat messages with how long ago they were sent.
 * Times are a little past each boundary so the test can't cross into the next unit while running.
 */
class FuzzyDateFormatTests {
    private val format = FuzzyDateFormat(Locale.CANADA)

    private val second = 1_000L
    private val minute = 60 * second
    private val hour = 60 * minute
    private val day = 24 * hour

    private fun ago(ms: Long) = System.currentTimeMillis() - ms

    @Test
    fun justSentShowsSeconds() {
        assertEquals("0 seconds ago", format.format(ago(0)))
    }

    @Test
    fun secondsAreCounted() {
        assertEquals("30 seconds ago", format.format(ago(30 * second + 200)))
    }

    @Test
    fun oneSecondIsSingular() {
        assertEquals("1 second ago", format.format(ago(second + 200)))
    }

    @Test
    fun underAnHourShowsMinutes() {
        assertEquals("1 minute ago", format.format(ago(minute + 500)))
        assertEquals("45 minutes ago", format.format(ago(45 * minute + 500)))
    }

    @Test
    fun underADayShowsHours() {
        assertEquals("1 hour ago", format.format(ago(hour + 500)))
        assertEquals("23 hours ago", format.format(ago(23 * hour + 500)))
    }

    @Test
    fun underAWeekShowsDays() {
        assertEquals("1 day ago", format.format(ago(day + 500)))
        assertEquals("6 days ago", format.format(ago(6 * day + 500)))
    }

    @Test
    fun aWeekOrMoreShowsTheDate() {
        val then = ago(7 * day + 500)
        val expected = SimpleDateFormat("MMM dd, yyyy", Locale.CANADA).format(Date(then))
        assertEquals(expected, format.format(then))
    }

    @Test
    fun oldMessageShowsItsDate() {
        // a fixed date: Jan 15 2026 at noon UTC
        val then = 1_768_478_400_000L
        val expected = SimpleDateFormat("MMM dd, yyyy", Locale.CANADA).format(Date(then))
        assertEquals(expected, format.format(then))
    }
}
