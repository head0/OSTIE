package ostie.core.grid

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.tan
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class GridLinesTest {
    /** Around Luxembourg, across the 6° E meridian between zones 31 and 32. */
    private val acrossSixEast = LatLon(49.5, 5.9) to LatLon(49.7, 6.3)

    /** One metre in degrees of longitude at 49.6° N. */
    private val metreOfLongitude = 1 / (111_320.0 * cos(49.6 * PI / 180))

    private fun lines(
        box: Pair<LatLon, LatLon>,
        step: Int,
    ) = GridLines.lines(box.first, box.second, step)

    @Test
    fun F15_everyVertexIsOnARoundMgrsValue() {
        val views =
            listOf(
                Triple(acrossSixEast, 1_000, "Luxembourg, 1 km"),
                Triple(acrossSixEast, 10_000, "Luxembourg, 10 km"),
                Triple(LatLon(47.0, 3.0) to LatLon(51.0, 9.0), 100_000, "Luxembourg, 100 km"),
                Triple(LatLon(-0.3, -78.6) to LatLon(0.3, -77.9), 10_000, "Ecuador, across the equator"),
                Triple(LatLon(59.0, 2.0) to LatLon(61.0, 7.0), 10_000, "Norway, 31V and 32V"),
                Triple(LatLon(77.0, 5.0) to LatLon(79.0, 25.0), 100_000, "Svalbard"),
                Triple(LatLon(-34.0, 150.9) to LatLon(-33.8, 151.3), 1_000, "Sydney"),
            )
        for ((box, step, name) in views) {
            val found = lines(box, step)
            assertTrue(found.isNotEmpty(), name)
            for (line in found) {
                assertTrue(line.points.size >= 2, "$name: $line")
                for (p in line.points) {
                    val m = Mgrs.from(p)
                    assertEquals(line.zone, m.zone, "$name: zone of $p on ${line.kind} ${line.value}")
                    // MGRS truncates: a point a hair under the line reads one metre less.
                    val digits = (if (line.kind == GridLine.Kind.EASTING) m.easting else m.northing) % step
                    assertTrue(digits == 0 || digits == step - 1, "$name: $p on ${line.kind} ${line.value} reads $m")
                    val u = UtmProjection.toUtm(p, line.zone)
                    val coordinate = if (line.kind == GridLine.Kind.EASTING) u.easting else u.northing
                    assertTrue(abs(coordinate - line.value) < 0.01, "$name: $p is at $coordinate, not ${line.value}")
                }
            }
        }
    }

    @Test
    fun F15_linesStopAtTheZoneMeridian() {
        for (step in listOf(1_000, 10_000)) {
            val found = lines(acrossSixEast, step)
            val west = found.filter { it.zone == 31 }
            val east = found.filter { it.zone == 32 }
            assertEquals(found.size, west.size + east.size)
            for (kind in GridLine.Kind.entries) {
                assertTrue(west.any { it.kind == kind }, "zone 31 has no $kind line at $step m")
                assertTrue(east.any { it.kind == kind }, "zone 32 has no $kind line at $step m")
            }
            // No vertex more than a metre on the wrong side.
            assertTrue(west.all { line -> line.points.all { it.lon <= 6.0 + metreOfLongitude } })
            assertTrue(east.all { line -> line.points.all { it.lon >= 6.0 - metreOfLongitude } })

            // And the northing lines do reach the meridian, from both sides (but for the few that
            // leave the view through its south or north edge first).
            fun endsInsideTheView(p: LatLon) = p.lat > 49.5001 && p.lat < 49.6999
            val fromWest = west.filter { it.kind == GridLine.Kind.NORTHING && endsInsideTheView(it.points.last()) }
            val fromEast = east.filter { it.kind == GridLine.Kind.NORTHING && endsInsideTheView(it.points.first()) }
            assertTrue(fromWest.size >= 2 && fromEast.size >= 2)
            for (line in fromWest) assertTrue(abs(line.points.last().lon - 6.0) < metreOfLongitude, "$line")
            for (line in fromEast) assertTrue(abs(line.points.first().lon - 6.0) < metreOfLongitude, "$line")
        }
    }

    @Test
    fun F15_fixedViewGivesAKnownNumberOfLines() {
        // Luxembourg City. In UTM zone 32 (GeoConvert) the corners of this view are at
        // SW 290417.6 5497086.8, SE 294753.2 5496921.3, NW 290589.1 5501533.0, NE 294921.2 5501367.5.
        // So the eastings 291 to 294 km cross it, and the northings 5497 (only its east half, the
        // south edge slopes) to 5501 km.
        val found = GridLines.lines(LatLon(49.59, 6.10), LatLon(49.63, 6.16), 1_000)
        val eastings = found.filter { it.kind == GridLine.Kind.EASTING }
        val northings = found.filter { it.kind == GridLine.Kind.NORTHING }
        assertEquals(listOf(291_000, 292_000, 293_000, 294_000), eastings.map { it.value })
        assertEquals(listOf(5_497_000, 5_498_000, 5_499_000, 5_500_000, 5_501_000), northings.map { it.value })
        assertTrue(found.all { it.zone == 32 })
        // The 2-digit km numbers of the short reference ("92 99" is in this view, see ShortRefTest).
        assertEquals(listOf("91", "92", "93", "94"), eastings.map { it.label })
        assertEquals(listOf("97", "98", "99", "00", "01"), northings.map { it.label })
    }

    @Test
    fun F15_hundredKilometreLinesCarryTheSquareLetter() {
        val found = GridLines.lines(LatLon(48.5, 6.0), LatLon(50.5, 8.0), 100_000)
        // 32U: column K starts at 200 km, L at 300 km; row V starts at 5 400 km, A at 5 500 km.
        assertEquals(
            listOf("L", "V", "A"),
            found.filter { it.zone == 32 && it.value in listOf(300_000, 5_400_000, 5_500_000) }.map { it.label },
        )
        assertEquals("32ULA", Mgrs.from(LatLon(49.7, 6.4)).square100km)
    }

    @Test
    fun F15_norwayExceptionKeepsOneZone() {
        // Bergen: 5.3° E would be zone 31, but 32V is widened to 3° E.
        val found = GridLines.lines(LatLon(60.3, 5.2), LatLon(60.5, 5.5), 10_000)
        assertTrue(found.isNotEmpty())
        assertTrue(found.all { it.zone == 32 })
    }

    @Test
    fun F15_straightSegmentsStayWithinAMetreOnAMercatorMap() {
        fun mercatorY(lat: Double) = ln(tan(PI / 4 + lat * PI / 360))

        fun latOfMercatorY(y: Double) = (2 * atan(exp(y)) - PI / 2) * 180 / PI

        val views = listOf(LatLon(47.0, 3.0) to LatLon(51.0, 9.0), LatLon(77.0, 5.0) to LatLon(79.0, 25.0))
        for (box in views) {
            for (line in lines(box, 100_000)) {
                for ((a, b) in line.points.zipWithNext()) {
                    // The middle of the segment as the map draws it, against the true line.
                    val drawn = LatLon(latOfMercatorY((mercatorY(a.lat) + mercatorY(b.lat)) / 2), (a.lon + b.lon) / 2)
                    val u = UtmProjection.toUtm(drawn, line.zone)
                    val off = (if (line.kind == GridLine.Kind.EASTING) u.easting else u.northing) - line.value
                    assertTrue(abs(off) < 1.0, "$off m off on ${line.kind} ${line.value} zone ${line.zone}")
                }
            }
        }
    }

    @Test
    fun F15_tooLargeRequestIsRefused() {
        // All of France at 1 km would be thousands of lines.
        assertFailsWith<IllegalArgumentException> { GridLines.lines(LatLon(42.0, -5.0), LatLon(51.0, 8.0), 1_000) }
        // The same view at 100 km is fine.
        assertTrue(GridLines.lines(LatLon(42.0, -5.0), LatLon(51.0, 8.0), 100_000).size <= GridLines.MAX_LINES)
    }

    @Test
    fun F15_onlyTheThreeGridStepsAreAccepted() {
        assertFailsWith<IllegalArgumentException> { GridLines.lines(LatLon(49.59, 6.10), LatLon(49.63, 6.16), 500) }
    }

    @Test
    fun F15_keypadLinesAgreeWithTheKeyOfThePosition() {
        val found = GridLines.keypadLines(LatLon(49.59, 6.10), LatLon(49.63, 6.16))
        assertTrue(found.isNotEmpty())
        // 334 and 667 m: the first whole metres that Keypad puts in the next column or row.
        assertEquals(setOf(334, 667), found.map { it.value % 1_000 }.toSet())
        assertEquals(1, Keypad.keyOf(333, 333))
        assertEquals(5, Keypad.keyOf(334, 334))
        assertEquals(5, Keypad.keyOf(666, 666))
        assertEquals(9, Keypad.keyOf(667, 667))
        for (line in found) {
            for (p in line.points) {
                val u = UtmProjection.toUtm(p, line.zone)
                val coordinate = if (line.kind == GridLine.Kind.EASTING) u.easting else u.northing
                assertTrue(abs(coordinate - line.value) < 0.01, "$p is at $coordinate, not ${line.value}")
            }
        }
    }

    @Test
    fun F15_oneJunctionAtSixEastAcrossTheZoneLimitAndNoneInsideAZone() {
        val across = GridLines.zoneJunctions(acrossSixEast.first, acrossSixEast.second)
        assertEquals(listOf(6.0), across.map { it.lon })
        assertTrue(across.single().points.all { it.lon == 6.0 })
        assertTrue(across.single().points.minOf { it.lat } <= 49.5 && across.single().points.maxOf { it.lat } >= 49.7)

        assertEquals(emptyList(), GridLines.zoneJunctions(LatLon(49.59, 6.10), LatLon(49.63, 6.16)))
        // Norway: 32V reaches 3° E, so 6° E is no limit between 56° N and 64° N.
        assertEquals(
            listOf(3.0),
            GridLines.zoneJunctions(LatLon(58.0, 1.0), LatLon(62.0, 8.0)).map { it.lon }.distinct(),
        )
        // A tall view crossing the Norway band: the limit is cut in two, never drawn through the band.
        val tall = GridLines.zoneJunctions(LatLon(50.0, 5.0), LatLon(70.0, 7.0)).filter { it.lon == 6.0 }
        assertEquals(2, tall.size)
    }

    @Test
    fun F15_noLinesBeyondUtmLatitudes() {
        // North of 84° N MGRS switches to UPS, which is not handled.
        assertEquals(emptyList(), GridLines.lines(LatLon(85.0, 10.0), LatLon(86.0, 12.0), 10_000))
    }
}
