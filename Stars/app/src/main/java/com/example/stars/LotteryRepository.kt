/**
 * Contains repository helper class to get and store Lottery objects from firestore
 */
package com.example.stars

import com.google.firebase.firestore.FieldValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

/**
 * A container of lotteries stored in Firestore
 *
 * @param scope the global coroutine scope used to run basic database operations
 */
class LotteryRepository(private val scope: CoroutineScope):
    AbstractUserDataRepository<Lottery>("lotteries", scope, Lottery::class.java) {

    /**
     * Gets a list of all lotteries run by [userId]
     *
     * @return list of all lotteries run by the user, which will be empty if not applicable
     */
    override suspend fun getWithUserId(userId: String): List<Lottery> {
        return collection
            .whereArrayContains("ownerIDs", userId)
            .get().await()
            .toObjects(dataClass)
    }

    /**
     * Gets a list of all lotteries for campsite [campsiteId]]
     *
     * @return list of all lotteries run by the user, which will be empty if not applicable
     */
    suspend fun getWithCampsiteId(campsiteId: String): List<Lottery> {
        return collection
            .whereArrayContains("campsiteIDs", campsiteId)
            .get().await()
            .toObjects(dataClass)
    }

    /*
    function created from claude prompt: "thats fine. Are there any firebase overwrite bugs?"
    claude opus 5.5 2026-11-29
    https://claude.ai/code/cshk_01V7kgqrBGU1Kmunw7sHP8m4BmNPwQGWcbBsx2o5ZFaa6i
     */
    /**
     * Adds [userId] to the entrants of lottery [lotteryId].
     * Runs as a transaction on the server's latest copy, so two people joining at once can't
     * overwrite each other and the waitlist can't go over capacity.
     *
     * @return true if the user is an entrant afterwards, false if the lottery is closed, full or missing
     */
    suspend fun joinLottery(lotteryId: String, userId: String): Boolean {
        val doc = collection.document(lotteryId)
        return db.runTransaction { transaction ->
            val lottery = transaction.get(doc).toObject(dataClass)
                ?: return@runTransaction false
            when {
                userId in lottery.entrantIDs -> true
                lottery.deadline <= System.currentTimeMillis() -> false
                lottery.entrantIDs.size >= lottery.waitlistCapacity -> false
                else -> {
                    // arrayUnion adds just this ID to whatever the list is on the server
                    transaction.update(doc, "entrantIDs", FieldValue.arrayUnion(userId))
                    true
                }
            }
        }.await()
    }

    /**
     * Removes [userId] from the entrants of lottery [lotteryId] without rewriting the list
     */
    fun leaveLottery(lotteryId: String, userId: String) {
        scope.launch {
            collection.document(lotteryId)
                .update("entrantIDs", FieldValue.arrayRemove(userId))
                .await()
        }
    }

    /*
    function created from claude prompt: "fix 2" (accept as a transaction), then
    "fix numbers start at this new list." + "fix 2" (claim booked days so two winners can't
    book the same dates)
    claude opus 5.5 2026-11-29
    https://claude.ai/code/cshk_01V7kgqrBGU1Kmunw7sHP8m4BmNPwQGWcbBsx2o5ZFaa6i
     */
    /** What happened when a winner tried to accept and book */
    enum class AcceptResult { CONFIRMED, NOT_PENDING, DATES_TAKEN }

    /**
     * @param result what happened
     * @param takenDays when [result] is DATES_TAKEN, the days (midnight UTC) someone else holds
     */
    data class AcceptOutcome(val result: AcceptResult, val takenDays: Set<Long> = emptySet())

    /**
     * Confirms the winner of [reservation] in lottery [lotteryId] and books the reservation,
     * all in one transaction on the server's latest data:
     * - the user must still be a pending winner and booking must still be open
     * - every day of the stay is claimed as a document in campsites/{id}/bookedDays/{day}, so two
     *   winners booking overlapping days at the same time can't both succeed
     * - a day held by a cancelled (or deleted) reservation counts as free
     * Either everything is saved or nothing is.
     */
    suspend fun acceptWinAndBook(lotteryId: String, reservation: Reservation): AcceptOutcome {
        val lotteryDoc = collection.document(lotteryId)
        val reservations = db.collection("reservations")
        val bookedDays = db.collection("campsites").document(reservation.campsiteId)
            .collection("bookedDays")

        // Every day of the stay, as midnight UTC (the value the date picker uses)
        val dayMs = 86_400_000L
        val days = buildList {
            var d = reservation.timeRange.start - Math.floorMod(reservation.timeRange.start, dayMs)
            while (d <= reservation.timeRange.end) {
                add(d)
                d += dayMs
            }
        }

        return db.runTransaction { transaction ->
            // ---- reads (Firestore requires all reads before any writes) ----
            val lottery = transaction.get(lotteryDoc).toObject(dataClass)
                ?: return@runTransaction AcceptOutcome(AcceptResult.NOT_PENDING)
            val bookingClosed = lottery.bookingDeadline > 0L &&
                    System.currentTimeMillis() >= lottery.bookingDeadline
            if (reservation.entrantId !in lottery.pendingWinnerIDs || bookingClosed) {
                return@runTransaction AcceptOutcome(AcceptResult.NOT_PENDING)
            }

            val taken = mutableSetOf<Long>()
            for (day in days) {
                val holderId = transaction.get(bookedDays.document(day.toString()))
                    .getString("reservationId") ?: continue
                if (holderId == reservation.id) continue
                // The day is only taken if the reservation holding it is still active
                val status = transaction.get(reservations.document(holderId)).getString("status")
                if (status == ReservationStatus.ACCEPTED.name || status == ReservationStatus.INVITED.name) {
                    taken.add(day)
                }
            }
            if (taken.isNotEmpty()) {
                return@runTransaction AcceptOutcome(AcceptResult.DATES_TAKEN, taken)
            }

            // ---- writes ----
            for (day in days) {
                transaction.set(
                    bookedDays.document(day.toString()),
                    mapOf("reservationId" to reservation.id, "day" to day)
                )
            }
            transaction.set(reservations.document(reservation.id), reservation)
            // Both lists change in one update, so they can't end up out of step
            transaction.update(
                lotteryDoc,
                mapOf(
                    "pendingWinnerIDs" to FieldValue.arrayRemove(reservation.entrantId),
                    "confirmedIDs" to FieldValue.arrayUnion(reservation.entrantId)
                )
            )
            AcceptOutcome(AcceptResult.CONFIRMED)
        }.await()
    }

    /*
    function created from claude prompt: "fix numbers start at this new list. Fix 1."
    claude opus 5.5 2026-11-29
    https://claude.ai/code/cshk_01V7kgqrBGU1Kmunw7sHP8m4BmNPwQGWcbBsx2o5ZFaa6i
     */
    /**
     * Saves the owner-editable settings of [lottery] (campsites, dates, deadlines, number of
     * winners, capacity). Runs as a transaction on the server's latest copy and never writes
     * the entrant/winner lists, so people who join while the owner is editing aren't removed.
     * A lottery that doesn't exist yet is created whole.
     *
     * @return true if saved, false if the lottery's entry deadline has already passed
     */
    suspend fun updateSettings(lottery: Lottery): Boolean {
        val doc = collection.document(lottery.id)
        return db.runTransaction { transaction ->
            val current = transaction.get(doc).toObject(dataClass)
            if (current == null) {
                // New lottery: nothing on the server to overwrite
                transaction.set(doc, lottery)
                return@runTransaction true
            }
            // Entry closed (the draw may already have run): don't let a stale screen change it
            if (current.deadline > 0L && current.deadline <= System.currentTimeMillis()) {
                return@runTransaction false
            }
            transaction.update(
                doc,
                mapOf(
                    "campsiteIDs" to lottery.campsiteIDs.toList(),
                    "timePeriod" to mapOf(
                        "start" to lottery.timePeriod.start,
                        "end" to lottery.timePeriod.end
                    ),
                    "deadline" to lottery.deadline,
                    "numWinners" to lottery.numWinners,
                    // Never below the number of people who have already joined
                    "waitlistCapacity" to maxOf(lottery.waitlistCapacity, current.entrantIDs.size),
                    "bookingDeadline" to lottery.bookingDeadline
                )
            )
            true
        }.await()
    }

    /*
    function created from claude prompt: "fix numbers start at this new list." + "fix 10"
    claude opus 5.5 2026-11-29
    https://claude.ai/code/cshk_01V7kgqrBGU1Kmunw7sHP8m4BmNPwQGWcbBsx2o5ZFaa6i
     */
    /**
     * Removes [userId] from the entrants, pending winners and confirmed users of lottery
     * [lotteryId] in one write, and waits for it to finish. Only this user's ID is removed,
     * so anyone else who joined or was drawn meanwhile is kept.
     */
    suspend fun removeUser(lotteryId: String, userId: String) {
        collection.document(lotteryId).update(
            mapOf(
                "entrantIDs" to FieldValue.arrayRemove(userId),
                "pendingWinnerIDs" to FieldValue.arrayRemove(userId),
                "confirmedIDs" to FieldValue.arrayRemove(userId)
            )
        ).await()
    }

    /*
    function created from claude prompt: "fix numbers start at this new list." + "explain the problem in 5" + "fix it"
    claude opus 5.5 2026-11-29
    https://claude.ai/code/cshk_01V7kgqrBGU1Kmunw7sHP8m4BmNPwQGWcbBsx2o5ZFaa6i
     */
    /**
     * Removes campsite [campsiteId] from lottery [lotteryId] without rewriting any other field
     */
    suspend fun removeCampsiteFromLottery(lotteryId: String, campsiteId: String) {
        collection.document(lotteryId)
            .update("campsiteIDs", FieldValue.arrayRemove(campsiteId))
            .await()
    }

    /**
     * Removes [userId] from the pending winners and entrants of lottery [lotteryId], then
     * redraws. The redraw only starts after the write has finished, so the cloud function
     * sees the freed spot.
     */
    suspend fun declineWin(lotteryId: String, userId: String) {
        collection.document(lotteryId).update(
            mapOf(
                "pendingWinnerIDs" to FieldValue.arrayRemove(userId),
                "entrantIDs" to FieldValue.arrayRemove(userId)
            )
        ).await()
        redrawLottery(lotteryId)
    }

    /*
    /**
     * Gets the Lottery from Firestore associated with the given ID
     */
    suspend fun getFromId(lotteryId: String): Lottery? {
        return getFromId(lotteryId)
    }

    /**
     * Adds or updates a [lottery] in the lotteries list
     * If lottery.id matches an existing lottery, updates it, otherwise creates a new entry
     */
    fun addOrUpdate(lottery: Lottery) {
        addOrUpdateFromId(lottery.id, lottery)
    }

    /**
     * Deletes the lottery with ID [lotteryId] from the list of users
     */
    fun removeFromId(lotteryId: String) {
        removeFromId(lotteryId)
    }
    */
}