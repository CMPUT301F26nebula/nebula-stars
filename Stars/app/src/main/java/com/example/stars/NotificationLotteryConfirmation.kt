package com.example.stars

import android.icu.text.SimpleDateFormat
import android.net.Uri
import android.util.Log
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalGridApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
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
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.navigation.NavController
import java.util.UUID
import kotlin.math.max
import kotlin.math.min
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import android.widget.Toast
import kotlinx.coroutines.launch

/**
 * Prompts the user with a calendar, campsite selector (if applicable), and accept/decline
 *
 * On accept:
 * moves user from pending winners to confirmed IDs
 * creates a reservation for selected campsite and date range
 * reservation status is [ReservationStatus.ACCEPTED]
 * TODO: optionally sends owner notif?
 *
 * On decline:
 * removes user from pending winners
 * removes user from entrant IDs
 * NOTE: does not make a cancelled reservation since no reservation existed to be cancelled
 * NOTE: does not send a confirmation notification of cancellation
 */

/*
function re-written by prompt: code + "write the file with bug fixes"
claude sonnet 5.5 2026-11-29
https://claude.ai/share/8bc66c9d-ede8-4142-ac53-2e2698d5026b
 */
@Composable
fun NotificationLotteryConfirmation(
    navController: NavController,
    currentUser: UserProfile,
    lotteryId: String,
    lotteryRepository: LotteryRepository,
    reservationRepository: ReservationRepository,
    campsiteRepository: CampsiteRepository,
    userRepository: UserRepository,
    notificationRepository: NotificationRepository) {


    var decline by remember { mutableStateOf(false) }
    var accept by remember { mutableStateOf(false) }

    // accept/decline run against the server (see LotteryRepository.acceptWinAndBook/declineWin)
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var submitting by remember { mutableStateOf(false) }

    var startDate by remember { mutableLongStateOf(0L) }
    var endDate by remember { mutableLongStateOf(0L) }

    var lottery by remember { mutableStateOf(Lottery()) }
    val campsites = remember { mutableStateListOf<Campsite>() }
    var selectedCampsiteIndex by remember { mutableIntStateOf(-1) }

    // Loading state: distinguishes "still loading" from "not found"
    var loading by remember { mutableStateOf(true) }
    var lotteryFound by remember { mutableStateOf(false) }

    // Reserved days (as UTC-midnight values), kept per campsite so that
    // a booking on one campsite doesn't block the others.
    val dayMs = 86_400_000L
    fun utcDay(ms: Long) = ms - Math.floorMod(ms, dayMs)
    val reservedDaysByCampsite = remember { mutableStateMapOf<String, Set<Long>>() }

    val selectedCampsite = campsites.getOrNull(selectedCampsiteIndex)
    val reservedForSelected: Set<Long> =
        selectedCampsite?.let { reservedDaysByCampsite[it.id] } ?: emptySet()

    // Picker values are UTC midnight, so format them in UTC or they show a day early in Alberta
    val utcFormat = remember {
        SimpleDateFormat.getDateInstance().apply { timeZone = android.icu.util.TimeZone.getTimeZone("UTC") }
    }

    LaunchedEffect(Unit) {
        // Lottery needs to enter composition last otherwise user may select dates invalidated by unloaded reservations
        val tempLottery = lotteryRepository.getWithId(lotteryId)

        if (tempLottery != null) {
            for (campsiteId in tempLottery.campsiteIDs) {
                campsiteRepository.getWithId(campsiteId)?.let { campsites.add(it) }

                val days = mutableSetOf<Long>()
                for (reservation in reservationRepository.getWhereFieldEquals("campsiteId", campsiteId)) {
                    // Cancelled reservations free their dates up again
                    if (reservation.status == ReservationStatus.CANCELLED_BY_ENTRANT ||
                        reservation.status == ReservationStatus.CANCELLED_BY_OWNER
                    ) continue

                    // Only reservations that overlap the lottery's reservation period matter
                    if (reservation.timeRange.start <= tempLottery.timePeriod.end &&
                        reservation.timeRange.end >= tempLottery.timePeriod.start
                    ) {
                        var d = utcDay(reservation.timeRange.start)
                        while (d <= reservation.timeRange.end) {
                            days.add(d)
                            d += dayMs
                        }
                    }
                }
                reservedDaysByCampsite[campsiteId] = days
            }

            selectedCampsiteIndex = 0
            lottery = tempLottery
            lotteryFound = true

            Log.d("Lottery Confirmation Test", "IDs found: ${tempLottery.campsiteIDs.size}")
            Log.d("Lottery Confirmation Test", "Campsites found: ${campsites.size}")
        }
        loading = false
    }

    val dateRangePickerState = rememberDateRangePickerState(
        selectableDates = object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long): Boolean {
                val reserved = campsites.getOrNull(selectedCampsiteIndex)
                    ?.let { reservedDaysByCampsite[it.id] } ?: emptySet()
                // Inclusive bounds: the picker returns UTC midnight, which equals the
                // period's start exactly when the first day is chosen.
                return utcTimeMillis >= lottery.timePeriod.start &&
                        utcTimeMillis <= lottery.timePeriod.end &&
                        utcDay(utcTimeMillis) !in reserved
            }
        }
    )

    // Clear the selection if it spans a reserved day, and mirror it into startDate/endDate.
    // Also re-runs when the user switches campsite.
    LaunchedEffect(
        dateRangePickerState.selectedStartDateMillis,
        dateRangePickerState.selectedEndDateMillis,
        selectedCampsiteIndex
    ) {
        val s = dateRangePickerState.selectedStartDateMillis
        val e = dateRangePickerState.selectedEndDateMillis
        var cleared = false
        if (s != null && e != null) {
            var d = utcDay(s)
            while (d <= e) {
                if (d in reservedForSelected) {
                    dateRangePickerState.setSelection(null, null)
                    cleared = true
                    break
                }
                d += dayMs
            }
        }
        Log.d("Lottery Confirmation Test", "State Changed")
        startDate = if (cleared) 0L else (dateRangePickerState.selectedStartDateMillis ?: 0L)
        endDate = if (cleared) 0L else (dateRangePickerState.selectedEndDateMillis ?: 0L)
    }

    Column(
        modifier = Modifier.fillMaxSize().navigationBarsPadding(),
        verticalArrangement = Arrangement.SpaceBetween,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Header is shown in every state so the user always has a back button
        ScreenHeader(Modifier, navController, "Confirm Reservation\n" + formatDeadline(lottery.bookingDeadline))

        when {
            loading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = StarsColors.OnBackground)
                }
            }

            !lotteryFound -> {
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

            // Older lotteries have no booking deadline (-1) and are treated as open.
            lottery.bookingDeadline > 0L &&
                    System.currentTimeMillis() >= lottery.bookingDeadline -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        "BOOKING DEADLINE PAST",
                        fontWeight = FontWeight.Bold,
                        fontSize = 50.sp,
                        color = StarsColors.OnBackground,
                        textAlign = TextAlign.Center,
                        lineHeight = 50.sp
                    )
                }
            }

            !lottery.pendingWinnerIDs.contains(currentUser.id) -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        "NO PENDING RESERVATION",
                        fontWeight = FontWeight.Bold,
                        fontSize = 50.sp,
                        color = StarsColors.OnBackground,
                        textAlign = TextAlign.Center,
                        lineHeight = 50.sp
                    )
                }
            }

            else -> {
                // Campsite Selector
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (campsites.size > 1) {
                        Button(
                            modifier = Modifier.border(
                                1.dp,
                                StarsColors.OnBackground,
                                RoundedCornerShape(24.dp)
                            ),
                            onClick = {
                                selectedCampsiteIndex -= 1
                                if (selectedCampsiteIndex < 0) {
                                    selectedCampsiteIndex = campsites.size - 1
                                }
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = StarsColors.Transparent,
                                contentColor = StarsColors.OnBackground
                            )
                        ) {
                            Icon(
                                imageVector = Icons.Default.ArrowBack,
                                contentDescription = null,
                                tint = StarsColors.OnBackground,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                    }

                    Text(
                        selectedCampsite?.title ?: "No Campsites Found",
                        modifier = Modifier.fillMaxWidth().weight(1.0f),
                        fontWeight = FontWeight.Bold,
                        fontSize = 30.sp,
                        textAlign = TextAlign.Center,
                        color = StarsColors.OnBackground
                    )

                    if (campsites.size > 1) {
                        Button(
                            modifier = Modifier.border(
                                1.dp,
                                StarsColors.OnBackground,
                                RoundedCornerShape(24.dp)
                            ),
                            onClick = {
                                selectedCampsiteIndex += 1
                                selectedCampsiteIndex %= campsites.size
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = StarsColors.Transparent,
                                contentColor = StarsColors.OnBackground
                            )
                        ) {
                            Icon(
                                imageVector = Icons.Default.ArrowForward,
                                contentDescription = null,
                                tint = StarsColors.OnBackground,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                    }
                }

                Box(
                    Modifier
                        .fillMaxSize()
                        .padding(30.dp)
                        .clip(RoundedCornerShape(5.dp))
                        .background(StarsColors.Surface)
                        .weight(1.0f)
                ) {
                    DateRangePicker(
                        state = dateRangePickerState,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(5.dp)
                            .clip(RoundedCornerShape(5.dp)),
                        dateFormatter = DatePickerDefaults.dateFormatter(selectedDateSkeleton = "MMMd"),
                        colors = DatePickerDefaults.colors(
                            containerColor = StarsColors.OnSurface,
                            titleContentColor = StarsColors.OnBackground,
                            headlineContentColor = StarsColors.OnBackground,
                            weekdayContentColor = StarsColors.OnBackground,
                            subheadContentColor = StarsColors.OnBackground,
                            navigationContentColor = StarsColors.OnBackground,
                            dayContentColor = StarsColors.Highlight,
                            disabledDayContentColor = StarsColors.Muted,
                            selectedDayContentColor = StarsColors.OnAccent,
                            selectedDayContainerColor = StarsColors.Accent1,
                            todayContentColor = StarsColors.Highlight,
                            todayDateBorderColor = StarsColors.Accent3,
                            dayInSelectionRangeContainerColor = StarsColors.Transparent,
                            dayInSelectionRangeContentColor = StarsColors.OnBackground,
                            dividerColor = StarsColors.OnBackground,
                            dateTextFieldColors = TextFieldDefaults.colors(
                                focusedTextColor = StarsColors.OnBackground,
                                unfocusedTextColor = StarsColors.OnBackground,
                                errorTextColor = StarsColors.OnBackground,
                                focusedContainerColor = StarsColors.OnSurface,
                                unfocusedContainerColor = StarsColors.OnSurface,
                                errorContainerColor = StarsColors.OnSurface,
                                // A label is the text above it when something is typed
                                focusedLabelColor = StarsColors.OnBackground,
                                unfocusedLabelColor = StarsColors.Muted,
                                // An indicator is the outline color
                                focusedIndicatorColor = StarsColors.OnBackground,
                                unfocusedIndicatorColor = StarsColors.Muted,
                                cursorColor = StarsColors.OnBackground
                            )
                        ),
                        title = {
                            Text(
                                "Select Date",
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(10.dp),
                                fontWeight = FontWeight.Bold,
                                fontSize = 30.sp,
                                textAlign = TextAlign.Center
                            )
                        }
                    )
                }

                // Accept/Decline prompt
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    if (!decline && !accept) {
                        Button(
                            onClick = {
                                accept = true
                            },
                            enabled = (startDate > 0 && endDate > 0 && selectedCampsite != null),
                            shape = RoundedCornerShape(5.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = StarsColors.Confirm,
                                contentColor = StarsColors.OnAccent,
                                disabledContainerColor = StarsColors.Muted,
                                disabledContentColor = StarsColors.OnAccent,
                            ),
                            border = BorderStroke(2.dp, StarsColors.OnBackground)
                        ) {
                            Text("Accept")
                        }

                        Button(
                            onClick = {
                                decline = true
                            },
                            shape = RoundedCornerShape(5.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = StarsColors.Cancel,
                                contentColor = StarsColors.OnAccent
                            ),
                            border = BorderStroke(2.dp, StarsColors.OnBackground)
                        ) {
                            Text("Decline")
                        }
                    } else {

                        Dialog(
                            onDismissRequest = {},
                            properties = DialogProperties(usePlatformDefaultWidth = false),
                            content = {
                                Card(modifier = Modifier.padding(16.dp)) {
                                    Column() {

                                        Row(
                                            Modifier.fillMaxWidth()
                                                .background(color = StarsColors.Accent2)
                                        ) {
                                            Text(
                                                "Rules",
                                                style = MaterialTheme.typography.titleLarge,
                                                fontWeight = FontWeight.Medium,
                                                color = StarsColors.OnAccent,
                                                modifier = Modifier.padding(12.dp)
                                            )
                                        }

                                        LazyColumn(
                                            modifier = Modifier.padding(
                                                horizontal = 10.dp,
                                                vertical = 0.dp
                                            )
                                                .height(167.dp)
                                        ) {
                                            item {
                                                Text(
                                                    selectedCampsite?.rules ?: "",
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    fontWeight = FontWeight.Medium,
                                                )
                                            }
                                        }

                                        Row(
                                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {

                                            /*
                                            function created from claude prompt: "fix 2"
                                            claude opus 5.5 2026-11-29
                                            https://claude.ai/code/cshk_01V7kgqrBGU1Kmunw7sHP8m4BmNPwQGWcbBsx2o5ZFaa6i
                                             */
                                            Button(
                                                // Ignore extra taps while the server is answering
                                                enabled = !submitting,
                                                onClick = { submitting = true; scope.launch {
                                                    val campsite = selectedCampsite
                                                    if (accept && campsite != null) {
                                                        val reservationId =
                                                            Reservation.uniqueIdFrom(
                                                                currentUser.id,
                                                                campsite.id,
                                                                EpochRange(startDate, endDate)
                                                            )

                                                        /*
                                                        function created from claude prompt: "fix numbers start at this new list." + "fix 2"
                                                        claude opus 5.5 2026-11-29
                                                        https://claude.ai/code/cshk_01V7kgqrBGU1Kmunw7sHP8m4BmNPwQGWcbBsx2o5ZFaa6i
                                                         */
                                                        // Confirm, claim the days and save the reservation in one
                                                        // transaction, so two winners can't book the same dates
                                                        val outcome = try {
                                                            lotteryRepository.acceptWinAndBook(
                                                                lottery.id,
                                                                Reservation(
                                                                    reservationId,
                                                                    EpochRange(startDate, endDate),
                                                                    ReservationStatus.ACCEPTED,
                                                                    currentUser.id,
                                                                    campsite.id
                                                                )
                                                            )
                                                        } catch (e: Exception) {
                                                            Log.e("Lottery Confirmation", "Accept failed", e)
                                                            null
                                                        }

                                                        when (outcome?.result) {
                                                            LotteryRepository.AcceptResult.CONFIRMED -> {}

                                                            LotteryRepository.AcceptResult.DATES_TAKEN -> {
                                                                // Grey out the days someone just booked and let the
                                                                // user pick again instead of leaving the screen
                                                                reservedDaysByCampsite[campsite.id] =
                                                                    (reservedDaysByCampsite[campsite.id] ?: emptySet()) +
                                                                            outcome?.takenDays.orEmpty()
                                                                dateRangePickerState.setSelection(null, null)
                                                                startDate = 0L
                                                                endDate = 0L
                                                                accept = false
                                                                submitting = false
                                                                Toast.makeText(
                                                                    context,
                                                                    "Some of those dates were just booked. Please pick different dates.",
                                                                    Toast.LENGTH_LONG
                                                                ).show()
                                                                return@launch
                                                            }

                                                            // NOT_PENDING, or the request failed
                                                            else -> {
                                                                Toast.makeText(
                                                                    context,
                                                                    if (outcome == null) "Couldn't confirm, please try again"
                                                                    else "This reservation is no longer available",
                                                                    Toast.LENGTH_LONG
                                                                ).show()
                                                                if (outcome == null) {
                                                                    // Network or server error: stay so they can retry
                                                                    submitting = false
                                                                } else {
                                                                    navController.popBackStack()
                                                                }
                                                                return@launch
                                                            }
                                                        }

                                                        // Send reservation csv
                                                        notificationRepository.sendNotification(
                                                            Notification(
                                                                UUID.randomUUID().toString(),
                                                                userId = currentUser.id,
                                                                content = "Reservation made for ${campsite.title} " +
                                                                        "from ${utcFormat.format(startDate)} " +
                                                                        "to ${utcFormat.format(endDate)}",
                                                                navDestination = "reservation csv/${Uri.encode(reservationId)}",
                                                                senderIds = lottery.ownerIDs,
                                                            )
                                                        )

                                                    } else if (decline) {
                                                        // Removes just this user, then redraws once the write is done
                                                        try {
                                                            lotteryRepository.declineWin(lottery.id, currentUser.id)
                                                        } catch (e: Exception) {
                                                            Log.e("Lottery Confirmation", "Decline failed", e)
                                                        }
                                                    }

                                                    navController.popBackStack()
                                                } },
                                                shape = RoundedCornerShape(5.dp),
                                                colors = ButtonDefaults.buttonColors(
                                                    containerColor = StarsColors.Confirm,
                                                    contentColor = StarsColors.OnAccent
                                                ),
                                                border = BorderStroke(
                                                    2.dp,
                                                    StarsColors.OnBackground
                                                )
                                            ) {
                                                Text("Confirm")
                                            }

                                            Button(
                                                onClick = {
                                                    accept = false
                                                    decline = false
                                                },
                                                shape = RoundedCornerShape(5.dp),
                                                colors = ButtonDefaults.buttonColors(
                                                    containerColor = StarsColors.Accent1,
                                                    contentColor = StarsColors.OnAccent
                                                ),
                                                border = BorderStroke(
                                                    2.dp,
                                                    StarsColors.OnBackground
                                                )
                                            ) {
                                                Text("Cancel")
                                            }
                                        }
                                    }
                                }
                            }
                        )
                    }
                }
            }
        }
    }
}