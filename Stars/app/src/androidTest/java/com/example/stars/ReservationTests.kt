package com.example.stars

/**
 * tests for reservations. Written by AI the reviewed.
 */

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/*
function created from claude prompt: "make files for them in the android test spot and create tests."
claude opus 5.5 2026-11-30
https://claude.ai/code/cshk_01V7kgqrBGU1Kmunw7sHP8m4BmNPwQGWcbBsx2o5ZFaa6i
 */
/**
 * Tests for the Reservation data class and ReservationStatus
 */
class ReservationTests {
    private val dayMs = 86_400_000L
    private val stay = EpochRange(20 * dayMs, 23 * dayMs)

    // ---------- Reservation ids ----------

    @Test
    fun idIsMadeFromEntrantCampsiteAndDates() {
        assertEquals(
            "user1_camp1_${stay.start}_${stay.end}",
            Reservation.uniqueIdFrom("user1", "camp1", stay)
        )
    }

    @Test
    fun sameBookingAlwaysGetsTheSameId() {
        assertEquals(
            Reservation.uniqueIdFrom("user1", "camp1", stay),
            Reservation.uniqueIdFrom("user1", "camp1", stay)
        )
    }

    @Test
    fun differentBookingsGetDifferentIds() {
        val id = Reservation.uniqueIdFrom("user1", "camp1", stay)
        // another person, another campsite, or other dates
        assertNotEquals(id, Reservation.uniqueIdFrom("user2", "camp1", stay))
        assertNotEquals(id, Reservation.uniqueIdFrom("user1", "camp2", stay))
        assertNotEquals(id, Reservation.uniqueIdFrom("user1", "camp1", EpochRange(stay.start, stay.end + dayMs)))
    }

    // ---------- Reservation fields ----------

    @Test
    fun bookedReservationKeepsItsFields() {
        // the reservation the booking screen makes
        val reservation = Reservation(
            id = Reservation.uniqueIdFrom("user1", "camp1", stay),
            timeRange = stay,
            status = ReservationStatus.ACCEPTED,
            entrantId = "user1",
            campsiteId = "camp1",
            lotteryId = "lottery1"
        )
        assertEquals(stay, reservation.timeRange)
        assertEquals(ReservationStatus.ACCEPTED, reservation.status)
        assertEquals("user1", reservation.entrantId)
        assertEquals("camp1", reservation.campsiteId)
        assertEquals("lottery1", reservation.lotteryId)
    }

    @Test
    fun cancellingOnlyChangesTheStatus() {
        // the reservation popup cancels with copy(status = ...)
        val reservation = Reservation(
            id = "r1", timeRange = stay, status = ReservationStatus.ACCEPTED,
            entrantId = "user1", campsiteId = "camp1", lotteryId = "lottery1"
        )
        val cancelled = reservation.copy(status = ReservationStatus.CANCELLED_BY_ENTRANT)
        assertEquals(ReservationStatus.CANCELLED_BY_ENTRANT, cancelled.status)
        assertEquals(reservation, cancelled.copy(status = ReservationStatus.ACCEPTED))
    }

    // ---------- ReservationStatus ----------


    @Test
    fun statusNamesMatchWhatFirebaseStores() {
        // acceptWinAndBook reads the status back from Firestore by name
        assertEquals(
            listOf("INVITED", "ACCEPTED", "CANCELLED_BY_ENTRANT", "CANCELLED_BY_OWNER"),
            ReservationStatus.entries.map { it.name }
        )
    }
}
