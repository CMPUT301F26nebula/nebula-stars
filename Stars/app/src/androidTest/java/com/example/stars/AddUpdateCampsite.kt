/*
Contains basic tests of the campsite uploader/updater
 */
package com.example.stars

import android.util.Log
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.navigation.compose.ComposeNavigator
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.testing.TestNavHostController
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import java.util.UUID

class AddUpdateCampsite {
    @get:Rule
    val composeTestRule = createComposeRule()
    lateinit var navController: TestNavHostController


    /**
     * Adds a new campsite through the UI
     */
    @Test
    fun addCampsite() = runTest {
        val user = UserProfile("Unit Test", permission = UserPermission.OWNER)
        val campRepo = CampsiteRepository(this)
        val imageRepo = ImageRepository(this)

        composeTestRule.setContent {
            navController = TestNavHostController(LocalContext.current)
            navController.navigatorProvider.addNavigator(ComposeNavigator())

            NavHost(navController, startDestination = "home") {
                composable("home") { HomeScreen(navController, user) }
                composable("upload campsite") {
                    UpdateCampsiteScreen(
                        navController,
                        user,
                        campRepo,
                        imageRepo
                    )
                }
            }
        }

        // Wait for home screen to load
        Thread.sleep(2000)
        // Use this UUID to ensure we never accidentally clone an existing campsite
        val uuid = UUID.randomUUID().toString()
        // Go to the uploader screen
        composeTestRule.onNodeWithTag("ownerHome").performClick()
        composeTestRule.onNodeWithTag("uploadCampsiteButton").performClick()
        // The screen shows a loading circle until it knows whether the campsite exists,
        // so wait for the form before typing
        composeTestRule.waitUntil(timeoutMillis = 10000) {
            composeTestRule.onAllNodesWithTag("titleInput").fetchSemanticsNodes().isNotEmpty()
        }
        // Input form fields
        composeTestRule.onNodeWithTag("titleInput").performTextReplacement("Test Campsite $uuid")
        composeTestRule.onNodeWithTag("descriptionInput").performTextReplacement("Home of the Flying Spaghetti Monster")
        composeTestRule.onNodeWithTag("priceInput").performTextReplacement("6.70")
        // This shouldn't apply because of the format check, so the price should remain $6
        composeTestRule.onNodeWithTag("priceInput").performTextReplacement("q")
        composeTestRule.onNodeWithTag("capacityInput").performTextReplacement("4")
        // You can't have .14 of a person, so the capacity should remain 4
        composeTestRule.onNodeWithTag("capacityInput").performTextReplacement("3.14")
        composeTestRule.onNodeWithTag("rulesInput").performTextReplacement("1. Have Fun")



        /*
            function created from claude prompt: "how to I write the input of availability dates"
            claude opus 5.5 2026-11-30
            https://claude.ai/code/cshk_01V7kgqrBGU1Kmunw7sHP8m4BmNPwQGWcbBsx2o5ZFaa6i
         */
        // Open the availability dialog
        composeTestRule.onNodeWithText("Add new availability date").performClick()
        // Switch the picker from the calendar to typing dates
        composeTestRule.onNodeWithContentDescription("Switch to text input mode").performClick()
        // The fields take digits only; the slashes are added automatically.
        // Dates must be in the future, or the picker rejects them.
        val fmt = java.time.format.DateTimeFormatter.ofPattern("MMddyyyy")
        val start = java.time.LocalDate.now().plusDays(10000)
        val end = start.plusDays(3)
        composeTestRule.onNodeWithText("Start date").performTextInput(start.format(fmt))
        composeTestRule.onNodeWithText("End date").performTextInput(end.format(fmt))
        // Confirm the range
        composeTestRule.onNodeWithText("Add").performClick()
        composeTestRule.onNodeWithTag("latitudeInput").performTextReplacement("0")
        composeTestRule.onNodeWithTag("longitudeInput").performTextReplacement("0")
        // Confirm the location the map picker is set to (the default unless the map was moved)
        composeTestRule.onNodeWithText("Confirm Location")
            .performScrollTo()
            .performClick()




        // Upload it
        composeTestRule.onNodeWithTag("submitCampsite").performScrollTo().performClick()
        Log.d("Campsite Update Test", "Clicked")

        // Wait for upload
        Thread.sleep(5000)
        // Search the DB for any possible campsites matching this description
        // If the upload succeeded, there should be exactly one such campsite
        composeTestRule.waitUntil(timeoutMillis = 10000) {
            runBlocking {
                campRepo.getWhereFieldEquals("title", "Test Campsite $uuid").isNotEmpty()
            }
        }

        val possibleCampsites = campRepo.getWhereFieldEquals("title", "Test Campsite $uuid")
        assertEquals(1, possibleCampsites.size)

        // Check values and clean up
        for (campsite in possibleCampsites) {
            assertEquals("Home of the Flying Spaghetti Monster", campsite.description)
            assertEquals(6.70, campsite.price, 0.0)
            assertEquals(4, campsite.capacity)
            assertEquals("1. Have Fun", campsite.rules)

            /*
            function created from claude prompt: "write the missing assertions"
            claude opus 5.5 2026-11-30
            https://claude.ai/code/cshk_01V7kgqrBGU1Kmunw7sHP8m4BmNPwQGWcbBsx2o5ZFaa6i
             */
            // The date picker returns each date as midnight UTC
            assertEquals(1, campsite.availabilitySchedule.size)
            assertEquals(
                start.atStartOfDay(java.time.ZoneOffset.UTC).toInstant().toEpochMilli(),
                campsite.availabilitySchedule[0].start
            )
            assertEquals(
                end.atStartOfDay(java.time.ZoneOffset.UTC).toInstant().toEpochMilli(),
                campsite.availabilitySchedule[0].end
            )
            // Confirm Location replaces the typed 0, 0 with the map's default location
            assertEquals(0.0, campsite.location.latitude, 0.000001)
            assertEquals(0.0, campsite.location.longitude, 0.000001)

            campRepo.removeWithId(campsite.id)
        }
    }

