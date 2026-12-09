package ostie.app

import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteException
import ostie.core.grid.LatLon
import ostie.core.grid.UtmProjection
import ostie.core.search.Hit
import ostie.core.search.Names
import java.io.Closeable
import java.io.File
import kotlin.math.cos
import kotlin.math.roundToLong

/**
 * The names file of the region map (F-21): places, streets and house numbers, searched offline.
 * Format: `docs/formats/names-file.md`.
 */
class NamesIndex private constructor(
    private val db: SQLiteDatabase,
) : Closeable {
    /** Places first (cities, towns, villages…), then streets; nearest first within each kind. */
    fun find(
        text: String,
        near: LatLon,
        limit: Int,
    ): List<Hit> {
        val query = Names.query(text) ?: return emptyList()
        val lat = (near.lat * MICRO).roundToLong()
        val lon = (near.lon * MICRO).roundToLong()
        // A degree of longitude is shorter than one of latitude: weigh it, squared like the rest.
        val narrow = cos(Math.toRadians(near.lat)).let { it * it }
        val sql =
            "SELECT p.id, p.kind, p.name, p.town, p.lat, p.lon FROM words JOIN place p ON p.id = words.docid " +
                "WHERE words MATCH ? " +
                "ORDER BY p.kind, (p.lat - $lat) * (p.lat - $lat) + (p.lon - $lon) * (p.lon - $lon) * $narrow " +
                "LIMIT $limit"
        val hits = mutableListOf<Hit>()
        try {
            db.rawQuery(sql, arrayOf(query.match)).use { c ->
                while (c.moveToNext()) {
                    val name = c.getString(2)
                    val town = c.getString(3).orEmpty()
                    var title = if (town.isEmpty()) name else "$name, $town"
                    var position = LatLon(c.getLong(4) / MICRO, c.getLong(5) / MICRO)
                    // "Rue du 8 Mai 1945": that 8 is part of the name, not a house number.
                    val number = query.houseNumber?.takeIf { c.getInt(1) == STREET && it !in Names.words(name) }
                    if (number != null) {
                        house(c.getLong(0), number)?.let {
                            title = "$number $title"
                            position = it
                        }
                    }
                    hits += Hit(title, position, UtmProjection.distanceMeters(near, position), rank = c.getInt(1))
                }
            }
        } catch (e: SQLiteException) {
            // A damaged file finds nothing; coordinates and own points still work.
        }
        return hits
    }

    private fun house(
        street: Long,
        number: String,
    ): LatLon? =
        db.rawQuery("SELECT lat, lon FROM house WHERE street = $street AND number = ?", arrayOf(number)).use { c ->
            if (c.moveToFirst()) LatLon(c.getLong(0) / MICRO, c.getLong(1) / MICRO) else null
        }

    override fun close() = db.close()

    companion object {
        private const val MICRO = 1e6
        private const val STREET = 5

        /** `null` if the file is not a version 1 names file. */
        fun open(file: File): NamesIndex? =
            try {
                val db =
                    SQLiteDatabase.openDatabase(
                        file.path,
                        null,
                        SQLiteDatabase.OPEN_READONLY or SQLiteDatabase.NO_LOCALIZED_COLLATORS,
                    )
                val meta = mutableMapOf<String, String>()
                db.rawQuery("SELECT key, value FROM meta", null).use { c ->
                    while (c.moveToNext()) meta[c.getString(0)] = c.getString(1)
                }
                if (meta["format"] == Names.FORMAT && meta["version"] == Names.VERSION) {
                    NamesIndex(db)
                } else {
                    db.close()
                    null
                }
            } catch (e: SQLiteException) {
                null
            }
    }
}
