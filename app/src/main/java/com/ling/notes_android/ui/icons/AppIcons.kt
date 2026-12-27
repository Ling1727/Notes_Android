package com.ling.notes_android.ui.icons

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * Hand-drawn 24dp line icons for Moji.
 *
 * The app only ships material-icons-core (a small filled-icon set) and we do not want to add an
 * icon dependency, so the icons used by the login, home and profile shells are drawn here as
 * [ImageVector]s. Every icon lives on a 24x24 viewport with a 1.8dp stroke, round caps and round
 * joins so the visual weight stays consistent next to Material's core icons.
 *
 * Icons are tinted by [androidx.compose.material3.Icon]; their own paint color is black so that an
 * untinted usage still renders sensibly.
 */
object AppIcons {

    // ---- Actions -----------------------------------------------------------------------------

    val Add: ImageVector by lazy {
        mojiIcon("MojiAdd") {
            moveTo(12f, 5f); lineTo(12f, 19f)
            moveTo(5f, 12f); lineTo(19f, 12f)
        }
    }

    val Close: ImageVector by lazy {
        mojiIcon("MojiClose") {
            moveTo(6f, 6f); lineTo(18f, 18f)
            moveTo(18f, 6f); lineTo(6f, 18f)
        }
    }

    val Check: ImageVector by lazy {
        mojiIcon("MojiCheck") {
            moveTo(5f, 12.5f); lineTo(10f, 17.5f); lineTo(19f, 7f)
        }
    }

    val MoreVert: ImageVector by lazy {
        mojiIcon(
            name = "MojiMoreVert",
            fill = {
                circle(12f, 5.6f, 1.55f)
                circle(12f, 12f, 1.55f)
                circle(12f, 18.4f, 1.55f)
            },
        )
    }

    val ArrowBack: ImageVector by lazy {
        mojiIcon("MojiArrowBack") {
            moveTo(19f, 12f); lineTo(5f, 12f)
            moveTo(11f, 6f); lineTo(5f, 12f); lineTo(11f, 18f)
        }
    }

    val ChevronRight: ImageVector by lazy {
        mojiIcon("MojiChevronRight") {
            moveTo(9f, 6f); lineTo(15f, 12f); lineTo(9f, 18f)
        }
    }

    val ChevronDown: ImageVector by lazy {
        mojiIcon("MojiChevronDown") {
            moveTo(6f, 9f); lineTo(12f, 15f); lineTo(18f, 9f)
        }
    }

    val Edit: ImageVector by lazy {
        mojiIcon("MojiEdit") {
            moveTo(4f, 20f)
            lineTo(4.8f, 16.2f)
            lineTo(16.4f, 4.6f)
            curveTo(17.2f, 3.8f, 18.4f, 3.8f, 19.2f, 4.6f)
            lineTo(19.4f, 4.8f)
            curveTo(20.2f, 5.6f, 20.2f, 6.8f, 19.4f, 7.6f)
            lineTo(7.8f, 19.2f)
            close()
            moveTo(14.6f, 6.4f); lineTo(17.6f, 9.4f)
        }
    }

    val Delete: ImageVector by lazy {
        mojiIcon("MojiDelete") {
            moveTo(4f, 6.8f); lineTo(20f, 6.8f)
            moveTo(9f, 6.8f); lineTo(9f, 5.2f)
            curveTo(9f, 4.3f, 9.7f, 3.6f, 10.6f, 3.6f)
            lineTo(13.4f, 3.6f)
            curveTo(14.3f, 3.6f, 15f, 4.3f, 15f, 5.2f)
            lineTo(15f, 6.8f)
            moveTo(6.2f, 6.8f); lineTo(7f, 18.8f)
            curveTo(7.1f, 19.8f, 7.9f, 20.5f, 8.9f, 20.5f)
            lineTo(15.1f, 20.5f)
            curveTo(16.1f, 20.5f, 16.9f, 19.8f, 17f, 18.8f)
            lineTo(17.8f, 6.8f)
            moveTo(10.2f, 10.8f); lineTo(10.5f, 16.6f)
            moveTo(13.8f, 10.8f); lineTo(13.5f, 16.6f)
        }
    }

    // ---- Account & security ------------------------------------------------------------------

    val Person: ImageVector by lazy {
        mojiIcon("MojiPerson") {
            circle(12f, 8f, 3.5f)
            moveTo(4.8f, 19.6f)
            curveTo(4.8f, 16.6f, 8f, 14.8f, 12f, 14.8f)
            curveTo(16f, 14.8f, 19.2f, 16.6f, 19.2f, 19.6f)
        }
    }

