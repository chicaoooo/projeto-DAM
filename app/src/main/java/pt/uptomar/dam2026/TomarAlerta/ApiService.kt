package pt.uptomar.dam2026.TomarAlerta

import com.google.gson.annotations.SerializedName
import okhttp3.OkHttpClient
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.Body
import retrofit2.http.POST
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
 * Pedidos que a app pode fazer à API
 */
interface ApiService {
    @POST("login")
    suspend fun login(@Body dados: LoginRequest): Response<SessaoResponse>

    @POST("registo")
    suspend fun registar(@Body dados: RegistoRequest): Response<SessaoResponse>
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
        .build()

    val api: ApiService = Retrofit.Builder()
        .baseUrl(BASE_URL)
        .client(http)
        .addConverterFactory(GsonConverterFactory.create())
        .build()
        .create(ApiService::class.java)
}
