package ostie.app

import android.Manifest
import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.GeomagneticField
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import android.view.KeyEvent
import android.view.Surface
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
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
import org.maplibre.android.style.expressions.Expression
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.layers.SymbolLayer
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.LineString
import org.maplibre.geojson.Point
import ostie.core.AuthorId
import ostie.core.Fields
import ostie.core.HybridClock
import ostie.core.Kinds
import ostie.core.LinePath
import ostie.core.MapObject
import ostie.core.ObjectId
import ostie.core.PointSymbols
import ostie.core.Session
import ostie.core.grid.CoordinateFormat
import ostie.core.grid.GridDisplay
import ostie.core.grid.LatLon
import ostie.core.grid.Mgrs
import ostie.core.grid.RangeRings
import ostie.core.grid.ShortRef
import ostie.core.grid.UtmProjection
import ostie.core.map.MapInfo
import ostie.core.map.Terrain
import ostie.core.module.BuiltinModules
import ostie.core.search.Hit
import ostie.core.search.Place
import ostie.core.search.Search
import java.io.File
import java.io.IOException
import kotlin.math.hypot
import kotlin.math.roundToInt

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
    private var formats by mutableStateOf<FormatsState?>(null)
    private var coordinateFormat by mutableStateOf(CoordinateFormat.MGRS)
    private var myLocation by mutableStateOf<LatLon?>(null)
    private var navTarget by mutableStateOf<LatLon?>(null)

    /** Where the top of the screen points, in degrees from magnetic north; `null` without a compass. */
    private var heading by mutableStateOf<Int?>(null)

    private val sessions by lazy { SessionStore(File(filesDir, "sessions").apply { mkdirs() }, me, clock) }
    private val maps by lazy { MapFiles(this) }
    private val downloader by lazy { MapDownloader(this, maps) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        MapLibre.getInstance(this)
        session = loadOrCreateSession()
        restore(savedInstanceState)
        coordinateFormat =
            CoordinateFormat.entries.firstOrNull { it.name == prefs.getString(FORMAT_KEY, null) }
                ?: CoordinateFormat.MGRS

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
                nav = navInfo(),
                onRecenter = ::recenter,
                onToggleNav = ::toggleNavigation,
                formats = formats,
                shownFormat = coordinateFormat,
                onOpenFormats = ::openFormats,
                onSelectFormat = ::selectFormat,
                onCopyPosition = ::copyPosition,
                onShowFormat = ::showFormat,
                onCloseFormats = { formats = null },
                measure = measure,
                terrain = terrain,
                menuItems = menu?.let { menuItems().map { item -> item.first } },
                menuSelected = menu ?: 0,
                onOpenMenu = ::openMenu,
                onChooseMenu = ::chooseMenu,
                onCloseMenu = { menu = null },
                symbols = symbols,
                onSelectSymbol = { symbols = symbols?.copy(selected = it) },
                onGlyph = { if (it.length <= MAX_GLYPH) symbols = symbols?.copy(glyph = it) },
                onChooseSymbol = ::chooseSymbol,
                onDeletePoint = ::deletePoint,
                onCloseSymbols = { symbols = null },
            )
        }
        // After setContent, which replaces whatever the window held.
        addContentView(keyCatcher, ViewGroup.LayoutParams(1, 1))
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
                val shade = maps.relief()
                // The altitudes are read from the same file the hillshade is drawn from.
                relief?.close()
                relief = shade?.let { ReliefFile.open(it) }
                val style =
                    if (world == null && region == null) null else MapStyle.compose(template, world, region, shade)
                style to region?.let(maps::info)
            }
        if (style == null) toast(getString(R.string.no_map_found))
        m.setStyle(Style.Builder().fromJson(style ?: EMPTY_STYLE)) {
            addPointsLayer(it)
            addTrackLayer(it)
            addMeasureLayer(it)
            addDot(it, TARGET_SOURCE, "#F5A623", navTarget)
            addDot(it, ME_SOURCE, "#1E6FD9", myLocation)
        }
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

    /**
     * An invisible view that holds the focus while a panel is open. After a touch, Android uses
     * the first arrow key to find a view to focus and swallows it; with the focus already held,
     * that first press reaches the panel.
     */
    private val keyCatcher by lazy {
        View(this).apply {
            isFocusable = true
            isFocusableInTouchMode = true
            defaultFocusHighlightEnabled = false
        }
    }

    private fun openChooser() {
        keyCatcher.requestFocus()
        search = null
        formats = null
        menu = null
        symbols = null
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
        formats = null
        menu = null
        symbols = null
        // Opened again each time: the region map, and its names, may have changed since.
        names?.close()
        names = maps.names()?.let { NamesIndex.open(it) }
        search = SearchState(hits = find(""))
    }

    private fun setQuery(query: String) {
        search = SearchState(query, find(query))
    }

    /** The place under the crosshair. */
    private fun crosshair(): LatLon? {
        val target = map?.cameraPosition?.target?.wrap() ?: return null
        return runCatching { LatLon(target.latitude, target.longitude) }.getOrNull()
    }

    private var names: NamesIndex? = null

    /**
     * Coordinates read from `query`, the user's own points, then the places, streets and addresses
     * of the region map, measured from the centre of the view.
     */
    private fun find(query: String): List<Hit> {
        val near = crosshair() ?: return emptyList()
        val places =
            session
                .state()
                .objects.values
                .filter { it.kind == Kinds.POI }
                .mapNotNull { o -> runCatching { Place(o.name!!, LatLon(o.lat!!, o.lon!!)) }.getOrNull() }
        // shortcut: the names file is read on the main thread, a few milliseconds per key typed;
        // move it off if typing ever stutters on a slow phone.
        val named = names?.find(query, near, MAX_HITS).orEmpty()
        return (Search.find(query, near, places) + named).take(MAX_HITS)
    }

    private fun selectHit(index: Int) {
        val state = search ?: return
        if (state.hits.isNotEmpty()) search = state.copy(selected = index.coerceIn(0, state.hits.lastIndex))
    }

    /** Centres the map on the result, under the crosshair, and closes the search. */
    private fun goToHit(index: Int) {
        val hit = search?.hits?.getOrNull(index) ?: return
        search = null
        goTo(hit.position)
    }

    private fun goTo(place: LatLon) {
        val m = map ?: return
        val zoom = maxOf(m.cameraPosition.zoom, GO_TO_MIN_ZOOM)
        m.animateCamera(CameraUpdateFactory.newLatLngZoom(LatLng(place.lat, place.lon), zoom))
    }

    // --- Coordinate formats (F-23) ---

    private val prefs by lazy { getSharedPreferences("ostie", MODE_PRIVATE) }

    private fun openFormats() {
        val place = crosshair() ?: return
        keyCatcher.requestFocus()
        closeChooser()
        search = null
        menu = null
        symbols = null
        formats = FormatsState(place, coordinateFormat.ordinal)
    }

    private fun selectFormat(index: Int) {
        formats = formats?.copy(selected = index.coerceIn(0, CoordinateFormat.entries.lastIndex))
    }

    /** Copies the position in the selected format, ready to paste in a message. */
    private fun copyPosition() {
        val state = formats ?: return
        val text = CoordinateFormat.entries[state.selected].format(state.place)
        getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("OSTIE", text))
        toast(getString(R.string.copied))
        formats = null
    }

    /** Makes the selected format the one the app shows, and remembers it. */
    private fun showFormat() {
        val state = formats ?: return
        coordinateFormat = CoordinateFormat.entries[state.selected]
        prefs.edit().putString(FORMAT_KEY, coordinateFormat.name).apply()
        formats = null
        updatePosition()
    }

    private fun handleFormatsKey(keyCode: Int): Boolean {
        val state = formats ?: return false
        when (keyCode) {
            KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_VOLUME_UP -> selectFormat(state.selected - 1)
            KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_VOLUME_DOWN -> selectFormat(state.selected + 1)
            KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER -> copyPosition()
            KeyEvent.KEYCODE_BUTTON_X -> showFormat()
            KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_BACK -> formats = null
            else -> return false
        }
        return true
    }

    // --- My position (F-02) and navigation to a point (F-04) ---

    private val locationManager by lazy { getSystemService(LocationManager::class.java) }
    private val sensorManager by lazy { getSystemService(SensorManager::class.java) }
    private val askLocation =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) startLocation()
        }
    private val onLocation =
        LocationListener { fix ->
            myLocation = runCatching { LatLon(fix.latitude, fix.longitude) }.getOrNull()
            moveDot(ME_SOURCE, myLocation)
            myLocation?.let(::recordFix)
        }

    private val compass =
        object : SensorEventListener {
            private val matrix = FloatArray(9)
            private val onScreen = FloatArray(9)
            private val angles = FloatArray(3)

            // shortcut: right when the phone is held roughly flat, like a hand compass; upgrade if it
            // must also work held upright.
            override fun onSensorChanged(event: SensorEvent) {
                SensorManager.getRotationMatrixFromVector(matrix, event.values)
                // The sensor knows the phone, not the screen: turn its axes with the display (landscape).
                val (x, y) =
                    when (display?.rotation) {
                        Surface.ROTATION_90 -> SensorManager.AXIS_Y to SensorManager.AXIS_MINUS_X
                        Surface.ROTATION_180 -> SensorManager.AXIS_MINUS_X to SensorManager.AXIS_MINUS_Y
                        Surface.ROTATION_270 -> SensorManager.AXIS_MINUS_Y to SensorManager.AXIS_X
                        else -> SensorManager.AXIS_X to SensorManager.AXIS_Y
                    }
                SensorManager.remapCoordinateSystem(matrix, x, y, onScreen)
                SensorManager.getOrientation(onScreen, angles)
                val degrees = Math.toDegrees(angles[0].toDouble()).roundToInt()
                if (degrees != heading) heading = degrees
            }

            override fun onAccuracyChanged(
                sensor: Sensor?,
                accuracy: Int,
            ) = Unit
        }

    private fun hasLocationPermission() =
        checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED

    /** GPS only: nothing is asked from the network (offline, and nothing leaves the phone). */
    @SuppressLint("MissingPermission")
    private fun startLocation() {
        if (!hasLocationPermission()) return
        // A device without GPS has no such provider: the app then simply has no position.
        runCatching { locationManager.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1000L, 0f, onLocation) }
    }

    /** The compass only runs while navigating. */
    private fun updateCompass() {
        sensorManager.unregisterListener(compass)
        if (navTarget == null) {
            heading = null
            return
        }
        sensorManager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)?.let {
            sensorManager.registerListener(compass, it, SensorManager.SENSOR_DELAY_UI)
        }
    }

    private fun recenter() {
        if (!hasLocationPermission()) {
            askLocation.launch(Manifest.permission.ACCESS_FINE_LOCATION)
            return
        }
        val me = myLocation
        if (me == null) toast(getString(R.string.waiting_gps)) else goTo(me)
    }

    /** Starts navigating to the place under the crosshair, or stops. */
    private fun toggleNavigation() {
        navTarget = if (navTarget == null) crosshair() else null
        moveDot(TARGET_SOURCE, navTarget)
        updateCompass()
        if (navTarget != null && !hasLocationPermission()) {
            askLocation.launch(Manifest.permission.ACCESS_FINE_LOCATION)
        }
    }

    /**
     * Distance, magnetic bearing (true bearing minus the declination of the World Magnetic Model,
     * computed offline) and the arrow's angle on screen.
     */
    private fun navInfo(): NavInfo? {
        val target = navTarget ?: return null
        val me = myLocation ?: return NavInfo()
        val magnetic = magneticBearing(me, target)
        return NavInfo(
            UtmProjection.distanceMeters(me, target),
            magnetic.roundToInt() % 360,
            heading?.let { (magnetic - it).toFloat() },
        )
    }

    /** True bearing minus the declination of the World Magnetic Model at `from`, computed offline. */
    private fun magneticBearing(
        from: LatLon,
        to: LatLon,
    ): Double {
        val declination =
            GeomagneticField(from.lat.toFloat(), from.lon.toFloat(), 0f, System.currentTimeMillis()).declination
        return (UtmProjection.bearingDegrees(from, to) - declination + 360) % 360
    }

    // --- Measure (F-19) ---

    // shortcut: a measure lives on the screen only; save it in the session (Kinds.MEASURE) when
    // measures must be kept or shared.
    private var measureFrom: LatLon? = null
    private var measure by mutableStateOf<MeasureInfo?>(null)

    /** Starts measuring from the place under the crosshair, or stops. */
    private fun toggleMeasure() {
        measureFrom = if (measureFrom == null) crosshair() else null
        updateMeasure()
        updateTerrain()
    }

    // --- Relief (D-19): altitude, elevation profile, line of sight ---

    private var relief: ReliefFile? = null
    private var terrain by mutableStateOf<TerrainInfo?>(null)

    /**
     * The ground along the measure: profile, height gain and loss, line of sight. Worked out when
     * the map stops moving, not at every frame of a drag: it reads several tiles.
     */
    private fun updateTerrain() {
        val from = measureFrom
        val to = crosshair()
        val elevations = if (from == null || to == null) null else relief?.profile(from, to, PROFILE_SAMPLES)
        terrain =
            if (from == null || to == null || elevations == null) {
                null
            } else {
                val length = UtmProjection.distanceMeters(from, to)
                TerrainInfo(elevations, Terrain.climb(elevations), Terrain.lineOfSight(elevations, length))
            }
    }

    /** The line from the starting point to the crosshair, and range rings around the starting point. */
    private fun updateMeasure() {
        val from = measureFrom
        val to = crosshair()
        val visible = map?.projection?.visibleRegion?.latLngBounds
        val lines =
            if (from == null || to == null || visible == null) {
                measure = null
                emptyList()
            } else {
                // Round distances, close enough that two rings at least fit on the screen.
                val step = RangeRings.step((visible.latitudeNorth - visible.latitudeSouth) * METERS_PER_DEGREE / 4)
                measure =
                    MeasureInfo(
                        UtmProjection.distanceMeters(from, to),
                        magneticBearing(from, to).roundToInt() % 360,
                        step,
                    )
                (1..RINGS).map { RangeRings.ring(from, it * step) } + listOf(listOf(from, to))
            }
        map?.style?.getSourceAs<GeoJsonSource>(MEASURE_SOURCE)?.setGeoJson(lineFeatures(lines))
    }

    private fun lineFeatures(lines: List<List<LatLon>>): FeatureCollection =
        FeatureCollection.fromFeatures(
            lines.map { line ->
                Feature.fromGeometry(LineString.fromLngLats(line.map { Point.fromLngLat(it.lon, it.lat) }))
            },
        )

    private fun addMeasureLayer(style: Style) {
        style.addSource(GeoJsonSource(MEASURE_SOURCE))
        style.addLayer(
            LineLayer("$MEASURE_SOURCE-layer", MEASURE_SOURCE).withProperties(
                PropertyFactory.lineColor("#A3154F"),
                PropertyFactory.lineWidth(2.5f),
            ),
        )
        updateMeasure()
    }

    // --- My track (F-02) ---

    // shortcut: a track is recorded only while the app is on screen (the GPS stops in onPause);
    // recording with the phone in a pocket needs a foreground service, the next step.
    private var trackId: ObjectId? = null
    private var trackChunk = 0
    private var trackLast: LatLon? = null
    private val trackPending = mutableListOf<LatLon>()

    /** Starts recording where I go, as a new track of the session, or stops. */
    private fun toggleTrack() {
        if (trackId != null) {
            flushTrack()
            trackId = null
            trackLast = null
            toast(getString(R.string.track_stopped))
            return
        }
        if (!hasLocationPermission()) {
            askLocation.launch(Manifest.permission.ACCESS_FINE_LOCATION)
            return
        }
        val count =
            session
                .state()
                .objects.values
                .count { it.kind == Kinds.TRACK } + 1
        trackId = session.createObject(Kinds.TRACK, mapOf(Fields.NAME to getString(R.string.track_name, count)))
        trackChunk = 0
        toast(getString(R.string.track_started))
        myLocation?.let(::recordFix)
    }

    /** Keeps a GPS fix if I moved enough since the last one kept: standing still adds nothing. */
    private fun recordFix(fix: LatLon) {
        if (trackId == null) return
        val last = trackLast
        if (last != null && UtmProjection.distanceMeters(last, fix) < TRACK_MIN_METERS) return
        trackLast = fix
        trackPending += fix
        if (trackPending.size >= TRACK_CHUNK) flushTrack() else refreshTracks()
    }

    /** Writes the points not yet in the session as one more chunk of the track, and saves. */
    private fun flushTrack() {
        val id = trackId ?: return
        if (trackPending.isEmpty()) return
        session.update(id, mapOf(LinePath.field(trackChunk++) to LinePath.encode(trackPending)))
        trackPending.clear()
        saveSession()
        refreshTracks()
    }

    // shortcut: rebuilt from the whole journal at each point kept; keep the lines in memory if a
    // long session makes this slow.
    private fun tracks(): FeatureCollection =
        lineFeatures(
            session
                .state()
                .objects.values
                .filter { it.kind == Kinds.TRACK }
                .map { LinePath.decode(it.fields) + if (it.id == trackId) trackPending else emptyList() }
                .filter { it.size >= 2 },
        )

    private fun refreshTracks() {
        map?.style?.getSourceAs<GeoJsonSource>(TRACKS_SOURCE)?.setGeoJson(tracks())
    }

    private fun addTrackLayer(style: Style) {
        style.addSource(GeoJsonSource(TRACKS_SOURCE, tracks()))
        style.addLayer(
            LineLayer("$TRACKS_SOURCE-layer", TRACKS_SOURCE).withProperties(
                PropertyFactory.lineColor("#1E6FD9"),
                PropertyFactory.lineWidth(3f),
            ),
        )
    }

    // --- Menu: the actions that have no button of their own (F-05) ---

    /** The selected line, or `null` while the menu is closed. */
    private var menu by mutableStateOf<Int?>(null)

    private fun menuItems(): List<Pair<String, () -> Unit>> =
        listOf(
            getString(R.string.point_symbol) to ::openSymbols,
            getString(if (measureFrom == null) R.string.measure else R.string.stop_measure) to ::toggleMeasure,
            getString(if (trackId == null) R.string.record_track else R.string.stop_track) to ::toggleTrack,
            getString(R.string.position_formats) to ::openFormats,
        )

    private fun openMenu() {
        keyCatcher.requestFocus()
        closeChooser()
        search = null
        formats = null
        symbols = null
        menu = 0
    }

    // --- Points with a symbol (F-03, D-14) ---

    private var symbols by mutableStateOf<SymbolsState?>(null)

    // The panel opens on the symbol chosen last; Volume + always drops a plain point. A symbol is
    // always a conscious choice: a forgotten setting must not fill the map with threats (Hugo, 16/11).
    private var lastSymbol = PointSymbols.POINT
    private var lastGlyph = ""

    /** Opens the symbols: for the point under the crosshair if there is one, else for a new point. */
    private fun openSymbols() {
        keyCatcher.requestFocus()
        closeChooser()
        search = null
        formats = null
        menu = null
        val point = pointUnderCrosshair()
        val symbol = if (point == null) lastSymbol else point.fields[Fields.SYMBOL] ?: PointSymbols.POINT
        symbols =
            SymbolsState(
                selected = SYMBOL_CHOICES.indexOf(symbol).coerceAtLeast(0),
                glyph = if (point == null) lastGlyph else point.fields[Fields.GLYPH].orEmpty(),
                target = point?.id,
                targetName = point?.name,
            )
    }

    /** The point drawn under the crosshair, within a finger's width. */
    private fun pointUnderCrosshair(): MapObject? {
        val m = map ?: return null
        val centre = m.projection.toScreenLocation(m.cameraPosition.target ?: return null)
        val reach = POINT_REACH_DP * resources.displayMetrics.density
        return session
            .state()
            .objects.values
            .filter { it.kind == Kinds.POI }
            .mapNotNull { o ->
                val lat = o.lat ?: return@mapNotNull null
                val lon = o.lon ?: return@mapNotNull null
                val at = m.projection.toScreenLocation(LatLng(lat, lon))
                o to hypot(at.x - centre.x, at.y - centre.y)
            }.filter { it.second <= reach }
            .minByOrNull { it.second }
            ?.first
    }

    /** Drops a point with the selected symbol, or gives that symbol to the point under the crosshair. */
    private fun chooseSymbol() {
        val state = symbols ?: return
        val symbol = SYMBOL_CHOICES[state.selected]
        val glyph = if (symbol == PointSymbols.CUSTOM) state.glyph.trim() else ""
        // A custom symbol with nothing typed yet: stay here.
        if (symbol == PointSymbols.CUSTOM && glyph.isEmpty()) return
        symbols = null
        lastSymbol = symbol
        lastGlyph = glyph
        if (state.target == null) {
            dropPointAtCenter(symbolFields(symbol, glyph))
        } else {
            val plain = symbol == PointSymbols.POINT
            session.update(state.target, mapOf(Fields.SYMBOL to if (plain) "" else symbol, Fields.GLYPH to glyph))
            refreshPoints()
        }
    }

    private fun deletePoint() {
        val target = symbols?.target ?: return
        symbols = null
        session.delete(target)
        refreshPoints()
        toast(getString(R.string.point_deleted))
    }

    private fun handleSymbolsKey(keyCode: Int): Boolean {
        val state = symbols ?: return false

        fun move(by: Int) {
            symbols = state.copy(selected = (state.selected + by).coerceIn(0, SYMBOL_CHOICES.lastIndex))
        }
        when (keyCode) {
            KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_VOLUME_UP -> move(-1)
            KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_VOLUME_DOWN -> move(1)
            KeyEvent.KEYCODE_DPAD_UP -> move(-SYMBOL_COLUMNS)
            KeyEvent.KEYCODE_DPAD_DOWN -> move(SYMBOL_COLUMNS)
            KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER -> chooseSymbol()
            KeyEvent.KEYCODE_BUTTON_X -> deletePoint()
            KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_BACK -> symbols = null
            else -> return false
        }
        return true
    }

    private fun chooseMenu(index: Int) {
        val action = menuItems().getOrNull(index)?.second ?: return
        menu = null
        action()
    }

    private fun handleMenuKey(keyCode: Int): Boolean {
        val selected = menu ?: return false
        val last = menuItems().lastIndex
        when (keyCode) {
            KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_VOLUME_UP -> menu = (selected - 1).coerceAtLeast(0)
            KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_VOLUME_DOWN -> menu = (selected + 1).coerceAtMost(last)
            KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER -> chooseMenu(selected)
            KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_BACK, KeyEvent.KEYCODE_BUTTON_START -> menu = null
            else -> return false
        }
        return true
    }

    // --- Physical buttons (F-05) ---

    /**
     * The chooser and the position panel take their keys before the views do: Compose would
     * otherwise use the arrows to move its own focus, and they would never select a line.
     */
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (chooser == null && formats == null && menu == null && symbols == null) {
            return super.dispatchKeyEvent(event)
        }
        // Keys act when pressed; their release is swallowed so it does not click what Compose has focused.
        if (event.action != KeyEvent.ACTION_DOWN) return true
        val key = event.keyCode
        val handled = (chooser != null && handleChooserKey(key)) || handleFormatsKey(key) || handleMenuKey(key)
        return handled || handleSymbolsKey(key) || super.dispatchKeyEvent(event)
    }

    override fun onKeyDown(
        keyCode: Int,
        event: KeyEvent,
    ): Boolean {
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
            BuiltinModules.RECENTER -> recenter()
            BuiltinModules.NAVIGATE -> toggleNavigation()
            BuiltinModules.CHOOSE_MAP -> openChooser()
            BuiltinModules.SEARCH -> openSearch()
            BuiltinModules.POSITION_FORMATS -> openFormats()
            BuiltinModules.MEASURE -> toggleMeasure()
            BuiltinModules.TRACK -> toggleTrack()
            BuiltinModules.POINT_SYMBOL -> openSymbols()
            BuiltinModules.MENU -> openMenu()
            else -> toast(getString(R.string.coming_action, actionId))
        }
    }

    /** Drops a point under the crosshair: a plain one, unless the symbol panel gives its fields. */
    private fun dropPointAtCenter(symbol: Map<String, String> = emptyMap()) {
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
            ) + symbol,
        )
        refreshPoints()
        val where = positionAt(target, map?.projection?.visibleRegion?.latLngBounds)
        val text = listOfNotNull(where?.short, where?.full).joinToString(" · ")
        toast(getString(R.string.point_dropped, count, text))
    }

    /** A symbol as the fields of a new point; nothing for a plain point. */
    private fun symbolFields(
        symbol: String,
        glyph: String,
    ): Map<String, String> =
        when (symbol) {
            PointSymbols.POINT -> emptyMap()
            PointSymbols.CUSTOM -> mapOf(Fields.SYMBOL to symbol, Fields.GLYPH to glyph)
            else -> mapOf(Fields.SYMBOL to symbol)
        }

    // --- Position under the crosshair (F-03, F-15) ---

    private fun updatePosition() {
        val m = map ?: return
        val target = m.cameraPosition.target ?: return
        position = positionAt(target, m.projection.visibleRegion.latLngBounds)
        updateMeasure()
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
        val here = runCatching { LatLon(p.latitude, p.longitude) }.getOrNull() ?: return null
        val mgrs = runCatching { Mgrs.from(here) }.getOrNull() ?: return null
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
        // The first line follows the chosen format (F-23); the short reference stays the grid's (D-10).
        // shortcut: the altitude is read on the main thread, one cached tile at a time;
        // move it off if panning stutters.
        val altitude = relief?.elevation(here)?.roundToInt()
        return MapPosition(coordinateFormat.format(here), if (ambiguous) null else ShortRef.of(mgrs).format(), altitude)
    }

    // --- Map ---

    private fun onMapReady(m: MapLibreMap) {
        map = m
        m.addOnCameraMoveListener(::updatePosition)
        m.addOnCameraIdleListener(::updatePosition)
        m.addOnCameraIdleListener(::updateTerrain)
        lifecycleScope.launch {
            loadStyle(moveToMap = true)
            // First launch, or no region map yet: offer one right away (D-23).
            if (withContext(Dispatchers.IO) { maps.region() } == null) openChooser()
        }
    }

    private fun addPointsLayer(style: Style) {
        val density = resources.displayMetrics.density
        for (symbol in PointSymbols.all) style.addImage(symbol.id, SymbolIcons.bitmap(symbol.id, null, density))
        style.addSource(GeoJsonSource(POINTS_SOURCE, points(style)))
        style.addLayer(
            SymbolLayer(POINTS_LAYER, POINTS_SOURCE).withProperties(
                PropertyFactory.iconImage(Expression.get(ICON)),
                // Points are the user's own marks: never hidden to make room for another.
                PropertyFactory.iconAllowOverlap(true),
                PropertyFactory.iconIgnorePlacement(true),
            ),
        )
    }

    /** The points with the name of their image; the image of a custom symbol is drawn when first met. */
    private fun points(style: Style?): FeatureCollection =
        FeatureCollection.fromFeatures(
            session
                .state()
                .objects.values
                .filter { it.kind == Kinds.POI }
                .mapNotNull { o ->
                    val lat = o.lat ?: return@mapNotNull null
                    val lon = o.lon ?: return@mapNotNull null
                    val glyph = o.fields[Fields.GLYPH]
                    val icon = SymbolIcons.imageName(o.fields[Fields.SYMBOL], glyph)
                    if (style != null && style.getImage(icon) == null) {
                        val bitmap = SymbolIcons.bitmap(PointSymbols.CUSTOM, glyph, resources.displayMetrics.density)
                        style.addImage(icon, bitmap)
                    }
                    Feature.fromGeometry(Point.fromLngLat(lon, lat)).also { it.addStringProperty(ICON, icon) }
                },
        )

    /** A round mark on the map: my position, the navigation target. Hidden while `at` is `null`. */
    private fun addDot(
        style: Style,
        id: String,
        color: String,
        at: LatLon?,
    ) {
        style.addSource(GeoJsonSource(id, dot(at)))
        style.addLayer(
            CircleLayer("$id-layer", id).withProperties(
                PropertyFactory.circleRadius(7f),
                PropertyFactory.circleColor(color),
                PropertyFactory.circleStrokeWidth(2f),
                PropertyFactory.circleStrokeColor("#FFFFFF"),
            ),
        )
    }

    private fun dot(at: LatLon?): FeatureCollection =
        FeatureCollection.fromFeatures(
            listOfNotNull(at?.let { Feature.fromGeometry(Point.fromLngLat(it.lon, it.lat)) }),
        )

    private fun moveDot(
        id: String,
        at: LatLon?,
    ) {
        map?.style?.getSourceAs<GeoJsonSource>(id)?.setGeoJson(dot(at))
    }

    private fun refreshPoints() {
        map?.style?.let { it.getSourceAs<GeoJsonSource>(POINTS_SOURCE)?.setGeoJson(points(it)) }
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

    override fun onResume() {
        super.onResume()
        startLocation()
        updateCompass()
    }

    override fun onPause() {
        locationManager.removeUpdates(onLocation)
        sensorManager.unregisterListener(compass)
        flushTrack()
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
        // Android rebuilds the screen on its own (dark mode, language, text size, split screen):
        // what was going on must go on, not stop without a word.
        trackId?.let { outState.putString(TRACK_KEY, it.value) }
        measureFrom?.let { outState.putDoubleArray(MEASURE_KEY, doubleArrayOf(it.lat, it.lon)) }
        navTarget?.let { outState.putDoubleArray(TARGET_KEY, doubleArrayOf(it.lat, it.lon)) }
    }

    /** Picks up the track being recorded, the measure and the navigation target after a rebuild. */
    private fun restore(saved: Bundle?) {
        saved ?: return

        fun place(key: String) = saved.getDoubleArray(key)?.let { runCatching { LatLon(it[0], it[1]) }.getOrNull() }
        measureFrom = place(MEASURE_KEY)
        navTarget = place(TARGET_KEY)
        val track =
            saved.getString(TRACK_KEY)?.let { id ->
                session.state().objects[ObjectId(id)]?.takeIf { it.kind == Kinds.TRACK }
            } ?: return
        trackId = track.id
        trackChunk = LinePath.nextIndex(track.fields)
        trackLast = LinePath.decode(track.fields).lastOrNull()
    }

    private companion object {
        const val POINTS_SOURCE = "ostie-points"
        const val POINTS_LAYER = "ostie-points-layer"
        const val ICON = "icon"
        const val POINT_REACH_DP = 24
        const val MAX_GLYPH = 8
        const val ME_SOURCE = "ostie-me"
        const val MEASURE_SOURCE = "ostie-measure"
        const val PROFILE_SAMPLES = 120
        const val TRACKS_SOURCE = "ostie-tracks"
        const val TRACK_MIN_METERS = 10.0
        const val TRACK_CHUNK = 20
        const val RINGS = 4
        const val METERS_PER_DEGREE = 111_320.0
        const val TARGET_SOURCE = "ostie-target"
        const val FRAME_PADDING_PX = 32
        const val MAX_HITS = 20
        const val FORMAT_KEY = "coordinate-format"
        const val TRACK_KEY = "track"
        const val MEASURE_KEY = "measure-from"
        const val TARGET_KEY = "nav-target"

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
