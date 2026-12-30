package com.antifurto.app.service

import android.app.Notification
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.lifecycleScope
import com.antifurto.app.AntifurtoApp
import com.antifurto.app.R
import com.antifurto.app.data.SecurePrefs
import com.antifurto.app.db.AppDatabase
import com.antifurto.app.db.EventEntity
import com.antifurto.app.ui.EmergencyActivity
import com.antifurto.app.util.*
import kotlinx.coroutines.launch

/**
 * ETAPA 4 e 5 — Modo Ostensivo e Modo Discreto, no mesmo serviço (mesma lógica
 * de localização/registro; o que muda é se disparamos som/TTS/vibração/tela).
 *
 * Executado como Foreground Service para poder continuar funcionando com a
 * tela apagada e sobreviver mais tempo em segundo plano — mas sempre com
 * notificação visível, exigida pelo Android (seção 7 do briefing original:
 * "não criar funcionalidades fictícias": o usuário sempre vê que o serviço
 * está ativo).
 *
 * CORREÇÕES desta auditoria, em relação à versão anterior:
 *  1. `startForeground` agora declara explicitamente o tipo (location, e
 *     camera|microphone somente quando a gravação realmente é tentada) via
 *     ServiceCompat — no Android 14+ os tipos "especiais" (câmera/microfone)
 *     precisam ser declarados mesmo já estando no Manifest, ou o sistema
 *     derruba o serviço com MissingForegroundServiceTypeException.
 *  2. O WhatsApp agora abre **no máximo uma vez por ativação** (antes abria a
 *     cada atualização de localização, o que na prática era a cada poucos
 *     segundos — bug corrigido).
 *  3. A câmera só é marcada como "ativa" no histórico se
 *     `CameraRecorder` de fato confirmar o início da gravação — nunca mais
 *     cedo.
 */
class AntitheftForegroundService : LifecycleService() {

    private lateinit var prefs: SecurePrefs
    private var tts: TtsManager? = null
    private var alarm: AlarmController? = null
    private var locationTracker: LocationTracker? = null
    private var cameraRecorder: CameraRecorder? = null
    private var running = false
    private var whatsAppSentThisActivation = false

