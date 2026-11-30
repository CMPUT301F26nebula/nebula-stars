package com.example.stars

/**
 * location tests. written by AI then reviewed.
 */

import com.google.firebase.Firebase
import com.google.firebase.firestore.firestore
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.tasks.await
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test
import java.util.UUID

/*
function created from claude prompt: "make files for them in the android test spot and create tests."
claude opus 5.5 2026-11-30
https://claude.ai/code/cshk_01V7kgqrBGU1Kmunw7sHP8m4BmNPwQGWcbBsx2o5ZFaa6i
 */
/**
 * Tests for the LocationCoordinates data class
 */
class LocationCoordinatesTests {

    @Test
    fun coordinatesKeepTheirValues() {
        val banff = LocationCoordinates(51.1784, -115.5708)
        assertEquals(51.1784, banff.latitude, 0.0)
        assertEquals(-115.5708, banff.longitude, 0.0)
    }

    @Test
    fun samePlaceIsEqual() {
        assertEquals(LocationCoordinates(53.5461, -113.4938), LocationCoordinates(53.5461, -113.4938))
        assertNotEquals(LocationCoordinates(53.5461, -113.4938), LocationCoordinates(51.0447, -114.0719))
    }

    @Test
    fun locationSurvivesSavingACampsite() = runBlocking {
        // the exact numbers from the map picker come back unchanged
        val db = Firebase.firestore
        val location = LocationCoordinates(53.546124, -113.493823)
        val campsite = Campsite(
            id = "test_campsite_${UUID.randomUUID()}",
            title = "Location Test Campsite",
            ownerId = "test_owner",
            capacity = 4,
            location = location
        )
        val doc = db.collection("campsites").document(campsite.id)
        try {
            doc.set(campsite).await()
            assertEquals(location, doc.get().await().toObject(Campsite::class.java)?.location)
        } finally {
            doc.delete().await()
        }
    }
}
