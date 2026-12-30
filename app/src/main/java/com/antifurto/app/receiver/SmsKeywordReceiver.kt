package com.antifurto.app.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import androidx.core.content.ContextCompat
import com.antifurto.app.data.SecurePrefs
import com.antifurto.app.service.AntitheftForegroundService

/**
 * ETAPA 3 — Gatilho.
 *
 * Importante (ver README): este app NÃO se registra como app padrão de SMS.
 * Ele apenas escuta a transmissão de sistema SMS_RECEIVED, que o Android ainda
 * entrega a apps não-padrão que tenham RECEIVE_SMS — isso é suficiente para
 * detectar a palavra-chave, mas não dá (nem precisamos) acesso de
 * leitura/escrita ao provedor de SMS do aparelho.
 *
 * Limitação real e documentada: a partir do Android 13/14, alguns fabricantes
 * (ex.: variantes customizadas de ROM) atrasam ou suprimem essa broadcast para
 * apps em segundo plano por otimização de bateria. Por isso a tela de
 * Permissões pede explicitamente para desativar a otimização de bateria do
 * app (seção 9 do briefing — tratamento de falhas).
 */
class SmsKeywordReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return

        val prefs = SecurePrefs(context)
        if (!prefs.isProtectionArmed || !prefs.isConfigured()) return

        val keyword = prefs.keyword
        if (keyword.isBlank()) return

        // CORREÇÃO: getMessagesFromIntent() devolve um array de SmsMessage, um por PDU.
        // Para SMS multiparte o sistema entrega os PDUs na mesma ordem em que vieram na
        // intent (o Android já faz essa remontagem antes de disparar a broadcast), então
        // basta concatenar na ordem do array — não precisamos reordenar manualmente aqui,
        // mas filtramos nulos/partes vazias para não quebrar a concatenação se uma parte
        // chegar corrompida.
        val messages = Telephony.Sms.Intents.getMessagesFromIntent(intent)
        if (messages.isNullOrEmpty()) return
        val fullBody = messages.mapNotNull { it?.messageBody }.joinToString(separator = "")
        if (fullBody.isBlank()) return

        if (!containsKeyword(fullBody, keyword, prefs.caseSensitive)) return

        // CORREÇÃO: previne ativações duplicadas — a mesma broadcast pode chegar mais de
        // uma vez em dispositivos dual-SIM ou em algumas ROMs customizadas, e um atacante
        // também poderia reenviar o mesmo SMS em sequência. Uma janela de alguns segundos
        // é suficiente, pois o protocolo real (alarme/TTS/localização) continua em
        // execução — reativar nesse intervalo não teria efeito útil, só reiniciaria sons.
        val now = System.currentTimeMillis()
        if (now - prefs.lastTriggerMillis < DEDUP_WINDOW_MS) return
        prefs.lastTriggerMillis = now

        triggerProtocol(context, prefs.defaultMode.name)
    }

    /**
     * Procura a palavra-chave como um token (evita ativações por "correspondência
     * parcial" dentro de outra palavra, conforme pedido no item 2 do briefing),
     * respeitando a opção de diferenciar maiúsculas/minúsculas.
     */
    private fun containsKeyword(body: String, keyword: String, caseSensitive: Boolean): Boolean {
        val regexOptions = if (caseSensitive) emptySet() else setOf(RegexOption.IGNORE_CASE)
        val pattern = Regex("(?<![\\p{L}\\p{N}])" + Regex.escape(keyword) + "(?![\\p{L}\\p{N}])", regexOptions)
        return pattern.containsMatchIn(body)
    }

    private fun triggerProtocol(context: Context, mode: String) {
        val serviceIntent = Intent(context, AntitheftForegroundService::class.java).apply {
            action = AntitheftForegroundService.ACTION_ACTIVATE
            putExtra(AntitheftForegroundService.EXTRA_MODE, mode)
            putExtra(AntitheftForegroundService.EXTRA_SOURCE, "SMS")
        }
        ContextCompat.startForegroundService(context, serviceIntent)
    }

    companion object {
        private const val DEDUP_WINDOW_MS = 8_000L
    }
}
