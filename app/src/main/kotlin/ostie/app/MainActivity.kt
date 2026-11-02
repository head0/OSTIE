package ostie.app

import android.app.Activity
import android.os.Bundle
import android.view.KeyEvent
import android.widget.Toast
import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.sources.GeoJsonSource
import ostie.core.AuthorId
import ostie.core.Fields
import ostie.core.Kinds
import ostie.core.Session
import ostie.core.grid.LatLon
import ostie.core.grid.Mgrs
import ostie.core.grid.ShortRef
import ostie.core.io.SessionFile
import ostie.core.module.BuiltinModules
import java.io.File

/**
 * Écran unique de la V0.1 en construction : la carte, la session en cours,
 * et les boutons physiques branchés sur le registre de modules.
 *
 * Squelette : écrit sans pouvoir compiler l'appli dans l'environnement de départ.
 * À valider à la première compilation (Android Studio ou GitHub Actions).
 */
class MainActivity : Activity() {

    private lateinit var mapView: MapView
    private var map: MapLibreMap? = null
    private lateinit var session: Session
    private val registry = BuiltinModules.registry()

    private val sessionsDir by lazy { File(filesDir, "sessions").apply { mkdirs() } }
    private val mapsDir by lazy { File(getExternalFilesDir(null), "cartes").apply { mkdirs() } }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        MapLibre.getInstance(this)
        session = loadOrCreateSession()

        mapView = MapView(this)
        setContentView(mapView)
        mapView.onCreate(savedInstanceState)
        mapView.getMapAsync { m ->
            map = m
            m.cameraPosition = CameraPosition.Builder()
                .target(LatLng(49.6116, 6.1319))
                .zoom(12.0)
                .build()
            m.setStyle(Style.Builder().fromJson(styleJson())) { style ->
                style.addSource(GeoJsonSource(POINTS_SOURCE, pointsGeoJson()))
                style.addLayer(
                    CircleLayer(POINTS_LAYER, POINTS_SOURCE).withProperties(
                        PropertyFactory.circleRadius(7f),
                        PropertyFactory.circleColor("#E5484D"),
                        PropertyFactory.circleStrokeWidth(2f),
                        PropertyFactory.circleStrokeColor("#FFFFFF"),
                    ),
                )
            }
        }
    }

    // --- Boutons physiques (F-05) ---

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        val button = KeyMapping.buttonFor(keyCode) ?: return super.onKeyDown(keyCode, event)
        val action = registry.bindings(isGroup = false)[button] ?: return super.onKeyDown(keyCode, event)
        if (event.repeatCount == 0) perform(action.id)
        return true
    }

    private fun perform(actionId: String) {
        when (actionId) {
            "carnet.poser-point" -> dropPointAtCenter()
            "navigation.changer-mode" -> toast("Modes plan / relief / satellite : à venir")
            "navigation.recentrer" -> toast("Position GPS : à venir (F-02)")
            else -> toast("Action « $actionId » : à venir")
        }
    }

    private fun dropPointAtCenter() {
        val target = map?.cameraPosition?.target ?: return
        val count = session.state().objects.values.count { it.kind == Kinds.POI } + 1
        session.createObject(
            Kinds.POI,
            mapOf(
                Fields.NAME to "Point $count",
                Fields.LAT to target.latitude.toString(),
                Fields.LON to target.longitude.toString(),
            ),
        )
        refreshPoints()
        val mgrs = Mgrs.from(LatLon(target.latitude, target.longitude))
        toast("Point $count · ${ShortRef.of(mgrs)} · ${mgrs.format()}")
    }

    // --- Carte ---

    /** Le style embarqué pointe vers un fichier PMTiles local (voir tools/carte). */
    private fun styleJson(): String {
        val template = assets.open("carte/style.json").bufferedReader().use { it.readText() }
        val file = mapsDir.listFiles { f -> f.extension == "pmtiles" }?.firstOrNull()
        if (file == null) {
            toast("Aucune carte trouvée dans ${mapsDir.absolutePath} : voir tools/carte")
            return EMPTY_STYLE
        }
        return template.replace("{CARTE}", "pmtiles://file://${file.absolutePath}")
    }

    private fun pointsGeoJson(): String {
        val features = session.state().objects.values
            .filter { it.kind == Kinds.POI && it.lat != null && it.lon != null }
            .joinToString(",") { o ->
                """{"type":"Feature","geometry":{"type":"Point","coordinates":[${o.lon},${o.lat}]},"properties":{}}"""
            }
        return """{"type":"FeatureCollection","features":[$features]}"""
    }

    private fun refreshPoints() {
        map?.style?.getSourceAs<GeoJsonSource>(POINTS_SOURCE)?.setGeoJson(pointsGeoJson())
    }

    // --- Session (F-16) : sauvegarde complète locale, en attendant une vraie base ---

    private fun me(): AuthorId {
        val prefs = getSharedPreferences("ostie", MODE_PRIVATE)
        val existing = prefs.getString("author", null)
        if (existing != null) return AuthorId(existing)
        val created = AuthorId.new()
        prefs.edit().putString("author", created.value).apply()
        return created
    }

    private fun loadOrCreateSession(): Session {
        val me = me()
        val last = sessionsDir.listFiles { f -> f.extension == "ostie" }?.maxByOrNull { it.lastModified() }
        return last?.let { runCatching { SessionFile.read(it.readText(), me) }.getOrNull() }
            ?: Session.create("Mon coin", me)
    }

    private fun saveSession() {
        File(sessionsDir, "${session.id}.ostie").writeText(SessionFile.backup(session))
    }

    private fun toast(text: String) = Toast.makeText(this, text, Toast.LENGTH_SHORT).show()

    // --- Cycle de vie de la carte ---

    override fun onStart() { super.onStart(); mapView.onStart() }
    override fun onResume() { super.onResume(); mapView.onResume() }
    override fun onPause() { saveSession(); mapView.onPause(); super.onPause() }
    override fun onStop() { mapView.onStop(); super.onStop() }
    override fun onLowMemory() { super.onLowMemory(); mapView.onLowMemory() }
    override fun onDestroy() { mapView.onDestroy(); super.onDestroy() }
    override fun onSaveInstanceState(outState: Bundle) { super.onSaveInstanceState(outState); mapView.onSaveInstanceState(outState) }

    private companion object {
        const val POINTS_SOURCE = "ostie-points"
        const val POINTS_LAYER = "ostie-points-layer"
        const val EMPTY_STYLE = """{"version":8,"sources":{},"layers":[{"id":"fond","type":"background","paint":{"background-color":"#EDEAE2"}}]}"""
    }
}
