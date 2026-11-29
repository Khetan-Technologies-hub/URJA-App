package com.khetantechnologies.urja.model

import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin

const val DRONE_SCOUT_BONUS_ID = "drone_aerial_scout"
const val DRONE_SCOUT_BONUS_POINTS = 40

/**
 * Real-world City FPV time-evolution milestone along URJA 2027's forward-flying
 * one-point-perspective avenue transformation (3000 BCE -> 1950-1983 -> 2000-2015 ->
 * 2018-2024 -> 2027 Smart City -> TIET Patiala Night Skyline).
 */
data class DroneMilestone(
    val id: String,
    val eraTag: String,
    val shortLabel: String,
    val locationTitle: String,
    val yearRange: String,
    val sportsLabel: String,
    val techEvolution: String,
    val telemetryMetric: String,
    val gpsLabel: String,
    /** Normalized time-evolution position along the City FPV journey (0f = 3000 BCE, 1f = Patiala Finale). */
    val flightProgress: Float,
    /** Horizontal anchor fraction (0.25..0.75) where the live AR target hovers down the avenue. */
    val beaconAnchorX: Float,
    val accentHex: Long,
    val scannable: Boolean = true,
)

object DroneJourneyCatalog {
    /** Progress threshold where the 5 forward-flying city eras transition into the Patiala Night Skyline finale. */
    const val CITY_EVOLUTION_END: Float = 0.925f

    val milestones: List<DroneMilestone> = listOf(
        DroneMilestone(
            id = "ancient_avenue",
            eraTag = "01 · AADI  •  ANCIENT AVENUE",
            shortLabel = "3000 BCE",
            locationTitle = "Ancient City Akhada",
            yearRange = "3000 BCE",
            sportsLabel = "Kushti Wrestling & Kabaddi",
            techEvolution = "Sandstone Colonnades • Torchlit Mud Arena • Barefoot Mastery",
            telemetryMetric = "ERA 01  •  CLAY AKHADA  •  TORCHLIT COURTYARD",
            gpsLabel = "30.33°N  •  ANCIENT AVENUE",
            flightProgress = 0.08f,
            beaconAnchorX = 0.50f,
            accentHex = 0xFFFFB248,
        ),
        DroneMilestone(
            id = "heritage_avenue",
            eraTag = "02 · VIRASAT  •  HERITAGE AVENUE",
            shortLabel = "1950s",
            locationTitle = "Heritage Town Maidan",
            yearRange = "1950–1983",
            sportsLabel = "Field Hockey & Cricket",
            techEvolution = "Brick Verandas • Mowed Grass Maidan • Wooden Scoreboard Pavilion",
            telemetryMetric = "ERA 02  •  NATURAL TURF  •  1983 GOLDEN LEGACY",
            gpsLabel = "28.61°N  •  HERITAGE MAIDAN",
            flightProgress = 0.27f,
            beaconAnchorX = 0.48f,
            accentHex = 0xFFF6D268,
        ),
        DroneMilestone(
            id = "metro_streets",
            eraTag = "URBAN PULSE  •  STREET CANYON",
            shortLabel = "2000s",
            locationTitle = "Metro City Streets",
            yearRange = "2000–2015",
            sportsLabel = "Street Cricket • Urban Futsal • Hoops",
            techEvolution = "Twilight Apartment Canyon • Floodlit Turf Cages • Gully Courts",
            telemetryMetric = "ERA 03  •  FLOODLIT CAGES  •  METRO DUSK PULSE",
            gpsLabel = "19.07°N  •  METRO AVENUE",
            flightProgress = 0.46f,
            beaconAnchorX = 0.52f,
            accentHex = 0xFFFF9248,
        ),
        DroneMilestone(
            id = "olympic_boulevard",
            eraTag = "03 · UDAAN  •  STADIUM BOULEVARD",
            shortLabel = "2022",
            locationTitle = "Olympic City Arena",
            yearRange = "2018–2024",
            sportsLabel = "8-Lane Sprint Track & Night Arena",
            techEvolution = "Cantilevered Stadium Roofs • 4K Spider-Cam • Hawk-Eye Tracking",
            telemetryMetric = "ERA 04  •  HAWK-EYE AR  •  4K SPIDER-CAM LIVE",
            gpsLabel = "28.58°N  •  STADIUM BOULEVARD",
            flightProgress = 0.65f,
            beaconAnchorX = 0.50f,
            accentHex = 0xFF48E0FF,
        ),
        DroneMilestone(
            id = "smart_city_2027",
            eraTag = "04 · VIJAY  •  2027 SMART CITY",
            shortLabel = "2027",
            locationTitle = "Smart City Boulevard",
            yearRange = "2027",
            sportsLabel = "Smart-Glass Track & Holo Courts",
            techEvolution = "Neon City Arches • Autonomous Camera Drones • AI Biometrics",
            telemetryMetric = "ERA 05  •  AI BIOMETRICS 98.4%  •  SWARM CAMS",
            gpsLabel = "30.35°N  •  SMART BOULEVARD",
            flightProgress = 0.84f,
            beaconAnchorX = 0.50f,
            accentHex = 0xFFFF9A2A,
        ),
        DroneMilestone(
            id = "tiet_campus_finale",
            eraTag = "URJA 2027  •  TIET PATIALA",
            shortLabel = "URJA",
            locationTitle = "TIET Patiala Arena",
            yearRange = "FEB 19–21, 2027",
            sportsLabel = "City FPV • Evolution of Sports",
            techEvolution = "Four Eras. One National Sports-Tech Arena.",
            telemetryMetric = "SKYLINE LOCK  •  READY FOR URJA 2027",
            gpsLabel = "30.354°N  •  TIET PATIALA",
            flightProgress = 0.99f,
            beaconAnchorX = 0.50f,
            accentHex = 0xFFFF8A1F,
            scannable = false,
        ),
    )

