package com.khetantechnologies.urja.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * E0.9 — Consistent single-line sport pictograms and UI icons across Android & iOS.
 */
object UrjaIcons {

    val AadiBow: ImageVector by lazy {
        icon("AadiBow") {
            strokePath {
                moveTo(6f, 4f)
                quadTo(15f, 12f, 6f, 20f)
                moveTo(6f, 4f)
                lineTo(6f, 20f)
                moveTo(4f, 12f)
                lineTo(20f, 12f)
                moveTo(16f, 8f)
                lineTo(20f, 12f)
                lineTo(16f, 16f)
            }
        }
    }

    val VirasatCrown: ImageVector by lazy {
        icon("VirasatCrown") {
            strokePath {
                moveTo(3f, 17f)
                lineTo(5f, 8f)
                lineTo(9.5f, 12f)
                lineTo(12f, 6f)
                lineTo(14.5f, 12f)
                lineTo(19f, 8f)
                lineTo(21f, 17f)
                close()
                moveTo(4f, 20f)
                lineTo(20f, 20f)
            }
        }
    }

    val UdaanBolt: ImageVector by lazy {
        icon("UdaanBolt") {
            strokePath {
                moveTo(13f, 3f)
                lineTo(5f, 13f)
                lineTo(11f, 13f)
                lineTo(10f, 21f)
                lineTo(19f, 10f)
                lineTo(13f, 10f)
                close()
            }
        }
    }

    val VijayTrophy: ImageVector by lazy {
        icon("VijayTrophy") {
            strokePath {
                moveTo(7f, 4f)
                lineTo(17f, 4f)
                lineTo(16f, 11f)
                quadTo(15.5f, 15f, 12f, 15f)
                quadTo(8.5f, 15f, 8f, 11f)
                close()
                moveTo(7f, 6f)
                lineTo(4f, 6f)
                quadTo(4f, 11f, 7.5f, 11f)
                moveTo(17f, 6f)
                lineTo(20f, 6f)
                quadTo(20f, 11f, 16.5f, 11f)
                moveTo(12f, 15f)
                lineTo(12f, 19f)
                moveTo(8f, 19f)
                lineTo(16f, 19f)
            }
        }
    }

    val BackArrow: ImageVector by lazy {
        icon("BackArrow") {
            strokePath {
                moveTo(19f, 12f)
                lineTo(5f, 12f)
                moveTo(11f, 6f)
                lineTo(5f, 12f)
                lineTo(11f, 18f)
            }
        }
    }

    val ProfileUser: ImageVector by lazy {
        icon("ProfileUser") {
            strokePath {
                moveTo(12f, 5f)
                arcTo(3.5f, 3.5f, 0f, true, true, 11.99f, 5f)
                moveTo(5f, 19.5f)
                quadTo(6f, 14.5f, 12f, 14.5f)
                quadTo(18f, 14.5f, 19f, 19.5f)
            }
        }
    }

    val Lock: ImageVector by lazy {
        icon("Lock") {
            strokePath {
                moveTo(6f, 11f)
                lineTo(18f, 11f)
                lineTo(18f, 20f)
                lineTo(6f, 20f)
                close()
                moveTo(8.5f, 11f)
                lineTo(8.5f, 8f)
                quadTo(8.5f, 4.5f, 12f, 4.5f)
                quadTo(15.5f, 4.5f, 15.5f, 8f)
                lineTo(15.5f, 11f)
            }
        }
    }

    val Check: ImageVector by lazy {
        icon("Check") {
            strokePath {
                moveTo(5f, 12.5f)
                lineTo(9.5f, 17f)
                lineTo(19f, 7f)
            }
        }
    }

    val Play: ImageVector by lazy {
        icon("Play") {
            path(fill = SolidColor(Color.White)) {
                moveTo(7f, 5f)
                lineTo(19f, 12f)
                lineTo(7f, 19f)
                close()
            }
        }
    }

    val Camera: ImageVector by lazy {
        icon("Camera") {
            strokePath {
                moveTo(4f, 8f)
                lineTo(8f, 8f)
                lineTo(9.5f, 5.5f)
                lineTo(14.5f, 5.5f)
                lineTo(16f, 8f)
                lineTo(20f, 8f)
                lineTo(20f, 19f)
                lineTo(4f, 19f)
                close()
                moveTo(12f, 10.5f)
                arcTo(3f, 3f, 0f, true, true, 11.99f, 10.5f)
            }
        }
    }

    val LocationPin: ImageVector by lazy {
        icon("LocationPin") {
            strokePath {
                moveTo(12f, 21f)
                quadTo(6f, 15f, 6f, 10f)
                arcTo(6f, 6f, 0f, true, true, 18f, 10f)
                quadTo(18f, 15f, 12f, 21f)
                close()
                moveTo(12f, 8f)
                arcTo(2f, 2f, 0f, true, true, 11.99f, 8f)
            }
        }
    }

