package com.khetantechnologies.urja

import com.khetantechnologies.urja.data.newAthleteName
import kotlin.test.Test
import kotlin.test.assertEquals

class NewAthleteNameTest {
    private val cached = """{"id":"u1","name":"Asha Rao","email":"","college":"","rollNumber":"","sportsOfInterest":["Cricket"],"passCode":"X"}"""

    @Test
    fun appleNameWins() =
        assertEquals("Ravi K", newAthleteName("Ravi K", cached, "u1", "D", "e@x.com"))

    @Test
    fun aRetryAfterAFailedWriteReusesTheSavedAppleName() =
        assertEquals("Asha Rao", newAthleteName(null, cached, "u1", null, "relay123@privaterelay.appleid.com"))

    @Test
    fun anotherAthletesCachedNameIsIgnored() =
        assertEquals("relay123", newAthleteName(null, cached, "u2", null, "relay123@privaterelay.appleid.com"))

    @Test
    fun fallsBackToAthlete() = assertEquals("Athlete", newAthleteName(null, null, "u1", null, null))
}