    val scannableMilestones: List<DroneMilestone> = milestones.filter { it.scannable }

    /** Resolves which City FPV era index (0..5) is currently active along [0f..1f]. */
    fun resolveEraIndex(progress: Float): Int {
        val p = progress.coerceIn(0f, 1f)
        if (p >= CITY_EVOLUTION_END) return 5
        val seg = (p / CITY_EVOLUTION_END) * 5f
        return seg.toInt().coerceIn(0, 4)
    }

    fun resolveActiveMilestone(progress: Float): DroneMilestone {
        val idx = resolveEraIndex(progress)
        return milestones.getOrElse(idx) { milestones.first() }
    }

    /**
     * Smoothly rolls the live City FPV time-evolution chronometer year from 3000 BCE -> 2027,
     * tightly synchronized to each of the 5 street-level era corridors & their vanishing-point morphs.
     */
    fun formatChronometerYear(progress: Float): String {
        val p = progress.coerceIn(0f, 1f)
        if (p >= CITY_EVOLUTION_END) return "2027"
        val cityP = (p / CITY_EVOLUTION_END).coerceIn(0f, 1f)
        return when {
            cityP < 0.142f -> {
                val u = cityP / 0.142f
                "${(3000f - u * 1500f).roundToInt()} BCE"
            }
            cityP < 0.174f -> {
                val u = (cityP - 0.142f) / 0.032f
                "${(1500f - u * 1490f).roundToInt().coerceAtLeast(10)} BCE"
            }
            cityP < 0.200f -> {
                val u = (cityP - 0.174f) / 0.026f
                "${(1925f + u * 25f).roundToInt()}"
            }
            cityP < 0.342f -> {
                val u = (cityP - 0.200f) / 0.142f
                "${(1950f + u * 33f).roundToInt()}"
            }
            cityP < 0.400f -> {
                val u = (cityP - 0.342f) / 0.058f
                "${(1983f + u * 17f).roundToInt()}"
            }
            cityP < 0.542f -> {
                val u = (cityP - 0.400f) / 0.142f
                "${(2000f + u * 15f).roundToInt()}"
            }
            cityP < 0.600f -> {
                val u = (cityP - 0.542f) / 0.058f
                "${(2015f + u * 3f).roundToInt()}"
            }
            cityP < 0.742f -> {
                val u = (cityP - 0.600f) / 0.142f
                "${(2018f + u * 6f).roundToInt()}"
            }
            cityP < 0.800f -> {
                val u = (cityP - 0.742f) / 0.058f
                "${(2024f + u * 1f).roundToInt()}"
            }
            else -> {
                val u = (cityP - 0.800f) / 0.200f
                "${(2025f + u * 2f).roundToInt()}"
            }
        }
    }

    /** Street-level City FPV altitude (low 6–28m down the avenues, climbing to 118m over Patiala skyline). */
    fun computeAltitudeMeters(progress: Float, hyperFov: Boolean): Int {
        val p = progress.coerceIn(0f, 1f)
        if (p >= CITY_EVOLUTION_END) {
            val u = ((p - CITY_EVOLUTION_END) / (1f - CITY_EVOLUTION_END)).coerceIn(0f, 1f)
            return (34f + 84f * u).roundToInt()
        }
        val base = 9f + 9f * (0.5f + 0.5f * sin(p * 11.5f)) + 11f * p
        val lensOffset = if (hyperFov) -3f else 0f
        return (base + lensOffset).roundToInt().coerceIn(5, 130)
    }

    fun computeSpeedKmh(progress: Float, isPaused: Boolean, turboBoost: Boolean): Int {
        if (isPaused) return 0
        val p = progress.coerceIn(0f, 1f)
        if (p >= 0.96f) return 22
        val cruise = 94f + 128f * p
        val mult = if (turboBoost) 1.65f else 1.0f
        return (cruise * mult).roundToInt().coerceIn(0, 340)
    }

    fun computeCompassHeading(steerNormalized: Float): Int {
        val raw = (360 + (steerNormalized.coerceIn(-1f, 1f) * 24f).roundToInt()) % 360
        return if (raw < 0) raw + 360 else raw
    }

    fun nearestMilestoneDistance(progress: Float, milestone: DroneMilestone): Float =
        abs(milestone.flightProgress - progress.coerceIn(0f, 1f))
}
