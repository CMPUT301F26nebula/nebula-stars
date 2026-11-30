/*
Screen to add a new lottery, or update the details for an existing one
 */
package com.example.stars

import android.util.Log
import android.widget.Toast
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.DisplayMode
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import kotlinx.coroutines.launch
import java.util.Date
import java.util.UUID
import kotlin.math.roundToInt

/**
 * Measures the content at [designWidth] and scales it down to fit when the available width is
 * smaller (e.g. Material3 date pickers, which want ~360dp). Touch input follows the transform.
 */
/*
created by claude prompt: summary of https://claude.ai/share/8bc66c9d-ede8-4142-ac53-2e2698d5026b
claude opus 5.5 2026-11-29
https://claude.ai/code/cshk_01V7kgqrBGU1Kmunw7sHP8m4BmNPwQGWcbBsx2o5ZFaa6i
*/
fun Modifier.scaleToFitWidth(designWidth: Dp): Modifier = this.layout { measurable, constraints ->
    val designPx = designWidth.roundToPx()
    val scale = (constraints.maxWidth.toFloat() / designPx).coerceAtMost(1f)
    // Pass a bounded height through (scaled up) so scrollable content isn't measured with infinity
    val maxHeight = if (constraints.hasBoundedHeight) {
        (constraints.maxHeight / scale).roundToInt()
    } else {
        Constraints.Infinity
    }
    val placeable = measurable.measure(
        Constraints(minWidth = designPx, maxWidth = designPx, maxHeight = maxHeight)
    )
    layout(constraints.maxWidth, (placeable.height * scale).roundToInt()) {
        placeable.placeWithLayer(0, 0) {
            scaleX = scale
            scaleY = scale
            transformOrigin = TransformOrigin(0f, 0f)
        }
    }
}

/**
 * Screen to update info for a new or existing campsite
 * Restyled by Gemini, "Working on this android app in jetpack compose.
 * Please set up the layout of UpdateLotteryScreen such that all elements are visible and usable
 * in a scrollable column and everything is styled/themed to match ProfileScreen. " 2026-11-05
 * this function was re-written by claude prompt: code + "I have the problem that you can select dates
 * before the buttons are enabled and then hit set even if the dates now lie outside to permissable ranges.
 * How do I fix this?" + "write the whole function out."
 * claude sonnet 5.5 2026-11-29
 * https://claude.ai/share/8bc66c9d-ede8-4142-ac53-2e2698d5026b
 *
 * @param navController
 * @param currentUser The ID of the currently logged in user
 * @param campsiteRepo The global campsite repository
 * @param lotteryRepo The global lottery repository
 * @param lotteryIdArg The ID of the lottery to update, or leave empty to make a new one
 */
