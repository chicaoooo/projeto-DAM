package pt.uptomar.dam2026.TomarAlerta

import androidx.annotation.ColorRes
import androidx.annotation.StringRes
import com.google.gson.JsonObject
import com.google.gson.annotations.SerializedName
import java.util.Date

/**
 * Ocorrência devolvida pela API
 */
data class Alert(
    // "_id" é o nome que a base de dados dá ao identificador da ocorrência
    @SerializedName("_id") val id: String,
    @SerializedName("titulo") val title: String,
    @SerializedName("categoria") val category: String,
    @SerializedName("morada") val address: String,
    @SerializedName("estado") val status: String,
    @SerializedName("dataCriacao") val createdAt: Date
)

/**
 * Ocorrência completa, com a descrição e a fotografia, devolvida por GET /alertas/:id
 */
data class AlertDetail(
    @SerializedName("_id") val id: String,
    /*
     * Todos os campos aceitam null,
     * porque a API pode não enviar alguns deles
     */
    @SerializedName("titulo") val title: String?,
    @SerializedName("descricao") val description: String?,
    @SerializedName("categoria") val category: String?,
    @SerializedName("morada") val address: String?,
    @SerializedName("estado") val status: String?,
    @SerializedName("dataCriacao") val createdAt: Date?,
    @SerializedName(value = "fotoBase64", alternate = ["foto"]) val photoBase64: String?
) {
    companion object {
        // Nomes de campos onde a API pode indicar quem publicou a ocorrência
        private val AUTHOR_KEYS = listOf("autor", "author", "user", "utilizador", "criado", "owner")

        /**
         * Junta todos os valores que identificam o autor (id, email...), venha ele
         * só como texto ou como objeto com os dados do utilizador
         */
        fun authorIdentifiers(json: JsonObject): Set<String> = buildSet {
            // percorre todos os campos da ocorrência
            for ((key, value) in json.entrySet()) {
                if (AUTHOR_KEYS.none { key.lowercase().contains(it) }) continue
                when {
                    // o autor veio só como texto (id ou email)
                    value.isJsonPrimitive -> add(value.asString)
                    // o autor veio como objeto: guarda todos os seus valores simples
                    value.isJsonObject -> value.asJsonObject.entrySet()
                        .filter { it.value.isJsonPrimitive }
                        .forEach { add(it.value.asString) }
                }
            }
        }
    }
}

/**
 * Estados possíveis de uma ocorrência.
 *      "valor" é o texto usado pela API; "nome" é o texto mostrado, no idioma da app.
 */
enum class Status(val value: String, @param:StringRes val label: Int, @param:ColorRes val color: Int) {
    /*
     * Cada estado tem: o texto usado pela API,
     * o texto traduzido e a cor usada na etiqueta
     */
    PENDING("Pendente", R.string.status_pending, R.color.status_pending),
    IN_PROGRESS("Em Resolução", R.string.status_in_progress, R.color.status_in_progress),
    RESOLVED("Resolvido", R.string.status_resolved, R.color.status_resolved)
}

/**
 * Categorias disponíveis na app
 */
enum class Category(val value: String, @param:StringRes val label: Int) {
    // o primeiro valor tem de ser igual ao que a API guarda
    PUBLIC_ROAD("Via Pública", R.string.category_road),
    LIGHTING("Iluminação", R.string.category_lighting),
    WASTE("Lixo", R.string.category_waste)
}
