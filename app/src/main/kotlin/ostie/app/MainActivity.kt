package ostie.app

import android.content.Intent
import android.os.Bundle
import android.view.KeyEvent
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.Point
import ostie.core.AuthorId
import ostie.core.Fields
import ostie.core.HybridClock
import ostie.core.Kinds
import ostie.core.Session
import ostie.core.grid.GridDisplay
import ostie.core.grid.LatLon
import ostie.core.grid.Mgrs
import ostie.core.grid.ShortRef
import ostie.core.map.MapInfo
import ostie.core.module.BuiltinModules
import ostie.core.search.Hit
import ostie.core.search.Place
import ostie.core.search.Search
import java.io.File
import java.io.IOException

/**
 * The only screen of V0.1 so far: the map, the current session, and the physical buttons
 * wired to the module registry.
 *
 * The session is used from the main thread only (D-21).
 */
class MainActivity : ComponentActivity() {
    private lateinit var mapView: MapView
    private var map: MapLibreMap? = null
    private val me: AuthorId by lazy { loadOrCreateIdentity() }
    private val clock: HybridClock by lazy { HybridClock(me, System::currentTimeMillis) }
    private lateinit var session: Session
    private val registry = BuiltinModules.registry()
    private var position by mutableStateOf<MapPosition?>(null)
    private var chooser by mutableStateOf<ChooserState?>(null)
    private var chooserJob: Job? = null
    private var search by mutableStateOf<SearchState?>(null)

    private val sessions by lazy { SessionStore(File(filesDir, "sessions").apply { mkdirs() }, me, clock) }
    private val maps by lazy { MapFiles(this) }
    private val downloader by lazy { MapDownloader(this, maps) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        MapLibre.getInstance(this)
        session = loadOrCreateSession()

        mapView = MapView(this)
        mapView.onCreate(savedInstanceState)
        lifecycle.addObserver(MapViewLifecycle(mapView))
        mapView.getMapAsync(::onMapReady)

        setContent {
            MapScreen(
                mapView,
                position,
                chooser,
                onOpenChooser = ::openChooser,
                onSelectMap = ::selectMap,
                onConfirmMap = ::confirmChooser,
                onCloseChooser = ::closeChooser,
                search = search,
                onOpenSearch = ::openSearch,
                onQuery = ::setQuery,
                onSelectHit = ::selectHit,
                onGoToHit = ::goToHit,
                onCloseSearch = { search = null },
            )
        }
        installOpenedMap(intent)
    }

