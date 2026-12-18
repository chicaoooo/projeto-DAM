package pt.uptomar.dam2026.TomarAlerta

import com.google.gson.JsonObject
import com.google.gson.annotations.SerializedName
import okhttp3.OkHttpClient
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query
import java.util.concurrent.TimeUnit

/**
 * Dados enviados à API para fazer login
 */
data class LoginRequest(val email: String, val password: String)

/**
 * Dados enviados à API para criar uma conta
 */
data class RegisterRequest(@SerializedName("nome") val name: String, val email: String, val password: String)

/**
 * Dados devolvidos pela API quando o login ou o registo são aceites
 */
data class SessionResponse(
    @SerializedName("access_token") val token: String,
    @SerializedName("nome") val name: String,
    val role: String
)

/**
 * Dados enviados à API para publicar uma ocorrência.
 *      O autor não é enviado: a API descobre-o através do token.
 */
data class AlertRequest(
    @SerializedName("titulo") val title: String,
    @SerializedName("descricao") val description: String,
    @SerializedName("categoria") val category: String,
    // coordenadas obtidas pelo GPS
    val latitude: Double,
    val longitude: Double,
    @SerializedName("morada") val address: String,
    @SerializedName("fotoBase64") val photoBase64: String
)

/**
 * Pedidos que a app pode fazer à API
 */
interface ApiService {
    /*
     * Cada função corresponde a uma rota da API.
     * "suspend" permite chamá-las dentro de uma corrotina sem bloquear o ecrã.
     */
    @POST("login")
    suspend fun login(@Body data: LoginRequest): Response<SessionResponse>

    // cria uma conta nova e devolve logo a sessão
    @POST("registo")
    suspend fun register(@Body data: RegisterRequest): Response<SessionResponse>

    // Os filtros com valor null não são enviados
    @GET("alertas")
    suspend fun listAlerts(
        @Header("Authorization") authorization: String,
        @Query("estado") status: String?,
        @Query("categoria") category: String?
    ): Response<List<Alert>>

    // publica uma nova ocorrência
    @POST("alertas")
    suspend fun createAlert(
        @Header("Authorization") authorization: String,
        @Body data: AlertRequest
    ): Response<Alert>

    // Detalhe de uma ocorrência, já com a fotografia (em JSON, para se poder procurar o autor)
    @GET("alertas/{id}")
    suspend fun getAlert(
        @Header("Authorization") authorization: String,
        @Path("id") id: String
    ): Response<JsonObject>

    // A API só deixa apagar ao autor da ocorrência
    @DELETE("alertas/{id}")
    suspend fun deleteAlert(
        @Header("Authorization") authorization: String,
        @Path("id") id: String
    ): Response<Unit>
}

/**
 * Ligação única à API, partilhada por toda a app
 */
object ApiClient {
    private const val BASE_URL = "https://tomar-alerta-api.onrender.com/"

    // A API adormece quando não é usada e pode demorar cerca de 1 minuto a responder
    private const val TIMEOUT_SECONDS = 90L

    /*
     * Cliente HTTP com tempos de espera maiores do que o normal
     */
    private val http = OkHttpClient.Builder()
        .connectTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
        .readTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
        .writeTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
        .build()

    /*
     * O Retrofit cria a implementação da interface ApiService.
     * O Gson converte o JSON em objetos Kotlin e vice-versa.
     */
    val api: ApiService = Retrofit.Builder()
        .baseUrl(BASE_URL)
        .client(http)
        .addConverterFactory(GsonConverterFactory.create())
        .build()
        .create(ApiService::class.java)
}
