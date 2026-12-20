package es.insiteweb.dondeaparque.ui.theme

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

// Identidad «Dónde aparqué» (v2.2): petróleo/turquesa del icono, evolucionado
// con un acento cálido ámbar para acciones y avisos, y verde para
// confirmaciones («ya tengo el coche», llegada). Paleta propia, no la de
// Parkunio (azul eléctrico + amarillo).
val Turquesa = Color(0xFF02C9B0)        // parte superior del icono
val TurquesaMedio = Color(0xFF0AA79B)   // zona media-alta del icono
val Petroleo = Color(0xFF0B6E7E)        // primario sólido (texto blanco 5,6:1)
val PetroleoOscuro = Color(0xFF074A5C)  // zona media-baja del icono
val AzulProfundo = Color(0xFF062F4A)    // parte inferior del icono
val Ambar = Color(0xFFF2A93B)           // acento cálido: avisos y destacados
val AmbarOscuro = Color(0xFF9A5B00)     // ámbar legible sobre claro
val Verde = Color(0xFF1E8E5A)           // confirmaciones
val VerdeClaro = Color(0xFFD8F2E3)
val Coral = Color(0xFFE4572E)          // acción principal y selecciones
val CoralOscuro = Color(0xFFB23A17)    // coral legible sobre claro
val ContenedorCoral = Color(0xFFFDE3D8)
val FondoClaro = Color(0xFFFFF7EC)   // crema cálido, no todo azul
val ContenedorClaro = Color(0xFFCDECEF)
val ContenedorSecundario = Color(0xFFD6F0EA)
val ContenedorAmbar = Color(0xFFFCE8C8)
val TextoOscuro = Color(0xFF0E2A33)
val TextoSuave = Color(0xFF45646E)

/** Degradado principal (turquesa -> petróleo -> azul profundo) del icono. */
val DegradadoPrincipal = Brush.horizontalGradient(
    listOf(Ambar, Coral)
)

/** Degradado vertical para la tarjeta de distancia/brújula. */
val DegradadoTarjeta = Brush.verticalGradient(
    listOf(Petroleo, AzulProfundo)
)
