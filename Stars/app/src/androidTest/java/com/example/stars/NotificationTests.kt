package com.example.stars

/**
 * tests for notifications, written by AI then reviewed.
 */

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/*
function created from claude prompt: "make files for them in the android test spot and create tests."
claude opus 5.5 2026-11-30
https://claude.ai/code/cshk_01V7kgqrBGU1Kmunw7sHP8m4BmNPwQGWcbBsx2o5ZFaa6i
 */
/**
 * Tests for the Notification data class
 */
class NotificationTests {

    @Test
    fun newNotificationIsUnreadAndNotDeleted() {
        val notification = Notification(id = "n1", userId = "u1", content = "You won!")
        assertFalse(notification.read)
        assertFalse(notification.deleted)
    }

    @Test
    fun newNotificationIsTimestampedNow() {
        val before = System.currentTimeMillis()
        val notification = Notification(id = "n1", userId = "u1", content = "You won!")
        val after = System.currentTimeMillis()
        assertTrue(notification.timestamp in before..after)
    }

    @Test
    fun notificationKeepsItsFields() {
        val notification = Notification(
            id = "n1",
            userId = "u1",
            content = "You have been invited to own a lottery",
            navDestination = "lottery invite/l1",
            senderIds = listOf("owner1")
        )
        assertEquals("n1", notification.id)
        assertEquals("u1", notification.userId)
        assertEquals("You have been invited to own a lottery", notification.content)
        assertEquals("lottery invite/l1", notification.navDestination)
        assertEquals(listOf("owner1"), notification.senderIds)
    }

    @Test
    fun deletingKeepsEverythingElse() {
        // the notifications screen deletes with copy(deleted = true)
        val notification = Notification(id = "n1", userId = "u1", content = "Hi", read = true)
        val deleted = notification.copy(deleted = true)
        assertTrue(deleted.deleted)
        assertEquals(notification.copy(deleted = true), deleted)
        assertEquals(notification.timestamp, deleted.timestamp)
        assertTrue(deleted.read)
    }
}
