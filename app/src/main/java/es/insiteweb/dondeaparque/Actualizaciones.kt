package es.insiteweb.dondeaparque

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.google.android.play.core.appupdate.AppUpdateInfo
import com.google.android.play.core.appupdate.AppUpdateManagerFactory
import com.google.android.play.core.appupdate.AppUpdateOptions
import com.google.android.play.core.install.InstallStateUpdatedListener
import com.google.android.play.core.install.model.AppUpdateType
import com.google.android.play.core.install.model.InstallStatus
import com.google.android.play.core.install.model.UpdateAvailability

private enum class EstadoActualizacion {
    COMPROBANDO, AL_DIA, DISPONIBLE, DESCARGANDO, DESCARGADA, ERROR
}

/**
 * Tarjeta «Actualizaciones» de Ajustes (Play In-App Updates).
 * Comprueba al entrar y con el botón; si hay versión nueva en Play,
 * la descarga en segundo plano (flexible) y ofrece reiniciar para
 * instalarla. Fuera de Play (debug/emulador) avisa sin fallar.
 */
@Composable
fun TarjetaActualizaciones(onActualizacionDisponible: () -> Unit = {}) {
    val context = LocalContext.current
    val gestor = remember { AppUpdateManagerFactory.create(context) }
    var estado by remember { mutableStateOf(EstadoActualizacion.COMPROBANDO) }
    var info by remember { mutableStateOf<AppUpdateInfo?>(null) }
    val versionActual = remember {
        try {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: ""
        } catch (e: Exception) {
            ""
        }
    }

    val lanzador = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { /* El resultado lo refleja el listener de instalación. */ }

    fun comprobar() {
        estado = EstadoActualizacion.COMPROBANDO
        gestor.appUpdateInfo
            .addOnSuccessListener { datos ->
                info = datos
                estado = when {
                    datos.installStatus() == InstallStatus.DOWNLOADED ->
                        EstadoActualizacion.DESCARGADA
                    datos.updateAvailability() == UpdateAvailability.UPDATE_AVAILABLE ->
                        EstadoActualizacion.DISPONIBLE
                    else -> EstadoActualizacion.AL_DIA
                }
                // Actualización pendiente: aviso en la campana (sin
                // duplicados; lo garantiza quien lo guarda).
                if (estado == EstadoActualizacion.DISPONIBLE ||
                    estado == EstadoActualizacion.DESCARGADA
                ) {
                    onActualizacionDisponible()
                }
            }
            .addOnFailureListener { estado = EstadoActualizacion.ERROR }
    }

    DisposableEffect(gestor) {
        val oyente = InstallStateUpdatedListener { instalacion ->
            when (instalacion.installStatus()) {
                InstallStatus.DOWNLOADING -> estado = EstadoActualizacion.DESCARGANDO
                InstallStatus.DOWNLOADED -> estado = EstadoActualizacion.DESCARGADA
                InstallStatus.FAILED, InstallStatus.CANCELED ->
                    estado = EstadoActualizacion.ERROR
                else -> Unit
            }
        }
        gestor.registerListener(oyente)
        onDispose { gestor.unregisterListener(oyente) }
    }

    // Al abrir Ajustes: comprueba y reanuda una descarga ya lista.
    LaunchedEffect(Unit) { comprobar() }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Filled.Refresh,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    "Actualizaciones",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(
                when (estado) {
                    EstadoActualizacion.COMPROBANDO -> "Comprobando si hay una versión nueva…"
                    EstadoActualizacion.AL_DIA ->
                        "Ya tienes la última versión ($versionActual)."
                    EstadoActualizacion.DISPONIBLE ->
                        "Hay una actualización disponible para bajar."
                    EstadoActualizacion.DESCARGANDO ->
                        "Descargando la actualización en segundo plano…"
                    EstadoActualizacion.DESCARGADA ->
                        "Actualización descargada. Reinicia la app para instalarla."
                    EstadoActualizacion.ERROR ->
                        "Las actualizaciones se comprueban desde Google Play. " +
                            "Si instalaste la app desde Play, inténtalo de nuevo."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(10.dp))
            when (estado) {
                EstadoActualizacion.DISPONIBLE -> Button(
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    onClick = {
                        val datos = info ?: return@Button
                        val tipo = if (datos.isUpdateTypeAllowed(AppUpdateType.FLEXIBLE)) {
                            AppUpdateType.FLEXIBLE
                        } else {
                            AppUpdateType.IMMEDIATE
                        }
                        try {
                            gestor.startUpdateFlowForResult(
                                datos,
                                lanzador,
                                AppUpdateOptions.newBuilder(tipo).build()
                            )
                        } catch (e: Exception) {
                            estado = EstadoActualizacion.ERROR
                        }
                    },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                    shape = RoundedCornerShape(50)
                ) {
                    Text("Actualizar ahora", fontWeight = FontWeight.Bold)
                }
                EstadoActualizacion.DESCARGADA -> Button(
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    onClick = { gestor.completeUpdate() },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                    shape = RoundedCornerShape(50)
                ) {
                    Text("Reiniciar para instalar", fontWeight = FontWeight.Bold)
                }
                else -> OutlinedButton(
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    onClick = { comprobar() },
                    enabled = estado != EstadoActualizacion.COMPROBANDO &&
                        estado != EstadoActualizacion.DESCARGANDO,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                    shape = RoundedCornerShape(50)
                ) {
                    Text("Buscar actualización", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
