package com.antifurto.app.ui

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import com.antifurto.app.data.SecurePrefs
import com.antifurto.app.databinding.ActivitySettingsBinding
import com.google.android.material.snackbar.Snackbar

/** Telas 3, 5, 6, 7 e 8 do briefing, reunidas em uma única tela de configuração. */
class SettingsActivity : AppCompatActivity() {

    private lateinit var binding: ActivitySettingsBinding
    private lateinit var prefs: SecurePrefs

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivitySettingsBinding.inflate(layoutInflater)
        setContentView(binding.root)
        prefs = SecurePrefs(this)
        loadCurrentValues()

        binding.rgMode.setOnCheckedChangeListener { _, _ -> }
        binding.btnSave.setOnClickListener { save() }
    }

    private fun loadCurrentValues() {
        binding.etKeyword.setText(prefs.keyword)
        binding.switchCaseSensitive.isChecked = prefs.caseSensitive
        binding.etOwnerPhone.setText(prefs.ownerPhone)
        binding.etPin.setText(prefs.cancelPin)
        binding.etVoiceMessage.setText(prefs.customVoiceMessage)
        binding.etRepeatInterval.setText(prefs.repeatIntervalSeconds.toString())
        binding.etLocationInterval.setText(prefs.locationUpdateIntervalSeconds.toString())
        binding.etBackendUrl.setText(prefs.backendBaseUrl)
        binding.etBackendToken.setText(prefs.backendApiToken)
        if (prefs.defaultMode == SecurePrefs.Mode.OSTENSIVO) binding.rbOstensivo.isChecked = true
        else binding.rbDiscreto.isChecked = true
    }

    private fun save() {
        val keyword = binding.etKeyword.text.toString().trim()
        val phone = binding.etOwnerPhone.text.toString().trim()
        val pin = binding.etPin.text.toString().trim()

        if (keyword.isBlank()) return showError("Defina uma palavra-chave")
        if (phone.length < 8) return showError("Informe um telefone válido do proprietário")
        if (pin.length < 4) return showError("O PIN de cancelamento deve ter ao menos 4 dígitos")

        prefs.keyword = keyword
        prefs.caseSensitive = binding.switchCaseSensitive.isChecked
        prefs.ownerPhone = phone
        prefs.cancelPin = pin
        prefs.customVoiceMessage = binding.etVoiceMessage.text.toString().ifBlank { SecurePrefs.DEFAULT_VOICE_MESSAGE }
        prefs.repeatIntervalSeconds = binding.etRepeatInterval.text.toString().toIntOrNull() ?: 15
        prefs.locationUpdateIntervalSeconds = binding.etLocationInterval.text.toString().toIntOrNull() ?: 30
        prefs.defaultMode = if (binding.rbOstensivo.isChecked) SecurePrefs.Mode.OSTENSIVO else SecurePrefs.Mode.DISCRETO
        prefs.backendBaseUrl = binding.etBackendUrl.text.toString().trim()
        prefs.backendApiToken = binding.etBackendToken.text.toString().trim()

        Snackbar.make(binding.root, "Configurações salvas", Snackbar.LENGTH_SHORT).show()
        finish()
    }

    private fun showError(msg: String) {
        Snackbar.make(binding.root, msg, Snackbar.LENGTH_LONG).show()
    }
}
