package ostie.core.module

import ostie.core.Kinds

/**
 * Modules livrés avec l'appli. Ceux de la V0.1 sont solo ; ceux du groupe sont déclarés
 * pour réserver leurs boutons, leur logique arrive avec leur version.
 */
object BuiltinModules {

    /** V0.1 : points d'intérêt, notes, traces, mesures. */
    object Carnet : OstieModule {
        override val id = "carnet"
        override val objectKinds = setOf(Kinds.POI, Kinds.NOTE, Kinds.TRACE, Kinds.MEASURE)
        override val actions = listOf(
            Action("carnet.poser-point", "Poser un point ici", Button.VOLUME_UP),
        )
    }

    /** V0.1 : modes d'affichage, boussole, carroyage. */
    object Navigation : OstieModule {
        override val id = "navigation"
        override val actions = listOf(
            Action("navigation.changer-mode", "Changer de mode", Button.VOLUME_DOWN),
            Action("navigation.recentrer", "Revenir sur ma position", Button.A),
        )
    }

    /** V0.2 : alerte prioritaire sur tous les canaux. */
    object Sos : OstieModule {
        override val id = "sos"
        override val eventTypes = setOf("sos.alert", "sos.cancel")
        override val actions = listOf(Action("sos.declencher", "SOS (appui long)", Button.SOS))
        override val groupOnly = true
    }

    /** V0.2 : position des membres. */
    object Positions : OstieModule {
        override val id = "positions"
        override val eventTypes = setOf("position.report")
        override val groupOnly = true
    }

    /** V0.4 : voix. */
    object Ptt : OstieModule {
        override val id = "ptt"
        override val actions = listOf(Action("ptt.parler", "Parler (maintenir)", Button.PTT))
        override val groupOnly = true
    }

    fun registry(): ModuleRegistry = ModuleRegistry().apply {
        listOf(Carnet, Navigation, Sos, Positions, Ptt).forEach(::register)
    }
}
