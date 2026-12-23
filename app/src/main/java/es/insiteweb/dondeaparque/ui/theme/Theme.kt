package es.insiteweb.dondeaparque.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val EsquemaClaro = lightColorScheme(
    primary = Petroleo,
    onPrimary = Color.White,
    primaryContainer = ContenedorClaro,
    onPrimaryContainer = AzulProfundo,
    secondary = Verde,
    onSecondary = Color.White,
    secondaryContainer = VerdeClaro,
    onSecondaryContainer = Color(0xFF0C4A2E),
    tertiary = AmbarOscuro,
    onTertiary = Color.White,
    tertiaryContainer = ContenedorAmbar,
    onTertiaryContainer = Color(0xFF5C3800),
    background = FondoClaro,
    onBackground = TextoOscuro,
    surface = Color.White,
    onSurface = TextoOscuro,
    surfaceVariant = Color(0xFFF3E8D8),
    onSurfaceVariant = TextoSuave,
    outline = Color(0xFFC9BBA6),
    error = Color(0xFFB3261E),
    onError = Color.White
)

private val EsquemaOscuro = darkColorScheme(
    primary = Color(0xFF4DD8C4),
    onPrimary = Color(0xFF06302B),
    primaryContainer = PetroleoOscuro,
    onPrimaryContainer = ContenedorClaro,
    secondary = Color(0xFF6FD3C6),
    onSecondary = Color(0xFF06302B),
    secondaryContainer = Color(0xFF0E3D46),
    onSecondaryContainer = ContenedorSecundario,
    tertiary = Ambar,
    onTertiary = Color(0xFF4A2E00),
    tertiaryContainer = Color(0xFF5C3D08),
    onTertiaryContainer = ContenedorAmbar,
    background = Color(0xFF141A1E),
    onBackground = Color(0xFFE6F4F6),
    surface = Color(0xFF1D262B),
    onSurface = Color(0xFFE6F4F6),
    surfaceVariant = Color(0xFF2A332F),
    onSurfaceVariant = Color(0xFFB9D2D8),
    outline = Color(0xFF3D6470),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005)
)

/** Formas muy redondeadas: tarjetas 24 dp, botones píldora. */
private val Formas = Shapes(
    extraSmall = RoundedCornerShape(12.dp),
    small = RoundedCornerShape(16.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

/** Escala tipográfica contenida (2.4.5): todos los textos más pequeños
 * para que ningún botón ni chip recorte su texto en móvil estrecho o
 * con la fuente del sistema grande. */
private val Tipografia = Typography(
    displayLarge = TextStyle(fontSize = 44.sp, lineHeight = 52.sp),
    displayMedium = TextStyle(fontSize = 36.sp, lineHeight = 44.sp),
    displaySmall = TextStyle(fontSize = 30.sp, lineHeight = 38.sp),
    headlineLarge = TextStyle(
        fontSize = 26.sp, lineHeight = 32.sp, fontWeight = FontWeight.Bold
    ),
    headlineMedium = TextStyle(
        fontSize = 24.sp, lineHeight = 30.sp, fontWeight = FontWeight.Bold
    ),
    headlineSmall = TextStyle(
        fontSize = 20.sp, lineHeight = 26.sp, fontWeight = FontWeight.Bold
    ),
    titleLarge = TextStyle(
        fontSize = 19.sp, lineHeight = 25.sp, fontWeight = FontWeight.Bold
    ),
    titleMedium = TextStyle(
        fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.Bold
    ),
    titleSmall = TextStyle(
        fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold
    ),
    bodyLarge = TextStyle(fontSize = 15.sp, lineHeight = 22.sp),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 20.sp),
    bodySmall = TextStyle(fontSize = 12.sp, lineHeight = 17.sp),
    labelLarge = TextStyle(
        fontSize = 13.sp, lineHeight = 18.sp, fontWeight = FontWeight.SemiBold
    ),
    labelMedium = TextStyle(
        fontSize = 11.sp, lineHeight = 16.sp, fontWeight = FontWeight.SemiBold
    ),
    labelSmall = TextStyle(
        fontSize = 10.sp, lineHeight = 14.sp, fontWeight = FontWeight.SemiBold
    )
)

/**
 * Tema Material3 de la app. [darkTheme] lo decide el ajuste del usuario
 * (sistema por defecto, o claro/oscuro forzado).
 */
@Composable
fun DondeAparqueTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) EsquemaOscuro else EsquemaClaro,
        shapes = Formas,
        typography = Tipografia,
        content = content
    )
}
