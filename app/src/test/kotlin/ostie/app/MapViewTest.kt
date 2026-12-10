package ostie.app

import ostie.core.map.MapLook
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Block I3 (D-64 points 5 to 7, D-72): one chosen view for all the maps, and the Map panel. */
class MapViewTest {
    // Top first, as the maps are listed: a drawn map, a photo, another drawn map.
    private val drawnPhotoDrawn = listOf(true, false, true)

    @Test
    fun theFourViewsInOrderInBothLanguages() {
        assertEquals(
            listOf("Map", "Photo", "Lines over photo", "See-through photo"),
            MapViewMode.entries.map { textOf(it.label) },
        )
        assertEquals(
            listOf("Carte", "Photo", "Lignes sur photo", "Photo transparente"),
            MapViewMode.entries.map { textOf(it.label, "values-fr") },
        )
    }

    @Test
    fun mapView_theDrawnMapsOverThePhotos() {
        // Lowest first: the photo, then the two drawn maps, the first of the list on top.
        assertEquals(
            listOf(1 to MapLook(), 2 to MapLook(), 0 to MapLook()),
            arrange(drawnPhotoDrawn, MapViewMode.MAP, 50),
        )
    }

    @Test
    fun photoView_thePhotosOverTheDrawnMaps() {
        assertEquals(
            listOf(2 to MapLook(), 0 to MapLook(), 1 to MapLook()),
            arrange(drawnPhotoDrawn, MapViewMode.PHOTO, 50),
        )
    }

    @Test
    fun linesOverPhoto_theDrawnMapsAsLinesOnlyOverThePhotos() {
        val lines = MapLook(linesOnly = true)
        assertEquals(
            listOf(1 to MapLook(), 2 to lines, 0 to lines),
            arrange(drawnPhotoDrawn, MapViewMode.LINES_OVER_PHOTO, 50),
        )
    }

    @Test
    fun seeThroughPhoto_thePhotosOverTheDrawnMapsAtTheChosenPercent() {
        assertEquals(
            listOf(2 to MapLook(), 0 to MapLook(), 1 to MapLook(opacity = 0.3)),
            arrange(drawnPhotoDrawn, MapViewMode.SEE_THROUGH, 30),
        )
    }

    @Test
    fun withoutAPhotoEveryViewIsTheMap() {
        for (mode in MapViewMode.entries) {
            assertEquals(listOf(1 to MapLook(), 0 to MapLook()), arrange(listOf(true, true), mode, 50))
        }
    }

    @Test
    fun volumeDownGoesRoundTheViewsOnlyWithAPhoto() {
        assertEquals(MapViewMode.PHOTO, nextView(MapViewMode.MAP, hasPhoto = true))
        assertEquals(MapViewMode.MAP, nextView(MapViewMode.SEE_THROUGH, hasPhoto = true))
        assertNull(nextView(MapViewMode.MAP, hasPhoto = false))
    }

    @Test
    fun theViewReliefAndContoursAreKeptAfterARestart() {
        val dir = Files.createTempDirectory("view").toFile()
        val s = MapViewSetting(dir)
        assertEquals(MapViewMode.MAP, s.mode)
        assertTrue(s.relief)
        assertTrue(s.contours)
        s.mode = MapViewMode.SEE_THROUGH
        s.relief = false
        s.contours = false
        val again = MapViewSetting(dir)
        assertEquals(MapViewMode.SEE_THROUGH, again.mode)
        assertFalse(again.relief)
        assertFalse(again.contours)
        // A value this version does not know falls back to the map.
        dir.resolve("map-view").writeText("SOMETHING")
        assertEquals(MapViewMode.MAP, MapViewSetting(dir).mode)
    }

    @Test
    fun theMapPanelLines() {
        val now = MapLayers(MapViewMode.MAP, alpha = 50, grid = true, relief = true, contours = false, hasPhoto = true)
        assertEquals(
            listOf(
                LayerLine.View(MapViewMode.MAP),
                LayerLine.View(MapViewMode.PHOTO),
                LayerLine.View(MapViewMode.LINES_OVER_PHOTO),
                LayerLine.View(MapViewMode.SEE_THROUGH),
                LayerLine.Grid,
                LayerLine.Relief,
                LayerLine.Contours,
                LayerLine.KeepArea,
                LayerLine.AllMyMaps,
            ),
            layerLines(now),
        )
        // The percent of the photo comes under the views, only in the see-through view.
        assertEquals(LayerLine.Alpha, layerLines(now.copy(view = MapViewMode.SEE_THROUGH))[4])
        // Without a photo only the map can be chosen.
        assertEquals(
            listOf(LayerLine.View(MapViewMode.MAP)),
            layerLines(now.copy(hasPhoto = false)).filterIsInstance<LayerLine.View>(),
        )
    }

    @Test
    fun theTextsOfTheMapPanelAreInBothLanguages() {
        for (id in listOf(
            R.string.map_panel_title,
            R.string.what_i_see,
            R.string.photo_visible_at,
            R.string.layer_relief,
            R.string.layer_contours,
            R.string.keep_this_area,
            R.string.all_my_maps,
            R.string.no_photo,
            R.string.view_now,
        )) {
            assertTrue(textOf(id)!!.isNotBlank())
            assertTrue(textOf(id, "values-fr")!!.isNotBlank())
        }
    }
}
