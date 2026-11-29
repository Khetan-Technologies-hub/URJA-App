package com.khetantechnologies.urja.model

import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin

const val DRONE_SCOUT_BONUS_ID = "drone_aerial_scout"
const val DRONE_SCOUT_BONUS_POINTS = 40

/**
 * Real-world aerial sports & technology evolution milestone along URJA 2027's
 * seamless continuous travelling drone corridor (Village -> Town -> City -> Stadium -> 2027 -> Patiala Campus).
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
    /** Normalized position along the continuous 6-tile world corridor (0f = bottom start, 1f = top finale). */
    val flightProgress: Float,
    /** Horizontal anchor fraction (0.25..0.75) where the live AR beacon hovers over the real-world sport. */
    val beaconAnchorX: Float,
    val accentHex: Long,
    val scannable: Boolean = true,
)

object DroneJourneyCatalog {
    val milestones: List<DroneMilestone> = listOf(
        DroneMilestone(
            id = "village_akhada",
            eraTag = "01 · AADI  •  RURAL ROOTS",
            shortLabel = "Village",
            locationTitle = "Village Akhada",
            yearRange = "3000 BCE",
            sportsLabel = "Kushti Wrestling & Kabaddi",
            techEvolution = "Mud Akhada • Barefoot Agility • Community Torchlight",
            telemetryMetric = "SURFACE: RED CLAY  •  CROWD RING: 360°",
            gpsLabel = "30.33°N  •  PUNJAB VILLAGE",
            flightProgress = 0.06f,
            beaconAnchorX = 0.56f,
            accentHex = 0xFFFFB248,
        ),
        DroneMilestone(
            id = "town_maidan",
            eraTag = "02 · VIRASAT  •  HERITAGE GROUNDS",
            shortLabel = "Town",
            locationTitle = "Town Maidans",
            yearRange = "1928–1983",
            sportsLabel = "Field Hockey & Cricket",
            techEvolution = "Mowed Grass Turf • Heritage Pavilion • Manual Scoreboard",
            telemetryMetric = "TURF: NATURAL GRASS  •  LEGACY: 1983 GOLD",
            gpsLabel = "28.61°N  •  TOWN MAIDAN",
            flightProgress = 0.25f,
            beaconAnchorX = 0.44f,
            accentHex = 0xFFF6D268,
        ),
        DroneMilestone(
            id = "city_rooftops",
            eraTag = "URBAN PULSE  •  STREETS TO SKYLINE",
            shortLabel = "City",
            locationTitle = "City Rooftops & Gullys",
            yearRange = "1990s–2010s",
            sportsLabel = "Rooftop Futsal • Street Hoops • Gully Cricket",
            techEvolution = "Floodlit Modular Turf Cages • Night Urban Courts",
            telemetryMetric = "COURTS: ROOFTOP LED  •  TRAFFIC: DUSK PULSE",
            gpsLabel = "19.07°N  •  METRO ROOFTOPS",
            flightProgress = 0.46f,
            beaconAnchorX = 0.52f,
            accentHex = 0xFFFF9248,
        ),
        DroneMilestone(
            id = "olympic_stadium",
            eraTag = "03 · UDAAN  •  MODERN ARENA",
            shortLabel = "Stadium",
            locationTitle = "Olympic Stadium",
            yearRange = "2008–2024",
            sportsLabel = "8-Lane Athletics & Championship Football",
            techEvolution = "Synthetic Track • 4K Spider-Cam • Hawk-Eye Tracking",
            telemetryMetric = "HAWK-EYE AR: 148 KM/H  •  SPIDER-CAM: LIVE",
            gpsLabel = "28.58°N  •  NATIONAL ARENA",
            flightProgress = 0.67f,
            beaconAnchorX = 0.50f,
            accentHex = 0xFF48E0FF,
        ),
        DroneMilestone(
            id = "smart_arena_2027",
            eraTag = "04 · VIJAY  •  FUTURE OF SPORT",
            shortLabel = "2027",
            locationTitle = "2027 Smart Arena",
            yearRange = "2027",
            sportsLabel = "Smart-Glass Track & AI Multi-Sport Dome",
            techEvolution = "Smart-Glass Courts • Autonomous Drone Cams • AI Biometrics",
            telemetryMetric = "AI BIOMETRICS: 98.4% SYNC  •  DRONE SWARM: 3",
            gpsLabel = "30.35°N  •  SMART COMPLEX",
            flightProgress = 0.85f,
            beaconAnchorX = 0.58f,
            accentHex = 0xFFFF9A2A,
        ),
        DroneMilestone(
            id = "tiet_campus_finale",
            eraTag = "URJA 2027  •  TIET PATIALA",
            shortLabel = "URJA",
            locationTitle = "TIET Patiala Arena",
            yearRange = "FEB 19–21, 2027",
            sportsLabel = "From Villages to Smart Arenas",
            techEvolution = "Four Eras. One National Sports-Tech Arena.",
            telemetryMetric = "ALTITUDE LOCK  •  READY FOR LAUNCH",
            gpsLabel = "30.354°N  •  TIET PATIALA",
            flightProgress = 0.99f,
            beaconAnchorX = 0.50f,
            accentHex = 0xFFFF8A1F,
            scannable = false,
        ),
    )

    val scannableMilestones: List<DroneMilestone> = milestones.filter { it.scannable }

    fun resolveActiveMilestone(progress: Float): DroneMilestone {
        val p = progress.coerceIn(0f, 1f)
        return milestones.minByOrNull { abs(it.flightProgress - p) } ?: milestones.first()
    }

    fun computeAltitudeMeters(progress: Float, topDownView: Boolean): Int {
        val p = progress.coerceIn(0f, 1f)
        val base = 24f + 34f * (0.5f + 0.5f * sin(p * 9.4f)) + 76f * p * p
        val cameraOffset = if (topDownView) 48f else 0f
        return (base + cameraOffset).roundToInt().coerceIn(18, 220)
    }

    fun computeSpeedKmh(progress: Float, isPaused: Boolean, turboBoost: Boolean): Int {
        if (isPaused) return 0
        val p = progress.coerceIn(0f, 1f)
        if (p >= 0.96f) return 18
        val cruise = 74f + 98f * p
        val mult = if (turboBoost) 1.65f else 1.0f
        return (cruise * mult).roundToInt().coerceIn(0, 295)
    }

    fun computeCompassHeading(steerNormalized: Float): Int {
        val raw = (360 + (steerNormalized.coerceIn(-1f, 1f) * 24f).roundToInt()) % 360
        return if (raw < 0) raw + 360 else raw
    }
}
