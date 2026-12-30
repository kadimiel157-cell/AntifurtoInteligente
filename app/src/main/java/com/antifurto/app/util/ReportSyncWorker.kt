package com.antifurto.app.util

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.antifurto.app.db.AppDatabase

/**
 * ETAPA 7 — Compartilhamento / tratamento de falha de internet (seção 9).
 * Reenvia, com backoff automático do WorkManager, os eventos que não foram
 * confirmados como entregues ao proprietário.
 */
class ReportSyncWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        if (!NetworkUtil.isConnected(applicationContext)) return Result.retry()

        val dao = AppDatabase.get(applicationContext).eventDao()
        val pending = dao.pendingSync()
        var allOk = true

        for (event in pending) {
            val sent = ReportSender(applicationContext).sendEventSummary(event)
            if (sent) dao.markSynced(event.id) else allOk = false
        }
        return if (allOk) Result.success() else Result.retry()
    }
}
