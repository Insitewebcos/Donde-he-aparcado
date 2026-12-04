package es.insiteweb.dondeaparque

import android.content.Context
import android.content.SharedPreferences

/**
 * Aparcamientos del grupo que este móvil ha eliminado de SU propia vista.
 * Solo se guarda en local: el spot sigue en el servidor y los demás
 * miembros del grupo lo siguen viendo. Se guarda por código de grupo
 * (un conjunto de ids de spot del servidor por grupo).
 */
object HiddenGroupSpots {

    private const val PREFS_NAME = "hidden_group_spots"
    private const val KEY_PREFIX = "hidden_"

    private fun prefs(context: Context): SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private fun key(code: String): String = KEY_PREFIX + code.trim().uppercase()

    /** Ids de spot del servidor ocultos en este móvil para el grupo dado. */
    fun load(context: Context, code: String): Set<Long> {
        val raw = prefs(context).getStringSet(key(code), null) ?: return emptySet()
        return raw.mapNotNull { it.toLongOrNull() }.toSet()
    }

    /** Oculta un spot del grupo en este móvil (sin tocar el servidor). */
    fun hide(context: Context, code: String, spotId: Long) {
        if (spotId <= 0) return
        val actual = load(context, code).toMutableSet()
        if (actual.add(spotId)) {
            prefs(context).edit()
                .putStringSet(key(code), actual.map { it.toString() }.toSet())
                .apply()
        }
    }

    /** Quita los ocultos de la lista del grupo (para mostrar solo lo visible). */
    fun filtrar(context: Context, code: String, spots: List<GroupSpot>): List<GroupSpot> {
        val ocultos = load(context, code)
        if (ocultos.isEmpty()) return spots
        return spots.filter { it.id !in ocultos }
    }

    /** Limpia los ocultos de un grupo (al salir de él). */
    fun clear(context: Context, code: String) {
        prefs(context).edit().remove(key(code)).apply()
    }
}
