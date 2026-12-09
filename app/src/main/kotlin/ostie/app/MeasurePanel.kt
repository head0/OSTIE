package ostie.app

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ostie.core.map.Terrain
import kotlin.math.roundToInt

/** A measure in progress (F-19): from the point where it started to the crosshair. */
data class MeasureInfo(
    val distanceMeters: Double,
    /** The figure a hand compass shows, 0 to 359, like the navigation (F-04). */
    val magneticBearing: Int,
    /** Distance between two range rings around the starting point. */
    val ringStepMeters: Double,
)

/** The ground along the measure (D-19): altitudes at regular steps, climb and line of sight. */
data class TerrainInfo(
    val elevations: List<Double>,
    val climb: Terrain.Climb,
    val sight: Terrain.Sight,
)

/**
 * Distance and magnetic bearing of the measure, how far apart the range rings are and, when the
 * region has relief, the ground along the line: profile, height gain and loss, line of sight.
 */
@Composable
fun MeasurePanel(
    measure: MeasureInfo,
    terrain: TerrainInfo?,
    modifier: Modifier = Modifier,
) {
    val style = TextStyle(color = Color.White, fontFamily = FontFamily.Monospace, fontSize = 15.sp)
    Column(
        modifier
            // The dark grey of the position panel (D-58); the line and rings on the map keep their red.
            .background(Color(0xB3000000), RoundedCornerShape(6.dp))
            .padding(horizontal = 10.dp, vertical = 6.dp),
    ) {
        BasicText(
            formatDistance(measure.distanceMeters),
            style = style.copy(fontSize = 22.sp, fontWeight = FontWeight.Bold),
        )
        BasicText(stringResource(R.string.magnetic_bearing, measure.magneticBearing), style = style)
        BasicText(stringResource(R.string.rings_every, formatDistance(measure.ringStepMeters)), style = style)
        if (terrain != null) {
            Profile(terrain, Modifier.padding(vertical = 4.dp).size(width = 190.dp, height = 54.dp))
            BasicText(
                stringResource(R.string.climb, terrain.climb.up.roundToInt(), terrain.climb.down.roundToInt()),
                style = style,
            )
            val blockedAt = terrain.sight.blockedAtMeters
            BasicText(
                if (blockedAt == null) {
                    stringResource(R.string.sight_clear)
                } else {
                    stringResource(R.string.sight_blocked, formatDistance(blockedAt))
                },
                style = style.copy(fontWeight = FontWeight.Bold),
            )
        }
    }
}

/**
 * The ground in profile, start on the left, with the straight line between the two pairs of eyes:
 * green when one end sees the other, red when the ground is in the way.
 */
@Composable
private fun Profile(
    terrain: TerrainInfo,
    modifier: Modifier,
) {
    Canvas(modifier) {
        val elevations = terrain.elevations
        val from = elevations.first() + Terrain.EYE_METERS
        val to = elevations.last() + Terrain.EYE_METERS
        val low = elevations.min()
        // A flat line would otherwise fill the whole height with a few metres of bumps.
        val span = (maxOf(elevations.max(), from, to) - low).coerceAtLeast(MIN_PROFILE_SPAN_M)

        fun x(i: Int) = size.width * i / elevations.lastIndex

        fun y(meters: Double) = (size.height * (1 - (meters - low) / span)).toFloat()
        val ground = Path()
        ground.moveTo(0f, size.height)
        elevations.forEachIndexed { i, e -> ground.lineTo(x(i), y(e)) }
        ground.lineTo(size.width, size.height)
        ground.close()
        drawPath(ground, Color(0x66FFFFFF))
        drawLine(
            if (terrain.sight.visible) Color(0xFF7CFC9A) else Color(0xFFFFD166),
            Offset(0f, y(from)),
            Offset(size.width, y(to)),
            strokeWidth = 2.dp.toPx(),
        )
    }
}

private const val MIN_PROFILE_SPAN_M = 20.0