@Composable
fun UpdateLotteryScreen(
    navController: NavController,
    currentUser: UserProfile,
    campsiteRepo: CampsiteRepository,
    lotteryRepo: LotteryRepository,
    lotteryIdArg: String = ""
) {
    // A new lottery gets ONE random id for the life of the screen. (As a default parameter the
    // UUID was regenerated on every recomposition, so the id changed while editing.)
    // (claude opus 5.5 2026-11-29, prompt: "can you add a loading circle to all pages for before
    // they are loaded.", https://claude.ai/code/cshk_01V7kgqrBGU1Kmunw7sHP8m4BmNPwQGWcbBsx2o5ZFaa6i)
    val lotteryId = remember(lotteryIdArg) {
        lotteryIdArg.ifEmpty { UUID.randomUUID().toString() }
    }
    // ------------------------------------------------------------------
    // Working copy of the lottery
    // ------------------------------------------------------------------
    val ownerIDs = remember { mutableStateListOf<String>() }
    val campsiteIDs = remember { mutableStateListOf<String>() }
    var timePeriod by remember { mutableStateOf(EpochRange()) }
    var deadline by remember { mutableLongStateOf((-1.0).toLong()) }
    var numWinners by remember { mutableIntStateOf(0) }
    val entrantIDs = remember { mutableStateListOf<String>() }
    var waitlistCapacity by remember { mutableIntStateOf(0) }
    val pendingWinnerIDs = remember { mutableStateListOf<String>() }
    val confirmedIDs = remember { mutableStateListOf<String>() }
    var bookingDeadline by remember { mutableLongStateOf((-1.0).toLong()) }

    val userCampsites = remember { mutableStateListOf<Campsite>() }

    val keyboardController = LocalSoftwareKeyboardController.current

    // Submit saves through a transaction (see LotteryRepository.updateSettings)
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var submitting by remember { mutableStateOf(false) }

    // Other lotteries that use any of the selected campsites (excluding this one)
    val otherLotteries = remember { mutableStateListOf<Lottery>() }

    // ------------------------------------------------------------------
    // Shapes matching theme
    // ------------------------------------------------------------------
    val fieldShape = RoundedCornerShape(
        topStart = 10.dp,
        topEnd = 10.dp,
        bottomStart = 10.dp,
        bottomEnd = 30.dp
    )
    val buttonShape = RoundedCornerShape(5.dp)
    val cardShape = RoundedCornerShape(
        topStart = 10.dp,
        topEnd = 30.dp,
        bottomStart = 10.dp,
        bottomEnd = 10.dp
    )

    // ------------------------------------------------------------------
    // Validators: single source of truth, used by BOTH the calendars
    // (selectableDates) and the buttons (enabled), so they can't disagree.
    // They read snapshot state, so anything using them recomposes when
    // upstream values change.
    // ------------------------------------------------------------------
    // Deadlines are compared raw (midnight UTC) so the app closes entry at the same moment
    // the LotteryDraw cloud function draws.
    fun isValidDeadline(ms: Long): Boolean =
        ms > System.currentTimeMillis()

    fun isValidBookingDeadline(ms: Long): Boolean =
        ms > System.currentTimeMillis() && deadline > 0L && ms > deadline

    val dayMs = 86_400_000L
    fun utcDayStart(ms: Long) = ms - Math.floorMod(ms, dayMs)

    fun isValidReservationDay(ms: Long): Boolean {
        if (albertaEndOfDay(ms) <= System.currentTimeMillis()) return false
        if (deadline > 0L && ms <= deadline) return false
        if (bookingDeadline > 0L && ms <= bookingDeadline) return false

        // Must fall inside at least one availability block of every selected campsite.
        // An empty schedule means "no restriction".
        for (campsite in userCampsites) {
            if (campsite.id in campsiteIDs) {
                val blocks = campsite.availabilitySchedule
                if (blocks.isNotEmpty() &&
                    blocks.none { ms >= utcDayStart(it.start) && ms <= it.end }
                ) {
                    return false
                }
            }
        }

        /*
        from claude prompt: "what is the code for 2 overlapping epochs"
        claude sonnet 5.5, 2026-11-29
        https://claude.ai/share/84b82f23-3aef-4f6f-af3e-2b24d9c15f0b
         */
        // Must not fall inside another lottery's reservation period
        if (otherLotteries.any { ms in it.timePeriod.start..it.timePeriod.end }) {
            return false
        }
        return true
    }

    fun isValidReservationRange(start: Long, end: Long): Boolean {
        if (end < start) return false
        if (!isValidReservationDay(start) || !isValidReservationDay(end)) return false
        // The whole range must not overlap (or contain) another lottery's period
        return otherLotteries.none { start <= it.timePeriod.end && end >= it.timePeriod.start }
    }

    // ------------------------------------------------------------------
    // Derived readiness flags (replace the old mutableStateOf(false) flags).
    // If anything upstream changes, everything downstream becomes "not ready".
    // ------------------------------------------------------------------
    val numWinnersReady = numWinners > 0
    val waitlistCapacityReady = numWinnersReady && waitlistCapacity >= numWinners
    val deadlineReady = waitlistCapacityReady && deadline > 0L && isValidDeadline(deadline)
    val bookingDeadlineReady =
        deadlineReady && bookingDeadline > 0L && isValidBookingDeadline(bookingDeadline)
    val campsiteIDsReady = bookingDeadlineReady && campsiteIDs.isNotEmpty()
    val timePeriodReady = campsiteIDsReady && timePeriod.start > 0L &&
            isValidReservationRange(timePeriod.start, timePeriod.end)

    // ------------------------------------------------------------------
    // Load data
    // ------------------------------------------------------------------
    // If a lottery matching the ID exists, get its info and fill in
    // false until we know whether this is an existing lottery (and its values are filled in),
    // and the user's campsites have loaded, so the form doesn't appear empty and then jump
    var lotteryLoaded by remember { mutableStateOf(false) }
    var campsitesLoaded by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        val oldLottery = lotteryRepo.getWithId(lotteryId)
        if (oldLottery != null) {
            ownerIDs.addAll(oldLottery.ownerIDs)
            campsiteIDs.addAll(oldLottery.campsiteIDs)
            timePeriod = oldLottery.timePeriod
            deadline = oldLottery.deadline
            numWinners = oldLottery.numWinners
            entrantIDs.addAll(oldLottery.entrantIDs)
            waitlistCapacity = oldLottery.waitlistCapacity
            pendingWinnerIDs.addAll(oldLottery.pendingWinnerIDs)
            confirmedIDs.addAll(oldLottery.confirmedIDs)
            bookingDeadline = oldLottery.bookingDeadline
        }
        lotteryLoaded = true
    }

    // We need to know what campsites the user owns; get this too
    // Keep the entire object because we need names and IDs
    LaunchedEffect(Unit) {
        userCampsites.addAll(campsiteRepo.getWithUserId(currentUser.id))
        campsitesLoaded = true
    }

    LaunchedEffect(campsiteIDs.toList()) {
        try {
            val loaded = campsiteIDs
                .flatMap { id -> lotteryRepo.getWithCampsiteId(id) }
                .filter { it.id != lotteryId }
                .distinctBy { it.id }
            otherLotteries.clear()
            otherLotteries.addAll(loaded)
        } catch (e: Exception) {
            Log.e("UpdateLottery", "Failed to load other lotteries", e)
        }
    }

    // ------------------------------------------------------------------
    // UI
    // ------------------------------------------------------------------
    Column(
        modifier = Modifier
            .fillMaxSize()
            .imePadding(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Top
    ) {
        // Header
        ScreenHeader(
            navController = navController,
            title = "EDIT LOTTERY"
        )

        // Show a loading circle until the lottery and the user's campsites have loaded
        if (!lotteryLoaded || !campsitesLoaded) {
            LoadingCircle()
            return@Column
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Top
        ) {
            // White Card Container (matching ProfileScreen Box)
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(StarsColors.Surface, shape = cardShape)
                    .padding(8.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.Start
                ) {
                    // Title Header
                    Text(
                        text = "ADD A LOTTERY",
                        fontSize = 32.sp,
                        fontWeight = FontWeight.Bold,
                        color = StarsColors.OnSurface
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    if (deadline <= 0L || deadline > System.currentTimeMillis()) {

                        // ---------------- Number of winners ----------------
                        Text(
                            "NUMBER OF WINNERS",
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = StarsColors.OnSurface
                        )
                        OutlinedTextField(
                            value = if (numWinners == 0) "" else numWinners.toString(),
                            onValueChange = { newValue: String ->
                                if (newValue.isEmpty()) {
                                    numWinners = 0
                                } else {
                                    newValue.toIntOrNull()?.let { numWinners = it }
                                }
                            },
                            colors = OutlinedTextFieldDefaults.colors(
                                unfocusedContainerColor = StarsColors.OnSurface,
                                focusedContainerColor = StarsColors.OnSurface,
                                unfocusedTextColor = StarsColors.OnBackground,
                                focusedTextColor = StarsColors.OnBackground,
                                unfocusedLabelColor = StarsColors.OnBackground,
                                focusedLabelColor = StarsColors.OnBackground
                            ),
                            shape = fieldShape,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("numWinnersInput"),
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Number,
                                imeAction = ImeAction.Done
                            ),
                            keyboardActions = KeyboardActions(
                                onDone = { keyboardController?.hide() }
                            ),
                            singleLine = true
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        // ---------------- Max entrants ----------------
                        Text(
                            "MAX NUMBER OF ENTRANTS",
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = StarsColors.OnSurface
                        )
                        OutlinedTextField(
                            value = if (waitlistCapacity == 0) "" else waitlistCapacity.toString(),
                            onValueChange = { newValue: String ->
                                if (newValue.isEmpty()) {
                                    waitlistCapacity = 0
                                } else {
                                    newValue.toIntOrNull()?.let { parsed ->
                                        waitlistCapacity =
                                            if (parsed < entrantIDs.size) entrantIDs.size else parsed
                                    }
                                }
                            },
                            colors = OutlinedTextFieldDefaults.colors(
                                unfocusedContainerColor = StarsColors.OnSurface,
                                focusedContainerColor = StarsColors.OnSurface,
                                unfocusedTextColor = StarsColors.OnBackground,
                                focusedTextColor = StarsColors.OnBackground,
                                unfocusedLabelColor = StarsColors.OnBackground,
                                focusedLabelColor = StarsColors.OnBackground
                            ),
                            shape = fieldShape,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("waitlistCapacityInput"),
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Number,
                                imeAction = ImeAction.Done
                            ),
                            keyboardActions = KeyboardActions(
                                onDone = { keyboardController?.hide() }
                            ),
                            singleLine = true,
                            enabled = numWinnersReady
                        )

                        Spacer(modifier = Modifier.height(20.dp))

                        // ---------------- Entry deadline ----------------
                        Text(
                            "ENTRY DEADLINE",
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold,
                            color = StarsColors.OnSurface
                        )
                        // Picker values are midnight UTC, so format in UTC (not the device zone)
                        val formatter =
                            pickerDateFormat("yyyy-MM-dd", LocalLocale.current.platformLocale)
                        Text(
                            "Entry Deadline: ${if (deadline > 0) formatter.format(Date(deadline)) else "Not set"}",
                            color = StarsColors.OnSurface,
                            fontWeight = FontWeight.Medium
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        val datePickerState = rememberDatePickerState(
                            initialDisplayMode = DisplayMode.Input,
                            selectableDates = object : SelectableDates {
                                override fun isSelectableDate(utcTimeMillis: Long): Boolean =
                                    isValidDeadline(utcTimeMillis)
                            }
                        )

                        DatePicker(
                            state = datePickerState,
                            title = {
                                Text(
                                    text = "Select deadline date",
                                    modifier = Modifier.padding(12.dp),
                                    color = StarsColors.OnSurface,
                                    fontWeight = FontWeight.Bold
                                )
                            },
                            showModeToggle = true,
                            modifier = Modifier.fillMaxWidth(),
                            focusRequester = null,
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        // Read the current selection during composition so the
                        // button re-evaluates whenever the selection changes.
                        val pickedDeadline = datePickerState.selectedDateMillis
                        Button(
                            onClick = {
                                if (pickedDeadline != null && isValidDeadline(pickedDeadline)) {
                                    deadline = pickedDeadline
                                }
                            },
                            colors = ButtonDefaults.buttonColors(
                                StarsColors.Accent1,
                                StarsColors.OnAccent
                            ),
                            shape = buttonShape,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp),
                            enabled = waitlistCapacityReady &&
                                    pickedDeadline != null &&
                                    isValidDeadline(pickedDeadline)
                        ) {
                            Text("Set deadline date", fontSize = 18.sp)
                        }

                        Spacer(modifier = Modifier.height(20.dp))

                        // ---------------- Booking deadline ----------------
                        Text(
                            "BOOKING DEADLINE",
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold,
                            color = StarsColors.OnSurface
                        )
                        Text(
                            "Booking Deadline: ${if (bookingDeadline > 0) formatter.format(Date(bookingDeadline)) else "Not set"}",
                            color = StarsColors.OnSurface,
                            fontWeight = FontWeight.Medium
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        val datePickerStateBooking = rememberDatePickerState(
                            initialDisplayMode = DisplayMode.Input,
                            selectableDates = object : SelectableDates {
                                override fun isSelectableDate(utcTimeMillis: Long): Boolean =
                                    isValidBookingDeadline(utcTimeMillis)
                            }
                        )

                        DatePicker(
                            state = datePickerStateBooking,
                            title = {
                                Text(
                                    text = "Select booking deadline date",
                                    modifier = Modifier.padding(12.dp),
                                    color = StarsColors.OnSurface,
                                    fontWeight = FontWeight.Bold
                                )
                            },
                            showModeToggle = true,
                            modifier = Modifier.fillMaxWidth(),
                            focusRequester = null
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        val pickedBooking = datePickerStateBooking.selectedDateMillis
                        Button(
                            onClick = {
                                if (pickedBooking != null && isValidBookingDeadline(pickedBooking)) {
                                    bookingDeadline = pickedBooking
                                }
                            },
                            colors = ButtonDefaults.buttonColors(
                                StarsColors.Accent1,
                                StarsColors.OnAccent
                            ),
                            shape = buttonShape,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp),
                            enabled = deadlineReady &&
                                    pickedBooking != null &&
                                    isValidBookingDeadline(pickedBooking)
                        ) {
                            Text("Set booking deadline date", fontSize = 18.sp)
                        }

                        Spacer(modifier = Modifier.height(20.dp))

                        // ---------------- Campsites ----------------
                        Text(
                            "CAMPSITES TO INCLUDE",
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold,
                            color = StarsColors.OnSurface
                        )

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            userCampsites.forEach { item ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(56.dp)
                                        .padding(horizontal = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = item.title,
                                        fontSize = 18.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = StarsColors.OnSurface
                                    )
                                    Checkbox(
                                        checked = item.id in campsiteIDs,
                                        onCheckedChange = {
                                            if (item.id in campsiteIDs) {
                                                campsiteIDs.remove(item.id)
                                            } else {
                                                campsiteIDs.add(item.id)
                                            }
                                        },
                                        colors = CheckboxDefaults.colors(
                                            checkedColor = StarsColors.Accent1,
                                            checkmarkColor = StarsColors.OnAccent,
                                            uncheckedColor = StarsColors.OnSurface
                                        ),
                                        enabled = bookingDeadlineReady
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(20.dp))

                        // ---------------- Reservation dates ----------------
                        Text(
                            "RESERVATION DATES",
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold,
                            color = StarsColors.OnSurface
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                "Start: ${if (timePeriod.start > 0) formatter.format(Date(timePeriod.start)) else "N/A"}",
                                color = StarsColors.OnSurface,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                "End: ${if (timePeriod.end > 0) formatter.format(Date(timePeriod.end)) else "N/A"}",
                                color = StarsColors.OnSurface,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        val dateRangePickerState = rememberDateRangePickerState(
                            initialDisplayMode = DisplayMode.Picker,
                            selectableDates = object : SelectableDates {
                                override fun isSelectableDate(utcTimeMillis: Long): Boolean =
                                    isValidReservationDay(utcTimeMillis)
                            }
                        )

                        // Scaled down on narrow screens so the Saturday column isn't clipped
                        DateRangePicker(
                            state = dateRangePickerState,
                            title = {
                                Text(
                                    text = "Select reservation dates",
                                    modifier = Modifier.padding(12.dp),
                                    color = StarsColors.OnSurface,
                                    fontWeight = FontWeight.Bold
                                )
                            },
                            showModeToggle = true,
                            modifier = Modifier
                                .heightIn(max = 450.dp)
                                .scaleToFitWidth(360.dp),
                            focusRequester = null
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        val pickedStart = dateRangePickerState.selectedStartDateMillis
                        val pickedEnd = dateRangePickerState.selectedEndDateMillis
                        Button(
                            onClick = {
                                if (pickedStart != null && pickedEnd != null &&
                                    isValidReservationRange(pickedStart, pickedEnd)
                                ) {
                                    timePeriod = EpochRange(pickedStart, pickedEnd)
                                }
                            },
                            colors = ButtonDefaults.buttonColors(
                                StarsColors.Accent1,
                                StarsColors.OnAccent
                            ),
                            shape = buttonShape,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp),
                            enabled = campsiteIDsReady &&
                                    pickedStart != null && pickedEnd != null &&
                                    isValidReservationRange(pickedStart, pickedEnd)
                        ) {
                            Text("Set reservation dates", fontSize = 18.sp)
                        }

                        Spacer(modifier = Modifier.height(24.dp))

                        // ---------------- Submission ----------------
                        /*
                        function created from claude prompt: "fix numbers start at this new list. Fix 1."
                        claude opus 5.5 2026-11-29
                        https://claude.ai/code/cshk_01V7kgqrBGU1Kmunw7sHP8m4BmNPwQGWcbBsx2o5ZFaa6i
                         */
                        Button(
                            onClick = { submitting = true; scope.launch {
                                // Only the owner-editable fields are written for an existing
                                // lottery, so entrants who joined meanwhile are kept
                                val saved = try { lotteryRepo.updateSettings(
                                    Lottery(
                                        id = lotteryId,
                                        ownerIDs = if (ownerIDs.isEmpty()) {
                                            listOf(currentUser.id)
                                        } else {
                                            ownerIDs
                                        },
                                        campsiteIDs = campsiteIDs,
                                        timePeriod = timePeriod,
                                        deadline = deadline,
                                        numWinners = numWinners,
                                        entrantIDs = entrantIDs,
                                        waitlistCapacity = waitlistCapacity,
                                        pendingWinnerIDs = pendingWinnerIDs,
                                        confirmedIDs = confirmedIDs,
                                        bookingDeadline = bookingDeadline
                                    )
                                ) } catch (e: Exception) {
                                    Log.e("Lottery Update Submission", "Save failed", e)
                                    false
                                }
                                if (saved) {
                                    Log.d("Lottery Update Submission", "Lottery $lotteryId Uploaded")
                                } else {
                                    Toast.makeText(
                                        context,
                                        "Couldn't save: the lottery has closed or there was an error",
                                        Toast.LENGTH_LONG
                                    ).show()
                                }
                                navController.popBackStack()
                            } },
                            colors = ButtonDefaults.buttonColors(
                                StarsColors.Accent1,
                                StarsColors.OnAccent
                            ),
                            shape = buttonShape,
                            modifier = Modifier
                                .fillMaxWidth()
                                .size(height = 50.dp, width = 300.dp)
                                .testTag("submitLottery"),
                            // timePeriodReady already implies every earlier step is ready
                            enabled = timePeriodReady && !submitting
                        ) {
                            Text("Submit", fontSize = 22.sp, fontWeight = FontWeight.Bold)
                        }
                    } else {
                        Text(
                            text = "Sorry, this lottery has already finished and can no longer be edited.",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = StarsColors.OnSurface
                        )
                    }
                }
            }
        }
    }
}