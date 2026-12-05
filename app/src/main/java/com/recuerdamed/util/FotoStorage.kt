package com.recuerdamed.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

/**
 * Guarda las fotos de los medicamentos como archivos en el almacenamiento interno de la app
 * (en la base de datos solo va la ruta). Reduce el tamaño y corrige la rotación de la cámara.
 */
object FotoStorage {
    private const val CARPETA = "fotos"
    private const val CARPETA_TEMPORAL = "fotos_tmp"
    private const val MAX_LADO = 1024

    /** Archivo vacío donde la cámara dejará la foto (vive en caché). */
    fun archivoTemporal(context: Context): File {
        val carpeta = File(context.cacheDir, CARPETA_TEMPORAL).apply { mkdirs() }
        return File.createTempFile("cam_", ".jpg", carpeta)
    }

    /** Uri segura (FileProvider) para pasársela a la app de cámara. */
    fun uriDe(context: Context, archivo: File): Uri =
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", archivo)

    /**
     * Lee la imagen de [uri] (cámara o galería), la reduce, la gira si hace falta y la guarda.
     * Devuelve la ruta del archivo guardado, o null si algo falló. Llamar fuera del hilo principal.
     */
    fun guardarDesdeUri(context: Context, uri: Uri): String? {
        return try {
            val resolver = context.contentResolver

            val limites = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, limites) }
            if (limites.outWidth <= 0 || limites.outHeight <= 0) return null

            val opciones = BitmapFactory.Options().apply {
                inSampleSize = calcularMuestreo(limites.outWidth, limites.outHeight, MAX_LADO)
            }
            val original = resolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, opciones)
            } ?: return null

            val grados = leerRotacion(context, uri)
            val corregida = if (grados != 0) {
                val matriz = Matrix().apply { postRotate(grados.toFloat()) }
                Bitmap.createBitmap(original, 0, 0, original.width, original.height, matriz, true)
            } else {
                original
            }

            val carpeta = File(context.filesDir, CARPETA).apply { mkdirs() }
            val archivo = File(carpeta, "med_${UUID.randomUUID()}.jpg")
            FileOutputStream(archivo).use { corregida.compress(Bitmap.CompressFormat.JPEG, 85, it) }
            archivo.absolutePath
        } catch (e: Exception) {
            null
        }
    }

    /** Carga una foto guardada, reducida a [maxLado] píxeles para no gastar memoria. */
    fun cargar(ruta: String, maxLado: Int): Bitmap? {
        return try {
            val limites = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(ruta, limites)
            if (limites.outWidth <= 0) return null
            val opciones = BitmapFactory.Options().apply {
                inSampleSize = calcularMuestreo(limites.outWidth, limites.outHeight, maxLado)
            }
            BitmapFactory.decodeFile(ruta, opciones)
        } catch (e: Exception) {
            null
        }
    }

    /** Borra una foto guardada por la app (solo dentro de su carpeta de fotos). */
    fun borrar(ruta: String?) {
        if (ruta == null) return
        val archivo = File(ruta)
        if (archivo.parentFile?.name == CARPETA) archivo.delete()
    }

    // ---------- Auxiliares ----------

    private fun calcularMuestreo(ancho: Int, alto: Int, max: Int): Int {
        var muestreo = 1
        while (ancho / muestreo > max || alto / muestreo > max) muestreo *= 2
        return muestreo
    }

    private fun leerRotacion(context: Context, uri: Uri): Int {
        return try {
            context.contentResolver.openInputStream(uri)?.use { flujo ->
                val exif = ExifInterface(flujo)
                when (exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                    ExifInterface.ORIENTATION_ROTATE_90 -> 90
                    ExifInterface.ORIENTATION_ROTATE_180 -> 180
                    ExifInterface.ORIENTATION_ROTATE_270 -> 270
                    else -> 0
                }
            } ?: 0
        } catch (e: Exception) {
            0
        }
    }
}
