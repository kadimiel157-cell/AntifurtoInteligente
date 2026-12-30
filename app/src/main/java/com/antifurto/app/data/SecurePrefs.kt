package com.antifurto.app.data

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

/**
 * Guarda a palavra-chave, o modo padrão, o PIN de cancelamento e o telefone do
 * proprietário em um arquivo criptografado (AES256-GCM via Jetpack Security),
 * conforme exigido na seção 8 (Segurança) do briefing.
 *
 * Nada aqui fica em texto puro em disco.
 */
class SecurePrefs(context: Context) {

    private val prefs: SharedPreferences by lazy {
        val masterKey = MasterKey.Builder(context)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()

        EncryptedSharedPreferences.create(
            context,
            "antifurto_secure_prefs",
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
    }

    enum class Mode { OSTENSIVO, DISCRETO }

    var keyword: String
        get() = prefs.getString(KEY_KEYWORD, "") ?: ""
        set(value) = prefs.edit().putString(KEY_KEYWORD, value).apply()

    var caseSensitive: Boolean
        get() = prefs.getBoolean(KEY_CASE_SENSITIVE, false)
        set(value) = prefs.edit().putBoolean(KEY_CASE_SENSITIVE, value).apply()

    var defaultMode: Mode
        get() = Mode.valueOf(prefs.getString(KEY_MODE, Mode.OSTENSIVO.name) ?: Mode.OSTENSIVO.name)
        set(value) = prefs.edit().putString(KEY_MODE, value.name).apply()

    var ownerPhone: String
        get() = prefs.getString(KEY_OWNER_PHONE, "") ?: ""
        set(value) = prefs.edit().putString(KEY_OWNER_PHONE, value).apply()

    var cancelPin: String
        get() = prefs.getString(KEY_PIN, "") ?: ""
        set(value) = prefs.edit().putString(KEY_PIN, value).apply()

    var customVoiceMessage: String
        get() = prefs.getString(KEY_VOICE_MSG, DEFAULT_VOICE_MESSAGE) ?: DEFAULT_VOICE_MESSAGE
        set(value) = prefs.edit().putString(KEY_VOICE_MSG, value).apply()

    var repeatIntervalSeconds: Int
        get() = prefs.getInt(KEY_REPEAT_INTERVAL, 15)
        set(value) = prefs.edit().putInt(KEY_REPEAT_INTERVAL, value).apply()

    var locationUpdateIntervalSeconds: Int
        get() = prefs.getInt(KEY_LOC_INTERVAL, 30)
        set(value) = prefs.edit().putInt(KEY_LOC_INTERVAL, value).apply()

    var isProtectionArmed: Boolean
        get() = prefs.getBoolean(KEY_ARMED, false)
        set(value) = prefs.edit().putBoolean(KEY_ARMED, value).apply()

    /** Timestamp (epoch ms) do último acionamento aceito pela palavra-chave — usado para
     *  descartar ativações duplicadas vindas de partes repetidas do mesmo SMS, de
     *  broadcasts entregues duas vezes (dual-SIM / algumas ROMs) ou de SMS repetidos. */
    var lastTriggerMillis: Long
        get() = prefs.getLong(KEY_LAST_TRIGGER, 0L)
        set(value) = prefs.edit().putLong(KEY_LAST_TRIGGER, value).apply()

    /** URL base do backend próprio (ex.: https://api.seudominio.com). Vazio = backend não configurado. */
    var backendBaseUrl: String
        get() = prefs.getString(KEY_BACKEND_URL, "") ?: ""
        set(value) = prefs.edit().putString(KEY_BACKEND_URL, value).apply()

    /** Token de autenticação (Bearer) para o backend próprio. */
    var backendApiToken: String
        get() = prefs.getString(KEY_BACKEND_TOKEN, "") ?: ""
        set(value) = prefs.edit().putString(KEY_BACKEND_TOKEN, value).apply()

    /** Identificador único deste dispositivo perante o backend (gerado uma vez, estável). */
    var deviceId: String
        get() = prefs.getString(KEY_DEVICE_ID, "") ?: ""
        set(value) = prefs.edit().putString(KEY_DEVICE_ID, value).apply()

    fun isConfigured(): Boolean = keyword.isNotBlank() && ownerPhone.isNotBlank() && cancelPin.isNotBlank()

    fun isBackendConfigured(): Boolean = backendBaseUrl.isNotBlank()

    companion object {
        private const val KEY_KEYWORD = "keyword"
        private const val KEY_CASE_SENSITIVE = "case_sensitive"
        private const val KEY_MODE = "default_mode"
        private const val KEY_OWNER_PHONE = "owner_phone"
        private const val KEY_PIN = "cancel_pin"
        private const val KEY_VOICE_MSG = "voice_message"
        private const val KEY_REPEAT_INTERVAL = "repeat_interval_s"
        private const val KEY_LOC_INTERVAL = "loc_interval_s"
        private const val KEY_ARMED = "protection_armed"
        private const val KEY_LAST_TRIGGER = "last_trigger_millis"
        private const val KEY_BACKEND_URL = "backend_base_url"
        private const val KEY_BACKEND_TOKEN = "backend_api_token"
        private const val KEY_DEVICE_ID = "device_id"

        const val DEFAULT_VOICE_MESSAGE =
            "CELULAR ROUBADO! CELULAR ROUBADO! ESTE APARELHO ESTÁ SENDO RASTREADO. " +
                "A LOCALIZAÇÃO ESTÁ SENDO COMPARTILHADA COM O PROPRIETÁRIO."
    }
}
