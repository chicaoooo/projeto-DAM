package pt.uptomar.dam2026.TomarAlerta

import android.content.ActivityNotFoundException
import android.content.Intent
import android.graphics.Bitmap
import android.os.Bundle
import android.widget.ArrayAdapter
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.FileProvider
import androidx.core.view.isVisible
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import pt.uptomar.dam2026.TomarAlerta.databinding.ActivityNovaOcorrenciaBinding
import java.io.File
import java.io.IOException
import java.util.Locale

/**
 * Ecrã onde o utilizador fotografa um problema e publica a ocorrência
 */
class NovaOcorrenciaActivity : AppCompatActivity() {

    private lateinit var binding: ActivityNovaOcorrenciaBinding
    private lateinit var sessao: Sessao

    private var foto: Bitmap? = null
    private var leituraFoto: Job? = null
    private var latitude: Double? = null
    private var longitude: Double? = null

    // A câmara escreve em "captura"; só substitui "foto" se a fotografia for mesmo tirada
    private val pastaFotos by lazy { File(cacheDir, "fotos").apply { mkdirs() } }
    private val ficheiroCaptura by lazy { File(pastaFotos, "captura.jpg") }
    private val ficheiroFoto by lazy { File(pastaFotos, "foto.jpg") }

    private val camara = registerForActivityResult(ActivityResultContracts.TakePicture()) { tirada ->
        if (tirada) {
            ficheiroCaptura.copyTo(ficheiroFoto, overwrite = true)
            mostrarFoto()
        }
    }

    private val pedidoPermissao =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
            if (Localizacao.temPermissao(this)) {
                obterLocalizacao()
            } else {
                binding.txtLocation.setText(R.string.report_location_denied)
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        sessao = Sessao(this)
        if (!sessao.estaIniciada() || sessao.estaBloqueada()) {
            openLogin()
            return
        }

        binding = ActivityNovaOcorrenciaBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.toolbar.setNavigationOnClickListener { finish() }
        binding.btnPhoto.setOnClickListener { abrirCamara() }
        binding.btnLocation.setOnClickListener { pedirLocalizacao() }
        binding.btnPublish.setOnClickListener { publicar() }

        // a primeira opção obriga o utilizador a escolher uma categoria
        val opcoes = listOf(R.string.report_choose_category) + Categoria.entries.map { it.nome }
        binding.spinnerCategory.adapter =
            ArrayAdapter(this, android.R.layout.simple_spinner_item, opcoes.map { getString(it) }).apply {
                setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
            }

        if (savedInstanceState == null) {
            ficheiroFoto.delete() // fotografia de uma ocorrência anterior
            pedirLocalizacao()
        } else {
            // o Android pode fechar este ecrã enquanto a câmara está aberta
            if (ficheiroFoto.exists()) mostrarFoto()
            if (savedInstanceState.containsKey("latitude")) {
                mostrarLocalizacao(
                    savedInstanceState.getDouble("latitude"),
                    savedInstanceState.getDouble("longitude")
                )
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        latitude?.let { outState.putDouble("latitude", it) }
        longitude?.let { outState.putDouble("longitude", it) }
    }

    /**
     * Abre a aplicação de câmara do telemóvel, que guarda a fotografia no ficheiro indicado
     */
    private fun abrirCamara() {
        val uri = FileProvider.getUriForFile(this, "$packageName.fileprovider", ficheiroCaptura)
        try {
            camara.launch(uri)
        } catch (e: ActivityNotFoundException) {
            showError(R.string.report_no_camera)
        }
    }

    private fun mostrarFoto() {
        leituraFoto?.cancel() // se houver uma fotografia mais recente, a anterior já não interessa
        leituraFoto = lifecycleScope.launch {
            // ler a imagem demora, por isso é feito fora da thread do ecrã
            foto = withContext(Dispatchers.IO) { Foto.carregar(ficheiroFoto) }
            binding.imgPhoto.setImageBitmap(foto)
            binding.imgPhoto.isVisible = foto != null
            if (foto != null) binding.btnPhoto.setText(R.string.report_retake_photo)
        }
    }

    private fun pedirLocalizacao() {
        if (Localizacao.temPermissao(this)) {
            obterLocalizacao()
        } else {
            pedidoPermissao.launch(Localizacao.PERMISSOES)
        }
    }

    private fun obterLocalizacao() {
        binding.txtLocation.setText(R.string.report_location_loading)
        binding.btnLocation.isEnabled = false
        Localizacao.obter(this) { local ->
            binding.btnLocation.isEnabled = true
            if (local != null) {
                mostrarLocalizacao(local.latitude, local.longitude)
            } else {
                latitude = null
                longitude = null
                binding.txtLocation.setText(R.string.report_location_error)
            }
        }
    }

    private fun mostrarLocalizacao(lat: Double, lon: Double) {
        latitude = lat
        longitude = lon
        binding.txtLocation.text =
            getString(R.string.report_location_ok, String.format(Locale.US, "%.5f, %.5f", lat, lon))
    }

    /**
     * Valida os dados e envia a ocorrência para a API
     */
    private fun publicar() {
        val fotoAtual = foto
        val lat = latitude
        val lon = longitude
        val titulo = binding.editTitle.text.toString().trim()
        val descricao = binding.editDescription.text.toString().trim()
        val categoria = Categoria.entries.getOrNull(binding.spinnerCategory.selectedItemPosition - 1)

        when {
            fotoAtual == null -> showError(R.string.report_missing_photo)
            titulo.isEmpty() || descricao.isEmpty() -> showError(R.string.report_missing_text)
            categoria == null -> showError(R.string.report_missing_category)
            lat == null || lon == null -> showError(R.string.report_missing_location)
            else -> enviar(fotoAtual) { fotoBase64 ->
                AlertaRequest(
                    titulo, descricao, categoria.valor, lat, lon,
                    binding.editAddress.text.toString().trim(), fotoBase64
                )
            }
        }
    }

    private fun enviar(foto: Bitmap, criarPedido: (String) -> AlertaRequest) {
        setLoading(true)
        lifecycleScope.launch {
            try {
                val fotoBase64 = withContext(Dispatchers.Default) { Foto.paraBase64(foto) }
                val resposta = ApiClient.api.criarAlerta(sessao.autorizacao, criarPedido(fotoBase64))

                if (resposta.isSuccessful) {
                    ficheiroFoto.delete()
                    ficheiroCaptura.delete()
                    Toast.makeText(this@NovaOcorrenciaActivity, R.string.report_published, Toast.LENGTH_LONG).show()
                    setResult(RESULT_OK) // avisa o ecrã principal para atualizar a lista
                    finish()
                } else if (resposta.code() == 401) {
                    Toast.makeText(this@NovaOcorrenciaActivity, R.string.session_expired, Toast.LENGTH_LONG).show()
                    sessao.terminar()
                    openLogin()
                } else {
                    showError(R.string.report_error)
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
     * Mostra ou esconde a barra de progresso e impede que a ocorrência seja publicada duas vezes
     */
    private fun setLoading(aCarregar: Boolean) {
        binding.progressBar.isVisible = aCarregar
        binding.btnPublish.isEnabled = !aCarregar
        if (aCarregar) binding.txtError.isVisible = false
    }

    private fun openLogin() {
        val intent = Intent(this, LoginActivity::class.java)
        intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        startActivity(intent)
        finish()
    }
}
