package com.example.stars
/**
 * tests for campsite filters. written by AI and then reviewed.
 */


import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

/*
function created from claude prompt: "make files for them in the android test spot and create tests."
claude opus 5.5 2026-11-30
https://claude.ai/code/cshk_01V7kgqrBGU1Kmunw7sHP8m4BmNPwQGWcbBsx2o5ZFaa6i
 */
/**
 * Tests for CampsiteFilter, CampsiteSort, distanceKm, isAvailableFor, applyFilter and applySort
 */
class CampsiteFilterTests {
    private val edmonton = LocationCoordinates(53.5461, -113.4938)
    private val stAlbert = LocationCoordinates(53.6305, -113.6256) // about 13 km from Edmonton
    private val calgary = LocationCoordinates(51.0447, -114.0719)  // about 280 km from Edmonton

    /** midnight UTC on the given date, the way the date pickers save it */
    private fun day(year: Int, month: Int, dayOfMonth: Int): Long =
        LocalDate.of(year, month, dayOfMonth).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

    private val july = EpochRange(day(2027, 7, 1), day(2027, 7, 31))
    private val august = EpochRange(day(2027, 8, 1), day(2027, 8, 31))

    private fun campsite(
        id: String,
        title: String = id,
        price: Double = 30.0,
        capacity: Int = 4,
        location: LocationCoordinates = edmonton,
        availability: List<EpochRange> = listOf(july),
        ratingTotal: Double = 0.0,
        ratingCount: Int = 0
    ) = Campsite(
        id = id,
        title = title,
        price = price,
        capacity = capacity,
        ownerId = "owner",
        location = location,
        availabilitySchedule = availability,
        ratingTotal = ratingTotal,
        ratingCount = ratingCount
    )

    // ---------- CampsiteFilter ----------

    @Test
    fun defaultFilterIsOff() {
        val filter = CampsiteFilter()
        assertFalse(filter.isActive)
        assertEquals(50.0, filter.radius, 0.0)
    }

    @Test
    fun anyChosenFilterTurnsItOn() {
        assertTrue(CampsiteFilter(location = edmonton).isActive)
        assertTrue(CampsiteFilter(dateRange = july).isActive)
        assertTrue(CampsiteFilter(guests = 2).isActive)
    }

    @Test
    fun changingOnlyTheRadiusLeavesTheFilterOff() {
        // radius does nothing without a location
        assertFalse(CampsiteFilter(radius = 100.0).isActive)
    }

    // ---------- CampsiteSort ----------

    @Test
    fun defaultSortIsNoSortAscending() {
        val sort = CampsiteSort()
        assertEquals(null, sort.field)
        assertTrue(sort.ascending)
    }

    @Test
    fun sortFieldsHaveTheirLabels() {
        assertEquals(
            listOf("Name", "Price", "Rating"),
            CampsiteSort.SortField.entries.map { it.label }
        )
    }

    // ---------- distanceKm ----------

    @Test
    fun distanceToTheSamePlaceIsZero() {
        assertEquals(0.0, distanceKm(edmonton, edmonton), 0.000001)
    }

    @Test
    fun distanceEdmontonToCalgaryIsAbout280Km() {
        val km = distanceKm(edmonton, calgary)
        assertTrue("was $km", km in 275.0..290.0)
    }

    @Test
    fun distanceIsTheSameBothWays() {
        assertEquals(distanceKm(edmonton, calgary), distanceKm(calgary, edmonton), 0.000001)
    }

    // ---------- isAvailableFor ----------

    @Test
    fun stayInsideAvailabilityIsAvailable() {
        val site = campsite("a")
        assertTrue(isAvailableFor(site, EpochRange(day(2027, 7, 10), day(2027, 7, 14))))
    }

    @Test
    fun stayOnTheFirstAndLastAvailableDaysIsAvailable() {
        val site = campsite("a")
        assertTrue(isAvailableFor(site, july))
    }

    @Test
    fun stayRunningPastAvailabilityIsNotAvailable() {
        val site = campsite("a")
        assertFalse(isAvailableFor(site, EpochRange(day(2027, 7, 29), day(2027, 8, 2))))
    }

    @Test
    fun stayNeedsToFitInOneAvailableRange() {
        // available all of July and all of August as two separate ranges
        val site = campsite("a", availability = listOf(july, august))
        assertTrue(isAvailableFor(site, EpochRange(day(2027, 8, 5), day(2027, 8, 7))))
        assertFalse(isAvailableFor(site, EpochRange(day(2027, 7, 30), day(2027, 8, 2))))
    }

    // ---------- applyFilter ----------

    @Test
    fun noFilterKeepsEveryCampsite() {
        val sites = listOf(campsite("a"), campsite("b", location = calgary))
        assertEquals(sites, applyFilter(sites, CampsiteFilter()))
    }

