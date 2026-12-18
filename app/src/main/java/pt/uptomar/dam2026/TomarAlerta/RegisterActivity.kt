package pt.uptomar.dam2026.TomarAlerta

import android.content.Intent
import android.os.Bundle
import android.util.Patterns
import androidx.annotation.StringRes
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.isVisible
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import pt.uptomar.dam2026.TomarAlerta.databinding.ActivityRegisterBinding
import java.io.IOException

/**
 * Ecrã onde um novo utilizador cria a sua conta
 */
class RegisterActivity : AppCompatActivity() {

    private lateinit var binding: ActivityRegisterBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityRegisterBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // botões do ecrã: criar a conta ou voltar ao login
        binding.btnCreate.setOnClickListener { doRegister() }
        binding.btnBack.setOnClickListener { finish() }
    }

    /**
     * Lê os dados introduzidos e só os envia para a API se forem válidos
     */
    private fun doRegister() {
        val name = binding.editName.text.toString().trim()
        val email = binding.editEmail.text.toString().trim()
        val password = binding.editPassword.text.toString()
        val confirmation = binding.editConfirm.text.toString()

        val error = validate(name, email, password, confirmation)
        if (error != null) {
            showError(error)
        } else {
            attemptRegister(RegisterRequest(name, email, password))
        }
    }

    /**
     * Devolve a mensagem do primeiro erro encontrado, ou null se estiver tudo certo.
     *      As regras da palavra-passe são as mesmas da API.
     */
    @StringRes
    private fun validate(name: String, email: String, password: String, confirmation: String): Int? =
        when {
            name.isEmpty() || email.isEmpty() || password.isBlank() || confirmation.isEmpty() ->
                R.string.register_empty_fields
            // verifica se o email tem um formato válido (ex: nome@dominio.pt)
            !Patterns.EMAIL_ADDRESS.matcher(email).matches() -> R.string.register_invalid_email
            password.length < 8 -> R.string.register_short_password
            // a API aceita no máximo 72 bytes (as letras com acento ocupam 2)
            password.toByteArray().size > 72 -> R.string.register_long_password
            password != confirmation -> R.string.register_password_mismatch
            else -> null
        }

    /**
     * Pede à API para criar a conta.
     *      Se for criada, guarda a sessão e entra logo na app.
     */
    private fun attemptRegister(data: RegisterRequest) {
        setLoading(true)
        lifecycleScope.launch {
            try {
                val response = ApiClient.api.register(data)
                val session = response.body()

                if (response.isSuccessful && session != null) {
                    Session(this@RegisterActivity).save(session, data.email)
                    openMain()
                } else if (response.code() == 400) {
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

    /*
     * Mostra a mensagem de erro indicada por baixo do formulário
     */
    private fun showError(@StringRes message: Int) {
        binding.txtError.setText(message)
        binding.txtError.isVisible = true
    }

    /**
     * Mostra ou esconde a barra de progresso e impede o envio repetido do pedido
     */
    private fun setLoading(loading: Boolean) {
        binding.progressBar.isVisible = loading
        binding.btnCreate.isEnabled = !loading
        if (loading) binding.txtError.isVisible = false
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
