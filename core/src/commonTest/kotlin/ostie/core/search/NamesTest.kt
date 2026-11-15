package ostie.core.search

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class NamesTest {
    @Test
    fun F21_cutsATextIntoPlainWords() {
        val words = listOf("route", "de", "peppange", "a", "bettembourg")
        assertEquals(words, Names.words("Route de Peppange, à Bettembourg"))
        assertEquals(listOf("letzebuerg"), Names.words("Lëtzebuerg"))
        assertEquals(listOf("esch", "sur", "alzette"), Names.words("Esch-sur-Alzette"))
        assertEquals(listOf("strasse", "l", "oeuvre"), Names.words("Straße l'Œuvre"))
    }

    @Test
    fun F21_anAddressGivesItsHouseNumber() {
        val expected = NameQuery("route* de* peppange* bettembourg*", "31")
        assertEquals(expected, Names.query("31 route de Peppange à Bettembourg"))
        assertEquals(expected, Names.query("Route de Peppange 31, Bettembourg"))
        assertEquals(NameQuery("rue* gare*", "12a"), Names.query("12a rue gare"))
    }

    @Test
    fun F21_aNameAloneHasNoHouseNumber() {
        assertEquals(NameQuery("marseille*", null), Names.query("Marseille"))
        assertEquals(NameQuery("mars*", null), Names.query(" mars "))
    }

    @Test
    fun F21_nothingToLookUp() {
        assertNull(Names.query(""))
        assertNull(Names.query("31"))
        assertNull(Names.query("à"))
    }
}
