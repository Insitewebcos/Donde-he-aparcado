package es.insiteweb.dondeaparque

import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/** URL base del backend de grupos (desplegado en https://donde-aparque.insiteweb.es). */
const val GROUP_API_BASE_URL = "https://donde-aparque.insiteweb.es"

/**
 * Un aparcamiento de un compañero de grupo.
 * @param id identificador del spot en el servidor (0 si aún no se conoce)
 * @param photoUrl URL completa de la foto, o "" si el spot no tiene foto
 * @param cocheNombre nombre del coche con el que se aparcó ("" si el spot
 *             es anterior a la v1.6 y no tiene coche)
 * @param cocheMarca marca del coche ("" si no tiene marca o no tiene coche)
 */
data class GroupSpot(
    val id: Long = 0,
    val name: String,
    val latitud: Double,
    val longitud: Double,
    val fechaHora: Long,
    val nota: String = "",
    val direccion: String = "",
    val photoUrl: String = "",
    val cocheNombre: String = "",
    val cocheMarca: String = "",
    val cocheTipo: String = "coche"
)

/**
 * Cliente mínimo del backend de grupos, con HttpURLConnection (sin dependencias nuevas).
 * Todas las funciones son bloqueantes: llamarlas siempre desde un hilo en segundo plano.
 * Cualquier fallo de red se devuelve como Result.failure: la app sigue funcionando en local.
 */
object GroupApi {

    private const val TIMEOUT_MS = 10_000

    /** POST /api/groups → el código nuevo de 6 caracteres. */
    fun createGroup(): Result<String> = runCatching {
        val conn = openConnection("$GROUP_API_BASE_URL/api/groups", "POST")
        try {
            conn.outputStream.use { it.write("{}".toByteArray(Charsets.UTF_8)) }
            checkOk(conn, "crear el grupo")
            JSONObject(readBody(conn)).getString("code")
        } finally {
            conn.disconnect()
        }
    }

    /** GET /api/groups/{code} → true si existe, false si da 404. */
    fun groupExists(code: String): Result<Boolean> = runCatching {
        val conn = openConnection("$GROUP_API_BASE_URL/api/groups/${code.trim().uppercase()}", "GET")
        try {
            when (val status = conn.responseCode) {
                HttpURLConnection.HTTP_OK -> JSONObject(readBody(conn)).optBoolean("exists", true)
                HttpURLConnection.HTTP_NOT_FOUND -> false
                else -> error("El servidor respondió $status al comprobar el grupo.")
            }
        } finally {
            conn.disconnect()
        }
    }

    /** POST /api/groups/{code}/spots: sube un aparcamiento al grupo; devuelve su id en el servidor. */
    fun uploadSpot(code: String, spot: GroupSpot): Result<Long> = runCatching {
        val conn = openConnection("$GROUP_API_BASE_URL/api/groups/${code.trim().uppercase()}/spots", "POST")
        try {
            val body = JSONObject().apply {
                put("name", spot.name)
                put("lat", spot.latitud)
                put("lng", spot.longitud)
                put("time", spot.fechaHora)
                put("note", spot.nota)
                put("address", spot.direccion)
                put("car_name", spot.cocheNombre)
                put("car_brand", spot.cocheMarca)
                put("car_type", spot.cocheTipo)
            }.toString()
            conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            checkOk(conn, "subir el aparcamiento al grupo")
            optEpochMillis(JSONObject(readBody(conn)), "id")
        } finally {
            conn.disconnect()
        }
    }

    /** POST /api/groups/{code}/spots/{id}/photo: sube la foto JPEG (ya comprimida) de un spot. */
    fun uploadPhoto(code: String, spotId: Long, jpeg: ByteArray): Result<Unit> = runCatching {
        val conn = openConnection(
            "$GROUP_API_BASE_URL/api/groups/${code.trim().uppercase()}/spots/$spotId/photo",
            "POST",
            "image/jpeg"
        )
        try {
            conn.outputStream.use { it.write(jpeg) }
            checkOk(conn, "subir la foto al grupo")
        } finally {
            conn.disconnect()
        }
    }

    /** GET de una foto del grupo (URL completa): devuelve los bytes JPEG. */
    fun downloadPhoto(url: String): Result<ByteArray> = runCatching {
        val conn = openConnection(url, "GET")
        try {
            if (conn.responseCode != HttpURLConnection.HTTP_OK) {
                error("La foto respondió ${conn.responseCode}.")
            }
            conn.inputStream.use { it.readBytes() }
        } finally {
            conn.disconnect()
        }
    }

    /** GET /api/groups/{code}/spots → aparcamientos del grupo, del más reciente al más antiguo. */
    fun fetchSpots(code: String): Result<List<GroupSpot>> = runCatching {
        val conn = openConnection("$GROUP_API_BASE_URL/api/groups/${code.trim().uppercase()}/spots", "GET")
        try {
            checkOk(conn, "cargar los aparcamientos del grupo")
            val array: JSONArray = JSONObject(readBody(conn)).optJSONArray("spots") ?: JSONArray()
            buildList {
                for (i in 0 until array.length()) {
                    val o = array.getJSONObject(i)
                    add(
                        GroupSpot(
                            id = o.optLong("id", 0),
                            name = o.optString("name", ""),
                            latitud = o.optDouble("lat"),
                            longitud = o.optDouble("lng"),
                            fechaHora = optEpochMillis(o, "time"),
                            nota = o.optString("note", ""),
                            direccion = o.optString("address", ""),
                            photoUrl = o.optString("photo_url", "").let {
                                if (it.isBlank()) "" else GROUP_API_BASE_URL + it
                            },
                            cocheNombre = o.optString("car_name", ""),
                            cocheMarca = o.optString("car_brand", ""),
                            cocheTipo = o.optString("car_type", "coche")
                        )
                    )
                }
            }.sortedByDescending { it.fechaHora }
        } finally {
            conn.disconnect()
        }
    }

