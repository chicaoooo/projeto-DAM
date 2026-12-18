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
import pt.uptomar.dam2026.TomarAlerta.databinding.ActivityNewReportBinding
import java.io.File
import java.io.IOException
import java.util.Locale

/**
 * Ecrã onde o utilizador fotografa um problema e publica a ocorrência
 */
class NewReportActivity : AppCompatActivity() {

    private lateinit var binding: ActivityNewReportBinding
    private lateinit var session: Session

    private var photo: Bitmap? = null
    private var photoJob: Job? = null
    // coordenadas da ocorrência; null enquanto não forem obtidas
    private var latitude: Double? = null
    private var longitude: Double? = null

    // A câmara escreve em "captura"; só substitui "foto" se a fotografia for mesmo tirada
    private val photosDir by lazy { File(cacheDir, "photos").apply { mkdirs() } }
    private val captureFile by lazy { File(photosDir, "capture.jpg") }
    private val photoFile by lazy { File(photosDir, "photo.jpg") }

    /*
     * Abre a câmara e recebe "taken" = true
     * se o utilizador tirou mesmo a fotografia
     */
    private val camera = registerForActivityResult(ActivityResultContracts.TakePicture()) { taken ->
        if (taken) {
            captureFile.copyTo(photoFile, overwrite = true)
            showPhoto()
        }
    }

    /*
     * Pede as permissões de localização.
     * Se forem recusadas, explica como as ativar.
     */
    private val permissionRequest =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
            if (LocationHelper.hasPermission(this)) {
                fetchLocation()
            } else {
                binding.txtLocation.setText(R.string.report_location_denied)
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        session = Session(this)
        if (!session.isLoggedIn() || session.isLocked()) {
            openLogin()
            return
        }

        binding = ActivityNewReportBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.toolbar.setNavigationOnClickListener { finish() }
        binding.btnPhoto.setOnClickListener { openCamera() }
        binding.btnLocation.setOnClickListener { requestLocation() }
        binding.btnPublish.setOnClickListener { publish() }

        // a primeira opção obriga o utilizador a escolher uma categoria
        val options = listOf(R.string.report_choose_category) + Category.entries.map { it.label }
        binding.spinnerCategory.adapter =
            ArrayAdapter(this, android.R.layout.simple_spinner_item, options.map { getString(it) }).apply {
                setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
            }

        if (savedInstanceState == null) {
            photoFile.delete() // fotografia de uma ocorrência anterior
            requestLocation()
        } else {
            // o Android pode fechar este ecrã enquanto a câmara está aberta
            if (photoFile.exists()) showPhoto()
            if (savedInstanceState.containsKey("latitude")) {
                showLocation(
                    savedInstanceState.getDouble("latitude"),
                    savedInstanceState.getDouble("longitude")
                )
            }
        }
    }

