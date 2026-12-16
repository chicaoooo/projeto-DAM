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
    val nome: String get() = prefs.getString("nome", null).orEmpty()
    val isAdmin: Boolean get() = prefs.getString("role", null) == "admin"

    fun estaIniciada(): Boolean = token != null

    fun guardar(dados: SessaoResponse) = prefs.edit {
        putString("token", dados.token)
        putString("nome", dados.nome)
        putString("role", dados.role)
    }

    fun terminar() = prefs.edit { clear() }
}
