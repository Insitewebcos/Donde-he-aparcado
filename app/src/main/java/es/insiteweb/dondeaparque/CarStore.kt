package es.insiteweb.dondeaparque

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject

/**
 * Un coche dado de alta por el usuario.
 *
 * @param id identificador único: en local, milisegundos de creación; en el
 *           grupo, el id del servidor (negativo mientras el alta está
 *           pendiente de subir)
 * @param nombre nombre del coche, obligatorio (p. ej. «El pequeño»)
 * @param marca marca del coche, opcional (p. ej. «Seat»)
 * @param creadoPor nombre de quien lo dio de alta en el grupo ("" en local)
 * @param pendiente true si el alta aún no se ha podido subir al grupo
 */
/** Tipo de vehículo, con su etiqueta visible. */
enum class TipoVehiculo(val etiqueta: String, val clave: String) {
    COCHE("Coche", "coche"),
    MOTO("Moto", "moto"),
    FURGONETA("Furgoneta", "furgoneta"),
    AUTOCARAVANA("Autocaravana", "autocaravana"),
    CAMPER("Camper", "camper"),
    CAMION("Camión", "camion");

    companion object {
        fun desdeClave(clave: String): TipoVehiculo =
            entries.firstOrNull { it.clave == clave.trim().lowercase() } ?: COCHE
    }
}

data class Car(
    val id: Long,
    val nombre: String,
    val marca: String = "",
    val tipo: TipoVehiculo = TipoVehiculo.COCHE,
    val creadoPor: String = "",
    val pendiente: Boolean = false
)

/** Texto visible de un coche: «Nombre (Marca)» o «Nombre» si no hay marca. */
fun textoCoche(nombre: String, marca: String): String {
    if (nombre.isBlank()) return ""
    return if (marca.isBlank()) nombre else "$nombre ($marca)"
}

/** Guardado local de los coches en SharedPreferences como array JSON. */
object CarStore {

    private const val PREFS_NAME = "cars"
    private const val KEY_CARS = "cars_json"

    private fun prefs(context: Context): SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    /** Devuelve los coches dados de alta, ordenados por nombre. */
    fun load(context: Context): List<Car> {
        val json = prefs(context).getString(KEY_CARS, null) ?: return emptyList()
        return try {
            val array = JSONArray(json)
            buildList {
                for (i in 0 until array.length()) {
                    val o = array.getJSONObject(i)
                    val nombre = o.optString("name", "").trim()
                    if (nombre.isBlank()) continue
                    add(
                        Car(
                            id = o.optLong("id"),
                            nombre = nombre,
                            marca = o.optString("brand", "").trim(),
                            tipo = TipoVehiculo.desdeClave(o.optString("type", "coche"))
                        )
                    )
                }
            }.sortedBy { it.nombre.lowercase() }
        } catch (e: Exception) {
            // Si el JSON se corrompe, se empieza de cero en vez de romper la app.
            emptyList()
        }
    }

    /** Guarda la lista completa. */
    fun save(context: Context, cars: List<Car>) {
        val array = JSONArray()
        for (c in cars) {
            array.put(
                JSONObject().apply {
                    put("id", c.id)
                    put("name", c.nombre)
                    put("brand", c.marca)
                    put("type", c.tipo.clave)
                }
            )
        }
        prefs(context).edit().putString(KEY_CARS, array.toString()).apply()
    }

    /** Añade un coche nuevo. */
    fun add(context: Context, car: Car): List<Car> {
        val actual = load(context).toMutableList()
        actual.add(car)
        save(context, actual)
        return load(context)
    }

    /** Actualiza un coche (mismo id, nombre y marca nuevos). */
    fun update(context: Context, car: Car): List<Car> {
        val actual = load(context).map { if (it.id == car.id) car else it }
        save(context, actual)
        return load(context)
    }

    /** Borra un coche por su id. Las posiciones ya guardadas con ese coche
     *  conservan su nombre y marca como texto, así que no se ven afectadas. */
    fun delete(context: Context, id: Long): List<Car> {
        val actual = load(context).filter { it.id != id }
        save(context, actual)
        return load(context)
    }

    /** Un coche por su id, o null si no existe. */
    fun byId(context: Context, id: Long): Car? = load(context).firstOrNull { it.id == id }
}
