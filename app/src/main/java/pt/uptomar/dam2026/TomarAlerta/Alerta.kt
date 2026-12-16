package pt.uptomar.dam2026.TomarAlerta

import androidx.annotation.ColorRes
import androidx.annotation.StringRes
import com.google.gson.annotations.SerializedName
import java.util.Date

/**
 * Ocorrência devolvida pela API
 */
data class Alerta(
    @SerializedName("_id") val id: String,
    val titulo: String,
    val categoria: String,
    val morada: String,
    val estado: String,
    val dataCriacao: Date
)

/**
 * Estados possíveis de uma ocorrência.
 *      "valor" é o texto usado pela API; "nome" é o texto mostrado, no idioma da app.
 */
enum class Estado(val valor: String, @param:StringRes val nome: Int, @param:ColorRes val cor: Int) {
    PENDENTE("Pendente", R.string.status_pending, R.color.status_pending),
    EM_RESOLUCAO("Em Resolução", R.string.status_in_progress, R.color.status_in_progress),
    RESOLVIDO("Resolvido", R.string.status_resolved, R.color.status_resolved)
}

/**
 * Categorias disponíveis na app
 */
enum class Categoria(val valor: String, @param:StringRes val nome: Int) {
    VIA_PUBLICA("Via Pública", R.string.category_road),
    ILUMINACAO("Iluminação", R.string.category_lighting),
    LIXO("Lixo", R.string.category_waste)
}
