package es.insiteweb.dondeaparque

import android.content.Context

/** Tema elegido por el usuario en Ajustes. */
enum class TemaApp { SISTEMA, CLARO, OSCURO }

/** Unidades de distancia elegidas por el usuario en Ajustes. */
enum class Unidades { METROS, PIES }

/** Ajustes locales de la app (tema y unidades), en SharedPreferences. */
object AjustesStore {

    private const val PREFS_NAME = "ajustes"
    private const val KEY_TEMA = "tema"
    private const val KEY_UNIDADES = "unidades"

    fun tema(context: Context): TemaApp {
        val nombre = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_TEMA, TemaApp.SISTEMA.name)
        return TemaApp.entries.firstOrNull { it.name == nombre } ?: TemaApp.SISTEMA
    }

    fun guardarTema(context: Context, tema: TemaApp) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putString(KEY_TEMA, tema.name).apply()
    }

    fun unidades(context: Context): Unidades {
        val nombre = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_UNIDADES, Unidades.METROS.name)
        return Unidades.entries.firstOrNull { it.name == nombre } ?: Unidades.METROS
    }

    fun guardarUnidades(context: Context, unidades: Unidades) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putString(KEY_UNIDADES, unidades.name).apply()
    }
}
