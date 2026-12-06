package com.khetantechnologies.urja.model

/**
 * The five destinations of the URJA'27 shell — `Home · Schedule · Live · Rewards · Profile`,
 * exactly as the mockup's bottom bar orders them.
 */
enum class FestTab(val label: String, val route: UrjaRoute) {
    HOME("Home", UrjaRoute.Hub),
    SCHEDULE("Schedule", UrjaRoute.Schedule),
    LIVE("Live", UrjaRoute.Live),
    REWARDS("Rewards", UrjaRoute.Rewards),
    PROFILE("Profile", UrjaRoute.Profile),
    ;

    companion object {
        fun of(route: UrjaRoute): FestTab = entries.firstOrNull { it.route == route } ?: HOME
    }
}

/** The three overlay surfaces the file ships. Opened through [UrjaRoute.Sheet]. */
enum class FestModal { OFFLINE_VERIFICATION, NOTIFICATIONS, TICKET_STUB }
