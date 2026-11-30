package com.example.stars

/**
 * tests for chat repository. written by AI then reviewed.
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
 * Tests for ChatRepository and ChatParticipants, using the real Firestore database.
 * Every test uses random user IDs and deletes the users and chats it made afterward.
 */
class ChatRepositoryTests {
    private val db = Firebase.firestore

    // Own scope so launched writes (sendMessage, addOrUpdate) run right away
    private val chatRepo = ChatRepository(CoroutineScope(Dispatchers.IO))

    private val userIds = mutableListOf<String>()
    private val chatIds = mutableListOf<String>()

    /** saves a test user straight to Firestore */
    private suspend fun newUser(name: String): UserProfile {
        val user = UserProfile(id = "test_user_${UUID.randomUUID()}", name = name)
        userIds.add(user.id)
        db.collection("users").document(user.id).set(user).await()
        return user
    }

    /** a chat between [a] and [b], remembered for clean up */
    private fun chatBetween(a: UserProfile, b: UserProfile): Chat {
        val chat = Chat.new(a to b)
        chatIds.add(chat.id)
        return chat
    }

    /** reads a chat straight from Firestore */
    private suspend fun load(id: String): Chat? =
        db.collection("chats").document(id).get().await().toObject(Chat::class.java)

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
        for (id in chatIds) db.collection("chats").document(id).delete().await()
        for (id in userIds) db.collection("users").document(id).delete().await()
    }

    // ---------- sendMessage ----------

    @Test
    fun firstMessageCreatesTheChat() = runBlocking {
        val entrant = newUser("Entrant")
        val owner = newUser("Owner")
        val chat = chatBetween(entrant, owner)
        val message = Message.new(entrant.id, "Is the campsite near a lake?", System.currentTimeMillis())

        chatRepo.sendMessage(chat, message)

        waitFor { load(chat.id) != null }
        val saved = load(chat.id)!!
        assertEquals(chat.users, saved.users)
        assertEquals(listOf(message), saved.messages)
    }

    @Test
    fun replyIsAddedAfterTheFirstMessage() = runBlocking {
        val entrant = newUser("Entrant")
        val owner = newUser("Owner")
        val chat = chatBetween(entrant, owner)
        val question = Message.new(entrant.id, "Is the campsite near a lake?", System.currentTimeMillis())
        chatRepo.sendMessage(chat, question)
        waitFor { load(chat.id) != null }

        val answer = Message.new(owner.id, "Yes, about 5 minutes away", System.currentTimeMillis() + 1)
        chatRepo.sendMessage(load(chat.id)!!, answer)

        waitFor { load(chat.id)?.messages?.size == 2 }
        assertEquals(listOf(question, answer), load(chat.id)!!.messages)
    }

    @Test
    fun messagesSentAtTheSameTimeAreBothKept() = runBlocking {
        val entrant = newUser("Entrant")
        val owner = newUser("Owner")
        val chat = chatBetween(entrant, owner)
        val first = Message.new(entrant.id, "Hello", System.currentTimeMillis())
        chatRepo.sendMessage(chat, first)
        waitFor { load(chat.id) != null }

        // both people send from the same (now out of date) copy of the chat
        val stale = load(chat.id)!!
        val fromEntrant = Message.new(entrant.id, "Are dogs allowed?", System.currentTimeMillis() + 1)
        val fromOwner = Message.new(owner.id, "Welcome!", System.currentTimeMillis() + 2)
        chatRepo.sendMessage(stale, fromEntrant)
        chatRepo.sendMessage(stale, fromOwner)

        waitFor { load(chat.id)?.messages?.size == 3 }
        val saved = load(chat.id)!!.messages
        assertTrue(saved.containsAll(listOf(first, fromEntrant, fromOwner)))
    }

    // ---------- getOrCreate and getWithUserId ----------

    @Test
    fun getOrCreateMakesANewChat() = runBlocking {
        val entrant = newUser("Entrant")
        val owner = newUser("Owner")
        chatIds.add(Chat.uniqueIdFrom(entrant to owner))

        val chat = chatRepo.getOrCreate(entrant to owner)

        assertEquals(Chat.new(entrant to owner), chat)
        waitFor { load(chat.id) != null }
    }

    @Test
    fun getOrCreateReturnsTheExistingChat() = runBlocking {
        val entrant = newUser("Entrant")
        val owner = newUser("Owner")
        val chat = chatBetween(entrant, owner)
        val message = Message.new(entrant.id, "Hi", System.currentTimeMillis())
        chatRepo.sendMessage(chat, message)
        waitFor { load(chat.id) != null }

        // the owner opens the chat from their side
        val found = chatRepo.getOrCreate(owner to entrant)

        assertEquals(chat.id, found.id)
        assertEquals(listOf(message), found.messages)
    }

    @Test
    fun getWithUserIdFindsOnlyThatUsersChats() = runBlocking {
        val entrant = newUser("Entrant")
        val owner = newUser("Owner")
        val otherOwner = newUser("Other Owner")
        val chatA = chatBetween(entrant, owner)
        val chatB = chatBetween(entrant, otherOwner)
        val notTheirs = chatBetween(owner, otherOwner)
        val now = System.currentTimeMillis()
        chatRepo.sendMessage(chatA, Message.new(entrant.id, "Hi", now))
        chatRepo.sendMessage(chatB, Message.new(entrant.id, "Hi", now))
        chatRepo.sendMessage(notTheirs, Message.new(owner.id, "Hi", now))
        waitFor { load(chatA.id) != null && load(chatB.id) != null && load(notTheirs.id) != null }

        val found = chatRepo.getWithUserId(entrant.id).map { it.id }

        assertEquals(setOf(chatA.id, chatB.id), found.toSet())
    }

    // ---------- getChatParticipants / ChatParticipants ----------

    @Test
    fun participantsPutTheCurrentUserFirst() = runBlocking {
        val entrant = newUser("Entrant")
        val owner = newUser("Owner")
        val chat = chatBetween(entrant, owner)

        val entrantView = chatRepo.getChatParticipants(entrant, chat) { _, _ -> }
        assertEquals(entrant, entrantView.local)
        assertEquals(owner, entrantView.remote)

        val ownerView = chatRepo.getChatParticipants(owner, chat) { _, _ -> }
        assertEquals(owner, ownerView.local)
        assertEquals(entrant, ownerView.remote)
    }
}
