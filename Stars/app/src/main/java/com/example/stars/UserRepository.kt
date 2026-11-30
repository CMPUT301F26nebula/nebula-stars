/*
Contains repository helper class to get and store UserProfile objects from firestore

TODO: Recalculate availability schedule for campsite after deleting user info (if necessary dependent on schedule implementation)
 */
package com.example.stars

import java.util.UUID
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

/**
 * A container of UserProfiles stored in Firestore
 *
 * @param scope the global coroutine scope used to run basic database operations
 */
class UserRepository(private val scope: CoroutineScope):
    AbstractRepository<UserProfile>("users", scope, UserProfile::class.java) {

    /**
     * Deletes the user [user] with ID [user.id] from the list of users
     * Also removes any campsites, reservations, and waiting list positions held by that user
     * Also edit [user] to be effectively deleted
     */
    suspend fun deleteUser(user: UserProfile) {
        val campsiteRepository = CampsiteRepository(scope)
        val imageRepository = ImageRepository(scope)
        val reservationRepository = ReservationRepository(scope)
        val lotteryRepository = LotteryRepository(scope)
        val notificationRepository = NotificationRepository(scope)
        val chatRepository = ChatRepository(scope)

        for (chat in chatRepository.getWithUserId(user.id)){

            if (chat.users.size == 2){
                chatRepository.removeWithId(chat.id)
            }
            else if (chat.users.size > 2){
                chatRepository.addOrUpdate(chat.copy(users = chat.users - user.id))
            }

        }

        for (notification in notificationRepository.getAll()){
            if (notification.userId == user.id){
                notificationRepository.removeWithId(notification.id)
            }
        }


        for (reservation in reservationRepository.getWithUserId(user.id)){
            reservationRepository.addOrUpdate(reservation.copy(status = ReservationStatus.CANCELLED_BY_ENTRANT))
        }

        /*
        function created from claude prompt: "fix numbers start at this new list." + "fix 10"
        claude opus 5.5 2026-11-29
        https://claude.ai/code/cshk_01V7kgqrBGU1Kmunw7sHP8m4BmNPwQGWcbBsx2o5ZFaa6i
         */
        // delete all userID's in the lottery system and redraw when necessary
        for (lottery in lotteryRepository.getAll()){

            val wasEntrant = user.id in lottery.entrantIDs
            val wasWinner = user.id in lottery.pendingWinnerIDs || user.id in lottery.confirmedIDs
            if (!wasEntrant && !wasWinner) continue

            // One write that removes just this user from all three lists, and wait for it, so
            // the redraw below sees the freed spot
            // (skip this lottery if the write fails, e.g. it was deleted, instead of stopping
            // the rest of the account deletion)
            val removed = runCatching { lotteryRepository.removeUser(lottery.id, user.id) }.isSuccess
            if (!removed) continue

            // A winner's spot opened up: draw a replacement while booking is still open
            if (wasWinner && System.currentTimeMillis() < lottery.bookingDeadline){
                lotteryRepository.redrawLottery(lottery.id)
            }
        }

        for (campsite in campsiteRepository.getWithUserId(user.id)) {
            campsiteRepository.removeCampsite(campsite.id)
        }

        if (user.profilePic != ""){
            imageRepository.deleteImage(user.profilePic)
        }

        user.name = ""
        user.email = ""
        user.phone = ""
        user.permission = UserPermission.ENTRANT
        user.profilePic = ""
        addOrUpdate(user)
    }

    /**
     * receives [ownerProfile] and uses it to delete all campsites registered by the owner
     * before demoting him to Entrant and banning him from ever again becoming owner or admin
     */
    suspend fun banOwner(ownerProfile: UserProfile) {

        val campsiteRepository = CampsiteRepository(scope)
        val notificationRepository = NotificationRepository(scope)
        val ownedCampsites = campsiteRepository.getWithUserId(ownerProfile.id)
        for (camp in ownedCampsites) {
            campsiteRepository.removeCampsite(camp.id)
        }

        ownerProfile.banned = true
        ownerProfile.permission = UserPermission.ENTRANT
        addOrUpdate(ownerProfile)
        // Every notification needs an id; an empty one crashed the app
        // (claude opus 5.5 2026-11-29, prompt: "fix 1 to 3",
        // https://claude.ai/code/cshk_01V7kgqrBGU1Kmunw7sHP8m4BmNPwQGWcbBsx2o5ZFaa6i)
        notificationRepository.sendNotification(Notification(
            UUID.randomUUID().toString(),
            userId = ownerProfile.id,
            content = "You have been banned from being an owner and your campsites and lotteries have been removed"
            )
        )
    }

    /**
     * Generted by claude prompt: "write me the code to make a listener for changes in user profile"
     * Claude sonnet 5.5, 2026-11-21
     * https://claude.ai/share/c67ca8f5-33e2-4715-a58d-36c88dbbfe32
     */
    /**
     * uses [userId] to watch firebase for changes in the current users profile so that you get
     * instantly returned to make user profile if you get deleted.
     */
    fun observeUser(userId: String): Flow<UserProfile?> = callbackFlow {
        val registration = collection.document(userId)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    close(error)                  // ends the flow and reports the error
                    return@addSnapshotListener
                }
                // null means the document doesn't exist (or was deleted)
                trySend(snapshot?.toObject(dataClass))
            }

        // runs when the collector stops, so the listener never leaks
        awaitClose { registration.remove() }
    }

    /**
     * Removes a [user] from the database
     */
    fun deleteUserEntirely(user: UserProfile) {
        removeWithId(user.id)
    }

}