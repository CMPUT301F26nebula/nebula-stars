package com.example.stars

/**
 * the screen where the owner can see all the notifications they have sent
 */

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController


/**
 * here the [currentUser] can see all the notifications they have sent
 * it uses the admin version so they see a lot of detail.
 */
@Composable
fun OwnerViewNotificationsScreen(navController: NavController, notificationRepository: NotificationRepository, userRepository: UserRepository, currentUser: UserProfile) {
    // Start by getting the list of notifications
    val notifications = remember { mutableStateListOf<Notification>() }
    // false until loaded, so the screen shows a loading circle
    var loaded by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        notifications.addAll(notificationRepository.getGlobalNotifications().filter {
            currentUser.id in it.senderIds && "Requesting Admin Status" !in it.content
        }.sortedBy {it.timestamp }.distinctBy { it.timestamp/1000 })
        loaded = true
    }


    // column to hold things and make background purple
    Column(modifier = Modifier.fillMaxSize()) {
        // Header
        ScreenHeader(
            navController = navController,
            title = "MY NOTIFICATIONS"
        )

        if (!loaded) {
            LoadingCircle()
        }

        // column for each individual user card
        LazyColumn(horizontalAlignment = Alignment.CenterHorizontally) {

            items(notifications) { notification ->
                Spacer(modifier = Modifier.height(6.dp))
                AdminNotificationRow(navController, notification, userRepository)
                Spacer(modifier = Modifier.height(6.dp))
            }
        }
    }
}