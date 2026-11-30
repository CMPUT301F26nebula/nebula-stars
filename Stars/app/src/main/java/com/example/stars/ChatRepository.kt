/**
 * Class for getting user and owner chats from firebase
 */
package com.example.stars

import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.core.net.toUri
import android.util.Log
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

/**
 * Firebase accessor for user direct messages
 */
class ChatRepository(private val scope: CoroutineScope):
    AbstractUserDataRepository<Chat>("chats", scope, Chat::class.java) {

    val userRepository = UserRepository(scope)
    val imageRepository = ImageRepository(scope)

    /*
    function created from claude prompt: "fix numbers start at this new list." + "exlpain 3" + "fix it"
    claude opus 5.5 2026-11-29
    https://claude.ai/code/cshk_01V7kgqrBGU1Kmunw7sHP8m4BmNPwQGWcbBsx2o5ZFaa6i
     */
    /**
     * Adds [message] to [chat] without rewriting the message list, so two people sending at
     * the same time (or a phone that was offline) can't erase each other's messages.
     * Creates the chat document if it doesn't exist yet, and trims the history back to
     * [ChatLimits.MAX_HISTORY_LIMIT] when it gets too long.
     */
    fun sendMessage(chat: Chat, message: Message) {
        scope.launch {
            val doc = collection.document(chat.id)
            try {
                // arrayUnion appends just this message to whatever list is on the server
                doc.update("messages", FieldValue.arrayUnion(message)).await()
            } catch (e: FirebaseFirestoreException) {
                if (e.code == FirebaseFirestoreException.Code.NOT_FOUND) {
                    // Chat was never saved (or was deleted): create it with this message
                    doc.set(chat.addMessage(message)).await()
                } else {
                    Log.e("ChatRepository", "Failed to send message", e)
                }
                return@launch
            }

            // Keep the old history cap. The trim is a transaction, so a message arriving
            // while it runs makes it retry instead of being cut off.
            if (chat.messages.size + 1 > ChatLimits.MAX_HISTORY_LIMIT) {
                try {
                    db.runTransaction { transaction ->
                        val fresh = transaction.get(doc).toObject(dataClass)
                        if (fresh != null && fresh.messages.size > ChatLimits.MAX_HISTORY_LIMIT) {
                            transaction.update(
                                doc,
                                "messages",
                                fresh.messages.takeLast(ChatLimits.MAX_HISTORY_LIMIT)
                            )
                        }
                        null
                    }.await()
                } catch (e: Exception) {
                    Log.e("ChatRepository", "Failed to trim chat history", e)
                }
            }
        }
    }

    /**
     * Get a [List] of [Chat]s the user with [userId] is part of
     */
    override suspend fun getWithUserId(userId: String): List<Chat> {
        return collection
            .whereArrayContains("users", userId)
            .get().await().toObjects(dataClass)
    }

    /**
     * Gets the [Chat] between a [Pair] of [users] or creates one if it does not exist
     */
    suspend fun getOrCreate(users: Pair<UserProfile, UserProfile>): Chat {
        getWithId(Chat.uniqueIdFrom(users))?.let {
            return@getOrCreate it
        }
        // yknow what if theres anything kotlin got right its the Pair `to'
        val newChat = Chat.new(users)
        addOrUpdate(newChat)
        return newChat
    }

    /**
     * Gets [ChatParticipants] based on the [currentUser]
     *
     * @param currentUser device user
     * @param chat [Chat] to get participants from
     * @param imageHandler composable that renders a profile picture
     */
    suspend fun getChatParticipants(
        currentUser: UserProfile,
        chat: Chat,
        imageHandler: @Composable ((UserProfile?, Uri?) -> Unit)
    ): ChatParticipants {
        val userA = userRepository.getWithId(chat.userIdA())
        val userB = userRepository.getWithId(chat.userIdB())
        var pfpA: Uri? = null
        var pfpB: Uri? = null
        userA?.let {
            pfpA = imageRepository.getImageUri(it.profilePic)?.toUri()
        }
        userB?.let {
            pfpB = imageRepository.getImageUri(it.profilePic)?.toUri()
        }

        if (currentUser.id == userB?.id) {
            return ChatParticipants(
                local = userB,
                remote = userA,
                localPFP = { imageHandler(userB, pfpB) },
                remotePFP = { imageHandler(userA, pfpA) }
            )
        }
        return ChatParticipants(
            local = userA,
            remote = userB,
            localPFP = { imageHandler(userA, pfpA) },
            remotePFP = { imageHandler(userB, pfpB) }
        )
    }
}