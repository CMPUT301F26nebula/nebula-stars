package com.example.stars

/**
 * tests for the reservation repository. Written by AI then reviewed.
 */

import com.google.firebase.Firebase
import com.google.firebase.firestore.firestore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.tasks.await
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.UUID

/*
function created from claude prompt: "make files for them in the android test spot and create tests."
claude opus 5.5 2026-11-30
https://claude.ai/code/cshk_01V7kgqrBGU1Kmunw7sHP8m4BmNPwQGWcbBsx2o5ZFaa6i
 */
/**
 * Tests for ReservationRepository, using the real Firestore database.
 * Past reservations are written straight to Firestore, like a user's booking history.
 */
class ReservationRepositoryTests {
    private val db = Firebase.firestore
    private val reservationRepo = ReservationRepository(CoroutineScope(Dispatchers.IO))

    private val dayMs = 86_400_000L
    private val reservationIds = mutableListOf<String>()

    private fun newId(prefix: String) = "test_${prefix}_${UUID.randomUUID()}"

    /** midnight UTC some whole number of days from now (negative for the past) */
    private fun utcDayFromNow(days: Long): Long {
        val now = System.currentTimeMillis()
        return now - Math.floorMod(now, dayMs) + days * dayMs
    }

    /** saves a reservation from [startDay] to [endDay] days from now */
    private suspend fun save(
        userId: String,
        campsiteId: String,
        startDay: Long,
        endDay: Long,
        status: ReservationStatus = ReservationStatus.ACCEPTED
    ): Reservation {
        val range = EpochRange(utcDayFromNow(startDay), utcDayFromNow(endDay))
        val reservation = Reservation(
            id = Reservation.uniqueIdFrom(userId, campsiteId, range),
            timeRange = range,
            status = status,
            entrantId = userId,
            campsiteId = campsiteId,
            lotteryId = "test_lottery"
        )
        reservationIds.add(reservation.id)
        db.collection("reservations").document(reservation.id).set(reservation).await()
        return reservation
    }

    @After
    fun cleanUp() = runBlocking {
        for (id in reservationIds) db.collection("reservations").document(id).delete().await()
    }

    // ---------- getWithUserId ----------

    @Test
    fun getWithUserIdFindsAllOfTheirReservations() = runBlocking {
        val user = newId("user")
        val past = save(user, newId("campsite"), -20, -18)
        val upcoming = save(user, newId("campsite"), 10, 12)
        val cancelled = save(user, newId("campsite"), 30, 31, ReservationStatus.CANCELLED_BY_ENTRANT)
        save(newId("other user"), newId("campsite"), 10, 12)

        val found = reservationRepo.getWithUserId(user)

        assertEquals(setOf(past, upcoming, cancelled), found.toSet())
    }

    @Test
    fun getWithUserIdIsEmptyWithNoReservations() = runBlocking {
        assertTrue(reservationRepo.getWithUserId(newId("user")).isEmpty())
    }

    // ---------- getLatestCompletedStay ----------

    @Test
    fun finishedStayCountsAsCompleted() = runBlocking {
        val user = newId("user")
        val campsite = newId("campsite")
        val stay = save(user, campsite, -10, -8)
        assertEquals(stay, reservationRepo.getLatestCompletedStay(user, campsite))
    }

    @Test
    fun latestOfSeveralStaysIsReturned() = runBlocking {
        val user = newId("user")
        val campsite = newId("campsite")
        save(user, campsite, -60, -58)
        val latest = save(user, campsite, -10, -8)
        save(user, campsite, -30, -27)
        assertEquals(latest, reservationRepo.getLatestCompletedStay(user, campsite))
    }

    @Test
    fun upcomingStayIsNotCompleted() = runBlocking {
        val user = newId("user")
        val campsite = newId("campsite")
        save(user, campsite, 5, 7)
        assertNull(reservationRepo.getLatestCompletedStay(user, campsite))
    }

    @Test
    fun stayEndingTodayIsNotCompletedYet() = runBlocking {
        // the stay is only over once the last day ends in Alberta
        val user = newId("user")
        val campsite = newId("campsite")
        save(user, campsite, -3, 0)
        assertNull(reservationRepo.getLatestCompletedStay(user, campsite))
    }

    @Test
    fun cancelledStayDoesNotCount() = runBlocking {
        val user = newId("user")
        val campsite = newId("campsite")
        save(user, campsite, -10, -8, ReservationStatus.CANCELLED_BY_ENTRANT)
        save(user, campsite, -20, -18, ReservationStatus.CANCELLED_BY_OWNER)
        assertNull(reservationRepo.getLatestCompletedStay(user, campsite))
    }

    @Test
    fun cancelledLaterStayIsSkippedForAnEarlierOne() = runBlocking {
        val user = newId("user")
        val campsite = newId("campsite")
        val earlier = save(user, campsite, -30, -28)
        save(user, campsite, -10, -8, ReservationStatus.CANCELLED_BY_OWNER)
        assertEquals(earlier, reservationRepo.getLatestCompletedStay(user, campsite))
    }

    @Test
    fun stayAtAnotherCampsiteDoesNotCount() = runBlocking {
        val user = newId("user")
        save(user, newId("campsite"), -10, -8)
        assertNull(reservationRepo.getLatestCompletedStay(user, newId("campsite")))
    }

    @Test
    fun someoneElsesStayDoesNotCount() = runBlocking {
        val campsite = newId("campsite")
        save(newId("other user"), campsite, -10, -8)
        assertNull(reservationRepo.getLatestCompletedStay(newId("user"), campsite))
    }
}
