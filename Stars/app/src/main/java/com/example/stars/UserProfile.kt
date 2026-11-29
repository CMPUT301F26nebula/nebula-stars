/*
Contains classes underpinning the user profile, including their permissions and account settings

TODO: Add and implement data class for account settings
 */
package com.example.stars

/**
 * The possible permission levels a user can have
 *
 * Higher constant ordinals correspond to extending permission levels,
 * e.g. a user with permission level ADMIN is assumed to also have permission level OWNER
 */
enum class UserPermission {
    ENTRANT, OWNER, ADMIN
}
/**
 * A profile for a user registered to the app
 *
 * @param id the unique ID of the user
 * @param name the user's human-readable name
 * @param email the user's email address
 * @param phone the user's phone number currently stored as a string
 * @param reservationIds the user's associated reservations
 * @param banned true if the user is banned from being an owner
 * @param permission the app permission level for the user
 * @param notifs true if the user has notifications enabled, false otherwise
 * @param firebaseId the user's cloud firebase messaging ID
 * @param profilePic the users selected profile picture
 * @param theme name of the theme the user has selected
 * @param customColor the colour picked for the Custom theme, as an ARGB number
 * @param customLight true if the Custom theme uses a light background
 * @param fontScale the user's text size, 1.0 is normal
 */
data class UserProfile(
    override val id: String = "",
    var name: String = "",
    var email: String = "",
    var phone: String = "",
    val reservationIds: List<String> = emptyList(),
    var banned: Boolean = false,
    var permission: UserPermission = UserPermission.ENTRANT,
    var notifs: Boolean = false,
    var firebaseId: String = "",
    var profilePic: String = "",
    var theme: String = "Legacy",
    var customColor: Long = 0xFF3D6FA8,
    var customLight: Boolean = false,
    var fontScale: Double = 1.0
): UniqueIdentifier
