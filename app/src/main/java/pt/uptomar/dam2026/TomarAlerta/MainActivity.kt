package pt.uptomar.dam2026.TomarAlerta

import android.content.Intent
import android.os.Bundle
import android.view.MenuItem
import android.view.View
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Spinner
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import pt.uptomar.dam2026.TomarAlerta.databinding.ActivityMainBinding
import java.io.IOException

/**
 * Ecrã principal: mostra as ocorrências e permite filtrá-las por estado e categoria
 */
class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var sessao: Sessao
    private lateinit var biometria: Biometria
    private lateinit var opcaoBiometria: MenuItem

    private val adapter = AlertaAdapter()

    // Pedido em curso, para o cancelar se o utilizador mudar de filtro entretanto
    private var pedido: Job? = null

    // Abre o ecrã de nova ocorrência e atualiza a lista se alguma for publicada
    private val novaOcorrencia =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { resultado ->
            if (resultado.resultCode == RESULT_OK) carregarAlertas()
        }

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

        binding.listAlerts.adapter = adapter
        binding.btnRetry.setOnClickListener { carregarAlertas() }
        binding.btnNew.setOnClickListener {
            novaOcorrencia.launch(Intent(this, NovaOcorrenciaActivity::class.java))
        }

        setupMenu()
        setupBiometria()

        // A primeira opção de cada filtro mostra tudo. Ao serem criados, os filtros
        // avisam que têm uma opção escolhida, e é isso que carrega a lista ao abrir o ecrã
        setupFiltro(binding.spinnerStatus, R.string.filter_all_statuses, Estado.entries.map { it.nome })
        setupFiltro(binding.spinnerCategory, R.string.filter_all_categories, Categoria.entries.map { it.nome })
    }

    private fun setupMenu() {
        binding.toolbar.subtitle = getString(R.string.main_welcome, sessao.nome)
        binding.toolbar.inflateMenu(R.menu.menu_main)
        opcaoBiometria = binding.toolbar.menu.findItem(R.id.action_biometric)

        binding.toolbar.setOnMenuItemClickListener { item ->
            when (item.itemId) {
                R.id.action_refresh -> carregarAlertas()
                // só fica ligado depois de a impressão digital ser confirmada
                R.id.action_biometric -> if (item.isChecked) guardarEscolha(false) else confirmarBiometria()
                R.id.action_logout -> {
                    sessao.terminar()
                    openLogin()
                }
            }
            true
        }
    }

    /**
     * Preenche um filtro e volta a carregar a lista quando a opção escolhida mudar
     */
    private fun setupFiltro(spinner: Spinner, @StringRes todos: Int, nomes: List<Int>) {
        val opcoes = (listOf(todos) + nomes).map { getString(it) }
        spinner.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_item, opcoes).apply {
            setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        }
        spinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                carregarAlertas()
            }

            override fun onNothingSelected(parent: AdapterView<*>?) = Unit
        }
    }

    /**
     * Pede à API as ocorrências que correspondem aos filtros escolhidos
     */
    private fun carregarAlertas() {
        // a posição 0 é "todos"; nesse caso o valor é null e o filtro não é enviado
        val estado = Estado.entries.getOrNull(binding.spinnerStatus.selectedItemPosition - 1)
        val categoria = Categoria.entries.getOrNull(binding.spinnerCategory.selectedItemPosition - 1)

        pedido?.cancel()
        binding.progressBar.isVisible = true
        binding.listAlerts.isVisible = false
        binding.txtMessage.isVisible = false
        binding.btnRetry.isVisible = false

        pedido = lifecycleScope.launch {
            try {
                val resposta = ApiClient.api.listarAlertas(
                    sessao.autorizacao, estado?.valor, categoria?.valor
                )
                val alertas = resposta.body()

                if (resposta.isSuccessful && alertas != null) {
                    mostrarAlertas(alertas)
                } else if (resposta.code() == 401) {
                    sessaoExpirada()
                } else {
                    mostrarErro(R.string.list_error)
                }
            } catch (e: IOException) {
                // sem internet, ou o servidor não respondeu a tempo
                mostrarErro(R.string.login_server_error)
            }
        }
    }

    private fun mostrarAlertas(alertas: List<Alerta>) {
        binding.progressBar.isVisible = false
        adapter.submitList(alertas)
        binding.listAlerts.isVisible = alertas.isNotEmpty()
        binding.txtMessage.setText(R.string.list_empty)
        binding.txtMessage.isVisible = alertas.isEmpty()
    }

    private fun mostrarErro(@StringRes mensagem: Int) {
        binding.progressBar.isVisible = false
        binding.txtMessage.setText(mensagem)
        binding.txtMessage.isVisible = true
        binding.btnRetry.isVisible = true
    }

    /**
     * O token só é válido durante 7 dias; depois disso é preciso fazer login outra vez
     */
    private fun sessaoExpirada() {
        Toast.makeText(this, R.string.session_expired, Toast.LENGTH_LONG).show()
        sessao.terminar()
        openLogin()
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

        opcaoBiometria.isVisible = true
        opcaoBiometria.isChecked = sessao.biometriaAtiva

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
        opcaoBiometria.isChecked = ativa
    }

    private fun openLogin() {
        startActivity(Intent(this, LoginActivity::class.java))
        finish()
    }
}