    override fun onCreate() {
        super.onCreate()
        prefs = SecurePrefs(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        when (intent?.action) {
            ACTION_ACTIVATE -> activate(intent.getStringExtra(EXTRA_MODE) ?: SecurePrefs.Mode.OSTENSIVO.name)
            ACTION_CANCEL -> cancel()
            else -> activate(prefs.defaultMode.name)
        }
        return START_STICKY
    }

    private fun activate(modeName: String) {
        // Guarda contra ativação duplicada (ex.: dois SMS com a palavra-chave em sequência,
        // ou botão de teste pressionado com o protocolo já rodando) — complementa a janela
        // anti-duplicata do SmsKeywordReceiver.
        if (running) return
        running = true
        whatsAppSentThisActivation = false
        val mode = runCatching { SecurePrefs.Mode.valueOf(modeName) }.getOrDefault(SecurePrefs.Mode.OSTENSIVO)

        startForegroundWithType(mode, includingCamera = false, includingMic = false)
        logEvent("ATIVACAO", mode.name, "Protocolo acionado")

        startLocationReporting(mode)

        if (mode == SecurePrefs.Mode.OSTENSIVO) {
            alarm = AlarmController(this).apply {
                maximizeVolume()
                startAlarmLoop()
            }
            tts = TtsManager(this).apply {
                startLoop(prefs.customVoiceMessage, prefs.repeatIntervalSeconds)
            }
            startActivity(
                Intent(this, EmergencyActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }

        startCameraCapture(mode)
    }

    /** Eleva o foreground service para incluir câmera+microfone só quando a gravação é tentada. */
    private fun startCameraCapture(mode: SecurePrefs.Mode) {
        startForegroundWithType(mode, includingCamera = true, includingMic = true)

        cameraRecorder = CameraRecorder(this).also { recorder ->
            recorder.tryStartFrontRecording(
                lifecycleOwner = this,
                discreet = mode == SecurePrefs.Mode.DISCRETO
            ) { started, reason ->
                // Callback real: só registramos "câmera ativa" quando started == true de fato.
                if (started) {
                    logEvent("CAMERA", mode.name, "Gravação frontal iniciada")
                } else {
                    logEvent("FALHA", mode.name, "Câmera não iniciada: $reason")
                }
            }
        }
    }

    private fun startLocationReporting(mode: SecurePrefs.Mode) {
        val hasFineLocation = ActivityCompat.checkSelfPermission(
            this, android.Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED

        if (!hasFineLocation) {
            logEvent("FALHA", mode.name, "Permissão de localização ausente")
            return
        }

        locationTracker = LocationTracker(this).apply {
            startUpdates(prefs.locationUpdateIntervalSeconds) { report ->
                val link = buildTrackingLink(deviceId = androidIdSafe(), report = report)
                logEvent("LOCALIZACAO", mode.name, "lat=${report.latitude} lng=${report.longitude}")

                val sender = ReportSender(this@AntitheftForegroundService)
                val backendOk = sender.sendToBackend(report)

                // CORREÇÃO: WhatsApp só é aberto UMA vez por ativação (não mais a cada
                // atualização de localização).
                if (mode == SecurePrefs.Mode.OSTENSIVO && !whatsAppSentThisActivation) {
                    sender.openWhatsAppWithLocation(report, link)
                    whatsAppSentThisActivation = true
                }

                if (!backendOk) {
                    androidx.work.WorkManager.getInstance(this@AntitheftForegroundService)
                        .enqueue(androidx.work.OneTimeWorkRequest.from(ReportSyncWorker::class.java))
                }
            }
        }
    }

    private fun cancel() {
        tts?.shutdown()
        alarm?.stopAlarm()
        locationTracker?.stopUpdates()
        cameraRecorder?.stop()
        running = false
        logEvent("CANCELAMENTO", "N/A", "Protocolo cancelado pelo proprietário")
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    /**
     * CORREÇÃO: no Android 10+ (API 29+) o tipo de um foreground service deve ser passado
     * explicitamente em `startForeground`/`ServiceCompat.startForeground` quando o serviço
     * usa tipos "especiais" como câmera ou microfone — não basta declarar no Manifest.
     * Chamamos esta função de novo (com os mesmos IDs de notificação) para elevar o tipo
     * quando a câmera entra em uso, sem recriar o serviço.
     */
    private fun startForegroundWithType(mode: SecurePrefs.Mode, includingCamera: Boolean, includingMic: Boolean) {
        var type = ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION
        if (includingCamera) type = type or ServiceInfo.FOREGROUND_SERVICE_TYPE_CAMERA
        if (includingMic) type = type or ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE

        ServiceCompat.startForeground(this, NOTIF_ID, buildNotification(mode), type)
    }

    private fun buildNotification(mode: SecurePrefs.Mode): Notification =
        NotificationCompat.Builder(this, AntifurtoApp.CHANNEL_ALERT)
            .setContentTitle(if (mode == SecurePrefs.Mode.OSTENSIVO) "Protocolo antifurto ATIVO" else "Proteção em andamento")
            .setContentText("Modo: ${mode.name.lowercase()}")
            .setSmallIcon(R.drawable.ic_shield)
            .setOngoing(true)
            .build()

    private fun logEvent(type: String, mode: String, detail: String) {
        lifecycleScope.launch {
            AppDatabase.get(applicationContext).eventDao().insert(
                EventEntity(timestampMillis = System.currentTimeMillis(), type = type, mode = mode, detail = detail)
            )
        }
    }

    @SuppressWarnings("HardwareIds")
    private fun androidIdSafe(): String = runCatching {
        android.provider.Settings.Secure.getString(contentResolver, android.provider.Settings.Secure.ANDROID_ID)
    }.getOrDefault("desconhecido")

    override fun onDestroy() {
        tts?.shutdown()
        alarm?.stopAlarm()
        locationTracker?.stopUpdates()
        cameraRecorder?.stop()
        super.onDestroy()
    }

    companion object {
        const val ACTION_ACTIVATE = "com.antifurto.app.ACTIVATE"
        const val ACTION_CANCEL = "com.antifurto.app.CANCEL"
        const val EXTRA_MODE = "extra_mode"
        const val EXTRA_SOURCE = "extra_source" // "SMS" ou "TESTE"
        private const val NOTIF_ID = 42
    }
}
