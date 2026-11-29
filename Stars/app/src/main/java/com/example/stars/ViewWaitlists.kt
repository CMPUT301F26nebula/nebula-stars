package com.example.stars

/**
 * the code for waitlist related stuff. user view/enter and owner view owned.
 */


import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardColors
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.paint
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import kotlin.time.Clock
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

@Composable
fun WaitlistListScreen(navController: NavController,
                       lotteryRepository: LotteryRepository,
                       campsiteRepository: CampsiteRepository,
                       userRepository: UserRepository,
                       currentUser: UserProfile){

    var lotteries by remember { mutableStateOf<List<Lottery>>(emptyList()) }
    var filter by remember { mutableStateOf("") }
    var expanded by remember { mutableStateOf(false) }
    var selectedLottries by remember { mutableStateOf<List<Lottery>>(emptyList()) }


    LaunchedEffect(Unit){

        lotteryRepository.addListener { updated ->
            lotteries = updated.filterNotNull()
        }
    }

    // set the filter when the user hits a button
    when(filter){
        "" -> {selectedLottries = lotteries}

        "entered" -> {
            val tempSelectedList = ArrayList<Lottery>()

            for (lottery in lotteries){
                if (lottery.entrantIDs.indexOf(currentUser.id) != -1){
                    tempSelectedList.add(lottery)
                }
            }

            selectedLottries = tempSelectedList
        }

        "not entered" -> {
            val tempSelectedList = ArrayList<Lottery>()

            for (lottery in lotteries){
                if (lottery.entrantIDs.indexOf(currentUser.id) == -1){
                    tempSelectedList.add(lottery)
                }
            }

            selectedLottries = tempSelectedList
        }

    }

    Column(modifier = Modifier.fillMaxSize()) {

        ScreenHeader(
            navController = navController, title = "LOTTERIES",
            contentAfter = {
                IconButton(onClick = { expanded = !expanded }) {

                    Column() {

                        Text(
                            text = "☰",
                            fontSize = 28.sp,
                            fontWeight = FontWeight.Bold,
                            color = StarsColors.OnSurface
                        )
                        Box(modifier = Modifier.fillMaxWidth()) {

                            DropdownMenu(
                                expanded = expanded,
                                onDismissRequest = { expanded = false },

                                ) {

                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = "All",
                                            style = MaterialTheme.typography.bodyMedium,
                                            textAlign = TextAlign.Center,
                                            maxLines = 1,
                                            autoSize = TextAutoSize.StepBased(
                                                minFontSize = 1.sp,
                                                maxFontSize = 14.sp,
                                                stepSize = 1.sp
                                            ),
                                        )
                                    },

                                    onClick = {
                                        filter = ""
                                        expanded = false
                                    }
                                )

                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = "Entered",
                                            style = MaterialTheme.typography.bodyMedium,
                                            textAlign = TextAlign.Center,
                                            maxLines = 1,
                                            autoSize = TextAutoSize.StepBased(
                                                minFontSize = 1.sp,
                                                maxFontSize = 14.sp,
                                                stepSize = 1.sp
                                            ),
                                        )
                                    },

                                    onClick = {
                                        filter = "entered"
                                        expanded = false
                                    }
                                )

                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = "Not Entered",
                                            style = MaterialTheme.typography.bodyMedium,
                                            textAlign = TextAlign.Center,
                                            maxLines = 1,
                                            autoSize = TextAutoSize.StepBased(
                                                minFontSize = 1.sp,
                                                maxFontSize = 14.sp,
                                                stepSize = 1.sp
                                            ),
                                        )
                                    },

                                    onClick = {
                                        filter = "not entered"
                                        expanded = false
                                    }
                                )

                            }

                        }
                    }
                }
            }
        )

        WaitlistList(navController, lotteries, currentUser, campsiteRepository, userRepository, lotteryRepository)
    }

}



@Composable
fun WaitlistList(navController: NavController,
                 lotteries: List<Lottery>,
                 currentUser: UserProfile,
                 campsiteRepository: CampsiteRepository,
                 userRepository: UserRepository,
                 lotteryRepository: LotteryRepository){

    val sortedLotteries = lotteries.sortedBy { lottery -> lottery.deadline }

    LazyColumn(modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.Top,
        horizontalAlignment = Alignment.CenterHorizontally) {

        itemsIndexed(sortedLotteries){index, lottery ->

            // if the campsite dates have already past hide the lottery
            if (lottery.timePeriod.end >= System.currentTimeMillis()) {

                Spacer(modifier = Modifier.padding(8.dp))
                WaitlistRow(
                    navController,
                    lottery,
                    currentUser,
                    campsiteRepository,
                    userRepository,
                    lotteryRepository
                )
                Spacer(modifier = Modifier.padding(8.dp))
            }

        }

    }


}

