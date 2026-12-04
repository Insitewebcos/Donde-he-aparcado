package es.insiteweb.dondeaparque

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import java.io.ByteArrayOutputStream
import java.io.File

/**
 * Fotos de los aparcamientos: ficheros JPEG en el almacenamiento privado
 * de la app (no se ven en la galería). Cada aparcamiento local guarda su
 * foto como `spot_{id}.jpg`; las del grupo se cachean en `group-photos/`.
 * Antes de guardar o subir, la foto se comprime (máx. 1280 px en el lado
 * mayor, JPEG calidad 80) para que no pese megas.
 */
object PhotoStore {

    const val MAX_LADO = 1280
    const val CALIDAD_JPEG = 80
    private const val CARPETA = "photos"
    private const val CARPETA_GRUPO = "group-photos"

    /** Fichero local de la foto de un aparcamiento propio. */
    fun file(context: Context, spotId: Long): File =
        File(File(context.filesDir, CARPETA).apply { mkdirs() }, "spot_$spotId.jpg")

    /** Fichero de caché de la foto de un spot del grupo (id del servidor). */
    fun groupFile(context: Context, spotId: Long): File =
        File(File(context.filesDir, CARPETA_GRUPO).apply { mkdirs() }, "spot_$spotId.jpg")

    /** Comprime un bitmap a JPEG (máx. [maxLado] px en el lado mayor). */
    fun comprimir(bitmap: Bitmap, maxLado: Int = MAX_LADO, calidad: Int = CALIDAD_JPEG): ByteArray {
        val escalado = escalar(bitmap, maxLado)
        val out = ByteArrayOutputStream()
        escalado.compress(Bitmap.CompressFormat.JPEG, calidad, out)
        if (escalado !== bitmap) escalado.recycle()
        return out.toByteArray()
    }

    private fun escalar(bitmap: Bitmap, maxLado: Int): Bitmap {
        val mayor = maxOf(bitmap.width, bitmap.height)
        if (mayor <= maxLado) return bitmap
        val factor = maxLado.toFloat() / mayor
        return Bitmap.createScaledBitmap(
            bitmap,
            (bitmap.width * factor).toInt(),
            (bitmap.height * factor).toInt(),
            true
        )
    }

    /** Guarda la foto comprimida de un aparcamiento local; el nombre del fichero, o null. */
    fun save(context: Context, spotId: Long, bitmap: Bitmap): String? {
        return try {
            file(context, spotId).writeBytes(comprimir(bitmap))
            "spot_$spotId.jpg"
        } catch (e: Exception) {
            null
        }
    }

    /** Borra la foto local de un aparcamiento (al borrarlo del historial). */
    fun delete(context: Context, spotId: Long) {
        try {
            file(context, spotId).delete()
        } catch (_: Exception) {
        }
    }

    /** Borra la foto en caché de un spot del grupo (al quitarlo de la vista). */
    fun deleteGroupPhoto(context: Context, spotId: Long) {
        try {
            groupFile(context, spotId).delete()
        } catch (_: Exception) {
        }
    }

    /** Decodifica unos bytes JPEG muestreando para que el lado mayor no supere [maxDim]. */
    fun decodificar(bytes: ByteArray, maxDim: Int = MAX_LADO): Bitmap? {
        val opciones = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opciones)
        opciones.inSampleSize = factorMuestreo(opciones.outWidth, opciones.outHeight, maxDim)
        opciones.inJustDecodeBounds = false
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opciones)
    }

    /** Decodifica una foto elegida de la galería (Uri de contenido). */
    fun decodificarUri(context: Context, uri: Uri, maxDim: Int = MAX_LADO): Bitmap? {
        return try {
            val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: return null
            decodificar(bytes, maxDim)
        } catch (e: Exception) {
            null
        }
    }

    fun decodificarArchivo(file: File, maxDim: Int): Bitmap? {
        if (!file.exists()) return null
        return try {
            decodificar(file.readBytes(), maxDim)
        } catch (e: Exception) {
            null
        }
    }

    /** Bitmap de la foto local de un aparcamiento, o null si no tiene. */
    fun loadBitmap(context: Context, spotId: Long, maxDim: Int = 512): Bitmap? =
        decodificarArchivo(file(context, spotId), maxDim)

    /**
     * Foto de un spot del grupo: primero la caché en disco y, si no está,
     * se descarga del servidor y se guarda en caché para la próxima vez.
     */
    fun loadGroupPhoto(context: Context, spotId: Long, url: String): Bitmap? {
        val cache = groupFile(context, spotId)
        decodificarArchivo(cache, 1024)?.let { return it }
        val bytes = GroupApi.downloadPhoto(url).getOrNull() ?: return null
        return try {
            cache.writeBytes(bytes)
            decodificar(bytes, 1024)
        } catch (e: Exception) {
            decodificar(bytes, 1024)
        }
    }

    private fun factorMuestreo(ancho: Int, alto: Int, maxDim: Int): Int {
        var factor = 1
        val mayor = maxOf(ancho, alto)
        while (mayor / factor > maxDim) factor *= 2
        return factor
    }
}
