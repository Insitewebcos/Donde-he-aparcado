package es.insiteweb.dondeaparque

import android.Manifest
import android.app.PendingIntent
import android.bluetooth.BluetoothManager
import android.content.IntentFilter
import android.nfc.NdefMessage
import android.nfc.NdefRecord
import android.nfc.NfcAdapter
import android.nfc.Tag
import android.nfc.tech.Ndef
import android.nfc.tech.NdefFormatable
import android.annotation.SuppressLint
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
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.net.Uri
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ExitToApp
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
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
import androidx.compose.material3.Switch
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.material3.LocalTextStyle
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import es.insiteweb.dondeaparque.ui.theme.DegradadoPrincipal
import es.insiteweb.dondeaparque.ui.theme.Ambar
import es.insiteweb.dondeaparque.ui.theme.Coral
import es.insiteweb.dondeaparque.ui.theme.Petroleo
import es.insiteweb.dondeaparque.ui.theme.PetroleoOscuro
import es.insiteweb.dondeaparque.ui.theme.Turquesa
import es.insiteweb.dondeaparque.ui.theme.Verde
import es.insiteweb.dondeaparque.ui.theme.DondeAparqueTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

/** Tiempo máximo esperando un fix GPS antes de usar la última posición conocida. */
private const val TIMEOUT_MS = 15_000L

/** Cada cuánto se refrescan los aparcamientos del grupo con el servidor. */
private const val REFRESCO_GRUPO_MS = 30_000L

