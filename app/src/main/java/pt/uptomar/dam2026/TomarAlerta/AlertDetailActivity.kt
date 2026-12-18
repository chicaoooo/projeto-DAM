package pt.uptomar.dam2026.TomarAlerta

import android.content.Intent
import android.os.Bundle
import android.text.format.DateFormat
import android.util.Log
import android.widget.Toast
import androidx.annotation.StringRes
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.isVisible
import androidx.lifecycle.lifecycleScope
import com.google.gson.Gson
import com.google.gson.JsonObject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import pt.uptomar.dam2026.TomarAlerta.databinding.ActivityAlertDetailBinding
import java.io.IOException

/**
 * Ecrã que mostra uma publicação completa, com a fotografia.
 *      Se a publicação for do próprio utilizador, permite apagá-la.
 */
class AlertDetailActivity : AppCompatActivity() {

    private lateinit var binding: ActivityAlertDetailBinding
    private lateinit var session: Session
    // id da ocorrência recebido do ecrã principal
    private lateinit var alertId: String

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        session = Session(this)
        if (!session.isLoggedIn() || session.isLocked()) {
            openLogin()
            return
        }

        // sem id não há nada para mostrar
        alertId = intent.getStringExtra(EXTRA_ID) ?: run {
            finish()
            return
        }

        binding = ActivityAlertDetailBinding.inflate(layoutInflater)
        setContentView(binding.root)

        /*
         * Ações dos botões: voltar, tentar outra vez e apagar
         */
        binding.toolbar.setNavigationOnClickListener { finish() }
        binding.btnRetry.setOnClickListener { loadAlert() }
        binding.btnDelete.setOnClickListener { confirmDelete() }

