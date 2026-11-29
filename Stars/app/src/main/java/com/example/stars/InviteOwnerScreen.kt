package com.example.stars

import android.icu.text.SimpleDateFormat
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults.cardColors
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import androidx.navigation.NavController
import kotlinx.coroutines.runBlocking
import java.util.UUID

/**
 * A screen that opens from a lottery, allowing the owner to invite other owner's to own the lottery
 * Shows a list of all users
 */
@Composable
fun InviteOwnerScreen(
    navController: NavController,
    currentUser: UserProfile,
    lotteryId: String,
    lotteryRepository: LotteryRepository,
    userRepository: UserRepository,
    campsiteRepository: CampsiteRepository,
    notificationRepository: NotificationRepository,
    imageRepository: ImageRepository){

    var owners by remember { mutableStateOf<List<UserProfile>>(emptyList()) }
    var lottery by remember { mutableStateOf(Lottery()) }

    /*
    different code simplified by claude prompt: "how do I fix out of order updates"
    claude sonnet 5.5 2026-11-23
    https://claude.ai/share/c67ca8f5-33e2-4715-a58d-36c88dbbfe32
     */
    LaunchedEffect(Unit) {
        lotteryRepository.getWithId(lotteryId)
        userRepository.getAll().forEach {
            if (it.permission >= UserPermission.OWNER) {
                owners += it
            }
        }
    }

    // column to hold things and make background purple
    Column(modifier = Modifier.fillMaxSize()) {

        ScreenHeader(
            navController = navController,
            title = "Campsite Owners"
        )

        // column for each individual user card
        LazyColumn(horizontalAlignment = Alignment.CenterHorizontally) {

            items(owners) { owner ->
                if (owner != currentUser) {
                    Spacer(modifier = Modifier.height(12.dp))
                    InviteOwnerRow(navController, currentUser, owner, lottery, campsiteRepository, notificationRepository, imageRepository)
                }
            }
        }
    }
}


/**
 * this screen shows all the users that exist, their name, email, phone, and permission level,
 * and offers ban owner and delete user options
 */
@Composable
fun InviteOwnerRow(navController: NavController,
                   currentUser: UserProfile,
                   userProfile: UserProfile,
                   lottery: Lottery,
                   campsiteRepository: CampsiteRepository,
                   notificationRepository: NotificationRepository,
                   imageRepository: ImageRepository){
    var confirmInvite by remember { mutableStateOf(false) }
    var pfpUri: Uri? by remember { mutableStateOf(null) }
    var ownedCampsites by remember { mutableStateOf(emptyList<Campsite>()) }

    LaunchedEffect(userProfile) {
        pfpUri = Databases.imageRepository.getImageUri(userProfile.profilePic)?.toUri()
        ownedCampsites = campsiteRepository.getWithUserId(userProfile.id)
    }

    Card(
        modifier = Modifier
            .fillMaxWidth().padding(horizontal = 16.dp),
        colors = cardColors(StarsColors.Surface)
    ) {

        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween) {

            //Column(modifier = Modifier.height(200.dp)) {
            Column {

                // Name
                NameTag(
                    name = userProfile.name,
                    id = Uri.encode(userProfile.id),
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                )

                /*
                Spacer(Modifier.height(4.dp))

                Text(
                    text = "Owned Campsites:",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = StarsColors.OnSurface
                )

                if (ownedCampsites.isEmpty()) {
                    Text(
                        text = "No campsites found",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Normal,
                        color = StarsColors.OnSurface
                    )
                } else {
                    // List of campsites
                    LazyColumn (modifier = Modifier.clip(RoundedCornerShape(5.dp))
                        .padding(12.dp)
                    ) {
                        items(ownedCampsites) { campsite ->
                            Button(onClick = {
                                navController.navigate("campsite/${Uri.encode(campsite.id)}")
                            },
                                shape = RoundedCornerShape(
                                    topStart = 5.dp,
                                    topEnd = 5.dp,
                                    bottomStart = 5.dp,
                                    bottomEnd = 5.dp
                                ),
                                colors = ButtonDefaults.buttonColors(StarsColors.Accent1),
                                modifier = Modifier.fillMaxWidth()
                            ){
                                Text(campsite.title,
                                    modifier = Modifier.fillMaxWidth(),
                                    textAlign = TextAlign.Start,
                                    maxLines = 1, autoSize = TextAutoSize.StepBased(
                                        minFontSize = 1.sp,
                                        maxFontSize = 20.sp,
                                        stepSize = 1.sp
                                    ),
                                    color = StarsColors.OnAccent
                                )
                            }
                        }
                    }
                }
                */
            }
            UserProfilePicture(
                pfpUri,
                100.dp,
                userProfile.name
            )
        }

        // buttons to delete and ban
        Row(
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.fillMaxWidth().padding(16.dp)
        ) {

            AdminActionOnUser(
                confirmInvite,
                "Invite as Owner",
                onRequest = {
                    confirmInvite = true
                },
                onConfirm = {
                    notificationRepository.sendNotification(
                        Notification(
                            UUID.randomUUID().toString(),
                            userId = userProfile.id,
                            content = "${currentUser.name} invited you to a lottery",
                            navDestination = "notification lottery invite/${Uri.encode(lottery.id)}",
                            senderIds = listOf(currentUser.id)
                        )
                    )
                    confirmInvite = false
                },
                onCancel = { confirmInvite = false },
                Modifier.weight(1f)
            )
        }
    }
}