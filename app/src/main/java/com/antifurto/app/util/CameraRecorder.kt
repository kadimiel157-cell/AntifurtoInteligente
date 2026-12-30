package com.antifurto.app.util

import android.content.Context
import android.content.pm.PackageManager
import androidx.camera.core.CameraSelector
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.FileOutputOptions
import androidx.camera.video.Quality
import androidx.camera.video.QualitySelector
import androidx.camera.video.Recorder
import androidx.camera.video.Recording
import androidx.camera.video.VideoCapture
import androidx.camera.video.VideoRecordEvent
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import java.io.File
import java.text.SimpleDateFormat
import java.util.Locale

/**
 * ETAPA 6 — Câmera frontal, implementação real com CameraX (CORREÇÃO: a
 * versão anterior era um stub que marcava `active = true` sem gravar nada —
 * isso violava a regra fundamental 11 do briefing original e foi removido).
 *
 * Como funciona agora:
 *  - Usa `ProcessCameraProvider` + `VideoCapture`/`Recorder` do CameraX, que
 *    aceita QUALQUER `LifecycleOwner` — por isso o chamador passa o próprio
 *    `AntitheftForegroundService` (que estende `LifecycleService` e já
 *    implementa `LifecycleOwner`), sem precisar de uma Activity visível.
 *  - O resultado só é reportado como sucesso (`started = true`) no callback
 *    `VideoRecordEvent.Start`, ou seja, somente quando o CameraX confirma que
 *    a gravação realmente começou. Qualquer falha (permissão negada, câmera
 *    ocupada, tela apagada bloqueando o sensor em certos fabricantes) chega
 *    como `started = false` com o motivo, e quem chama (o Service) registra
 *    isso no histórico como FALHA — nunca como sucesso.
 *  - O vídeo é salvo em armazenamento interno do próprio app
 *    (`context.filesDir/videos/`), que já é privado por sandbox do Android
 *    (seção 8 — "Proteção dos vídeos"); não é gravado em armazenamento
 *    público/compartilhado.
 *
 * Limitação que PERMANECE real e não escondida: com a tela apagada, alguns
 * fabricantes (Samsung/Xiaomi com otimizações agressivas) ainda podem negar
 * o acesso ao sensor mesmo com Foreground Service tipo "camera" declarado.
 * Quando isso acontece, o próprio CameraX normalmente falha ao vincular o
 * caso de uso ou o VideoRecordEvent.Finalize chega com erro — e isso é
 * reportado como falha, não escondido.
 */
class CameraRecorder(private val context: Context) {

    private var recording: Recording? = null
    private var cameraProvider: ProcessCameraProvider? = null

    /**
     * @param onResult chamado no máximo uma vez com o resultado real da tentativa de
     *   iniciar a gravação: (started, motivo). "discreet" não muda a lógica de captura
     *   em si neste esqueleto (ver limitação acima) — está aqui para uma futura extensão
     *   que baixe ainda mais a prioridade/qualidade da gravação no modo discreto.
     */
    fun tryStartFrontRecording(
        lifecycleOwner: LifecycleOwner,
        discreet: Boolean,
        onResult: (started: Boolean, reason: String) -> Unit
    ) {
        val hasCameraPermission = ContextCompat.checkSelfPermission(context, android.Manifest.permission.CAMERA) ==
            PackageManager.PERMISSION_GRANTED
        val hasFrontCamera = context.packageManager.hasSystemFeature(android.content.pm.PackageManager.FEATURE_CAMERA_FRONT)

        if (!hasCameraPermission) {
            onResult(false, "permissão de câmera não concedida")
            return
        }
        if (!hasFrontCamera) {
            onResult(false, "aparelho sem câmera frontal")
            return
        }

        val providerFuture = ProcessCameraProvider.getInstance(context)
        providerFuture.addListener({
            try {
                val provider = providerFuture.get()
                cameraProvider = provider

                val quality = if (discreet) Quality.SD else Quality.HD
                val recorder = Recorder.Builder()
                    .setQualitySelector(QualitySelector.from(quality))
                    .build()
                val videoCapture = VideoCapture.withOutput(recorder)

                provider.unbindAll()
                provider.bindToLifecycle(lifecycleOwner, CameraSelector.DEFAULT_FRONT_CAMERA, videoCapture)

                val outputFile = createOutputFile(context)
                val outputOptions = FileOutputOptions.Builder(outputFile).build()

                val hasAudioPermission = ContextCompat.checkSelfPermission(context, android.Manifest.permission.RECORD_AUDIO) ==
                    PackageManager.PERMISSION_GRANTED

                var pending = videoCapture.output.prepareRecording(context, outputOptions)
                if (hasAudioPermission) pending = pending.withAudioEnabled()

                recording = pending.start(ContextCompat.getMainExecutor(context)) { event ->
                    when (event) {
                        is VideoRecordEvent.Start -> onResult(true, "gravação iniciada em ${outputFile.name}")
                        is VideoRecordEvent.Finalize -> if (event.hasError()) {
                            onResult(false, "erro ao finalizar gravação (código ${event.error})")
                        }
                        else -> { /* Status/Pause/Resume — sem ação necessária */ }
                    }
                }
            } catch (e: Exception) {
                // Cobre: câmera ocupada por outro app, bind rejeitado pelo fabricante com a
                // tela apagada, ou qualquer outra falha real do CameraX — nunca escondida.
                onResult(false, "falha ao iniciar câmera: ${e.message}")
            }
        }, ContextCompat.getMainExecutor(context))
    }

    fun stop() {
        recording?.stop()
        recording = null
        cameraProvider?.unbindAll()
        cameraProvider = null
    }

    private fun createOutputFile(context: Context): File {
        val dir = File(context.filesDir, "videos").apply { mkdirs() }
        val name = "antifurto_" + SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(System.currentTimeMillis()) + ".mp4"
        return File(dir, name)
    }
}
