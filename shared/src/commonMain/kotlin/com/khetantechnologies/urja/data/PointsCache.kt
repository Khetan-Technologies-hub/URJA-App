package com.khetantechnologies.urja.data

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * The last points a signed-in athlete received (ledger, leaderboards, config), kept on this
 * device. The balance then shows at once on the next launch while the server is asked again,
 * and stays, labelled with when it was saved, when there is no connection. Saved per account.
 */
@Serializable
data class CachedPoints(
    val uid: String,
    val savedAtMillis: Long,
    val ledger: PointLedgerDto,
    val boards: LeaderboardsDto? = null,
    val config: PointsConfigDto? = null,
)

interface PointsCache {
    fun read(uid: String): CachedPoints?
    fun write(points: CachedPoints)

    /** Forgets everything saved, e.g. after the account is deleted. */
    fun clear() {}
}

/** Keeps nothing: the demo athlete and tests that don't need a cache. */
object NoPointsCache : PointsCache {
    override fun read(uid: String): CachedPoints? = null
    override fun write(points: CachedPoints) {}
}

/** Stores one JSON string through the platform's key-value store. */
class TextPointsCache(
    private val readText: () -> String?,
    private val writeText: (String) -> Unit,
) : PointsCache {
    private val json = Json { ignoreUnknownKeys = true }

    override fun read(uid: String): CachedPoints? =
        readText()
            ?.let { runCatching { json.decodeFromString(CachedPoints.serializer(), it) }.getOrNull() }
            ?.takeIf { it.uid == uid }

    override fun write(points: CachedPoints) {
        runCatching { writeText(json.encodeToString(CachedPoints.serializer(), points)) }
    }

    override fun clear() {
        runCatching { writeText("") }
    }
}

/** The platform's points cache: SharedPreferences on Android, NSUserDefaults on iOS. */
expect fun platformPointsCache(): PointsCache
