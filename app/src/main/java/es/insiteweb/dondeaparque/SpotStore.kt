package es.insiteweb.dondeaparque

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject

/**
 * Un aparcamiento guardado.
 *
 * @param id identificador único (milisegundos de creación)
 * @param latitud latitud en grados decimales
 * @param longitud longitud en grados decimales
 * @param fechaHora milisegundos desde epoch (cuando se aparcó)
 * @param nota texto libre opcional (planta, columna, referencia…)
 * @param direccion dirección legible opcional (geocodificación inversa)
 * @param foto nombre del fichero de la foto en el almacenamiento privado
 *             de la app ("", si el aparcamiento no tiene foto)
 */
data class Spot(
    val id: Long,
    val latitud: Double,
    val longitud: Double,
    val fechaHora: Long,
    val nota: String = "",
    val direccion: String = "",
    val foto: String = ""
)

/** Guardado local de los aparcamientos en SharedPreferences como array JSON. */
object SpotStore {

    private const val PREFS_NAME = "spots"
    private const val KEY_SPOTS = "spots_json"
    const val MAX_SPOTS = 20

    private fun prefs(context: Context): SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    /** Devuelve los aparcamientos guardados, del más reciente al más antiguo. */
    fun load(context: Context): List<Spot> {
        val json = prefs(context).getString(KEY_SPOTS, null) ?: return emptyList()
        return try {
            val array = JSONArray(json)
            buildList {
                for (i in 0 until array.length()) {
                    val o = array.getJSONObject(i)
                    add(
                        Spot(
                            id = o.optLong("id"),
                            latitud = o.optDouble("lat"),
                            longitud = o.optDouble("lng"),
                            fechaHora = o.optLong("time"),
                            nota = o.optString("note", ""),
                            direccion = o.optString("address", ""),
                            foto = o.optString("photo", "")
                        )
                    )
                }
            }.sortedByDescending { it.fechaHora }
        } catch (e: Exception) {
            // Si el JSON se corrompe, se empieza de cero en vez de romper la app.
            emptyList()
        }
    }

    /** Guarda la lista completa (se recorta a los últimos [MAX_SPOTS]). */
    fun save(context: Context, spots: List<Spot>) {
        val recortados = spots.sortedByDescending { it.fechaHora }.take(MAX_SPOTS)
        val array = JSONArray()
        for (s in recortados) {
            array.put(
                JSONObject().apply {
                    put("id", s.id)
                    put("lat", s.latitud)
                    put("lng", s.longitud)
                    put("time", s.fechaHora)
                    put("note", s.nota)
                    put("address", s.direccion)
                    put("photo", s.foto)
                }
            )
        }
        prefs(context).edit().putString(KEY_SPOTS, array.toString()).apply()
    }

    /** Añade un aparcamiento nuevo al principio de la lista. */
    fun add(context: Context, spot: Spot): List<Spot> {
        val actual = load(context).toMutableList()
        actual.add(0, spot)
        save(context, actual)
        return load(context)
    }

    /** Borra un aparcamiento por su id. */
    fun delete(context: Context, id: Long): List<Spot> {
        val actual = load(context).filter { it.id != id }
        save(context, actual)
        return actual
    }
}
