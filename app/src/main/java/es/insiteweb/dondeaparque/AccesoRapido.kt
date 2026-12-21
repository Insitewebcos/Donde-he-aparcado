package es.insiteweb.dondeaparque

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import android.widget.RemoteViews

/** Extra con el que el widget y el mosaico piden guardar al abrir la app. */
const val EXTRA_GUARDAR = "guardar_aparcamiento"

/** Intent que abre la app y dispara el guardado con un toque. */
private fun intentGuardar(context: Context): Intent =
    Intent(context, MainActivity::class.java).apply {
        action = Intent.ACTION_MAIN
        putExtra(EXTRA_GUARDAR, true)
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
    }

/**
 * Widget de pantalla de inicio: un toque abre la app y guarda dónde aparcas
 * (pide la posición y muestra el diálogo de coche/nota como el botón principal).
 */
class WidgetGuardar : AppWidgetProvider() {
    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        for (id in appWidgetIds) {
            val vistas = RemoteViews(context.packageName, R.layout.widget_guardar)
            val pendiente = PendingIntent.getActivity(
                context, 2202, intentGuardar(context),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            vistas.setOnClickPendingIntent(R.id.widget_raiz, pendiente)
            appWidgetManager.updateAppWidget(id, vistas)
        }
    }
}

/**
 * Mosaico de ajustes rápidos: «Guardar dónde aparco» desde el panel del sistema.
 */
class MosaicoGuardar : TileService() {
    override fun onStartListening() {
        super.onStartListening()
        qsTile?.apply {
            label = "Guardar dónde aparco"
            state = Tile.STATE_INACTIVE
            updateTile()
        }
    }

    override fun onClick() {
        super.onClick()
        val intent = intentGuardar(this)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val pendiente = PendingIntent.getActivity(
                this, 2203, intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            startActivityAndCollapse(pendiente)
        } else {
            // API < 34: solo existe la variante con Intent.
            @Suppress("DEPRECATION")
            startActivityAndCollapse(intent)
        }
    }
}