    val Target: ImageVector by lazy {
        icon("Target") {
            strokePath {
                moveTo(12f, 3f)
                arcTo(9f, 9f, 0f, true, true, 11.99f, 3f)
                moveTo(12f, 7.5f)
                arcTo(4.5f, 4.5f, 0f, true, true, 11.99f, 7.5f)
                moveTo(12f, 11f)
                arcTo(1f, 1f, 0f, true, true, 11.99f, 11f)
            }
        }
    }

    val Gift: ImageVector by lazy {
        icon("Gift") {
            strokePath {
                moveTo(4f, 10f)
                lineTo(20f, 10f)
                lineTo(20f, 13f)
                lineTo(4f, 13f)
                close()
                moveTo(5.5f, 13f)
                lineTo(18.5f, 13f)
                lineTo(18.5f, 20f)
                lineTo(5.5f, 20f)
                close()
                moveTo(12f, 10f)
                lineTo(12f, 20f)
                moveTo(12f, 10f)
                quadTo(8f, 4f, 6.5f, 7f)
                quadTo(6f, 10f, 12f, 10f)
                moveTo(12f, 10f)
                quadTo(16f, 4f, 17.5f, 7f)
                quadTo(18f, 10f, 12f, 10f)
            }
        }
    }

    val Film: ImageVector by lazy {
        icon("Film") {
            strokePath {
                moveTo(3.5f, 6f)
                lineTo(20.5f, 6f)
                lineTo(20.5f, 18f)
                lineTo(3.5f, 18f)
                close()
                moveTo(10f, 9.5f)
                lineTo(15f, 12f)
                lineTo(10f, 14.5f)
                close()
            }
        }
    }

    // Sport-specific pictograms (E0.9)
    val SportChess: ImageVector by lazy {
        icon("SportChess") {
            strokePath {
                moveTo(7f, 20f)
                lineTo(17f, 20f)
                moveTo(8f, 17f)
                lineTo(16f, 17f)
                lineTo(15f, 11f)
                lineTo(17f, 8f)
                lineTo(14f, 5f)
                lineTo(9f, 6f)
                lineTo(7f, 10f)
                lineTo(10f, 11f)
                lineTo(8f, 17f)
            }
        }
    }

    val SportCricket: ImageVector by lazy {
        icon("SportCricket") {
            strokePath {
                moveTo(5f, 19f)
                lineTo(15f, 9f)
                moveTo(14f, 6f)
                lineTo(18f, 10f)
                lineTo(12f, 16f)
                lineTo(8f, 12f)
                close()
                moveTo(18f, 16f)
                arcTo(2f, 2f, 0f, true, true, 17.99f, 16f)
            }
        }
    }

    val SportHockey: ImageVector by lazy {
        icon("SportHockey") {
            strokePath {
                moveTo(17f, 4f)
                lineTo(10f, 17f)
                quadTo(8f, 20f, 5.5f, 18.5f)
                quadTo(4f, 17f, 6f, 15f)
                moveTo(17f, 16f)
                arcTo(2f, 2f, 0f, true, true, 16.99f, 16f)
            }
        }
    }

    val Search: ImageVector by lazy {
        icon("Search") {
            strokePath {
                moveTo(15.8f, 10.5f)
                arcTo(5.3f, 5.3f, 0f, true, true, 5.2f, 10.5f)
                arcTo(5.3f, 5.3f, 0f, true, true, 15.8f, 10.5f)
                moveTo(14.5f, 14.5f)
                lineTo(19.5f, 19.5f)
            }
        }
    }

    val Close: ImageVector by lazy {
        icon("Close") {
            strokePath {
                moveTo(6f, 6f)
                lineTo(18f, 18f)
                moveTo(18f, 6f)
                lineTo(6f, 18f)
            }
        }
    }

    val SportSprint: ImageVector by lazy {
        icon("SportSprint") {
            strokePath {
                moveTo(15f, 5f)
                arcTo(1.8f, 1.8f, 0f, true, true, 14.99f, 5f)
                moveTo(8f, 10f)
                lineTo(12f, 9f)
                lineTo(15f, 11f)
                lineTo(18f, 10f)
                moveTo(12f, 9f)
                lineTo(10.5f, 14f)
                lineTo(14.5f, 16f)
                lineTo(13.5f, 20f)
                moveTo(10.5f, 14f)
                lineTo(6.5f, 18f)
            }
        }
    }

    fun sportPictogram(sportName: String): ImageVector = when (sportName.lowercase()) {
        "archery", "dhanurvidya" -> AadiBow
        "chess", "chaturanga" -> SportChess
        "cricket" -> SportCricket
        "hockey", "field hockey" -> SportHockey
        "kabaddi", "kho-kho", "athletics", "football" -> SportSprint
        "wrestling", "kushti", "mallakhamb", "kalaripayattu" -> VirasatCrown
        else -> VijayTrophy
    }

    private inline fun ImageVector.Builder.strokePath(block: androidx.compose.ui.graphics.vector.PathBuilder.() -> Unit) {
        path(
            stroke = SolidColor(Color.White),
            strokeLineWidth = 1.95f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            pathBuilder = block,
        )
    }

    private inline fun icon(name: String, block: ImageVector.Builder.() -> Unit): ImageVector =
        ImageVector.Builder(
            name = name,
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply(block).build()
}
