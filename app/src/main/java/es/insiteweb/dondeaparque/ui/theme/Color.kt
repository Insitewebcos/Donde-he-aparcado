package es.insiteweb.dondeaparque.ui.theme

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

// Paleta muestreada del icono elegido (opción 1, v1.1):
// degradado turquesa -> azul profundo del pin con coche.
val Turquesa = Color(0xFF02D4B6)        // parte superior del icono
val TurquesaMedio = Color(0xFF09ADA8)   // zona media-alta del icono
val AzulMedio = Color(0xFF0E8099)       // zona media: primario sólido (texto blanco 4,8:1)
val Azul = Color(0xFF0C5185)            // zona media-baja del icono
val AzulProfundo = Color(0xFF082B7D)    // parte inferior del icono
val FondoClaro = Color(0xFFF2F9FA)
val ContenedorClaro = Color(0xFFD2EEF0)
val ContenedorSecundario = Color(0xFFD9F2F0)
val TextoOscuro = Color(0xFF102A33)

/** Degradado del icono (turquesa -> azul profundo) para el botón principal. */
val DegradadoPrincipal = Brush.horizontalGradient(
    listOf(Turquesa, AzulProfundo)
)