/** Pantallas de la app: navegación inferior (Inicio, Coches, Grupo, Historial) y Ajustes en el menú. */
private enum class Pantalla { INICIO, COCHES, GRUPO, HISTORIAL, AJUSTES }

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
    // Serializa subidas/refrescos del grupo para no duplicar aparcamientos.
    private val lockGrupo = Any()
    @Volatile private var sincronizandoGrupo = false
    @Volatile private var refrescoGrupoPendiente = false
    // Aviso inmediato esperando el permiso de notificaciones.
    private var limitePendientePermiso = 0L
    private var vehiculoVinculadoId by mutableStateOf(0L)

    // Estado de la pantalla (lo lee y lo actualiza la UI de Compose).
    private var spots by mutableStateOf<List<Spot>>(emptyList())
    // Vehículo elegido en Inicio (id de su aparcamiento activo; 0 = el más reciente).
    private var seleccionadoId by mutableStateOf(0L)
    private var buscando by mutableStateOf(false)
    // Campana de la cabecera: SOLO fallos/errores, actualizaciones
    // pendientes y avisos del sistema (recordatorios, guardado
    // automático). Las acciones normales del usuario no se guardan
    // aquí ni suman contador: su confirmación es un mensaje efímero
    // en pantalla (snackbar), asignando «mensaje».
    private var notificaciones by mutableStateOf<List<String>>(emptyList())
    private var notificacionesLeidas by mutableStateOf(0)
    private var dialogoNotificaciones by mutableStateOf(false)
    // Mensaje efímero (id único para poder repetir el mismo texto).
    private var avisoEfimero by mutableStateOf<Pair<Long, String>?>(null)
    private var mensaje: String?
        get() = avisoEfimero?.second
        set(valor) {
            if (!valor.isNullOrBlank()) {
                avisoEfimero = System.nanoTime() to valor
            }
        }

    /**
     * Notificación de verdad para la campana (fallo, actualización o
     * aviso del sistema): se guarda, suma al contador y además se
     * muestra en el momento como mensaje efímero. Sin duplicados:
     * si el mismo texto ya está en la lista no se repite (p. ej. el
     * refresco del grupo fallando cada 30 s).
     */
    private fun notificar(texto: String) {
        mensaje = texto
        if (texto.isBlank() || texto in notificaciones) return
        // Al recortar a 30, las leídas se desplazan igual para que
        // el contador de no leídas no se congele.
        if (notificaciones.size >= 30) {
            notificacionesLeidas = (notificacionesLeidas - 1).coerceAtLeast(0)
        }
        notificaciones = (listOf(texto) + notificaciones).take(30)
    }
    private var dialogoGuardar by mutableStateOf(false)
    private var dialogoBorrarActual by mutableStateOf(false)
    // Editar/eliminar el aviso de zona del aparcamiento seleccionado.
    private var dialogoEditarAviso by mutableStateOf(false)
    // Aparcamientos del grupo colapsados por defecto (botón «Ver…»).
    private var mostrarGrupo by mutableStateOf(false)
    private var ubicacionPendiente by mutableStateOf<Location?>(null)
    private var distanciaMetrosActual by mutableStateOf<Float?>(null)
    private var rumboActual by mutableStateOf<String?>(null)
    // Rumbo en grados hacia el coche (para la flecha brújula en vivo).
    private var rumboGradosActual by mutableStateOf<Float?>(null)
    // True cuando estás a menos de 25 m del coche (aviso de llegada).
    private var haLlegado by mutableStateOf(false)
    private var llegadaVibrada = false
    // Ajustes (tema y unidades), cargados en onCreate.
    private var temaApp by mutableStateOf(TemaApp.SISTEMA)
    private var unidades by mutableStateOf(Unidades.METROS)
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
    // True si el coche a editar/borrar es la copia solo de este móvil
    // (estando en un grupo, los personales no se mezclan con los del grupo).
    private var cochePersonalEnGestion by mutableStateOf(false)
    // Sube al tocar los coches personales para refrescar su lista.
    private var versionPersonales by mutableStateOf(0)
    // Pregunta de compartir los coches personales con el grupo, si toca.
    private var preguntaCompartir by mutableStateOf<PreguntaCompartirCoches?>(null)
    // Pantalla visible (Inicio o una de las del menú) y menú hamburguesa.
    private var pantalla by mutableStateOf(Pantalla.INICIO)
    // Guardado automático (Bluetooth/NFC), cargado en onCreate.
    private var btActivo by mutableStateOf(false)
    private var btNombre by mutableStateOf("")
    private var nfcActivo by mutableStateOf(false)
    private var nfcConfigurada by mutableStateOf(false)
    private var esperandoPegatina by mutableStateOf(false)
    private var dialogoAvisoBluetooth by mutableStateOf(false)
    private var estadoAutoGuardado by mutableStateOf("")
    private var dispositivosBluetooth by mutableStateOf<List<Pair<String, String>>>(emptyList())

    /** Pide el permiso de ubicación cuando hace falta. */
    private val permisoLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { resultado ->
        if (resultado[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            resultado[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        ) {
            guardarAparcamiento()
        } else {
            notificar(
                "Sin permiso de ubicación no puedo guardar dónde aparcas. " +
                    "Actívalo en Ajustes → Permisos si cambias de idea."
            )
        }
    }

    /** Permisos del guardado automático, pedidos solo al activarlo. */
    private val permisoAutoLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { resultado ->
        val ubicacionOk = resultado[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            resultado[Manifest.permission.ACCESS_COARSE_LOCATION] == true ||
            tienePermiso()
        if (!ubicacionOk) {
            btActivo = false
            AutoGuardadoStore.setBtActivo(this, false)
            estadoAutoGuardado = "Sin permiso de ubicación no puede funcionar el guardado automático."
            return@registerForActivityResult
        }
        // Android exige pedir la ubicación en segundo plano aparte,
        // después de conceder la de primer plano.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
            ContextCompat.checkSelfPermission(
                this, Manifest.permission.ACCESS_BACKGROUND_LOCATION
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            permisoFondoLauncher.launch(Manifest.permission.ACCESS_BACKGROUND_LOCATION)
        }
    }

    private val permisoFondoLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { concedido ->
        if (!concedido) {
            btActivo = false
            AutoGuardadoStore.setBtActivo(this, false)
        }
        estadoAutoGuardado = if (concedido) {
            "Guardado automático listo. Elige el Bluetooth de tu coche."
        } else {
            "Falta permitir la ubicación «siempre» para guardar con la app cerrada."
        }
    }

    private val permisoBluetoothLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { concedido ->
        if (concedido) {
            mostrarDispositivosBluetooth()
        } else {
            estadoAutoGuardado =
                "Sin permiso de dispositivos cercanos no puedo ver el Bluetooth de tu coche."
        }
    }

    private fun pedirPermisosAuto() {
        val permisos = mutableListOf(
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            permisos.add(Manifest.permission.BLUETOOTH_CONNECT)
        }
        permisoAutoLauncher.launch(permisos.toTypedArray())
    }

    /** Botón «Elegir Bluetooth del coche»: pide permiso y abre el selector. */
    private fun elegirBluetooth() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            ContextCompat.checkSelfPermission(
                this, Manifest.permission.BLUETOOTH_CONNECT
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            estadoAutoGuardado = "Concede el permiso de dispositivos cercanos para elegir tu coche."
            permisoBluetoothLauncher.launch(Manifest.permission.BLUETOOTH_CONNECT)
            return
        }
        mostrarDispositivosBluetooth()
    }

    @SuppressLint("MissingPermission")
    private fun mostrarDispositivosBluetooth() {
        val manager = getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        val adaptador = manager?.adapter
        if (adaptador == null) {
            estadoAutoGuardado = "Este móvil no tiene Bluetooth."
            return
        }
        if (!adaptador.isEnabled) {
            estadoAutoGuardado = "Activa el Bluetooth del móvil y vuelve a pulsar el botón."
            return
        }
        val emparejados = try {
            adaptador.bondedDevices?.toList().orEmpty()
        } catch (_: Exception) {
            emptyList()
        }
        if (emparejados.isEmpty()) {
            estadoAutoGuardado =
                "No hay dispositivos Bluetooth emparejados. Empareja primero el coche en los ajustes del móvil."
            return
        }
        dispositivosBluetooth = emparejados.map { dispositivo ->
            val nombre = try {
                dispositivo.name ?: dispositivo.address
            } catch (_: Exception) {
                dispositivo.address
            }
            dispositivo.address to nombre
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

    /** Permiso de notificaciones para el recordatorio de zona azul/verde/naranja. */
    private val permisoNotificacionesLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { concedido ->
        if (concedido && limitePendientePermiso > System.currentTimeMillis()) {
            val limite = limitePendientePermiso
            limitePendientePermiso = 0L
            Recordatorio.mostrar(this, limite)
            reprogramarAvisoVigente(spots)
        }
        if (!concedido) {
            limitePendientePermiso = 0L
            notificar(
                "Sin permiso de notificaciones no te podré avisar " +
                    "antes de que acabe la zona azul/verde/naranja. El aparcamiento " +
                    "queda guardado igual."
            )
        }
    }

    /** Pide POST_NOTIFICATIONS en contexto, solo al guardar con recordatorio. */
    private fun pedirPermisoNotificaciones() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                this, Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            permisoNotificacionesLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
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
        // Si Android recreó la Activity con la cámara abierta, se recupera
        // el fichero temporal de la foto en curso.
        savedInstanceState?.getString("foto_camara")?.let { fotoCamaraArchivo = File(it) }
        vehiculoVinculadoId = AutoGuardadoStore.vehiculoVinculadoId(this)
        locationManager = getSystemService(LOCATION_SERVICE) as LocationManager
        temaApp = AjustesStore.tema(this)
        unidades = AjustesStore.unidades(this)
        btActivo = AutoGuardadoStore.btActivo(this)
        btNombre = AutoGuardadoStore.btNombre(this)
        nfcActivo = AutoGuardadoStore.nfcActivo(this)
        nfcConfigurada = AutoGuardadoStore.nfcEtiqueta(this).isNotBlank()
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
            val oscuro = when (temaApp) {
                TemaApp.SISTEMA -> isSystemInDarkTheme()
                TemaApp.CLARO -> false
                TemaApp.OSCURO -> true
            }
            DondeAparqueTheme(darkTheme = oscuro) {
                PantallaPrincipal()
            }
        }
        // Widget/mosaico: guardar con un toque nada más abrir.
        consumirGuardadoDesdeWidget(intent)
        consumirPegatinaNfc(intent)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        fotoCamaraArchivo?.let { outState.putString("foto_camara", it.absolutePath) }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (esperandoPegatina) {
            registrarPegatina(intent)
        } else {
            consumirGuardadoDesdeWidget(intent)
            consumirPegatinaNfc(intent)
        }
    }

    /** Pegatina NFC acercada: guarda si está activa y la prioridad lo permite. */
    private fun consumirPegatinaNfc(intent: Intent?) {
        if (intent?.action != NfcAdapter.ACTION_NDEF_DISCOVERED) return
        if (!AutoGuardadoStore.nfcActivo(this)) return
        // Solo dispara la pegatina registrada: otra pegatina con nuestro
        // formato no debe guardar nada.
        val tag: Tag? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(NfcAdapter.EXTRA_TAG, Tag::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(NfcAdapter.EXTRA_TAG)
        }
        val idTag = tag?.id?.joinToString("") { "%02X".format(it) } ?: ""
        val registrada = AutoGuardadoStore.nfcEtiqueta(this)
        if (registrada.isBlank() || idTag != registrada) {
            notificar("Esa no es la pegatina NFC configurada. No se ha guardado nada.")
            return
        }
        pantalla = Pantalla.INICIO
        AutoGuardadoStore.guardarAutomatico(this, OrigenGuardado.NFC) { guardado ->
            runOnUiThread {
                spots = SpotStore.load(this)
                notificar(
                    if (guardado) {
                        "Posición guardada con la pegatina NFC."
                    } else {
                        "No se ha guardado: ya hay un aparcamiento de mayor prioridad."
                    }
                )
            }
        }
    }

    /** Registra la pegatina acercada en Ajustes y la escribe para que abra la app. */
    private fun registrarPegatina(intent: Intent) {
        val tag: Tag? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(NfcAdapter.EXTRA_TAG, Tag::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(NfcAdapter.EXTRA_TAG)
        }
        esperandoPegatina = false
        if (tag == null) {
            mensaje = "No he podido leer la pegatina. Inténtalo de nuevo."
            return
        }
        val id = tag.id.joinToString("") { "%02X".format(it) }
        var escrita = false
        try {
            val registro = NdefRecord.createMime(
                "application/vnd.es.insiteweb.dondeaparque", "guardar".toByteArray()
            )
            val mensajeNdef = NdefMessage(arrayOf(registro))
            val ndef = Ndef.get(tag)
            if (ndef != null) {
                ndef.connect()
                if (ndef.isWritable && ndef.maxSize >= mensajeNdef.byteArrayLength) {
                    ndef.writeNdefMessage(mensajeNdef)
                    escrita = true
                }
                ndef.close()
            } else {
                val formateable = NdefFormatable.get(tag)
                if (formateable != null) {
                    formateable.connect()
                    formateable.format(mensajeNdef)
                    formateable.close()
                    escrita = true
                }
            }
        } catch (_: Exception) {
            escrita = false
        }
        if (escrita) {
            AutoGuardadoStore.setNfcEtiqueta(this, id)
            nfcConfigurada = true
            estadoAutoGuardado = "Pegatina NFC configurada. Al acercar el móvil se guardará la posición."
            mensaje = "Pegatina NFC configurada."
        } else {
            estadoAutoGuardado =
                "No he podido escribir esa pegatina. Prueba con una pegatina NFC regrabable (NTAG213 o similar)."
        }
    }

    /** Lee la pegatina mientras se configura en Ajustes (foreground dispatch). */
    private fun activarLecturaPegatina() {
        val adaptador = NfcAdapter.getDefaultAdapter(this)
        if (adaptador == null) {
            estadoAutoGuardado = "Este móvil no tiene NFC."
            esperandoPegatina = false
            return
        }
        if (!adaptador.isEnabled) {
            estadoAutoGuardado = "Activa el NFC en los ajustes del móvil y vuelve a pulsar el botón."
            esperandoPegatina = false
            return
        }
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val pendiente = PendingIntent.getActivity(
            this, 2205, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
        )
        val filtros = arrayOf(
            IntentFilter(NfcAdapter.ACTION_TAG_DISCOVERED),
            IntentFilter(NfcAdapter.ACTION_NDEF_DISCOVERED),
            IntentFilter(NfcAdapter.ACTION_TECH_DISCOVERED)
        )
        try {
            adaptador.enableForegroundDispatch(this, pendiente, filtros, null)
        } catch (_: Exception) {
        }
    }

    private fun desactivarLecturaPegatina() {
        try {
            NfcAdapter.getDefaultAdapter(this)?.disableForegroundDispatch(this)
        } catch (_: Exception) {
        }
    }

    /**
     * El extra del widget/mosaico se consume al usarlo: si no, una rotación
     * o recreación de la Activity volvería a disparar el guardado.
     */
    private fun consumirGuardadoDesdeWidget(intent: Intent?) {
        if (intent?.getBooleanExtra(EXTRA_GUARDAR, false) != true) return
        intent.removeExtra(EXTRA_GUARDAR)
        pantalla = Pantalla.INICIO
        guardarAparcamiento()
    }

    override fun onResume() {
        super.onResume()
        if (esperandoPegatina) activarLecturaPegatina()
        iniciarUbicacionEnVivo()
        if (grupo != null) {
            actualizarGrupo(mostrarCarga = groupSpots.isEmpty())
            sincronizarCochesGrupo()
        }
        handlerGrupo.removeCallbacks(refrescoGrupo)
        handlerGrupo.postDelayed(refrescoGrupo, REFRESCO_GRUPO_MS)
    }

    override fun onPause() {
        desactivarLecturaPegatina()
        handlerGrupo.removeCallbacks(refrescoGrupo)
        detenerUbicacionEnVivo()
        super.onPause()
    }

    // Ubicación en vivo SOLO con la app abierta (sin segundo plano): refresca
    // distancia, rumbo de la brújula y el aviso de llegada al acercarte.
    private val listenerEnVivo = object : LocationListener {
        override fun onLocationChanged(location: Location) {
            val actual = spotSeleccionado() ?: return
            distanciaMetrosActual = distanciaMetros(location, actual)
            rumboActual = rumboCardinal(location, actual)
            rumboGradosActual = rumboGrados(location, actual)
            comprobarLlegada(distanciaMetrosActual)
        }
    }

    /** Último aparcamiento activo de cada vehículo (sin borrar), más reciente primero. */
    private fun aparcamientosActivos(): List<Spot> {
        val vistos = mutableSetOf<String>()
        return spots.filter { spot ->
            val clave = spot.cocheNombre.trim().lowercase()
                .ifBlank { "sin-vehiculo-${spot.id}" }
            vistos.add(clave)
        }
    }

    /** Aparcamiento activo elegido en Inicio (o el más reciente si no hay elección válida). */
    private fun spotSeleccionado(): Spot? {
        val activos = aparcamientosActivos()
        return activos.firstOrNull { it.id == seleccionadoId }
            ?: activos.firstOrNull()
    }

    @SuppressLint("MissingPermission") // permiso comprobado con tienePermiso()/SecurityException capturada
    private fun iniciarUbicacionEnVivo() {
        if (!tienePermiso()) return
        val proveedores = proveedoresUbicacion()
        if (proveedores.isEmpty()) return
        try {
            for (proveedor in proveedores) {
                locationManager.requestLocationUpdates(
                    proveedor, 3_000L, 2f, listenerEnVivo, Looper.getMainLooper()
                )
            }
        } catch (_: Exception) {
        }
    }

    private fun detenerUbicacionEnVivo() {
        try {
            locationManager.removeUpdates(listenerEnVivo)
        } catch (_: Exception) {
        }
    }

    /** Aviso de llegada: a menos de 25 m, estado verde y una vibración. */
    private fun comprobarLlegada(metros: Float?) {
        if (metros == null) return
        haLlegado = metros < 25f
        if (haLlegado && !llegadaVibrada) {
            llegadaVibrada = true
            vibrar()
        }
        if (metros > 50f) llegadaVibrada = false
    }

    private fun vibrar() {
        try {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                (getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager)
                    .defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(
                    VibrationEffect.createWaveform(longArrayOf(0, 300, 150, 300), -1)
                )
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(longArrayOf(0, 300, 150, 300), -1)
            }
        } catch (_: Exception) {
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
                notificar(
                    "No he podido obtener tu posición. Comprueba que el GPS " +
                        "está activado e inténtalo de nuevo al aire libre."
                )
            } else {
                ubicacionPendiente = ubicacion
                dialogoGuardar = true
            }
        }
    }

    /**
     * GPS y red a la vez (el primero que responda gana): en un parking
     * cubierto el GPS suele fallar y la red sí da un fix. Si en [TIMEOUT_MS]
     * no hay ninguno, usa la última posición conocida; si tampoco la hay,
     * devuelve null.
     */
    @SuppressLint("MissingPermission") // SecurityException capturada en el cuerpo
    private fun obtenerUbicacionUnaVez(onResult: (Location?) -> Unit) {
        buscando = true
        var terminado = false
        var listener: LocationListener? = null

        fun terminar(ubicacion: Location?) {
            if (terminado) return
            terminado = true
            buscando = false
            handler.removeCallbacksAndMessages(null)
            listener?.let {
                try {
                    locationManager.removeUpdates(it)
                } catch (_: Exception) {
                }
            }
            onResult(ubicacion)
        }

        listener = object : LocationListener {
            override fun onLocationChanged(location: Location) {
                terminar(location)
            }
        }

        // Timeout: si no llega fix, última posición conocida o error.
        handler.postDelayed({
            terminar(ultimaPosicionConocida())
        }, TIMEOUT_MS)

        try {
            val proveedores = proveedoresUbicacion()
            if (proveedores.isEmpty()) {
                // Sin proveedores activos: probar directamente con lo conocido.
                terminar(ultimaPosicionConocida())
                return
            }
            val escuchando = listener ?: return
            for (proveedor in proveedores) {
                locationManager.requestLocationUpdates(
                    proveedor, 0L, 0f, escuchando, Looper.getMainLooper()
                )
            }
        } catch (e: SecurityException) {
            terminar(null)
        } catch (e: Exception) {
            terminar(ultimaPosicionConocida())
        }
    }

    /** Proveedores activos: GPS y red, para acertar también bajo techo. */
    private fun proveedoresUbicacion(): List<String> {
        val lista = mutableListOf<String>()
        try {
            if (locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
                lista.add(LocationManager.GPS_PROVIDER)
            }
            if (locationManager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) {
                lista.add(LocationManager.NETWORK_PROVIDER)
            }
        } catch (_: Exception) {
        }
        return lista
    }

    /** Última posición conocida por el sistema (GPS primero, luego red). */
    @SuppressLint("MissingPermission") // permiso comprobado con tienePermiso()/SecurityException capturada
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
        val actual = spotSeleccionado() ?: return
        val aqui = ultimaPosicionConocida() ?: return
        distanciaMetrosActual = distanciaMetros(aqui, actual)
        rumboActual = rumboCardinal(aqui, actual)
        rumboGradosActual = rumboGrados(aqui, actual)
        comprobarLlegada(distanciaMetrosActual)
    }

    /** Distancia con un fix GPS nuevo (botón «Actualizar distancia»). */
    private fun actualizarDistanciaFresca() {
        if (!tienePermiso()) return
        mensaje = null
        obtenerUbicacionUnaVez { ubicacion ->
            val actual = spotSeleccionado()
            if (ubicacion == null || actual == null) {
                mensaje = "No he podido obtener tu posición para calcular la distancia."
            } else {
                distanciaMetrosActual = distanciaMetros(ubicacion, actual)
                rumboActual = rumboCardinal(ubicacion, actual)
                rumboGradosActual = rumboGrados(ubicacion, actual)
                comprobarLlegada(distanciaMetrosActual)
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

    /** Rumbo en grados (0 = norte) desde tu posición hasta el coche. */
    private fun rumboGrados(desde: Location, hasta: Spot): Float {
        val destino = Location("").apply {
            latitude = hasta.latitud
            longitude = hasta.longitud
        }
        return (desde.bearingTo(destino) + 360f) % 360f
    }

    /** Nota que ve el grupo: incluye planta y plaza sin cambiar el backend. */
    private fun notaParaGrupo(spot: Spot): String {
        val partes = mutableListOf<String>()
        if (spot.nota.isNotBlank()) partes.add(spot.nota)
        if (spot.planta.isNotBlank()) partes.add("Planta ${spot.planta}")
        if (spot.plaza.isNotBlank()) partes.add("Plaza ${spot.plaza}")
        return partes.joinToString(" · ")
    }

    /** Abre el punto en el mapa (sin ruta: solo ver dónde está). */
    private fun verEnMapa(spot: Spot) =
        verEnMapaCoords(spot.latitud, spot.longitud, tituloSpot(spot))

    /** Igual que [verEnMapa], para unas coordenadas (aparcamientos del grupo). */
    private fun verEnMapaCoords(latitud: Double, longitud: Double, titulo: String) {
        val uri = Uri.parse(
            "geo:$latitud,$longitud?q=$latitud,$longitud" +
                "(${Uri.encode(titulo)})"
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
                            "$latitud,$longitud"
                    )
                )
            )
        }
    }

    /** Comparte la ubicación del coche con otras apps (WhatsApp, correo…). */
    private fun compartirSpot(spot: Spot) {
        val partes = mutableListOf("Mi coche está aparcado aquí: ${tituloSpot(spot)}")
        if (spot.planta.isNotBlank()) partes.add("Planta ${spot.planta}")
        if (spot.plaza.isNotBlank()) partes.add("Plaza ${spot.plaza}")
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

    /** Comparte un aparcamiento del grupo con otras apps. */
    private fun compartirGroupSpot(spot: GroupSpot) {
        val partes = mutableListOf(
            "Aparcamiento del grupo (${spot.name}): ${tituloGroupSpot(spot)}"
        )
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
    private fun confirmarGuardado(nota: String, planta: String, plaza: String, limite: Long, foto: Bitmap?, coche: Car, onHecho: () -> Unit) {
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
                cocheTipo = coche.tipo.clave,
                planta = planta,
                plaza = plaza.trim(),
                limite = limite
            )
            val nuevaLista = SpotStore.add(this, spot)
            // Aviso de zona: se programa el vigente más próximo (10 min antes).
            reprogramarAvisoVigente(nuevaLista, limite)
            runOnUiThread {
                spots = nuevaLista
                distanciaMetrosActual = null
                rumboActual = null
                rumboGradosActual = null
                haLlegado = false
                llegadaVibrada = false
                mensaje = if (limite > 0L) {
                    "Aparcamiento guardado. Te avisaré 10 minutos antes " +
                        "de las ${formatearHora(limite)}."
                } else {
                    "Aparcamiento guardado. Mañana te llevo hasta él desde aquí."
                }
                onHecho()
            }
            // Si estamos en un grupo, subirlo también al grupo (en local ya está guardado).
            val membership = grupo
            if (membership != null) {
              synchronized(lockGrupo) {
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
                        cocheMarca = spot.cocheMarca,
                        cocheTipo = spot.cocheTipo
                    )
                )
                val serverId = subido.getOrNull() ?: 0L
                if (subido.isFailure || serverId <= 0L) {
                    runOnUiThread {
                        notificar(
                            "Aparcamiento guardado en este móvil, pero no se pudo " +
                                "subir al grupo. Revisa la conexión y vuelve a guardarlo " +
                                "o pulsa «Actualizar» en el grupo."
                        )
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
                            notificar(
                                "Aparcamiento subido al grupo, pero la foto no se " +
                                    "pudo subir. Se reintentará al actualizar el grupo."
                            )
                        }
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

    /**
     * Deja programado el aviso vigente más próximo de [lista] (una sola
     * alarma). Si el aviso recién puesto ya está en su ventana de 10 min,
     * salta al momento; los demás no se muestran por reprogramar.
     */
    private fun reprogramarAvisoVigente(lista: List<Spot>, limiteRecienPuesto: Long = 0L) {
        val ahora = System.currentTimeMillis()
        val ventana = Recordatorio.MINUTOS_ANTES * 60_000L
        var mostradoInmediato = false
        // Del más próximo al más lejano: el primero con margen queda
        // programado; uno en ventana de aviso no cancela el del otro coche.
        for (limite in lista.map { it.limite }.filter { it > ahora }.sorted()) {
            when {
                limite - ahora > ventana -> {
                    Recordatorio.programar(this, limite)
                    return
                }
                limite == limiteRecienPuesto -> {
                    // Recién puesto y ya en ventana: aviso al momento, salvo
                    // que falte el permiso (se muestra al concederlo).
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                        ContextCompat.checkSelfPermission(
                            this, Manifest.permission.POST_NOTIFICATIONS
                        ) != PackageManager.PERMISSION_GRANTED
                    ) {
                        limitePendientePermiso = limite
                    } else {
                        Recordatorio.mostrar(this, limite)
                        mostradoInmediato = true
                    }
                }
                // En ventana sin ser el recién puesto: su aviso ya saltó o
                // está pendiente; se sigue con el siguiente coche.
            }
        }
        // Sin ningún aviso futuro con margen: cancelar la alarma anterior,
        // pero no la notificación que se acaba de mostrar.
        if (!mostradoInmediato) Recordatorio.cancelar(this)
    }

    /** Edita o elimina (nuevoLimite = 0) el aviso de un aparcamiento. */
    private fun actualizarAviso(spot: Spot, nuevoLimite: Long) {
        val nuevaLista = spots.map {
            if (it.id == spot.id) it.copy(limite = nuevoLimite) else it
        }
        SpotStore.save(this, nuevaLista)
        spots = nuevaLista
        reprogramarAvisoVigente(nuevaLista, nuevoLimite)
        mensaje = if (nuevoLimite > 0L) {
            "Aviso guardado. Te avisaré 10 minutos antes " +
                "de las ${formatearHora(nuevoLimite)}."
        } else {
            "Aviso eliminado."
        }
    }

    private fun borrarActual() {
        val actual = spotSeleccionado() ?: return
        PhotoStore.delete(this, actual.id)
        spots = SpotStore.delete(this, actual.id)
        reprogramarAvisoVigente(spots)
        distanciaMetrosActual = null
        rumboActual = null
        rumboGradosActual = null
        haLlegado = false
        llegadaVibrada = false
        mensaje = "Ya tienes el coche. Aparcamiento borrado."
    }

    private fun borrarDelHistorial(id: Long) {
        PhotoStore.delete(this, id)
        spots = SpotStore.delete(this, id)
        reprogramarAvisoVigente(spots)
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
        if (sincronizandoGrupo) {
            // Ya hay un refresco en marcha: se repite una vez al acabar,
            // sin solapar subidas que dupliquen aparcamientos.
            refrescoGrupoPendiente = true
            return
        }
        sincronizandoGrupo = true
        if (mostrarCarga) cargandoGrupo = true
        Thread {
          synchronized(lockGrupo) {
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
                                cocheMarca = local.cocheMarca,
                                cocheTipo = local.cocheTipo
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
                        notificar(
                            "No se pudieron cargar los aparcamientos del " +
                                "grupo. Tus aparcamientos locales siguen intactos."
                        )
                    }
            }
          }
            sincronizandoGrupo = false
            if (refrescoGrupoPendiente) {
                refrescoGrupoPendiente = false
                actualizarGrupo(mostrarCarga = false)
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
    private fun anadirCoche(nombre: String, marca: String, tipo: TipoVehiculo): Boolean {
        val membership = grupo
        if (membership == null) {
            if (nombreCocheOcupado(nombre)) {
                mensaje = "Ya tienes un coche con ese nombre."
                return false
            }
            coches = CarStore.add(
                this,
                Car(id = System.currentTimeMillis(), nombre = nombre, marca = marca, tipo = tipo)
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
            tipo = tipo,
            creadoPor = membership.name,
            pendiente = true
        )
        coches = (coches + temporal).sortedBy { it.nombre.lowercase() }
        GroupCarStore.saveCache(this, membership.code, coches)
        GroupCarStore.enqueue(
            this, membership.code,
            PendingCarOp("create", temporal.id, nombre, marca, tipo.clave)
        )
        mensaje = "Coche $nombre dado de alta en el grupo. " +
            "Ya puedes guardar la posición."
        sincronizarCochesGrupo()
        return true
    }

    /** Edición de coche, local o del grupo según haya grupo o no. */
    private fun editarCoche(coche: Car, nombre: String, marca: String, tipo: TipoVehiculo): Boolean {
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
            coches = CarStore.update(this, coche.copy(nombre = nombre, marca = marca, tipo = tipo))
        } else {
            coches = coches.map {
                if (it.id == coche.id) it.copy(nombre = nombre, marca = marca, tipo = tipo) else it
            }.sortedBy { it.nombre.lowercase() }
            GroupCarStore.saveCache(this, membership.code, coches)
            if (coche.id < 0) {
                // Aún no subió: se corrige el alta en cola, sin operación nueva.
                val cola = GroupCarStore.loadQueue(this, membership.code).map { op ->
                    if (op.tipo == "create" && op.carId == coche.id) {
                        op.copy(nombre = nombre, marca = marca, tipoVehiculo = tipo.clave)
                    } else {
                        op
                    }
                }
                GroupCarStore.saveQueue(this, membership.code, cola)
            } else {
                GroupCarStore.enqueue(
                    this, membership.code,
                    PendingCarOp("update", coche.id, nombre, marca, tipo.clave)
                )
            }
            sincronizarCochesGrupo()
        }
        mensaje = "Coche $nombre actualizado."
        return true
    }

    /**
     * Edición de la copia solo de este móvil (estando en un grupo): no
     * toca el coche del grupo ni se comparte. Sirve, por ejemplo, para
     * renombrar un duplicado antes de decidir cuál se queda.
     */
    private fun editarCochePersonal(coche: Car, nombre: String, marca: String, tipo: TipoVehiculo): Boolean {
        val personales = CarStore.load(this)
        if (personales.any { it.id != coche.id && it.nombre.equals(nombre, ignoreCase = true) }) {
            mensaje = "Ya tienes un coche con ese nombre en este móvil."
            return false
        }
        CarStore.update(this, coche.copy(nombre = nombre, marca = marca, tipo = tipo))
        versionPersonales++
        mensaje = "Coche $nombre actualizado en este móvil."
        return true
    }

    /**
     * Borrado de la copia solo de este móvil: el coche del grupo y los
     * aparcamientos de los demás no se tocan. Es la forma de quitar el
     * duplicado que sobra al unirse a un grupo con los mismos vehículos.
     */
    private fun borrarCochePersonal(coche: Car) {
        CarStore.delete(this, coche.id)
        if (vehiculoVinculadoId == coche.id) {
            vehiculoVinculadoId = 0L
            AutoGuardadoStore.setVehiculoVinculadoId(this, 0L)
        }
        versionPersonales++
        mensaje = "Copia de este móvil eliminada. El vehículo del grupo sigue igual."
    }

    /** Borrado de coche. En el grupo desaparece para todos (cualquiera puede
     * borrar); las posiciones ya guardadas conservan nombre y marca.
     */
    private fun borrarCoche(coche: Car) {
        if (vehiculoVinculadoId == coche.id) {
            vehiculoVinculadoId = 0L
            AutoGuardadoStore.setVehiculoVinculadoId(this, 0L)
        }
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
                            membership.code, op.nombre, op.marca, membership.name,
                            TipoVehiculo.desdeClave(op.tipoVehiculo)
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
                                membership.code, op.carId, op.nombre, op.marca,
                                TipoVehiculo.desdeClave(op.tipoVehiculo)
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
                tipo = personal.tipo,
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
                PendingCarOp("create", temporal.id, temporal.nombre, temporal.marca, temporal.tipo.clave)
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
                        notificar(
                            "No se pudo crear el grupo. Comprueba la conexión " +
                                "e inténtalo de nuevo; la app sigue funcionando en local."
                        )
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
                        notificar(
                            "No se pudo comprobar el código del grupo. Comprueba " +
                                "la conexión e inténtalo de nuevo."
                        )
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
                    Car(id = ahora + i, nombre = coche.nombre, marca = coche.marca, tipo = coche.tipo)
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
        val texto = "Únete a mi grupo de «¿Dónde he aparcado?» con el código ${membership.code}: " +
            "en la app, abre la pestaña «Grupo», «Unirse a un grupo» " +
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
        var plaza by remember { mutableStateOf("") }
        // Minutos de zona azul/verde/naranja al guardar (0 = sin recordatorio).
        var minutosLimite by remember { mutableStateOf(0) }
        // Reloj para el «hace X» de las tarjetas (se refresca cada minuto).
        var ahora by remember { mutableStateOf(System.currentTimeMillis()) }
        LaunchedEffect(Unit) {
            while (true) {
                kotlinx.coroutines.delay(60_000L)
                ahora = System.currentTimeMillis()
            }
        }
        val actual = spotSeleccionado()
        val activos = aparcamientosActivos()
        // Mensajes efímeros de confirmación (no van a la campana).
        val snackbarHostState = remember { SnackbarHostState() }
        LaunchedEffect(avisoEfimero) {
            avisoEfimero?.let { (_, texto) ->
                snackbarHostState.showSnackbar(texto)
            }
        }

        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                TopAppBar(
                    title = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            // Logotipo real de la app (foreground del icono
                            // launcher), no la «P» genérica.
                            Image(
                                painter = painterResource(R.mipmap.ic_launcher_foreground),
                                contentDescription = "Logotipo de ¿Dónde he aparcado?",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(RoundedCornerShape(10.dp))
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                when (pantalla) {
                                    Pantalla.INICIO -> "¿Dónde he aparcado?"
                                    Pantalla.COCHES -> "Mis vehículos"
                                    Pantalla.GRUPO -> "Grupo"
                                    Pantalla.HISTORIAL -> "Historial"
                                    Pantalla.AJUSTES -> "Ajustes"
                                },
                                fontWeight = FontWeight.Bold
                            )
                        }
                    },
                    actions = {
                        // Campana de notificaciones con contador de no leídas.
                        Box {
                            IconButton(onClick = { dialogoNotificaciones = true }) {
                                Icon(
                                    IconoCampana,
                                    contentDescription = "Notificaciones"
                                )
                            }
                            val sinLeer = notificaciones.size - notificacionesLeidas
                            if (sinLeer > 0) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(top = 4.dp, end = 4.dp)
                                        .size(20.dp)
                                        .clip(CircleShape)
                                        .background(Coral),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        if (sinLeer > 9) "9+" else sinLeer.toString(),
                                        color = Color.White,
                                        fontSize = 10.sp,
                                        lineHeight = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        textAlign = TextAlign.Center,
                                        style = LocalTextStyle.current.copy(
                                            platformStyle = PlatformTextStyle(
                                                includeFontPadding = false
                                            )
                                        )
                                    )
                                }
                            }
                        }
                        if (pantalla != Pantalla.AJUSTES) {
                            IconButton(onClick = { pantalla = Pantalla.AJUSTES }) {
                                Icon(Icons.Filled.Settings, contentDescription = "Ajustes")
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        titleContentColor = MaterialTheme.colorScheme.onPrimary,
                        actionIconContentColor = MaterialTheme.colorScheme.onPrimary
                    )
                )
            },
            bottomBar = {
                // Barra inferior: Inicio/Vehículos, botón central naranja
                // «Guardar dónde aparco» rompiendo la línea recta del menú,
                // y Grupo/Historial. Ajustes queda en el menú hamburguesa.
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surface)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(top = 8.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val destinos = listOf(
                            Triple(Pantalla.INICIO, Icons.Filled.Home, "Inicio"),
                            Triple(Pantalla.COCHES, IconoCoche, "Vehículos"),
                            null,
                            Triple(Pantalla.GRUPO, IconoGrupo, "Grupo"),
                            Triple(Pantalla.HISTORIAL, IconoHistorial, "Historial")
                        )
                        for (destinoTriple in destinos) {
                            if (destinoTriple == null) {
                                // Hueco central para el botón flotante.
                                Spacer(Modifier.weight(1f))
                            } else {
                                val (destino, icono, etiqueta) = destinoTriple
                                val seleccionado = pantalla == destino
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(16.dp))
                                        .clickable {
                                            pantalla = destino
                                            if (destino == Pantalla.COCHES && grupo != null) {
                                                sincronizarCochesGrupo()
                                            }
                                            if (destino == Pantalla.GRUPO && grupo != null) {
                                                actualizarGrupo()
                                            }
                                        }
                                        .padding(vertical = 4.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(50))
                                            .background(
                                                if (seleccionado) MaterialTheme.colorScheme.tertiaryContainer
                                                else Color.Transparent
                                            )
                                            .padding(horizontal = 16.dp, vertical = 4.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            icono,
                                            contentDescription = etiqueta,
                                            tint = if (seleccionado) MaterialTheme.colorScheme.onErrorContainer
                                            else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Text(
                                        etiqueta,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (seleccionado) MaterialTheme.colorScheme.onErrorContainer
                                        else MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1, overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                    // Botón central: círculo naranja elevado sobre la barra.
                    Column(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .offset(y = (-22).dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .size(64.dp)
                                .clip(CircleShape)
                                .background(DegradadoPrincipal)
                                .border(
                                    4.dp,
                                    MaterialTheme.colorScheme.surface,
                                    CircleShape
                                )
                                .clickable(enabled = !buscando) {
                                    pantalla = Pantalla.INICIO
                                    guardarAparcamiento()
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                IconoParking,
                                contentDescription = "Guardar dónde aparco",
                                tint = Color.White,
                                modifier = Modifier.size(30.dp)
                            )
                        }
                        Text(
                            "Guardar",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1, overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        ) { padding ->
          // En tablet el contenido se centra con ancho máximo legible.
          Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            when (pantalla) {
                Pantalla.INICIO -> Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 760.dp)
                        .padding(padding)
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.Top
                ) {
                    if (activos.isEmpty()) {
                        // Estado vacío cuidado con CTA (captura de Marcos).
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(28.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surface
                            )
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(28.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(84.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primaryContainer),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        IconoParking,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.size(44.dp)
                                    )
                                }
                                Spacer(Modifier.height(18.dp))
                                Text(
                                    "Aún no has aparcado",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    "Cuando dejes el coche, pulsa el botón naranja " +
                                        "Guardar para recordar el sitio, la planta " +
                                        "y el aviso de zona.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(Modifier.height(20.dp))
                                BotonPrincipal(
                                    texto = "Guardar mi primer aparcamiento",
                                    icono = IconoParking,
                                    onClick = { guardarAparcamiento() },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    } else {
                        // Chips horizontales de vehículos aparcados + Nuevo.
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            for (activo in activos) {
                                val elegido = activo.id == actual?.id
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(50))
                                        .background(
                                            if (elegido) {
                                                MaterialTheme.colorScheme.secondaryContainer
                                            } else {
                                                MaterialTheme.colorScheme.surface
                                            }
                                        )
                                        .border(
                                            width = if (elegido) 2.dp else 1.dp,
                                            color = if (elegido) {
                                                MaterialTheme.colorScheme.secondary
                                            } else {
                                                MaterialTheme.colorScheme.outlineVariant
                                            },
                                            shape = RoundedCornerShape(50)
                                        )
                                        .clickable {
                                            seleccionadoId = activo.id
                                            distanciaMetrosActual = null
                                            rumboActual = null
                                            rumboGradosActual = null
                                            haLlegado = false
                                            llegadaVibrada = false
                                            actualizarDistanciaConocida()
                                        }
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        iconoVehiculo(TipoVehiculo.desdeClave(activo.cocheTipo)),
                                        contentDescription = null,
                                        tint = if (elegido) {
                                            MaterialTheme.colorScheme.secondary
                                        } else Petroleo,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        textoCoche(activo.cocheNombre, activo.cocheMarca)
                                            .ifBlank { "Vehículo" },
                                        fontWeight = FontWeight.Bold,
                                        color = if (elegido) {
                                            MaterialTheme.colorScheme.onSecondaryContainer
                                        } else MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1, overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .border(
                                        1.dp,
                                        MaterialTheme.colorScheme.outlineVariant,
                                        RoundedCornerShape(50)
                                    )
                                    .clickable { dialogoCoches = true }
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.Filled.Add,
                                    contentDescription = null,
                                    tint = Petroleo,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    "Nuevo",
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1, overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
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


                    if (actual != null) {
                        // Tarjeta blanca cálida del aparcamiento actual.
                        Spacer(Modifier.height(16.dp))
                        ElevatedCard(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(24.dp),
                            colors = CardDefaults.elevatedCardColors(
                                containerColor = MaterialTheme.colorScheme.surface
                            )
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                // Cabecera del detalle: icono del tipo y nombre/marca.
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        iconoVehiculo(
                                            TipoVehiculo.desdeClave(actual.cocheTipo)
                                        ),
                                        contentDescription = null,
                                        tint = Petroleo,
                                        modifier = Modifier.size(36.dp)
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    Text(
                                        textoCoche(actual.cocheNombre, actual.cocheMarca)
                                            .ifBlank { "Vehículo" },
                                        style = MaterialTheme.typography.headlineSmall,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.weight(1f)
                                    )
                                    IconButton(onClick = { actualizarDistanciaFresca() }) {
                                        Icon(
                                            Icons.Filled.Refresh,
                                            contentDescription = "Actualizar distancia"
                                        )
                                    }
                                    IconButton(onClick = { dialogoBorrarActual = true }) {
                                        Icon(
                                            Icons.Filled.Delete,
                                            contentDescription = "Eliminar aparcamiento",
                                            tint = MaterialTheme.colorScheme.onErrorContainer
                                        )
                                    }
                                }
                                Spacer(Modifier.height(10.dp))
                                // Héroe brújula compacto (captura de Marcos).
                                HeroeDistancia(
                                    metros = distanciaMetrosActual,
                                    rumbo = rumboActual,
                                    rumboGrados = rumboGradosActual,
                                    haLlegado = haLlegado,
                                    unidades = unidades,
                                    ahora = ahora,
                                    nombreVehiculo = textoCoche(
                                        actual.cocheNombre, actual.cocheMarca
                                    ).ifBlank { "tu vehículo" },
                                    onActualizar = { actualizarDistanciaFresca() }
                                )
                                if (actual.limite > 0L) {
                                    Spacer(Modifier.height(12.dp))
                                    // Barra de zona con tiempo restante y Editar.
                                    val quedanMin = ((actual.limite - ahora) / 60_000L)
                                    val totalMin = ((actual.limite - actual.fechaHora) / 60_000L)
                                        .coerceAtLeast(1L)
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(18.dp))
                                            .background(
                                                MaterialTheme.colorScheme.tertiaryContainer
                                            )
                                            .padding(horizontal = 14.dp, vertical = 10.dp)
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(
                                                IconoReloj,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(Modifier.width(6.dp))
                                            Text(
                                                if (quedanMin > 0) {
                                                    "Zona azul/verde/naranja · quedan " +
                                                        if (quedanMin >= 60) {
                                                            "${quedanMin / 60} h ${quedanMin % 60} min"
                                                        } else "$quedanMin min"
                                                } else "Zona azul/verde/naranja · aviso vencido",
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                                                modifier = Modifier.weight(1f),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            TextButton(contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp), 
                                                onClick = { dialogoEditarAviso = true }
                                            ) {
                                                Text(
                                                    "Editar",
                                                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                        }
                                        LinearProgressIndicator(
                                            progress = {
                                                (quedanMin.toFloat() / totalMin.toFloat())
                                                    .coerceIn(0f, 1f)
                                            },
                                            modifier = Modifier.fillMaxWidth().height(6.dp)
                                                .clip(RoundedCornerShape(50)),
                                            color = Ambar,
                                            trackColor = MaterialTheme.colorScheme.surface
                                        )
                                    }
                                }
                                Spacer(Modifier.height(14.dp))
                                // Foto solo si la hay: sin foto no se ocupa pantalla.
                                if (actual.foto.isNotBlank()) {
                                    Box {
                                        FotoLocal(
                                            spot = actual,
                                            onAmpliar = { fotoAmpliada = it }
                                        )
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.TopStart)
                                                .padding(10.dp)
                                        ) {
                                            InsigniaPlantaPlaza(actual.planta, actual.plaza)
                                        }
                                    }
                                    Spacer(Modifier.height(12.dp))
                                } else if (actual.planta.isNotBlank() || actual.plaza.isNotBlank()) {
                                    InsigniaPlantaPlaza(actual.planta, actual.plaza)
                                    Spacer(Modifier.height(10.dp))
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        Icons.Filled.Place,
                                        contentDescription = null,
                                        tint = Coral,
                                        modifier = Modifier.size(24.dp)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        tituloSpot(actual),
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                Spacer(Modifier.height(10.dp))
                                val cocheActual = textoCoche(actual.cocheNombre, actual.cocheMarca)
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    ChipDato(
                                        IconoReloj,
                                        tiempoTranscurrido(actual.fechaHora, ahora)
                                    )
                                    if (actual.limite > 0L) {
                                        ChipDato(
                                            Icons.Filled.Notifications,
                                            if (actual.limite > ahora) {
                                                "Hasta las ${formatearHora(actual.limite)}"
                                            } else {
                                                "Aviso vencido"
                                            },
                                            destacado = true
                                        )
                                    }
                                }
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    formatearFecha(actual.fechaHora),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (actual.nota.isNotBlank()) {
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        "Nota: ${actual.nota}",
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                }
                                // Aviso de zona: añadir, editar o eliminar.
                                Spacer(Modifier.height(12.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp), 
                                        onClick = { dialogoEditarAviso = true },
                                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                                        shape = RoundedCornerShape(50)
                                    ) {
                                        Icon(
                                            Icons.Filled.Notifications,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            if (actual.limite > 0L) "Editar aviso"
                                            else "Añadir aviso",
                                            maxLines = 1, overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    if (actual.limite > 0L) {
                                        OutlinedButton(contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp), 
                                            onClick = { actualizarAviso(actual, 0L) },
                                            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                                            shape = RoundedCornerShape(50)
                                        ) {
                                            Icon(
                                                Icons.Filled.Delete,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onErrorContainer,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(Modifier.width(6.dp))
                                            Text(
                                                "Eliminar aviso",
                                                color = MaterialTheme.colorScheme.onErrorContainer,
                                                maxLines = 1, overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                                Spacer(Modifier.height(16.dp))
                                Button(contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp), 
                                    onClick = { comoLlegar(actual) },
                                    modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp),
                                    shape = RoundedCornerShape(50),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = Petroleo,
                                        contentColor = Color.White
                                    )
                                ) {
                                    Icon(IconoNavegacion, contentDescription = null)
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        "Cómo llegar",
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Spacer(Modifier.height(8.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp), 
                                        onClick = { verEnMapa(actual) },
                                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                                        shape = RoundedCornerShape(50),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                            contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                                        )
                                    ) {
                                        Icon(IconoMapa, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Mapa", fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                    Button(contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp), 
                                        onClick = { compartirSpot(actual) },
                                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                                        shape = RoundedCornerShape(50),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = MaterialTheme.colorScheme.errorContainer,
                                            contentColor = MaterialTheme.colorScheme.onErrorContainer
                                        )
                                    ) {
                                        Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Compartir", fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                                Spacer(Modifier.height(8.dp))
                                Button(contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                    onClick = { borrarActual() },
                                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                                        shape = RoundedCornerShape(50),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                                        )
                                    ) {
                                        Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(
                                            "Ya lo tengo",
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                            }
                        }
                    }

                    if (grupo != null && groupSpots.isNotEmpty()) {
                        Spacer(Modifier.height(24.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TituloSeccion(
                                IconoGrupo,
                                "Aparcamientos del grupo",
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp), 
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
                        Spacer(Modifier.height(10.dp))
                        BotonVerGrupo(mostrarGrupo) { mostrarGrupo = !mostrarGrupo }
                        if (mostrarGrupo) {
                            Spacer(Modifier.height(10.dp))
                            ListaAparcamientosGrupo()
                        }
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
                Pantalla.HISTORIAL -> ContenidoHistorial(padding, ahora)
                Pantalla.AJUSTES -> ContenidoAjustes(padding)
            }
          }
        }

        // Sección de notificaciones (campana de la cabecera).
        if (dialogoNotificaciones) {
            AlertDialog(
                onDismissRequest = {
                    dialogoNotificaciones = false
                    notificacionesLeidas = notificaciones.size
                },
                icon = { Icon(IconoCampana, contentDescription = null) },
                title = { Text("Notificaciones", style = MaterialTheme.typography.titleMedium) },
                text = {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                    ) {
                        if (notificaciones.isEmpty()) {
                            Text(
                                "No tienes notificaciones. Aquí solo " +
                                    "verás fallos, actualizaciones pendientes " +
                                    "y avisos del sistema."
                            )
                        } else {
                            for ((indice, notificacion) in notificaciones.withIndex()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(bottom = 8.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(
                                            if (indice < notificaciones.size - notificacionesLeidas) {
                                                MaterialTheme.colorScheme.primaryContainer
                                            } else {
                                                MaterialTheme.colorScheme.surfaceVariant
                                            }
                                        )
                                        .padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        Icons.Filled.CheckCircle,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Text(
                                        notificacion,
                                        style = MaterialTheme.typography.bodyMedium,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                },
                confirmButton = {
                    if (notificaciones.isNotEmpty()) {
                        TextButton(contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp), onClick = {
                            notificaciones = emptyList()
                            notificacionesLeidas = 0
                        }) { Text("Vaciar") }
                    }
                },
                dismissButton = {
                    TextButton(contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp), onClick = {
                        dialogoNotificaciones = false
                        notificacionesLeidas = notificaciones.size
                    }) { Text("Cerrar") }
                }
            )
        }

        // Hoja «Guardar aparcamiento»: revelación progresiva 2×2 (capturas
        // de Marcos) con su selector de planta y zona exactas dentro.
        if (dialogoGuardar) {
            var cocheElegidoId by remember {
                mutableStateOf(if (coches.size == 1) coches[0].id else 0L)
            }
            var panel by remember { mutableStateOf("") }
            var direccionGuardar by remember { mutableStateOf("") }
            LaunchedEffect(ubicacionPendiente) {
                val ubi = ubicacionPendiente
                if (ubi != null) {
                    direccionGuardar = withContext(Dispatchers.IO) {
                        direccionDe(this@MainActivity, ubi.latitude, ubi.longitude)
                    }
                }
            }
            val cerrarHoja = {
                dialogoGuardar = false
                nota = ""
                planta = ""
                plaza = ""
                minutosLimite = 0
                fotoPendiente = null
            }
            ModalBottomSheet(
                onDismissRequest = cerrarHoja,
                sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
                containerColor = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .navigationBarsPadding()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false)
                            .verticalScroll(rememberScrollState())
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Coral),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(IconoParking, contentDescription = null, tint = Color.White)
                            }
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text(
                                    "Guardar aparcamiento",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold
                                )
                                val ubi = ubicacionPendiente
                                if (ubi != null) {
                                    Text(
                                        "GPS ±${ubi.accuracy.toInt()} m" +
                                            if (direccionGuardar.isNotBlank()) {
                                                " · $direccionGuardar"
                                            } else "",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.secondary,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(16.dp))
                        Text(
                            "VEHÍCULO",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(8.dp))
                        if (coches.isEmpty()) {
                            Text(
                                "Aún no tienes ningún vehículo dado de alta. " +
                                    "Da de alta uno para poder guardar la posición."
                            )
                        } else {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                for (coche in coches) {
                                    val elegido = cocheElegidoId == coche.id
                                    Row(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(50))
                                            .background(
                                                if (elegido) {
                                                    MaterialTheme.colorScheme.secondaryContainer
                                                } else {
                                                    MaterialTheme.colorScheme.surfaceVariant
                                                }
                                            )
                                            .border(
                                                width = if (elegido) 2.dp else 0.dp,
                                                color = if (elegido) {
                                                    MaterialTheme.colorScheme.secondary
                                                } else Color.Transparent,
                                                shape = RoundedCornerShape(50)
                                            )
                                            .clickable { cocheElegidoId = coche.id }
                                            .padding(horizontal = 14.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            iconoVehiculo(coche.tipo),
                                            contentDescription = coche.tipo.etiqueta,
                                            tint = if (elegido) {
                                                MaterialTheme.colorScheme.secondary
                                            } else Petroleo,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            textoCoche(coche.nombre, coche.marca),
                                            fontWeight = if (elegido) {
                                                FontWeight.Bold
                                            } else FontWeight.Normal,
                                            color = if (elegido) {
                                                MaterialTheme.colorScheme.onSecondaryContainer
                                            } else MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1, overflow = TextOverflow.Ellipsis
                                        )
                                        if (elegido) {
                                            Spacer(Modifier.width(6.dp))
                                            Icon(
                                                Icons.Filled.Check,
                                                contentDescription = "Vehículo elegido",
                                                tint = MaterialTheme.colorScheme.secondary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(16.dp))
                        Text(
                            "DETALLES OPCIONALES (TOCA PARA ABRIR)",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(8.dp))
                        val fichas = listOf(
                            Triple(
                                "planta", "Planta / Plaza",
                                listOfNotNull(
                                    planta.takeIf { it.isNotBlank() }?.let { "Planta $it" },
                                    plaza.takeIf { it.isNotBlank() }?.let { "Plaza $it" }
                                ).joinToString(" · ").ifBlank { "Añadir" }
                            ),
                            Triple(
                                "zona", "Zona azul/verde/naranja",
                                if (minutosLimite > 0) {
                                    if (minutosLimite >= 60) {
                                        "${minutosLimite / 60} h ${minutosLimite % 60} min"
                                    } else "$minutosLimite min"
                                } else "Sin aviso"
                            ),
                            Triple(
                                "foto", "Foto",
                                if (fotoPendiente != null) "Adjunta" else "Opcional"
                            ),
                            Triple(
                                "nota", "Nota",
                                nota.ifBlank { "Opcional" }
                            )
                        )
                        for (fila in fichas.chunked(2)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                for ((clave, titulo, resumen) in fila) {
                                    val abierta = panel == clave
                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(18.dp))
                                            .background(MaterialTheme.colorScheme.surface)
                                            .border(
                                                width = if (abierta) 2.dp else 1.dp,
                                                color = if (abierta) Petroleo
                                                else MaterialTheme.colorScheme.outlineVariant,
                                                shape = RoundedCornerShape(18.dp)
                                            )
                                            .clickable {
                                                panel = if (abierta) "" else clave
                                            }
                                            .padding(12.dp)
                                    ) {
                                        Text(
                                            titulo,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            resumen,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                        }
                        if (panel.isNotBlank()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant)
                                    .padding(14.dp)
                            ) {
                                when (panel) {
                                    "planta" -> {
                                        Text(
                                            "Planta del parking",
                                            fontWeight = FontWeight.Bold
                                        )
                                        Spacer(Modifier.height(8.dp))
                                        SelectorPlanta(planta) { planta = it }
                                        Spacer(Modifier.height(12.dp))
                                        OutlinedTextField(
                                            value = plaza,
                                            onValueChange = { plaza = it.take(12) },
                                            label = { Text("Número de plaza (opcional)", style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                            singleLine = true,
                                            shape = RoundedCornerShape(16.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    }
                                    "zona" -> {
                                        Text(
                                            "Zona azul/verde/naranja: ¿te aviso antes de que acabe?",
                                            fontWeight = FontWeight.Bold
                                        )
                                        Spacer(Modifier.height(8.dp))
                                        SelectorAvisoZona(minutosLimite) {
                                            minutosLimite = it
                                        }
                                    }
                                    "foto" -> {
                                        fotoPendiente?.let { bmp ->
                                            Image(
                                                bitmap = bmp.asImageBitmap(),
                                                contentDescription = "Foto elegida",
                                                modifier = Modifier
                                                    .size(120.dp)
                                                    .clip(RoundedCornerShape(16.dp)),
                                                contentScale = ContentScale.Crop
                                            )
                                            Spacer(Modifier.height(4.dp))
                                            TextButton(contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp), onClick = { fotoPendiente = null }) {
                                                Text("Quitar foto")
                                            }
                                        }
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            OutlinedButton(contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp), 
                                                onClick = { hacerFoto() },
                                                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                                                shape = RoundedCornerShape(50)
                                            ) {
                                                Icon(IconoCamara, contentDescription = null)
                                                Spacer(Modifier.width(6.dp))
                                                Text("Cámara")
                                            }
                                            OutlinedButton(contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp), 
                                                onClick = {
                                                    fotoGaleriaLauncher.launch("image/*")
                                                },
                                                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                                                shape = RoundedCornerShape(50)
                                            ) {
                                                Icon(IconoGaleria, contentDescription = null)
                                                Spacer(Modifier.width(6.dp))
                                                Text("Galería")
                                            }
                                        }
                                    }
                                    "nota" -> {
                                        OutlinedTextField(
                                            value = nota,
                                            onValueChange = { nota = it },
                                            label = {
                                                Text("Nota (columna, referencia…)")
                                            },
                                            placeholder = {
                                                Text("Ej.: Columna azul, salida Norte…")
                                            },
                                            singleLine = true,
                                            shape = RoundedCornerShape(16.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    }
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                        }
                    }
                    // Pie fijo: Cancelar / Guardar aquí.
                    Spacer(Modifier.height(12.dp))
                    if (coches.isEmpty()) {
                        BotonPrincipal(
                            texto = "Dar de alta un vehículo",
                            icono = IconoCoche,
                            onClick = {
                                cerrarHoja()
                                pantalla = Pantalla.COCHES
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(8.dp))
                        OutlinedButton(contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp), 
                            onClick = cerrarHoja,
                            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                            shape = RoundedCornerShape(50)
                        ) { Text("Cancelar") }
                    } else {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp), 
                                onClick = cerrarHoja,
                                modifier = Modifier.weight(1f).heightIn(min = 60.dp),
                                shape = RoundedCornerShape(50)
                            ) { Text("Cancelar", fontWeight = FontWeight.SemiBold) }
                            BotonPrincipal(
                                texto = "Guardar aquí",
                                icono = Icons.Filled.Check,
                                onClick = {
                                    val coche = coches.firstOrNull { it.id == cocheElegidoId }
                                    if (coche == null) {
                                        mensaje = "Elige un vehículo para guardar la posición."
                                    } else {
                                        val notaGuardada = nota
                                        val plantaGuardada = planta
                                        val plazaGuardada = plaza
                                        val limiteGuardado = if (minutosLimite > 0) {
                                            System.currentTimeMillis() +
                                                minutosLimite * 60_000L
                                        } else {
                                            0L
                                        }
                                        if (limiteGuardado > 0L) pedirPermisoNotificaciones()
                                        val fotoGuardada = fotoPendiente
                                        cerrarHoja()
                                        confirmarGuardado(
                                            notaGuardada, plantaGuardada, plazaGuardada,
                                            limiteGuardado, fotoGuardada, coche
                                        ) {}
                                    }
                                },
                                modifier = Modifier.weight(1.4f)
                            )
                        }
                    }
                    Spacer(Modifier.height(20.dp))
                }
            }
        }

        // Dar de alta un coche: nombre obligatorio, marca opcional.
        if (dialogoCoches) {
            var nombreCoche by remember { mutableStateOf("") }
            var marcaCoche by remember { mutableStateOf("") }
            var tipoCoche by remember { mutableStateOf(TipoVehiculo.COCHE) }
            AlertDialog(
                onDismissRequest = { dialogoCoches = false },
                icon = { Icon(IconoCoche, contentDescription = null) },
                title = { Text("Añadir vehículo", style = MaterialTheme.typography.titleMedium) },
                text = {
                    Column {
                        SelectorTipoVehiculo(tipoCoche) { tipoCoche = it }
                        Spacer(Modifier.height(12.dp))
                        OutlinedTextField(
                            value = nombreCoche,
                            onValueChange = { nombreCoche = it },
                            label = { Text("Nombre *", style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(12.dp))
                        OutlinedTextField(
                            value = marcaCoche,
                            onValueChange = { marcaCoche = it },
                            label = { Text("Marca (opcional)", style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                },
                confirmButton = {
                    TextButton(contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp), onClick = {
                        if (nombreCoche.isBlank()) {
                            mensaje = "El nombre del coche es obligatorio."
                        } else if (anadirCoche(nombreCoche.trim(), marcaCoche.trim(), tipoCoche)) {
                            dialogoCoches = false
                        }
                    }) { Text("Guardar") }
                },
                dismissButton = {
                    TextButton(contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp), onClick = { dialogoCoches = false }) {
                        Text("Cancelar")
                    }
                }
            )
        }

        // Editar un coche: nombre y marca con los datos actuales ya puestos.
        cocheAEditar?.let { coche ->
            var nombreEditar by remember(coche.id) { mutableStateOf(coche.nombre) }
            var marcaEditar by remember(coche.id) { mutableStateOf(coche.marca) }
            var tipoEditar by remember(coche.id) { mutableStateOf(coche.tipo) }
            AlertDialog(
                onDismissRequest = { cocheAEditar = null },
                icon = { Icon(Icons.Filled.Edit, contentDescription = null) },
                title = { Text("Editar vehículo", style = MaterialTheme.typography.titleMedium) },
                text = {
                    Column {
                        Text(
                            when {
                                cochePersonalEnGestion ->
                                    "Solo cambia la copia de este móvil; el " +
                                        "vehículo del grupo no se toca."
                                grupo != null ->
                                    "El cambio se comparte con todo el grupo."
                                else -> "Tu aparcamiento e historial se conservan."
                            },
                            style = MaterialTheme.typography.bodySmall
                        )
                        Spacer(Modifier.height(12.dp))
                        SelectorTipoVehiculo(tipoEditar) { tipoEditar = it }
                        Spacer(Modifier.height(12.dp))
                        OutlinedTextField(
                            value = nombreEditar,
                            onValueChange = { nombreEditar = it },
                            label = { Text("Nombre *", style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(12.dp))
                        OutlinedTextField(
                            value = marcaEditar,
                            onValueChange = { marcaEditar = it },
                            label = { Text("Marca (opcional)", style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                },
                confirmButton = {
                    TextButton(contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp), onClick = {
                        if (nombreEditar.isBlank()) {
                            mensaje = "El nombre del coche es obligatorio."
                        } else if (
                            if (cochePersonalEnGestion) {
                                editarCochePersonal(coche, nombreEditar.trim(), marcaEditar.trim(), tipoEditar)
                            } else {
                                editarCoche(coche, nombreEditar.trim(), marcaEditar.trim(), tipoEditar)
                            }
                        ) {
                            cocheAEditar = null
                        }
                    }) { Text("Guardar") }
                },
                dismissButton = {
                    TextButton(contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp), onClick = { cocheAEditar = null }) {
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
                icon = { Icon(Icons.Filled.Delete, contentDescription = null) },
                title = { Text("Eliminar vehículo", style = MaterialTheme.typography.titleMedium) },
                text = {
                    Text(
                        when {
                            cochePersonalEnGestion ->
                                "¿Eliminar la copia de " +
                                    "${textoCoche(coche.nombre, coche.marca)} " +
                                    "de este móvil? El vehículo del grupo y " +
                                    "los aparcamientos de los demás no se " +
                                    "tocan. Tu aparcamiento e historial " +
                                    "conservan su nombre."
                            grupo == null ->
                                "¿Seguro que quieres eliminar el vehículo " +
                                    "${textoCoche(coche.nombre, coche.marca)}? " +
                                    "Tu aparcamiento activo y tu historial " +
                                    "conservarán su nombre."
                            else ->
                                "¿Seguro que quieres eliminar el vehículo " +
                                    "${textoCoche(coche.nombre, coche.marca)}? " +
                                    "Desaparecerá para todo el grupo. Los " +
                                    "aparcamientos ya guardados con él " +
                                    "conservarán su nombre."
                        }
                    )
                },
                confirmButton = {
                    TextButton(contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp), onClick = {
                        cocheABorrar = null
                        if (cochePersonalEnGestion) {
                            borrarCochePersonal(coche)
                        } else {
                            borrarCoche(coche)
                        }
                    }) { Text("Sí, eliminar") }
                },
                dismissButton = {
                    TextButton(contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp), onClick = { cocheABorrar = null }) {
                        Text("Cancelar")
                    }
                }
            )
        }

        // Confirmación antes de borrar el aparcamiento actual.
        if (dialogoBorrarActual) {
            AlertDialog(
                onDismissRequest = { dialogoBorrarActual = false },
                icon = { Icon(Icons.Filled.Delete, contentDescription = null) },
                title = { Text("Eliminar aparcamiento", style = MaterialTheme.typography.titleMedium) },
                text = { Text("Se borrará el aparcamiento actual. El historial anterior se conserva.") },
                confirmButton = {
                    TextButton(contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp), onClick = {
                        dialogoBorrarActual = false
                        borrarActual()
                    }) { Text("Borrar") }
                },
                dismissButton = {
                    TextButton(contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp), onClick = { dialogoBorrarActual = false }) {
                        Text("Cancelar")
                    }
                }
            )
        }

        // Editar el aviso de zona del aparcamiento seleccionado: cambiar
        // el tiempo desde ahora, añadir más o dejarlo sin aviso.
        if (dialogoEditarAviso) {
            spotSeleccionado()?.let { actualAviso ->
                val ahoraDialogo = System.currentTimeMillis()
                var minutosEditar by remember(actualAviso.id, actualAviso.limite) {
                    mutableStateOf(
                        if (actualAviso.limite > ahoraDialogo) {
                            ((actualAviso.limite - ahoraDialogo + 59_999L) / 60_000L)
                                .toInt().coerceAtMost(24 * 60)
                        } else {
                            0
                        }
                    )
                }
                var sincronizar by remember(actualAviso.id) { mutableStateOf(0) }
                AlertDialog(
                    onDismissRequest = { dialogoEditarAviso = false },
                    icon = { Icon(Icons.Filled.Notifications, contentDescription = null) },
                    title = { Text("Aviso de zona", style = MaterialTheme.typography.titleMedium) },
                    text = {
                        Column(
                            modifier = Modifier.verticalScroll(rememberScrollState())
                        ) {
                            Text(
                                if (actualAviso.limite > ahoraDialogo) {
                                    "Ahora vence a las " +
                                        formatearHora(actualAviso.limite) +
                                        ". Cambia el tiempo que queda desde " +
                                        "ahora o añade más."
                                } else {
                                    "Elige cuánto tiempo queda de zona desde ahora."
                                },
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Spacer(Modifier.height(12.dp))
                            SelectorAvisoZona(minutosEditar, sincronizar) {
                                minutosEditar = it
                            }
                            if (actualAviso.limite > ahoraDialogo) {
                                Spacer(Modifier.height(8.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp), 
                                        onClick = {
                                            minutosEditar =
                                                (minutosEditar + 30).coerceAtMost(24 * 60)
                                            sincronizar++
                                        },
                                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                                        shape = RoundedCornerShape(50)
                                    ) { Text("+30 min", maxLines = 1, overflow = TextOverflow.Ellipsis) }
                                    OutlinedButton(contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp), 
                                        onClick = {
                                            minutosEditar =
                                                (minutosEditar + 60).coerceAtMost(24 * 60)
                                            sincronizar++
                                        },
                                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                                        shape = RoundedCornerShape(50)
                                    ) { Text("+1 h", maxLines = 1, overflow = TextOverflow.Ellipsis) }
                                }
                            }
                        }
                    },
                    confirmButton = {
                        TextButton(contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp), onClick = {
                            dialogoEditarAviso = false
                            if (minutosEditar > 0) {
                                pedirPermisoNotificaciones()
                                actualizarAviso(
                                    actualAviso,
                                    System.currentTimeMillis() + minutosEditar * 60_000L
                                )
                            } else {
                                actualizarAviso(actualAviso, 0L)
                            }
                        }) { Text("Guardar aviso") }
                    },
                    dismissButton = {
                        TextButton(contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp), onClick = { dialogoEditarAviso = false }) {
                            Text("Cancelar")
                        }
                    }
                )
            }
        }

        // Código creado: se muestra para compartirlo con el grupo.
        codigoCreado?.let { codigo ->
            AlertDialog(
                onDismissRequest = { codigoCreado = null },
                icon = { Icon(IconoGrupo, contentDescription = null) },
                title = { Text("Grupo creado", style = MaterialTheme.typography.titleMedium) },
                text = {
                    Text(
                        "Tu código de grupo es $codigo.\n\n" +
                            "Pásaselo a quien quieras que se una: en su móvil, " +
                            "«Unirse a un grupo» y escribir este código."
                    )
                },
                confirmButton = {
                    TextButton(contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp), onClick = { codigoCreado = null }) { Text("Entendido") }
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
                icon = { Icon(IconoGrupo, contentDescription = null) },
                title = { Text("Coches del grupo", style = MaterialTheme.typography.titleMedium) },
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
                    TextButton(contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp), onClick = { responderCompartirCoches(pregunta, true) }) {
                        Text("Compartir", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                },
                dismissButton = {
                    TextButton(contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp), onClick = { responderCompartirCoches(pregunta, false) }) {
                        Text("No compartir")
                    }
                }
            )
        }

        // Confirmación antes de salir del grupo.
        if (dialogoSalirGrupo) {
            AlertDialog(
                onDismissRequest = { dialogoSalirGrupo = false },
                icon = { Icon(Icons.Filled.ExitToApp, contentDescription = null) },
                title = { Text("Salir del grupo", style = MaterialTheme.typography.titleMedium) },
                text = { Text("¿Seguro que quieres salir del grupo? Tus aparcamientos " +
                    "locales seguirán guardados en este móvil y te quedarás " +
                    "una copia de los coches del grupo.") },
                confirmButton = {
                    TextButton(contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp), onClick = {
                        dialogoSalirGrupo = false
                        salirGrupo()
                    }) { Text("Salir") }
                },
                dismissButton = {
                    TextButton(contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp), onClick = { dialogoSalirGrupo = false }) {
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
                icon = { Icon(Icons.Filled.Delete, contentDescription = null) },
                title = { Text("Eliminar de tu vista", style = MaterialTheme.typography.titleMedium) },
                text = { Text("¿Eliminar este aparcamiento de tu vista? Solo " +
                    "desaparecerá en este móvil; los demás miembros del grupo " +
                    "seguirán viéndolo.") },
                confirmButton = {
                    TextButton(contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp), onClick = {
                        spotGrupoAOcultar = null
                        ocultarSpotGrupo(spot)
                    }) { Text("Borrar") }
                },
                dismissButton = {
                    TextButton(contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp), onClick = { spotGrupoAOcultar = null }) {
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
                            TextButton(contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp), onClick = { fotoAmpliada = null }) {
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
        val ahoraGrupo = System.currentTimeMillis()
        for (groupSpot in groupSpots) {
            // Mismo diseño que la tarjeta propia: ElevatedCard blanca cálida.
            ElevatedCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 10.dp),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.elevatedCardColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            iconoVehiculo(TipoVehiculo.desdeClave(groupSpot.cocheTipo)),
                            contentDescription = null,
                            tint = Petroleo,
                            modifier = Modifier.size(36.dp)
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                textoCoche(groupSpot.cocheNombre, groupSpot.cocheMarca)
                                    .ifBlank { "Vehículo" },
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                groupSpot.name,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(onClick = { spotGrupoAOcultar = groupSpot }) {
                            Icon(
                                Icons.Filled.Delete,
                                contentDescription = "Eliminar de mi vista",
                                tint = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    if (groupSpot.photoUrl.isNotBlank()) {
                        FotoGrupo(
                            spot = groupSpot,
                            onAmpliar = { fotoAmpliada = it }
                        )
                        Spacer(Modifier.height(12.dp))
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Filled.Place,
                            contentDescription = null,
                            tint = Coral,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            tituloGroupSpot(groupSpot),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ChipDato(
                            IconoReloj,
                            tiempoTranscurrido(groupSpot.fechaHora, ahoraGrupo)
                        )
                        ChipDato(
                            IconoGrupo,
                            groupSpot.name,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        formatearFecha(groupSpot.fechaHora),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (groupSpot.nota.isNotBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Nota: ${groupSpot.nota}",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                    Spacer(Modifier.height(16.dp))
                    Button(contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp), 
                        onClick = {
                            comoLlegarCoords(groupSpot.latitud, groupSpot.longitud)
                        },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp),
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Petroleo,
                            contentColor = Color.White
                        )
                    ) {
                        Icon(IconoNavegacion, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            "Cómo llegar",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp), 
                            onClick = {
                                verEnMapaCoords(
                                    groupSpot.latitud,
                                    groupSpot.longitud,
                                    tituloGroupSpot(groupSpot)
                                )
                            },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                            shape = RoundedCornerShape(50),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                        ) {
                            Icon(IconoMapa, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Mapa", fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Button(contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp), 
                            onClick = { compartirGroupSpot(groupSpot) },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                            shape = RoundedCornerShape(50),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.errorContainer,
                                contentColor = MaterialTheme.colorScheme.onErrorContainer
                            )
                        ) {
                            Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Compartir", fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
    }

    /** Historial: aparcamientos anteriores al actual (pestaña inferior). */
    @Composable
    private fun ContenidoHistorial(padding: PaddingValues, ahora: Long) {
        // Anteriores = todos menos el activo de cada vehículo (con 2+
        // vehículos, el segundo activo no es «anterior»).
        val idsActivos = aparcamientosActivos().map { it.id }.toSet()
        val anteriores = spots.filter { it.id !in idsActivos }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp)
                .padding(padding)
                .padding(horizontal = 16.dp, vertical = 12.dp)
                .verticalScroll(rememberScrollState())
        ) {
            TituloSeccion(IconoHistorial, "Aparcamientos anteriores")
            Spacer(Modifier.height(10.dp))
            if (anteriores.isEmpty()) {
                EstadoVacio(
                    icono = IconoHistorial,
                    titulo = "Sin historial todavía",
                    texto = "Cuando guardes un aparcamiento nuevo, el anterior " +
                        "pasará a esta lista para que puedas consultarlo."
                )
            } else {
                for (spot in anteriores) {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 10.dp),
                        shape = RoundedCornerShape(24.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp)
                        ) {
                            if (spot.foto.isNotBlank()) {
                                Box {
                                    FotoLocal(
                                        spot = spot,
                                        onAmpliar = { fotoAmpliada = it }
                                    )
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopStart)
                                            .padding(10.dp)
                                    ) {
                                        InsigniaPlantaPlaza(spot.planta, spot.plaza)
                                    }
                                }
                                Spacer(Modifier.height(12.dp))
                            }
                            Text(
                                tituloSpot(spot),
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                "${formatearFecha(spot.fechaHora)} · " +
                                    tiempoTranscurrido(spot.fechaHora, ahora),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            val cocheHistorial = textoCoche(spot.cocheNombre, spot.cocheMarca)
                            if (cocheHistorial.isNotBlank() ||
                                spot.planta.isNotBlank() || spot.plaza.isNotBlank()
                            ) {
                                Spacer(Modifier.height(8.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    if (cocheHistorial.isNotBlank()) {
                                        ChipDato(IconoCoche, cocheHistorial)
                                    }
                                    if (spot.foto.isBlank() && spot.planta.isNotBlank()) {
                                        ChipDato(
                                            IconoParking,
                                            "Planta ${spot.planta}",
                                            destacado = true
                                        )
                                    }
                                    if (spot.foto.isBlank() && spot.plaza.isNotBlank()) {
                                        ChipDato(
                                            IconoParking,
                                            "Plaza ${spot.plaza}",
                                            destacado = true
                                        )
                                    }
                                }
                            }
                            if (spot.nota.isNotBlank()) {
                                Spacer(Modifier.height(4.dp))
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
    }

    /**
     * Tarjeta de un vehículo con sus acciones de gestión visibles:
     * «Editar» y «Eliminar» con texto, que caben enteros.
     */
    @Composable
    private fun TarjetaVehiculoGestion(
        coche: Car,
        aviso: String?,
        onEditar: () -> Unit,
        onEliminar: () -> Unit
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 10.dp),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surface
            )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    // Avatar del coche: círculo con el icono de su tipo.
                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            iconoVehiculo(coche.tipo),
                            contentDescription = coche.tipo.etiqueta,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            coche.nombre,
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        val detalle = listOf(
                            coche.tipo.etiqueta,
                            coche.marca
                        ).filter { it.isNotBlank() }.joinToString(" · ")
                        Text(
                            detalle,
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (coche.creadoPor.isNotBlank()) {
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
                }
                if (aviso != null) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        aviso,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )
                }
                Spacer(Modifier.height(12.dp))
                Row(modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        onClick = onEditar,
                        modifier = Modifier.weight(1f).heightIn(min = 44.dp),
                        shape = RoundedCornerShape(50)
                    ) {
                        Icon(
                            Icons.Filled.Edit,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Editar", maxLines = 1)
                    }
                    Spacer(Modifier.width(10.dp))
                    OutlinedButton(
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        onClick = onEliminar,
                        modifier = Modifier.weight(1f).heightIn(min = 44.dp),
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.onErrorContainer
                        )
                    ) {
                        Icon(
                            Icons.Filled.Delete,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Eliminar", maxLines = 1)
                    }
                }
            }
        }
    }

    /** Gestión de coches: lista con edición y borrado, y alta de coches nuevos. */
    @Composable
    private fun ContenidoCoches(padding: PaddingValues) {
        // Copias solo de este móvil: estando en un grupo no se mezclan con
        // los vehículos del grupo, pero se pueden gestionar (y quitar el
        // duplicado que sobre) desde aquí.
        val personales = remember(versionPersonales, grupo?.code) {
            if (grupo == null) emptyList() else CarStore.load(this)
        }
        val nombresGrupo = coches.map { it.nombre.trim().lowercase() }.toSet()
        val nombresPersonales = personales.map { it.nombre.trim().lowercase() }.toSet()
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp)
                .padding(padding)
                .padding(horizontal = 16.dp, vertical = 12.dp)
                .verticalScroll(rememberScrollState())
        ) {
            Spacer(Modifier.height(8.dp))
            TituloSeccion(IconoCoche, "Mis vehículos")
            Spacer(Modifier.height(4.dp))
            Text(
                if (grupo == null) {
                    "Estos vehículos están solo en este móvil. En cada uno " +
                        "puedes pulsar Editar o Eliminar."
                } else {
                    "Estos vehículos son del grupo: los ve todo el grupo y " +
                        "los cambios se comparten. En cada uno puedes " +
                        "pulsar Editar o Eliminar."
                },
                style = MaterialTheme.typography.bodyMedium
            )
            Spacer(Modifier.height(8.dp))
            if (coches.isEmpty()) {
                EstadoVacio(
                    icono = IconoCoche,
                    titulo = "Aún no tienes ningún vehículo",
                    texto = "Da de alta al menos uno: al guardar dónde " +
                        "aparcas tendrás que elegir con qué coche."
                )
            } else {
                for (coche in coches) {
                    val duplicadoEnLista = coches.any {
                        it.id != coche.id &&
                            it.nombre.trim().equals(coche.nombre.trim(), ignoreCase = true)
                    }
                    TarjetaVehiculoGestion(
                        coche = coche,
                        aviso = when {
                            duplicadoEnLista ->
                                "Parece duplicado: hay otro vehículo con " +
                                    "este nombre. Puedes eliminar el que sobre."
                            grupo != null &&
                                coche.nombre.trim().lowercase() in nombresPersonales ->
                                "También tienes una copia solo en este " +
                                    "móvil con este nombre (abajo)."
                            else -> null
                        },
                        onEditar = {
                            cochePersonalEnGestion = false
                            cocheAEditar = coche
                        },
                        onEliminar = {
                            cochePersonalEnGestion = false
                            cocheABorrar = coche
                        }
                    )
                }
            }
            if (grupo != null && personales.isNotEmpty()) {
                Spacer(Modifier.height(16.dp))
                TituloSeccion(IconoCoche, "Solo en este móvil")
                Spacer(Modifier.height(4.dp))
                Text(
                    "Vehículos que diste de alta antes de unirte al grupo. " +
                        "No los ve el grupo. Si alguno ya está en el grupo, " +
                        "elimina esta copia para que no salga doble.",
                    style = MaterialTheme.typography.bodyMedium
                )
                Spacer(Modifier.height(8.dp))
                for (coche in personales) {
                    TarjetaVehiculoGestion(
                        coche = coche.copy(creadoPor = "", pendiente = false),
                        aviso = if (coche.nombre.trim().lowercase() in nombresGrupo) {
                            "Parece duplicado del grupo: ya hay un vehículo " +
                                "con este nombre en el grupo. Puedes " +
                                "eliminar esta copia."
                        } else {
                            null
                        },
                        onEditar = {
                            cochePersonalEnGestion = true
                            cocheAEditar = coche
                        },
                        onEliminar = {
                            cochePersonalEnGestion = true
                            cocheABorrar = coche
                        }
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            Button(contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                onClick = { dialogoCoches = true },
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                shape = RoundedCornerShape(50)
            ) {
                Icon(Icons.Filled.Add, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Añadir vehículo", fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(12.dp))
            Text(
                "Al guardar dónde aparcas tendrás que elegir uno de estos " +
                    "vehículos. Si eliminas uno, tu aparcamiento activo y " +
                    "tu historial conservarán su nombre.",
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
                .widthIn(max = 760.dp)
                .padding(padding)
                .padding(horizontal = 16.dp, vertical = 12.dp)
                .verticalScroll(rememberScrollState())
        ) {
            Spacer(Modifier.height(8.dp))
            TituloSeccion(IconoGrupo, "Grupo")
            Spacer(Modifier.height(8.dp))
            val membershipActual = grupo
            if (membershipActual == null) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(24.dp)
                ) {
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
                            label = { Text("Tu nombre (p. ej. Marcos)", style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(12.dp))
                        Button(contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp), 
                            onClick = {
                                if (nombreCrear.isBlank()) {
                                    mensaje = "Escribe tu nombre para que el grupo " +
                                        "sepa quién aparcó."
                                } else {
                                    crearGrupo(nombreCrear.trim())
                                }
                            },
                            enabled = !cargandoGrupo,
                            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                            shape = RoundedCornerShape(50)
                        ) {
                            Icon(IconoGrupo, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Crear grupo", fontWeight = FontWeight.Bold)
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(24.dp)
                ) {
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
                            label = { Text("Código del grupo (6 caracteres)", style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(12.dp))
                        OutlinedTextField(
                            value = nombreUnirse,
                            onValueChange = { nombreUnirse = it },
                            label = { Text("Tu nombre (p. ej. Marcos)", style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(12.dp))
                        Button(contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp), 
                            onClick = { unirseGrupo(codigoUnirse, nombreUnirse.trim()) },
                            enabled = !cargandoGrupo,
                            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                            shape = RoundedCornerShape(50)
                        ) {
                            Icon(IconoGrupo, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Unirse", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            } else {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(24.dp)
                ) {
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
                            OutlinedButton(contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp), 
                                onClick = { copiarCodigoGrupo() },
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                                shape = RoundedCornerShape(50)
                            ) {
                                Icon(IconoCopiar, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Copiar código", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            OutlinedButton(contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp), 
                                onClick = { compartirCodigoGrupo() },
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                                shape = RoundedCornerShape(50)
                            ) {
                                Icon(
                                    Icons.Filled.Share,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text("Compartir", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                onClick = { actualizarGrupo() },
                                enabled = !cargandoGrupo,
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                                shape = RoundedCornerShape(50)
                            ) {
                                Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Actualizar", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            OutlinedButton(contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp), 
                                onClick = { dialogoSalirGrupo = true },
                                enabled = !cargandoGrupo,
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                                shape = RoundedCornerShape(50)
                            ) {
                                Icon(Icons.Filled.ExitToApp, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Salir del grupo", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
                if (cargandoGrupo) {
                    Spacer(Modifier.height(12.dp))
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
                if (HiddenGroupSpots.load(this@MainActivity, grupo!!.code).isNotEmpty()) {
                    Spacer(Modifier.height(12.dp))
                    OutlinedButton(contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp), 
                        onClick = {
                            HiddenGroupSpots.clear(this@MainActivity, grupo!!.code)
                            actualizarGrupo()
                        },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                        shape = RoundedCornerShape(50)
                    ) {
                        Icon(Icons.Filled.Refresh, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Mostrar aparcamientos eliminados de mi vista", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                Spacer(Modifier.height(12.dp))
                Text(
                    "Pasa el código a quien quieras que se una: en su móvil, " +
                        "pestaña «Grupo» → «Unirse a un grupo» y escribir este código.",
                    style = MaterialTheme.typography.bodyMedium
                )
                // Lista completa también en esta pantalla, solo si hay aparcamientos.
                if (groupSpots.isNotEmpty()) {
                    Spacer(Modifier.height(24.dp))
                    TituloSeccion(IconoGrupo, "Aparcamientos del grupo")
                    Spacer(Modifier.height(10.dp))
                    BotonVerGrupo(mostrarGrupo) { mostrarGrupo = !mostrarGrupo }
                    if (mostrarGrupo) {
                        Spacer(Modifier.height(10.dp))
                        ListaAparcamientosGrupo()
                    }
                }
            }
        }
    }
    /** Ajustes: tema claro/oscuro/sistema y unidades de distancia. */
    @Composable
    private fun ContenidoAjustes(padding: PaddingValues) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp)
                .padding(padding)
                .padding(horizontal = 16.dp, vertical = 12.dp)
                .verticalScroll(rememberScrollState())
        ) {
            Spacer(Modifier.height(8.dp))
            TituloSeccion(Icons.Filled.Settings, "Ajustes")
            Spacer(Modifier.height(16.dp))

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Filled.Settings,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            "Tema",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    for ((valor, etiqueta) in listOf(
                        TemaApp.SISTEMA to "Según el sistema",
                        TemaApp.CLARO to "Claro",
                        TemaApp.OSCURO to "Oscuro"
                    )) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    temaApp = valor
                                    AjustesStore.guardarTema(this@MainActivity, valor)
                                },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = temaApp == valor,
                                onClick = {
                                    temaApp = valor
                                    AjustesStore.guardarTema(this@MainActivity, valor)
                                }
                            )
                            Text(etiqueta, style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            IconoRegla,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            "Unidades de distancia",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    for ((valor, etiqueta) in listOf(
                        Unidades.METROS to "Metros y kilómetros",
                        Unidades.PIES to "Pies y millas"
                    )) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    unidades = valor
                                    AjustesStore.guardarUnidades(this@MainActivity, valor)
                                },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = unidades == valor,
                                onClick = {
                                    unidades = valor
                                    AjustesStore.guardarUnidades(this@MainActivity, valor)
                                }
                            )
                            Text(etiqueta, style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
            // Bluetooth del coche con checklist Listo/Pendiente (captura).
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    val permisoSiempre = Build.VERSION.SDK_INT < Build.VERSION_CODES.Q ||
                        ContextCompat.checkSelfPermission(
                            this@MainActivity,
                            Manifest.permission.ACCESS_BACKGROUND_LOCATION
                        ) == PackageManager.PERMISSION_GRANTED
                    val vinculado = coches.firstOrNull { it.id == vehiculoVinculadoId }
                    val listo = permisoSiempre && btNombre.isNotBlank() && vinculado != null
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "Bluetooth del coche",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f)
                        )
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(
                                    if (listo) {
                                        MaterialTheme.colorScheme.secondaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.tertiaryContainer
                                    }
                                )
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text(
                                if (listo) "Listo" else "Pendiente",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (listo) {
                                    MaterialTheme.colorScheme.onSecondaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onTertiaryContainer
                                }
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Switch(
                            checked = btActivo,
                            onCheckedChange = { valor ->
                                if (valor) {
                                    // Aviso destacado previo (exigido por Play).
                                    dialogoAvisoBluetooth = true
                                } else {
                                    btActivo = false
                                    AutoGuardadoStore.setBtActivo(this@MainActivity, false)
                                }
                            }
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    FilaChecklist(
                        permisoSiempre,
                        "Permiso ubicación «Siempre»",
                        "Necesario para guardar con la app cerrada"
                    )
                    FilaChecklist(
                        btNombre.isNotBlank(),
                        "Dispositivo del coche",
                        if (btNombre.isBlank()) {
                            "Falta elegir el Bluetooth del coche"
                        } else "Al desconectarse de $btNombre"
                    )
                    FilaChecklist(
                        vinculado != null,
                        "Vehículo vinculado",
                        if (vinculado == null) {
                            "Elige qué coche guardar automáticamente"
                        } else textoCoche(vinculado.nombre, vinculado.marca)
                    )
                    Spacer(Modifier.height(10.dp))
                    Button(contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp), 
                        onClick = { elegirBluetooth() },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Petroleo,
                            contentColor = Color.White
                        )
                    ) {
                        Text(
                            "1. Elegir Bluetooth del coche",
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    var desplegarVinculado by remember { mutableStateOf(false) }
                    Box(Modifier.fillMaxWidth()) {
                        OutlinedButton(contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp), 
                            onClick = { desplegarVinculado = true },
                            enabled = coches.isNotEmpty(),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)
                        ) {
                            Text(
                                if (vinculado != null) {
                                    "2. Vehículo vinculado: " +
                                        textoCoche(vinculado.nombre, vinculado.marca)
                                } else if (coches.isEmpty()) {
                                    "2. Vehículo vinculado: da de alta un vehículo"
                                } else {
                                    "2. Elegir vehículo vinculado"
                                },
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Icon(
                                Icons.Filled.KeyboardArrowDown,
                                contentDescription = "Elegir vehículo vinculado"
                            )
                        }
                        DropdownMenu(
                            expanded = desplegarVinculado,
                            onDismissRequest = { desplegarVinculado = false }
                        ) {
                            for (coche in coches) {
                                DropdownMenuItem(
                                    text = {
                                        Text(textoCoche(coche.nombre, coche.marca))
                                    },
                                    onClick = {
                                        desplegarVinculado = false
                                        vehiculoVinculadoId = coche.id
                                        AutoGuardadoStore.setVehiculoVinculadoId(
                                            this@MainActivity, coche.id
                                        )
                                        estadoAutoGuardado =
                                            "Vehículo vinculado: " +
                                                textoCoche(coche.nombre, coche.marca)
                                    }
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "Pegatina NFC",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                if (nfcConfigurada) {
                                    "Pegatina configurada"
                                } else {
                                    "Sin pegatina configurada"
                                },
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                        Switch(
                            checked = nfcActivo,
                            onCheckedChange = { valor ->
                                nfcActivo = valor
                                AutoGuardadoStore.setNfcActivo(this@MainActivity, valor)
                            }
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Solo dispara el guardado si coincide el ID de la " +
                            "pegatina registrada y respeta la prioridad " +
                            "(Manual > NFC > Bluetooth). El vehículo guardado " +
                            "es el vinculado de arriba.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedButton(contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp), 
                        onClick = {
                            if (!tienePermiso()) pedirPermisosAuto()
                            esperandoPegatina = true
                            activarLecturaPegatina()
                            if (esperandoPegatina) {
                                estadoAutoGuardado =
                                    "Acerca la parte trasera del móvil a la pegatina NFC y mantenla unos segundos."
                            }
                        },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                        shape = RoundedCornerShape(50)
                    ) {
                        Text(
                            if (esperandoPegatina) {
                                "Esperando la pegatina…"
                            } else {
                                "Configurar pegatina NFC"
                            },
                            fontWeight = FontWeight.Bold
                        )
                    }
                    if (estadoAutoGuardado.isNotBlank()) {
                        Spacer(Modifier.height(12.dp))
                        Text(
                            estadoAutoGuardado,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
            TarjetaActualizaciones(
                onActualizacionDisponible = {
                    notificar(
                        "Hay una actualización disponible. " +
                            "Puedes bajarla en Ajustes → Actualizaciones."
                    )
                }
            )

            Spacer(Modifier.height(16.dp))
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer
                )
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            IconoParking,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            "¿Dónde he aparcado? 2.4.8",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Guardado manual con un toque, flecha brújula hasta tu " +
                            "coche, planta y plaza del parking, recordatorio de " +
                            "zona azul/verde/naranja, grupo compartido y guardado " +
                            "automático opcional por Bluetooth o pegatina NFC.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
            }
        }
        if (dispositivosBluetooth.isNotEmpty()) {
            AlertDialog(
                onDismissRequest = { dispositivosBluetooth = emptyList() },
                title = { Text("Bluetooth del coche", style = MaterialTheme.typography.titleMedium) },
                text = {
                    Column {
                        Text("Elige el Bluetooth de tu coche:")
                        Spacer(Modifier.height(8.dp))
                        for ((direccion, nombre) in dispositivosBluetooth) {
                            TextButton(contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp), 
                                onClick = {
                                    AutoGuardadoStore.setBtDispositivo(
                                        this@MainActivity, direccion, nombre
                                    )
                                    btNombre = nombre
                                    dispositivosBluetooth = emptyList()
                                    estadoAutoGuardado =
                                        "Bluetooth del coche: $nombre. Activa el interruptor para guardar al desconectarse."
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(nombre, modifier = Modifier.fillMaxWidth())
                            }
                        }
                    }
                },
                confirmButton = {},
                dismissButton = {
                    TextButton(contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp), onClick = { dispositivosBluetooth = emptyList() }) {
                        Text("Cancelar")
                    }
                }
            )
        }
        if (dialogoAvisoBluetooth) {
            AlertDialog(
                onDismissRequest = { dialogoAvisoBluetooth = false },
                title = { Text("Guardado automático por Bluetooth", style = MaterialTheme.typography.titleMedium) },
                text = {
                    Text(
                        "Si activas esta opción, la app accederá a tu " +
                            "ubicación en segundo plano solo cuando se " +
                            "desconecte el Bluetooth de tu coche, para " +
                            "guardar dónde has aparcado aunque la app esté " +
                            "cerrada. La posición se guarda en tu móvil y " +
                            "solo se comparte con tu grupo si estás en uno. " +
                            "No se usa para publicidad ni seguimiento, y " +
                            "puedes desactivarlo cuando quieras en Ajustes."
                    )
                },
                confirmButton = {
                    Button(contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp), onClick = {
                        dialogoAvisoBluetooth = false
                        btActivo = true
                        AutoGuardadoStore.setBtActivo(this@MainActivity, true)
                        pedirPermisosAuto()
                    }) { Text("Activar") }
                },
                dismissButton = {
                    TextButton(contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp), onClick = { dialogoAvisoBluetooth = false }) {
                        Text("Cancelar")
                    }
                }
            )
        }
    }

}


/** Botón principal con degradado ámbar→coral (diseño Figma «Propuesta IA»). */
@Composable
private fun BotonPrincipal(
    texto: String,
    icono: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    Button(contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp), 
        onClick = onClick,
        enabled = enabled,
        colors = ButtonDefaults.buttonColors(
            containerColor = Color.Transparent,
            contentColor = Color.White,
            disabledContainerColor = Color.Transparent,
            disabledContentColor = Color.White.copy(alpha = 0.6f)
        ),
        modifier = modifier
            .heightIn(min = 60.dp)
            .background(
                if (enabled) DegradadoPrincipal
                else Brush.horizontalGradient(listOf(Ambar.copy(alpha = 0.5f), Coral.copy(alpha = 0.5f))),
                RoundedCornerShape(50)
            )
    ) {
        Icon(icono, contentDescription = null)
        Spacer(Modifier.width(8.dp))
        Text(texto, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** Insignia coral «Planta -2 · Plaza 47» sobre la foto de la tarjeta. */
@Composable
private fun InsigniaPlantaPlaza(planta: String, plaza: String) {
    val partes = listOfNotNull(
        planta.takeIf { it.isNotBlank() }?.let { "Planta $it" },
        plaza.takeIf { it.isNotBlank() }?.let { "Plaza $it" }
    )
    if (partes.isEmpty()) return
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(Coral)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(IconoParking, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(6.dp))
        Text(
            partes.joinToString(" · "),
            color = Color.White,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            maxLines = 1, overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Héroe de Inicio (diseño Figma): degradado turquesa→petróleo con halos
 * ámbar, insignia «P», brújula circular con flecha ámbar y «N», distancia
 * protagonista, minutos/rumbo y píldora con la hora de llegada.
 */
@Composable
private fun HeroeDistancia(
    metros: Float?,
    rumbo: String?,
    rumboGrados: Float?,
    haLlegado: Boolean,
    unidades: Unidades,
    ahora: Long,
    nombreVehiculo: String = "tu coche",
    onActualizar: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .background(
                if (haLlegado) Brush.linearGradient(listOf(Color(0xFF14663F), Petroleo))
                else Brush.linearGradient(listOf(Petroleo, Color(0xFF0E7A6B), PetroleoOscuro))
            )
    ) {
        // Halos ámbar decorativos.
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .offset(x = 40.dp, y = (-40).dp)
                .size(150.dp)
                .clip(CircleShape)
                .background(Ambar.copy(alpha = 0.28f))
        )
        Box(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .offset(x = (-50).dp, y = 50.dp)
                .size(130.dp)
                .clip(CircleShape)
                .background(Ambar.copy(alpha = 0.18f))
        )
        Column(modifier = Modifier.padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                // Insignia «P» ámbar.
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Ambar),
                    contentAlignment = Alignment.Center
                ) {
                    Text("P", color = Color(0xFF4A2E00), fontSize = 19.sp, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.width(12.dp))
                Text(
                    if (haLlegado) "¡Llegaste!" else "Tu coche está aquí",
                    color = Color.White,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onActualizar) {
                    Icon(Icons.Filled.Refresh, contentDescription = "Actualizar distancia", tint = Color.White)
                }
            }
            Spacer(Modifier.height(16.dp))
            if (metros == null) {
                Text(
                    "Distancia sin calcular",
                    color = Color.White,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    "Pulsa el botón de actualizar para ver a cuánto está tu coche.",
                    color = Color.White.copy(alpha = 0.92f),
                    style = MaterialTheme.typography.bodyLarge
                )
            } else if (haLlegado) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Filled.CheckCircle,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(52.dp)
                    )
                    Spacer(Modifier.width(14.dp))
                    Column {
                        Text(
                            "¡Llegaste!",
                            color = Color.White,
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            "Estás junto a tu $nombreVehiculo",
                            color = Color.White.copy(alpha = 0.95f),
                            style = MaterialTheme.typography.bodyLarge
                        )
                    }
                }
            } else {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    // Brújula circular: flecha ámbar que gira con el móvil y «N» fija.
                    val azimut = recordarAzimut()
                    Box(
                        modifier = Modifier
                            .size(92.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.16f))
                            .border(2.dp, Color.White.copy(alpha = 0.45f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            "N",
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .padding(top = 5.dp)
                        )
                        Icon(
                            IconoNavegacion,
                            contentDescription = "Flecha hacia tu coche",
                            tint = Ambar,
                            modifier = Modifier
                                .size(48.dp)
                                .rotate(
                                    if (azimut != null && rumboGrados != null) {
                                        rumboGrados - azimut
                                    } else {
                                        rumboGrados ?: 0f
                                    }
                                )
                        )
                    }
                    Spacer(Modifier.width(18.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            formatearDistanciaUnidades(metros, unidades),
                            color = Color.White,
                            fontSize = 38.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            "${minutosAndando(metros)} min andando" +
                                (rumbo?.let { " · rumbo $it" } ?: ""),
                            color = Color.White.copy(alpha = 0.95f),
                            style = MaterialTheme.typography.bodyLarge
                        )
                        Spacer(Modifier.height(8.dp))
                        // Píldora con la hora estimada de llegada.
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(Color.White.copy(alpha = 0.20f))
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(IconoReloj, contentDescription = null, tint = Ambar, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                "Llegas sobre las " +
                                    formatearHora(ahora + minutosAndando(metros) * 60_000L),
                                color = Color.White,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 2
                            )
                        }
                    }
                }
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
    val forma = RoundedCornerShape(18.dp)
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
        Button(contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp), 
            onClick = onIr,
            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
            shape = RoundedCornerShape(50)
        ) {
            Icon(IconoNavegacion, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("Ir")
        }
        OutlinedButton(contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp), 
            onClick = onEliminar,
            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
            shape = RoundedCornerShape(50)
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

/** Hora en formato HH:mm. */
private fun formatearHora(millis: Long): String =
    SimpleDateFormat("HH:mm", Locale("es", "ES")).format(Date(millis))

/** Tiempo transcurrido legible: «hace 5 min», «hace 2 h 15 min», «hace 1 día». */
private fun tiempoTranscurrido(desde: Long, ahora: Long): String {
    val minutos = ((ahora - desde) / 60_000L).coerceAtLeast(0L)
    return when {
        minutos < 1L -> "ahora mismo"
        minutos < 60L -> "hace $minutos min"
        minutos < 24L * 60L -> {
            val h = minutos / 60L
            val m = minutos % 60L
            if (m == 0L) "hace $h h" else "hace $h h $m min"
        }
        else -> {
            val dias = minutos / (24L * 60L)
            if (dias == 1L) "hace 1 día" else "hace $dias días"
        }
    }
}

/** Distancia según las unidades elegidas en Ajustes (m/km o pies/millas). */
private fun formatearDistanciaUnidades(metros: Float, unidades: Unidades): String {
    return if (unidades == Unidades.METROS) {
        formatearDistanciaCorta(metros)
    } else {
        val pies = metros * 3.28084f
        if (pies < 5280f) {
            "${pies.toInt()} ft"
        } else {
            val millas = String.format(Locale("es", "ES"), "%.1f", pies / 5280f)
            "$millas mi"
        }
    }
}

/**
 * Azimut de la brújula del móvil en grados (0 = norte), con el sensor de
 * vector de rotación. Sin permisos nuevos. Null si el móvil no tiene sensor.
 */
@Composable
private fun recordarAzimut(): Float? {
    val context = LocalContext.current
    var azimut by remember { mutableStateOf<Float?>(null) }
    DisposableEffect(context) {
        val sensores = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
        val sensor = sensores.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
        if (sensor == null) {
            onDispose { }
        } else {
            val matriz = FloatArray(9)
            val orientacion = FloatArray(3)
            val listener = object : SensorEventListener {
                override fun onSensorChanged(event: SensorEvent) {
                    SensorManager.getRotationMatrixFromVector(matriz, event.values)
                    SensorManager.getOrientation(matriz, orientacion)
                    val grados = Math.toDegrees(orientacion[0].toDouble()).toFloat()
                    val nuevo = (grados + 360f) % 360f
                    // Suavizado simple para que la flecha no tiemble.
                    val anterior = azimut
                    azimut = if (anterior == null) {
                        nuevo
                    } else {
                        var delta = nuevo - anterior
                        if (delta > 180f) delta -= 360f
                        if (delta < -180f) delta += 360f
                        (anterior + delta * 0.25f + 360f) % 360f
                    }
                }

                override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
            }
            sensores.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_UI)
            onDispose { sensores.unregisterListener(listener) }
        }
    }
    return azimut
}

/** Chip redondeado con icono para datos de una tarjeta (planta, plaza…). */
@Composable
private fun ChipDato(
    icono: ImageVector,
    texto: String,
    destacado: Boolean = false,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(
                if (destacado) {
                    MaterialTheme.colorScheme.tertiaryContainer
                } else {
                    MaterialTheme.colorScheme.secondaryContainer
                }
            )
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            icono,
            contentDescription = null,
            modifier = Modifier.size(17.dp),
            tint = if (destacado) {
                MaterialTheme.colorScheme.onTertiaryContainer
            } else {
                MaterialTheme.colorScheme.onSecondaryContainer
            }
        )
        Spacer(Modifier.width(6.dp))
        Text(
            texto,
            style = MaterialTheme.typography.labelLarge,
            color = if (destacado) {
                MaterialTheme.colorScheme.onTertiaryContainer
            } else {
                MaterialTheme.colorScheme.onSecondaryContainer
            },
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/** Cabecera de sección con icono en círculo y título. */
@Composable
private fun TituloSeccion(icono: ImageVector, texto: String, modifier: Modifier = Modifier) {
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                icono,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
                tint = MaterialTheme.colorScheme.onPrimaryContainer
            )
        }
        Spacer(Modifier.width(10.dp))
        Text(
            texto,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )
    }
}

/** Estado vacío cuidado: icono grande en círculo, título y explicación. */
@Composable
private fun EstadoVacio(icono: ImageVector, titulo: String, texto: String) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer
        )
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surface),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    icono,
                    contentDescription = null,
                    modifier = Modifier.size(38.dp),
                    tint = MaterialTheme.colorScheme.primary
                )
            }
            Spacer(Modifier.height(14.dp))
            Text(
                titulo,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSecondaryContainer
            )
            Spacer(Modifier.height(6.dp))
            Text(
                texto,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSecondaryContainer
            )
        }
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



/** Botón de opción seleccionable reutilizable (planta, aviso de zona…). */
@Composable
private fun BotonOpcion(
    texto: String,
    seleccionado: Boolean,
    modifier: Modifier = Modifier,
    colorSeleccion: Color = Color(0xFFB23A17),
    colorTextoSeleccion: Color = Color.White,
    onClick: () -> Unit
) {
    if (seleccionado) {
        Button(
            onClick = onClick,
            modifier = modifier.heightIn(min = 48.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = colorSeleccion,
                contentColor = colorTextoSeleccion
            ),
            shape = RoundedCornerShape(50),
            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp)
        ) { Text(texto, maxLines = 1, overflow = TextOverflow.Ellipsis) }
    } else {
        OutlinedButton(
            onClick = onClick,
            modifier = modifier.heightIn(min = 48.dp),
            shape = RoundedCornerShape(50),
            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp)
        ) { Text(texto, maxLines = 1, overflow = TextOverflow.Ellipsis) }
    }
}

/**
 * Selector de planta: «Sin planta», «Planta 0», «Planta superior» (+)
 * o «Planta inferior» (−), y un desplegable con el número del 0 al 10.
 * Se guarda como antes ("", "0", "+4", "-2"); los valores antiguos sin
 * signo ("2") se leen como superiores y "-4" como inferiores, así que
 * los aparcamientos ya guardados se siguen mostrando igual.
 */
@Composable
private fun SelectorPlanta(planta: String, onPlanta: (String) -> Unit) {
    val numero = planta.removePrefix("-").removePrefix("+").toIntOrNull()
    val signo = when {
        planta.startsWith("-") -> "-"
        numero != null && numero > 0 -> "+"
        else -> null
    }
    var desplegado by remember { mutableStateOf(false) }
    Column {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            BotonOpcion(
                "Sin planta", planta.isEmpty(), Modifier.weight(1f)
            ) { onPlanta("") }
            BotonOpcion("Planta 0", planta == "0", Modifier.weight(1f)) {
                onPlanta("0")
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            BotonOpcion(
                "Planta superior", signo == "+", Modifier.weight(1f)
            ) { onPlanta("+" + (numero?.takeIf { it > 0 } ?: 1)) }
            BotonOpcion(
                "Planta inferior", signo == "-", Modifier.weight(1f)
            ) { onPlanta("-" + (numero?.takeIf { it > 0 } ?: 1)) }
        }
        Spacer(Modifier.height(8.dp))
        Box(Modifier.fillMaxWidth()) {
            OutlinedButton(contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp), 
                onClick = { desplegado = true },
                enabled = signo != null,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)
            ) {
                Text(
                    if (signo != null && numero != null) {
                        "Número de planta: $signo$numero"
                    } else {
                        "Número de planta"
                    },
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    Icons.Filled.KeyboardArrowDown,
                    contentDescription = "Elegir número de planta"
                )
            }
            DropdownMenu(
                expanded = desplegado,
                onDismissRequest = { desplegado = false }
            ) {
                for (n in 0..10) {
                    DropdownMenuItem(
                        text = { Text((signo ?: "") + n) },
                        onClick = {
                            desplegado = false
                            // El 0 es la planta baja, sin signo.
                            onPlanta(if (n == 0) "0" else (signo ?: "-") + n)
                        }
                    )
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            when {
                planta.isEmpty() -> "Sin planta indicada"
                planta == "0" -> "Planta 0"
                else -> "Planta $planta"
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/**
 * Selector de aviso de zona azul/verde/naranja: «Sin aviso» y, al lado,
 * campos de horas y minutos exactos, además de las opciones rápidas.
 * [sincronizar] fuerza a releer los campos cuando el valor cambia desde
 * fuera (p. ej. los botones «+30 min» al editar el aviso).
 */
@Composable
private fun SelectorAvisoZona(
    minutos: Int,
    sincronizar: Int = 0,
    onMinutos: (Int) -> Unit
) {
    var horasTexto by remember(sincronizar) { mutableStateOf((minutos / 60).toString()) }
    var minutosTexto by remember(sincronizar) { mutableStateOf((minutos % 60).toString()) }
    fun aplicar(totalMinutos: Int) {
        val total = totalMinutos.coerceIn(0, 24 * 60)
        horasTexto = (total / 60).toString()
        minutosTexto = (total % 60).toString()
        onMinutos(total)
    }
    Column {
        // «Sin aviso» a todo el ancho y, debajo, Horas/Minutos alineados:
        // en el diálogo estrecho la fila de tres partía la etiqueta
        // «Minutos» y desalineaba los campos.
        BotonOpcion(
            "Sin aviso", minutos == 0, Modifier.fillMaxWidth(),
            colorSeleccion = Ambar, colorTextoSeleccion = Color(0xFF4A2E00)
        ) { aplicar(0) }
        Spacer(Modifier.height(8.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = horasTexto,
                onValueChange = { valor ->
                    val limpio = valor.filter { it.isDigit() }.take(2)
                    val horas = (limpio.toIntOrNull() ?: 0).coerceAtMost(24)
                    horasTexto = if (limpio.isEmpty()) "" else horas.toString()
                    val mins = (minutosTexto.toIntOrNull() ?: 0).coerceAtMost(59)
                    onMinutos(horas * 60 + if (horas == 24) 0 else mins)
                },
                label = { Text("Horas", style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = minutosTexto,
                onValueChange = { valor ->
                    val limpio = valor.filter { it.isDigit() }.take(2)
                    val mins = (limpio.toIntOrNull() ?: 0).coerceAtMost(59)
                    minutosTexto = if (limpio.isEmpty()) "" else mins.toString()
                    val horas = (horasTexto.toIntOrNull() ?: 0).coerceAtMost(24)
                    onMinutos(horas * 60 + if (horas == 24) 0 else mins)
                },
                label = { Text("Minutos", style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.weight(1f)
            )
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for ((valor, etiqueta) in listOf(
                30 to "30 min", 60 to "1 h", 120 to "2 h", 240 to "4 h"
            )) {
                BotonOpcion(
                    etiqueta, minutos == valor, Modifier.weight(1f),
                    colorSeleccion = Ambar, colorTextoSeleccion = Color(0xFF4A2E00)
                ) { aplicar(valor) }
            }
        }
        if (minutos > 0) {
            Spacer(Modifier.height(8.dp))
            Text(
                if (minutos > Recordatorio.MINUTOS_ANTES) {
                    "Te avisaré con una notificación y vibración " +
                        "${Recordatorio.MINUTOS_ANTES} minutos antes de las " +
                        formatearHora(
                            System.currentTimeMillis() + minutos * 60_000L
                        ) + "."
                } else {
                    "Quedan ${Recordatorio.MINUTOS_ANTES} minutos o menos: " +
                        "el aviso saltará al guardar."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/** Fila del checklist de auto-guardado: hecho (check) o pendiente (!). */
@Composable
private fun FilaChecklist(hecho: Boolean, titulo: String, detalle: String) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(26.dp)
                .clip(CircleShape)
                .background(
                    if (hecho) MaterialTheme.colorScheme.secondaryContainer
                    else MaterialTheme.colorScheme.tertiaryContainer
                ),
            contentAlignment = Alignment.Center
        ) {
            if (hecho) {
                Icon(
                    Icons.Filled.Check,
                    contentDescription = "Hecho",
                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.size(16.dp)
                )
            } else {
                Text(
                    "!",
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onTertiaryContainer
                )
            }
        }
        Spacer(Modifier.width(10.dp))
        Column {
            Text(titulo, fontWeight = FontWeight.SemiBold)
            Text(
                detalle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/** Botón que despliega o esconde los aparcamientos del grupo. */
@Composable
private fun BotonVerGrupo(mostrar: Boolean, onClick: () -> Unit) {
    Button(contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp), 
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
        shape = RoundedCornerShape(50),
        colors = ButtonDefaults.buttonColors(
            containerColor = Petroleo,
            contentColor = Color.White
        )
    ) {
        Icon(IconoGrupo, contentDescription = null)
        Spacer(Modifier.width(8.dp))
        Text(
            if (mostrar) "Esconder aparcamientos del grupo"
            else "Ver aparcamientos del grupo",
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Selector de tipo de vehículo con iconos: Coche, Moto, Furgoneta,
 * Autocaravana, Camper y Camión, en dos filas de tres.
 */
@Composable
private fun SelectorTipoVehiculo(
    elegido: TipoVehiculo,
    onElegir: (TipoVehiculo) -> Unit
) {
    Column {
        Text(
            "Tipo de vehículo",
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.height(8.dp))
        for (fila in TipoVehiculo.entries.chunked(3)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (tipo in fila) {
                    val seleccionado = tipo == elegido
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(
                                if (seleccionado) MaterialTheme.colorScheme.secondaryContainer
                                else MaterialTheme.colorScheme.surfaceVariant
                            )
                            .border(
                                width = if (seleccionado) 2.dp else 0.dp,
                                color = if (seleccionado) Verde else Color.Transparent,
                                shape = RoundedCornerShape(14.dp)
                            )
                            .clickable { onElegir(tipo) }
                            .padding(vertical = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            iconoVehiculo(tipo),
                            contentDescription = tipo.etiqueta,
                            tint = if (seleccionado) Verde else Petroleo,
                            modifier = Modifier.size(28.dp)
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            tipo.etiqueta,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = if (seleccionado) FontWeight.Bold
                            else FontWeight.Normal,
                            color = if (seleccionado) MaterialTheme.colorScheme.onSecondaryContainer
                            else MaterialTheme.colorScheme.onSurface,
                            maxLines = 1, overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}
