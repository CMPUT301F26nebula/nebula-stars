package com.example.stars

import android.util.Log
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController

@Composable
fun NotificationLotteryInvite(
    navController: NavController,
    currentUser: UserProfile,
    lotteryId: String,
    lotteryRepository: LotteryRepository,
    campsiteRepository: CampsiteRepository
) {
    var lottery by remember { mutableStateOf(Lottery()) }
    var confirmAccept by remember { mutableStateOf(false) }
    var confirmDecline by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        lottery = lotteryRepository.getWithId(lotteryId) ?: Lottery()
    }

    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
        ScreenHeader(Modifier, navController, "Accept Invitation")

        if (!lottery.ownerIDs.contains(currentUser.id)) {
            WaitlistDetails(
                Modifier.weight(1.0f).fillMaxSize(),
                navController,
                lotteryId,
                currentUser,
                campsiteRepository,
                lotteryRepository
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(StarsColors.Background)
                    .padding(10.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (!confirmDecline) {
                    AdminActionOnUser(
                        confirm = confirmAccept,
                        action = "Accept",
                        onRequest = {
                            confirmAccept = true
                            confirmDecline = false
                        },
                        onConfirm = {
                            // Adds as owner
                            lotteryRepository.addOrUpdate(
                                Lottery(
                                    id = lotteryId,
                                    ownerIDs = lottery.ownerIDs + currentUser.id,
                                    campsiteIDs = lottery.campsiteIDs,
                                    timePeriod = lottery.timePeriod,
                                    deadline = lottery.deadline,
                                    numWinners = lottery.numWinners,
                                    entrantIDs = lottery.entrantIDs,
                                    waitlistCapacity = lottery.waitlistCapacity,
                                    pendingWinnerIDs = lottery.pendingWinnerIDs,
                                    confirmedIDs = lottery.confirmedIDs
                                )
                            )
                            confirmAccept = false
                            navController.popBackStack()
                        },
                        onCancel = { confirmAccept = false },
                        modifier = Modifier
                    )
                }

                if (!confirmAccept && !confirmDecline) {
                    Spacer(modifier = Modifier.size(10.dp))
                }

                if (!confirmAccept) {
                    AdminActionOnUser(
                        confirm = confirmDecline,
                        action = "Decline",
                        onRequest = {
                            confirmDecline = true
                            confirmAccept = false
                        },
                        onConfirm = {
                            // TODO: prevent owner from changing their mind?
                            confirmDecline = false
                            navController.popBackStack()
                        },
                        onCancel = { confirmDecline = false },
                        modifier = Modifier
                    )
                }
            }
        } else {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    "Lottery Already Owned",
                    fontWeight = FontWeight.Bold,
                    fontSize = 50.sp,
                    color = StarsColors.OnBackground,
                    textAlign = TextAlign.Center,
                    lineHeight = 50.sp
                )
            }
        }
    }
}