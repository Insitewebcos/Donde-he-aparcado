package es.insiteweb.dondeaparque

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.bluetooth.BluetoothDevice
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat

/** Orígenes de guardado con su prioridad: manual > NFC > Bluetooth. */
object OrigenGuardado {
    const val MANUAL = "manual"
    const val NFC = "nfc"
    const val BLUETOOTH = "bluetooth"

    fun prioridad(origen: String): Int = when (origen) {
        MANUAL -> 3
        NFC -> 2
        BLUETOOTH -> 1
        else -> 3
    }
}

/** Configuración del guardado automático (Bluetooth del coche y pegatina NFC). */
object AutoGuardadoStore {
    private const val PREFS = "auto_guardado"

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun btActivo(context: Context) = prefs(context).getBoolean("bt_activo", false)
    fun setBtActivo(context: Context, valor: Boolean) =
        prefs(context).edit().putBoolean("bt_activo", valor).apply()

    fun btDireccion(context: Context) = prefs(context).getString("bt_direccion", "") ?: ""
    fun btNombre(context: Context) = prefs(context).getString("bt_nombre", "") ?: ""
    fun setBtDispositivo(context: Context, direccion: String, nombre: String) =
        prefs(context).edit()
            .putString("bt_direccion", direccion)
            .putString("bt_nombre", nombre)
            .apply()

    fun nfcActivo(context: Context) = prefs(context).getBoolean("nfc_activo", false)
    fun setNfcActivo(context: Context, valor: Boolean) =
        prefs(context).edit().putBoolean("nfc_activo", valor).apply()

    fun nfcEtiqueta(context: Context) = prefs(context).getString("nfc_etiqueta", "") ?: ""
    fun setNfcEtiqueta(context: Context, id: String) =
        prefs(context).edit().putString("nfc_etiqueta", id).apply()

    /**
     * Prioridad: un origen solo guarda si no hay aparcamiento reciente
     * (últimas 24 h) de prioridad igual o mayor. Manual bloquea a NFC y
     * Bluetooth; NFC bloquea a Bluetooth.
     */
    fun puedeGuardar(context: Context, origen: String): Boolean {
        val ultimo = SpotStore.load(context).firstOrNull() ?: return true
        val reciente = System.currentTimeMillis() - ultimo.fechaHora < 24L * 60 * 60 * 1000
        if (!reciente) return true
        return OrigenGuardado.prioridad(origen) > OrigenGuardado.prioridad(ultimo.origen)
    }

    /** Guarda la posición actual con el origen dado si la prioridad lo permite. */
    @SuppressLint("MissingPermission")
    fun guardarAutomatico(context: Context, origen: String, alTerminar: (Boolean) -> Unit = {}) {
        if (!puedeGuardar(context, origen)) {
            alTerminar(false)
            return
        }
        val tieneUbicacion = ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED || ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        if (!tieneUbicacion) {
            alTerminar(false)
            return
        }
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        var terminado = false
        lateinit var listener: LocationListener
        fun terminar(ubicacion: Location?) {
            if (terminado) return
            terminado = true
            try {
                lm.removeUpdates(listener)
            } catch (_: Exception) {
            }
            if (ubicacion == null || !puedeGuardar(context, origen)) {
                alTerminar(false)
                return
            }
            val grupo = GroupStore.load(context)
            val coche = (grupo?.let { GroupCarStore.loadCache(context, it.code) }
                ?: CarStore.load(context)).firstOrNull()
            val spot = Spot(
                id = System.currentTimeMillis(),
                latitud = ubicacion.latitude,
                longitud = ubicacion.longitude,
                fechaHora = System.currentTimeMillis(),
                nota = when (origen) {
                    OrigenGuardado.NFC -> "Guardado con pegatina NFC"
                    OrigenGuardado.BLUETOOTH -> "Guardado al desconectar el Bluetooth"
                    else -> ""
                },
                cocheId = coche?.id ?: 0,
                cocheNombre = coche?.nombre ?: "",
                cocheMarca = coche?.marca ?: "",
                cocheTipo = coche?.tipo?.clave ?: "coche",
                origen = origen
            )
            SpotStore.add(context, spot)
            notificar(context, origen)
            alTerminar(true)
        }
        listener = LocationListener { terminar(it) }
        Handler(Looper.getMainLooper()).postDelayed({
            val conocida = try {
                lm.getLastKnownLocation(LocationManager.GPS_PROVIDER)
                    ?: lm.getLastKnownLocation(LocationManager.NETWORK_PROVIDER)
            } catch (_: Exception) {
                null
            }
            terminar(conocida)
        }, 15_000L)
        try {
            for (proveedor in listOf(
                LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER
            )) {
                if (lm.isProviderEnabled(proveedor)) {
                    lm.requestLocationUpdates(proveedor, 0L, 0f, listener, Looper.getMainLooper())
                }
            }
        } catch (_: Exception) {
            terminar(null)
        }
    }

    private fun notificar(context: Context, origen: String) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            manager.createNotificationChannel(
                NotificationChannel(
                    "auto_guardado", "Guardado automático",
                    NotificationManager.IMPORTANCE_DEFAULT
                )
            )
        }
        val texto = when (origen) {
            OrigenGuardado.NFC -> "Posición guardada con la pegatina NFC."
            else -> "Posición guardada al desconectar el Bluetooth del coche."
        }
        val notificacion = NotificationCompat.Builder(context, "auto_guardado")
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("Dónde he aparcado")
            .setContentText(texto)
            .setAutoCancel(true)
            .build()
        try {
            manager.notify(2204, notificacion)
        } catch (_: Exception) {
        }
    }
}

/** Al desconectarse el Bluetooth del coche configurado, guarda la posición. */
class BluetoothReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != BluetoothDevice.ACTION_ACL_DISCONNECTED) return
        if (!AutoGuardadoStore.btActivo(context)) return
        val dispositivo: BluetoothDevice? =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                intent.getParcelableExtra(
                    BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java
                )
            } else {
                @Suppress("DEPRECATION")
                intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
            }
        val configurada = AutoGuardadoStore.btDireccion(context)
        if (configurada.isBlank() || dispositivo?.address != configurada) return
        val pendiente = goAsync()
        AutoGuardadoStore.guardarAutomatico(context, OrigenGuardado.BLUETOOTH) {
            pendiente.finish()
        }
    }
}