        loadAlert()
    }

    /**
     * Pede à API a ocorrência completa
     */
    private fun loadAlert() {
        setLoading(true)
        binding.content.isVisible = false
        binding.btnRetry.isVisible = false

        lifecycleScope.launch {
            try {
                val response = ApiClient.api.getAlert(session.authorization, alertId)
                val json = response.body()

                when {
                    response.isSuccessful && json != null -> showAlert(json)
                    response.code() == 401 -> onSessionExpired()
                    response.code() == 404 -> showError(R.string.detail_not_found)
                    else -> {
                        showError(R.string.detail_error)
                        binding.btnRetry.isVisible = true
                    }
                }
            } catch (e: IOException) {
                // sem internet, ou o servidor não respondeu a tempo
                showError(R.string.login_server_error)
                binding.btnRetry.isVisible = true
            } finally {
                setLoading(false)
            }
        }
    }

    /*
     * Preenche o ecrã com os dados da ocorrência.
     * O JSON é convertido em AlertDetail com o Gson.
     */
    private fun showAlert(json: JsonObject) {
        val alert = Gson().fromJson(json, AlertDetail::class.java)
        val status = Status.entries.find { it.value == alert.status }
        val category = Category.entries.find { it.value == alert.category }

        with(binding) {
            content.isVisible = true
            txtError.isVisible = false

            toolbar.title = alert.title
            txtTitle.text = alert.title
            // se a API devolver um valor que a app não conhece, mostra-o como veio
            txtCategory.text = category?.let { getString(it.label) } ?: alert.category
            txtStatus.showStatus(status, alert.status)
            txtDate.text = alert.createdAt?.let {
                DateFormat.getMediumDateFormat(this@AlertDetailActivity).format(it)
            }
            txtDate.isVisible = alert.createdAt != null
            txtAddress.text = alert.address
            txtAddress.isVisible = !alert.address.isNullOrBlank()
            txtDescription.text = alert.description
            cardDescription.isVisible = !alert.description.isNullOrBlank()

            // o botão só aparece se for mesmo possível apagar, ou seja, nas publicações do próprio utilizador
            btnDelete.isVisible = isOwnAlert(json)
        }
        showPhoto(alert.photoBase64)
    }

    /**
     * Indica se a ocorrência foi publicada pelo utilizador com sessão iniciada
     */
    private fun isOwnAlert(json: JsonObject): Boolean {
        val authorIds = AlertDetail.authorIdentifiers(json)
        val userIds = session.userIdentifiers
        // ajuda a perceber no Logcat que campos a API envia, se o botão não aparecer
        Log.d(TAG, "campos=${json.keySet() - "fotoBase64" - "foto"} autor=$authorIds utilizador=$userIds")
        return session.isOwnAlert(alertId) || authorIds.any { it in userIds }
    }

    /*
     * Mostra a fotografia recebida em Base64,
     * ou um aviso se a ocorrência não tiver fotografia
     */
    private fun showPhoto(photoBase64: String?) {
        binding.imgPhoto.isVisible = false
        binding.noPhoto.isVisible = photoBase64.isNullOrBlank()
        if (photoBase64.isNullOrBlank()) return

        lifecycleScope.launch {
            // converter a imagem demora, por isso é feito fora da thread do ecrã
            val photo = withContext(Dispatchers.Default) { Photo.fromBase64(photoBase64) }
            binding.imgPhoto.setImageBitmap(photo)
            binding.imgPhoto.isVisible = photo != null
            binding.noPhoto.isVisible = photo == null
        }
    }

    /**
     * Pede confirmação antes de apagar, porque não é possível desfazer
     */
    private fun confirmDelete() {
        AlertDialog.Builder(this)
            .setTitle(R.string.detail_delete)
            .setMessage(R.string.detail_delete_question)
            .setPositiveButton(R.string.detail_delete_confirm) { _, _ -> deleteAlert() }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    /*
     * Pede à API para apagar a ocorrência.
     * Se der certo, fecha o ecrã e a lista é atualizada.
     */
    private fun deleteAlert() {
        setLoading(true)
        binding.btnDelete.isEnabled = false

        lifecycleScope.launch {
            try {
                val response = ApiClient.api.deleteAlert(session.authorization, alertId)

                when {
                    response.isSuccessful -> {
                        Toast.makeText(this@AlertDetailActivity, R.string.detail_deleted, Toast.LENGTH_LONG).show()
                        setResult(RESULT_OK) // avisa o ecrã principal para atualizar a lista
                        finish()
                    }
                    response.code() == 401 -> onSessionExpired()
                    response.code() == 403 -> {
                        showToast(R.string.detail_delete_forbidden)
                        binding.btnDelete.isVisible = false
                    }
                    else -> showToast(R.string.detail_delete_error)
                }
            } catch (e: IOException) {
                // sem internet, ou o servidor não respondeu a tempo
                showToast(R.string.login_server_error)
            } finally {
                setLoading(false)
                binding.btnDelete.isEnabled = true
            }
        }
    }

    // mostra a mensagem de erro ao centro do ecrã
    private fun showError(@StringRes message: Int) {
        binding.txtError.setText(message)
        binding.txtError.isVisible = true
    }

    // Os erros ao apagar aparecem num Toast, para não taparem a publicação
    private fun showToast(@StringRes message: Int) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show()
    }

    // mostra ou esconde o indicador de carregamento
    private fun setLoading(loading: Boolean) {
        binding.progressBar.isVisible = loading
        if (loading) binding.txtError.isVisible = false
    }

    /**
     * O token só é válido durante 7 dias; depois disso é preciso fazer login outra vez
     */
    private fun onSessionExpired() {
        Toast.makeText(this, R.string.session_expired, Toast.LENGTH_LONG).show()
        session.logout()
        openLogin()
    }

    private fun openLogin() {
        val intent = Intent(this, LoginActivity::class.java)
        intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        startActivity(intent)
        finish()
    }

    companion object {
        // nome usado para passar o id da ocorrência entre ecrãs
        const val EXTRA_ID = "alert_id"
        private const val TAG = "AlertDetail"
    }
}