    /** OSTIE was asked to open a file while already running ("Open with OSTIE"). */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        installOpenedMap(intent)
    }

    // --- Maps (F-01, D-23) ---

    private fun installOpenedMap(intent: Intent?) {
        if (intent?.action != Intent.ACTION_VIEW) return
        val uri = intent.data ?: return
        // Handled once: the same intent comes back if Android restarts the app.
        setIntent(Intent())
        lifecycleScope.launch {
            toast(getString(R.string.map_copying))
            val result = withContext(Dispatchers.IO) { maps.install(uri) }
            when (result) {
                MapFiles.InstallResult.INSTALLED -> {
                    toast(getString(R.string.map_installed))
                    loadStyle(moveToMap = true)
                }
                MapFiles.InstallResult.NOT_A_MAP -> toast(getString(R.string.not_a_map))
                MapFiles.InstallResult.FAILED -> toast(getString(R.string.map_copy_failed))
            }
        }
    }

    /**
     * Draws the world map, the region map on top, then the points. With `moveToMap`, also frames
     * the region map, or a wide view when there is none; otherwise the view stays where the user left it.
     */
    private suspend fun loadStyle(moveToMap: Boolean) {
        val m = map ?: return
        val (style, regionInfo) =
            withContext(Dispatchers.IO) {
                val template = assets.open("map/style.json").bufferedReader().use { it.readText() }
                val world = maps.world()
                val region = maps.region()
                val style = if (world == null && region == null) null else MapStyle.compose(template, world, region)
                style to region?.let(maps::info)
            }
        if (style == null) toast(getString(R.string.no_map_found))
        m.setStyle(Style.Builder().fromJson(style ?: EMPTY_STYLE), ::addPointsLayer)
        if (moveToMap) moveTo(regionInfo)
    }

    private fun moveTo(region: MapInfo?) {
        val m = map ?: return
        if (region == null) {
            m.cameraPosition = WIDE_VIEW
            updatePosition()
            return
        }
        val bounds =
            LatLngBounds.from(
                region.northEast.lat,
                region.northEast.lon,
                region.southWest.lat,
                region.southWest.lon,
            )
        m.moveCamera(CameraUpdateFactory.newLatLngBounds(bounds, FRAME_PADDING_PX))
        updatePosition()
    }

    // --- Map chooser (D-23) ---

    private fun openChooser() {
        search = null
        chooserJob?.cancel()
        chooser = ChooserState.Loading
        chooserJob =
            lifecycleScope.launch {
                val catalogue = downloader.catalogue()
                chooser =
                    if (catalogue == null || catalogue.regions.isEmpty()) {
                        ChooserState.Offline
                    } else {
                        ChooserState.Choosing(catalogue.regions, catalogue.defaultIndex())
                    }
            }
    }

    private fun selectMap(index: Int) {
        val state = chooser as? ChooserState.Choosing ?: return
        chooser = state.copy(selected = index.coerceIn(0, state.regions.lastIndex), message = null)
    }

    /** A, or the main button: retry when offline, download the selected region otherwise. */
    private fun confirmChooser() {
        when (val state = chooser) {
            ChooserState.Offline -> openChooser()
            is ChooserState.Choosing -> download(state)
            else -> Unit
        }
    }

    /** B, or the close button. Closing during a download cancels it. */
    private fun closeChooser() {
        chooserJob?.cancel()
        chooserJob = null
        chooser = null
    }

    private fun download(state: ChooserState.Choosing) {
        val entry = state.regions[state.selected]
        chooser = ChooserState.Downloading(entry.name, 0f)
        chooserJob =
            lifecycleScope.launch {
                val result = downloader.download(entry) { chooser = ChooserState.Downloading(entry.name, it) }
                when (result) {
                    MapDownloader.Result.INSTALLED -> {
                        chooser = null
                        toast(getString(R.string.map_installed))
                        loadStyle(moveToMap = true)
                    }

                    MapDownloader.Result.CHECKSUM_MISMATCH -> {
                        chooser = state.copy(message = getString(R.string.map_checksum_failed))
                    }

                    MapDownloader.Result.FAILED, MapDownloader.Result.CANCELLED -> {
                        chooser = state.copy(message = getString(R.string.map_download_failed))
                    }
                }
            }
    }

    /** While the chooser is open, buttons drive it (F-05): up/down select, A confirms, B closes. */
    private fun handleChooserKey(keyCode: Int): Boolean {
        val state = chooser
        when (keyCode) {
            KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_VOLUME_UP -> {
                if (state is ChooserState.Choosing) selectMap(state.selected - 1)
            }

            KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_VOLUME_DOWN -> {
                if (state is ChooserState.Choosing) selectMap(state.selected + 1)
            }

            KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER -> {
                confirmChooser()
            }

            KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_BACK -> {
                closeChooser()
            }

            else -> {
                return false
            }
        }
        return true
    }

    // --- Search and go to (F-21) ---

    private fun openSearch() {
        closeChooser()
        search = SearchState(hits = find(""))
    }

    private fun setQuery(query: String) {
        search = SearchState(query, find(query))
    }

    /** Coordinates read from `query`, then the user's own points, measured from the centre of the view. */
    private fun find(query: String): List<Hit> {
        val target = map?.cameraPosition?.target?.wrap() ?: return emptyList()
        val near = runCatching { LatLon(target.latitude, target.longitude) }.getOrNull() ?: return emptyList()
        val places =
            session
                .state()
                .objects.values
                .filter { it.kind == Kinds.POI }
                .mapNotNull { o -> runCatching { Place(o.name!!, LatLon(o.lat!!, o.lon!!)) }.getOrNull() }
        return Search.find(query, near, places).take(MAX_HITS)
    }

    private fun selectHit(index: Int) {
        val state = search ?: return
        if (state.hits.isNotEmpty()) search = state.copy(selected = index.coerceIn(0, state.hits.lastIndex))
    }

    /** Centres the map on the result, under the crosshair, and closes the search. */
    private fun goToHit(index: Int) {
        val hit = search?.hits?.getOrNull(index) ?: return
        val m = map ?: return
        search = null
        val zoom = maxOf(m.cameraPosition.zoom, GO_TO_MIN_ZOOM)
        m.animateCamera(CameraUpdateFactory.newLatLngZoom(LatLng(hit.position.lat, hit.position.lon), zoom))
    }

    // --- Physical buttons (F-05) ---

    override fun onKeyDown(
        keyCode: Int,
        event: KeyEvent,
    ): Boolean {
        if (chooser != null && handleChooserKey(keyCode)) return true
        // The search panel handles its own keys; a button it let through must not act on the map behind.
        if (search != null) return KeyMapping.buttonFor(keyCode) != null || super.onKeyDown(keyCode, event)
        val button = KeyMapping.buttonFor(keyCode) ?: return super.onKeyDown(keyCode, event)
        val action = registry.bindings(isGroup = false)[button] ?: return super.onKeyDown(keyCode, event)
        if (event.repeatCount == 0) perform(action.id)
        return true
    }

    private fun perform(actionId: String) {
        when (actionId) {
            BuiltinModules.DROP_POINT -> dropPointAtCenter()
            BuiltinModules.NEXT_MODE -> toast(getString(R.string.coming_display_modes))
            BuiltinModules.RECENTER -> toast(getString(R.string.coming_gps))
            BuiltinModules.CHOOSE_MAP -> openChooser()
            BuiltinModules.SEARCH -> openSearch()
            else -> toast(getString(R.string.coming_action, actionId))
        }
    }

    private fun dropPointAtCenter() {
        val target = map?.cameraPosition?.target ?: return
        val count =
            session
                .state()
                .objects.values
                .count { it.kind == Kinds.POI } + 1
        session.createObject(
            Kinds.POI,
            mapOf(
                Fields.NAME to getString(R.string.point_name, count),
                Fields.LAT to target.latitude.toString(),
                Fields.LON to target.longitude.toString(),
            ),
        )
        refreshPoints()
        val where = positionAt(target, map?.projection?.visibleRegion?.latLngBounds)
        val text = listOfNotNull(where?.short, where?.full).joinToString(" · ")
        toast(getString(R.string.point_dropped, count, text))
    }

    // --- Position under the crosshair (F-03, F-15) ---

    private fun updatePosition() {
        val m = map ?: return
        val target = m.cameraPosition.target ?: return
        position = positionAt(target, m.projection.visibleRegion.latLngBounds)
    }

    /**
     * Full MGRS of `target`, plus the short reference unless the screen spans more than one 100 km
     * square (F-15). `null` where MGRS does not exist (beyond 84° N or 80° S, UPS not handled).
     */
    private fun positionAt(
        target: LatLng,
        visible: LatLngBounds?,
    ): MapPosition? {
        val p = target.wrap()
        val mgrs = runCatching { Mgrs.from(LatLon(p.latitude, p.longitude)) }.getOrNull() ?: return null
        val ambiguous =
            visible == null ||
                runCatching {
                    val corners =
                        listOf(
                            LatLon(visible.latitudeNorth, visible.longitudeWest),
                            LatLon(visible.latitudeNorth, visible.longitudeEast),
                            LatLon(visible.latitudeSouth, visible.longitudeWest),
                            LatLon(visible.latitudeSouth, visible.longitudeEast),
                        )
                    GridDisplay.needsFullReference(corners + LatLon(p.latitude, p.longitude))
                }.getOrDefault(true)
        return MapPosition(mgrs.format(), if (ambiguous) null else ShortRef.of(mgrs).format())
    }

    // --- Map ---

    private fun onMapReady(m: MapLibreMap) {
        map = m
        m.addOnCameraMoveListener(::updatePosition)
        m.addOnCameraIdleListener(::updatePosition)
        lifecycleScope.launch {
            loadStyle(moveToMap = true)
            // First launch, or no region map yet: offer one right away (D-23).
            if (withContext(Dispatchers.IO) { maps.region() } == null) openChooser()
        }
    }

    private fun addPointsLayer(style: Style) {
        style.addSource(GeoJsonSource(POINTS_SOURCE, points()))
        style.addLayer(
            CircleLayer(POINTS_LAYER, POINTS_SOURCE).withProperties(
                PropertyFactory.circleRadius(7f),
                PropertyFactory.circleColor("#E5484D"),
                PropertyFactory.circleStrokeWidth(2f),
                PropertyFactory.circleStrokeColor("#FFFFFF"),
            ),
        )
    }

    private fun points(): FeatureCollection =
        FeatureCollection.fromFeatures(
            session
                .state()
                .objects.values
                .filter { it.kind == Kinds.POI }
                .mapNotNull { o ->
                    val lat = o.lat ?: return@mapNotNull null
                    val lon = o.lon ?: return@mapNotNull null
                    Feature.fromGeometry(Point.fromLngLat(lon, lat))
                },
        )

    private fun refreshPoints() {
        map?.style?.getSourceAs<GeoJsonSource>(POINTS_SOURCE)?.setGeoJson(points())
    }

    // --- Session (F-16): full local backup, until the storage question is settled ---

    private fun loadOrCreateIdentity(): AuthorId {
        val prefs = getSharedPreferences("ostie", MODE_PRIVATE)
        prefs.getString("author", null)?.let { return AuthorId(it) }
        val created = AuthorId.new()
        prefs.edit().putString("author", created.value).apply()
        return created
    }

    private fun loadOrCreateSession(): Session {
        val loaded = sessions.loadLatest()
        // The unreadable file stays on the phone: say so rather than start again without a word.
        if (loaded.unreadable > 0) toast(getString(R.string.session_unreadable))
        return loaded.session ?: Session.create(getString(R.string.default_session_name), me, clock)
    }

    private fun saveSession() {
        try {
            sessions.save(session)
        } catch (e: IOException) {
            toast(getString(R.string.session_save_failed))
        }
    }

    private fun toast(text: String) = Toast.makeText(this, text, Toast.LENGTH_SHORT).show()

    override fun onPause() {
        saveSession()
        super.onPause()
    }

    override fun onLowMemory() {
        super.onLowMemory()
        mapView.onLowMemory()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        mapView.onSaveInstanceState(outState)
    }

    private companion object {
        const val POINTS_SOURCE = "ostie-points"
        const val POINTS_LAYER = "ostie-points-layer"
        const val FRAME_PADDING_PX = 32
        const val MAX_HITS = 20

        // Going to a result from a wide view zooms in to about 1 km squares; a closer view is kept.
        const val GO_TO_MIN_ZOOM = 13.0

        // Without a region map: Europe, where every catalogue region is for now. To revisit when the
        // first-launch choice shows the catalogue (it can frame the regions on offer instead).
        val WIDE_VIEW: CameraPosition =
            CameraPosition
                .Builder()
                .target(LatLng(48.0, 8.0))
                .zoom(3.0)
                .build()
        const val EMPTY_STYLE =
            """{"version":8,"sources":{},"layers":[{"id":"background","type":"background","paint":{"background-color":"#EDEAE2"}}]}"""
    }
}

/** MapView has its own lifecycle calls; this forwards the activity's to it. */
private class MapViewLifecycle(
    private val mapView: MapView,
) : DefaultLifecycleObserver {
    override fun onStart(owner: LifecycleOwner) = mapView.onStart()

    override fun onResume(owner: LifecycleOwner) = mapView.onResume()

    override fun onPause(owner: LifecycleOwner) = mapView.onPause()

    override fun onStop(owner: LifecycleOwner) = mapView.onStop()

    override fun onDestroy(owner: LifecycleOwner) = mapView.onDestroy()
}
