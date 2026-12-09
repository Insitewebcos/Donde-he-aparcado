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
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.filled.Close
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import es.insiteweb.dondeaparque.ui.theme.DegradadoPrincipal
import es.insiteweb.dondeaparque.ui.theme.DondeAparqueTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Tiempo máximo esperando un fix GPS antes de usar la última posición conocida. */
private const val TIMEOUT_MS = 15_000L

/** Pantallas de la app: Inicio y las dos del menú hamburguesa (coches y grupo). */
private enum class Pantalla { INICIO, COCHES, GRUPO }

class MainActivity : ComponentActivity() {

    private lateinit var locationManager: LocationManager
    private val handler = Handler(Looper.getMainLooper())

    // Estado de la pantalla (lo lee y lo actualiza la UI de Compose).
    private var spots by mutableStateOf<List<Spot>>(emptyList())
    private var buscando by mutableStateOf(false)
    private var mensaje by mutableStateOf<String?>(null)
    private var dialogoGuardar by mutableStateOf(false)
    private var dialogoBorrarActual by mutableStateOf(false)
    private var ubicacionPendiente by mutableStateOf<Location?>(null)
    private var distanciaActual by mutableStateOf<String?>(null)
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
    // Coches dados de alta en este móvil.
    private var coches by mutableStateOf<List<Car>>(emptyList())
    private var dialogoCoches by mutableStateOf(false)
    private var cocheABorrar by mutableStateOf<Car?>(null)
    // Coche que se está editando (null si no hay edición en curso).
    private var cocheAEditar by mutableStateOf<Car?>(null)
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
        coches = CarStore.load(this)
        grupo = GroupStore.load(this)
        if (grupo != null) actualizarGrupo()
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
        distanciaActual = formatearDistancia(distanciaMetros(aqui, actual))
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
                distanciaActual = formatearDistancia(distanciaMetros(ubicacion, actual))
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

    // ------------------------------------------------------------------
    // Acciones sobre los aparcamientos
    // ------------------------------------------------------------------

