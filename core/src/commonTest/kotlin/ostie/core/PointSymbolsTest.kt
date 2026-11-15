package ostie.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PointSymbolsTest {
    @Test
    fun D14_everySymbolHasItsOwnId() {
        val ids = PointSymbols.all.map { it.id }
        assertEquals(ids.size, ids.toSet().size)
        assertTrue(PointSymbols.CUSTOM !in ids)
    }

    @Test
    fun D14_natoSymbolsCarryTheir2525Code() {
        assertEquals(16, PointSymbols.nato.size)
        assertEquals("SFGPUCI--------", PointSymbols.find("nato.friend.infantry")?.sidc)
        assertEquals("SHGPUCA--------", PointSymbols.find("nato.hostile.armour")?.sidc)
        assertEquals("SNGPU----------", PointSymbols.find("nato.neutral.unit")?.sidc)
        assertEquals("SUGPUSM--------", PointSymbols.find("nato.unknown.medical")?.sidc)
        for (symbol in PointSymbols.nato) assertEquals(15, symbol.sidc?.length, symbol.id)
    }

    @Test
    fun D14_anUnknownSymbolIsNotFound() {
        assertNull(PointSymbols.find("nato.friend.submarine"))
        assertNull(PointSymbols.find(null))
    }
}
