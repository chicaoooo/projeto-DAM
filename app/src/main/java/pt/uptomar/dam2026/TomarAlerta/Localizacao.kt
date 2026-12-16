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
object Localizacao {

    // O utilizador pode autorizar só a localização aproximada, por isso pedem-se as duas
    val PERMISSOES = arrayOf(ACCESS_FINE_LOCATION, ACCESS_COARSE_LOCATION)

    fun temPermissao(context: Context): Boolean = PERMISSOES.any {
        ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
    }

    /**
     * Pede a localização e entrega-a em "aoTerminar", ou null se não for possível obtê-la.
     *      Só deve ser chamada depois de confirmar que há permissão.
     */
    @SuppressLint("MissingPermission")
    fun obter(context: Context, aoTerminar: (Location?) -> Unit) {
        val gestor = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        val fontes = buildList {
            // a partir do Android 12, o sistema combina GPS, Wi-Fi e rede móvel
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) add(LocationManager.FUSED_PROVIDER)
            add(LocationManager.GPS_PROVIDER)
            add(LocationManager.NETWORK_PROVIDER)
        }
        val fonte = fontes.find { it in gestor.allProviders && gestor.isProviderEnabled(it) }

        if (fonte == null || !LocationManagerCompat.isLocationEnabled(gestor)) {
            aoTerminar(null)
            return
        }
        LocationManagerCompat.getCurrentLocation(
            gestor, fonte, null as CancellationSignal?, ContextCompat.getMainExecutor(context)
        ) { aoTerminar(it) }
    }
}
