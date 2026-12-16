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
class Biometria(
    private val activity: FragmentActivity,
    private val onSucesso: () -> Unit,
    private val onErro: (CharSequence) -> Unit
) {

    private val prompt = BiometricPrompt(
        activity,
        ContextCompat.getMainExecutor(activity),
        object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                onSucesso()
            }

            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                // se foi o utilizador a cancelar, não é preciso mostrar um erro
                val cancelado = errorCode == BiometricPrompt.ERROR_NEGATIVE_BUTTON ||
                    errorCode == BiometricPrompt.ERROR_USER_CANCELED ||
                    errorCode == BiometricPrompt.ERROR_CANCELED
                if (!cancelado) onErro(errString)
            }
        }
    )

    /**
     * Abre a janela que pede a impressão digital
     */
    fun pedir(@StringRes titulo: Int, @StringRes botaoCancelar: Int) {
        prompt.authenticate(
            BiometricPrompt.PromptInfo.Builder()
                .setTitle(activity.getString(titulo))
                .setNegativeButtonText(activity.getString(botaoCancelar))
                .setAllowedAuthenticators(BIOMETRIC_STRONG)
                .build()
        )
    }

    companion object {
        /**
         * Indica se o telemóvel tem leitor e pelo menos uma impressão digital registada
         */
        fun disponivel(context: Context): Boolean =
            BiometricManager.from(context).canAuthenticate(BIOMETRIC_STRONG) ==
                BiometricManager.BIOMETRIC_SUCCESS
    }
}