    val Lock: ImageVector by lazy {
        mojiIcon("MojiLock") {
            roundRect(4.5f, 10.5f, 15f, 9.5f, 2.6f)
            moveTo(8f, 10.5f); lineTo(8f, 7.8f)
            curveTo(8f, 5.6f, 9.7f, 4f, 12f, 4f)
            curveTo(14.3f, 4f, 16f, 5.6f, 16f, 7.8f)
            lineTo(16f, 10.5f)
            moveTo(12f, 14.5f); lineTo(12f, 16.2f)
        }
    }

    val Eye: ImageVector by lazy {
        mojiIcon("MojiEye") {
            moveTo(2.6f, 12f)
            curveTo(4.9f, 7.9f, 8.2f, 5.7f, 12f, 5.7f)
            curveTo(15.8f, 5.7f, 19.1f, 7.9f, 21.4f, 12f)
            curveTo(19.1f, 16.1f, 15.8f, 18.3f, 12f, 18.3f)
            curveTo(8.2f, 18.3f, 4.9f, 16.1f, 2.6f, 12f)
            close()
            circle(12f, 12f, 2.8f)
        }
    }

    val EyeOff: ImageVector by lazy {
        mojiIcon("MojiEyeOff") {
            moveTo(2.6f, 12f)
            curveTo(4.9f, 7.9f, 8.2f, 5.7f, 12f, 5.7f)
            curveTo(15.8f, 5.7f, 19.1f, 7.9f, 21.4f, 12f)
            curveTo(19.1f, 16.1f, 15.8f, 18.3f, 12f, 18.3f)
            curveTo(8.2f, 18.3f, 4.9f, 16.1f, 2.6f, 12f)
            close()
            circle(12f, 12f, 2.8f)
            moveTo(4f, 4f); lineTo(20f, 20f)
        }
    }

    val Shield: ImageVector by lazy {
        mojiIcon("MojiShield") {
            moveTo(12f, 3.2f)
            lineTo(19f, 6f)
            lineTo(19f, 11.4f)
            curveTo(19f, 16f, 16.1f, 19.5f, 12f, 20.9f)
            curveTo(7.9f, 19.5f, 5f, 16f, 5f, 11.4f)
            lineTo(5f, 6f)
            close()
            moveTo(9f, 11.8f); lineTo(11.2f, 14f); lineTo(15.2f, 10f)
        }
    }

    // ---- Theme & appearance ------------------------------------------------------------------

    val Sun: ImageVector by lazy {
        mojiIcon("MojiSun") {
            circle(12f, 12f, 4f)
            moveTo(12f, 2.5f); lineTo(12f, 5.2f)
            moveTo(12f, 18.8f); lineTo(12f, 21.5f)
            moveTo(2.5f, 12f); lineTo(5.2f, 12f)
            moveTo(18.8f, 12f); lineTo(21.5f, 12f)
            moveTo(4.9f, 4.9f); lineTo(6.8f, 6.8f)
            moveTo(17.2f, 17.2f); lineTo(19.1f, 19.1f)
            moveTo(19.1f, 4.9f); lineTo(17.2f, 6.8f)
            moveTo(6.8f, 17.2f); lineTo(4.9f, 19.1f)
        }
    }

    val Moon: ImageVector by lazy {
        mojiIcon("MojiMoon") {
            moveTo(21f, 12.79f)
            arcTo(9f, 9f, 0f, true, true, 11.21f, 3f)
            arcTo(7f, 7f, 0f, false, false, 21f, 12.79f)
            close()
        }
    }

    val Palette: ImageVector by lazy {
        mojiIcon(
            name = "MojiPalette",
            stroke = {
                moveTo(12f, 3.4f)
                curveTo(7.2f, 3.4f, 3.4f, 7.2f, 3.4f, 12f)
                curveTo(3.4f, 16.6f, 7f, 20.3f, 11.6f, 20.3f)
                curveTo(12.9f, 20.3f, 13.9f, 19.4f, 13.9f, 18.1f)
                curveTo(13.9f, 17.5f, 13.6f, 17.1f, 13.6f, 16.6f)
                curveTo(13.6f, 15.8f, 14.3f, 15.2f, 15.1f, 15.2f)
                lineTo(16.2f, 15.2f)
                curveTo(19f, 15.2f, 20.8f, 13.2f, 20.8f, 10.8f)
                curveTo(20.8f, 6.6f, 16.9f, 3.4f, 12f, 3.4f)
                close()
            },
            fill = {
                circle(8f, 11.5f, 1.25f)
                circle(10.2f, 7.9f, 1.25f)
                circle(14.3f, 7.5f, 1.25f)
                circle(17.1f, 10.8f, 1.25f)
            },
        )
    }

