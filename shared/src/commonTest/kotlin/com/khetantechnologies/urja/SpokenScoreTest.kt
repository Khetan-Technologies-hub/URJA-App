package com.khetantechnologies.urja

import com.khetantechnologies.urja.util.SpokenScore
import kotlin.test.Test
import kotlin.test.assertEquals

/** #128: scores are read the way they're said. */
class SpokenScoreTest {
    @Test
    fun cricketScoresReadAsRunsForWickets() {
        assertEquals("164 for 4", SpokenScore.of("164/4"))
        assertEquals("164 for 4", SpokenScore.of(" 164 / 4 "))
        assertEquals("164 for 4 (18.2 ov)", SpokenScore.of("164/4 (18.2 ov)"))
    }

    @Test
    fun otherScoresReadAsWritten() {
        assertEquals("31", SpokenScore.of("31"))
        assertEquals("—", SpokenScore.of("—"))
        assertEquals("3 (2)", SpokenScore.of("3 (2)"))
    }

    @Test
    fun bothSidesReadTogether() {
        assertEquals("164 for 4, 138 for 6", SpokenScore.pair("164/4", "138/6"))
        assertEquals(
            "TIET Patiala 164 for 4, PEC Chandigarh 138 for 6",
            SpokenScore.match("TIET Patiala", "164/4", "PEC Chandigarh", "138/6"),
        )
        assertEquals("31, 28", SpokenScore.pair("31", "28"))
    }
}
