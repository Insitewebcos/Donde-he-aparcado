package es.insiteweb.dondeaparque

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.location.Geocoder
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import es.insiteweb.dondeaparque.ui.theme.DegradadoPrincipal
import es.insiteweb.dondeaparque.ui.theme.DondeAparqueTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Tiempo máximo esperando un fix GPS antes de usar la última posición conocida. */
private const val TIMEOUT_MS = 15_000L

/** Cada cuánto se refrescan los aparcamientos del grupo con el servidor. */
private const val REFRESCO_GRUPO_MS = 30_000L

/** Pantallas de la app: Inicio y las dos del menú hamburguesa (coches y grupo). */
private enum class Pantalla { INICIO, COCHES, GRUPO }

/**
 * Pregunta pendiente: ¿compartir los coches personales con el grupo?
 * Se hace al crear un grupo, al unirse a uno y en la primera apertura de
 * la v2.0 estando ya en un grupo. Nunca se mezclan sin preguntar.
 */
private data class PreguntaCompartirCoches(
    val membership: GroupMembership,
    val personales: List<Car>,
    val delGrupo: List<Car>,
    val esCreacion: Boolean
)

class MainActivity : ComponentActivity() {

    private lateinit var locationManager: LocationManager
    private val handler = Handler(Looper.getMainLooper())
    // Handler propio: el de GPS hace removeCallbacksAndMessages(null).
    private val handlerGrupo = Handler(Looper.getMainLooper())
    private val refrescoGrupo = object : Runnable {
        override fun run() {
            if (grupo != null) {
                actualizarGrupo(mostrarCarga = false)
                sincronizarCochesGrupo()
            }
            handlerGrupo.postDelayed(this, REFRESCO_GRUPO_MS)
        }
    }
    // Evita dos sincronizaciones de coches a la vez (cola + descarga).
    private var sincronizandoCoches = false

    // Estado de la pantalla (lo lee y lo actualiza la UI de Compose).
    private var spots by mutableStateOf<List<Spot>>(emptyList())
    private var buscando by mutableStateOf(false)
    private var mensaje by mutableStateOf<String?>(null)
    private var dialogoGuardar by mutableStateOf(false)
    private var dialogoBorrarActual by mutableStateOf(false)
    private var ubicacionPendiente by mutableStateOf<Location?>(null)
    private var distanciaMetrosActual by mutableStateOf<Float?>(null)
    private var rumboActual by mutableStateOf<String?>(null)
    // Grupo (null si el móvil no está en ningún grupo).
    private var grupo by mutableStateOf<GroupMembership?>(null)
    private var groupSpots by mutableStateOf<List<GroupSpot>>(emptyList())
    private var cargandoGrupo by mutableStateOf(false)
    private var dialogoSalirGrupo by mutableStateOf(false)
    private var codigoCreado by mutableStateOf<String?>(null)
    // Aparcamiento del grupo pendiente de confirmar su eliminación de la vista.
    private var spotGrupoAOcultar by mutableStateOf<GroupSpot?>(null)
    // Foto opcional del aparcamiento que se está guardando, y foto ampliada a pantalla.
    private var fotoPendiente by mutableStateOf<Bitmap?>(null)
    private var fotoAmpliada by mutableStateOf<Bitmap?>(null)
    private var fotoCamaraArchivo: File? = null
    // Coches visibles: los personales sin grupo, o los del grupo (caché
    // local sincronizada con el servidor) estando en un grupo.
    private var coches by mutableStateOf<List<Car>>(emptyList())
    private var dialogoCoches by mutableStateOf(false)
    private var cocheABorrar by mutableStateOf<Car?>(null)
    // Coche que se está editando (null si no hay edición en curso).
    private var cocheAEditar by mutableStateOf<Car?>(null)
    // Pregunta de compartir los coches personales con el grupo, si toca.
    private var preguntaCompartir by mutableStateOf<PreguntaCompartirCoches?>(null)
    // Pantalla visible (Inicio o una de las del menú) y menú hamburguesa.
    private var pantalla by mutableStateOf(Pantalla.INICIO)
    private var menuAbierto by mutableStateOf(false)

    /** Pide el permiso de ubicación cuando hace falta. */
    private val permisoLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { resultado ->
        if (resultado[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            resultado[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        ) {
            guardarAparcamiento()
        } else {
            mensaje = "Sin permiso de ubicación no puedo guardar dónde aparcas. " +
                "Actívalo en Ajustes → Permisos si cambias de idea."
        }
    }

    /** Permiso de cámara (solo para «Hacer foto»; la galería no lo necesita). */
    private val permisoCamaraLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { concedido ->
        if (concedido) {
            lanzarCamara()
        } else {
            mensaje = "Sin permiso de cámara no puedo hacer la foto. " +
                "Puedes elegirla de la galería."
        }
    }

    /** Foto hecha con la cámara: se lee del fichero temporal y queda pendiente de guardar. */
    private val fotoCamaraLauncher = registerForActivityResult(
        ActivityResultContracts.TakePicture()
    ) { ok ->
        val archivo = fotoCamaraArchivo
        fotoCamaraArchivo = null
        if (ok && archivo != null && archivo.exists()) {
            Thread {
                val bitmap = PhotoStore.decodificarArchivo(archivo, PhotoStore.MAX_LADO)
                archivo.delete()
                runOnUiThread { if (bitmap != null) fotoPendiente = bitmap }
            }.start()
        }
    }

    /** Foto elegida de la galería: queda pendiente de guardar. */
    private val fotoGaleriaLauncher = registerForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri == null) return@registerForActivityResult
        Thread {
            val bitmap = PhotoStore.decodificarUri(this, uri, PhotoStore.MAX_LADO)
            runOnUiThread {
                if (bitmap != null) {
                    fotoPendiente = bitmap
                } else {
                    mensaje = "No se pudo leer esa foto. Prueba con otra."
                }
            }
        }.start()
    }

