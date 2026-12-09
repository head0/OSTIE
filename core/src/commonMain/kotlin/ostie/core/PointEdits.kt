package ostie.core

/**
 * What the user does to a point, each followed by a save of the session: a point must not wait for
 * OSTIE to leave the screen to be written (audit, finding 3).
 */
class PointEdits(
    private val session: () -> Session,
    private val save: () -> Unit,
) {
    fun drop(fields: Map<String, String>): ObjectId = session().createObject(Kinds.POI, fields).also { save() }

    fun update(
        id: ObjectId,
        fields: Map<String, String>,
    ) {
        session().update(id, fields)
        save()
    }

    fun delete(id: ObjectId) {
        session().delete(id)
        save()
    }
}
