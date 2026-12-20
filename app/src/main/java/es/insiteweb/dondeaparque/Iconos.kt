package es.insiteweb.dondeaparque

import androidx.compose.material.icons.materialIcon
import androidx.compose.material.icons.materialPath
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.vector.ImageVector

/**
 * Iconos propios de la app (estilo Material, 24 dp). Se definen aquí en vez
 * de depender de material-icons-extended: esa librería engorda el APK en
 * ~7 MB por una docena de iconos.
 */

val IconoCoche: ImageVector = materialIcon(name = "Coche") {
    materialPath(pathFillType = PathFillType.EvenOdd) {
        // Carrocería y cabina.
        moveTo(5.0f, 11.0f)
        lineTo(6.4f, 6.6f)
        curveTo(6.7f, 5.7f, 7.5f, 5.0f, 8.5f, 5.0f)
        lineTo(15.5f, 5.0f)
        curveTo(16.5f, 5.0f, 17.3f, 5.7f, 17.6f, 6.6f)
        lineTo(19.0f, 11.0f)
        curveTo(20.2f, 11.4f, 21.0f, 12.4f, 21.0f, 13.7f)
        lineTo(21.0f, 17.0f)
        lineTo(18.5f, 17.0f)
        lineTo(18.5f, 19.0f)
        lineTo(15.5f, 19.0f)
        lineTo(15.5f, 17.0f)
        lineTo(8.5f, 17.0f)
        lineTo(8.5f, 19.0f)
        lineTo(5.5f, 19.0f)
        lineTo(5.5f, 17.0f)
        lineTo(3.0f, 17.0f)
        lineTo(3.0f, 13.7f)
        curveTo(3.0f, 12.4f, 3.8f, 11.4f, 5.0f, 11.0f)
        close()
        // Ventanas (hueco).
        moveTo(7.6f, 10.5f)
        lineTo(8.7f, 7.0f)
        lineTo(15.3f, 7.0f)
        lineTo(16.4f, 10.5f)
        close()
    }
}

val IconoParking: ImageVector = materialIcon(name = "Parking") {
    materialPath(pathFillType = PathFillType.EvenOdd) {
        // Cuadrado redondeado con la P recortada.
        moveTo(5.0f, 3.0f)
        lineTo(19.0f, 3.0f)
        curveTo(20.1f, 3.0f, 21.0f, 3.9f, 21.0f, 5.0f)
        lineTo(21.0f, 19.0f)
        curveTo(21.0f, 20.1f, 20.1f, 21.0f, 19.0f, 21.0f)
        lineTo(5.0f, 21.0f)
        curveTo(3.9f, 21.0f, 3.0f, 20.1f, 3.0f, 19.0f)
        lineTo(3.0f, 5.0f)
        curveTo(3.0f, 3.9f, 3.9f, 3.0f, 5.0f, 3.0f)
        close()
        moveTo(9.0f, 17.5f)
        lineTo(11.2f, 17.5f)
        lineTo(11.2f, 13.8f)
        lineTo(13.4f, 13.8f)
        curveTo(15.4f, 13.8f, 16.8f, 12.4f, 16.8f, 10.4f)
        curveTo(16.8f, 8.4f, 15.4f, 7.0f, 13.4f, 7.0f)
        lineTo(9.0f, 7.0f)
        close()
        moveTo(11.2f, 11.8f)
        lineTo(11.2f, 9.0f)
        lineTo(13.3f, 9.0f)
        curveTo(14.2f, 9.0f, 14.7f, 9.6f, 14.7f, 10.4f)
        curveTo(14.7f, 11.2f, 14.2f, 11.8f, 13.3f, 11.8f)
        close()
    }
}

val IconoNavegacion: ImageVector = materialIcon(name = "Navegacion") {
    materialPath(pathFillType = PathFillType.EvenOdd) {
        moveTo(12.0f, 2.0f)
        lineTo(19.5f, 21.0f)
        lineTo(12.0f, 16.2f)
        lineTo(4.5f, 21.0f)
        close()
    }
}

