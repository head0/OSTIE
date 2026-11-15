package ostie.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** A measure in progress (F-19): from the point where it started to the crosshair. */
data class MeasureInfo(
    val distanceMeters: Double,
    /** The figure a hand compass shows, 0 to 359, like the navigation (F-04). */
    val magneticBearing: Int,
    /** Distance between two range rings around the starting point. */
    val ringStepMeters: Double,
)

/** Distance and magnetic bearing of the measure, and how far apart the range rings are. */
@Composable
fun MeasurePanel(
    measure: MeasureInfo,
    modifier: Modifier = Modifier,
) {
    val style = TextStyle(color = Color.White, fontFamily = FontFamily.Monospace, fontSize = 15.sp)
    Column(
        modifier
            // The colour of the line and rings on the map.
            .background(Color(0xD9A3154F), RoundedCornerShape(6.dp))
            .padding(horizontal = 10.dp, vertical = 6.dp),
    ) {
        BasicText(
            formatDistance(measure.distanceMeters),
            style = style.copy(fontSize = 22.sp, fontWeight = FontWeight.Bold),
        )
        BasicText(stringResource(R.string.magnetic_bearing, measure.magneticBearing), style = style)
        BasicText(stringResource(R.string.rings_every, formatDistance(measure.ringStepMeters)), style = style)
    }
}
