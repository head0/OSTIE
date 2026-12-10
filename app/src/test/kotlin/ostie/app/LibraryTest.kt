package ostie.app

import android.view.KeyEvent
import ostie.core.AuthorId
import ostie.core.Fields
import ostie.core.HybridClock
import ostie.core.Kinds
import ostie.core.LinePath
import ostie.core.Session
import ostie.core.grid.LatLon
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Block I2 (D-64, point 8): the short menu, the lists of my points and my tracks, the sheet of each. */
class LibraryTest {
    private val hugo = AuthorId("hugo")
    private val session =
        run {
            var t = 1_000L
            Session.create("Ernz valley", hugo, HybridClock(hugo) { t++ })
        }
    private val crosshair = LatLon(49.80, 6.30)

    private fun point(
        name: String,
        lat: Double,
        lon: Double,
    ) = session.createObject(
        Kinds.POI,
        mapOf(Fields.NAME to name, Fields.LAT to lat.toString(), Fields.LON to lon.toString()),
    )

    private fun items(
        tab: LibraryTab,
        hidden: Set<ostie.core.ObjectId> = emptySet(),
    ) = libraryItems(session.state().objects.values, tab, crosshair, { _, _ -> 45.0 }, hidden)

    @Test
    fun theShortMenuLeadsToMyThingsMyMapsAndEveryOtherAction() {
        assertEquals(
            listOf("My points and tracks", "My maps", "All actions"),
            ShortMenuLine.entries.map { textOf(it.label) },
        )
        assertEquals(
            listOf("Mes points et traces", "Mes cartes", "Toutes les actions"),
            ShortMenuLine.entries.map { textOf(it.label, "values-fr") },
        )
    }

    @Test
    fun theListOfPointsGoesFromTheNearestToTheCrosshairOutwards() {
        val far = point("Far", 49.90, 6.30)
        val near = point("Near", 49.801, 6.30)
        session.createObject(Kinds.TRACK, mapOf(Fields.NAME to "Track 1"))

        val list = items(LibraryTab.POINTS)

        assertEquals(listOf(near, far), list.map { it.id })
        assertEquals("Near", list[0].name)
        assertEquals(111.0, list[0].distance!!, 1.0)
        assertEquals(45, list[0].bearing)
        assertNull(list[0].length)
        assertTrue(list.all { it.shown })
    }

    @Test
    fun aTrackShowsItsLengthAndHowFarItsStartIs() {
        val id = session.createObject(Kinds.TRACK, mapOf(Fields.NAME to "Track 1"))
        val path = listOf(LatLon(49.801, 6.30), LatLon(49.802, 6.30), LatLon(49.803, 6.30))
        session.update(id, mapOf(LinePath.field(0) to LinePath.encode(path)))
        // A track started without a single fix yet has nowhere to be: it is listed all the same.
        val empty = session.createObject(Kinds.TRACK, mapOf(Fields.NAME to "Track 2"))
        point("Point 1", 49.80, 6.30)

        val list = items(LibraryTab.TRACKS)

        assertEquals(listOf(id, empty), list.map { it.id })
        assertEquals(222.0, list[0].length!!, 2.0)
        assertEquals(111.0, list[0].distance!!, 1.0)
        assertNull(list[1].distance)
    }

    @Test
    fun anObjectHiddenWithItsEyeIsStillListed() {
        val a = point("A", 49.801, 6.30)
        val list = items(LibraryTab.POINTS, hidden = setOf(a))
        assertEquals(listOf(a), list.map { it.id })
        assertFalse(list[0].shown)
    }

    @Test
    fun aPointSheetOffersTheActionsOfTheMockUp() {
        assertEquals(
            listOf(
                "Go there",
                "See on the map",
                "Change the symbol",
                "Rename",
                "Copy the position",
                "On the map",
                "Delete",
            ),
            sheetActions(LibraryTab.POINTS, canDelete = true).map { textOf(it.label) },
        )
        assertEquals(
            listOf("On the map", "See on the map", "Rename", "Delete"),
            sheetActions(LibraryTab.TRACKS, canDelete = true).map { textOf(it.label) },
        )
        // Only its creator deletes an object (D-42): no line that would refuse.
        assertFalse(SheetAction.DELETE in sheetActions(LibraryTab.POINTS, canDelete = false))
        for (action in SheetAction.entries) assertTrue(textOf(action.label, "values-fr")!!.isNotBlank())
    }

    @Test
    fun theKeysWalkTheLinesAndTheTabs() {
        assertEquals(ListKey.Move(-1), listKey(KeyEvent.KEYCODE_DPAD_UP))
        assertEquals(ListKey.Move(1), listKey(KeyEvent.KEYCODE_VOLUME_DOWN))
        assertEquals(ListKey.Tab(1), listKey(KeyEvent.KEYCODE_DPAD_RIGHT))
        assertEquals(ListKey.Tab(-1), listKey(KeyEvent.KEYCODE_DPAD_LEFT))
        assertEquals(ListKey.Confirm, listKey(KeyEvent.KEYCODE_DPAD_CENTER))
        assertEquals(ListKey.Confirm, listKey(KeyEvent.KEYCODE_BUTTON_A))
        assertEquals(ListKey.Eye, listKey(KeyEvent.KEYCODE_BUTTON_X))
        assertEquals(ListKey.Back, listKey(KeyEvent.KEYCODE_BUTTON_B))
        assertEquals(ListKey.Back, listKey(KeyEvent.KEYCODE_BACK))
        assertEquals(ListKey.Close, listKey(KeyEvent.KEYCODE_BUTTON_START))
        assertNull(listKey(KeyEvent.KEYCODE_A))
    }

    @Test
    fun theTextsOfTheListsAreInBothLanguages() {
        for (id in listOf(
            R.string.tab_points,
            R.string.tab_tracks,
            R.string.nothing_yet,
            R.string.hide_all,
            R.string.show_all,
            R.string.distance_bearing,
            R.string.delete_for_good,
            R.string.state_yes,
            R.string.state_no,
        )) {
            assertTrue(textOf(id)!!.isNotBlank())
            assertTrue(textOf(id, "values-fr")!!.isNotBlank())
        }
    }
}
