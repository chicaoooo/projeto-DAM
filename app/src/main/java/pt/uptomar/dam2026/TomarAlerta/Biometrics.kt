package pt.uptomar.dam2026.TomarAlerta

import android.content.Context
import androidx.annotation.StringRes
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_STRONG
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity

/**
 * Pede a impressão digital através da janela do próprio Android.
 *      A app nunca tem acesso à impressão digital: só sabe se a verificação passou.
 *      Deve ser criada no onCreate, para continuar a funcionar se o ecrã rodar.
 */
class Biometrics(
    private val activity: FragmentActivity,
    private val onSuccess: () -> Unit,
    private val onError: (CharSequence) -> Unit
) {

    /*
     * Janela do sistema que pede a impressão digital.
     * O resultado chega aos métodos do AuthenticationCallback.
     */
    private val prompt = BiometricPrompt(
        activity,
        ContextCompat.getMainExecutor(activity),
        object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                // a impressão digital foi reconhecida
                onSuccess()
            }

            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                // se foi o utilizador a cancelar, não é preciso mostrar um erro
                val cancelled = errorCode == BiometricPrompt.ERROR_NEGATIVE_BUTTON ||
                    errorCode == BiometricPrompt.ERROR_USER_CANCELED ||
                    errorCode == BiometricPrompt.ERROR_CANCELED
                if (!cancelled) onError(errString)
            }
        }
    )

    /**
     * Abre a janela que pede a impressão digital
     */
    fun request(@StringRes title: Int, @StringRes cancelButton: Int) {
        prompt.authenticate(
            BiometricPrompt.PromptInfo.Builder()
                .setTitle(activity.getString(title))
                .setNegativeButtonText(activity.getString(cancelButton))
                // só aceita biometria forte (impressão digital)
                .setAllowedAuthenticators(BIOMETRIC_STRONG)
                .build()
        )
    }

    companion object {
        /**
         * Indica se o telemóvel tem leitor e pelo menos uma impressão digital registada
         */
        fun isAvailable(context: Context): Boolean =
            BiometricManager.from(context).canAuthenticate(BIOMETRIC_STRONG) ==
                BiometricManager.BIOMETRIC_SUCCESS
    }
}
