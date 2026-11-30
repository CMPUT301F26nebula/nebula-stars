package com.example.stars

/**
 * tests for ratings. Written by AI then reviewed.
 */

import com.google.firebase.Firebase
import com.google.firebase.firestore.firestore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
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
 * Tests for the Rating data class, saved and read through CampsiteRepository on the real
 * Firestore database. Each test makes its own campsite and deletes it and its ratings afterward.
 */
class RatingTests {
    private val db = Firebase.firestore
    private val campsiteRepo = CampsiteRepository(CoroutineScope(Dispatchers.IO))

    private val dayMs = 86_400_000L

    // campsite id -> user ids that rated it, for clean up
    private val ratingsMade = mutableMapOf<String, MutableList<String>>()

    /** a past stay of a few days, like a completed reservation */
    private val pastStay = EpochRange(
        System.currentTimeMillis() - 10 * dayMs,
        System.currentTimeMillis() - 7 * dayMs
    )

    /** saves an unrated campsite straight to Firestore */
    private suspend fun newCampsite(): Campsite {
        val campsite = Campsite(
            id = "test_campsite_${UUID.randomUUID()}",
            title = "Rating Test Campsite",
            ownerId = "test_owner",
            capacity = 4
        )
        ratingsMade[campsite.id] = mutableListOf()
        db.collection("campsites").document(campsite.id).set(campsite).await()
        return campsite
    }

    private suspend fun rate(campsite: Campsite, userId: String, stars: Double, comment: String = "") {
        ratingsMade.getValue(campsite.id).add(userId)
        campsiteRepo.setRating(campsite.id, userId, stars, comment, pastStay)
    }

    private suspend fun loadCampsite(id: String): Campsite =
        db.collection("campsites").document(id).get().await().toObject(Campsite::class.java)!!

    @After
    fun cleanUp() = runBlocking {
        for ((campsiteId, userIds) in ratingsMade) {
            val campsiteDoc = db.collection("campsites").document(campsiteId)
            for (userId in userIds) campsiteDoc.collection("ratings").document(userId).delete().await()
            campsiteDoc.delete().await()
        }
    }

    @Test
    fun ratingIsSavedWithItsFields() = runBlocking {
        val campsite = newCampsite()
        val before = System.currentTimeMillis()

        rate(campsite, "test_user_1", 4.5, "Great views")

        val rating = campsiteRepo.getRatings(campsite.id).single()
        assertEquals("test_user_1", rating.userId)
        assertEquals(campsite.id, rating.campsiteId)
        assertEquals(4.5, rating.stars, 0.0)
        assertEquals("Great views", rating.comment)
        assertEquals(pastStay, rating.stayRange)
        assertTrue(rating.timestamp >= before)
    }

    @Test
    fun commentIsTrimmed() = runBlocking {
        val campsite = newCampsite()
        rate(campsite, "test_user_1", 3.0, "  Quiet at night  ")
        assertEquals("Quiet at night", campsiteRepo.getRatings(campsite.id).single().comment)
    }

    @Test
    fun ratingUpdatesTheCampsiteAverage() = runBlocking {
        val campsite = newCampsite()
        rate(campsite, "test_user_1", 5.0)
        rate(campsite, "test_user_2", 3.0)

        val saved = loadCampsite(campsite.id)
        assertEquals(2, saved.ratingCount)
        assertEquals(8.0, saved.ratingTotal, 0.0)
        assertEquals(4.0, saved.averageRating, 0.0)
    }

    @Test
    fun ratingAgainReplacesTheOldRating() = runBlocking {
        // each user gets one rating per campsite
        val campsite = newCampsite()
        rate(campsite, "test_user_1", 2.0, "Too buggy")
        rate(campsite, "test_user_1", 4.0, "Better after the bugs left")

        val rating = campsiteRepo.getRatings(campsite.id).single()
        assertEquals(4.0, rating.stars, 0.0)
        assertEquals("Better after the bugs left", rating.comment)
        val saved = loadCampsite(campsite.id)
        assertEquals(1, saved.ratingCount)
        assertEquals(4.0, saved.ratingTotal, 0.0)
    }

    @Test
    fun ratingsComeBackNewestFirst() = runBlocking {
        val campsite = newCampsite()
        rate(campsite, "test_user_1", 3.0)
        rate(campsite, "test_user_2", 4.0)
        rate(campsite, "test_user_3", 5.0)

        val ratings = campsiteRepo.getRatings(campsite.id)
        assertEquals(listOf("test_user_3", "test_user_2", "test_user_1"), ratings.map { it.userId })
    }

    @Test
    fun deletingARatingTakesItOutOfTheAverage() = runBlocking {
        val campsite = newCampsite()
        rate(campsite, "test_user_1", 5.0)
        rate(campsite, "test_user_2", 1.0)

        campsiteRepo.deleteRating(campsite.id, "test_user_2")

        assertEquals(listOf("test_user_1"), campsiteRepo.getRatings(campsite.id).map { it.userId })
        val saved = loadCampsite(campsite.id)
        assertEquals(1, saved.ratingCount)
        assertEquals(5.0, saved.averageRating, 0.0)
    }

    @Test
    fun removingACommentKeepsTheStars() = runBlocking {
        // an admin removes a comment but leaves the rating
        val campsite = newCampsite()
        rate(campsite, "test_user_1", 4.0, "Rude comment")

        campsiteRepo.removeComment(campsite.id, "test_user_1")

        val rating = campsiteRepo.getRatings(campsite.id).single()
        assertEquals("", rating.comment)
        assertEquals(4.0, rating.stars, 0.0)
        assertEquals(1, loadCampsite(campsite.id).ratingCount)
    }
}
