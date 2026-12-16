package pt.uptomar.dam2026.TomarAlerta

import android.content.Intent
import android.os.Bundle
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import pt.uptomar.dam2026.TomarAlerta.databinding.ActivityMainBinding

/**
 * Ecrã principal, mostrado depois do login
 */
class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        ViewCompat.setOnApplyWindowInsetsListener(binding.main) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        val sessao = Sessao(this)
        binding.txtWelcome.text = getString(R.string.main_welcome, sessao.nome)

        binding.btnLogout.setOnClickListener {
            sessao.terminar()
            startActivity(Intent(this, LoginActivity::class.java))
            finish()
        }
    }
}
