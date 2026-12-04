package pt.uptomar.dam2026.TomarAlerta

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import pt.uptomar.dam2026.TomarAlerta.databinding.ActivityLoginBinding

/**
 * classe que permite ao utilizador fazer login com email e palavra-passe
 * e mudar o idioma de portugues para ingles pelo butao de traduçao
 */
class LoginActivity : AppCompatActivity() {

    private lateinit var binding: ActivityLoginBinding

    override fun onCreate(savedInstanceState: Bundle?){
        super.onCreate(savedInstanceState)
        binding = ActivityLoginBinding.inflate(layoutInflater)

        setContentView(binding.root)

        binding.btnLogin.setOnClickListener {
            doLogin()
        }

        binding.btnTranslate.setOnClickListener {
            showLanguageDialog()
        }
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
            showLoginError()
        } else {
            showLoading()
            attemptLogin(email, password)
        }
    }

    /**
     *  Mostra a mensagem de erro de login
     */
    private fun showLoginError() {
        binding.txtError.text = getString(R.string.login_error)
        binding.txtError.visibility = View.VISIBLE
    }

    /**
     * Mostra a barra de progresso e esconde qualquer mensagem de erro anterior
     */
    private fun showLoading() {
        //alterar o estado da progressbar para visivel
        binding.progressBar.visibility = View.VISIBLE
        binding.txtError.visibility = View.GONE
    }

    /**
     * Esconder a barra de progresso
     */
    private fun hideLoading() {
        //alterar o estado da progressbar para invisivel
        binding.progressBar.visibility = View.GONE
    }


    /**
     * Fazer login com as credenciais para a API para autenticar o utilizador.
     */
    private fun attemptLogin(email: String, password: String) {
        //comunicar com a API para fazer o login
        // hideLoading()
    }

    /**
     * Abre uma janela com os idiomas portugues e ingles
     */
    private fun showLanguageDialog() {
        val languages = arrayOf("Português", "English")
        val codes = arrayOf("pt", "en")

        // definir a predefinicao para pt
        val current = AppCompatDelegate.getApplicationLocales()[0]?.language ?: "pt"
        val checked = codes.indexOf(current).coerceAtLeast(0)

        AlertDialog.Builder(this)
            .setTitle(R.string.login_translate)
            .setSingleChoiceItems(languages, checked) { dialog, which ->
                AppCompatDelegate.setApplicationLocales(
                    LocaleListCompat.forLanguageTags(codes[which])
                )
                dialog.dismiss()
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }
}
