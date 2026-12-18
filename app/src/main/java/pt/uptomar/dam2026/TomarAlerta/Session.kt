package pt.uptomar.dam2026.TomarAlerta

import android.content.Context
import android.util.Base64
import androidx.core.content.edit
import com.google.gson.JsonParser

/**
 * Guarda no telemóvel os dados da sessão, para o utilizador não ter de
 * fazer login sempre que abre a app
 */
class Session(context: Context) {

    private val prefs = context.getSharedPreferences("session", Context.MODE_PRIVATE)
    // ficheiro separado para as publicações do utilizador
    private val ownAlerts = context.getSharedPreferences("own_alerts", Context.MODE_PRIVATE)

    // O token identifica o utilizador nos pedidos à API
    val token: String? get() = prefs.getString("token", null)
    val authorization: String get() = "Bearer $token" // cabeçalho que a API espera receber
    val name: String get() = prefs.getString("name", null).orEmpty()
    val isAdmin: Boolean get() = prefs.getString("role", null) == "admin"

    val email: String? get() = prefs.getString("email", null)

    /**
     * Todos os valores que identificam o utilizador: os dados do token (id, email...) e o email do login
     */
    val userIdentifiers: Set<String>
        get() = buildSet {
            email?.let { add(it) }
            try {
                /*
                 * Um token JWT tem 3 partes separadas por pontos:
                 * cabeçalho, dados e assinatura. Só interessa a parte do meio.
                 */
                val payload = token?.split(".")?.getOrNull(1) ?: return@buildSet
                val json = String(Base64.decode(payload, Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP))
                // datas de validade e o papel do utilizador não o identificam
                val ignored = setOf("iat", "exp", "nbf", "iss", "aud", "role", "nome", "name")
                JsonParser.parseString(json).asJsonObject.entrySet()
                    .filter { it.key !in ignored && it.value.isJsonPrimitive }
                    .forEach { add(it.value.asString) }
            } catch (e: Exception) {
                // token num formato inesperado: fica só o email
            }
        }

    /**
     * Ocorrências publicadas neste telemóvel pelo utilizador atual.
     *      Ficam num ficheiro à parte, para não se perderem ao terminar a sessão.
     */
    fun isOwnAlert(id: String): Boolean =
        email?.let { ownAlerts.getStringSet(it, null)?.contains(id) } ?: false

    fun addOwnAlert(id: String) {
        val key = email ?: return
        // junta o novo id aos que já estavam guardados
        val ids = ownAlerts.getStringSet(key, null).orEmpty() + id
        ownAlerts.edit { putStringSet(key, ids) }
    }

    // Indica se a app deve pedir a impressão digital ao abrir
    var biometricsEnabled: Boolean
        get() = prefs.getBoolean("biometrics", false)
        set(enabled) = prefs.edit { putBoolean("biometrics", enabled) }

    // Indica se o utilizador já escolheu se quer usar a impressão digital
    val biometricsChosen: Boolean get() = prefs.contains("biometrics")

    /**
     * Indica se ainda é preciso confirmar a impressão digital para usar a sessão guardada
     */
    fun isLocked(): Boolean = biometricsEnabled && !unlocked

    // há sessão se existir um token guardado
    fun isLoggedIn(): Boolean = token != null

    /*
     * Guarda os dados devolvidos pela API
     * depois do login ou do registo
     */
    fun save(data: SessionResponse, email: String) {
        prefs.edit {
            putString("email", email)
            putString("token", data.token)
            putString("name", data.name)
            putString("role", data.role)
        }
        unlocked = true
    }

    /*
     * Apaga os dados da sessão.
     * As publicações guardadas em "own_alerts" mantêm-se.
     */
    fun logout() {
        prefs.edit { clear() }
        unlocked = false
    }

    companion object {
        // Só existe em memória: quando a app é fechada, volta a ficar bloqueada
        var unlocked = false
    }
}