    @Test
    fun locationFilterKeepsCampsitesInsideTheRadius() {
        val near = campsite("near", location = stAlbert)
        val far = campsite("far", location = calgary)
        val result = applyFilter(listOf(near, far), CampsiteFilter(location = edmonton, radius = 50.0))
        assertEquals(listOf(near), result)
    }

    @Test
    fun biggerRadiusKeepsFartherCampsites() {
        val near = campsite("near", location = stAlbert)
        val far = campsite("far", location = calgary)
        val result = applyFilter(listOf(near, far), CampsiteFilter(location = edmonton, radius = 300.0))
        assertEquals(listOf(near, far), result)
    }

    @Test
    fun dateFilterKeepsCampsitesOpenForTheWholeStay() {
        val julyOnly = campsite("july", availability = listOf(july))
        val augustOnly = campsite("august", availability = listOf(august))
        val stay = EpochRange(day(2027, 8, 10), day(2027, 8, 12))
        assertEquals(listOf(augustOnly), applyFilter(listOf(julyOnly, augustOnly), CampsiteFilter(dateRange = stay)))
    }

    @Test
    fun guestFilterKeepsCampsitesBigEnough() {
        val small = campsite("small", capacity = 2)
        val exact = campsite("exact", capacity = 4)
        val big = campsite("big", capacity = 8)
        assertEquals(listOf(exact, big), applyFilter(listOf(small, exact, big), CampsiteFilter(guests = 4)))
    }

    @Test
    fun campsiteMustPassEveryFilter() {
        val stay = EpochRange(day(2027, 7, 10), day(2027, 7, 12))
        val good = campsite("good", capacity = 6, location = stAlbert)
        val tooFar = campsite("too far", capacity = 6, location = calgary)
        val tooSmall = campsite("too small", capacity = 2, location = stAlbert)
        val notOpen = campsite("not open", capacity = 6, location = stAlbert, availability = listOf(august))
        val filter = CampsiteFilter(location = edmonton, radius = 50.0, dateRange = stay, guests = 4)
        assertEquals(listOf(good), applyFilter(listOf(good, tooFar, tooSmall, notOpen), filter))
    }

    // ---------- applySort ----------

    @Test
    fun noSortKeepsTheOrder() {
        val sites = listOf(campsite("b"), campsite("a"), campsite("c"))
        assertEquals(sites, applySort(sites, CampsiteSort()))
    }

    @Test
    fun nameSortIgnoresCapitals() {
        val sites = listOf(campsite("1", "banff"), campsite("2", "Aspen"), campsite("3", "Cedar"))
        assertEquals(
            listOf("Aspen", "banff", "Cedar"),
            applySort(sites, CampsiteSort(CampsiteSort.SortField.NAME)).map { it.title }
        )
        assertEquals(
            listOf("Cedar", "banff", "Aspen"),
            applySort(sites, CampsiteSort(CampsiteSort.SortField.NAME, ascending = false)).map { it.title }
        )
    }

    @Test
    fun priceSortGoesBothWays() {
        val sites = listOf(campsite("mid", price = 30.0), campsite("cheap", price = 15.5), campsite("pricey", price = 80.0))
        assertEquals(
            listOf("cheap", "mid", "pricey"),
            applySort(sites, CampsiteSort(CampsiteSort.SortField.PRICE)).map { it.id }
        )
        assertEquals(
            listOf("pricey", "mid", "cheap"),
            applySort(sites, CampsiteSort(CampsiteSort.SortField.PRICE, ascending = false)).map { it.id }
        )
    }

    @Test
    fun ratingSortUsesTheAverage() {
        // 4.5 average from 2 ratings beats 4.0 from 10
        val fewHigh = campsite("few high", ratingTotal = 9.0, ratingCount = 2)
        val manyLower = campsite("many lower", ratingTotal = 40.0, ratingCount = 10)
        val low = campsite("low", ratingTotal = 2.0, ratingCount = 1)
        assertEquals(
            listOf("few high", "many lower", "low"),
            applySort(listOf(low, fewHigh, manyLower), CampsiteSort(CampsiteSort.SortField.RATING, ascending = false)).map { it.id }
        )
    }

    @Test
    fun unratedCampsitesGoLastEitherWay() {
        val unrated = campsite("unrated")
        val good = campsite("good", ratingTotal = 5.0, ratingCount = 1)
        val bad = campsite("bad", ratingTotal = 1.0, ratingCount = 1)
        val sites = listOf(unrated, good, bad)
        assertEquals(
            listOf("bad", "good", "unrated"),
            applySort(sites, CampsiteSort(CampsiteSort.SortField.RATING)).map { it.id }
        )
        assertEquals(
            listOf("good", "bad", "unrated"),
            applySort(sites, CampsiteSort(CampsiteSort.SortField.RATING, ascending = false)).map { it.id }
        )
    }
}
