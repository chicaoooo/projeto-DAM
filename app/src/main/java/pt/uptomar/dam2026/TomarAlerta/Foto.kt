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
object Foto {

    // Chega para ver os detalhes e evita enviar ficheiros de vários megabytes
    private const val LADO_MAXIMO = 1280
    private const val QUALIDADE_JPEG = 80

    /**
     * Lê a fotografia já reduzida e na orientação certa.
     *      Devolve null se o ficheiro não for uma imagem válida.
     */
    fun carregar(ficheiro: File): Bitmap? {
        // primeiro lê só o tamanho, para não encher a memória com a imagem completa
        val opcoes = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(ficheiro.path, opcoes)
        val ladoMaior = maxOf(opcoes.outWidth, opcoes.outHeight)

        opcoes.inJustDecodeBounds = false
        opcoes.inSampleSize = 1
        while (ladoMaior / (opcoes.inSampleSize * 2) >= LADO_MAXIMO) opcoes.inSampleSize *= 2
        val original = BitmapFactory.decodeFile(ficheiro.path, opcoes) ?: return null

        return rodar(reduzir(original), ExifInterface(ficheiro).rotationDegrees)
    }

    private fun reduzir(foto: Bitmap): Bitmap {
        val escala = LADO_MAXIMO.toFloat() / maxOf(foto.width, foto.height)
        if (escala >= 1) return foto
        return foto.scale((foto.width * escala).toInt(), (foto.height * escala).toInt())
    }

    /**
     * Muitos telemóveis guardam a foto deitada e indicam à parte quanto é preciso rodá-la
     */
    private fun rodar(foto: Bitmap, graus: Int): Bitmap {
        if (graus == 0) return foto
        val rotacao = Matrix().apply { postRotate(graus.toFloat()) }
        return Bitmap.createBitmap(foto, 0, 0, foto.width, foto.height, rotacao, true)
    }

    /**
     * Converte a fotografia em texto, para poder ser enviada no JSON
     */
    fun paraBase64(foto: Bitmap): String {
        val bytes = ByteArrayOutputStream()
        foto.compress(Bitmap.CompressFormat.JPEG, QUALIDADE_JPEG, bytes)
        return Base64.encodeToString(bytes.toByteArray(), Base64.NO_WRAP)
    }
}