    @Test
    fun editCampsite() = runTest {
        val user = UserProfile("Unit Test", permission = UserPermission.OWNER)
        val campRepo = CampsiteRepository(this)
        val imageRepo = ImageRepository(this)
        val campsite = Campsite(id = "edit test", price = 10.50, title = "edit test", capacity = 10, description = "this is a test",
            rules = "delete if still here", ownerId = "Unit Test", imageIds = emptyList(), availabilitySchedule = listOf(
                EpochRange(
                    java.time.LocalDate.now().plusDays(20000).atStartOfDay(java.time.ZoneOffset.UTC).toInstant().toEpochMilli(),
                    java.time.LocalDate.now().plusDays(20003).atStartOfDay(java.time.ZoneOffset.UTC).toInstant().toEpochMilli()
                )
            ),
            location = LocationCoordinates(0.0, 0.0), ratingTotal = 5.0, ratingCount = 10)

        campRepo.addOrUpdate(campsite)

        val uploaded = campRepo.getWithId(campsite.id)

        composeTestRule.setContent {
            navController = TestNavHostController(LocalContext.current)
            navController.navigatorProvider.addNavigator(ComposeNavigator())

            NavHost(navController, startDestination = "edit campsite") {
                composable("edit campsite") {
                    UpdateCampsiteScreen(
                        navController,
                        user,
                        campRepo,
                        imageRepo,
                        uploaded!!.id
                    )
                }
            }
        }

        // Wait for home screen to load
        Thread.sleep(2000)
        // Use this UUID to ensure we never accidentally clone an existing campsite
        val uuid = UUID.randomUUID().toString()

        // The screen shows a loading circle until it knows whether the campsite exists,
        // so wait for the form before typing
        composeTestRule.waitUntil(timeoutMillis = 10000) {
            composeTestRule.onAllNodesWithTag("titleInput").fetchSemanticsNodes().isNotEmpty()
        }
        // Input form fields
        composeTestRule.onNodeWithTag("titleInput").performTextReplacement("Test Campsite $uuid")
        composeTestRule.onNodeWithTag("descriptionInput").performTextReplacement("Home of the Flying Spaghetti Monster")
        composeTestRule.onNodeWithTag("priceInput").performTextReplacement("6.70")
        // change to 4
        composeTestRule.onNodeWithTag("capacityInput").performTextReplacement("4")
        // You can't have .14 of a person, so the capacity should remain 4
        composeTestRule.onNodeWithTag("capacityInput").performTextReplacement("3.14")

        /*
            function created from claude prompt: "how to I write the input of availability dates"
            claude opus 5.5 2026-11-30
            https://claude.ai/code/cshk_01V7kgqrBGU1Kmunw7sHP8m4BmNPwQGWcbBsx2o5ZFaa6i
         */
        // Open the availability dialog
        composeTestRule.onNodeWithText("Add new availability date").performClick()
        // Switch the picker from the calendar to typing dates
        composeTestRule.onNodeWithContentDescription("Switch to text input mode").performClick()
        // The fields take digits only; the slashes are added automatically.
        // Dates must be in the future, or the picker rejects them.
        val fmt = java.time.format.DateTimeFormatter.ofPattern("MMddyyyy")
        val start = java.time.LocalDate.now().plusDays(10000)
        val end = start.plusDays(3)
        composeTestRule.onNodeWithText("Start date").performTextInput(start.format(fmt))
        composeTestRule.onNodeWithText("End date").performTextInput(end.format(fmt))
        // Confirm the range
        composeTestRule.onNodeWithText("Add").performClick()
        composeTestRule.onNodeWithTag("latitudeInput").performTextReplacement("1")
        composeTestRule.onNodeWithTag("longitudeInput").performTextReplacement("1")
        // Confirm the location the map picker is set to (the default unless the map was moved)
        composeTestRule.onNodeWithText("Confirm Location")
            .performScrollTo()
            .performClick()




        // Upload it
        composeTestRule.onNodeWithTag("submitCampsite").performScrollTo().performClick()
        Log.d("Campsite Update Test", "Clicked")

        // Wait for upload
        Thread.sleep(5000)

        // Search the DB for any possible campsites matching this description
        // If the upload succeeded, there should be exactly one such campsite
        composeTestRule.waitUntil(timeoutMillis = 10000) {
            runBlocking {
                campRepo.getWhereFieldEquals("title", "Test Campsite $uuid").isNotEmpty()
            }
        }

        val possibleCampsites = campRepo.getWhereFieldEquals("title", "Test Campsite $uuid")
        assertEquals(1, possibleCampsites.size)

        // Check values and clean up
        for (campsite in possibleCampsites) {
            assertEquals("Home of the Flying Spaghetti Monster", campsite.description)
            assertEquals(6.70, campsite.price, 0.0)
            assertEquals(4, campsite.capacity)
            assertEquals("delete if still here", campsite.rules)

            /*
            function created from claude prompt: "write the missing assertions"
            claude opus 5.5 2026-11-30
            https://claude.ai/code/cshk_01V7kgqrBGU1Kmunw7sHP8m4BmNPwQGWcbBsx2o5ZFaa6i
             */
            // The date picker returns each date as midnight UTC
            assertEquals(2, campsite.availabilitySchedule.size)

            // ensure the first date range is here
            assertEquals(
                java.time.LocalDate.now().plusDays(10000).atStartOfDay(java.time.ZoneOffset.UTC).toInstant().toEpochMilli(),
                campsite.availabilitySchedule[0].start
            )
            assertEquals(
                java.time.LocalDate.now().plusDays(10003).atStartOfDay(java.time.ZoneOffset.UTC).toInstant().toEpochMilli(),
                campsite.availabilitySchedule[0].end
            )

            // ensure the second one is here
            assertEquals(
                java.time.LocalDate.now().plusDays(20000).atStartOfDay(java.time.ZoneOffset.UTC).toInstant().toEpochMilli(),
                campsite.availabilitySchedule[1].start
            )
            assertEquals(
                java.time.LocalDate.now().plusDays(20003).atStartOfDay(java.time.ZoneOffset.UTC).toInstant().toEpochMilli(),
                campsite.availabilitySchedule[1].end
            )

            // Confirm Location replaces 0, 0 with 1, 1
            assertEquals(1.0, campsite.location.latitude, 0.05)
            assertEquals(1.0, campsite.location.longitude, 0.005)

            campRepo.removeWithId(campsite.id)
        }
    }
}