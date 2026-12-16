package pt.uptomar.dam2026.TomarAlerta

import android.content.Intent
import android.os.Bundle
import android.util.Patterns
import androidx.annotation.StringRes
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.isVisible
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import pt.uptomar.dam2026.TomarAlerta.databinding.ActivityRegistoBinding
import java.io.IOException

/**
 * Ecrã onde um novo utilizador cria a sua conta
 */
class RegistoActivity : AppCompatActivity() {

    private lateinit var binding: ActivityRegistoBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityRegistoBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.btnCreate.setOnClickListener { doRegisto() }
        binding.btnBack.setOnClickListener { finish() }
    }

    /**
     * Lê os dados introduzidos e só os envia para a API se forem válidos
     */
    private fun doRegisto() {
        val nome = binding.editName.text.toString().trim()
        val email = binding.editEmail.text.toString().trim()
        val password = binding.editPassword.text.toString()
        val confirmacao = binding.editConfirm.text.toString()

        val erro = validar(nome, email, password, confirmacao)
        if (erro != null) {
            showError(erro)
        } else {
            attemptRegisto(RegistoRequest(nome, email, password))
        }
    }

    /**
     * Devolve a mensagem do primeiro erro encontrado, ou null se estiver tudo certo.
     *      As regras da palavra-passe são as mesmas da API.
     */
    @StringRes
    private fun validar(nome: String, email: String, password: String, confirmacao: String): Int? =
        when {
            nome.isEmpty() || email.isEmpty() || password.isBlank() || confirmacao.isEmpty() ->
                R.string.register_empty_fields
            !Patterns.EMAIL_ADDRESS.matcher(email).matches() -> R.string.register_invalid_email
            password.length < 8 -> R.string.register_short_password
            // a API aceita no máximo 72 bytes (as letras com acento ocupam 2)
            password.toByteArray().size > 72 -> R.string.register_long_password
            password != confirmacao -> R.string.register_password_mismatch
            else -> null
        }

    /**
     * Pede à API para criar a conta.
     *      Se for criada, guarda a sessão e entra logo na app.
     */
    private fun attemptRegisto(dados: RegistoRequest) {
        setLoading(true)
        lifecycleScope.launch {
            try {
                val resposta = ApiClient.api.registar(dados)
                val sessao = resposta.body()

                if (resposta.isSuccessful && sessao != null) {
                    Sessao(this@RegistoActivity).guardar(sessao)
                    openMain()
                } else if (resposta.code() == 400) {
                    // os dados já foram validados, por isso resta o email repetido
                    showError(R.string.register_email_exists)
                } else {
                    showError(R.string.register_error)
                }
            } catch (e: IOException) {
                // sem internet, ou o servidor não respondeu a tempo
                showError(R.string.login_server_error)
            } finally {
                setLoading(false)
            }
        }
    }

    private fun showError(@StringRes mensagem: Int) {
        binding.txtError.setText(mensagem)
        binding.txtError.isVisible = true
    }

    /**
     * Mostra ou esconde a barra de progresso e impede o envio repetido do pedido
     */
    private fun setLoading(aCarregar: Boolean) {
        binding.progressBar.isVisible = aCarregar
        binding.btnCreate.isEnabled = !aCarregar
        if (aCarregar) binding.txtError.isVisible = false
    }

    /**
     * Abre o ecrã principal e fecha o registo e o login, para o botão "voltar" não regressar a eles
     */
    private fun openMain() {
        val intent = Intent(this, MainActivity::class.java)
        intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        startActivity(intent)
    }
}
