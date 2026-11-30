package com.example.stars

/**
 * tests for abstract repository. written by AI then reviewed.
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
 * Tests for AbstractRepository and AbstractUserDataRepository, through NotificationRepository
 * (the simplest repository built on them), using the real Firestore database.
 */
class AbstractRepositoryTests {
    private val db = Firebase.firestore

    // two repositories, like the same data open on two phones
    private val phoneA = NotificationRepository(CoroutineScope(Dispatchers.IO))
    private val phoneB = NotificationRepository(CoroutineScope(Dispatchers.IO))

    private val ids = mutableListOf<String>()

    private fun newNotification(userId: String = "test_user_${UUID.randomUUID()}") = Notification(
        id = "test_notification_${UUID.randomUUID()}",
        userId = userId,
        content = "Repository test",
        navDestination = "campsite/c1"
    ).also { ids.add(it.id) }

    private suspend fun save(notification: Notification) {
        db.collection("notifications").document(notification.id).set(notification).await()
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
        for (id in ids) db.collection("notifications").document(id).delete().await()
    }

    // ---------- reading ----------

    @Test
    fun getWithIdReturnsTheDocument() = runBlocking {
        val notification = newNotification()
        save(notification)
        assertEquals(notification, phoneA.getWithId(notification.id))
    }

    @Test
    fun getWithIdOfAnEmptyIdIsNull() = runBlocking {
        // screens start with an empty id before anything has loaded
        assertNull(phoneA.getWithId(""))
    }

    @Test
    fun getWhereFieldEqualsFindsMatches() = runBlocking {
        val user = "test_user_${UUID.randomUUID()}"
        val a = newNotification(user).also { save(it) }
        val b = newNotification(user).also { save(it) }
        save(newNotification())
        assertEquals(setOf(a, b), phoneA.getWhereFieldEquals("userId", user).toSet())
    }

    @Test
    fun getAllIncludesSavedDocuments() = runBlocking {
        val a = newNotification().also { save(it) }
        val b = newNotification().also { save(it) }
        assertTrue(phoneA.getAll().containsAll(listOf(a, b)))
    }

    // ---------- writing ----------

    @Test
    fun addOrUpdateSavesANewDocument() = runBlocking {
        val notification = newNotification()
        phoneA.addOrUpdate(notification)
        waitFor { load(notification.id) == notification }
    }

    @Test
    fun editOnlySendsTheChangedField() = runBlocking {
        // both phones load the notification, then each changes a different field
        val notification = newNotification()
        save(notification)
        val onA = phoneA.getWithId(notification.id)!!
        val onB = phoneB.getWithId(notification.id)!!

        phoneA.addOrUpdate(onA.copy(read = true))
        waitFor { load(notification.id)?.read == true }
        phoneB.addOrUpdate(onB.copy(deleted = true))
        waitFor { load(notification.id)?.deleted == true }

        // phone B's edit didn't undo phone A's
        assertEquals(notification.copy(read = true, deleted = true), load(notification.id))
    }

    @Test
    fun editOfADocumentDeletedElsewhereSavesItAgain() = runBlocking {
        val notification = newNotification()
        save(notification)
        val loaded = phoneA.getWithId(notification.id)!!
        db.collection("notifications").document(notification.id).delete().await()

        phoneA.addOrUpdate(loaded.copy(read = true))

        waitFor { load(notification.id) == notification.copy(read = true) }
    }

    @Test
    fun removeWithIdDeletesTheDocument() = runBlocking {
        val notification = newNotification()
        save(notification)
        phoneA.removeWithId(notification.id)
        waitFor { load(notification.id) == null }
    }

    // ---------- listeners ----------

    @Test
    fun listenerHearsAboutChanges() = runBlocking {
        val notification = newNotification()
        save(notification)
        var latest: Notification? = null
        val registration = phoneA.addListenerToId(notification.id) { latest = it }
        try {
            waitFor { latest == notification }
            phoneB.addOrUpdate(notification.copy(read = true))
            waitFor { latest == notification.copy(read = true) }
        } finally {
            registration.remove()
        }
    }

    @Test
    fun collectionListenerSeesNewDocuments() = runBlocking {
        val notification = newNotification()
        var seen = emptyList<Notification?>()
        val registration = phoneA.addListener { seen = it }
        try {
            save(notification)
            waitFor { seen.contains(notification) }
        } finally {
            registration.remove()
        }
    }

    // ---------- AbstractUserDataRepository ----------

    @Test
    fun getWithUserIdUsesTheUsersId() = runBlocking {
        val user = "test_user_${UUID.randomUUID()}"
        val mine = newNotification(user).also { save(it) }
        save(newNotification())
        val repo: AbstractUserDataRepository<Notification> = phoneA
        assertEquals(listOf(mine), repo.getWithUserId(user))
    }
}
