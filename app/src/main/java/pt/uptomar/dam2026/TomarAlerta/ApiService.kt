package pt.uptomar.dam2026.TomarAlerta

import com.google.gson.annotations.SerializedName
import okhttp3.OkHttpClient
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.Query
import java.util.concurrent.TimeUnit

/**
 * Dados enviados à API para fazer login
 */
data class LoginRequest(val email: String, val password: String)

/**
 * Dados enviados à API para criar uma conta
 */
data class RegistoRequest(val nome: String, val email: String, val password: String)

/**
 * Dados devolvidos pela API quando o login ou o registo são aceites
 */
data class SessaoResponse(
    @SerializedName("access_token") val token: String,
    val nome: String,
    val role: String
)

/**
 * Dados enviados à API para publicar uma ocorrência.
 *      O autor não é enviado: a API descobre-o através do token.
 */
data class AlertaRequest(
    val titulo: String,
    val descricao: String,
    val categoria: String,
    val latitude: Double,
    val longitude: Double,
    val morada: String,
    val fotoBase64: String
)

/**
 * Pedidos que a app pode fazer à API
 */
interface ApiService {
    @POST("login")
    suspend fun login(@Body dados: LoginRequest): Response<SessaoResponse>

    @POST("registo")
    suspend fun registar(@Body dados: RegistoRequest): Response<SessaoResponse>

    // Os filtros com valor null não são enviados
    @GET("alertas")
    suspend fun listarAlertas(
        @Header("Authorization") autorizacao: String,
        @Query("estado") estado: String?,
        @Query("categoria") categoria: String?
    ): Response<List<Alerta>>

    @POST("alertas")
    suspend fun criarAlerta(
        @Header("Authorization") autorizacao: String,
        @Body dados: AlertaRequest
    ): Response<Alerta>
}

/**
 * Ligação única à API, partilhada por toda a app
 */
object ApiClient {
    private const val BASE_URL = "https://tomar-alerta-api.onrender.com/"

    // A API adormece quando não é usada e pode demorar cerca de 1 minuto a responder
    private const val TIMEOUT_SEGUNDOS = 90L

    private val http = OkHttpClient.Builder()
        .connectTimeout(TIMEOUT_SEGUNDOS, TimeUnit.SECONDS)
        .readTimeout(TIMEOUT_SEGUNDOS, TimeUnit.SECONDS)
        .writeTimeout(TIMEOUT_SEGUNDOS, TimeUnit.SECONDS)
        .build()

    val api: ApiService = Retrofit.Builder()
        .baseUrl(BASE_URL)
        .client(http)
        .addConverterFactory(GsonConverterFactory.create())
        .build()
        .create(ApiService::class.java)
}