val IconoMapa: ImageVector = materialIcon(name = "Mapa") {
    materialPath(pathFillType = PathFillType.EvenOdd) {
        moveTo(15.0f, 4.0f)
        lineTo(9.0f, 6.0f)
        lineTo(3.0f, 4.0f)
        lineTo(3.0f, 20.0f)
        lineTo(9.0f, 18.0f)
        lineTo(15.0f, 20.0f)
        lineTo(21.0f, 18.0f)
        lineTo(21.0f, 4.0f)
        close()
        moveTo(9.0f, 8.1f)
        lineTo(15.0f, 6.1f)
        lineTo(15.0f, 17.9f)
        lineTo(9.0f, 15.9f)
        close()
    }
}

val IconoGrupo: ImageVector = materialIcon(name = "Grupo") {
    materialPath(pathFillType = PathFillType.EvenOdd) {
        // Dos cabezas y hombros.
        moveTo(9.0f, 11.0f)
        curveTo(7.3f, 11.0f, 6.0f, 9.7f, 6.0f, 8.0f)
        curveTo(6.0f, 6.3f, 7.3f, 5.0f, 9.0f, 5.0f)
        curveTo(10.7f, 5.0f, 12.0f, 6.3f, 12.0f, 8.0f)
        curveTo(12.0f, 9.7f, 10.7f, 11.0f, 9.0f, 11.0f)
        close()
        moveTo(3.0f, 19.0f)
        curveTo(3.0f, 15.7f, 5.7f, 13.0f, 9.0f, 13.0f)
        curveTo(12.3f, 13.0f, 15.0f, 15.7f, 15.0f, 19.0f)
        lineTo(13.0f, 19.0f)
        curveTo(13.0f, 16.8f, 11.2f, 15.0f, 9.0f, 15.0f)
        curveTo(6.8f, 15.0f, 5.0f, 16.8f, 5.0f, 19.0f)
        close()
        moveTo(17.0f, 11.0f)
        curveTo(15.9f, 10.6f, 15.0f, 9.4f, 15.0f, 8.0f)
        curveTo(15.0f, 6.6f, 15.9f, 5.4f, 17.0f, 5.0f)
        curveTo(18.7f, 5.0f, 20.0f, 6.3f, 20.0f, 8.0f)
        curveTo(20.0f, 9.7f, 18.7f, 11.0f, 17.0f, 11.0f)
        close()
        moveTo(17.5f, 13.2f)
        curveTo(19.7f, 13.9f, 21.0f, 16.2f, 21.0f, 19.0f)
        lineTo(19.0f, 19.0f)
        curveTo(19.0f, 16.9f, 17.9f, 15.2f, 16.2f, 14.3f)
        close()
    }
}

val IconoReloj: ImageVector = materialIcon(name = "Reloj") {
    materialPath(pathFillType = PathFillType.EvenOdd) {
        moveTo(12.0f, 2.0f)
        curveTo(6.5f, 2.0f, 2.0f, 6.5f, 2.0f, 12.0f)
        curveTo(2.0f, 17.5f, 6.5f, 22.0f, 12.0f, 22.0f)
        curveTo(17.5f, 22.0f, 22.0f, 17.5f, 22.0f, 12.0f)
        curveTo(22.0f, 6.5f, 17.5f, 2.0f, 12.0f, 2.0f)
        close()
        moveTo(12.0f, 20.0f)
        curveTo(7.6f, 20.0f, 4.0f, 16.4f, 4.0f, 12.0f)
        curveTo(4.0f, 7.6f, 7.6f, 4.0f, 12.0f, 4.0f)
        curveTo(16.4f, 4.0f, 20.0f, 7.6f, 20.0f, 12.0f)
        curveTo(20.0f, 16.4f, 16.4f, 20.0f, 12.0f, 20.0f)
        close()
        moveTo(12.5f, 7.0f)
        lineTo(11.0f, 7.0f)
        lineTo(11.0f, 13.0f)
        lineTo(16.2f, 16.2f)
        lineTo(17.0f, 14.8f)
        lineTo(12.5f, 12.2f)
        close()
    }
}

