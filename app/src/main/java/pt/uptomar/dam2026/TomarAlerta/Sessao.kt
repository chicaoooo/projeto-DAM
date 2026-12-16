package pt.uptomar.dam2026.TomarAlerta

import android.content.Context
import androidx.core.content.edit

/**
 * Guarda no telemóvel os dados da sessão, para o utilizador não ter de
 * fazer login sempre que abre a app
 */
class Sessao(context: Context) {

    private val prefs = context.getSharedPreferences("sessao", Context.MODE_PRIVATE)

    // O token identifica o utilizador nos pedidos à API
    val token: String? get() = prefs.getString("token", null)
    val autorizacao: String get() = "Bearer $token" // cabeçalho que a API espera receber
    val nome: String get() = prefs.getString("nome", null).orEmpty()
    val isAdmin: Boolean get() = prefs.getString("role", null) == "admin"

    // Indica se a app deve pedir a impressão digital ao abrir
    var biometriaAtiva: Boolean
        get() = prefs.getBoolean("biometria", false)
        set(ativa) = prefs.edit { putBoolean("biometria", ativa) }

    // Indica se o utilizador já escolheu se quer usar a impressão digital
    val biometriaEscolhida: Boolean get() = prefs.contains("biometria")

    /**
     * Indica se ainda é preciso confirmar a impressão digital para usar a sessão guardada
     */
    fun estaBloqueada(): Boolean = biometriaAtiva && !desbloqueada

    fun estaIniciada(): Boolean = token != null

    fun guardar(dados: SessaoResponse) {
        prefs.edit {
            putString("token", dados.token)
            putString("nome", dados.nome)
            putString("role", dados.role)
        }
        desbloqueada = true
    }

    fun terminar() {
        prefs.edit { clear() }
        desbloqueada = false
    }

    companion object {
        // Só existe em memória: quando a app é fechada, volta a ficar bloqueada
        var desbloqueada = false
    }
}
