package com.example.stars

import android.util.Log
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSizeDefaults
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import androidx.navigation.compose.rememberNavController

@Composable
fun NotificationsScreen(navController: NavController, currentUser: UserProfile, notificationRepository: NotificationRepository, userRepository: UserRepository) {
    // Start by getting the list of notifications
    var notifications = remember { mutableStateListOf<Notification>() }
    // false until loaded, so the screen shows a loading circle instead of "No notifications found"
    var loaded by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }
    var toDelete by remember { mutableStateOf<Notification?>(null) }

    LaunchedEffect(loaded) {
        if (!loaded) {
            notifications.clear()
            notifications.addAll(
                notificationRepository.getWithUserId(currentUser.id).filter { !it.deleted })
            if (currentUser.permission == UserPermission.ADMIN) {
                notifications.addAll(notificationRepository.getWithUserId("ADMINS"))
            }
            notifications.sortBy { it.read }
            loaded = true
        }
    }

    if (toDelete != null) {
        ConfirmOrDenyModal(
            {
                notificationRepository.addOrUpdate(toDelete!!.copy(deleted = true))
                loaded = false
                toDelete = null
            },
            { toDelete = null },
            { Text(text = "Delete the Following?") }
        ) { Text(text = toDelete!!.content) }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .navigationBarsPadding(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Top
    ) {
        // Header
        ScreenHeader(
            navController = navController,
            title = "NOTIFICATIONS"
        ) {
            Checkbox(
                deleting,
                { deleting = !deleting },
                colors = CheckboxDefaults.colors(
                    checkedColor = StarsColors.Confirm,
                    uncheckedColor = StarsColors.Confirm,
                    checkmarkColor = StarsColors.OnAccent
                )
            )
        }

        // Content
        Column(
            modifier = Modifier
                .padding(top = 12.dp)
                .weight(1.0f),
            verticalArrangement = Arrangement.Top,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (!loaded) {
                LoadingCircle()
            } else if (notifications.isEmpty()) {
                Text(
                    "No notifications found",
                    modifier = Modifier.fillMaxWidth(),
                    color = StarsColors.OnBackground,
                    fontWeight = FontWeight.Bold,
                    fontSize = 30.sp,
                    textAlign = TextAlign.Center
                )
            } else {
                // List of notifications
                LazyColumn {
                    items(notifications) { notification ->
                        // Each row can send the user to another screen on click
                        // Clicking also marks as read
                        NotificationRow(navController, notificationRepository, notification, userRepository, deleting) {
                            toDelete = it
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                    }
                }
            }
        }
    }
}

@Composable
fun NotificationRow(
    navController: NavController,
    notificationRepository: NotificationRepository,
    notification: Notification,
    userRepository: UserRepository,
    deleting: Boolean,
    onDelete: (Notification) -> Unit
) {
    var collapsed by remember { mutableStateOf(notification.read) }
    var senders by remember { mutableStateOf(emptyList<String>()) }
    LaunchedEffect(notification.senderIds) {
        for (senderId in notification.senderIds) {
            senders += userRepository.getWithId(senderId)?.name ?: ""
        }
        Log.d("Notif Sender", "Launch:")
        Log.d("Notif Sender", senders.size.toString())
        for (sender in senders) {
            Log.d("Notif Sender", sender)
        }
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(12.dp)
            .clip(RoundedCornerShape(20.0f))
            .clickable {
                notificationRepository.markAsRead(notification)
                if (notification.navDestination.isNotBlank()) {
                    navController.navigate(notification.navDestination)
                }
            }
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            if (!deleting) {
                //Collapse notif button
                Button(
                    onClick = { collapsed = !collapsed },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = StarsColors.Transparent,
                        contentColor = StarsColors.OnSurface
                    ),
                    shape = RoundedCornerShape(0.dp)
                ) {
                    if (collapsed) {
                        Icon(
                            imageVector = Icons.Default.KeyboardArrowRight,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.KeyboardArrowDown,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            } else {
                Button(
                    onClick = { onDelete(notification) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = StarsColors.Transparent,
                        contentColor = StarsColors.OnSurface
                    ),
                    shape = RoundedCornerShape(0.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = "Delete ${notification.content}",
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            // show full details
            if (!collapsed) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(start = 50.dp),
                    verticalArrangement = Arrangement.Top,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = notification.content,
                        color = StarsColors.OnSurface,
                        fontWeight = FontWeight.Bold,
                        fontSize = 30.sp,
                        lineHeight = 30.sp
                    )


                    if (notification.senderIds.isNotEmpty()) {

                        Spacer(modifier = Modifier.height(10.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = "From: ",
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Medium
                            )

                            LazyRow(
                                horizontalArrangement = Arrangement.Center
                            ) {
                                itemsIndexed(senders) { index, sender ->
                                    NameTag(
                                        name = sender,
                                        id = notification.senderIds[index],
                                        style = MaterialTheme.typography.bodyLarge.copy(
                                            fontWeight = FontWeight.Medium
                                        )
                                    )

                                    Text(
                                        text = if (index != senders.size - 1) {
                                            ", "
                                        } else {
                                            ""
                                        },
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // show short text and senders
            else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 50.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {


                    Text(
                        text = notification.content,
                        color = StarsColors.OnSurface,
                        fontWeight = FontWeight.Bold,
                        fontSize = 20.sp,
                        lineHeight = 20.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )

                    if (notification.senderIds.isNotEmpty()) {
                        Text(
                            text = "From: " + senders.filter { it.isNotBlank() }.joinToString(", "),
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@Preview
@Composable
fun NotificationScreenPreview() {
    NotificationsScreen(rememberNavController(), UserProfile(id="4", name="John Doe"),
        NotificationRepository(rememberCoroutineScope()), UserRepository(rememberCoroutineScope())
    )
}