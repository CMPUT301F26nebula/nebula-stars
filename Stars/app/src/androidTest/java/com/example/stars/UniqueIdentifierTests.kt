package com.example.stars

/**
 * tests for unique ID stuff. Written by AI and then reviewed.
 */

import com.google.firebase.Firebase
import com.google.firebase.firestore.firestore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.tasks.await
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
 * Tests for the UniqueIdentifier interface: every stored class exposes its id through it,
 * and repositories save each object under that id
 */
class UniqueIdentifierTests {

    @Test
    fun everyStoredClassExposesItsId() {
        val items: List<UniqueIdentifier> = listOf(
            UserProfile(id = "user"),
            Campsite(id = "campsite"),
            Lottery(id = "lottery"),
            Reservation(id = "reservation"),
            Notification(id = "notification"),
            ImageUpload(id = "image"),
            Chat(id = "chat"),
            Message(id = "message")
        )
        assertEquals(
            listOf("user", "campsite", "lottery", "reservation", "notification", "image", "chat", "message"),
            items.map { it.id }
        )
    }

    @Test
    fun addOrUpdateSavesUnderTheObjectsId() = runBlocking {
        val db = Firebase.firestore
        val repo = NotificationRepository(CoroutineScope(Dispatchers.IO))
        val notification = Notification(
            id = "test_notification_${UUID.randomUUID()}",
            userId = "test_user",
            content = "Saved by id"
        )
        try {
            repo.addOrUpdate(notification)
            var saved: Notification? = null
            repeat(50) {
                if (saved == null) {
                    saved = db.collection("notifications").document(notification.id)
                        .get().await().toObject(Notification::class.java)
                    if (saved == null) delay(200)
                }
            }
            assertTrue("never saved", saved != null)
            assertEquals(notification, saved)
        } finally {
            db.collection("notifications").document(notification.id).delete().await()
        }
    }
}
