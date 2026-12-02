package com.khetantechnologies.urja.data

import com.khetantechnologies.urja.model.UserProfile

/**
 * Persists an athlete's profile document so it is fetched again on the next sign-in,
 * reinstall or device. Name and email are owned by Google; the athlete only fills the
 * academic and contact details.
 */
interface ProfileRepository {
    /**
     * Saves the profile. Returns a failure when the backend could not be reached, so the
     * caller can keep the athlete on the form instead of pretending the save succeeded.
     */
    suspend fun saveProfile(profile: UserProfile): Result<Unit>
}
