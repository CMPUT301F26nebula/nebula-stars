package com.example.stars

/**
 * tests for Databases. written by AI then reviewed.
 */

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertSame
import org.junit.Test

/*
function created from claude prompt: "make files for them in the android test spot and create tests."
claude opus 5.5 2026-11-30
https://claude.ai/code/cshk_01V7kgqrBGU1Kmunw7sHP8m4BmNPwQGWcbBsx2o5ZFaa6i
 */
/**
 * Tests for the Databases object, which holds the shared repositories StarsApp creates
 */
class DatabasesTests {

    @Test
    fun databasesHoldsTheRepositoriesTheAppSets() {
        // the same setup StarsApp does on launch
        val scope = CoroutineScope(Dispatchers.IO)
        val campsites = CampsiteRepository(scope)
        val users = UserRepository(scope)
        val images = ImageRepository(scope)
        val reservations = ReservationRepository(scope)
        val notifications = NotificationRepository(scope)
        val chats = ChatRepository(scope)
        val lotteries = LotteryRepository(scope)

        Databases.campsiteRepository = campsites
        Databases.userRepository = users
        Databases.imageRepository = images
        Databases.reservationRepository = reservations
        Databases.notificationRepository = notifications
        Databases.chatRepository = chats
        Databases.lotteryRepository = lotteries

        // screens that read Databases get exactly those repositories back
        assertSame(campsites, Databases.campsiteRepository)
        assertSame(users, Databases.userRepository)
        assertSame(images, Databases.imageRepository)
        assertSame(reservations, Databases.reservationRepository)
        assertSame(notifications, Databases.notificationRepository)
        assertSame(chats, Databases.chatRepository)
        assertSame(lotteries, Databases.lotteryRepository)
    }
}
