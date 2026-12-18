package pt.uptomar.dam2026.TomarAlerta

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.util.Base64
import androidx.core.graphics.scale
import androidx.exifinterface.media.ExifInterface
import java.io.ByteArrayOutputStream
import java.io.File

/**
 * Prepara as fotografias para serem mostradas e enviadas
 */
object Photo {

    // Chega para ver os detalhes e evita enviar ficheiros de vários megabytes
    private const val MAX_SIDE = 1280
    private const val JPEG_QUALITY = 80

    /**
     * Lê a fotografia já reduzida e na orientação certa.
     *      Devolve null se o ficheiro não for uma imagem válida.
     */
    fun load(file: File): Bitmap? {
        // primeiro lê só o tamanho, para não encher a memória com a imagem completa
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.path, options)
        val largestSide = maxOf(options.outWidth, options.outHeight)

        options.inJustDecodeBounds = false
        options.inSampleSize = 1
        // reduz a imagem para metade enquanto continuar maior do que o necessário
        while (largestSide / (options.inSampleSize * 2) >= MAX_SIDE) options.inSampleSize *= 2
        val original = BitmapFactory.decodeFile(file.path, options) ?: return null

        return rotate(downscale(original), ExifInterface(file).rotationDegrees)
    }

    private fun downscale(photo: Bitmap): Bitmap {
        /*
         * Calcula quanto é preciso encolher a foto
         * para o lado maior ficar com MAX_SIDE píxeis
         */
        val factor = MAX_SIDE.toFloat() / maxOf(photo.width, photo.height)
        if (factor >= 1) return photo
        return photo.scale((photo.width * factor).toInt(), (photo.height * factor).toInt())
    }

    /**
     * Muitos telemóveis guardam a foto deitada e indicam à parte quanto é preciso rodá-la
     */
    private fun rotate(photo: Bitmap, degrees: Int): Bitmap {
        if (degrees == 0) return photo
        val rotation = Matrix().apply { postRotate(degrees.toFloat()) }
        return Bitmap.createBitmap(photo, 0, 0, photo.width, photo.height, rotation, true)
    }

    /**
     * Converte a fotografia em texto, para poder ser enviada no JSON
     */
    fun toBase64(photo: Bitmap): String {
        // comprime a imagem em JPEG para um array de bytes
        val bytes = ByteArrayOutputStream()
        photo.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, bytes)
        return Base64.encodeToString(bytes.toByteArray(), Base64.NO_WRAP)
    }

    /**
     * Converte o texto recebido da API de volta numa imagem.
     *      Devolve null se o texto não for uma imagem válida.
     */
    fun fromBase64(text: String): Bitmap? = try {
        // algumas APIs enviam a imagem como "data:image/jpeg;base64,...."
        val bytes = Base64.decode(text.substringAfter("base64,"), Base64.DEFAULT)
        // transforma os bytes numa imagem que pode ser mostrada
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
    } catch (e: IllegalArgumentException) {
        null
    }
}
