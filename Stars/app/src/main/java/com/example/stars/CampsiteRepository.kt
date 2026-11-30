/*
Contains repository helper class to get and store Campsite objects from firestore
 */
package com.example.stars

import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.Query
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import java.util.UUID
import kotlinx.coroutines.tasks.await
import okhttp3.internal.notify

/**
 * A container of campsites stored in Firestore
 *
 * @param scope the global coroutine scope used to run basic database operations
 */
class CampsiteRepository(private val scope: CoroutineScope):
    AbstractUserDataRepository<Campsite>("campsites", scope, Campsite::class.java){
    
    /*
    function created from claude prompt: "fix numbers start at this new list." + "explain 7" + "fix both sides with 4"
    claude opus 5.5 2026-11-29
    https://claude.ai/code/cshk_01V7kgqrBGU1Kmunw7sHP8m4BmNPwQGWcbBsx2o5ZFaa6i
     */
    /**
     * Saves an owner's edits to [campsite]. Runs as a transaction on the server's latest copy:
     * - only the fields the owner edits are written (title, price, capacity, description, rules,
     *   availability, location), so ratings and reservation ids changed meanwhile are kept
     * - images are merged: [removedImages] are taken out and [addedImages] are added to the
     *   server's current list, so a picture an admin deleted meanwhile isn't brought back
     * A campsite that doesn't exist yet is created whole.
     */
    suspend fun saveOwnerEdits(
        campsite: Campsite,
        addedImages: List<String>,
        removedImages: List<String>
    ) {
        val doc = collection.document(campsite.id)
        db.runTransaction { transaction ->
            val current = transaction.get(doc).toObject(dataClass)
            if (current == null) {
                // New campsite: nothing on the server to overwrite
                transaction.set(doc, campsite)
                return@runTransaction null
            }

            val mergedImages = current.imageIds.filter { it !in removedImages } +
                    addedImages.filter { it !in current.imageIds }

            transaction.update(
                doc,
                mapOf(
                    "title" to campsite.title,
                    "price" to campsite.price,
                    "capacity" to campsite.capacity,
                    "description" to campsite.description,
                    "rules" to campsite.rules,
                    "availabilitySchedule" to campsite.availabilitySchedule.map {
                        mapOf("start" to it.start, "end" to it.end)
                    },
                    "location" to mapOf(
                        "latitude" to campsite.location.latitude,
                        "longitude" to campsite.location.longitude
                    ),
                    "imageIds" to mergedImages
                )
            )
            null
        }.await()
    }

    /**
     * Removes one image id from campsite [campsiteId] without rewriting any other field
     */
    fun removeImage(campsiteId: String, imageId: String) {
        scope.launch {
            collection.document(campsiteId)
                .update("imageIds", FieldValue.arrayRemove(imageId))
                .await()
        }
    }

    suspend fun removeCampsite(id: String) {
        val lotteryRepository = LotteryRepository(scope)
        val imageRepository = ImageRepository(scope)
        val notificationRepository = NotificationRepository(scope)

        /*
        function created from claude prompt: "fix numbers start at this new list." + "explain the problem in 5" + "fix it"
        claude opus 5.5 2026-11-29
        https://claude.ai/code/cshk_01V7kgqrBGU1Kmunw7sHP8m4BmNPwQGWcbBsx2o5ZFaa6i
         */
        for (lottery in lotteryRepository.getWithCampsiteId(id)) {
            val remainingCampsites = lottery.campsiteIDs.filter { it != id }
            if (remainingCampsites.isEmpty()) {
                // No campsites left: just delete it (no write first that could race the delete)
                lotteryRepository.removeWithId(lottery.id)

                for (user in lottery.entrantIDs){
                    // Every notification needs an id; an empty one crashed the app
                    // (claude opus 5.5 2026-11-29, prompt: "fix 1 to 3",
                    // https://claude.ai/code/cshk_01V7kgqrBGU1Kmunw7sHP8m4BmNPwQGWcbBsx2o5ZFaa6i)
                    notificationRepository.sendNotification(Notification(
                        UUID.randomUUID().toString(),
                        content = "All Campsites Deleted From Lottery, Lottery Deleted",
                        userId = user)
                    )
                }


            }
            else {
                // Only take this campsite out; entrant/winner lists are left alone so nothing
                // that changed since the read is overwritten
                runCatching { lotteryRepository.removeCampsiteFromLottery(lottery.id, id) }

                for (user in lottery.entrantIDs){
                    notificationRepository.sendNotification(Notification(
                        UUID.randomUUID().toString(),
                        content = "${getWithId(id)?.title} Deleted From Lottery",
                        navDestination = "waitlist details/${lottery.id}",
                        userId = user)
                    )
                }
            }
        }


        /*
        function created from claude prompt: "look through the code again and try to find bugs." + "fix 4"
        claude opus 5.5 2026-11-29
        https://claude.ai/code/cshk_01V7kgqrBGU1Kmunw7sHP8m4BmNPwQGWcbBsx2o5ZFaa6i
         */
        // Cancel the campsite's upcoming bookings and tell each guest, so nobody is left with an
        // "Accepted" reservation for a campsite that no longer exists. Stays that have already
        // finished are left alone so they stay in the guest's history.
        val reservationRepository = ReservationRepository(scope)
        val campsiteTitle = getWithId(id)?.title ?: "a campsite"
        val dateFormat = pickerDateFormat("MMM dd, yyyy", java.util.Locale.getDefault())
        val now = System.currentTimeMillis()
        for (reservation in reservationRepository.getWhereFieldEquals("campsiteId", id)) {
            val active = reservation.status == ReservationStatus.ACCEPTED ||
                    reservation.status == ReservationStatus.INVITED
            val notFinished = albertaEndOfDay(reservation.timeRange.end) >= now
            if (!active || !notFinished) continue

            // Only the status changes (the repository sends just the changed field)
            reservationRepository.addOrUpdate(
                reservation.copy(status = ReservationStatus.CANCELLED_BY_OWNER)
            )
            notificationRepository.sendNotification(Notification(
                UUID.randomUUID().toString(),
                userId = reservation.entrantId,
                content = "Your reservation at $campsiteTitle from " +
                        "${dateFormat.format(java.util.Date(reservation.timeRange.start))} to " +
                        "${dateFormat.format(java.util.Date(reservation.timeRange.end))} " +
                        "was cancelled because the campsite was removed"
            ))
        }

        for (imageId in getWithId(id)?.imageIds ?: emptyList()){
            imageRepository.deleteImage(imageId)
        }

        removeWithId(id)
    }

    /**
     * Gets a list of all campsites. Filtering and sorting are done in CampsiteFilter.kt
     *
     * @return list of all campsites, which can be empty if there are none
     */
    suspend fun getAllCampsites(): List<Campsite> {
        return getAll()
    }

    /**
     * Gets a list of all campsites owned by [userId]
     *
     * @return list of all campsites owned by the user, which will be empty if not applicable
     */
    override suspend fun getWithUserId(userId: String): List<Campsite> {
        return getWhereFieldEquals("ownerId", userId)
    }

    /**
     * Gets the rating [userId] gave the campsite with ID [campsiteId]
     *
     * @return the user's rating, or null if they haven't rated this campsite
     */
    suspend fun getUserRating(campsiteId: String, userId: String): Rating? {
        return collection.document(campsiteId)
            .collection("ratings")
            .document(userId)
            .get().await()
            .toObject(Rating::class.java)
    }

    /**
     * Gets every rating for the campsite with ID [campsiteId], newest first
     *
     * @return list of ratings, will be empty if none exist
     */
    suspend fun getRatings(campsiteId: String): List<Rating> {
        return collection.document(campsiteId)
            .collection("ratings")
            .orderBy("timestamp", Query.Direction.DESCENDING)
            .get().await()
            .toObjects(Rating::class.java)
    }


    /**
     * Adds or replaces [userId]'s rating of the campsite with ID [campsiteId],
     * and updates the campsite's ratingTotal and ratingCount to match
     *
     * @param stars the rating from 1.0 to 5.0, in increments of 0.5
     * @param comment optional comment from the user
     * @param stayRange the start and end time the user stayed at the campsite
     */
    suspend fun setRating(campsiteId: String, userId: String, stars: Double, comment: String, stayRange: EpochRange) {
        require (stars in 1.0..5.0) { "stars must be between 1.0 and 5.0, was $stars" }

        val campsiteDoc = collection.document(campsiteId)
        val ratingDoc = campsiteDoc.collection("ratings").document(userId)

        db.runTransaction { transaction ->
            val campsiteSnapshot = transaction.get(campsiteDoc)
            val oldRatingSnapshot = transaction.get(ratingDoc)
            val oldTotal = campsiteSnapshot.getDouble("ratingTotal") ?: 0.0
            val oldCount = campsiteSnapshot.getLong("ratingCount") ?: 0L
            val oldStars = oldRatingSnapshot.getDouble("stars")
            val newTotal: Double
            val newCount: Long
            if (oldStars == null) {
                // if its a new rating, add their stars rating and review count++
                newTotal = oldTotal + stars
                newCount = oldCount + 1
            } else {
                // if its editing an old rating, minus old stars, add new stars, and review count stays the same
                newTotal = oldTotal - oldStars + stars
                newCount = oldCount
            }

            transaction.set(
                ratingDoc,
                Rating(
                    userId = userId,
                    campsiteId = campsiteId,
                    stars = stars,
                    comment = comment.trim(),
                    stayRange = stayRange,
                    timestamp = System.currentTimeMillis()
                )
            )
            transaction.update(
                campsiteDoc,
                mapOf("ratingTotal" to newTotal, "ratingCount" to newCount)
            )
        }.await()
    }


    /**
     * deletes [userId]s rating of the campsite with ID [campsiteId] and removes it from the campsite's ratingTotal and ratingCount
     */
    suspend fun deleteRating(campsiteId: String, userId: String) {
        val campsiteDoc = collection.document(campsiteId)
        val ratingDoc = campsiteDoc.collection("ratings").document(userId)

        db.runTransaction { transaction ->
            val campsiteSnapshot = transaction.get(campsiteDoc)
            val ratingSnapshot = transaction.get(ratingDoc)

            val stars = ratingSnapshot.getDouble("stars") // will be null if rating doesnt exist
            if (stars != null) {
                val oldTotal = campsiteSnapshot.getDouble("ratingTotal") ?: 0.0
                val oldCount = campsiteSnapshot.getLong("ratingCount") ?: 0L

                transaction.delete(ratingDoc)
                transaction.update(
                    campsiteDoc,
                    mapOf(
                        "ratingTotal" to oldTotal - stars,
                        "ratingCount" to oldCount - 1)
                )
            }
        }.await()
    }

    /**
     * Clears the comment on [userId]s rating, but keeps the star rating and review count the same
     */
    suspend fun removeComment(campsiteId: String, userId: String) {
        collection.document(campsiteId)
            .collection("ratings")
            .document(userId)
            .update("comment", "")
            .await()
    }
}