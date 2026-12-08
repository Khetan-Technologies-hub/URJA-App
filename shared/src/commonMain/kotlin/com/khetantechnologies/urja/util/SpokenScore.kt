package com.khetantechnologies.urja.util

/**
 * Scores the way they're said, for screen readers (#128). The visible text never changes.
 *
 * - A cricket score "164/4" is read "164 for 4" instead of "164 slash 4".
 * - Anything else ("31", "2", "—", "3 (2)") is read as written.
 * - The pattern is applied wherever it appears, so a score with extra detail ("164/4 (18.2 ov)")
 *   still reads naturally, whatever format the backend sends.
 */
object SpokenScore {
    private val runsForWickets = Regex("""(\d+)\s*/\s*(\d+)""")

    /** One side's score: "164/4" → "164 for 4". */
    fun of(score: String): String = runsForWickets.replace(score.trim()) { "${it.groupValues[1]} for ${it.groupValues[2]}" }

    /** Both sides, each named before its score: "TIET Patiala 164 for 4, PEC Chandigarh 138 for 6". */
    fun match(teamA: String, scoreA: String, teamB: String, scoreB: String): String =
        "$teamA ${of(scoreA)}, $teamB ${of(scoreB)}"

    /** Both scores without names: "164 for 4, 138 for 6". */
    fun pair(scoreA: String, scoreB: String): String = "${of(scoreA)}, ${of(scoreB)}"
}