    /** «Hacer foto»: pide el permiso si hace falta y abre la cámara. */
    private fun hacerFoto() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) ==
            PackageManager.PERMISSION_GRANTED
        ) {
            lanzarCamara()
        } else {
            permisoCamaraLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    private fun lanzarCamara() {
        val dir = File(cacheDir, "camara").apply { mkdirs() }
        val archivo = File(dir, "foto_${System.currentTimeMillis()}.jpg")
        fotoCamaraArchivo = archivo
        val uri = FileProvider.getUriForFile(this, "${packageName}.fileprovider", archivo)
        fotoCamaraLauncher.launch(uri)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        locationManager = getSystemService(LOCATION_SERVICE) as LocationManager
        spots = SpotStore.load(this)
        grupo = GroupStore.load(this)
        // En un grupo, la lista es la del grupo (caché local hasta que
        // sincronice); sin grupo, los coches personales de siempre.
        coches = grupo?.let { GroupCarStore.loadCache(this, it.code) }
            ?: CarStore.load(this)
        // Si ya hay permiso, calcula la distancia con la última posición conocida.
        if (tienePermiso()) {
            actualizarDistanciaConocida()
        }
        setContent {
            DondeAparqueTheme {
                PantallaPrincipal()
            }
        }
    }

    override fun onResume() {
        super.onResume()
        if (grupo != null) {
            actualizarGrupo(mostrarCarga = groupSpots.isEmpty())
            sincronizarCochesGrupo()
        }
        handlerGrupo.removeCallbacks(refrescoGrupo)
        handlerGrupo.postDelayed(refrescoGrupo, REFRESCO_GRUPO_MS)
    }

    override fun onPause() {
        handlerGrupo.removeCallbacks(refrescoGrupo)
        super.onPause()
    }

    // ------------------------------------------------------------------
    // Permisos y ubicación
    // ------------------------------------------------------------------

    private fun tienePermiso(): Boolean {
        return ContextCompat.checkSelfPermission(
            this, Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(
                this, Manifest.permission.ACCESS_COARSE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED
    }

    /** Punto de entrada del botón principal. */
    private fun guardarAparcamiento() {
        if (!tienePermiso()) {
            permisoLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
            return
        }
        mensaje = null
        obtenerUbicacionUnaVez { ubicacion ->
            if (ubicacion == null) {
                mensaje = "No he podido obtener tu posición. Comprueba que el GPS " +
                    "está activado e inténtalo de nuevo al aire libre."
            } else {
                ubicacionPendiente = ubicacion
                dialogoGuardar = true
            }
        }
    }

    /**
     * Pide una única posición: primero GPS y si no está disponible, red.
     * Si en [TIMEOUT_MS] no hay fix, usa la última posición conocida;
     * si tampoco la hay, devuelve null.
     */
    private fun obtenerUbicacionUnaVez(onResult: (Location?) -> Unit) {
        buscando = true
        var terminado = false

        fun terminar(ubicacion: Location?) {
            if (terminado) return
            terminado = true
            buscando = false
            handler.removeCallbacksAndMessages(null)
            onResult(ubicacion)
        }

        val listener = object : LocationListener {
            override fun onLocationChanged(location: Location) {
                try {
                    locationManager.removeUpdates(this)
                } catch (_: Exception) {
                }
                terminar(location)
            }
        }

        // Timeout: si no llega fix, última posición conocida o error.
        handler.postDelayed({
            try {
                locationManager.removeUpdates(listener)
            } catch (_: Exception) {
            }
            terminar(ultimaPosicionConocida())
        }, TIMEOUT_MS)

        try {
            val proveedor = when {
                locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER) ->
                    LocationManager.GPS_PROVIDER
                locationManager.isProviderEnabled(LocationManager.NETWORK_PROVIDER) ->
                    LocationManager.NETWORK_PROVIDER
                else -> null
            }
            if (proveedor == null) {
                // Sin proveedores activos: probar directamente con lo conocido.
                terminar(ultimaPosicionConocida())
                return
            }
            locationManager.requestSingleUpdate(proveedor, listener, Looper.getMainLooper())
        } catch (e: SecurityException) {
            terminar(null)
        } catch (e: Exception) {
            terminar(ultimaPosicionConocida())
        }
    }

    /** Última posición conocida por el sistema (GPS primero, luego red). */
    private fun ultimaPosicionConocida(): Location? {
        return try {
            locationManager.getLastKnownLocation(LocationManager.GPS_PROVIDER)
                ?: locationManager.getLastKnownLocation(LocationManager.NETWORK_PROVIDER)
        } catch (e: SecurityException) {
            null
        }
    }

    /** Distancia con la última posición conocida, sin encender el GPS. */
    private fun actualizarDistanciaConocida() {
        val actual = spots.firstOrNull() ?: return
        val aqui = ultimaPosicionConocida() ?: return
        distanciaMetrosActual = distanciaMetros(aqui, actual)
        rumboActual = rumboCardinal(aqui, actual)
    }

    /** Distancia con un fix GPS nuevo (botón «Actualizar distancia»). */
    private fun actualizarDistanciaFresca() {
        if (!tienePermiso()) return
        mensaje = null
        obtenerUbicacionUnaVez { ubicacion ->
            val actual = spots.firstOrNull()
            if (ubicacion == null || actual == null) {
                mensaje = "No he podido obtener tu posición para calcular la distancia."
            } else {
                distanciaMetrosActual = distanciaMetros(ubicacion, actual)
                rumboActual = rumboCardinal(ubicacion, actual)
            }
        }
    }

    private fun distanciaMetros(desde: Location, hasta: Spot): Float {
        val resultado = FloatArray(1)
        Location.distanceBetween(
            desde.latitude, desde.longitude, hasta.latitud, hasta.longitud, resultado
        )
        return resultado[0]
    }

    /** Rumbo cardinal desde tu posición hasta el coche (sin brújula: referencia norte). */
    private fun rumboCardinal(desde: Location, hasta: Spot): String {
        val destino = Location("").apply {
            latitude = hasta.latitud
            longitude = hasta.longitud
        }
        val rumbo = (desde.bearingTo(destino) + 360f) % 360f
        val puntos = listOf(
            "norte", "noreste", "este", "sureste",
            "sur", "suroeste", "oeste", "noroeste"
        )
        return puntos[((rumbo + 22.5f) / 45f).toInt() % 8]
    }

    /** Nota que ve el grupo: incluye la planta sin cambiar el backend. */
    private fun notaParaGrupo(spot: Spot): String {
        if (spot.planta.isBlank()) return spot.nota
        val planta = "Planta ${spot.planta}"
        return if (spot.nota.isBlank()) planta else "${spot.nota} · $planta"
    }

    /** Abre el punto en el mapa (sin ruta: solo ver dónde está). */
    private fun verEnMapa(spot: Spot) {
        val uri = Uri.parse(
            "geo:${spot.latitud},${spot.longitud}?q=${spot.latitud},${spot.longitud}" +
                "(${Uri.encode(tituloSpot(spot))})"
        )
        val intent = Intent(Intent.ACTION_VIEW, uri)
        if (intent.resolveActivity(packageManager) != null) {
            startActivity(intent)
        } else {
            startActivity(
                Intent(
                    Intent.ACTION_VIEW,
                    Uri.parse(
                        "https://www.google.com/maps/search/?api=1&query=" +
                            "${spot.latitud},${spot.longitud}"
                    )
                )
            )
        }
    }

    /** Comparte la ubicación del coche con otras apps (WhatsApp, correo…). */
    private fun compartirSpot(spot: Spot) {
        val partes = mutableListOf("Mi coche está aparcado aquí: ${tituloSpot(spot)}")
        if (spot.planta.isNotBlank()) partes.add("Planta ${spot.planta}")
        if (spot.nota.isNotBlank()) partes.add("Nota: ${spot.nota}")
        partes.add(
            "https://www.google.com/maps/search/?api=1&query=" +
                "${spot.latitud},${spot.longitud}"
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, partes.joinToString("\n"))
        }
        val chooser = Intent.createChooser(intent, "Compartir ubicación del coche")
        if (chooser.resolveActivity(packageManager) != null) {
            startActivity(chooser)
        } else {
            mensaje = "No hay ninguna app para compartir la ubicación."
        }
    }

    // ------------------------------------------------------------------
    // Acciones sobre los aparcamientos
    // ------------------------------------------------------------------

    /**
     * Guarda el aparcamiento pendiente con su coche, su nota, su dirección
     * (si se puede) y su foto opcional. Sin foto funciona exactamente como antes.
     */
    private fun confirmarGuardado(nota: String, planta: String, foto: Bitmap?, coche: Car, onHecho: () -> Unit) {
        val ubicacion = ubicacionPendiente ?: return
        // La geocodificación puede tardar: se hace en segundo plano.
        Thread {
            val direccion = direccionDe(this, ubicacion.latitude, ubicacion.longitude)
            val id = System.currentTimeMillis()
            // La foto se guarda comprimida en el almacenamiento privado de la app.
            val fotoArchivo = foto?.let { PhotoStore.save(this, id, it) } ?: ""
            val spot = Spot(
                id = id,
                latitud = ubicacion.latitude,
                longitud = ubicacion.longitude,
                fechaHora = System.currentTimeMillis(),
                nota = nota.trim(),
                direccion = direccion,
                foto = fotoArchivo,
                cocheId = coche.id,
                cocheNombre = coche.nombre,
                cocheMarca = coche.marca,
                planta = planta
            )
            val nuevaLista = SpotStore.add(this, spot)
            runOnUiThread {
                spots = nuevaLista
                distanciaMetrosActual = null
                rumboActual = null
                mensaje = "Aparcamiento guardado. Mañana te llevo hasta él desde aquí."
                onHecho()
            }
            // Si estamos en un grupo, subirlo también al grupo (en local ya está guardado).
            val membership = grupo
            if (membership != null) {
                val subido = GroupApi.uploadSpot(
                    membership.code,
                    GroupSpot(
                        name = membership.name,
                        latitud = spot.latitud,
                        longitud = spot.longitud,
                        fechaHora = spot.fechaHora,
                        nota = notaParaGrupo(spot),
                        direccion = spot.direccion,
                        cocheNombre = spot.cocheNombre,
                        cocheMarca = spot.cocheMarca
                    )
                )
                val serverId = subido.getOrNull() ?: 0L
                if (subido.isFailure || serverId <= 0L) {
                    runOnUiThread {
                        mensaje = "Aparcamiento guardado en este móvil, pero no se pudo " +
                            "subir al grupo. Revisa la conexión y vuelve a guardarlo " +
                            "o pulsa «Actualizar» en el grupo."
                    }
                } else {
                    // La foto se sube después, referenciando el spot del servidor.
                    var fotoOk = true
                    if (foto != null) {
                        fotoOk = GroupApi.uploadPhoto(
                            membership.code, serverId, PhotoStore.comprimir(foto)
                        ).isSuccess
                    }
                    if (!fotoOk) {
                        runOnUiThread {
                            mensaje = "Aparcamiento subido al grupo, pero la foto no se " +
                                "pudo subir. Se reintentará al actualizar el grupo."
                        }
                    }
                }
                // Siempre refrescar: si la subida falló a medias, igual hay datos nuevos.
                actualizarGrupo(mostrarCarga = false)
            }
        }.start()
    }

    /**
     * Sube la foto local (ya comprimida al guardar) al spot del servidor.
     * Devuelve false si el móvil no conserva la foto o la subida falla.
     */
    private fun subirFotoLocal(code: String, serverId: Long, local: Spot): Boolean {
        return try {
            val archivo = PhotoStore.file(this, local.id)
            if (!archivo.exists()) return false
            GroupApi.uploadPhoto(code, serverId, archivo.readBytes()).isSuccess
        } catch (e: Exception) {
            false
        }
    }

    private fun borrarActual() {
        val actual = spots.firstOrNull() ?: return
        PhotoStore.delete(this, actual.id)
        spots = SpotStore.delete(this, actual.id)
        distanciaMetrosActual = null
        rumboActual = null
        mensaje = "Ya tienes el coche. Aparcamiento borrado."
    }

    private fun borrarDelHistorial(id: Long) {
        PhotoStore.delete(this, id)
        spots = SpotStore.delete(this, id)
        mensaje = "Aparcamiento borrado del historial."
    }

    // ------------------------------------------------------------------
    // Grupo (sin cuentas: solo un código de 6 caracteres)
    // ------------------------------------------------------------------

    /**
     * Descarga los aparcamientos del grupo en segundo plano (sin tocar los locales)
     * y sube los aparcamientos locales que aún no estén en el servidor
     * (misma latitud, longitud y fechaHora = ya está subido). También sube la
     * foto de los locales que están en el servidor pero sin foto. Después de
     * subir algo, refresca la lista del grupo una vez.
     */
    private fun actualizarGrupo(mostrarCarga: Boolean = true) {
        val membership = grupo ?: return
        if (mostrarCarga) cargandoGrupo = true
        Thread {
            val resultado = GroupApi.fetchSpots(membership.code)
            var subidos = 0
            var fotosSubidas = 0
            var lista = resultado.getOrNull()
            if (lista != null) {
                val enServidor = lista.associateBy { claveSpot(it.latitud, it.longitud, it.fechaHora) }
                for (local in SpotStore.load(this)) {
                    val clave = claveSpot(local.latitud, local.longitud, local.fechaHora)
                    val delServidor = enServidor[clave]
                    if (delServidor == null) {
                        val subido = GroupApi.uploadSpot(
                            membership.code,
                            GroupSpot(
                                name = membership.name,
                                latitud = local.latitud,
                                longitud = local.longitud,
                                fechaHora = local.fechaHora,
                                nota = notaParaGrupo(local),
                                direccion = local.direccion,
                                cocheNombre = local.cocheNombre,
                                cocheMarca = local.cocheMarca
                            )
                        )
                        val serverId = subido.getOrNull()
                        if (serverId != null) {
                            subidos++
                            if (serverId > 0 && local.foto.isNotBlank() &&
                                subirFotoLocal(membership.code, serverId, local)
                            ) {
                                fotosSubidas++
                            }
                        }
                    } else if (local.foto.isNotBlank() && delServidor.photoUrl.isBlank() &&
                        delServidor.id > 0 &&
                        subirFotoLocal(membership.code, delServidor.id, local)
                    ) {
                        // El aparcamiento ya estaba en el servidor, pero sin foto
                        // (p. ej. se guardó sin conexión y la foto falló al subir).
                        fotosSubidas++
                    }
                }
                if (subidos > 0 || fotosSubidas > 0) {
                    // Refrescar la lista del grupo una vez, ya con lo recién subido.
                    GroupApi.fetchSpots(membership.code).onSuccess { lista = it }
                }
            }
            val listaFinal = lista
            runOnUiThread {
                cargandoGrupo = false
                resultado
                    .onSuccess {
                        // Los ocultos de este móvil no se muestran, aunque el
                        // servidor los siga devolviendo (siguen en el grupo).
                        if (listaFinal != null) {
                            groupSpots = HiddenGroupSpots.filtrar(
                                this, membership.code, listaFinal
                            )
                        }
                        if (subidos > 0) {
                            mensaje = if (subidos == 1) {
                                "Se ha subido 1 aparcamiento pendiente al grupo."
                            } else {
                                "Se han subido $subidos aparcamientos pendientes al grupo."
                            }
                        } else if (fotosSubidas > 0) {
                            mensaje = if (fotosSubidas == 1) {
                                "Se ha subido 1 foto pendiente al grupo."
                            } else {
                                "Se han subido $fotosSubidas fotos pendientes al grupo."
                            }
                        }
                    }
                    .onFailure {
                        mensaje = "No se pudieron cargar los aparcamientos del " +
                            "grupo. Tus aparcamientos locales siguen intactos."
                    }
            }
        }.start()
    }

    // ------------------------------------------------------------------
    // Coches compartidos del grupo (v2.0)
    // ------------------------------------------------------------------

    /** True si ya hay un coche visible con ese nombre (sin mayúsculas). */
    private fun nombreCocheOcupado(nombre: String, excluirId: Long = 0L): Boolean =
        coches.any { it.id != excluirId && it.nombre.equals(nombre, ignoreCase = true) }

    /**
     * Alta de coche. Sin grupo, local como siempre. Con grupo, entra en la
     * lista del grupo (caché local al momento) y se sube en segundo plano;
     * sin conexión queda en cola y se sube al recuperar red.
     * Devuelve false si el nombre ya existe (para no cerrar el diálogo).
     */
    private fun anadirCoche(nombre: String, marca: String): Boolean {
        val membership = grupo
        if (membership == null) {
            if (nombreCocheOcupado(nombre)) {
                mensaje = "Ya tienes un coche con ese nombre."
                return false
            }
            coches = CarStore.add(
                this,
                Car(id = System.currentTimeMillis(), nombre = nombre, marca = marca)
            )
            mensaje = "Coche $nombre dado de alta. Ya puedes guardar la posición."
            return true
        }
        if (nombreCocheOcupado(nombre)) {
            mensaje = "Ya hay un coche del grupo con ese nombre."
            return false
        }
        // Id temporal negativo hasta que el servidor le dé el suyo.
        val temporal = Car(
            id = -System.currentTimeMillis(),
            nombre = nombre,
            marca = marca,
            creadoPor = membership.name,
            pendiente = true
        )
        coches = (coches + temporal).sortedBy { it.nombre.lowercase() }
        GroupCarStore.saveCache(this, membership.code, coches)
        GroupCarStore.enqueue(
            this, membership.code,
            PendingCarOp("create", temporal.id, nombre, marca)
        )
        mensaje = "Coche $nombre dado de alta en el grupo. " +
            "Ya puedes guardar la posición."
        sincronizarCochesGrupo()
        return true
    }

    /** Edición de coche, local o del grupo según haya grupo o no. */
    private fun editarCoche(coche: Car, nombre: String, marca: String): Boolean {
        val membership = grupo
        if (nombreCocheOcupado(nombre, excluirId = coche.id)) {
            mensaje = if (membership == null) {
                "Ya tienes un coche con ese nombre."
            } else {
                "Ya hay un coche del grupo con ese nombre."
            }
            return false
        }
        if (membership == null) {
            coches = CarStore.update(this, coche.copy(nombre = nombre, marca = marca))
        } else {
            coches = coches.map {
                if (it.id == coche.id) it.copy(nombre = nombre, marca = marca) else it
            }.sortedBy { it.nombre.lowercase() }
            GroupCarStore.saveCache(this, membership.code, coches)
            if (coche.id < 0) {
                // Aún no subió: se corrige el alta en cola, sin operación nueva.
                val cola = GroupCarStore.loadQueue(this, membership.code).map { op ->
                    if (op.tipo == "create" && op.carId == coche.id) {
                        op.copy(nombre = nombre, marca = marca)
                    } else {
                        op
                    }
                }
                GroupCarStore.saveQueue(this, membership.code, cola)
            } else {
                GroupCarStore.enqueue(
                    this, membership.code,
                    PendingCarOp("update", coche.id, nombre, marca)
                )
            }
            sincronizarCochesGrupo()
        }
        mensaje = "Coche $nombre actualizado."
        return true
    }

    /**
     * Borrado de coche. En el grupo desaparece para todos (cualquiera puede
     * borrar); las posiciones ya guardadas conservan nombre y marca.
     */
    private fun borrarCoche(coche: Car) {
        val membership = grupo
        if (membership == null) {
            coches = CarStore.delete(this, coche.id)
            mensaje = "Coche borrado."
            return
        }
        coches = coches.filter { it.id != coche.id }
        GroupCarStore.saveCache(this, membership.code, coches)
        if (coche.id < 0) {
            // Nunca llegó al servidor: basta quitar su alta de la cola.
            val cola = GroupCarStore.loadQueue(this, membership.code)
                .filter { !(it.tipo == "create" && it.carId == coche.id) }
            GroupCarStore.saveQueue(this, membership.code, cola)
        } else {
            GroupCarStore.enqueue(
                this, membership.code,
                PendingCarOp("delete", coche.id)
            )
            sincronizarCochesGrupo()
        }
        mensaje = "Coche borrado del grupo."
    }

    /**
     * Sube las operaciones de coches en cola y descarga la lista del grupo.
     * Sin conexión (o con el backend antiguo, sin coches) la caché y la cola
     * quedan como están y se reintenta en la próxima sincronización.
     * En la primera sincronización con éxito estando ya en un grupo, si hay
     * coches personales y aún no se resolvió, pregunta si compartirlos.
     */
    private fun sincronizarCochesGrupo() {
        val membership = grupo ?: return
        if (sincronizandoCoches) return
        sincronizandoCoches = true
        Thread {
            var cola = GroupCarStore.loadQueue(this, membership.code)
            // 1) Subir la cola en orden. Si algo falla, se para y queda
            //    para la próxima vez (el orden importa: alta antes que edición).
            val restantes = mutableListOf<PendingCarOp>()
            var bloqueado = false
            var indice = 0
            while (indice < cola.size) {
                val op = cola[indice]
                indice++
                if (bloqueado) {
                    restantes.add(op)
                    continue
                }
                val ok = when (op.tipo) {
                    "create" -> {
                        val creado = GroupApi.createCar(
                            membership.code, op.nombre, op.marca, membership.name
                        ).getOrNull()
                        if (creado != null) {
                            // Las operaciones siguientes sobre el id temporal
                            // pasan a apuntar al id del servidor.
                            cola = cola.map {
                                if (it.carId == op.carId && it !== op) {
                                    it.copy(carId = creado.id)
                                } else {
                                    it
                                }
                            }
                            // Y también las ya apartadas en esta pasada.
                            for (i in restantes.indices) {
                                if (restantes[i].carId == op.carId) {
                                    restantes[i] = restantes[i].copy(carId = creado.id)
                                }
                            }
                            true
                        } else {
                            false
                        }
                    }
                    "update" -> {
                        if (op.carId <= 0) {
                            false
                        } else {
                            val resultado = GroupApi.updateCar(
                                membership.code, op.carId, op.nombre, op.marca
                            )
                            // Si otro miembro ya puso ese nombre, la edición
                            // se descarta (manda la lista del servidor) en
                            // vez de bloquear la cola para siempre.
                            resultado.isSuccess ||
                                resultado.exceptionOrNull()?.message
                                    ?.contains("Ya hay un coche") == true
                        }
                    }
                    "delete" -> op.carId > 0 && GroupApi.deleteCar(
                        membership.code, op.carId
                    ).isSuccess
                    else -> true // Operación desconocida: se descarta.
                }
                if (!ok) {
                    bloqueado = true
                    restantes.add(op)
                }
            }
            // Si mientras tanto se salió del grupo, no resucitar su cola.
            if (GroupStore.load(this)?.code != membership.code) {
                runOnUiThread { sincronizandoCoches = false }
                return@Thread
            }
            GroupCarStore.saveQueue(this, membership.code, restantes)

            // 2) Descargar la lista del grupo y refrescar la caché.
            val descargados = GroupApi.fetchCars(membership.code).getOrNull()
            runOnUiThread {
                sincronizandoCoches = false
                // Si mientras tanto se salió o se cambió de grupo, no tocar nada.
                if (grupo?.code != membership.code) return@runOnUiThread
                if (descargados != null) {
                    // Los altas aún en cola se siguen viendo, marcados pendientes.
                    val pendientes = GroupCarStore.loadCache(this, membership.code)
                        .filter { it.pendiente }
                    val lista = (descargados + pendientes)
                        .distinctBy { it.id }
                        .sortedBy { it.nombre.lowercase() }
                    coches = lista
                    GroupCarStore.saveCache(this, membership.code, lista)
                    // Migración v2.0: primera vez en este grupo con coches
                    // personales, se pregunta antes de compartirlos.
                    if (!GroupCarStore.migrationDone(this, membership.code) &&
                        preguntaCompartir == null
                    ) {
                        val personales = CarStore.load(this)
                        if (personales.isEmpty()) {
                            GroupCarStore.setMigrationDone(this, membership.code)
                        } else {
                            preguntaCompartir = PreguntaCompartirCoches(
                                membership, personales, descargados, esCreacion = false
                            )
                        }
                    }
                    // Si entraron operaciones en cola mientras sincronizaba
                    // (p. ej. al responder compartir), se suben ahora.
                    if (GroupCarStore.loadQueue(this, membership.code).size >
                        restantes.size
                    ) {
                        sincronizarCochesGrupo()
                    }
                }
            }
        }.start()
    }

    /**
     * Respuesta a «¿compartir tus coches con el grupo?»: si acepta, los
     * personales que no dupliquen un nombre del grupo entran en cola de
     * subida; los duplicados se quedan fuera y se avisa. Si no acepta, los
     * personales quedan guardados en el móvil, sin mezclar.
     */
    private fun responderCompartirCoches(pregunta: PreguntaCompartirCoches, compartir: Boolean) {
        preguntaCompartir = null
        GroupCarStore.setMigrationDone(this, pregunta.membership.code)
        if (!compartir) {
            mensaje = "Tus coches quedan solo en este móvil. " +
                "En «Mis coches» ves los del grupo."
            return
        }
        val nombresGrupo = pregunta.delGrupo.map { it.nombre.lowercase() }.toSet()
        val aCompartir = pregunta.personales.filter {
            it.nombre.lowercase() !in nombresGrupo
        }
        val duplicados = pregunta.personales.size - aCompartir.size
        val ahora = System.currentTimeMillis()
        val temporales = aCompartir.mapIndexed { i, personal ->
            Car(
                id = -(ahora + i),
                nombre = personal.nombre,
                marca = personal.marca,
                creadoPor = pregunta.membership.name,
                pendiente = true
            )
        }
        if (grupo?.code == pregunta.membership.code) {
            coches = (coches + temporales)
                .distinctBy { it.nombre.lowercase() }
                .sortedBy { it.nombre.lowercase() }
            GroupCarStore.saveCache(this, pregunta.membership.code, coches)
        }
        for (temporal in temporales) {
            GroupCarStore.enqueue(
                this, pregunta.membership.code,
                PendingCarOp("create", temporal.id, temporal.nombre, temporal.marca)
            )
        }
        mensaje = when {
            aCompartir.isEmpty() ->
                "Tus coches ya estaban en el grupo; no se ha duplicado ninguno."
            duplicados > 0 ->
                "Coches compartidos con el grupo. $duplicados ya existían " +
                    "con ese nombre y no se han duplicado."
            else -> "Coches compartidos con el grupo."
        }
        sincronizarCochesGrupo()
    }

    /** Pide un código nuevo al backend y entra en ese grupo con el nombre visible dado. */
    private fun crearGrupo(nombre: String) {
        cargandoGrupo = true
        Thread {
            val resultado = GroupApi.createGroup()
            runOnUiThread {
                cargandoGrupo = false
                resultado
                    .onSuccess { codigo ->
                        val membership = GroupMembership(codigo, nombre)
                        val personales = CarStore.load(this)
                        GroupStore.save(this, membership)
                        grupo = membership
                        groupSpots = emptyList()
                        codigoCreado = codigo
                        // Grupo nuevo: su lista de coches empieza vacía.
                        coches = emptyList()
                        GroupCarStore.saveCache(this, codigo, emptyList())
                        if (personales.isEmpty()) {
                            GroupCarStore.setMigrationDone(this, codigo)
                        } else {
                            // Se pregunta antes de compartir los coches propios.
                            preguntaCompartir = PreguntaCompartirCoches(
                                membership, personales, emptyList(), esCreacion = true
                            )
                        }
                        actualizarGrupo()
                        sincronizarCochesGrupo()
                    }
                    .onFailure {
                        mensaje = "No se pudo crear el grupo. Comprueba la conexión " +
                            "e inténtalo de nuevo; la app sigue funcionando en local."
                    }
            }
        }.start()
    }

    /** Comprueba que el código existe y, si es así, entra en el grupo con el nombre dado. */
    private fun unirseGrupo(codigo: String, nombre: String) {
        val codigoLimpio = codigo.trim().uppercase()
        if (codigoLimpio.length != 6) {
            mensaje = "El código del grupo tiene 6 caracteres. Revísalo e inténtalo de nuevo."
            return
        }
        if (nombre.isBlank()) {
            mensaje = "Escribe tu nombre para que el grupo sepa quién aparcó."
            return
        }
        cargandoGrupo = true
        Thread {
            val resultado = GroupApi.groupExists(codigoLimpio)
            // Coches que ya tiene el grupo (null si no se pudieron cargar:
            // se entra igual y sincronizan después).
            val cochesGrupo = if (resultado.getOrNull() == true) {
                GroupApi.fetchCars(codigoLimpio).getOrNull()
            } else {
                null
            }
            runOnUiThread {
                cargandoGrupo = false
                resultado
                    .onSuccess { existe ->
                        if (!existe) {
                            mensaje = "No existe ningún grupo con el código $codigoLimpio. " +
                                "Revísalo o pide a quien creó el grupo que te lo confirme."
                        } else {
                            val membership = GroupMembership(codigoLimpio, nombre)
                            val personales = CarStore.load(this)
                            GroupStore.save(this, membership)
                            grupo = membership
                            groupSpots = emptyList()
                            // La lista visible pasa a ser la del grupo.
                            coches = cochesGrupo
                                ?: GroupCarStore.loadCache(this, codigoLimpio)
                            if (cochesGrupo != null) {
                                GroupCarStore.saveCache(this, codigoLimpio, cochesGrupo)
                            }
                            mensaje = "Te has unido al grupo $codigoLimpio."
                            if (personales.isEmpty()) {
                                GroupCarStore.setMigrationDone(this, codigoLimpio)
                            } else if (cochesGrupo != null) {
                                // Se pregunta antes de mezclar los coches propios.
                                preguntaCompartir = PreguntaCompartirCoches(
                                    membership, personales, cochesGrupo,
                                    esCreacion = false
                                )
                            }
                            // Si no se pudieron cargar los coches, la pregunta
                            // queda para la primera sincronización con éxito.
                            actualizarGrupo()
                            sincronizarCochesGrupo()
                        }
                    }
                    .onFailure {
                        mensaje = "No se pudo comprobar el código del grupo. Comprueba " +
                            "la conexión e inténtalo de nuevo."
                    }
            }
        }.start()
    }

    /**
     * Sale del grupo (los aparcamientos locales no se tocan). De los coches
     * del grupo se queda una copia local sin sincronizar, mezclada con los
     * personales que hubiera; el grupo conserva los suyos para los demás.
     */
    private fun salirGrupo() {
        val membership = grupo
        if (membership != null) {
            // Al salir se olvidan los aparcamientos ocultados de ese grupo:
            // si se vuelve a entrar, se ven todos de nuevo.
            HiddenGroupSpots.clear(this, membership.code)
            val personales = CarStore.load(this)
            val nombresPersonales = personales.map { it.nombre.lowercase() }.toSet()
            val ahora = System.currentTimeMillis()
            val copia = GroupCarStore.loadCache(this, membership.code)
                .filter { it.nombre.lowercase() !in nombresPersonales }
                .mapIndexed { i, coche ->
                    Car(id = ahora + i, nombre = coche.nombre, marca = coche.marca)
                }
            val mezclados = (personales + copia)
                .sortedBy { it.nombre.lowercase() }
            CarStore.save(this, mezclados)
            coches = mezclados
            GroupCarStore.clear(this, membership.code)
        }
        GroupStore.clear(this)
        grupo = null
        groupSpots = emptyList()
        mensaje = "Has salido del grupo. Tus aparcamientos y tus coches " +
            "siguen guardados en este móvil."
    }

    /** Copia el código del grupo al portapapeles para pegarlo en WhatsApp u otro medio. */
    private fun copiarCodigoGrupo() {
        val membership = grupo ?: return
        val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(
            ClipData.newPlainText("Código de grupo", membership.code)
        )
        mensaje = "Código ${membership.code} copiado. Pégalo donde quieras para compartirlo."
    }

    /** Comparte el código del grupo con otras apps (WhatsApp, correo…). */
    private fun compartirCodigoGrupo() {
        val membership = grupo ?: return
        val texto = "Únete a mi grupo de «Dónde aparqué» con el código ${membership.code}: " +
            "en la app, abre el menú de arriba a la derecha, «Grupo», «Unirse a un grupo» " +
            "y escribe este código."
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, texto)
        }
        val chooser = Intent.createChooser(intent, "Compartir código del grupo")
        if (chooser.resolveActivity(packageManager) != null) {
            startActivity(chooser)
        } else {
            mensaje = "No hay ninguna app para compartir el código. Usa «Copiar código»."
        }
    }

    /**
     * Elimina un aparcamiento del grupo SOLO de la vista de este móvil:
     * se guarda su id en los ocultos del grupo (sigue en el servidor y
     * los demás miembros lo siguen viendo) y se borra su foto en caché.
     */
    private fun ocultarSpotGrupo(spot: GroupSpot) {
        val membership = grupo ?: return
        HiddenGroupSpots.hide(this, membership.code, spot.id)
        groupSpots = groupSpots.filter { it.id != spot.id }
        if (spot.id > 0) PhotoStore.deleteGroupPhoto(this, spot.id)
        mensaje = "Aparcamiento eliminado de tu vista."
    }

    /** Abre la navegación a un aparcamiento (Google Maps o el navegador). */
    private fun comoLlegar(spot: Spot) {
        comoLlegarCoords(spot.latitud, spot.longitud)
    }

    /** Abre la navegación a unas coordenadas (también para aparcamientos del grupo). */
    private fun comoLlegarCoords(latitud: Double, longitud: Double) {
        val uri = Uri.parse("geo:$latitud,$longitud?q=$latitud,$longitud")
        val intent = Intent(Intent.ACTION_VIEW, uri)
        if (intent.resolveActivity(packageManager) != null) {
            startActivity(intent)
        } else {
            // Sin app de mapas: abrir Google Maps en el navegador.
            val web = Uri.parse(
                "https://www.google.com/maps/dir/?api=1&destination=$latitud,$longitud"
            )
            startActivity(Intent(Intent.ACTION_VIEW, web))
        }
    }

    // ------------------------------------------------------------------
    // Interfaz
    // ------------------------------------------------------------------

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    private fun PantallaPrincipal() {
        // El botón «atrás» del sistema vuelve a Inicio desde las pantallas del menú.
        BackHandler(enabled = pantalla != Pantalla.INICIO) {
            pantalla = Pantalla.INICIO
        }
        var nota by remember { mutableStateOf("") }
        var planta by remember { mutableStateOf("") }
        val actual = spots.firstOrNull()
        val anteriores = spots.drop(1)

        Scaffold(
            topBar = {
                TopAppBar(
                    title = {
                        Text(
                            when (pantalla) {
                                Pantalla.INICIO -> "Dónde aparqué"
                                Pantalla.COCHES -> "Mis coches"
                                Pantalla.GRUPO -> "Grupo"
                            }
                        )
                    },
                    actions = {
                        IconButton(onClick = { menuAbierto = true }) {
                            Icon(Icons.Filled.Menu, contentDescription = "Menú")
                        }
                        DropdownMenu(
                            expanded = menuAbierto,
                            onDismissRequest = { menuAbierto = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("Añadir Coche") },
                                onClick = {
                                    menuAbierto = false
                                    pantalla = Pantalla.COCHES
                                    // Al abrir «Mis coches», lista del grupo al día.
                                    if (grupo != null) sincronizarCochesGrupo()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Grupo") },
                                onClick = {
                                    menuAbierto = false
                                    pantalla = Pantalla.GRUPO
                                    if (grupo != null) actualizarGrupo()
                                }
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        titleContentColor = MaterialTheme.colorScheme.onPrimary,
                        actionIconContentColor = MaterialTheme.colorScheme.onPrimary
                    )
                )
            }
        ) { padding ->
            when (pantalla) {
                Pantalla.INICIO -> Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding)
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.Top
                ) {
                // Botón principal: guardar dónde aparco (degradado del icono).
                Button(
                    onClick = { guardarAparcamiento() },
                    enabled = !buscando,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color.Transparent,
                        contentColor = Color.White,
                        disabledContainerColor = Color.Transparent,
                        disabledContentColor = Color.White.copy(alpha = 0.6f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(64.dp)
                        .background(DegradadoPrincipal, RoundedCornerShape(32.dp))
                ) {
                    Icon(Icons.Filled.Place, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "Guardar dónde aparco",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                if (buscando) {
                    Spacer(Modifier.height(12.dp))
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Buscando tu posición GPS… puede tardar unos segundos.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }

                mensaje?.let {
                    Spacer(Modifier.height(12.dp))
                    Text(it, style = MaterialTheme.typography.bodyMedium)
                }

                if (actual == null) {
                    // Estado vacío: explica el uso en una frase.
                    Spacer(Modifier.height(16.dp))
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.secondaryContainer
                        )
                    ) {
                        Text(
                            "Aún no has guardado ningún aparcamiento.\n\n" +
                                "Cuando aparques, pulsa «Guardar dónde aparco» y la app " +
                                "recordará el sitio exacto para que puedas volver " +
                                "mañana sin dar vueltas.",
                            modifier = Modifier.padding(16.dp),
                            style = MaterialTheme.typography.bodyLarge
                        )
                    }
                } else {
                    // Tarjeta del aparcamiento actual.
                    Spacer(Modifier.height(16.dp))
                    Text(
                        "Tu coche está aquí",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(8.dp))
                    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            if (actual.foto.isNotBlank()) {
                                FotoLocal(
                                    spot = actual,
                                    onAmpliar = { fotoAmpliada = it }
                                )
                                Spacer(Modifier.height(12.dp))
                            }
                            Text(
                                tituloSpot(actual),
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                formatearFecha(actual.fechaHora),
                                style = MaterialTheme.typography.bodyMedium
                            )
                            val cocheActual = textoCoche(actual.cocheNombre, actual.cocheMarca)
                            if (cocheActual.isNotBlank()) {
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    "Coche: $cocheActual",
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                            if (actual.planta.isNotBlank()) {
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    "Planta ${actual.planta} del parking",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            if (actual.nota.isNotBlank()) {
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    "Nota: ${actual.nota}",
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                            Spacer(Modifier.height(12.dp))
                            // Distancia destacada, como referencia rápida al volver.
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(DegradadoPrincipal)
                                    .padding(16.dp)
                            ) {
                                Column {
                                    val metros = distanciaMetrosActual
                                    if (metros == null) {
                                        Text(
                                            "Distancia sin calcular",
                                            color = Color.White,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            "Pulsa «Actualizar» para ver a cuánto está tu coche.",
                                            color = Color.White.copy(alpha = 0.9f),
                                            style = MaterialTheme.typography.bodyMedium
                                        )
                                    } else {
                                        Text(
                                            formatearDistanciaCorta(metros),
                                            color = Color.White,
                                            fontSize = 40.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            "≈ ${minutosAndando(metros)} min andando" +
                                                (rumboActual?.let { " · hacia el $it" } ?: ""),
                                            color = Color.White.copy(alpha = 0.95f),
                                            style = MaterialTheme.typography.bodyLarge
                                        )
                                    }
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End
                            ) {
                                TextButton(onClick = { actualizarDistanciaFresca() }) {
                                    Icon(
                                        Icons.Filled.Refresh,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text("Actualizar distancia")
                                }
                            }
                            Button(
                                onClick = { comoLlegar(actual) },
                                modifier = Modifier.fillMaxWidth().height(56.dp)
                            ) {
                                Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text("Cómo llegar", fontSize = 17.sp, fontWeight = FontWeight.Bold)
                            }
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = { verEnMapa(actual) },
                                    modifier = Modifier.weight(1f).height(48.dp)
                                ) {
                                    Icon(Icons.Filled.Place, contentDescription = null)
                                    Spacer(Modifier.width(4.dp))
                                    Text("Mapa")
                                }
                                OutlinedButton(
                                    onClick = { compartirSpot(actual) },
                                    modifier = Modifier.weight(1f).height(48.dp)
                                ) {
                                    Icon(Icons.Filled.Share, contentDescription = null)
                                    Spacer(Modifier.width(4.dp))
                                    Text("Compartir")
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            OutlinedButton(
                                onClick = { dialogoBorrarActual = true },
                                modifier = Modifier.fillMaxWidth().height(48.dp)
                            ) {
                                Icon(Icons.Filled.Check, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text("Ya tengo el coche")
                            }
                        }
                    }

                    // Historial de aparcamientos anteriores.
                    if (anteriores.isNotEmpty()) {
                        Spacer(Modifier.height(20.dp))
                        Text(
                            "Aparcamientos anteriores",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(8.dp))
                        for (spot in anteriores) {
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 8.dp)
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp)
                                ) {
                                    if (spot.foto.isNotBlank()) {
                                        FotoLocal(
                                            spot = spot,
                                            onAmpliar = { fotoAmpliada = it }
                                        )
                                        Spacer(Modifier.height(12.dp))
                                    }
                                    Text(
                                        tituloSpot(spot),
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        formatearFecha(spot.fechaHora),
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                    val cocheHistorial = textoCoche(spot.cocheNombre, spot.cocheMarca)
                                    if (cocheHistorial.isNotBlank()) {
                                        Text(
                                            "Coche: $cocheHistorial",
                                            style = MaterialTheme.typography.bodyMedium
                                        )
                                    }
                                    if (spot.planta.isNotBlank()) {
                                        Text(
                                            "Planta ${spot.planta} del parking",
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    if (spot.nota.isNotBlank()) {
                                        Text(
                                            "Nota: ${spot.nota}",
                                            style = MaterialTheme.typography.bodyMedium
                                        )
                                    }
                                    Spacer(Modifier.height(12.dp))
                                    BotonesIrEliminar(
                                        onIr = { comoLlegar(spot) },
                                        onEliminar = { borrarDelHistorial(spot.id) }
                                    )
                                }
                            }
                        }
                    }
                }

                if (grupo != null) {
                    Spacer(Modifier.height(20.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "Aparcamientos del grupo",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(
                            onClick = { actualizarGrupo() },
                            enabled = !cargandoGrupo
                        ) {
                            Icon(
                                Icons.Filled.Refresh,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text("Actualizar")
                        }
                    }
                    if (cargandoGrupo) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        Spacer(Modifier.height(8.dp))
                    }
                    ListaAparcamientosGrupo()
                }

                Spacer(Modifier.height(16.dp))
                Text(
                    if (grupo == null) {
                        "Tus aparcamientos se guardan solo en este móvil. " +
                            "Se conservan los últimos ${SpotStore.MAX_SPOTS}."
                    } else {
                        "Tus aparcamientos se guardan en este móvil y se comparten " +
                            "con el grupo. Se conservan los últimos ${SpotStore.MAX_SPOTS} en local."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
                Pantalla.COCHES -> ContenidoCoches(padding)
                Pantalla.GRUPO -> ContenidoGrupo(padding)
            }
        }

        // Diálogo para elegir el coche y añadir la nota al guardar.
        if (dialogoGuardar) {
            // Si solo hay un coche dado de alta, queda elegido por defecto.
            var cocheElegidoId by remember {
                mutableStateOf(if (coches.size == 1) coches[0].id else 0L)
            }
            AlertDialog(
                onDismissRequest = { dialogoGuardar = false; nota = ""; planta = ""; fotoPendiente = null },
                title = { Text("Aparcamiento guardado") },
                text = {
                    Column {
                        Text(
                            "Coche (obligatorio)",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(8.dp))
                        if (coches.isEmpty()) {
                            Text(
                                "Aún no tienes ningún coche dado de alta. " +
                                    "Da de alta uno para poder guardar la posición."
                            )
                        } else {
                            for (coche in coches) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { cocheElegidoId = coche.id },
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    RadioButton(
                                        selected = cocheElegidoId == coche.id,
                                        onClick = { cocheElegidoId = coche.id }
                                    )
                                    Text(textoCoche(coche.nombre, coche.marca))
                                }
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        Text("¿Quieres añadir una nota para encontrarlo mejor?")
                        Spacer(Modifier.height(12.dp))
                        OutlinedTextField(
                            value = nota,
                            onValueChange = { nota = it },
                            label = { Text("Nota (columna, referencia…)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(12.dp))
                        Text(
                            "Planta del parking (si es subterráneo)",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(8.dp))
                        // Selector de planta: «—» = sin planta indicada.
                        for (fila in listOf(
                            listOf("", "-3", "-2", "-1"),
                            listOf("0", "1", "2")
                        )) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                for (opcion in fila) {
                                    if (planta == opcion) {
                                        Button(
                                            onClick = { planta = opcion },
                                            modifier = Modifier.weight(1f).height(48.dp)
                                        ) { Text(if (opcion.isEmpty()) "—" else opcion) }
                                    } else {
                                        OutlinedButton(
                                            onClick = { planta = opcion },
                                            modifier = Modifier.weight(1f).height(48.dp)
                                        ) { Text(if (opcion.isEmpty()) "—" else opcion) }
                                    }
                                }
                                // Hueco para que la segunda fila no estire los botones.
                                if (fila.size < 4) Spacer(Modifier.weight(1f))
                            }
                            Spacer(Modifier.height(8.dp))
                        }
                        Text(
                            "Foto (opcional)",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(8.dp))
                        fotoPendiente?.let { bmp ->
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = "Foto elegida",
                                modifier = Modifier
                                    .size(120.dp)
                                    .clip(RoundedCornerShape(8.dp)),
                                contentScale = ContentScale.Crop
                            )
                            Spacer(Modifier.height(4.dp))
                            TextButton(onClick = { fotoPendiente = null }) {
                                Text("Quitar foto")
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = { hacerFoto() },
                                modifier = Modifier.weight(1f)
                            ) { Text("Hacer foto") }
                            OutlinedButton(
                                onClick = { fotoGaleriaLauncher.launch("image/*") },
                                modifier = Modifier.weight(1f)
                            ) { Text("Galería") }
                        }
                    }
                },
                confirmButton = {
                    if (coches.isEmpty()) {
                        // Sin coches no se puede guardar: el botón lleva a la gestión de coches.
                        TextButton(onClick = {
                            dialogoGuardar = false
                            nota = ""
                            planta = ""
                            fotoPendiente = null
                            pantalla = Pantalla.COCHES
                        }) { Text("Dar de alta un coche") }
                    } else {
                        TextButton(onClick = {
                            val coche = coches.firstOrNull { it.id == cocheElegidoId }
                            if (coche == null) {
                                mensaje = "Elige un coche para guardar la posición."
                            } else {
                                dialogoGuardar = false
                                val notaGuardada = nota
                                val plantaGuardada = planta
                                val fotoGuardada = fotoPendiente
                                nota = ""
                                planta = ""
                                fotoPendiente = null
                                // La dirección se resuelve en segundo plano dentro de confirmarGuardado.
                                confirmarGuardado(notaGuardada, plantaGuardada, fotoGuardada, coche) {}
                            }
                        }) { Text("Guardar") }
                    }
                },
                dismissButton = {
                    TextButton(onClick = { dialogoGuardar = false; nota = ""; planta = ""; fotoPendiente = null }) {
                        Text("Cancelar")
                    }
                }
            )
        }

        // Dar de alta un coche: nombre obligatorio, marca opcional.
        if (dialogoCoches) {
            var nombreCoche by remember { mutableStateOf("") }
            var marcaCoche by remember { mutableStateOf("") }
            AlertDialog(
                onDismissRequest = { dialogoCoches = false },
                title = { Text("Añadir coche") },
                text = {
                    Column {
                        OutlinedTextField(
                            value = nombreCoche,
                            onValueChange = { nombreCoche = it },
                            label = { Text("Nombre *") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(12.dp))
                        OutlinedTextField(
                            value = marcaCoche,
                            onValueChange = { marcaCoche = it },
                            label = { Text("Marca (opcional)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                },
                confirmButton = {
                    TextButton(onClick = {
                        if (nombreCoche.isBlank()) {
                            mensaje = "El nombre del coche es obligatorio."
                        } else if (anadirCoche(nombreCoche.trim(), marcaCoche.trim())) {
                            dialogoCoches = false
                        }
                    }) { Text("Guardar") }
                },
                dismissButton = {
                    TextButton(onClick = { dialogoCoches = false }) {
                        Text("Cancelar")
                    }
                }
            )
        }

        // Editar un coche: nombre y marca con los datos actuales ya puestos.
        cocheAEditar?.let { coche ->
            var nombreEditar by remember(coche.id) { mutableStateOf(coche.nombre) }
            var marcaEditar by remember(coche.id) { mutableStateOf(coche.marca) }
            AlertDialog(
                onDismissRequest = { cocheAEditar = null },
                title = { Text("Editar coche") },
                text = {
                    Column {
                        OutlinedTextField(
                            value = nombreEditar,
                            onValueChange = { nombreEditar = it },
                            label = { Text("Nombre *") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(12.dp))
                        OutlinedTextField(
                            value = marcaEditar,
                            onValueChange = { marcaEditar = it },
                            label = { Text("Marca (opcional)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                },
                confirmButton = {
                    TextButton(onClick = {
                        if (nombreEditar.isBlank()) {
                            mensaje = "El nombre del coche es obligatorio."
                        } else if (editarCoche(coche, nombreEditar.trim(), marcaEditar.trim())) {
                            cocheAEditar = null
                        }
                    }) { Text("Guardar") }
                },
                dismissButton = {
                    TextButton(onClick = { cocheAEditar = null }) {
                        Text("Cancelar")
                    }
                }
            )
        }

        // Confirmación antes de borrar un coche del registro (las posiciones
        // ya guardadas con ese coche conservan su nombre y su marca). En el
        // grupo, el borrado es para todos y se avisa de ello.
        cocheABorrar?.let { coche ->
            AlertDialog(
                onDismissRequest = { cocheABorrar = null },
                title = { Text("Borrar coche") },
                text = {
                    Text(
                        if (grupo == null) {
                            "¿Seguro que quieres borrar el coche " +
                                "${textoCoche(coche.nombre, coche.marca)}? " +
                                "Las posiciones ya guardadas con este coche " +
                                "conservarán su nombre."
                        } else {
                            "¿Seguro que quieres borrar el coche " +
                                "${textoCoche(coche.nombre, coche.marca)}? " +
                                "Este coche desaparecerá para todo el grupo. " +
                                "Las posiciones ya guardadas con este coche " +
                                "conservarán su nombre."
                        }
                    )
                },
                confirmButton = {
                    TextButton(onClick = {
                        cocheABorrar = null
                        borrarCoche(coche)
                    }) { Text("Sí, ya lo tengo") }
                },
                dismissButton = {
                    TextButton(onClick = { cocheABorrar = null }) {
                        Text("Cancelar")
                    }
                }
            )
        }

        // Confirmación antes de borrar el aparcamiento actual.
        if (dialogoBorrarActual) {
            AlertDialog(
                onDismissRequest = { dialogoBorrarActual = false },
                title = { Text("Ya tengo el coche") },
                text = { Text("Se borrará el aparcamiento actual. El historial anterior se conserva.") },
                confirmButton = {
                    TextButton(onClick = {
                        dialogoBorrarActual = false
                        borrarActual()
                    }) { Text("Borrar") }
                },
                dismissButton = {
                    TextButton(onClick = { dialogoBorrarActual = false }) {
                        Text("Cancelar")
                    }
                }
            )
        }

        // Código creado: se muestra para compartirlo con el grupo.
        codigoCreado?.let { codigo ->
            AlertDialog(
                onDismissRequest = { codigoCreado = null },
                title = { Text("Grupo creado") },
                text = {
                    Text(
                        "Tu código de grupo es $codigo.\n\n" +
                            "Pásaselo a quien quieras que se una: en su móvil, " +
                            "«Unirse a un grupo» y escribir este código."
                    )
                },
                confirmButton = {
                    TextButton(onClick = { codigoCreado = null }) { Text("Entendido") }
                }
            )
        }

        // ¿Compartir los coches personales con el grupo? Se pregunta al
        // crear un grupo, al unirse a uno y en la primera apertura de la
        // v2.0 estando ya en un grupo. Nunca se mezclan sin preguntar.
        preguntaCompartir?.let { pregunta ->
            val nombresGrupo = pregunta.delGrupo.map { it.nombre.lowercase() }.toSet()
            val duplicados = pregunta.personales.filter {
                it.nombre.lowercase() in nombresGrupo
            }
            AlertDialog(
                onDismissRequest = { responderCompartirCoches(pregunta, false) },
                title = { Text("Coches del grupo") },
                text = {
                    Column {
                        Text(
                            if (pregunta.esCreacion) {
                                "¿Compartir tus ${pregunta.personales.size} coches " +
                                    "con el grupo? Quien se una los verá y podrá " +
                                    "usarlos al aparcar."
                            } else {
                                "El grupo tiene ${pregunta.delGrupo.size} coches. " +
                                    "¿Añadir también tus ${pregunta.personales.size} " +
                                    "coches al grupo? Los verá todo el grupo."
                            }
                        )
                        if (duplicados.isNotEmpty()) {
                            Spacer(Modifier.height(8.dp))
                            Text(
                                "Ya hay en el grupo un coche llamado " +
                                    duplicados.joinToString(", ") { "«${it.nombre}»" } +
                                    ": ese no se duplicará."
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "Si no los compartes, quedan guardados solo en " +
                                "este móvil y en «Mis coches» verás los del grupo."
                        )
                    }
                },
                confirmButton = {
                    TextButton(onClick = { responderCompartirCoches(pregunta, true) }) {
                        Text("Compartir")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { responderCompartirCoches(pregunta, false) }) {
                        Text("No compartir")
                    }
                }
            )
        }

        // Confirmación antes de salir del grupo.
        if (dialogoSalirGrupo) {
            AlertDialog(
                onDismissRequest = { dialogoSalirGrupo = false },
                title = { Text("Salir del grupo") },
                text = { Text("¿Seguro que quieres salir del grupo? Tus aparcamientos " +
                    "locales seguirán guardados en este móvil y te quedarás " +
                    "una copia de los coches del grupo.") },
                confirmButton = {
                    TextButton(onClick = {
                        dialogoSalirGrupo = false
                        salirGrupo()
                    }) { Text("Salir") }
                },
                dismissButton = {
                    TextButton(onClick = { dialogoSalirGrupo = false }) {
                        Text("Cancelar")
                    }
                }
            )
        }

        // Confirmación antes de eliminar un aparcamiento del grupo de la vista
        // de este móvil (el aparcamiento sigue en el grupo para los demás).
        spotGrupoAOcultar?.let { spot ->
            AlertDialog(
                onDismissRequest = { spotGrupoAOcultar = null },
                title = { Text("Eliminar de tu vista") },
                text = { Text("¿Eliminar este aparcamiento de tu vista? Solo " +
                    "desaparecerá en este móvil; los demás miembros del grupo " +
                    "seguirán viéndolo.") },
                confirmButton = {
                    TextButton(onClick = {
                        spotGrupoAOcultar = null
                        ocultarSpotGrupo(spot)
                    }) { Text("Borrar") }
                },
                dismissButton = {
                    TextButton(onClick = { spotGrupoAOcultar = null }) {
                        Text("Cancelar")
                    }
                }
            )
        }

        // Foto ampliada a pantalla (al pulsar una miniatura).
        fotoAmpliada?.let { bmp ->
            Dialog(onDismissRequest = { fotoAmpliada = null }) {
                Card {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = "Foto del aparcamiento",
                            modifier = Modifier.fillMaxWidth(),
                            contentScale = ContentScale.FillWidth
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            TextButton(onClick = { fotoAmpliada = null }) {
                                Text("Cerrar")
                            }
                        }
                    }
                }
            }
        }
    }

    /** Lista de aparcamientos compartidos por el grupo (Inicio y pantalla Grupo). */
    @Composable
    private fun ListaAparcamientosGrupo() {
        if (groupSpots.isEmpty() && !cargandoGrupo) {
            Text(
                "Aún nadie del grupo ha compartido dónde aparcó.",
                style = MaterialTheme.typography.bodyMedium
            )
            return
        }
        for (groupSpot in groupSpots) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp)
                ) {
                    if (groupSpot.photoUrl.isNotBlank()) {
                        FotoGrupo(
                            spot = groupSpot,
                            onAmpliar = { fotoAmpliada = it }
                        )
                        Spacer(Modifier.height(12.dp))
                    }
                    Text(
                        tituloGroupSpot(groupSpot),
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        "${groupSpot.name} · ${formatearFecha(groupSpot.fechaHora)}",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    val cocheGrupo = textoCoche(groupSpot.cocheNombre, groupSpot.cocheMarca)
                    if (cocheGrupo.isNotBlank()) {
                        Text(
                            "Coche: $cocheGrupo",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                    if (groupSpot.nota.isNotBlank()) {
                        Text(
                            "Nota: ${groupSpot.nota}",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    BotonesIrEliminar(
                        onIr = {
                            comoLlegarCoords(groupSpot.latitud, groupSpot.longitud)
                        },
                        onEliminar = { spotGrupoAOcultar = groupSpot }
                    )
                }
            }
        }
    }

    /** Enlace para volver a Inicio, común a las pantallas del menú. */
    @Composable
    private fun VolverInicio() {
        TextButton(onClick = { pantalla = Pantalla.INICIO }) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
            Spacer(Modifier.width(4.dp))
            Text("Volver a Inicio")
        }
    }

    /** Gestión de coches: lista con edición y borrado, y alta de coches nuevos. */
    @Composable
    private fun ContenidoCoches(padding: PaddingValues) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp, vertical = 12.dp)
                .verticalScroll(rememberScrollState())
        ) {
            VolverInicio()
            mensaje?.let {
                Spacer(Modifier.height(8.dp))
                Text(it, style = MaterialTheme.typography.bodyMedium)
            }
            Spacer(Modifier.height(8.dp))
            Text(
                "Mis coches",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(4.dp))
            Text(
                if (grupo == null) {
                    "Estos coches están solo en este móvil."
                } else {
                    "Estos coches son del grupo: los ve todo el grupo y " +
                        "los cambios se comparten."
                },
                style = MaterialTheme.typography.bodyMedium
            )
            Spacer(Modifier.height(8.dp))
            if (coches.isEmpty()) {
                Text(
                    "Aún no tienes ningún coche dado de alta. " +
                        "Da de alta al menos uno: al guardar dónde " +
                        "aparcas tendrás que elegir con qué coche.",
                    style = MaterialTheme.typography.bodyMedium
                )
            } else {
                for (coche in coches) {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    coche.nombre,
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.Bold
                                )
                                if (coche.marca.isNotBlank()) {
                                    Text(
                                        coche.marca,
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                }
                                if (grupo != null && coche.creadoPor.isNotBlank()) {
                                    Text(
                                        "Añadido por ${coche.creadoPor}",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                                if (coche.pendiente) {
                                    Text(
                                        "Pendiente de subir al grupo",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                            }
                            IconButton(onClick = { cocheAEditar = coche }) {
                                Icon(
                                    Icons.Filled.Edit,
                                    contentDescription = "Editar coche"
                                )
                            }
                            IconButton(onClick = { cocheABorrar = coche }) {
                                Icon(
                                    Icons.Filled.Delete,
                                    contentDescription = "Borrar coche"
                                )
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            Button(
                onClick = { dialogoCoches = true },
                modifier = Modifier.fillMaxWidth()
            ) { Text("Añadir coche") }
            Spacer(Modifier.height(12.dp))
            Text(
                "Al guardar dónde aparcas tendrás que elegir uno de estos coches. " +
                    "Si borras un coche, las posiciones ya guardadas con él " +
                    "conservarán su nombre.",
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }

    /** Gestión del grupo: datos y código si hay grupo, crear o unirse si no lo hay. */
    @Composable
    private fun ContenidoGrupo(padding: PaddingValues) {
        var nombreCrear by remember { mutableStateOf("") }
        var codigoUnirse by remember { mutableStateOf("") }
        var nombreUnirse by remember { mutableStateOf("") }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp, vertical = 12.dp)
                .verticalScroll(rememberScrollState())
        ) {
            VolverInicio()
            mensaje?.let {
                Spacer(Modifier.height(8.dp))
                Text(it, style = MaterialTheme.typography.bodyMedium)
            }
            Spacer(Modifier.height(8.dp))
            Text(
                "Grupo",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(8.dp))
            val membershipActual = grupo
            if (membershipActual == null) {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            "Crear un grupo",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "Crea un grupo y comparte su código con quien quieras " +
                                "que se una. Sin grupo, la app funciona solo en este móvil.",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Spacer(Modifier.height(12.dp))
                        OutlinedTextField(
                            value = nombreCrear,
                            onValueChange = { nombreCrear = it },
                            label = { Text("Tu nombre (p. ej. Marcos)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(12.dp))
                        Button(
                            onClick = {
                                if (nombreCrear.isBlank()) {
                                    mensaje = "Escribe tu nombre para que el grupo " +
                                        "sepa quién aparcó."
                                } else {
                                    crearGrupo(nombreCrear.trim())
                                }
                            },
                            enabled = !cargandoGrupo,
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("Crear grupo") }
                    }
                }
                Spacer(Modifier.height(16.dp))
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            "Unirse a un grupo",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "Si alguien ya ha creado un grupo, escribe su código " +
                                "de 6 caracteres para entrar.",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Spacer(Modifier.height(12.dp))
                        OutlinedTextField(
                            value = codigoUnirse,
                            onValueChange = {
                                codigoUnirse = it.uppercase()
                                    .filter { c -> c.isLetterOrDigit() }.take(6)
                            },
                            label = { Text("Código del grupo (6 caracteres)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(12.dp))
                        OutlinedTextField(
                            value = nombreUnirse,
                            onValueChange = { nombreUnirse = it },
                            label = { Text("Tu nombre (p. ej. Marcos)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(12.dp))
                        Button(
                            onClick = { unirseGrupo(codigoUnirse, nombreUnirse.trim()) },
                            enabled = !cargandoGrupo,
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("Unirse") }
                    }
                }
            } else {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            "Código del grupo",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Text(
                            membershipActual.code,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Tu nombre en el grupo: ${membershipActual.name}",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Spacer(Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = { copiarCodigoGrupo() },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Copiar código")
                            }
                            OutlinedButton(
                                onClick = { compartirCodigoGrupo() },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    Icons.Filled.Share,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text("Compartir")
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = { actualizarGrupo() },
                                enabled = !cargandoGrupo,
                                modifier = Modifier.weight(1f)
                            ) { Text("Actualizar") }
                            OutlinedButton(
                                onClick = { dialogoSalirGrupo = true },
                                enabled = !cargandoGrupo,
                                modifier = Modifier.weight(1f)
                            ) { Text("Salir del grupo") }
                        }
                    }
                }
                if (cargandoGrupo) {
                    Spacer(Modifier.height(12.dp))
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
                Spacer(Modifier.height(12.dp))
                Text(
                    "Pasa el código a quien quieras que se una: en su móvil, " +
                        "menú → «Grupo» → «Unirse a un grupo» y escribir este código.",
                    style = MaterialTheme.typography.bodyMedium
                )
                // Lista completa también en esta pantalla, para gestionar el grupo.
                Spacer(Modifier.height(20.dp))
                Text(
                    "Aparcamientos del grupo",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(8.dp))
                ListaAparcamientosGrupo()
            }
        }
    }
}

/**
 * Foto de una tarjeta de aparcamiento a todo el ancho (proporción 16:10,
 * recortada sin deformar; al pulsarla se amplía). Mientras carga deja un
 * hueco del mismo tamaño para que la tarjeta no salte; sin foto, el
 * llamante no la pinta y no queda hueco.
 */
@Composable
private fun FotoTarjeta(bitmap: Bitmap?, onAmpliar: (Bitmap) -> Unit) {
    val forma = RoundedCornerShape(12.dp)
    if (bitmap == null) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 10f)
                .clip(forma)
                .background(MaterialTheme.colorScheme.surfaceVariant)
        )
    } else {
        Image(
            bitmap = bitmap.asImageBitmap(),
            contentDescription = "Foto del aparcamiento",
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 10f)
                .clip(forma)
                .clickable { onAmpliar(bitmap) },
            contentScale = ContentScale.Crop
        )
    }
}

/**
 * Fila de acciones de una tarjeta de aparcamiento, bajo la dirección y la
 * nota: «Ir» y «Eliminar», los dos como botones a partes iguales.
 */
@Composable
private fun BotonesIrEliminar(onIr: () -> Unit, onEliminar: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Button(
            onClick = onIr,
            modifier = Modifier.weight(1f).height(48.dp)
        ) {
            Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("Ir")
        }
        OutlinedButton(
            onClick = onEliminar,
            modifier = Modifier.weight(1f).height(48.dp)
        ) {
            Icon(Icons.Filled.Delete, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("Eliminar")
        }
    }
}

/** Foto grande de un aparcamiento propio (se lee del almacenamiento privado). */
@Composable
private fun FotoLocal(spot: Spot, onAmpliar: (Bitmap) -> Unit) {
    if (spot.foto.isBlank()) return
    val context = LocalContext.current
    var bitmap by remember(spot.id, spot.foto) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(spot.id, spot.foto) {
        bitmap = withContext(Dispatchers.IO) { PhotoStore.loadBitmap(context, spot.id, 1024) }
    }
    FotoTarjeta(bitmap, onAmpliar)
}

/** Foto grande de un aparcamiento del grupo (caché en disco o descarga). */
@Composable
private fun FotoGrupo(spot: GroupSpot, onAmpliar: (Bitmap) -> Unit) {
    if (spot.photoUrl.isBlank()) return
    val context = LocalContext.current
    var bitmap by remember(spot.photoUrl) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(spot.photoUrl) {
        bitmap = withContext(Dispatchers.IO) {
            PhotoStore.loadGroupPhoto(context, spot.id, spot.photoUrl)
        }
    }
    FotoTarjeta(bitmap, onAmpliar)
}

/** Dirección legible del punto, o coordenadas si no hay dirección. */
private fun tituloSpot(spot: Spot): String {
    return if (spot.direccion.isNotBlank()) {
        spot.direccion
    } else {
        String.format(Locale.US, "%.5f, %.5f", spot.latitud, spot.longitud)
    }
}

/** Igual que [tituloSpot], para un aparcamiento del grupo. */
private fun tituloGroupSpot(spot: GroupSpot): String {
    return if (spot.direccion.isNotBlank()) {
        spot.direccion
    } else {
        String.format(Locale.US, "%.5f, %.5f", spot.latitud, spot.longitud)
    }
}

/** Clave de coincidencia local ↔ servidor (coords a ~10 cm para evitar ruido float). */
private fun claveSpot(latitud: Double, longitud: Double, fechaHora: Long): Triple<Long, Long, Long> {
    return Triple(
        (latitud * 1_000_000.0).toLong(),
        (longitud * 1_000_000.0).toLong(),
        fechaHora
    )
}

/** Fecha y hora en formato dd/MM/yyyy HH:mm. */
private fun formatearFecha(millis: Long): String {
    val formato = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale("es", "ES"))
    return formato.format(Date(millis))
}

/** Distancia corta para destacar: «210 m» o «1,2 km». */
private fun formatearDistanciaCorta(metros: Float): String {
    return if (metros < 1000) {
        "${metros.toInt()} m"
    } else {
        val km = String.format(Locale("es", "ES"), "%.1f", metros / 1000)
        "$km km"
    }
}

/** Minutos andando estimados a paso normal (80 m/min, mínimo 1). */
private fun minutosAndando(metros: Float): Int =
    maxOf(1, kotlin.math.round(metros / 80f).toInt())

/** Distancia en formato legible: «a 350 m de ti» o «a 1,2 km de ti». */
private fun formatearDistancia(metros: Float): String {
    return if (metros < 1000) {
        "a ${metros.toInt()} m de ti"
    } else {
        val km = String.format(Locale("es", "ES"), "%.1f", metros / 1000)
        "a $km km de ti"
    }
}

/**
 * Dirección aproximada de unas coordenadas con el Geocoder del sistema.
 * Función bloqueante: llamarla siempre desde un hilo en segundo plano.
 * Devuelve "" si no hay servicio de geocodificación o si falla
 * (la app funciona igual sin dirección: muestra las coordenadas).
 */
fun direccionDe(context: Context, latitud: Double, longitud: Double): String {
    return try {
        if (!Geocoder.isPresent()) return ""
        val geocoder = Geocoder(context, Locale("es", "ES"))
        @Suppress("DEPRECATION")
        val direcciones = geocoder.getFromLocation(latitud, longitud, 1)
        direcciones?.firstOrNull()?.getAddressLine(0) ?: ""
    } catch (e: Exception) {
        ""
    }
}
