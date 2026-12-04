package es.insiteweb.dondeaparque

import android.content.Context
import android.content.SharedPreferences

/** Datos del grupo al que pertenece este móvil (código + nombre visible). */
data class GroupMembership(val code: String, val name: String)

/** Guarda en local el grupo al que pertenece el móvil (código y nombre visible). */
object GroupStore {

    private const val PREFS_NAME = "group"
    private const val KEY_CODE = "group_code"
    private const val KEY_NAME = "group_name"

    private fun prefs(context: Context): SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    /** Grupo actual, o null si el móvil no está en ningún grupo. */
    fun load(context: Context): GroupMembership? {
        val code = prefs(context).getString(KEY_CODE, null)?.trim().orEmpty()
        val name = prefs(context).getString(KEY_NAME, null)?.trim().orEmpty()
        return if (code.isBlank() || name.isBlank()) null else GroupMembership(code, name)
    }

    fun save(context: Context, membership: GroupMembership) {
        prefs(context).edit()
            .putString(KEY_CODE, membership.code.trim().uppercase())
            .putString(KEY_NAME, membership.name.trim())
            .apply()
    }

    fun clear(context: Context) {
        prefs(context).edit().remove(KEY_CODE).remove(KEY_NAME).apply()
    }
}
