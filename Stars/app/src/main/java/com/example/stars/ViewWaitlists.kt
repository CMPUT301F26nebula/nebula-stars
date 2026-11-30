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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.UUID
import kotlin.collections.ArrayList

/**
 * the main screen that shows the list of waitlists
 */
@Composable
fun WaitlistListScreen(navController: NavController,
                       lotteryRepository: LotteryRepository,
                       campsiteRepository: CampsiteRepository,
                       currentUser: UserProfile,
                       notificationRepository: NotificationRepository){


    var lotteries by remember { mutableStateOf<List<Lottery>>(emptyList()) }
    var filter by remember { mutableStateOf("") }

    // whether or not to show filters
    var expanded by remember { mutableStateOf(false) }

    // the lotteries that should be shown
    var selectedLotteries by remember { mutableStateOf<List<Lottery>>(emptyList()) }


    // false until the listener's first result arrives, so the screen shows a loading circle
    var loaded by remember { mutableStateOf(false) }

    // Remove the listener when the screen closes, otherwise every visit adds another one
    DisposableEffect(Unit){

        val listener = lotteryRepository.addListener { updated ->
            lotteries = updated.filterNotNull()
            loaded = true
        }

        onDispose { listener.remove() }
    }

    // set the filter when the user hits a button
    when(filter){
        "" -> {selectedLotteries = lotteries}

        "entered" -> {
            val tempSelectedList = ArrayList<Lottery>()

            for (lottery in lotteries){
                if (lottery.entrantIDs.indexOf(currentUser.id) != -1){
                    tempSelectedList.add(lottery)
                }
            }

            selectedLotteries = tempSelectedList
        }

        "not entered" -> {
            val tempSelectedList = ArrayList<Lottery>()

            for (lottery in lotteries){
                if (lottery.entrantIDs.indexOf(currentUser.id) == -1){
                    tempSelectedList.add(lottery)
                }
            }

            selectedLotteries = tempSelectedList
        }

    }

    Column(modifier = Modifier.fillMaxSize()) {

        ScreenHeader(
            navController = navController, title = "LOTTERIES",
            contentAfter = {

                // all the filter stuff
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

        if (!loaded) {
            LoadingCircle()
        } else {
            WaitlistList(navController, selectedLotteries, currentUser, campsiteRepository, lotteryRepository, notificationRepository)
        }
    }

}


/**
 * the list that is shows in the waitlist screen
 */
@Composable
fun WaitlistList(navController: NavController,
                 lotteries: List<Lottery>,
                 currentUser: UserProfile,
                 campsiteRepository: CampsiteRepository,
                 lotteryRepository: LotteryRepository,
                 notificationRepository: NotificationRepository){

    // sort by closest deadline
    val sortedLotteries = lotteries.sortedBy { lottery -> lottery.deadline }

    // imePadding shrinks the list above the keyboard so an owner's Send Notification box
    // scrolls into view instead of being hidden behind it
    LazyColumn(modifier = Modifier.fillMaxSize().imePadding(),
        verticalArrangement = Arrangement.Top,
        horizontalAlignment = Alignment.CenterHorizontally) {

        itemsIndexed(sortedLotteries){index, lottery ->

            // if the campsite dates have already past hide the lottery
            if (albertaEndOfDay(lottery.timePeriod.end) >= System.currentTimeMillis()) {

                Spacer(modifier = Modifier.padding(8.dp))
                WaitlistRow(
                    navController,
                    lottery,
                    currentUser,
                    campsiteRepository,
                    lotteryRepository,
                    notificationRepository
                )
                Spacer(modifier = Modifier.padding(8.dp))
            }

        }

    }

}

/**
 * one single waitlist summary card. can join or leave from it
 */
@Composable
fun WaitlistRow(navController: NavController,
                lottery: Lottery,
                currentUser: UserProfile,
                campsiteRepository: CampsiteRepository,
                lotteryRepository: LotteryRepository,
                notificationRepository: NotificationRepository){

    // the names of the campsites in the lottery to list
    var campsiteNames by remember { mutableStateOf<List<String>>(emptyList()) }

    // the time till the deadline
    val timeTill = formatDeadline(lottery.deadline)

    val simpleDateFormat = pickerDateFormat("MMM dd, yyyy", LocalLocale.current.platformLocale)


    val scope = rememberCoroutineScope()
    val isFull = lottery.entrantIDs.size >= lottery.waitlistCapacity

    var sendNotification by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }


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



    Card(modifier = Modifier.heightIn(max = 500.dp).widthIn(max = 320.dp),
        colors = CardDefaults.cardColors(containerColor = StarsColors.Surface),
        onClick = {navController.navigate("waitlist details/${lottery.id}")}){

        Column(modifier = Modifier,
            verticalArrangement = Arrangement.SpaceBetween) {

            // the box that shows the countdown to closure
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


            // the list of campsites
            Text(
                text = "Campsites: " + campsiteNames.joinToString(", "),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth().padding(4.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = StarsColors.OnSurface,
                textAlign = TextAlign.Start,
            )

            // list of dates available to book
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

            // how many more people can join
            Text("Remaining Capacity: " + (lottery.waitlistCapacity - lottery.entrantIDs.size),
                modifier = Modifier.padding(4.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = StarsColors.OnSurface,
                textAlign = TextAlign.Start
            )


            // show join leave buttons if you are not an owner
            if (timeTill != "Closed" && currentUser.id !in lottery.ownerIDs) {

                if (currentUser.id !in lottery.entrantIDs) {
                    Button(
                        onClick = {
                            scope.launch { lotteryRepository.joinLottery(lottery.id, currentUser.id) }
                        },
                        enabled = !isFull,
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        colors = ButtonDefaults.buttonColors(StarsColors.Accent1),
                        shape = RoundedCornerShape(5.dp)
                    ) {
                        Text(if (isFull) "Waitlist Full" else "Join")
                    }
                } else if (currentUser.id in lottery.entrantIDs) {
                    Button(
                        onClick = {
                            lotteryRepository.leaveLottery(lottery.id, currentUser.id)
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
            // show owner buttons if owner in the lottery
            else if (currentUser.id in lottery.ownerIDs){

                Row(modifier = Modifier.fillMaxWidth().padding(12.dp)) {

                    if (timeTill != "Closed") {

                        Button(
                            onClick = {
                                navController.navigate("edit lottery ${lottery.id}")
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
                        onClick = { navController.navigate("entrants/${lottery.id}") },
                        modifier = Modifier.fillMaxWidth().weight(0.45f),
                        colors = ButtonDefaults.buttonColors(StarsColors.Accent3),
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

                SendLotteryNotification(lottery, currentUser, notificationRepository)

            }

        }
    }

}

/**
 * Screen to show a more detailed view of a waitlist for [lotteryID]
 */
@Composable
fun WaitlistDetailsScreen(
    navController: NavController,
    lotteryID: String,
    currentUser: UserProfile,
    campsiteRepository: CampsiteRepository,
    lotteryRepository: LotteryRepository,
    notificationRepository: NotificationRepository
) {
    // Header and content in a Column so the content sits BELOW the header. (They used to be
    // stacked on top of each other, and once the content could scroll it covered the header
    // and swallowed taps on the back button.)
    Column(modifier = Modifier.fillMaxSize()) {
        ScreenHeader(navController = navController, title = "LOTTERY")

        WaitlistDetails(
            Modifier.fillMaxSize(),
            navController,
            lotteryID,
            currentUser,
            campsiteRepository,
            lotteryRepository,
            notificationRepository
        )
    }
}

/**
 * the details screen for the waitlist. Shows all campsites with guide links
 */
@Composable
fun WaitlistDetails(modifier: Modifier = Modifier,
                    navController: NavController,
                    lotteryID: String,
                    currentUser: UserProfile,
                    campsiteRepository: CampsiteRepository,
                    lotteryRepository: LotteryRepository,
                    notificationRepository: NotificationRepository){

    var lottery by remember { mutableStateOf<Lottery?>(null) }

    var campsites by remember { mutableStateOf<List<Campsite>>(emptyList()) }

    val simpleDateFormat = pickerDateFormat("MMM dd, yyyy", LocalLocale.current.platformLocale)


    val timeTill = lottery?.let { formatDeadline(it.deadline) } ?: ""


    val scope = rememberCoroutineScope()

    var campsitesReady by remember { mutableStateOf(false) }


    // update details from firebase, and remove the listener when the screen closes
    DisposableEffect(lotteryID) {
        val listener = lotteryRepository.addListener { updated ->
            val lotteries = updated.filterNotNull()

            lottery = lotteries.find{it.id == lotteryID}
        }

        onDispose { listener.remove() }
    }

    LaunchedEffect(Unit) {

        /*
        function created from claude prompt: "look through the code again and try to find bugs." + "fix 1"
        claude opus 5.5 2026-11-29
        https://claude.ai/code/cshk_01V7kgqrBGU1Kmunw7sHP8m4BmNPwQGWcbBsx2o5ZFaa6i
         */
        // The lottery may have been deleted (e.g. opened from an old notification), so don't
        // assume it exists; the screen shows "LOTTERY NOT FOUND" instead of crashing
        val loaded = lotteryRepository.getWithId(lotteryID)
        lottery = loaded

        val tempCampsites = ArrayList<Campsite>()
        for (campsiteID in loaded?.campsiteIDs.orEmpty()) {
            val campsite = campsiteRepository.getWithId(campsiteID)

            if (campsite != null){
                tempCampsites.add(campsite)
            }
        }
        campsites = tempCampsites
        campsitesReady = true
    }


    // Still loading the lottery and its campsites
    if (!campsitesReady) {
        LoadingCircle()
    }

    // Finished loading but there's no lottery: it was deleted (now or while on this screen)
    if (campsitesReady && lottery == null) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(
                "LOTTERY NOT FOUND",
                fontWeight = FontWeight.Bold,
                fontSize = 50.sp,
                color = StarsColors.OnBackground,
                textAlign = TextAlign.Center,
                lineHeight = 50.sp
            )
        }
    }

    // show when everything is loaded
    if (lottery != null && campsitesReady) {


        // imePadding raises the card above the keyboard, and verticalScroll lets it scroll
        // when the card is taller than the space left (it still centres when it fits)
        Column(modifier = modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()),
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

                    // time till closure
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

                    // bookable dates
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


                    // number of winners
                    Text("Number of Winners: "+ lottery!!.numWinners,
                        modifier = Modifier.padding(4.dp),
                        style = MaterialTheme.typography.bodyLarge,
                        color = StarsColors.OnSurface,
                        textAlign = TextAlign.Start
                        )

                    // number of people who can still join
                    Text(
                        "Remaining Capacity: " + (lottery!!.waitlistCapacity - lottery!!.entrantIDs.size),
                        modifier = Modifier.padding(4.dp),
                        style = MaterialTheme.typography.bodyLarge,
                        color = StarsColors.OnSurface,
                        textAlign = TextAlign.Start
                    )


                    // show join leave buttons if not closed
                    if (timeTill != "Closed" && currentUser.id !in lottery!!.ownerIDs) {

                        if (currentUser.id !in lottery!!.entrantIDs) {
                            val isFull = lottery!!.entrantIDs.size >= lottery!!.waitlistCapacity
                            Button(
                                onClick = {
                                    scope.launch { lotteryRepository.joinLottery(lottery!!.id, currentUser.id) }
                                },
                                enabled = !isFull,
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                colors = ButtonDefaults.buttonColors(StarsColors.Accent1),
                                shape = RoundedCornerShape(5.dp)
                            ) {
                                Text(if (isFull) "Waitlist Full" else "Join",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = StarsColors.OnAccent,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.fillMaxWidth())
                            }
                        } else if (currentUser.id in lottery!!.entrantIDs) {
                            Button(
                                onClick = {
                                    lotteryRepository.leaveLottery(lottery!!.id, currentUser.id)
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

                    // show owner buttons
                    if (currentUser.id in lottery!!.ownerIDs) {

                        Column (modifier = Modifier.fillMaxWidth().padding(12.dp)) {

                            // edit if not closed
                            if (timeTill != "Closed") {
                                Row (modifier = Modifier.fillMaxWidth().padding(12.dp)) {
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

                                    Button(
                                        onClick = {
                                            navController.navigate("invite owner/${Uri.encode(lottery!!.id)}")
                                        },
                                        modifier = Modifier.fillMaxWidth().weight(0.45f),
                                        colors = ButtonDefaults.buttonColors(StarsColors.Accent1),
                                        shape = RoundedCornerShape(5.dp)
                                    ) {
                                        Text(
                                            "Invite Owner",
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

                            Row (modifier = Modifier.fillMaxWidth().padding(12.dp)) {
                                // always view entrants
                                Button(
                                    onClick = { navController.navigate("entrants/${lottery!!.id}") },
                                    modifier = Modifier.fillMaxWidth().weight(0.45f),
                                    colors = ButtonDefaults.buttonColors(StarsColors.Accent3),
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

                                Spacer(modifier = Modifier.weight(0.1f))

                                Button(
                                    onClick = {
                                        lottery?.let {
                                            lotteryRepository.redrawLottery(it.id)

                                            // Closes the lottery
                                            lotteryRepository.addOrUpdate(
                                                Lottery(
                                                    id = it.id,
                                                    ownerIDs = it.ownerIDs,
                                                    campsiteIDs = it.campsiteIDs,
                                                    timePeriod = it.timePeriod,
                                                    deadline = System.currentTimeMillis(),
                                                    numWinners = it.numWinners,
                                                    entrantIDs = it.entrantIDs,
                                                    waitlistCapacity = it.waitlistCapacity,
                                                    pendingWinnerIDs = it.pendingWinnerIDs,
                                                    confirmedIDs = it.confirmedIDs
                                                )
                                            )
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth().weight(0.45f),
                                    colors = ButtonDefaults.buttonColors(StarsColors.Accent2),
                                    shape = RoundedCornerShape(5.dp)
                                ) {
                                    Text(
                                        "Force Draw Winners",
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

                        SendLotteryNotification(lottery!!, currentUser, notificationRepository)

                    }
                }
            }
        }
    }
}

/**
 * Screen to provide a view of all lotteries owned by the [currentUser]
 */
@Composable
fun OwnerViewOwnLotteries(navController: NavController,
                          lotteryRepository: LotteryRepository,
                          campsiteRepository: CampsiteRepository,
                          currentUser: UserProfile,
                          notificationRepository: NotificationRepository){

    var lotteries by remember { mutableStateOf<List<Lottery>>(emptyList()) }
    var filter by remember { mutableStateOf("") }

    // whether to show filters
    var expanded by remember { mutableStateOf(false) }

    // the lotteries that should be shown
    var selectedLotteries by remember { mutableStateOf<List<Lottery>>(emptyList()) }


    // false until the listener's first result arrives, so the screen shows a loading circle
    var loaded by remember { mutableStateOf(false) }

    // Remove the listener when the screen closes, otherwise every visit adds another one
    DisposableEffect(Unit){

        val listener = lotteryRepository.addListener { updated ->
            lotteries = updated.filterNotNull()
            loaded = true
        }

        onDispose { listener.remove() }
    }

    val tempSelectedList = ArrayList<Lottery>()

    for (lottery in lotteries){
        if (currentUser.id in lottery.ownerIDs){
            tempSelectedList.add(lottery)
        }
    }

    selectedLotteries = tempSelectedList


    Column(modifier = Modifier.fillMaxSize()) {

        ScreenHeader(
            navController = navController, title = "LOTTERIES"
        )

        if (!loaded) {
            LoadingCircle()
        } else {
            WaitlistList(navController, selectedLotteries, currentUser, campsiteRepository, lotteryRepository, notificationRepository)
        }
    }

}


/**
 * lets [currentUser] send entrants notifications about their [lottery].
 */
@Composable
fun SendLotteryNotification(lottery: Lottery, currentUser: UserProfile, notificationRepository: NotificationRepository){

    var showNotification by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }

    var buttonName by remember { mutableStateOf("") }
    var padd by remember { mutableStateOf(12.dp) }

    if (!showNotification){
        buttonName = "Send Notification"
        padd = 12.dp
    }
    else {
        buttonName = "Hide Notification"
        padd = 0.dp
    }

    Column(modifier = Modifier.fillMaxWidth()) {

        Button(
            onClick = { showNotification = !showNotification },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = padd),
            colors = ButtonDefaults.buttonColors(StarsColors.Accent2),
            shape = RoundedCornerShape(5.dp)
        ) {
            Text(
                buttonName,
                style = MaterialTheme.typography.titleLarge,
                color = StarsColors.OnAccent,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        }

        if (showNotification) {
            OutlinedTextField(
                value = message,
                onValueChange = { message = it },
                colors = OutlinedTextFieldDefaults.colors(
                    unfocusedContainerColor = StarsColors.OnSurface,
                    focusedContainerColor = StarsColors.OnSurface,
                    unfocusedTextColor = StarsColors.OnBackground,
                    focusedTextColor = StarsColors.OnBackground,
                    unfocusedLabelColor = StarsColors.OnBackground,
                    focusedLabelColor = StarsColors.OnBackground
                ),
                shape = RoundedCornerShape(
                    topStart = 10.dp,
                    topEnd = 10.dp,
                    bottomStart = 10.dp,
                    bottomEnd = 30.dp
                ),
                modifier = Modifier.fillMaxWidth().testTag("sendNotification").padding(12.dp),
                // A message, so a normal text keyboard that capitalizes each sentence
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Text,
                    capitalization = KeyboardCapitalization.Sentences,
                    imeAction = ImeAction.Done
                ),
            )


            val scope = rememberCoroutineScope()
            Button(onClick = {scope.launch {

                    for (user in lottery.entrantIDs) {
                        notificationRepository.sendNotification(
                            Notification(
                                UUID.randomUUID().toString(),
                                userId = user,
                                content = message,
                                navDestination = "waitlist details/${lottery.id}",
                                senderIds = listOf(currentUser.id)
                            )
                        )
                    }
                    showNotification = !showNotification
                    message = ""
                }
            },
                shape = RoundedCornerShape(5.dp),
                colors = ButtonDefaults.buttonColors(StarsColors.Confirm, StarsColors.OnAccent),
                modifier = Modifier.testTag("Send").padding(horizontal = 12.dp)) {
                Text("Send",textAlign = TextAlign.Center, maxLines = 1, autoSize = TextAutoSize.StepBased(
                    minFontSize = 1.sp,
                    maxFontSize = 24.sp,
                    stepSize = 1.sp
                ),
                    color = StarsColors.OnAccent)
            }

            Spacer(modifier = Modifier.padding(4.dp))

        }
    }
}



/*
written by prompt: code + "how do I make it so that the time tiil
displayed is working off of alberta time. Also, do I need to change this in any other function."
claude sonnet 5.5 2026-11-29
https://claude.ai/share/8bc66c9d-ede8-4142-ac53-2e2698d5026b
 */

// Use the same TimeZone / Calendar / SimpleDateFormat / Date imports your file already uses
// for formatDeadline, so the types match.

val ALBERTA_ZONE: TimeZone = TimeZone.getTimeZone("America/Edmonton")
val UTC_ZONE: TimeZone = TimeZone.getTimeZone("UTC")

/**
 * Date pickers return midnight UTC for the chosen calendar day. This turns that value into the
 * moment that day ENDS in Alberta (23:59:59.999, America/Edmonton), so a deadline of "Nov 29"
 * stays open for all of Nov 29 Alberta time. Daylight saving is handled by the zone.
 *
 * Use this anywhere you compare a stored deadline / booking deadline / period end to "now".
 */
fun albertaEndOfDay(pickedUtcMidnight: Long): Long {
    val picked = Calendar.getInstance(UTC_ZONE).apply { timeInMillis = pickedUtcMidnight }
    return Calendar.getInstance(ALBERTA_ZONE).apply {
        clear()
        set(
            picked.get(Calendar.YEAR),
            picked.get(Calendar.MONTH),
            picked.get(Calendar.DAY_OF_MONTH),
            23, 59, 59
        )
        set(Calendar.MILLISECOND, 999)
    }.timeInMillis
}

/** Today's Alberta calendar date as the midnight-UTC value the pickers use. */
fun albertaTodayAsPickerMillis(nowMillis: Long = System.currentTimeMillis()): Long {
    val now = Calendar.getInstance(ALBERTA_ZONE).apply { timeInMillis = nowMillis }
    return Calendar.getInstance(UTC_ZONE).apply {
        clear()
        set(now.get(Calendar.YEAR), now.get(Calendar.MONTH), now.get(Calendar.DAY_OF_MONTH))
    }.timeInMillis
}

/**
 * For displaying a picker-derived date (a calendar day stored as midnight UTC).
 * Formatting it in the device zone would show the previous day in Alberta.
 */
fun pickerDateFormat(pattern: String, locale: Locale): SimpleDateFormat =
    SimpleDateFormat(pattern, locale).apply { timeZone = UTC_ZONE }

/*
written by claude prompt: "I have an epoch and I want to make a label that shows the time until that epoch"
claude sonnet 5.5 2026-11-28
https://claude.ai/share/84b82f23-3aef-4f6f-af3e-2b24d9c15f0b
 */
/**
 * formats the time so that if it's less than 7 days away it shows a countdown, if its more then it
 * shows the date of the deadline (in the device's time zone).
 */
fun formatDeadline(epochMillis: Long, nowMillis: Long = System.currentTimeMillis()): String {
    // The stored value is the picked day at midnight UTC. It is compared raw so the app closes
    // entry at the same moment the LotteryDraw cloud function draws (5-6 PM Alberta the day before).
    val deadlineMillis = epochMillis
    val remainingMillis = deadlineMillis - nowMillis
    if (remainingMillis <= 0L) return "Closed"

    // More than 7 days away: show the date instead of a countdown
    if (remainingMillis > 7 * 86_400_000L) {
        val deadlineYear = Calendar.getInstance()
            .apply { timeInMillis = deadlineMillis }.get(Calendar.YEAR)
        val currentYear = Calendar.getInstance()
            .apply { timeInMillis = nowMillis }.get(Calendar.YEAR)

        // Only include the year if the deadline is in a later year
        val pattern = if (deadlineYear > currentYear) "MMM dd, yyyy" else "MMM dd"

        // Device time zone, so the label shows the day entry actually closes on
        return "Closes: " + SimpleDateFormat(pattern, Locale.getDefault())
            .format(Date(deadlineMillis))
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