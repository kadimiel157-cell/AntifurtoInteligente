package com.antifurto.app.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import com.antifurto.app.data.SecurePrefs
import com.antifurto.app.db.EventEntity
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.IOException
import java.util.UUID
import java.util.concurrent.TimeUnit

/**
 * CORREÇÃO (auditoria): antes este arquivo tinha um `sendToBackend` provisório
 * que sempre retornava `false` (implementação falsa). Agora ele faz uma
 * chamada HTTP real, com autenticação por token e tratamento de erro de
 * verdade — mas isso exige que o PROPRIETÁRIO configure a URL e o token do
 * seu próprio backend em Configurações; sem isso, `isBackendConfigured()`
 * já barra a chamada antes de tentar, em vez de fingir sucesso.
 *
 * Contrato HTTP esperado do backend (documentar ao implantar o seu):
 *   POST {baseUrl}/v1/devices/{deviceId}/locations
 *   Header: Authorization: Bearer {token}
 *   Body (JSON): { "lat":.., "lng":.., "address":.., "timestamp":.., "battery":.., "connected":.. }
 *   Resposta esperada: HTTP 200/201 em caso de sucesso.
 *
 *   POST {baseUrl}/v1/devices/{deviceId}/events
 *   Header: Authorization: Bearer {token}
 *   Body (JSON): { "type":.., "mode":.., "detail":.., "timestamp":.. }
 */
class ReportSender(private val context: Context) {

    private val prefs = SecurePrefs(context)

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(8, TimeUnit.SECONDS)
            .writeTimeout(8, TimeUnit.SECONDS)
            .build()
    }

    /**
     * CORREÇÃO: esta função não é mais chamada a cada atualização de localização
     * (isso abria o WhatsApp repetidamente, item apontado na auditoria). Quem
     * decide chamar e com que frequência agora é o AntitheftForegroundService,
     * que só aciona isto UMA vez por ativação do protocolo.
     */
    fun openWhatsAppWithLocation(report: LocationReport, trackingLink: String): Boolean {
        val phone = prefs.ownerPhone.filter { it.isDigit() }
        if (phone.isBlank()) return false

        val text = "Alerta antifurto. Localização atual: $trackingLink"
        return runCatching {
            val intent = Intent(Intent.ACTION_VIEW).apply {
                data = Uri.parse("https://wa.me/$phone?text=${Uri.encode(text)}")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    /** Canal silencioso real do modo DISCRETO — chamada HTTP de verdade ao backend próprio. */
    fun sendToBackend(report: LocationReport): Boolean {
        if (!prefs.isBackendConfigured()) {
            Log.w(TAG, "Backend não configurado — localização não enviada (sem simular sucesso).")
            return false
        }
        val deviceId = ensureDeviceId()
        val url = "${prefs.backendBaseUrl.trimEnd('/')}/v1/devices/$deviceId/locations"

        val json = JSONObject().apply {
            put("lat", report.latitude)
            put("lng", report.longitude)
            put("address", report.approximateAddress)
            put("timestamp", report.timestampMillis)
            put("battery", report.batteryPercent)
            put("connected", report.connected)
        }

        return postJson(url, json)
    }

    fun sendEventSummary(event: EventEntity): Boolean {
        if (!prefs.isBackendConfigured()) return false
        val deviceId = ensureDeviceId()
        val url = "${prefs.backendBaseUrl.trimEnd('/')}/v1/devices/$deviceId/events"

        val json = JSONObject().apply {
            put("type", event.type)
            put("mode", event.mode)
            put("detail", event.detail)
            put("timestamp", event.timestampMillis)
        }
        return postJson(url, json)
    }

    private fun postJson(url: String, json: JSONObject): Boolean {
        val body = json.toString().toRequestBody("application/json; charset=utf-8".toMediaType())
        val request = Request.Builder()
            .url(url)
            .addHeader("Authorization", "Bearer ${prefs.backendApiToken}")
            .post(body)
            .build()

        return try {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    Log.w(TAG, "Backend respondeu ${response.code} para $url")
                }
                response.isSuccessful
            }
        } catch (e: IOException) {
            // Falha de rede/timeout: tratada pelo chamador (ReportSyncWorker reagenda com
            // backoff via WorkManager) — não escondemos o erro, só não derrubamos o app.
            Log.w(TAG, "Falha de rede ao enviar para $url: ${e.message}")
            false
        }
    }

    private fun ensureDeviceId(): String {
        if (prefs.deviceId.isBlank()) prefs.deviceId = UUID.randomUUID().toString()
        return prefs.deviceId
    }

    companion object {
        private const val TAG = "ReportSender"
    }
}