val IconoHistorial: ImageVector = materialIcon(name = "Historial") {
    materialPath(pathFillType = PathFillType.EvenOdd) {
        moveTo(13.0f, 3.0f)
        curveTo(8.0f, 3.0f, 4.0f, 7.0f, 4.0f, 12.0f)
        curveTo(4.0f, 17.0f, 8.0f, 21.0f, 13.0f, 21.0f)
        curveTo(18.0f, 21.0f, 22.0f, 17.0f, 22.0f, 12.0f)
        curveTo(22.0f, 7.0f, 18.0f, 3.0f, 13.0f, 3.0f)
        close()
        moveTo(13.0f, 19.0f)
        curveTo(9.1f, 19.0f, 6.0f, 15.9f, 6.0f, 12.0f)
        curveTo(6.0f, 8.1f, 9.1f, 5.0f, 13.0f, 5.0f)
        curveTo(16.9f, 5.0f, 20.0f, 8.1f, 20.0f, 12.0f)
        curveTo(20.0f, 15.9f, 16.9f, 19.0f, 13.0f, 19.0f)
        close()
        moveTo(13.5f, 8.0f)
        lineTo(12.0f, 8.0f)
        lineTo(12.0f, 13.0f)
        lineTo(16.2f, 15.5f)
        lineTo(17.0f, 14.2f)
        lineTo(13.5f, 12.2f)
        close()
        // Flecha de retroceso.
        moveTo(3.0f, 4.0f)
        lineTo(3.0f, 9.0f)
        lineTo(8.0f, 9.0f)
        lineTo(6.5f, 7.5f)
        curveTo(5.6f, 8.4f, 5.0f, 10.1f, 5.0f, 12.0f)
        lineTo(3.0f, 12.0f)
        curveTo(3.0f, 9.5f, 3.8f, 7.2f, 5.2f, 5.5f)
        close()
    }
}

val IconoCamara: ImageVector = materialIcon(name = "Camara") {
    materialPath(pathFillType = PathFillType.EvenOdd) {
        moveTo(9.0f, 3.0f)
        lineTo(7.2f, 5.0f)
        lineTo(4.0f, 5.0f)
        curveTo(2.9f, 5.0f, 2.0f, 5.9f, 2.0f, 7.0f)
        lineTo(2.0f, 19.0f)
        curveTo(2.0f, 20.1f, 2.9f, 21.0f, 4.0f, 21.0f)
        lineTo(20.0f, 21.0f)
        curveTo(21.1f, 21.0f, 22.0f, 20.1f, 22.0f, 19.0f)
        lineTo(22.0f, 7.0f)
        curveTo(22.0f, 5.9f, 21.1f, 5.0f, 20.0f, 5.0f)
        lineTo(16.8f, 5.0f)
        lineTo(15.0f, 3.0f)
        close()
        moveTo(12.0f, 17.0f)
        curveTo(9.8f, 17.0f, 8.0f, 15.2f, 8.0f, 13.0f)
        curveTo(8.0f, 10.8f, 9.8f, 9.0f, 12.0f, 9.0f)
        curveTo(14.2f, 9.0f, 16.0f, 10.8f, 16.0f, 13.0f)
        curveTo(16.0f, 15.2f, 14.2f, 17.0f, 12.0f, 17.0f)
        close()
        moveTo(12.0f, 11.0f)
        curveTo(10.9f, 11.0f, 10.0f, 11.9f, 10.0f, 13.0f)
        curveTo(10.0f, 14.1f, 10.9f, 15.0f, 12.0f, 15.0f)
        curveTo(13.1f, 15.0f, 14.0f, 14.1f, 14.0f, 13.0f)
        curveTo(14.0f, 11.9f, 13.1f, 11.0f, 12.0f, 11.0f)
        close()
    }
}

