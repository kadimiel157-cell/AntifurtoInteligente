package com.antifurto.app.ui

import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.antifurto.app.data.SecurePrefs
import com.antifurto.app.databinding.ActivityMainBinding
import com.antifurto.app.service.AntitheftForegroundService

/**
 * Tela 2 do briefing — Dashboard de proteção.
 * Mostra: estado da proteção, palavra-chave, modo, estado da localização/
 * permissões e um botão de TESTE que simula a ativação sem precisar de SMS
 * externo (item 4 do briefing).
 */
class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var prefs: SecurePrefs

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        prefs = SecurePrefs(this)

        binding.btnSettings.setOnClickListener { startActivity(Intent(this, SettingsActivity::class.java)) }
        binding.btnPermissions.setOnClickListener { startActivity(Intent(this, PermissionsActivity::class.java)) }
        binding.btnHistory.setOnClickListener { startActivity(Intent(this, HistoryActivity::class.java)) }

        binding.switchArmed.setOnCheckedChangeListener { _, checked ->
            if (checked && !prefs.isConfigured()) {
                binding.switchArmed.isChecked = false
                com.google.android.material.snackbar.Snackbar.make(
                    binding.root, "Configure palavra-chave, telefone e PIN antes de armar a proteção", 3000
                ).show()
                return@setOnCheckedChangeListener
            }
            prefs.isProtectionArmed = checked
            refreshDashboard()
        }

        binding.btnTestSimulation.setOnClickListener { runSimulation() }

        binding.btnCancelProtocol.setOnClickListener {
            startService(Intent(this, AntitheftForegroundService::class.java).apply {
                action = AntitheftForegroundService.ACTION_CANCEL
            })
        }
    }

    override fun onResume() {
        super.onResume()
        refreshDashboard()
    }

    private fun runSimulation() {
        val intent = Intent(this, AntitheftForegroundService::class.java).apply {
            action = AntitheftForegroundService.ACTION_ACTIVATE
            putExtra(AntitheftForegroundService.EXTRA_MODE, prefs.defaultMode.name)
            putExtra(AntitheftForegroundService.EXTRA_SOURCE, "TESTE")
        }
        ContextCompat.startForegroundService(this, intent)
    }

    private fun refreshDashboard() {
        binding.switchArmed.isChecked = prefs.isProtectionArmed
        binding.tvKeyword.text = if (prefs.keyword.isBlank()) "Palavra-chave: não configurada" else "Palavra-chave: ${prefs.keyword}"
        binding.tvMode.text = "Modo padrão: ${prefs.defaultMode.name.lowercase().replaceFirstChar { it.uppercase() }}"
        binding.tvConfigured.text = if (prefs.isConfigured()) "Configuração completa" else "Configuração incompleta — abra Configurações"
        binding.tvBackend.text = if (prefs.isBackendConfigured()) "Backend: configurado" else "Backend: não configurado (envio real de localização desativado)"
    }
}
