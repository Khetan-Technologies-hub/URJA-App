package com.khetantechnologies.urja.data

import kotlinx.serialization.Serializable

/** Body of the `deleteAccount` callable; `dryRun` only runs the owner check and deletes nothing. */
@Serializable
data class DeleteAccountRequest(val dryRun: Boolean = false)

/** Every message the athlete can see while deleting their account, in one place. */
object AccountDeletionStrings {
    const val OWNER = "Organiser owner accounts can't be deleted in the app — contact the URJA team."
    const val REAUTH = "For your security, sign in again when asked, then retry the deletion."
    const val NETWORK = "No Internet. Check your connection and try again."
    const val CANCELLED = "Deletion cancelled. Your account was not deleted."
    const val WRONG_ACCOUNT = "That is a different account. Sign in with the account you want to delete."
    const val NO_CODE = "Apple did not confirm the sign-in. Please try again."
    const val UNCONFIRMED = "We couldn't confirm whether your account was deleted. Check your connection and reopen the app."
    const val REVOKED = "We couldn't finish deleting your account. Sign in again and retry."
    const val FINISHING = "Finishing account deletion…"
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

/**
 * True when the server definitely refused, so nothing was deleted and writes may resume.
 * Any other failure of the callable (timeout, unavailable, internal, unknown) is ambiguous.
 */
fun isDefiniteRefusal(code: String, details: Any?): Boolean =
    code == "UNAUTHENTICATED" || (code == "FAILED_PRECONDITION" && (details as? Map<*, *>)?.get("reason") is String)

/** What to do after an ambiguous failure, once the account has been re-read. */
sealed interface DeletionVerdict {
    /** The account is gone: run the success cleanup. */
    data object Deleted : DeletionVerdict

    /** The account still exists: nothing was deleted, writes may resume, offer a retry. */
    data class Retry(val message: String) : DeletionVerdict

    /**
     * The server revoked this session (it does so before deleting) but the account still exists
     * or was only partly deleted: sign out on this device and ask the athlete to retry. Not a success.
     */
    data class RevokedSession(val message: String) : DeletionVerdict

    /** Couldn't tell (e.g. offline): keep writes blocked until the next launch settles it. */
    data class Unconfirmed(val message: String) : DeletionVerdict
}

private val REVOKED_CODES = listOf("token-expired", "invalid-user-token", "user-disabled")

/** Thrown when deletion ended with the session revoked: the store signs out locally, with this message. */
class SessionRevokedException(message: String, cause: Throwable? = null) : IllegalStateException(message, cause)

/**
 * [reloadError] is null when `reload()` worked, so the account exists. Only user-not-found proves
 * the account is gone; expired or invalid tokens also happen after a partial failure, because the
 * server revokes refresh tokens before it deletes.
 */
fun verdictAfterReload(reloadError: Throwable?): DeletionVerdict {
    if (reloadError == null) return DeletionVerdict.Retry(AccountDeletionStrings.GENERIC)
    var current: Throwable? = reloadError
    var revoked = false
    while (current != null) {
        val text = (current.message.orEmpty() + " " + (current::class.simpleName ?: "")).lowercase().replace('_', '-')
        if (text.contains("user-not-found")) return DeletionVerdict.Deleted
        if (REVOKED_CODES.any { text.contains(it) }) revoked = true
        current = current.cause
    }
    return if (revoked) DeletionVerdict.RevokedSession(AccountDeletionStrings.REVOKED)
    else DeletionVerdict.Unconfirmed(AccountDeletionStrings.UNCONFIRMED)
}

/** The athlete must type the word DELETE (any case, surrounding spaces ignored) before the final step. */
fun isDeleteConfirmed(typed: String): Boolean = typed.trim().equals("DELETE", ignoreCase = true)