val IconoGaleria: ImageVector = materialIcon(name = "Galeria") {
    materialPath(pathFillType = PathFillType.EvenOdd) {
        moveTo(21.0f, 19.0f)
        lineTo(21.0f, 5.0f)
        curveTo(21.0f, 3.9f, 20.1f, 3.0f, 19.0f, 3.0f)
        lineTo(5.0f, 3.0f)
        curveTo(3.9f, 3.0f, 3.0f, 3.9f, 3.0f, 5.0f)
        lineTo(3.0f, 19.0f)
        curveTo(3.0f, 20.1f, 3.9f, 21.0f, 5.0f, 21.0f)
        lineTo(19.0f, 21.0f)
        curveTo(20.1f, 21.0f, 21.0f, 20.1f, 21.0f, 19.0f)
        close()
        moveTo(8.5f, 13.5f)
        lineTo(11.0f, 16.5f)
        lineTo(14.5f, 12.0f)
        lineTo(19.0f, 18.0f)
        lineTo(5.0f, 18.0f)
        close()
        moveTo(8.5f, 11.0f)
        curveTo(7.4f, 11.0f, 6.5f, 10.1f, 6.5f, 9.0f)
        curveTo(6.5f, 7.9f, 7.4f, 7.0f, 8.5f, 7.0f)
        curveTo(9.6f, 7.0f, 10.5f, 7.9f, 10.5f, 9.0f)
        curveTo(10.5f, 10.1f, 9.6f, 11.0f, 8.5f, 11.0f)
        close()
    }
}

val IconoCopiar: ImageVector = materialIcon(name = "Copiar") {
    materialPath(pathFillType = PathFillType.EvenOdd) {
        moveTo(16.0f, 1.0f)
        lineTo(4.0f, 1.0f)
        curveTo(2.9f, 1.0f, 2.0f, 1.9f, 2.0f, 3.0f)
        lineTo(2.0f, 17.0f)
        lineTo(4.0f, 17.0f)
        lineTo(4.0f, 3.0f)
        lineTo(16.0f, 3.0f)
        close()
        moveTo(19.0f, 5.0f)
        lineTo(8.0f, 5.0f)
        curveTo(6.9f, 5.0f, 6.0f, 5.9f, 6.0f, 7.0f)
        lineTo(6.0f, 21.0f)
        curveTo(6.0f, 22.1f, 6.9f, 23.0f, 8.0f, 23.0f)
        lineTo(19.0f, 23.0f)
        curveTo(20.1f, 23.0f, 21.0f, 22.1f, 21.0f, 21.0f)
        lineTo(21.0f, 7.0f)
        curveTo(21.0f, 5.9f, 20.1f, 5.0f, 19.0f, 5.0f)
        close()
        moveTo(19.0f, 21.0f)
        lineTo(8.0f, 21.0f)
        lineTo(8.0f, 7.0f)
        lineTo(19.0f, 7.0f)
        close()
    }
}

val IconoRegla: ImageVector = materialIcon(name = "Regla") {
    materialPath(pathFillType = PathFillType.EvenOdd) {
        moveTo(3.0f, 17.0f)
        lineTo(17.0f, 3.0f)
        lineTo(21.0f, 7.0f)
        lineTo(7.0f, 21.0f)
        close()
        moveTo(7.5f, 15.5f)
        lineTo(5.5f, 17.5f)
        lineTo(6.5f, 18.5f)
        lineTo(8.5f, 16.5f)
        close()
        moveTo(10.5f, 12.5f)
        lineTo(8.5f, 14.5f)
        lineTo(9.5f, 15.5f)
        lineTo(11.5f, 13.5f)
        close()
        moveTo(13.5f, 9.5f)
        lineTo(11.5f, 11.5f)
        lineTo(12.5f, 12.5f)
        lineTo(14.5f, 10.5f)
        close()
        moveTo(16.5f, 6.5f)
        lineTo(14.5f, 8.5f)
        lineTo(15.5f, 9.5f)
        lineTo(17.5f, 7.5f)
        close()
    }
}