    /**
     * Guarda el aparcamiento pendiente con su coche, su nota, su dirección
     * (si se puede) y su foto opcional. Sin foto funciona exactamente como antes.
     */
    private fun confirmarGuardado(nota: String, foto: Bitmap?, coche: Car, onHecho: () -> Unit) {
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
                cocheMarca = coche.marca
            )
            spots = SpotStore.add(this, spot)
            distanciaActual = null
            mensaje = "Aparcamiento guardado. Mañana te llevo hasta él desde aquí."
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
                        nota = spot.nota,
                        direccion = spot.direccion,
                        cocheNombre = spot.cocheNombre,
                        cocheMarca = spot.cocheMarca
                    )
                )
                val serverId = subido.getOrNull()
                if (subido.isFailure || serverId == null) {
                    mensaje = "Aparcamiento guardado en este móvil, pero no se pudo " +
                        "subir al grupo. Revisa la conexión y vuelve a guardarlo " +
                        "o pulsa «Actualizar» en el grupo."
                } else {
                    // La foto se sube después, referenciando el spot del servidor.
                    var fotoOk = true
                    if (foto != null && serverId > 0) {
                        fotoOk = GroupApi.uploadPhoto(
                            membership.code, serverId, PhotoStore.comprimir(foto)
                        ).isSuccess
                    }
                    if (!fotoOk) {
                        mensaje = "Aparcamiento subido al grupo, pero la foto no se " +
                            "pudo subir. Se reintentará al actualizar el grupo."
                    }
                    actualizarGrupo()
                }
            }
            runOnUiThread { onHecho() }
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
        distanciaActual = null
        mensaje = "Aparcamiento borrado."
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
    private fun actualizarGrupo() {
        val membership = grupo ?: return
        cargandoGrupo = true
        Thread {
            val resultado = GroupApi.fetchSpots(membership.code)
            var subidos = 0
            var fotosSubidas = 0
            var lista = resultado.getOrNull()
            if (lista != null) {
                val enServidor = lista.associateBy {
                    Triple(it.latitud, it.longitud, it.fechaHora)
                }
                for (local in spots) {
                    val clave = Triple(local.latitud, local.longitud, local.fechaHora)
                    val delServidor = enServidor[clave]
                    if (delServidor == null) {
                        val subido = GroupApi.uploadSpot(
                            membership.code,
                            GroupSpot(
                                name = membership.name,
                                latitud = local.latitud,
                                longitud = local.longitud,
                                fechaHora = local.fechaHora,
                                nota = local.nota,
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
                        GroupStore.save(this, membership)
                        grupo = membership
                        groupSpots = emptyList()
                        codigoCreado = codigo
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
            runOnUiThread {
                cargandoGrupo = false
                resultado
                    .onSuccess { existe ->
                        if (!existe) {
                            mensaje = "No existe ningún grupo con el código $codigoLimpio. " +
                                "Revísalo o pide a quien creó el grupo que te lo confirme."
                        } else {
                            val membership = GroupMembership(codigoLimpio, nombre)
                            GroupStore.save(this, membership)
                            grupo = membership
                            groupSpots = emptyList()
                            mensaje = "Te has unido al grupo $codigoLimpio."
                            actualizarGrupo()
                        }
                    }
                    .onFailure {
                        mensaje = "No se pudo comprobar el código del grupo. Comprueba " +
                            "la conexión e inténtalo de nuevo."
                    }
            }
        }.start()
    }

    /** Sale del grupo (los aparcamientos locales no se tocan). */
    private fun salirGrupo() {
        val membership = grupo
        if (membership != null) {
            // Al salir se olvidan los aparcamientos ocultados de ese grupo:
            // si se vuelve a entrar, se ven todos de nuevo.
            HiddenGroupSpots.clear(this, membership.code)
        }
        GroupStore.clear(this)
        grupo = null
        groupSpots = emptyList()
        mensaje = "Has salido del grupo. Tus aparcamientos locales siguen guardados."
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
        val scope = rememberCoroutineScope()
        var nota by remember { mutableStateOf("") }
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
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Grupo") },
                                onClick = {
                                    menuAbierto = false
                                    pantalla = Pantalla.GRUPO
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
                            if (actual.nota.isNotBlank()) {
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    "Nota: ${actual.nota}",
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                            if (actual.foto.isNotBlank()) {
                                Spacer(Modifier.height(8.dp))
                                FotoLocal(
                                    spot = actual,
                                    tamano = 96.dp,
                                    onAmpliar = { fotoAmpliada = it }
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    distanciaActual ?: "Distancia sin calcular",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(Modifier.width(8.dp))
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
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = { comoLlegar(actual) },
                                    modifier = Modifier.weight(1f).height(56.dp)
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null)
                                    Spacer(Modifier.width(8.dp))
                                    Text("Cómo llegar")
                                }
                                OutlinedButton(
                                    onClick = { dialogoBorrarActual = true },
                                    modifier = Modifier.height(56.dp)
                                ) {
                                    Icon(Icons.Filled.Delete, contentDescription = null)
                                    Spacer(Modifier.width(4.dp))
                                    Text("Borrar")
                                }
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
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (spot.foto.isNotBlank()) {
                                        FotoLocal(
                                            spot = spot,
                                            tamano = 64.dp,
                                            onAmpliar = { fotoAmpliada = it }
                                        )
                                        Spacer(Modifier.width(12.dp))
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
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
                                        if (spot.nota.isNotBlank()) {
                                            Text(
                                                "Nota: ${spot.nota}",
                                                style = MaterialTheme.typography.bodyMedium
                                            )
                                        }
                                    }
                                    TextButton(onClick = { comoLlegar(spot) }) {
                                        Text("Ir")
                                    }
                                    IconButton(onClick = { borrarDelHistorial(spot.id) }) {
                                        Icon(
                                            Icons.Filled.Close,
                                            contentDescription = "Borrar"
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Sección de coches: dar de alta los coches y borrarlos.
                // Al guardar dónde aparcas tendrás que elegir uno.
                Spacer(Modifier.height(20.dp))
                Text(
                    "Mis coches",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(8.dp))
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        if (coches.isEmpty()) {
                            Text(
                                "Aún no tienes ningún coche dado de alta. " +
                                    "Da de alta al menos uno: al guardar dónde " +
                                    "aparcas tendrás que elegir con qué coche.",
                                style = MaterialTheme.typography.bodyMedium
                            )
                        } else {
                            for (coche in coches) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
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
                        Spacer(Modifier.height(12.dp))
                        Button(
                            onClick = { pantalla = Pantalla.COCHES },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("Gestionar coches") }
                    }
                }

                // Sección de grupo: crear, unirse o ver los aparcamientos del grupo.
                Spacer(Modifier.height(20.dp))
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
                                "Comparte dónde aparcáis con tu grupo: crea un grupo y " +
                                    "pasa el código, o únete con el código que te den. " +
                                    "Sin grupo, la app funciona solo en este móvil.",
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Spacer(Modifier.height(12.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = { pantalla = Pantalla.GRUPO },
                                    enabled = !cargandoGrupo,
                                    modifier = Modifier.weight(1f)
                                ) { Text("Crear grupo") }
                                OutlinedButton(
                                    onClick = { pantalla = Pantalla.GRUPO },
                                    enabled = !cargandoGrupo,
                                    modifier = Modifier.weight(1f)
                                ) { Text("Unirse a un grupo") }
                            }
                        }
                    }
                } else {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                "Grupo ${membershipActual.code}",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                "Tu nombre en el grupo: ${membershipActual.name}",
                                style = MaterialTheme.typography.bodyMedium
                            )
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
                    if (groupSpots.isEmpty() && !cargandoGrupo) {
                        Text(
                            "Aún nadie del grupo ha compartido dónde aparcó.",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                    for (groupSpot in groupSpots) {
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
                                if (groupSpot.photoUrl.isNotBlank()) {
                                    FotoGrupo(
                                        spot = groupSpot,
                                        tamano = 64.dp,
                                        onAmpliar = { fotoAmpliada = it }
                                    )
                                    Spacer(Modifier.width(12.dp))
                                }
                                Column(modifier = Modifier.weight(1f)) {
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
                                }
                                TextButton(onClick = {
                                    comoLlegarCoords(groupSpot.latitud, groupSpot.longitud)
                                }) { Text("Ir") }
                                IconButton(onClick = { spotGrupoAOcultar = groupSpot }) {
                                    Icon(
                                        Icons.Filled.Delete,
                                        contentDescription = "Eliminar de mi vista"
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(16.dp))
                Text(
                    "Tus aparcamientos se guardan solo en este móvil. " +
                        "Se conservan los últimos ${SpotStore.MAX_SPOTS}.",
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
                onDismissRequest = { dialogoGuardar = false; nota = ""; fotoPendiente = null },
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
                            label = { Text("Nota (planta, columna, referencia…)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(12.dp))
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
                                val fotoGuardada = fotoPendiente
                                nota = ""
                                fotoPendiente = null
                                // La dirección se resuelve en segundo plano dentro de confirmarGuardado.
                                scope.launch(Dispatchers.IO) {
                                    confirmarGuardado(notaGuardada, fotoGuardada, coche) {}
                                }
                            }
                        }) { Text("Guardar") }
                    }
                },
                dismissButton = {
                    TextButton(onClick = { dialogoGuardar = false; nota = ""; fotoPendiente = null }) {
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
                        } else {
                            val nombreGuardado = nombreCoche.trim()
                            coches = CarStore.add(
                                this,
                                Car(
                                    id = System.currentTimeMillis(),
                                    nombre = nombreGuardado,
                                    marca = marcaCoche.trim()
                                )
                            )
                            dialogoCoches = false
                            mensaje = "Coche $nombreGuardado dado de alta. " +
                                "Ya puedes guardar la posición."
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
                        } else {
                            val nombreGuardado = nombreEditar.trim()
                            coches = CarStore.update(
                                this,
                                Car(
                                    id = coche.id,
                                    nombre = nombreGuardado,
                                    marca = marcaEditar.trim()
                                )
                            )
                            cocheAEditar = null
                            mensaje = "Coche $nombreGuardado actualizado."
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
        // ya guardadas con ese coche conservan su nombre y su marca).
        cocheABorrar?.let { coche ->
            AlertDialog(
                onDismissRequest = { cocheABorrar = null },
                title = { Text("Borrar coche") },
                text = {
                    Text(
                        "¿Seguro que quieres borrar el coche " +
                            "${textoCoche(coche.nombre, coche.marca)}? " +
                            "Las posiciones ya guardadas con este coche " +
                            "conservarán su nombre."
                    )
                },
                confirmButton = {
                    TextButton(onClick = {
                        cocheABorrar = null
                        coches = CarStore.delete(this, coche.id)
                        mensaje = "Coche borrado."
                    }) { Text("Borrar") }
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
                title = { Text("Borrar aparcamiento") },
                text = { Text("¿Seguro que quieres borrar el aparcamiento actual?") },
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

        // Confirmación antes de salir del grupo.
        if (dialogoSalirGrupo) {
            AlertDialog(
                onDismissRequest = { dialogoSalirGrupo = false },
                title = { Text("Salir del grupo") },
                text = { Text("¿Seguro que quieres salir del grupo? Tus aparcamientos " +
                    "locales seguirán guardados en este móvil.") },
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
            }
        }
    }
}

/** Miniatura de una foto cargada (o nada si aún no está lista). */
@Composable
private fun MiniaturaFoto(bitmap: Bitmap?, tamano: Dp, onAmpliar: (Bitmap) -> Unit) {
    bitmap?.let {
        Image(
            bitmap = it.asImageBitmap(),
            contentDescription = "Foto del aparcamiento",
            modifier = Modifier
                .size(tamano)
                .clip(RoundedCornerShape(8.dp))
                .clickable { onAmpliar(it) },
            contentScale = ContentScale.Crop
        )
    }
}

/** Miniatura de la foto de un aparcamiento propio (se lee del almacenamiento privado). */
@Composable
private fun FotoLocal(spot: Spot, tamano: Dp, onAmpliar: (Bitmap) -> Unit) {
    if (spot.foto.isBlank()) return
    val context = LocalContext.current
    var bitmap by remember(spot.id, spot.foto) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(spot.id, spot.foto) {
        bitmap = withContext(Dispatchers.IO) { PhotoStore.loadBitmap(context, spot.id, 512) }
    }
    MiniaturaFoto(bitmap, tamano, onAmpliar)
}

/** Miniatura de la foto de un aparcamiento del grupo (caché en disco o descarga). */
@Composable
private fun FotoGrupo(spot: GroupSpot, tamano: Dp, onAmpliar: (Bitmap) -> Unit) {
    if (spot.photoUrl.isBlank()) return
    val context = LocalContext.current
    var bitmap by remember(spot.photoUrl) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(spot.photoUrl) {
        bitmap = withContext(Dispatchers.IO) {
            PhotoStore.loadGroupPhoto(context, spot.id, spot.photoUrl)
        }
    }
    MiniaturaFoto(bitmap, tamano, onAmpliar)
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

/** Fecha y hora en formato dd/MM/yyyy HH:mm. */
private fun formatearFecha(millis: Long): String {
    val formato = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale("es", "ES"))
    return formato.format(Date(millis))
}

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
