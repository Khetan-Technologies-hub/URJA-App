package com.khetantechnologies.urja.data

/** Every message the athlete can see while deleting their account, in one place. */
object AccountDeletionStrings {
    const val OWNER = "Organiser owner accounts can't be deleted in the app — contact the URJA team."
    const val REAUTH = "For your security, sign in again when asked, then retry the deletion."
    const val NETWORK = "No Internet. Check your connection and try again."
    const val CANCELLED = "Deletion cancelled. Your account was not deleted."
    const val WRONG_ACCOUNT = "That is a different account. Sign in with the account you want to delete."
    const val NO_CODE = "Apple did not confirm the sign-in. Please try again."
    const val GENERIC = "Couldn't delete your account. Please try again."
    const val DONE = "Your account and data were deleted."
    const val UNAVAILABLE = "Account deletion isn't available for the demo pass."
}

/**
 * Maps a `deleteAccount` callable failure. [code] is the Functions error code name,
 * [details] the error's `details` map as the platform SDK hands it over.
 */
fun deleteAccountMessageFrom(code: String, details: Any?): String {
    return when ((details as? Map<*, *>)?.get("reason") as? String) {
        "REAUTH_REQUIRED" -> AccountDeletionStrings.REAUTH
        "OWNER_CANNOT_DELETE" -> AccountDeletionStrings.OWNER
        else -> when (code) {
            "UNAVAILABLE", "DEADLINE_EXCEEDED" -> AccountDeletionStrings.NETWORK
            else -> AccountDeletionStrings.GENERIC
        }
    }
}