val IconoMoto: ImageVector = materialIcon(name = "Moto") {
    materialPath(pathFillType = PathFillType.EvenOdd) {
        // Dos ruedas con hueco y carrocería.
        moveTo(5.5f, 17.5f)
        curveTo(3.6f, 17.5f, 2.0f, 15.9f, 2.0f, 14.0f)
        curveTo(2.0f, 12.1f, 3.6f, 10.5f, 5.5f, 10.5f)
        curveTo(7.4f, 10.5f, 9.0f, 12.1f, 9.0f, 14.0f)
        curveTo(9.0f, 15.9f, 7.4f, 17.5f, 5.5f, 17.5f)
        close()
        moveTo(5.5f, 15.5f)
        curveTo(4.7f, 15.5f, 4.0f, 14.8f, 4.0f, 14.0f)
        curveTo(4.0f, 13.2f, 4.7f, 12.5f, 5.5f, 12.5f)
        curveTo(6.3f, 12.5f, 7.0f, 13.2f, 7.0f, 14.0f)
        curveTo(7.0f, 14.8f, 6.3f, 15.5f, 5.5f, 15.5f)
        close()
        moveTo(18.5f, 17.5f)
        curveTo(16.6f, 17.5f, 15.0f, 15.9f, 15.0f, 14.0f)
        curveTo(15.0f, 12.1f, 16.6f, 10.5f, 18.5f, 10.5f)
        curveTo(20.4f, 10.5f, 22.0f, 12.1f, 22.0f, 14.0f)
        curveTo(22.0f, 15.9f, 20.4f, 17.5f, 18.5f, 17.5f)
        close()
        moveTo(18.5f, 15.5f)
        curveTo(17.7f, 15.5f, 17.0f, 14.8f, 17.0f, 14.0f)
        curveTo(17.0f, 13.2f, 17.7f, 12.5f, 18.5f, 12.5f)
        curveTo(19.3f, 12.5f, 20.0f, 13.2f, 20.0f, 14.0f)
        curveTo(20.0f, 14.8f, 19.3f, 15.5f, 18.5f, 15.5f)
        close()
        moveTo(7.0f, 9.0f)
        lineTo(11.0f, 9.0f)
        lineTo(13.0f, 12.0f)
        lineTo(16.5f, 12.0f)
        lineTo(15.0f, 7.0f)
        lineTo(17.5f, 5.0f)
        lineTo(19.0f, 6.0f)
        lineTo(17.0f, 8.0f)
        lineTo(18.0f, 12.5f)
        lineTo(15.5f, 13.5f)
        lineTo(11.5f, 13.5f)
        lineTo(9.5f, 11.0f)
        lineTo(6.0f, 11.0f)
        close()
    }
}

val IconoFurgoneta: ImageVector = materialIcon(name = "Furgoneta") {
    materialPath(pathFillType = PathFillType.EvenOdd) {
        moveTo(2.0f, 6.0f)
        lineTo(14.0f, 6.0f)
        lineTo(18.0f, 10.0f)
        lineTo(21.0f, 11.0f)
        lineTo(21.0f, 17.0f)
        lineTo(18.5f, 17.0f)
        lineTo(18.5f, 19.0f)
        lineTo(15.5f, 19.0f)
        lineTo(15.5f, 17.0f)
        lineTo(8.5f, 17.0f)
        lineTo(8.5f, 19.0f)
        lineTo(5.5f, 19.0f)
        lineTo(5.5f, 17.0f)
        lineTo(2.0f, 17.0f)
        close()
        moveTo(14.5f, 8.5f)
        lineTo(17.2f, 11.0f)
        lineTo(14.5f, 11.0f)
        close()
        moveTo(4.0f, 8.5f)
        lineTo(12.5f, 8.5f)
        lineTo(12.5f, 11.0f)
        lineTo(4.0f, 11.0f)
        close()
    }
}

val IconoAutocaravana: ImageVector = materialIcon(name = "Autocaravana") {
    materialPath(pathFillType = PathFillType.EvenOdd) {
        moveTo(3.0f, 4.0f)
        lineTo(15.0f, 4.0f)
        lineTo(19.0f, 9.0f)
        lineTo(21.0f, 10.5f)
        lineTo(21.0f, 17.0f)
        lineTo(18.5f, 17.0f)
        lineTo(18.5f, 19.0f)
        lineTo(15.5f, 19.0f)
        lineTo(15.5f, 17.0f)
        lineTo(8.5f, 17.0f)
        lineTo(8.5f, 19.0f)
        lineTo(5.5f, 19.0f)
        lineTo(5.5f, 17.0f)
        lineTo(3.0f, 17.0f)
        close()
        moveTo(5.0f, 6.5f)
        lineTo(10.0f, 6.5f)
        lineTo(10.0f, 10.0f)
        lineTo(5.0f, 10.0f)
        close()
        moveTo(12.0f, 6.5f)
        lineTo(14.5f, 6.5f)
        lineTo(17.0f, 10.0f)
        lineTo(12.0f, 10.0f)
        close()
    }
}

