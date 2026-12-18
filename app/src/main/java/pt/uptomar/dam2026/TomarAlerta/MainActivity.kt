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
    private lateinit var session: Session
    private lateinit var biometrics: Biometrics
    private lateinit var biometricsOption: MenuItem

    // adapter da lista; tocar numa ocorrência abre o detalhe
    private val adapter = AlertAdapter { alert -> openDetail(alert) }

    // Pedido em curso, para o cancelar se o utilizador mudar de filtro entretanto
    private var loadJob: Job? = null

    // Abre o ecrã de nova ocorrência e atualiza a lista se alguma for publicada
    private val newReportLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            if (result.resultCode == RESULT_OK) loadAlerts()
        }

    // Abre o detalhe de uma ocorrência e atualiza a lista se ela for apagada
    private val detailLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            if (result.resultCode == RESULT_OK) loadAlerts()
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        session = Session(this)

        // O Android pode reabrir este ecrã sem passar pelo login, por isso confirma-se aqui também
        if (!session.isLoggedIn() || session.isLocked()) {
            openLogin()
            return
        }

        enableEdgeToEdge()
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        /*
         * Deixa espaço para a barra de estado e a barra de navegação,
         * para o conteúdo não ficar por baixo delas
         */
        ViewCompat.setOnApplyWindowInsetsListener(binding.main) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        binding.listAlerts.adapter = adapter
        binding.btnRetry.setOnClickListener { loadAlerts() }
        binding.btnNew.setOnClickListener {
            newReportLauncher.launch(Intent(this, NewReportActivity::class.java))
        }

        setupMenu()
        setupBiometrics()

        // A primeira opção de cada filtro mostra tudo. Ao serem criados, os filtros
        // avisam que têm uma opção escolhida, e é isso que carrega a lista ao abrir o ecrã
        setupFilter(binding.spinnerStatus, R.string.filter_all_statuses, Status.entries.map { it.label })
        setupFilter(binding.spinnerCategory, R.string.filter_all_categories, Category.entries.map { it.label })
    }

    /*
     * Prepara a barra do topo: mensagem de boas-vindas e opções do menu
     */
    private fun setupMenu() {
        binding.toolbar.subtitle = getString(R.string.main_welcome, session.name)
        binding.toolbar.inflateMenu(R.menu.menu_main)
        biometricsOption = binding.toolbar.menu.findItem(R.id.action_biometric)

        binding.toolbar.setOnMenuItemClickListener { item ->
            when (item.itemId) {
                R.id.action_refresh -> loadAlerts()
                // só fica ligado depois de a impressão digital ser confirmada
                R.id.action_biometric -> if (item.isChecked) saveChoice(false) else confirmBiometrics()
                R.id.action_logout -> {
                    session.logout()
                    openLogin()
                }
            }
            true
        }
    }

    /**
     * Preenche um filtro e volta a carregar a lista quando a opção escolhida mudar
     */
    private fun setupFilter(spinner: Spinner, @StringRes allLabel: Int, labels: List<Int>) {
        val options = (listOf(allLabel) + labels).map { getString(it) }
        spinner.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_item, options).apply {
            setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        }
        spinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                loadAlerts()
            }

            override fun onNothingSelected(parent: AdapterView<*>?) = Unit
        }
    }

    /**
     * Pede à API as ocorrências que correspondem aos filtros escolhidos
     */
    private fun loadAlerts() {
        // a posição 0 é "todos"; nesse caso o valor é null e o filtro não é enviado
        val status = Status.entries.getOrNull(binding.spinnerStatus.selectedItemPosition - 1)
        val category = Category.entries.getOrNull(binding.spinnerCategory.selectedItemPosition - 1)

        // cancela o pedido anterior e mostra o indicador de carregamento
        loadJob?.cancel()
        binding.progressBar.isVisible = true
        binding.listAlerts.isVisible = false
        binding.txtMessage.isVisible = false
        binding.btnRetry.isVisible = false

        loadJob = lifecycleScope.launch {
            try {
                val response = ApiClient.api.listAlerts(
                    session.authorization, status?.value, category?.value
                )
                val alerts = response.body()

                if (response.isSuccessful && alerts != null) {
                    showAlerts(alerts)
                } else if (response.code() == 401) {
                    onSessionExpired()
                } else {
                    showError(R.string.list_error)
                }
            } catch (e: IOException) {
                // sem internet, ou o servidor não respondeu a tempo
                showError(R.string.login_server_error)
            }
        }
    }

    /*
     * Mostra a lista recebida da API,
     * ou uma mensagem se não houver ocorrências
     */
    private fun showAlerts(alerts: List<Alert>) {
        binding.progressBar.isVisible = false
        adapter.submitList(alerts)
        binding.listAlerts.isVisible = alerts.isNotEmpty()
        binding.txtMessage.setText(R.string.list_empty)
        binding.txtMessage.isVisible = alerts.isEmpty()
    }

    /*
     * Mostra o erro e o botão para tentar outra vez
     */
    private fun showError(@StringRes message: Int) {
        binding.progressBar.isVisible = false
        binding.txtMessage.setText(message)
        binding.txtMessage.isVisible = true
        binding.btnRetry.isVisible = true
    }

    /**
     * O token só é válido durante 7 dias; depois disso é preciso fazer login outra vez
     */
    private fun onSessionExpired() {
        Toast.makeText(this, R.string.session_expired, Toast.LENGTH_LONG).show()
        session.logout()
        openLogin()
    }

    /**
     * Prepara a opção de abrir a app com a impressão digital.
     *      Só aparece se o telemóvel tiver alguma impressão digital registada.
     */
    private fun setupBiometrics() {
        biometrics = Biometrics(
            this,
            onSuccess = { saveChoice(true) },
            onError = { message -> Toast.makeText(this, message, Toast.LENGTH_LONG).show() }
        )
        if (!Biometrics.isAvailable(this)) return

        biometricsOption.isVisible = true
        biometricsOption.isChecked = session.biometricsEnabled

        // Perguntar só uma vez, depois do login
        if (!session.biometricsChosen) {
            AlertDialog.Builder(this)
                .setTitle(R.string.biometric_option)
                .setMessage(R.string.biometric_question)
                .setPositiveButton(R.string.biometric_yes) { _, _ -> confirmBiometrics() }
                .setNegativeButton(R.string.biometric_no) { _, _ -> saveChoice(false) }
                .setCancelable(false)
                .show()
        }
    }

    // pede a impressão digital antes de ativar a opção
    private fun confirmBiometrics() {
        biometrics.request(R.string.biometric_confirm, android.R.string.cancel)
    }

    // guarda se o utilizador quer ou não usar a impressão digital
    private fun saveChoice(enabled: Boolean) {
        session.biometricsEnabled = enabled
        Session.unlocked = true // o utilizador já está dentro da app
        biometricsOption.isChecked = enabled
    }

    /*
     * Abre o ecrã com a publicação completa.
     * Só é enviado o id; o resto é pedido à API nesse ecrã.
     */
    private fun openDetail(alert: Alert) {
        detailLauncher.launch(
            Intent(this, AlertDetailActivity::class.java)
                .putExtra(AlertDetailActivity.EXTRA_ID, alert.id)
        )
    }

    // volta ao login e fecha este ecrã
    private fun openLogin() {
        startActivity(Intent(this, LoginActivity::class.java))
        finish()
    }
}
