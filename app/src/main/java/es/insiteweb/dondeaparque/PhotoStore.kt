package es.insiteweb.dondeaparque

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream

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

    /**
     * Decodifica unos bytes JPEG muestreando para que el lado mayor no
     * supere [maxDim], aplicando la orientación EXIF si la trae. Las
     * fotos ya guardadas/subidas por la app no llevan EXIF (Bitmap.compress
     * no lo escribe), así que no se giran dos veces.
     */
    fun decodificar(bytes: ByteArray, maxDim: Int = MAX_LADO): Bitmap? {
        val opciones = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opciones)
        opciones.inSampleSize = factorMuestreo(opciones.outWidth, opciones.outHeight, maxDim)
        opciones.inJustDecodeBounds = false
        val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opciones)
            ?: return null
        val orientacion = try {
            ExifInterface(ByteArrayInputStream(bytes))
                .getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
        } catch (e: Exception) {
            ExifInterface.ORIENTATION_NORMAL
        }
        return aplicarOrientacion(bitmap, orientacion)
    }

    /**
     * Decodifica una foto elegida de la galería (Uri de contenido) sin
     * cargar el fichero entero en memoria: bounds + muestreo desde el
     * stream (se abre de nuevo para cada pasada) y orientación EXIF.
     */
    fun decodificarUri(context: Context, uri: Uri, maxDim: Int = MAX_LADO): Bitmap? {
        return try {
            decodificarStream(
                abrir = { context.contentResolver.openInputStream(uri) },
                maxDim = maxDim
            )
        } catch (e: Exception) {
            null
        }
    }

    /** Igual que [decodificarUri] pero desde un fichero (foto de cámara o guardada). */
    fun decodificarArchivo(file: File, maxDim: Int): Bitmap? {
        if (!file.exists()) return null
        return try {
            val opciones = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, opciones)
            opciones.inSampleSize =
                factorMuestreo(opciones.outWidth, opciones.outHeight, maxDim)
            opciones.inJustDecodeBounds = false
            val bitmap = BitmapFactory.decodeFile(file.absolutePath, opciones)
                ?: return null
            val orientacion = try {
                ExifInterface(file.absolutePath)
                    .getAttributeInt(
                        ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL
                    )
            } catch (e: Exception) {
                ExifInterface.ORIENTATION_NORMAL
            }
            aplicarOrientacion(bitmap, orientacion)
        } catch (e: Exception) {
            null
        }
    }

    private fun decodificarStream(abrir: () -> InputStream?, maxDim: Int): Bitmap? {
        val opciones = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        abrir()?.use { BitmapFactory.decodeStream(it, null, opciones) } ?: return null
        opciones.inSampleSize = factorMuestreo(opciones.outWidth, opciones.outHeight, maxDim)
        opciones.inJustDecodeBounds = false
        val bitmap = abrir()?.use { BitmapFactory.decodeStream(it, null, opciones) }
            ?: return null
        val orientacion = try {
            abrir()?.use {
                ExifInterface(it).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL
                )
            } ?: ExifInterface.ORIENTATION_NORMAL
        } catch (e: Exception) {
            ExifInterface.ORIENTATION_NORMAL
        }
        return aplicarOrientacion(bitmap, orientacion)
    }

    /** Gira/voltea [bitmap] según la orientación EXIF; si es normal, lo devuelve tal cual. */
    private fun aplicarOrientacion(bitmap: Bitmap, orientacion: Int): Bitmap {
        val matriz = Matrix()
        when (orientacion) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matriz.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matriz.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matriz.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matriz.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matriz.postScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                matriz.postRotate(90f); matriz.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                matriz.postRotate(270f); matriz.postScale(-1f, 1f)
            }
            else -> return bitmap
        }
        return try {
            val girado = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matriz, true)
            if (girado !== bitmap) bitmap.recycle()
            girado
        } catch (e: Exception) {
            bitmap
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
            decodificarArchivo(cache, 1024) ?: decodificar(bytes, 1024)
        } catch (e: Exception) {
            decodificar(bytes, 1024)
        }
    }

    private fun factorMuestreo(ancho: Int, alto: Int, maxDim: Int): Int {
        if (maxDim <= 0) return 1
        var factor = 1
        val mayor = maxOf(ancho, alto)
        while (mayor / factor > maxDim) factor *= 2
        return factor
    }
}