val IconoCamper: ImageVector = materialIcon(name = "Camper") {
    materialPath(pathFillType = PathFillType.EvenOdd) {
        // Techo elevable sobre furgoneta.
        moveTo(5.0f, 3.0f)
        lineTo(15.0f, 3.0f)
        lineTo(16.5f, 7.0f)
        lineTo(3.5f, 7.0f)
        close()
        moveTo(2.0f, 8.5f)
        lineTo(14.0f, 8.5f)
        lineTo(18.0f, 12.0f)
        lineTo(21.0f, 13.0f)
        lineTo(21.0f, 17.0f)
        lineTo(18.5f, 17.0f)
        lineTo(18.5f, 19.0f)
        lineTo(15.5f, 19.0f)
        lineTo(15.5f, 17.0f)
        lineTo(8.5f, 17.0f)
        lineTo(8.5f, 19.0f)
        lineTo(5.5f, 19.0f)
        lineTo(5.5f, 17.0f)
        lineTo(2.0f, 17.0f)
        close()
        moveTo(4.0f, 10.5f)
        lineTo(12.5f, 10.5f)
        lineTo(12.5f, 13.0f)
        lineTo(4.0f, 13.0f)
        close()
    }
}

val IconoCamion: ImageVector = materialIcon(name = "Camion") {
    materialPath(pathFillType = PathFillType.EvenOdd) {
        moveTo(1.0f, 5.0f)
        lineTo(13.0f, 5.0f)
        lineTo(13.0f, 17.0f)
        lineTo(10.5f, 17.0f)
        lineTo(10.5f, 19.0f)
        lineTo(7.5f, 19.0f)
        lineTo(7.5f, 17.0f)
        lineTo(4.5f, 17.0f)
        lineTo(4.5f, 19.0f)
        lineTo(1.5f, 19.0f)
        lineTo(1.5f, 17.0f)
        lineTo(1.0f, 17.0f)
        close()
        moveTo(14.5f, 9.0f)
        lineTo(18.0f, 9.0f)
        lineTo(21.0f, 13.0f)
        lineTo(21.0f, 17.0f)
        lineTo(20.0f, 17.0f)
        lineTo(20.0f, 19.0f)
        lineTo(17.0f, 19.0f)
        lineTo(17.0f, 17.0f)
        lineTo(14.5f, 17.0f)
        close()
        moveTo(15.8f, 11.0f)
        lineTo(17.5f, 11.0f)
        lineTo(19.2f, 13.5f)
        lineTo(15.8f, 13.5f)
        close()
    }
}

/** Icono de cada tipo de vehículo. */
fun iconoVehiculo(tipo: TipoVehiculo): ImageVector = when (tipo) {
    TipoVehiculo.COCHE -> IconoCoche
    TipoVehiculo.MOTO -> IconoMoto
    TipoVehiculo.FURGONETA -> IconoFurgoneta
    TipoVehiculo.AUTOCARAVANA -> IconoAutocaravana
    TipoVehiculo.CAMPER -> IconoCamper
    TipoVehiculo.CAMION -> IconoCamion
}

val IconoCampana: ImageVector = materialIcon(name = "Campana") {
    materialPath(pathFillType = PathFillType.EvenOdd) {
        moveTo(12.0f, 22.0f)
        curveTo(13.4f, 22.0f, 14.5f, 20.9f, 14.5f, 19.5f)
        lineTo(9.5f, 19.5f)
        curveTo(9.5f, 20.9f, 10.6f, 22.0f, 12.0f, 22.0f)
        close()
        moveTo(18.0f, 16.0f)
        lineTo(18.0f, 11.0f)
        curveTo(18.0f, 7.1f, 15.9f, 4.1f, 13.0f, 3.3f)
        lineTo(13.0f, 2.5f)
        curveTo(13.0f, 1.7f, 12.6f, 1.0f, 12.0f, 1.0f)
        curveTo(11.4f, 1.0f, 11.0f, 1.7f, 11.0f, 2.5f)
        lineTo(11.0f, 3.3f)
        curveTo(8.1f, 4.1f, 6.0f, 7.1f, 6.0f, 11.0f)
        lineTo(6.0f, 16.0f)
        lineTo(4.0f, 18.0f)
        lineTo(20.0f, 18.0f)
        close()
    }
}