    /*
     * Guarda a localização antes de o ecrã ser destruído
     * (por exemplo ao rodar o telemóvel)
     */
    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        latitude?.let { outState.putDouble("latitude", it) }
        longitude?.let { outState.putDouble("longitude", it) }
    }

    /**
     * Abre a aplicação de câmara do telemóvel, que guarda a fotografia no ficheiro indicado
     */
    private fun openCamera() {
        val uri = FileProvider.getUriForFile(this, "$packageName.fileprovider", captureFile)
        try {
            camera.launch(uri)
        } catch (e: ActivityNotFoundException) {
            showError(R.string.report_no_camera)
        }
    }

    // lê a fotografia do ficheiro e mostra-a no ecrã
    private fun showPhoto() {
        photoJob?.cancel() // se houver uma fotografia mais recente, a anterior já não interessa
        photoJob = lifecycleScope.launch {
            // ler a imagem demora, por isso é feito fora da thread do ecrã
            photo = withContext(Dispatchers.IO) { Photo.load(photoFile) }
            binding.imgPhoto.setImageBitmap(photo)
            binding.imgPhoto.isVisible = photo != null
            if (photo != null) binding.btnPhoto.setText(R.string.report_retake_photo)
        }
    }

    /*
     * Se já houver permissão obtém a localização;
     * caso contrário, pede a permissão primeiro
     */
    private fun requestLocation() {
        if (LocationHelper.hasPermission(this)) {
            fetchLocation()
        } else {
            permissionRequest.launch(LocationHelper.PERMISSIONS)
        }
    }

    private fun fetchLocation() {
        binding.txtLocation.setText(R.string.report_location_loading)
        binding.btnLocation.isEnabled = false
        LocationHelper.getCurrent(this) { location ->
            binding.btnLocation.isEnabled = true
            if (location != null) {
                showLocation(location.latitude, location.longitude)
            } else {
                latitude = null
                longitude = null
                binding.txtLocation.setText(R.string.report_location_error)
            }
        }
    }

    // guarda as coordenadas e mostra-as com 5 casas decimais
    private fun showLocation(lat: Double, lon: Double) {
        latitude = lat
        longitude = lon
        binding.txtLocation.text =
            getString(R.string.report_location_ok, String.format(Locale.US, "%.5f, %.5f", lat, lon))
    }

    /**
     * Valida os dados e envia a ocorrência para a API
     */
    private fun publish() {
        val currentPhoto = photo
        val lat = latitude
        val lon = longitude
        val title = binding.editTitle.text.toString().trim()
        val description = binding.editDescription.text.toString().trim()
        val category = Category.entries.getOrNull(binding.spinnerCategory.selectedItemPosition - 1)

        when {
            currentPhoto == null -> showError(R.string.report_missing_photo)
            title.isEmpty() || description.isEmpty() -> showError(R.string.report_missing_text)
            category == null -> showError(R.string.report_missing_category)
            lat == null || lon == null -> showError(R.string.report_missing_location)
            else -> send(currentPhoto) { photoBase64 ->
                AlertRequest(
                    title, description, category.value, lat, lon,
                    binding.editAddress.text.toString().trim(), photoBase64
                )
            }
        }
    }

    /*
     * Converte a fotografia em texto e envia a ocorrência.
     * Se tudo correr bem, fecha o ecrã e avisa a lista.
     */
    private fun send(photo: Bitmap, buildRequest: (String) -> AlertRequest) {
        setLoading(true)
        lifecycleScope.launch {
            try {
                val photoBase64 = withContext(Dispatchers.Default) { Photo.toBase64(photo) }
                val response = ApiClient.api.createAlert(session.authorization, buildRequest(photoBase64))

                if (response.isSuccessful) {
                    // guardar o id, para o botão de apagar aparecer mesmo que a API não indique o autor
                    response.body()?.id?.let { session.addOwnAlert(it) }
                    photoFile.delete()
                    captureFile.delete()
                    Toast.makeText(this@NewReportActivity, R.string.report_published, Toast.LENGTH_LONG).show()
                    setResult(RESULT_OK) // avisa o ecrã principal para atualizar a lista
                    finish()
                } else if (response.code() == 401) {
                    Toast.makeText(this@NewReportActivity, R.string.session_expired, Toast.LENGTH_LONG).show()
                    session.logout()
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

    // mostra a mensagem de erro por baixo do formulário
    private fun showError(@StringRes message: Int) {
        binding.txtError.setText(message)
        binding.txtError.isVisible = true
    }

    /**
     * Mostra ou esconde a barra de progresso e impede que a ocorrência seja publicada duas vezes
     */
    private fun setLoading(loading: Boolean) {
        binding.progressBar.isVisible = loading
        binding.btnPublish.isEnabled = !loading
        if (loading) binding.txtError.isVisible = false
    }

    /*
     * Volta ao login e apaga os ecrãs anteriores,
     * para o botão "voltar" não regressar a eles
     */
    private fun openLogin() {
        val intent = Intent(this, LoginActivity::class.java)
        intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        startActivity(intent)
        finish()
    }
}