    // ---- Notes & markdown --------------------------------------------------------------------

    val Note: ImageVector by lazy {
        mojiIcon("MojiNote") {
            roundRect(5f, 3.5f, 14f, 17f, 2.8f)
            moveTo(8.6f, 8.5f); lineTo(15.4f, 8.5f)
            moveTo(8.6f, 12f); lineTo(15.4f, 12f)
            moveTo(8.6f, 15.5f); lineTo(12.8f, 15.5f)
        }
    }

    val Pen: ImageVector by lazy {
        mojiIcon("MojiPen") {
            moveTo(20.2f, 3.8f)
            curveTo(16f, 4f, 9.6f, 6.4f, 6.6f, 10.9f)
            curveTo(5.2f, 12.9f, 4.5f, 15.2f, 4.2f, 17.8f)
            lineTo(3.8f, 20.2f)
            lineTo(6.2f, 19.8f)
            curveTo(8.8f, 19.5f, 11.1f, 18.8f, 13.1f, 17.4f)
            curveTo(17.6f, 14.4f, 20f, 8f, 20.2f, 3.8f)
            close()
            moveTo(3.8f, 20.2f); lineTo(14.6f, 9.4f)
        }
    }

    val Markdown: ImageVector by lazy {
        mojiIcon("MojiMarkdown") {
            roundRect(2.5f, 5f, 19f, 14f, 3.2f)
            moveTo(6.4f, 15f); lineTo(6.4f, 9f); lineTo(8.9f, 11.9f)
            lineTo(11.4f, 9f); lineTo(11.4f, 15f)
            moveTo(16.6f, 9.4f); lineTo(16.6f, 15f)
            moveTo(14.4f, 12.8f); lineTo(16.6f, 15f); lineTo(18.8f, 12.8f)
        }
    }

    val Sparkle: ImageVector by lazy {
        mojiIcon(
            name = "MojiSparkle",
            fill = {
                moveTo(12f, 3.4f)
                curveTo(12.5f, 7.5f, 14.9f, 9.9f, 19f, 10.5f)
                curveTo(14.9f, 11.1f, 12.5f, 13.5f, 12f, 17.6f)
                curveTo(11.5f, 13.5f, 9.1f, 11.1f, 5f, 10.5f)
                curveTo(9.1f, 9.9f, 11.5f, 7.5f, 12f, 3.4f)
                close()
                moveTo(18.6f, 15.6f)
                curveTo(18.8f, 17.2f, 19.8f, 18.2f, 21.4f, 18.4f)
                curveTo(19.8f, 18.6f, 18.8f, 19.6f, 18.6f, 21.2f)
                curveTo(18.4f, 19.6f, 17.4f, 18.6f, 15.8f, 18.4f)
                curveTo(17.4f, 18.2f, 18.4f, 17.2f, 18.6f, 15.6f)
                close()
            },
        )
    }

    // ---- Sync & storage ----------------------------------------------------------------------

    val Cloud: ImageVector by lazy {
        mojiIcon("MojiCloud") {
            moveTo(18f, 10f)
            lineTo(16.74f, 10f)
            arcTo(8f, 8f, 0f, true, false, 9f, 20f)
            lineTo(18f, 20f)
            arcTo(5f, 5f, 0f, false, false, 18f, 10f)
            close()
        }
    }

    val CloudOff: ImageVector by lazy {
        mojiIcon("MojiCloudOff") {
            moveTo(18f, 10f)
            lineTo(16.74f, 10f)
            arcTo(8f, 8f, 0f, true, false, 9f, 20f)
            lineTo(18f, 20f)
            arcTo(5f, 5f, 0f, false, false, 18f, 10f)
            close()
            moveTo(4f, 4f); lineTo(20f, 20f)
        }
    }

    val Sync: ImageVector by lazy {
        mojiIcon("MojiSync") {
            // Upper arc, clockwise from the left, with a downward arrow head on the right.
            moveTo(5f, 12.4f)
            arcTo(7f, 7f, 0f, false, true, 19f, 12.4f)
            moveTo(19f, 12.4f); lineTo(16.6f, 10f)
            moveTo(19f, 12.4f); lineTo(21.4f, 10f)
            // Lower arc, clockwise from the right, with an upward arrow head on the left.
            moveTo(19f, 11.6f)
            arcTo(7f, 7f, 0f, false, true, 5f, 11.6f)
            moveTo(5f, 11.6f); lineTo(2.6f, 14f)
            moveTo(5f, 11.6f); lineTo(7.4f, 14f)
        }
    }

