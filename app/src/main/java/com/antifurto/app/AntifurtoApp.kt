package com.antifurto.app

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build

class AntifurtoApp : Application() {

    override fun onCreate() {
        super.onCreate()
        createNotificationChannels()
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = getSystemService(NotificationManager::class.java)

        nm.createNotificationChannel(
            NotificationChannel(
                CHANNEL_PROTECTION,
                "Proteção ativa",
                NotificationManager.IMPORTANCE_LOW
            ).apply { description = "Notificação persistente do serviço antifurto em execução" }
        )

        nm.createNotificationChannel(
            NotificationChannel(
                CHANNEL_ALERT,
                "Alerta de roubo",
                NotificationManager.IMPORTANCE_HIGH
            ).apply { description = "Protocolo antifurto ativado" }
        )
    }

    companion object {
        const val CHANNEL_PROTECTION = "channel_protection"
        const val CHANNEL_ALERT = "channel_alert"
    }
}
