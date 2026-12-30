package com.antifurto.app.ui

import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import com.antifurto.app.data.SecurePrefs
import com.antifurto.app.databinding.ActivityEmergencyBinding
import com.antifurto.app.service.AntitheftForegroundService

/**
 * Tela F do briefing (Alerta Visual) — interface vermelha de emergência.
 * Mostra a tela de "celular roubado" e um indicador de localização ativa.
 *
 * Segurança (seção 8): o cancelamento SÓ é aceito mediante o PIN configurado
 * pelo proprietário — protege contra "comandos não autorizados de
 * cancelamento" por quem está de posse do aparelho roubado.
 */
class EmergencyActivity : AppCompatActivity() {

    private lateinit var binding: ActivityEmergencyBinding
    private lateinit var prefs: SecurePrefs

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityEmergencyBinding.inflate(layoutInflater)
        setContentView(binding.root)
        prefs = SecurePrefs(this)

        binding.btnCancel.setOnClickListener { attemptCancel() }
    }

    private fun attemptCancel() {
        val typed = binding.etPin.text.toString()
        if (typed.isNotBlank() && typed == prefs.cancelPin) {
            startService(Intent(this, AntitheftForegroundService::class.java).apply {
                action = AntitheftForegroundService.ACTION_CANCEL
            })
            finish()
        } else {
            binding.tvPinError.visibility = android.view.View.VISIBLE
        }
    }

    // Bloqueia o botão "voltar" do sistema — a tela só fecha com o PIN correto.
    override fun onBackPressed() { /* intencionalmente vazio */ }
}
