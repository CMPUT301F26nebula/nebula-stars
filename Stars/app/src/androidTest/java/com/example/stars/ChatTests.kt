package com.example.stars

/**
 * tests for chats. written by AI then reviewed.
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
 * Tests for the Chat and Message data classes and ChatLimits
 */
class ChatTests {
    private val entrant = UserProfile(id = "entrant", name = "Entrant")
    private val owner = UserProfile(id = "owner", name = "Owner")

    // ---------- ChatLimits ----------

    @Test
    fun chatLimitsMatchTheAppRules() {
        assertEquals(1000, ChatLimits.MAX_HISTORY_LIMIT)
        assertEquals(255, ChatLimits.MAX_CHAR_LIMIT)
    }

    // ---------- Chat ids ----------

    @Test
    fun chatIdIsTheSameWhoeverStartsIt() {
        assertEquals(
            Chat.uniqueIdFrom(entrant to owner),
            Chat.uniqueIdFrom(owner to entrant)
        )
    }

    @Test
    fun chatIdJoinsBothUserIdsInOrder() {
        // "entrant" sorts before "owner"
        assertEquals("entrant_owner", Chat.uniqueIdFrom(owner to entrant))
    }

    @Test
    fun differentPairsGetDifferentChats() {
        val otherOwner = UserProfile(id = "owner2")
        assertNotEquals(
            Chat.uniqueIdFrom(entrant to owner),
            Chat.uniqueIdFrom(entrant to otherOwner)
        )
    }

    // ---------- Chat.new and participants ----------

    @Test
    fun newChatHasBothUsersAndNoMessages() {
        val chat = Chat.new(entrant to owner)
        assertEquals(Chat.uniqueIdFrom(entrant to owner), chat.id)
        assertEquals(listOf("entrant", "owner"), chat.users)
        assertTrue(chat.messages.isEmpty())
    }

    @Test
    fun userIdAAndBAreTheTwoParticipants() {
        val chat = Chat.new(owner to entrant)
        assertEquals("owner", chat.userIdA())
        assertEquals("entrant", chat.userIdB())
    }

    // ---------- addMessage ----------

    @Test
    fun addMessagePutsMessageAtTheEnd() {
        val first = Message.new("entrant", "hi", 1_000L)
        val second = Message.new("owner", "hello", 2_000L)
        val chat = Chat.new(entrant to owner).addMessage(first).addMessage(second)
        assertEquals(listOf(first, second), chat.messages)
    }

    @Test
    fun addMessageDoesNotChangeTheOriginalChat() {
        val chat = Chat.new(entrant to owner)
        chat.addMessage(Message.new("entrant", "hi", 1_000L))
        assertTrue(chat.messages.isEmpty())
    }

    @Test
    fun addMessageKeepsIdAndUsers() {
        val chat = Chat.new(entrant to owner)
        val updated = chat.addMessage(Message.new("entrant", "hi", 1_000L))
        assertEquals(chat.id, updated.id)
        assertEquals(chat.users, updated.users)
    }

    @Test
    fun fullHistoryDropsTheOldestMessage() {
        // a chat that has reached the history limit
        val history = (1..ChatLimits.MAX_HISTORY_LIMIT).map {
            Message.new("entrant", "message $it", it.toLong())
        }
        val chat = Chat.new(entrant to owner, history)
        val newest = Message.new("owner", "newest", 5_000L)

        val updated = chat.addMessage(newest)

        assertEquals(ChatLimits.MAX_HISTORY_LIMIT, updated.messages.size)
        assertEquals(history[1], updated.messages.first())
        assertEquals(newest, updated.messages.last())
    }

    // ---------- Message ----------

    @Test
    fun newMessageKeepsItsFields() {
        val message = Message.new("entrant", "hi there", 1_234L)
        assertEquals("entrant", message.senderId)
        assertEquals("hi there", message.text)
        assertEquals(1_234L, message.timestamp)
        assertEquals(Message.uniqueIdFrom("entrant", "hi there", 1_234L), message.id)
    }

    @Test
    fun messagesSentAtDifferentTimesGetDifferentIds() {
        assertNotEquals(
            Message.new("entrant", "hi", 1_000L).id,
            Message.new("entrant", "hi", 1_001L).id
        )
    }

    @Test
    fun differentMessagesAtTheSameTimeGetDifferentIds() {
        // the two chat participants sending at the same moment
        assertNotEquals(
            Message.new("entrant", "hi", 1_000L).id,
            Message.new("owner", "hi", 1_000L).id
        )
        assertNotEquals(
            Message.new("entrant", "hi", 1_000L).id,
            Message.new("entrant", "bye", 1_000L).id
        )
    }
}
