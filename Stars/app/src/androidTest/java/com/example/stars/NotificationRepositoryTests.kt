package com.example.stars

/**
 * tests for the notification repository. Written by AI then reviewed.
 */

import com.google.firebase.Firebase
import com.google.firebase.firestore.firestore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.tasks.await
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.UUID

/*
function created from claude prompt: "make files for them in the android test spot and create tests."
claude opus 5.5 2026-11-30
https://claude.ai/code/cshk_01V7kgqrBGU1Kmunw7sHP8m4BmNPwQGWcbBsx2o5ZFaa6i
 */
/**
 * Tests for NotificationRepository, using the real Firestore database.
 * sendNotification isn't tested because it also calls the sendPushNotification cloud function.
 */
class NotificationRepositoryTests {
    private val db = Firebase.firestore

    // Own scope so launched writes (markAsRead) run right away
    private val notificationRepo = NotificationRepository(CoroutineScope(Dispatchers.IO))

    private val notificationIds = mutableListOf<String>()

    private fun newId(prefix: String) = "test_${prefix}_${UUID.randomUUID()}"

    /** saves a notification straight to Firestore */
    private suspend fun save(notification: Notification): Notification {
        notificationIds.add(notification.id)
        db.collection("notifications").document(notification.id).set(notification).await()
        return notification
    }

    private suspend fun load(id: String): Notification? =
        db.collection("notifications").document(id).get().await().toObject(Notification::class.java)

    /** checks [condition] every 200ms for up to 10 seconds, for writes that aren't awaited */
    private suspend fun waitFor(condition: suspend () -> Boolean) {
        repeat(50) {
            if (condition()) return
            delay(200)
        }
        throw AssertionError("condition not met within 10 seconds")
    }

    @After
    fun cleanUp() = runBlocking {
        for (id in notificationIds) db.collection("notifications").document(id).delete().await()
    }

    @Test
    fun getWithUserIdFindsOnlyThatUsersNotifications() = runBlocking {
        val user = newId("user")
        val first = save(Notification(id = newId("n"), userId = user, content = "You won!"))
        val second = save(Notification(id = newId("n"), userId = user, content = "Book by Friday"))
        save(Notification(id = newId("n"), userId = newId("other user"), content = "Not yours"))

        val found = notificationRepo.getWithUserId(user)

        assertEquals(setOf(first, second), found.toSet())
    }

    @Test
    fun getWithUserIdIsEmptyForUserWithNoNotifications() = runBlocking {
        assertTrue(notificationRepo.getWithUserId(newId("user")).isEmpty())
    }

    @Test
    fun getWithUserIdFindsAdminNotifications() = runBlocking {
        // admin requests are sent to "ADMINS" instead of a user
        val request = save(
            Notification(id = newId("n"), userId = "ADMINS", content = "Admin request from test")
        )
        assertTrue(notificationRepo.getWithUserId("ADMINS").contains(request))
    }

    @Test
    fun globalNotificationsIncludeEveryUsersNotifications() = runBlocking {
        val a = save(Notification(id = newId("n"), userId = newId("user"), content = "A"))
        val b = save(Notification(id = newId("n"), userId = newId("user"), content = "B"))
        val all = notificationRepo.getGlobalNotifications()
        assertTrue(all.containsAll(listOf(a, b)))
    }

    @Test
    fun markAsReadOnlyChangesRead() = runBlocking {
        val notification = save(
            Notification(
                id = newId("n"),
                userId = newId("user"),
                content = "You have been invited to own a lottery",
                navDestination = "lottery invite/l1",
                senderIds = listOf("owner1")
            )
        )
        notificationRepo.markAsRead(notification)
        waitFor { load(notification.id)?.read == true }
        assertEquals(notification.copy(read = true), load(notification.id))
    }

}
