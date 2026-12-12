package com.khetantechnologies.urja.data

import com.khetantechnologies.urja.model.FestMatch
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * The last fixtures a signed-in athlete received, kept on this device. They show at once on the
 * next launch while the server is asked again, and stay on screen, labelled with when they were
 * saved, when there is no connection. Saved per account: another account never sees them.
 */
@Serializable
data class CachedFixtures(val uid: String, val savedAtMillis: Long, val matches: List<FestMatch>)

interface FixtureCache {
    fun read(uid: String): CachedFixtures?
    fun write(fixtures: CachedFixtures)

    /** Forgets everything saved, e.g. after the account is deleted. */
    fun clear() {}
}

/** Keeps nothing: the demo athlete and tests that don't need a cache. */
object NoFixtureCache : FixtureCache {
    override fun read(uid: String): CachedFixtures? = null
    override fun write(fixtures: CachedFixtures) {}
}

/** Stores one JSON string through the platform's key-value store. */
class TextFixtureCache(
    private val readText: () -> String?,
    private val writeText: (String) -> Unit,
) : FixtureCache {
    private val json = Json { ignoreUnknownKeys = true }

    override fun read(uid: String): CachedFixtures? =
        readText()
            ?.let { runCatching { json.decodeFromString(CachedFixtures.serializer(), it) }.getOrNull() }
            ?.takeIf { it.uid == uid }

    override fun write(fixtures: CachedFixtures) {
        runCatching { writeText(json.encodeToString(CachedFixtures.serializer(), fixtures)) }
    }

    override fun clear() {
        runCatching { writeText("") }
    }
}

/** The platform's fixture cache: SharedPreferences on Android, NSUserDefaults on iOS. */
expect fun platformFixtureCache(): FixtureCache
