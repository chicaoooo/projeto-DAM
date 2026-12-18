package pt.uptomar.dam2026.TomarAlerta

import android.Manifest.permission.ACCESS_COARSE_LOCATION
import android.Manifest.permission.ACCESS_FINE_LOCATION
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.os.Build
import android.os.CancellationSignal
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat

/**
 * Obtém a localização atual do telemóvel
 */
object LocationHelper {

    // O utilizador pode autorizar só a localização aproximada, por isso pedem-se as duas
    val PERMISSIONS = arrayOf(ACCESS_FINE_LOCATION, ACCESS_COARSE_LOCATION)

    // basta uma das permissões estar autorizada
    fun hasPermission(context: Context): Boolean = PERMISSIONS.any {
        ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
    }

    /**
     * Pede a localização e entrega-a em "aoTerminar", ou null se não for possível obtê-la.
     *      Só deve ser chamada depois de confirmar que há permissão.
     */
    @SuppressLint("MissingPermission")
    fun getCurrent(context: Context, onResult: (Location?) -> Unit) {
        val manager = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        val providers = buildList {
            // a partir do Android 12, o sistema combina GPS, Wi-Fi e rede móvel
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) add(LocationManager.FUSED_PROVIDER)
            add(LocationManager.GPS_PROVIDER)
            add(LocationManager.NETWORK_PROVIDER)
        }
        /*
         * Escolhe a primeira fonte de localização
         * que existe no telemóvel e está ligada
         */
        val provider = providers.find { it in manager.allProviders && manager.isProviderEnabled(it) }

        if (provider == null || !LocationManagerCompat.isLocationEnabled(manager)) {
            onResult(null)
            return
        }
        // pede uma localização nova, em vez da última que ficou guardada
        LocationManagerCompat.getCurrentLocation(
            manager, provider, null as CancellationSignal?, ContextCompat.getMainExecutor(context)
        ) { onResult(it) }
    }
}
