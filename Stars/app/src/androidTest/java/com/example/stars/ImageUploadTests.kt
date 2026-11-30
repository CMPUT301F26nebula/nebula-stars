package com.example.stars

/**
 * tests for images in firebase. Written by AI then reviewed.
 */


import com.google.firebase.Firebase
import com.google.firebase.firestore.firestore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.tasks.await
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.UUID

/*
function created from claude prompt: "make files for them in the android test spot and create tests."
claude opus 5.5 2026-11-30
https://claude.ai/code/cshk_01V7kgqrBGU1Kmunw7sHP8m4BmNPwQGWcbBsx2o5ZFaa6i
 */
/**
 * Tests for the ImageUpload data class and how ImageRepository looks up its download link.
 * Uses the real Firestore database without uploading a real file.
 */
class ImageUploadTests {
    private val db = Firebase.firestore
    private val imageRepo = ImageRepository(CoroutineScope(Dispatchers.IO))
    private val imageIds = mutableListOf<String>()

    @After
    fun cleanUp() = runBlocking {
        for (id in imageIds) db.collection("images").document(id).delete().await()
    }

    @Test
    fun imageUploadKeepsItsFields() {
        val image = ImageUpload("img1", "https://firebasestorage.googleapis.com/img1.jpg")
        assertEquals("img1", image.id)
        assertEquals("https://firebasestorage.googleapis.com/img1.jpg", image.downloadUrl)
    }

    @Test
    fun imageUploadIsAUniqueIdentifier() {
        val image: UniqueIdentifier = ImageUpload("img1", "url")
        assertEquals("img1", image.id)
    }

    @Test
    fun savedImageGivesBackItsDownloadLink() = runBlocking {
        val image = ImageUpload(
            "test_image_${UUID.randomUUID()}",
            "https://firebasestorage.googleapis.com/test.jpg"
        )
        imageIds.add(image.id)
        db.collection("images").document(image.id).set(image).await()

        assertEquals(image, imageRepo.getWithId(image.id))
        assertEquals(image.downloadUrl, imageRepo.getImageUri(image.id))
    }
}
