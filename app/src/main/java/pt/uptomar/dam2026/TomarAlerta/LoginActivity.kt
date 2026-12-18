package pt.uptomar.dam2026.TomarAlerta

import android.content.Intent
import android.os.Bundle
import android.view.View
import androidx.annotation.StringRes
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import pt.uptomar.dam2026.TomarAlerta.databinding.ActivityLoginBinding
import java.io.IOException

/**
 * classe que permite ao utilizador fazer login com email e palavra-passe
 * e mudar o idioma de portugues para ingles pelo butao de traduçao
 */
class LoginActivity : AppCompatActivity() {

    private lateinit var binding: ActivityLoginBinding
    private lateinit var biometrics: Biometrics

    override fun onCreate(savedInstanceState: Bundle?){
        super.onCreate(savedInstanceState)

        // Se já houver uma sessão guardada, não é preciso voltar a fazer login,
        // a não ser que o utilizador queira confirmar a impressão digital
        val session = Session(this)
        if (session.isLoggedIn() && !session.biometricsEnabled) {
            openMain()
            return
        }

        // liga o layout activity_login.xml a esta classe
        binding = ActivityLoginBinding.inflate(layoutInflater)

        setContentView(binding.root)

        /*
         * Ações dos botões do ecrã de login
         */
        binding.btnLogin.setOnClickListener {
            doLogin()
        }

        binding.btnRegister.setOnClickListener {
            startActivity(Intent(this, RegisterActivity::class.java))
        }

        binding.btnTranslate.setOnClickListener {
            showLanguageDialog()
        }

        // prepara a impressão digital (tem de ser no onCreate)
        biometrics = Biometrics(
            this,
            onSuccess = {
                Session.unlocked = true
                openMain()
            },
            onError = { message ->
                binding.txtError.text = message
                binding.txtError.visibility = View.VISIBLE
            }
        )

        // Há uma sessão guardada, mas protegida pela impressão digital
        if (session.isLoggedIn() && Biometrics.isAvailable(this)) {
            binding.btnBiometric.visibility = View.VISIBLE
            binding.btnBiometric.setOnClickListener { requestBiometrics() }
            // pedir logo ao abrir, mas não outra vez se o ecrã rodar
            if (savedInstanceState == null) requestBiometrics()
        }
    }

    /**
     * Pede a impressão digital; em alternativa, o utilizador pode usar a palavra-passe
     */
    private fun requestBiometrics() {
        biometrics.request(R.string.biometric_unlock, R.string.biometric_use_password)
    }

    /**
     * Lê o email e a palavra-passe introduzidos e valida se estão preenchidos.
     *      Se algum campo estiver vazio, mostra uma mensagem de erro.
     *      Caso contrário, mostra o indicador de carregamento e inicia o login.
     */
    fun doLogin() {
        val email = binding.editEmail.text.toString().trim()
        val password = binding.editPassword.text.toString()

        if (email.isEmpty() || password.isEmpty()){
            showLoginError(R.string.login_empty_emailOrPassword)
        } else {
            showLoading()
            attemptLogin(email, password)
        }
    }

    /**
     *  Mostra a mensagem de erro indicada
     */
    private fun showLoginError(@StringRes message: Int) {
        binding.txtError.text = getString(message)
        binding.txtError.visibility = View.VISIBLE
    }

    /**
     * Mostra a barra de progresso e esconde qualquer mensagem de erro anterior
     */
    private fun showLoading() {
        //alterar o estado da progressbar para visivel
        binding.progressBar.visibility = View.VISIBLE
        binding.txtError.visibility = View.GONE
        // impedir que o utilizador envie o mesmo pedido várias vezes
        binding.btnLogin.isEnabled = false
    }

    /**
     * Esconder a barra de progresso
     */
    private fun hideLoading() {
        //alterar o estado da progressbar para invisivel
        binding.progressBar.visibility = View.GONE
        binding.btnLogin.isEnabled = true
    }


    /**
     * Envia as credenciais para a API.
     *      Se forem aceites, guarda a sessão e abre o ecrã principal.
     *      Caso contrário, mostra o erro correspondente.
     */
    private fun attemptLogin(email: String, password: String) {
        // a corrotina evita bloquear o ecrã enquanto espera pela resposta
        lifecycleScope.launch {
            try {
                val response = ApiClient.api.login(LoginRequest(email, password))
                val session = response.body()

                if (response.isSuccessful && session != null) {
                    Session(this@LoginActivity).save(session, email)
                    openMain()
                } else if (response.code() == 401) {
                    showLoginError(R.string.login_invalid_credentials)
                } else {
                    showLoginError(R.string.login_error)
                }
            } catch (e: IOException) {
                // sem internet, ou o servidor não respondeu a tempo
                showLoginError(R.string.login_server_error)
            } finally {
                hideLoading()
            }
        }
    }

    /**
     * Abre o ecrã principal e fecha o login, para o botão "voltar" não regressar a ele
     */
    private fun openMain() {
        startActivity(Intent(this, MainActivity::class.java))
        finish()
    }

    /**
     * Abre uma janela com os idiomas portugues e ingles
     */
    private fun showLanguageDialog() {
        val languages = arrayOf("Português", "English")
        val codes = arrayOf("pt", "en")

        // definir a predefinicao para pt
        val current = AppCompatDelegate.getApplicationLocales()[0]?.language ?: "pt"
        // posição do idioma atual na lista, para aparecer selecionado
        val checked = codes.indexOf(current).coerceAtLeast(0)

        AlertDialog.Builder(this)
            .setTitle(R.string.login_translate)
            .setSingleChoiceItems(languages, checked) { dialog, which ->
                /*
                 * Muda o idioma de toda a app.
                 * O Android recria os ecrãs com os textos no novo idioma.
                 */
                AppCompatDelegate.setApplicationLocales(
                    LocaleListCompat.forLanguageTags(codes[which])
                )
                dialog.dismiss()
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }
}
