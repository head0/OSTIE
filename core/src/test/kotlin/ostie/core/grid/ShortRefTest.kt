package ostie.core.grid

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ShortRefTest {
    private val luxembourgVille = LatLon(49.6116, 6.1319) // 32U KV 92814 99399

    @Test
    fun referenceCourteDepuisMgrs() {
        val ref = ShortRef.of(Mgrs.from(luxembourgVille))
        assertEquals("92 99-6", ref.format())
        assertEquals("92 99", ShortRef.of(Mgrs.from(luxembourgVille), withKey = false).format())
    }

    @Test
    fun pavéNumérique() {
        assertEquals(1, Keypad.keyOf(0, 0))
        assertEquals(3, Keypad.keyOf(999, 0))
        assertEquals(5, Keypad.keyOf(500, 500))
        assertEquals(7, Keypad.keyOf(0, 999))
        assertEquals(9, Keypad.keyOf(999, 999))
    }

    @Test
    fun lectureALaVoix() {
        assertEquals(ShortRef(47, 12, 7), ShortRef.parse("47 12-7"))
        assertEquals(ShortRef(47, 12, 7), ShortRef.parse("47 12 7"))
        assertEquals(ShortRef(47, 12, null), ShortRef.parse("4712"))
    }

    @Test
    fun resolutionUniquePresDeChezSoi() {
        val ref = ShortRef.parse("92 99-6")
        val found = ShortRefResolver.resolve(ref, near = LatLon(49.60, 6.12), radiusMeters = 5_000.0)
        assertNotNull(found)
        assertEquals("32UKV", found.mgrs.square100km)
        assertTrue(UtmProjection.distanceMeters(found.position, luxembourgVille) < 400)
    }

    @Test
    fun ambiguiteALaLimiteDesFuseaux() {
        // Le méridien 6° E sépare les fuseaux 31 et 32 en plein Luxembourg :
        // une même référence courte peut exister des deux côtés à quelques dizaines de km.
        val near = LatLon(49.5, 6.0)
        val ref = ShortRef.of(Mgrs.from(LatLon(49.5, 6.0001)), withKey = false)
        val candidates = ShortRefResolver.candidates(ref, near, radiusMeters = 50_000.0)
        assertTrue(candidates.size > 1, "attendu plusieurs candidats, trouvé $candidates")
        assertTrue(candidates.map { it.mgrs.zone }.toSet().containsAll(setOf(31, 32)))
        assertNull(ShortRefResolver.resolve(ref, near, radiusMeters = 50_000.0))
        // En réduisant le rayon, l'ambiguïté disparaît.
        assertNotNull(ShortRefResolver.resolve(ref, near, radiusMeters = 2_000.0))
    }

    @Test
    fun affichageCompletQuandLEcranChevaucheDeuxFuseaux() {
        val ecranAMeridien = listOf(LatLon(49.55, 5.95), LatLon(49.55, 6.05), LatLon(49.45, 5.95), LatLon(49.45, 6.05))
        assertTrue(GridDisplay.needsFullReference(ecranAMeridien))
        val ecranEnVille = listOf(LatLon(49.605, 6.125), LatLon(49.605, 6.14), LatLon(49.595, 6.125), LatLon(49.595, 6.14))
        assertFalse(GridDisplay.needsFullReference(ecranEnVille))
    }

    @Test
    fun niveauSelonLeZoom() {
        assertEquals(GridDisplay.Level.FULL_MGRS, GridDisplay.levelFor(50_000.0))
        assertEquals(GridDisplay.Level.KM_SQUARES, GridDisplay.levelFor(5_000.0))
        assertEquals(GridDisplay.Level.KEYPAD, GridDisplay.levelFor(800.0))
    }
}