@Composable
fun WaitlistRow(navController: NavController,
                lottery: Lottery,
                currentUser: UserProfile,
                campsiteRepository: CampsiteRepository,
                userRepository: UserRepository,
                lotteryRepository: LotteryRepository){

    var campsiteNames by remember { mutableStateOf<List<String>>(emptyList()) }

    val timeTill = formatDeadline(lottery.deadline)

    val simpleDateFormat = SimpleDateFormat("MMM dd, yyyy", LocalLocale.current.platformLocale)

    LaunchedEffect(Unit) {
        val tempCampsiteNames = ArrayList<String>()
        for (campsiteID in lottery.campsiteIDs) {
            val campsite = campsiteRepository.getWithId(campsiteID)

            if (campsite != null){
            tempCampsiteNames.add(campsite.title)
            }
        }
        campsiteNames = tempCampsiteNames
    }


    Card(modifier = Modifier.heightIn(max = 200.dp).widthIn(max = 320.dp),
        colors = CardDefaults.cardColors(containerColor = StarsColors.Surface),
        onClick = {navController.navigate("waitlist details/${lottery.id}")}){
        Column(modifier = Modifier,
            verticalArrangement = Arrangement.SpaceBetween) {

            Box(modifier = Modifier.fillMaxWidth().background(StarsColors.Accent3),
                ) {
                Text(
                    timeTill,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1, autoSize = TextAutoSize.StepBased(
                        minFontSize = 1.sp,
                        maxFontSize = 25.sp,
                        stepSize = 1.sp
                    ),
                    modifier = Modifier.padding(4.dp),
                    textAlign = TextAlign.Start,
                    color = StarsColors.OnAccent
                )
            }


            Text(
                text = "Campsites: " + campsiteNames.joinToString(", "),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth().padding(4.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = StarsColors.OnSurface,
                textAlign = TextAlign.Start,
            )

            Text(
                "Bookable Dates: ${
                    simpleDateFormat.format(Date(lottery.timePeriod.start))
                } - ${
                    simpleDateFormat.format(Date(lottery.timePeriod.end))
                }",
                modifier = Modifier.padding(4.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = StarsColors.OnSurface,
                textAlign = TextAlign.Start,

            )

            Text("Remaining Capacity: " + (lottery.waitlistCapacity - lottery.entrantIDs.size),
                modifier = Modifier.padding(4.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = StarsColors.OnSurface,
                textAlign = TextAlign.Start
            )


            if (timeTill != "Closed") {

                if (currentUser.id !in lottery.entrantIDs) {
                    Button(
                        onClick = {
                            //TODO: Update with better system if created
                            val newEntrantsList = ArrayList<String>()
                            newEntrantsList.addAll(lottery.entrantIDs)
                            newEntrantsList.add(currentUser.id)
                            lotteryRepository.addOrUpdate(lottery.copy(entrantIDs = newEntrantsList))
                        },
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        colors = ButtonDefaults.buttonColors(StarsColors.Accent1),
                        shape = RoundedCornerShape(5.dp)
                    ) {
                        Text("Join")
                    }
                } else if (currentUser.id in lottery.entrantIDs) {
                    Button(
                        onClick = {
                            //TODO: Update with better system if created
                            val newEntrantsList = ArrayList<String>()
                            newEntrantsList.addAll(lottery.entrantIDs)
                            newEntrantsList.remove(currentUser.id)
                            lotteryRepository.addOrUpdate(lottery.copy(entrantIDs = newEntrantsList))
                        },
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        colors = ButtonDefaults.buttonColors(StarsColors.Accent2),
                        shape = RoundedCornerShape(5.dp)
                    ) {
                        Text(
                            "Leave",
                            style = MaterialTheme.typography.bodyMedium,
                            color = StarsColors.OnAccent,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

        }
    }

}

@Composable
fun WaitlistDetails(navController: NavController,
                    lotteryID: String,
                    currentUser: UserProfile,
                    campsiteRepository: CampsiteRepository,
                    userRepository: UserRepository,
                    lotteryRepository: LotteryRepository){

    var lottery by remember { mutableStateOf<Lottery?>(null) }

    var campsites by remember { mutableStateOf<List<Campsite>>(emptyList()) }

    val simpleDateFormat = SimpleDateFormat("MMM dd, yyyy", LocalLocale.current.platformLocale)

    var timeTill by remember { mutableStateOf<String>("") }

    var campsitesReady by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {

        lotteryRepository.addListener { updated ->
            val lotteries = updated.filterNotNull()

            lottery = lotteries.find{it.id == lotteryID}
        }

        lottery = lotteryRepository.getWithId(lotteryID)

        val tempCampsites = ArrayList<Campsite>()
        for (campsiteID in lottery!!.campsiteIDs) {
            val campsite = campsiteRepository.getWithId(campsiteID)

            if (campsite != null){
                tempCampsites.add(campsite)
            }
        }
        campsites = tempCampsites
        campsitesReady = true


        timeTill = formatDeadline(lottery!!.deadline)


    }

    ScreenHeader(navController = navController,title = "LOTTERY")


    if (lottery != null && campsitesReady) {


        Column(modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally) {



            Card(
                modifier = Modifier.padding(16.dp),
                colors = CardDefaults.cardColors(containerColor = StarsColors.Surface),
            ) {
                Column(
                    modifier = Modifier,
                    verticalArrangement = Arrangement.SpaceBetween
                ) {

                    Box(
                        modifier = Modifier.fillMaxWidth().background(StarsColors.Accent3),
                    ) {
                        Text(
                            timeTill,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1, autoSize = TextAutoSize.StepBased(
                                minFontSize = 1.sp,
                                maxFontSize = 25.sp,
                                stepSize = 1.sp
                            ),
                            modifier = Modifier.padding(4.dp),
                            textAlign = TextAlign.Start,
                            color = StarsColors.OnAccent
                        )
                    }


                    Text("Campsites:",
                        modifier = Modifier.padding(4.dp),
                        style = MaterialTheme.typography.bodyLarge,
                        color = StarsColors.OnSurface,
                        textAlign = TextAlign.Start
                    )

                    // List of campsites
                    LazyColumn(
                        modifier = Modifier.clip(RoundedCornerShape(5.dp))
                            .padding(horizontal = 12.dp).heightIn(max = 120.dp)
                    ) {
                        itemsIndexed(campsites) { index, campsite ->
                            Button(
                                onClick = {
                                    navController.navigate(
                                        "campsite/${
                                            Uri.encode(
                                                campsite.id
                                            )
                                        }"
                                    )
                                },
                                shape = RoundedCornerShape(
                                    topStart = 5.dp,
                                    topEnd = 5.dp,
                                    bottomStart = 5.dp,
                                    bottomEnd = 5.dp
                                ),
                                colors = ButtonDefaults.buttonColors(StarsColors.Accent1),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    campsite.title,
                                    modifier = Modifier.fillMaxWidth(),
                                    textAlign = TextAlign.Start,
                                    maxLines = 1,
                                    color = StarsColors.OnAccent,
                                    style = MaterialTheme.typography.bodyLarge,
                                )
                            }

                        }
                    }

                    Text(
                        "Bookable Dates: ${
                            simpleDateFormat.format(Date(lottery!!.timePeriod.start))
                        } - ${
                            simpleDateFormat.format(Date(lottery!!.timePeriod.end))
                        }",
                        modifier = Modifier.padding(4.dp),
                        style = MaterialTheme.typography.bodyLarge,
                        color = StarsColors.OnSurface,
                        textAlign = TextAlign.Start

                    )


                    Text("Number of Winners: "+ lottery!!.numWinners,
                        modifier = Modifier.padding(4.dp),
                        style = MaterialTheme.typography.bodyLarge,
                        color = StarsColors.OnSurface,
                        textAlign = TextAlign.Start
                        )

                    Text(
                        "Remaining Capacity: " + (lottery!!.waitlistCapacity - lottery!!.entrantIDs.size),
                        modifier = Modifier.padding(4.dp),
                        style = MaterialTheme.typography.bodyLarge,
                        color = StarsColors.OnSurface,
                        textAlign = TextAlign.Start
                    )


                    if (timeTill != "Closed" && currentUser.id !in lottery!!.ownerIDs) {

                        if (currentUser.id !in lottery!!.entrantIDs) {
                            Button(
                                onClick = {
                                    //TODO: Update with better system if created
                                    val newEntrantsList = ArrayList<String>()
                                    newEntrantsList.addAll(lottery!!.entrantIDs)
                                    newEntrantsList.add(currentUser.id)
                                    lotteryRepository.addOrUpdate(lottery!!.copy(entrantIDs = newEntrantsList))
                                },
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                colors = ButtonDefaults.buttonColors(StarsColors.Accent1),
                                shape = RoundedCornerShape(5.dp)
                            ) {
                                Text("Join",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = StarsColors.OnAccent,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.fillMaxWidth())
                            }
                        } else if (currentUser.id in lottery!!.entrantIDs) {
                            Button(
                                onClick = {
                                    //TODO: Update with better system if created
                                    val newEntrantsList = ArrayList<String>()
                                    newEntrantsList.addAll(lottery!!.entrantIDs)
                                    newEntrantsList.remove(currentUser.id)
                                    lotteryRepository.addOrUpdate(lottery!!.copy(entrantIDs = newEntrantsList))
                                },
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                colors = ButtonDefaults.buttonColors(StarsColors.Accent2),
                                shape = RoundedCornerShape(5.dp)
                            ) {
                                Text(
                                    "Leave",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = StarsColors.OnAccent,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }

                    if (currentUser.id in lottery!!.ownerIDs) {

                        Row(modifier = Modifier.fillMaxWidth().padding(12.dp)) {

                            if (timeTill != "Closed") {

                                Button(
                                    onClick = {
                                        navController.navigate("edit lottery ${lottery!!.id}")
                                    },
                                    modifier = Modifier.fillMaxWidth().weight(0.45f),
                                    colors = ButtonDefaults.buttonColors(StarsColors.Accent1),
                                    shape = RoundedCornerShape(5.dp)
                                ) {
                                    Text(
                                        "Edit Lottery",
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = StarsColors.OnAccent,
                                        textAlign = TextAlign.Center,
                                        maxLines = 1,
                                        autoSize = TextAutoSize.StepBased(
                                            minFontSize = 1.sp,
                                            maxFontSize = 24.sp,
                                            stepSize = 1.sp
                                        ),
                                        modifier = Modifier.fillMaxWidth()

                                    )
                                }

                                Spacer(modifier = Modifier.weight(0.1f))
                            }



                            Button(
                                onClick = { navController.navigate("entrants/${lottery!!.id}") },
                                modifier = Modifier.fillMaxWidth().weight(0.45f),
                                colors = ButtonDefaults.buttonColors(StarsColors.Accent1),
                                shape = RoundedCornerShape(5.dp)
                            ) {
                                Text(
                                    "View Entrants",
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = StarsColors.OnAccent,
                                    textAlign = TextAlign.Center,
                                    maxLines = 1,
                                    autoSize = TextAutoSize.StepBased(
                                        minFontSize = 1.sp,
                                        maxFontSize = 24.sp,
                                        stepSize = 1.sp
                                    ),
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }



                        }
                    }

                }
            }
        }
    }

}




/*
written by claude prompt: "I have an epoch and I want to make a label that shows the time until that epoch"
claude sonnet 5.5 2026-11-28
https://claude.ai/share/84b82f23-3aef-4f6f-af3e-2b24d9c15f0b
 */
/**
 * formats the time so that if it's less than 7 days away it shows a countdown, if its more then it
 * shows the date of the deadline.
 */
fun formatDeadline(epochMillis: Long, nowMillis: Long = System.currentTimeMillis()): String {
    val remainingMillis = epochMillis - nowMillis
    if (remainingMillis <= 0L) return "Closed"

    // More than 7 days away: show the date instead of a countdown
    if (remainingMillis > 7 * 86_400_000L) {
        // The date picker returns midnight UTC, so read the date in UTC
        val utc = TimeZone.getTimeZone("UTC")

        val deadlineYear = Calendar.getInstance(utc).apply { timeInMillis = epochMillis }
            .get(Calendar.YEAR)
        val currentYear = Calendar.getInstance(utc).apply { timeInMillis = nowMillis }
            .get(Calendar.YEAR)

        // Only include the year if the deadline is in a later year
        val pattern = if (deadlineYear > currentYear) "MMM dd, yyyy" else "MMM dd"

        return "Closes: " + SimpleDateFormat(pattern, Locale.getDefault())
            .apply { timeZone = utc }
            .format(Date(epochMillis))
    }

    val totalSeconds = remainingMillis / 1000
    val days = totalSeconds / 86_400
    val hours = (totalSeconds % 86_400) / 3_600
    val minutes = (totalSeconds % 3_600) / 60
    val seconds = totalSeconds % 60

    return when {
        days > 0 -> "Closes In: ${days}d"
        hours > 0 -> "Closes In: ${hours}h"
        minutes > 0 -> "Closes In: ${minutes}m"
        else -> "Closes In: ${seconds}s"
    }
}