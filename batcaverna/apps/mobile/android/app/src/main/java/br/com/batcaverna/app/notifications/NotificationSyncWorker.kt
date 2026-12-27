package br.com.batcaverna.app.notifications

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import br.com.batcaverna.app.data.ApiClient
import br.com.batcaverna.app.data.SessionManager
import java.util.concurrent.TimeUnit

/**
 * Worker em segundo plano (WorkManager) que consulta novas notificações não lidas
 * do usuário no backend BatCaverna e dispara alertas nativos na barra do Android.
 */
class NotificationSyncWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val sessionManager = SessionManager(applicationContext)
        if (!sessionManager.isLoggedIn()) {
            return Result.success()
        }

        return try {
            val api = ApiClient.getApi(sessionManager) {}
            val response = api.getNotificacoes(apenasNaoLidas = "true")
            val itens = response.body()?.data?.notificacoes.orEmpty()
            if (response.isSuccessful && itens.isNotEmpty()) {
                BatNotificationHelper.notifyNewItems(applicationContext, itens)
            }
            Result.success()
        } catch (_: Exception) {
            Result.retry()
        }
    }

    companion object {
        private const val UNIQUE_WORK_NAME = "batcaverna_notification_sync"

        fun schedulePeriodicSync(context: Context) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()

            val request = PeriodicWorkRequestBuilder<NotificationSyncWorker>(
                15, TimeUnit.MINUTES
            )
                .setConstraints(constraints)
                .build()

            WorkManager.getInstance(context.applicationContext).enqueueUniquePeriodicWork(
                UNIQUE_WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request
            )
        }

        fun cancelPeriodicSync(context: Context) {
            WorkManager.getInstance(context.applicationContext)
                .cancelUniqueWork(UNIQUE_WORK_NAME)
        }
    }
}
