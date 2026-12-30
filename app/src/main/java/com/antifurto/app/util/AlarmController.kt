package com.antifurto.app.util

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.antifurto.app.R

/**
 * Controla som de alarme + vibração do modo OSTENSIVO.
 *
 * Nota de honestidade técnica (ver README seção "Limitações"): o Android não
 * permite que um app de terceiros force o volume de TODOS os canais ao
 * máximo incondicionalmente — ele respeita o modo "Não perturbe" e políticas
 * do fabricante. O que fazemos é: (1) elevar STREAM_ALARM e STREAM_MUSIC ao
 * máximo permitido pela API, (2) pedir para o usuário excluir o app do Não
 * Perturbe na tela de Permissões. Isso é o máximo tecnicamente permitido —
 * não finjo 100% de controle sobre o hardware de áudio.
 */
class AlarmController(private val context: Context) {

    private var player: MediaPlayer? = null
    private var vibrator: Vibrator? = null

    fun maximizeVolume() {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        listOf(AudioManager.STREAM_ALARM, AudioManager.STREAM_MUSIC, AudioManager.STREAM_RING).forEach { stream ->
            runCatching {
                val max = am.getStreamMaxVolume(stream)
                am.setStreamVolume(stream, max, 0)
            }
        }
    }

    fun startAlarmLoop() {
        stopAlarm()
        player = MediaPlayer().apply {
            setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
            setDataSource(context, android.net.Uri.parse("android.resource://${context.packageName}/${R.raw.alarm_sound}"))
            isLooping = true
            prepare()
            start()
        }
        startVibrationLoop()
    }

    private fun startVibrationLoop() {
        vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
            vm.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
        }
        val pattern = longArrayOf(0, 600, 300) // sincronizado em ciclos com o alarme
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            vibrator?.vibrate(VibrationEffect.createWaveform(pattern, 0))
        } else {
            @Suppress("DEPRECATION")
            vibrator?.vibrate(pattern, 0)
        }
    }

    fun stopAlarm() {
        player?.runCatching { stop(); release() }
        player = null
        vibrator?.cancel()
    }
}
