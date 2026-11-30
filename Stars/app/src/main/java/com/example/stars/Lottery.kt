/*
Contains a data class with information about a lottery
 */
package com.example.stars


/**
 * one lottery instant that stores all associated information with that lottery
 *
 * @param id The unique ID of the lottery
 * @param ownerIDs The ID's of all the owners who have accepted the invite to join the lottery and the creator
 * @param campsiteIDs The list of campsites available for booking in the lottery
 * @param timePeriod The available dates for booking a campsite
 * @param deadline The deadline for registering in the lottery
 * @param numWinners The number of people who can win the lottery
 * @param entrantIDs The list of people who have entered the lottery
 * @param waitlistCapacity The number of people who can enter the lottery
 * @param pendingWinnerIDs The list of people who have been drawn as winners but have not accepted yet
 * @param confirmedIDs The list of people who have booked dates to use a campsite
 * @param bookingDeadline The end time of a users ability to book a campsite
 */
data class Lottery (
    override val id: String = "",
    val ownerIDs: List<String> = emptyList(),
    var campsiteIDs: List<String> = emptyList(),
    val timePeriod: EpochRange = EpochRange(),
    val deadline: Long = (-1).toLong(),
    val numWinners: Int = 0,
    var entrantIDs: List<String> = emptyList(),
    val waitlistCapacity: Int = 0,
    val pendingWinnerIDs: List<String> = emptyList(),
    val confirmedIDs: List<String> = emptyList(),
    val bookingDeadline: Long = (-1).toLong()
): UniqueIdentifier