    val Storage: ImageVector by lazy {
        mojiIcon("MojiStorage") {
            // Top ellipse.
            moveTo(5f, 6f)
            arcTo(7f, 2.8f, 0f, false, true, 19f, 6f)
            arcTo(7f, 2.8f, 0f, false, true, 5f, 6f)
            close()
            // Left wall, curved bottom and right wall.
            moveTo(5f, 6f); lineTo(5f, 18f)
            arcTo(7f, 2.8f, 0f, false, false, 19f, 18f)
            lineTo(19f, 6f)
            // Middle band.
            moveTo(5f, 12f)
            arcTo(7f, 2.8f, 0f, false, false, 19f, 12f)
        }
    }

    val Logout: ImageVector by lazy {
        mojiIcon("MojiLogout") {
            moveTo(9.5f, 19.5f)
            lineTo(6.5f, 19.5f)
            curveTo(5.4f, 19.5f, 4.5f, 18.6f, 4.5f, 17.5f)
            lineTo(4.5f, 6.5f)
            curveTo(4.5f, 5.4f, 5.4f, 4.5f, 6.5f, 4.5f)
            lineTo(9.5f, 4.5f)
            moveTo(15f, 16.5f); lineTo(19.5f, 12f); lineTo(15f, 7.5f)
            moveTo(19.5f, 12f); lineTo(9.5f, 12f)
        }
    }

    val Info: ImageVector by lazy {
        mojiIcon(
            name = "MojiInfo",
            stroke = {
                circle(12f, 12f, 8.6f)
                moveTo(12f, 11.2f); lineTo(12f, 16.2f)
            },
            fill = {
                circle(12f, 7.9f, 1.1f)
            },
        )
    }

    val Warning: ImageVector by lazy {
        mojiIcon(
            name = "MojiWarning",
            stroke = {
                moveTo(12f, 4f)
                lineTo(21f, 19.5f)
                lineTo(3f, 19.5f)
                close()
                moveTo(12f, 9.5f); lineTo(12f, 14f)
            },
            fill = {
                circle(12f, 16.6f, 1.1f)
            },
        )
    }
}

// -------------------------------------------------------------------------------------------------
// Drawing helpers
// -------------------------------------------------------------------------------------------------

private const val STROKE_WIDTH = 1.8f

private fun mojiIcon(
    name: String,
    fill: (PathBuilder.() -> Unit)? = null,
    // NOTE: stroke must stay the LAST parameter so a trailing lambda (the common single-path
    // case, e.g. mojiIcon("MojiAdd") { moveTo(...) }) describes a stroke. With fill last, every
    // line icon was silently treated as a fill path: the plus vanished and the note became a
    // solid square. Calls that pass `fill = {...}` or both paths use named arguments and are
    // unaffected by this order.
    stroke: (PathBuilder.() -> Unit)? = null,
): ImageVector = ImageVector.Builder(
    name = name,
    defaultWidth = 24.dp,
    defaultHeight = 24.dp,
    viewportWidth = 24f,
    viewportHeight = 24f,
).apply {
    if (stroke != null) {
        path(
            fill = null,
            stroke = SolidColor(Color.Black),
            strokeLineWidth = STROKE_WIDTH,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            pathBuilder = stroke,
        )
    }
    if (fill != null) {
        path(
            fill = SolidColor(Color.Black),
            pathBuilder = fill,
        )
    }
}.build()

/** Full circle made of two half arcs (clockwise), safe for both fills and strokes. */
private fun PathBuilder.circle(cx: Float, cy: Float, r: Float) {
    moveTo(cx, cy - r)
    arcTo(r, r, 0f, true, true, cx, cy + r)
    arcTo(r, r, 0f, true, true, cx, cy - r)
    close()
}

/** Rounded rectangle with 90-degree corner arcs. */
private fun PathBuilder.roundRect(x: Float, y: Float, w: Float, h: Float, r: Float) {
    moveTo(x + r, y)
    lineTo(x + w - r, y)
    arcTo(r, r, 0f, false, true, x + w, y + r)
    lineTo(x + w, y + h - r)
    arcTo(r, r, 0f, false, true, x + w - r, y + h)
    lineTo(x + r, y + h)
    arcTo(r, r, 0f, false, true, x, y + h - r)
    lineTo(x, y + r)
    arcTo(r, r, 0f, false, true, x + r, y)
    close()
}
