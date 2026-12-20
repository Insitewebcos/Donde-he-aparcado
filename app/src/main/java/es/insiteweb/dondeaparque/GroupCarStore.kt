package es.insiteweb.dondeaparque

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject

/**
 * Operación de coche pendiente de subir al grupo (sin conexión o backend
 * aún sin actualizar). Se guarda en local y se reintenta en cada
 * sincronización, igual que los aparcamientos pendientes.
 *
 * @param tipo "create", "update" o "delete"
 * @param carId id del coche en el servidor (en "create", el id temporal
 *              negativo del coche en la caché local)
 */
data class PendingCarOp(
    val tipo: String,
    val carId: Long,
    val nombre: String = "",
    val marca: String = "",
    val tipoVehiculo: String = "coche"
)

/**
 * Caché local de los coches del grupo, cola de operaciones pendientes y
 * marca de migración, todo por código de grupo. Los coches personales
 * (sin grupo) siguen en [CarStore] y no se tocan aquí.
 */
object GroupCarStore {

    private const val PREFS_NAME = "group_cars"
    private const val KEY_CACHE = "cache_"
    private const val KEY_QUEUE = "queue_"
    private const val KEY_MIGRATED = "migrated_"

    private fun prefs(context: Context): SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    // -- Caché de la lista del grupo ------------------------------------

    /** Última lista del grupo conocida (para verla sin conexión). */
    fun loadCache(context: Context, code: String): List<Car> {
        val json = prefs(context).getString(KEY_CACHE + code, null) ?: return emptyList()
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
                            tipo = TipoVehiculo.desdeClave(o.optString("type", "coche")),
                            creadoPor = o.optString("created_by", "").trim(),
                            pendiente = o.optBoolean("pending", false)
                        )
                    )
                }
            }.sortedBy { it.nombre.lowercase() }
        } catch (e: Exception) {
            emptyList()
        }
    }

    fun saveCache(context: Context, code: String, cars: List<Car>) {
        val array = JSONArray()
        for (c in cars) {
            array.put(
                JSONObject().apply {
                    put("id", c.id)
                    put("name", c.nombre)
                    put("brand", c.marca)
                    put("type", c.tipo.clave)
                    put("created_by", c.creadoPor)
                    put("pending", c.pendiente)
                }
            )
        }
        prefs(context).edit().putString(KEY_CACHE + code, array.toString()).apply()
    }

    // -- Cola de operaciones pendientes ---------------------------------

    fun loadQueue(context: Context, code: String): List<PendingCarOp> {
        val json = prefs(context).getString(KEY_QUEUE + code, null) ?: return emptyList()
        return try {
            val array = JSONArray(json)
            buildList {
                for (i in 0 until array.length()) {
                    val o = array.getJSONObject(i)
                    add(
                        PendingCarOp(
                            tipo = o.optString("type", ""),
                            carId = o.optLong("car_id"),
                            nombre = o.optString("name", ""),
                            marca = o.optString("brand", ""),
                            tipoVehiculo = o.optString("vehicle_type", "coche")
                        )
                    )
                }
            }
        } catch (e: Exception) {
            emptyList()
        }
    }

    fun saveQueue(context: Context, code: String, ops: List<PendingCarOp>) {
        val array = JSONArray()
        for (op in ops) {
            array.put(
                JSONObject().apply {
                    put("type", op.tipo)
                    put("car_id", op.carId)
                    put("name", op.nombre)
                    put("brand", op.marca)
                    put("vehicle_type", op.tipoVehiculo)
                }
            )
        }
        prefs(context).edit().putString(KEY_QUEUE + code, array.toString()).apply()
    }

    fun enqueue(context: Context, code: String, op: PendingCarOp) {
        saveQueue(context, code, loadQueue(context, code) + op)
    }

    // -- Migración -------------------------------------------------------

    /**
     * True si ya se resolvió qué hacer con los coches personales de este
     * móvil en este grupo (compartirlos o no): no se vuelve a preguntar.
     */
    fun migrationDone(context: Context, code: String): Boolean =
        prefs(context).getBoolean(KEY_MIGRATED + code, false)

    fun setMigrationDone(context: Context, code: String) {
        prefs(context).edit().putBoolean(KEY_MIGRATED + code, true).apply()
    }

    /** Olvida caché, cola y migración de un grupo (al salir de él). */
    fun clear(context: Context, code: String) {
        prefs(context).edit()
            .remove(KEY_CACHE + code)
            .remove(KEY_QUEUE + code)
            .remove(KEY_MIGRATED + code)
            .apply()
    }
}
