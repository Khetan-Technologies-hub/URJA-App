package com.khetantechnologies.urja.navigation

import com.khetantechnologies.urja.model.UrjaRoute

/**
 * `urja://` deep links (ticket #80): turns link text into a typed [UrjaRoute] and back.
 *
 * | URI                              | Route                     |
 * |----------------------------------|---------------------------|
 * | `urja://home`                    | [UrjaRoute.Hub]           |
 * | `urja://schedule`                | [UrjaRoute.Schedule]      |
 * | `urja://live`                    | [UrjaRoute.Live]          |
 * | `urja://rewards`                 | [UrjaRoute.Rewards]       |
 * | `urja://profile`                 | [UrjaRoute.Profile]       |
 * | `urja://match/{matchId}`         | [UrjaRoute.MatchDetail]   |
 * | `urja://match/{matchId}/stream`  | [UrjaRoute.LiveStream]    |
 * | `urja://match/{matchId}/predict` | [UrjaRoute.PredictMatch]  |
 * | `urja://match/{matchId}/check-in`| [UrjaRoute.VenueCheckIn]  |
 * | `urja://venue/{venueId}`         | [UrjaRoute.VenueDetail]   |
 * | `urja://sport/{sportId}`         | [UrjaRoute.SportDetail]   |
 * | `urja://legend/{legendId}`       | [UrjaRoute.LegendDetail]  |
 *
 * The scheme and path words are matched case-insensitively; IDs are kept as written and must match
 * `[A-Za-z0-9_-]{1,64}`. One trailing `/` is allowed, and any `?query` or `#fragment` is ignored.
 * Anything else — an unknown path, a bad ID, an extra segment or another scheme — is not a link.
 */
object UrjaDeepLink {
    const val SCHEME = "urja"

    private const val PREFIX = "$SCHEME://"
    private val ID = Regex("[A-Za-z0-9_-]{1,64}")

    /** The route [uri] points to, or null when it is not a valid `urja://` link. */
    fun parse(uri: String): UrjaRoute? {
        val trimmed = uri.trim()
        if (!trimmed.startsWith(PREFIX, ignoreCase = true)) return null
        var rest = trimmed.substring(PREFIX.length).substringBefore('#').substringBefore('?')
        if (rest.endsWith('/')) rest = rest.dropLast(1)
        if (rest.isEmpty()) return null
        val parts = rest.split('/')
        val head = parts[0].lowercase()
        return when (parts.size) {
            1 -> when (head) {
                "home" -> UrjaRoute.Hub
                "schedule" -> UrjaRoute.Schedule
                "live" -> UrjaRoute.Live
                "rewards" -> UrjaRoute.Rewards
                "profile" -> UrjaRoute.Profile
                else -> null
            }
            2 -> {
                val id = parts[1].takeIf { ID.matches(it) } ?: return null
                when (head) {
                    "match" -> UrjaRoute.MatchDetail(id)
                    "venue" -> UrjaRoute.VenueDetail(id)
                    "sport" -> UrjaRoute.SportDetail(id)
                    "legend" -> UrjaRoute.LegendDetail(id)
                    else -> null
                }
            }
            3 -> {
                if (head != "match") return null
                val id = parts[1].takeIf { ID.matches(it) } ?: return null
                when (parts[2].lowercase()) {
                    "stream" -> UrjaRoute.LiveStream(id)
                    "predict" -> UrjaRoute.PredictMatch(id)
                    "check-in" -> UrjaRoute.VenueCheckIn(id)
                    else -> null
                }
            }
            else -> null
        }
    }

    /** The link for [route], or null when the route can't be linked or its ID is invalid. */
    fun format(route: UrjaRoute): String? {
        val path = when (route) {
            UrjaRoute.Hub -> "home"
            UrjaRoute.Schedule -> "schedule"
            UrjaRoute.Live -> "live"
            UrjaRoute.Rewards -> "rewards"
            UrjaRoute.Profile -> "profile"
            is UrjaRoute.MatchDetail -> withId("match", route.matchId)
            is UrjaRoute.LiveStream -> withId("match", route.matchId, "stream")
            is UrjaRoute.PredictMatch -> withId("match", route.matchId, "predict")
            is UrjaRoute.VenueCheckIn -> withId("match", route.matchId, "check-in")
            is UrjaRoute.VenueDetail -> withId("venue", route.venueId)
            is UrjaRoute.SportDetail -> withId("sport", route.sportId)
            is UrjaRoute.LegendDetail -> withId("legend", route.legendId)
            UrjaRoute.Intro,
            UrjaRoute.Welcome,
            UrjaRoute.ProfileEdit,
            is UrjaRoute.EraDetail,
            is UrjaRoute.Sheet,
            -> null
        } ?: return null
        return PREFIX + path
    }

    /** The link a notification about [matchId] opens. Parsed like any other link. */
    fun forNotificationMatch(matchId: String): String = "${PREFIX}match/$matchId"

    private fun withId(head: String, id: String, tail: String? = null): String? {
        if (!ID.matches(id)) return null
        return if (tail == null) "$head/$id" else "$head/$id/$tail"
    }
}
