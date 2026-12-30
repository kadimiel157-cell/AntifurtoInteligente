package com.antifurto.app.ui

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.antifurto.app.databinding.ActivityPermissionsBinding

/**
 * Tela 10 do briefing. Centraliza as permissões críticas e explica, em
 * português claro, por que cada uma é necessária (seção 9: tratamento de
 * falhas / nunca mostrar algo como ativo sem estar).
 */
class PermissionsActivity : AppCompatActivity() {

    private lateinit var binding: ActivityPermissionsBinding

    private val requestPermissions = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { refreshStatus() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityPermissionsBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.btnGrantCore.setOnClickListener {
            val perms = mutableListOf(
                Manifest.permission.RECEIVE_SMS,
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.CAMERA
            )
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) perms += Manifest.permission.POST_NOTIFICATIONS
            requestPermissions.launch(perms.toTypedArray())
        }

        binding.btnGrantBackgroundLocation.setOnClickListener {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                requestPermissions.launch(arrayOf(Manifest.permission.ACCESS_BACKGROUND_LOCATION))
            }
        }

        binding.btnBatteryOptimization.setOnClickListener {
            val pm = getSystemService(POWER_SERVICE) as PowerManager
            if (!pm.isIgnoringBatteryOptimizations(packageName)) {
                startActivity(
                    Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:$packageName"))
                )
            }
        }

        refreshStatus()
    }

    override fun onResume() {
        super.onResume()
        refreshStatus()
    }

    private fun refreshStatus() {
        fun granted(p: String) = ContextCompat.checkSelfPermission(this, p) == android.content.pm.PackageManager.PERMISSION_GRANTED

        binding.tvSmsStatus.text = statusLine("SMS (gatilho da palavra-chave)", granted(Manifest.permission.RECEIVE_SMS))
        binding.tvLocationStatus.text = statusLine("Localização em primeiro plano", granted(Manifest.permission.ACCESS_FINE_LOCATION))
        binding.tvCameraStatus.text = statusLine("Câmera frontal", granted(Manifest.permission.CAMERA))

        val bgLocationOk = Build.VERSION.SDK_INT < Build.VERSION_CODES.Q || granted(Manifest.permission.ACCESS_BACKGROUND_LOCATION)
        binding.tvBackgroundLocationStatus.text = statusLine("Localização em segundo plano", bgLocationOk)

        val pm = getSystemService(POWER_SERVICE) as PowerManager
        binding.tvBatteryStatus.text = statusLine("Ignorar otimização de bateria", pm.isIgnoringBatteryOptimizations(packageName))
    }

    private fun statusLine(label: String, ok: Boolean) = "$label: ${if (ok) "✅ concedida" else "❌ pendente"}"
}
