package pt.uptomar.dam2026.TomarAlerta

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import pt.uptomar.dam2026.TomarAlerta.databinding.ActivityMainBinding

/**
 * Ecrã principal, mostrado depois do login
 */
class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var sessao: Sessao
    private lateinit var biometria: Biometria

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        sessao = Sessao(this)

        // O Android pode reabrir este ecrã sem passar pelo login, por isso confirma-se aqui também
        if (!sessao.estaIniciada() || sessao.estaBloqueada()) {
            openLogin()
            return
        }

        enableEdgeToEdge()
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        ViewCompat.setOnApplyWindowInsetsListener(binding.main) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        binding.txtWelcome.text = getString(R.string.main_welcome, sessao.nome)

        binding.btnLogout.setOnClickListener {
            sessao.terminar()
            openLogin()
        }

        setupBiometria()
    }

    /**
     * Prepara a opção de abrir a app com a impressão digital.
     *      Só aparece se o telemóvel tiver alguma impressão digital registada.
     */
    private fun setupBiometria() {
        biometria = Biometria(
            this,
            onSucesso = { guardarEscolha(true) },
            onErro = { mensagem -> Toast.makeText(this, mensagem, Toast.LENGTH_LONG).show() }
        )
        if (!Biometria.disponivel(this)) return

        binding.switchBiometric.isVisible = true
        binding.switchBiometric.isChecked = sessao.biometriaAtiva
        binding.switchBiometric.setOnClickListener {
            if (binding.switchBiometric.isChecked) {
                // só fica ligado depois de a impressão digital ser confirmada
                binding.switchBiometric.isChecked = false
                confirmarBiometria()
            } else {
                guardarEscolha(false)
            }
        }

        // Perguntar só uma vez, depois do login
        if (!sessao.biometriaEscolhida) {
            AlertDialog.Builder(this)
                .setTitle(R.string.biometric_option)
                .setMessage(R.string.biometric_question)
                .setPositiveButton(R.string.biometric_yes) { _, _ -> confirmarBiometria() }
                .setNegativeButton(R.string.biometric_no) { _, _ -> guardarEscolha(false) }
                .setCancelable(false)
                .show()
        }
    }

    private fun confirmarBiometria() {
        biometria.pedir(R.string.biometric_confirm, android.R.string.cancel)
    }

    private fun guardarEscolha(ativa: Boolean) {
        sessao.biometriaAtiva = ativa
        Sessao.desbloqueada = true // o utilizador já está dentro da app
        binding.switchBiometric.isChecked = ativa
    }

    private fun openLogin() {
        startActivity(Intent(this, LoginActivity::class.java))
        finish()
    }
}