    /** GET /api/groups/{code}/cars → coches del grupo, ordenados por nombre. */
    fun fetchCars(code: String): Result<List<Car>> = runCatching {
        val conn = openConnection("$GROUP_API_BASE_URL/api/groups/${code.trim().uppercase()}/cars", "GET")
        try {
            checkOk(conn, "cargar los coches del grupo")
            val array: JSONArray = JSONObject(readBody(conn)).optJSONArray("cars") ?: JSONArray()
            buildList {
                for (i in 0 until array.length()) {
                    add(carFromJson(array.getJSONObject(i)))
                }
            }.sortedBy { it.nombre.lowercase() }
        } finally {
            conn.disconnect()
        }
    }

    /**
     * POST /api/groups/{code}/cars: da de alta un coche en el grupo.
     * Si el nombre ya existe (409), devuelve el coche que ya había:
     * para la migración y las subidas en cola, el resultado es el mismo.
     */
    fun createCar(code: String, nombre: String, marca: String, creadoPor: String, tipo: TipoVehiculo = TipoVehiculo.COCHE): Result<Car> =
        runCatching {
            val conn = openConnection("$GROUP_API_BASE_URL/api/groups/${code.trim().uppercase()}/cars", "POST")
            try {
                val body = JSONObject().apply {
                    put("name", nombre)
                    put("brand", marca)
                    put("type", tipo.clave)
                    put("created_by", creadoPor)
                }.toString()
                conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
                val status = conn.responseCode
                val respuesta = JSONObject(readBody(conn))
                when (status) {
                    HttpURLConnection.HTTP_CREATED -> carFromJson(respuesta)
                    HttpURLConnection.HTTP_CONFLICT ->
                        carFromJson(respuesta.getJSONObject("car"))
                    else -> error("No se pudo dar de alta el coche en el grupo (código $status).")
                }
            } finally {
                conn.disconnect()
            }
        }

    /** PUT /api/groups/{code}/cars/{id}: edita nombre y marca de un coche del grupo. */
    fun updateCar(code: String, carId: Long, nombre: String, marca: String, tipo: TipoVehiculo = TipoVehiculo.COCHE): Result<Car> =
        runCatching {
            val conn = openConnection(
                "$GROUP_API_BASE_URL/api/groups/${code.trim().uppercase()}/cars/$carId", "PUT"
            )
            try {
                val body = JSONObject().apply {
                    put("name", nombre)
                    put("brand", marca)
                    put("type", tipo.clave)
                }.toString()
                conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
                val status = conn.responseCode
                when (status) {
                    HttpURLConnection.HTTP_OK -> carFromJson(JSONObject(readBody(conn)))
                    HttpURLConnection.HTTP_CONFLICT ->
                        error("Ya hay un coche del grupo con ese nombre.")
                    else -> error("No se pudo editar el coche del grupo (código $status).")
                }
            } finally {
                conn.disconnect()
            }
        }

    /**
     * DELETE /api/groups/{code}/cars/{id}: borra un coche del grupo para todos.
     * Si ya no existe (404), también es éxito: otro miembro lo borró antes.
     */
    fun deleteCar(code: String, carId: Long): Result<Unit> = runCatching {
        val conn = openConnection(
            "$GROUP_API_BASE_URL/api/groups/${code.trim().uppercase()}/cars/$carId", "DELETE"
        )
        try {
            val status = conn.responseCode
            if (status != HttpURLConnection.HTTP_OK &&
                status != HttpURLConnection.HTTP_NOT_FOUND
            ) {
                error("No se pudo borrar el coche del grupo (código $status).")
            }
        } finally {
            conn.disconnect()
        }
    }

    private fun carFromJson(o: JSONObject): Car = Car(
        id = o.optLong("id", 0),
        nombre = o.optString("name", ""),
        marca = o.optString("brand", ""),
        tipo = TipoVehiculo.desdeClave(o.optString("type", "coche")),
        creadoPor = o.optString("created_by", "")
    )

    private fun openConnection(
        url: String,
        method: String,
        contentType: String = "application/json; charset=utf-8"
    ): HttpURLConnection {
        return (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = TIMEOUT_MS
            readTimeout = TIMEOUT_MS
            setRequestProperty("Content-Type", contentType)
            setRequestProperty("Accept", "application/json")
            if (method == "POST" || method == "PUT") doOutput = true
        }
    }

    private fun checkOk(conn: HttpURLConnection, accion: String) {
        val status = conn.responseCode
        if (status != HttpURLConnection.HTTP_OK && status != HttpURLConnection.HTTP_CREATED) {
            error("No se pudo $accion (código $status).")
        }
    }

    private fun readBody(conn: HttpURLConnection): String {
        val stream = if (conn.responseCode in 200..299) conn.inputStream else conn.errorStream
        return stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() } ?: ""
    }

    /**
     * El backend ha guardado `time` como texto y a veces lo devuelve como
     * string; `optLong` en algunos Android devuelve 0 en ese caso.
     * Acepta número o string con dígitos.
     */
    private fun optEpochMillis(o: JSONObject, key: String): Long {
        if (!o.has(key) || o.isNull(key)) return 0L
        val value = o.opt(key) ?: return 0L
        return when (value) {
            is Number -> value.toLong()
            is String -> value.trim().toLongOrNull()
                ?: value.trim().toDoubleOrNull()?.toLong()
                ?: 0L
            else -> o.optLong(key, 0L)
        }
    }
}
