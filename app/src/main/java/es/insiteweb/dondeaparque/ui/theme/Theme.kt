package es.insiteweb.dondeaparque.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val EsquemaClaro = lightColorScheme(
    primary = AzulMedio,
    onPrimary = Color.White,
    primaryContainer = ContenedorClaro,
    onPrimaryContainer = AzulProfundo,
    secondary = Azul,
    onSecondary = Color.White,
    secondaryContainer = ContenedorSecundario,
    onSecondaryContainer = AzulProfundo,
    tertiary = TurquesaMedio,
    background = FondoClaro,
    onBackground = TextoOscuro,
    surface = Color.White,
    onSurface = TextoOscuro,
    surfaceVariant = Color(0xFFE4F1F3),
    onSurfaceVariant = Color(0xFF3D5A62)
)

private val EsquemaOscuro = darkColorScheme(
    primary = Color(0xFF4DD8C4),
    onPrimary = Color(0xFF06302B),
    primaryContainer = Azul,
    onPrimaryContainer = ContenedorClaro,
    secondary = Color(0xFF7FB8D9),
    onSecondary = AzulProfundo,
    secondaryContainer = Azul,
    onSecondaryContainer = ContenedorClaro,
    tertiary = TurquesaMedio,
    background = Color(0xFF0A1E26),
    onBackground = Color(0xFFE6F4F6),
    surface = Color(0xFF0A1E26),
    onSurface = Color(0xFFE6F4F6),
    surfaceVariant = Color(0xFF16333D),
    onSurfaceVariant = Color(0xFFB9D2D8)
)

/** Tema Material3 de la app (claro y oscuro según el sistema). */
@Composable
fun DondeAparqueTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) EsquemaOscuro else EsquemaClaro,
        content = content
    )
}
