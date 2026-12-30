package com.antifurto.app.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * Apenas marca que o dispositivo reiniciou; não inicia nenhum foreground
 * service aqui. Em Android 14+/15 iniciar foreground service de câmera/local-
 * ização direto de um receiver de BOOT_COMPLETED é bloqueado pelo sistema
 * (ver README). O SmsKeywordReceiver continua funcionando normalmente após o
 * boot porque é um receiver registrado no Manifest — não depende deste.
 */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) {
            // Local para, futuramente, reagendar o WorkManager de reenvio de
            // eventos pendentes (fila de falhas de internet, seção 5/9).
        }
    }
}
