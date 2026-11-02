package ostie.app

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import org.maplibre.android.maps.MapView

/**
 * The map screen. MapLibre only exists as an Android view, so Compose hosts it as is:
 * no wrapper library to maintain (D-12, D-13).
 */
@Composable
fun MapScreen(mapView: MapView) {
    AndroidView(factory = { mapView }, modifier = Modifier.fillMaxSize())
}
