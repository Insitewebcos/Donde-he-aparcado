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
 * @param cocheId id del coche elegido al guardar (0 si la posición es
 *             anterior a la v1.6 y no tiene coche)
 * @param cocheNombre nombre del coche elegido, como texto: las posiciones
 *             ya guardadas conservan el nombre aunque el coche se borre
 *             del registro ("" si no tiene coche)
 * @param cocheMarca marca del coche elegido, como texto ("" si no tiene
 *             marca o no tiene coche)
 * @param planta planta del parking ("-10".."+10", "0" planta baja y
 *             valores antiguos sin signo como "2"; "" si no se indicó)
 * @param plaza número de plaza del parking ("" si no se indicó)
 * @param limite hora límite de zona azul/verde/naranja en milisegundos epoch
 *               (0 si no hay recordatorio)
 */
data class Spot(
    val id: Long,
    val latitud: Double,
    val longitud: Double,
    val fechaHora: Long,
    val nota: String = "",
    val direccion: String = "",
    val foto: String = "",
    val cocheId: Long = 0,
    val cocheNombre: String = "",
    val cocheMarca: String = "",
    val cocheTipo: String = "coche",
    val planta: String = "",
    val plaza: String = "",
    val limite: Long = 0L,
    val origen: String = "manual"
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
                            foto = o.optString("photo", ""),
                            cocheId = o.optLong("car_id", 0),
                            cocheNombre = o.optString("car_name", ""),
                            cocheMarca = o.optString("car_brand", ""),
                            cocheTipo = o.optString("car_type", "coche"),
                            planta = o.optString("floor", ""),
                            plaza = o.optString("spot_number", ""),
                            limite = o.optLong("deadline", 0L),
                            origen = o.optString("origin", "manual")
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
        val idsConservados = recortados.map { it.id }.toHashSet()
        for (s in spots) {
            if (s.id !in idsConservados) PhotoStore.delete(context, s.id)
        }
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
                    put("car_id", s.cocheId)
                    put("car_name", s.cocheNombre)
                    put("car_brand", s.cocheMarca)
                    put("car_type", s.cocheTipo)
                    put("floor", s.planta)
                    put("spot_number", s.plaza)
                    put("deadline", s.limite)
                    put("origin", s.origen)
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
