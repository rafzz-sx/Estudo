package br.com.batcaverna.app.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.graphics.Color
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import br.com.batcaverna.app.MainActivity
import br.com.batcaverna.app.R
import br.com.batcaverna.app.data.NotificacaoItem

/**
 * Gerenciador de Notificações Nativas Android do BatCaverna.
 *
 * Configura 3 canais distintos (Esquadrão/Amigos, Revisões & Metas, Avisos da Plataforma),
 * evita disparos duplicados via histórico persistido em SharedPreferences e cria PendingIntents
 * com deep-link direto para a tela correspondente ao tocar na notificação.
 */
object BatNotificationHelper {

    const val CHANNEL_AMIGOS = "bat_amigos_estudando"
    const val CHANNEL_ESTUDOS = "bat_revisoes_metas"
    const val CHANNEL_SISTEMA = "bat_sistema_avisos"

    const val EXTRA_TARGET_TAB = "bat_extra_target_tab"
    const val EXTRA_OPEN_NOTIFICATIONS = "bat_extra_open_notifications"
    const val EXTRA_START_STUDY = "bat_extra_start_study"

    private const val PREFS_NAME = "batcaverna_notif_tracker"
    private const val KEY_SEEN_IDS = "seen_notification_ids"
    private const val KEY_INITIALIZED = "tracker_initialized"

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return

        val canalAmigos = NotificationChannel(
            CHANNEL_AMIGOS,
            "Esquadrão & Amigos Estudando",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Alertas imediatos quando seus amigos iniciam uma sessão de estudos."
            enableLights(true)
            lightColor = Color.parseColor("#F5C518")
            enableVibration(true)
        }

        val canalEstudos = NotificationChannel(
            CHANNEL_ESTUDOS,
            "Revisões & Metas de Estudo",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Lembretes de revisões espaçadas, conquistas e metas diárias."
            enableLights(true)
            lightColor = Color.parseColor("#F5C518")
        }

        val canalSistema = NotificationChannel(
            CHANNEL_SISTEMA,
            "Avisos da Plataforma",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Comunicados oficiais, respostas de contestações e novidades."
        }

        manager.createNotificationChannel(canalAmigos)
        manager.createNotificationChannel(canalEstudos)
        manager.createNotificationChannel(canalSistema)
    }

    fun hasPermission(context: Context): Boolean {
        val runtimeGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
        return runtimeGranted && NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    /**
     * Dispara notificações nativas apenas para itens não lidos ainda nunca exibidos neste aparelho.
     */
    fun notifyNewItems(context: Context, items: List<NotificacaoItem>) {
        if (items.isEmpty()) return
        ensureChannels(context)

        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val initialized = prefs.getBoolean(KEY_INITIALIZED, false)
        val seenIds = prefs.getStringSet(KEY_SEEN_IDS, emptySet())?.toMutableSet() ?: mutableSetOf()

        val naoLidasNovas = items.filter { !it.lida && it.id.isNotBlank() && !seenIds.contains(it.id) }
        if (naoLidasNovas.isEmpty()) {
            if (!initialized) prefs.edit().putBoolean(KEY_INITIALIZED, true).apply()
            return
        }

        // Na primeira sincronização após login/instalação, exibe no máximo a notificação mais recente
        // para evitar inundar a barra de notificações com histórico antigo.
        val paraExibir = if (!initialized) naoLidasNovas.take(1) else naoLidasNovas.take(5)

        if (hasPermission(context)) {
            paraExibir.forEach { item ->
                postSingleNotification(context, item)
            }
        }

        naoLidasNovas.forEach { seenIds.add(it.id) }
        val trimmed = if (seenIds.size > 150) {
            seenIds.toList().takeLast(150).toSet()
        } else {
            seenIds
        }

        prefs.edit()
            .putBoolean(KEY_INITIALIZED, true)
            .putStringSet(KEY_SEEN_IDS, trimmed)
            .apply()
    }

    private fun postSingleNotification(context: Context, item: NotificacaoItem) {
        val channelId = when {
            item.ehAmigoEstudando -> CHANNEL_AMIGOS
            item.tipo.contains("revis", ignoreCase = true) ||
                item.tipo.contains("meta", ignoreCase = true) ||
                item.tipo.contains("conquista", ignoreCase = true) -> CHANNEL_ESTUDOS
            else -> CHANNEL_SISTEMA
        }

        val targetTab = when {
            item.ehAmigoEstudando -> "inicio"
            item.tipo.contains("revis", ignoreCase = true) -> "revisoes"
            item.tipo.contains("quest", ignoreCase = true) -> "questoes"
            else -> "inicio"
        }

        val tapIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_TARGET_TAB, targetTab)
            putExtra(EXTRA_OPEN_NOTIFICATIONS, !item.ehAmigoEstudando)
        }

        val notifId = item.id.hashCode()
        val pendingTap = PendingIntent.getActivity(
            context,
            notifId,
            tapIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val largeIcon = runCatching {
            BitmapFactory.decodeResource(context.resources, R.drawable.bat_logo)
        }.getOrNull()

        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setLargeIcon(largeIcon)
            .setColor(Color.parseColor("#F5C518"))
            .setContentTitle(item.titulo.ifBlank { "BatCaverna" })
            .setContentText(item.mensagem)
            .setStyle(NotificationCompat.BigTextStyle().bigText(item.mensagem))
            .setPriority(
                if (channelId == CHANNEL_AMIGOS) NotificationCompat.PRIORITY_HIGH
                else NotificationCompat.PRIORITY_DEFAULT
            )
            .setAutoCancel(true)
            .setContentIntent(pendingTap)

        // Ação direta de 1 toque quando um amigo começa a estudar
        if (item.ehAmigoEstudando) {
            val combatIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(EXTRA_TARGET_TAB, "inicio")
                putExtra(EXTRA_START_STUDY, true)
                putExtra(EXTRA_OPEN_NOTIFICATIONS, false)
            }
            val combatPending = PendingIntent.getActivity(
                context,
                notifId + 17,
                combatIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            builder.addAction(0, "Entrar em Combate", combatPending)
        }

        try {
            NotificationManagerCompat.from(context).notify(notifId, builder.build())
        } catch (_: SecurityException) {
            // Permissão revogada pelo usuário no sistema
        }
    }

    /**
     * Dispara uma notificação nativa de teste na barra do Android para validação imediata no aparelho.
     */
    fun sendTestNotification(context: Context): Boolean {
        ensureChannels(context)
        if (!hasPermission(context)) return false

        val tapIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_TARGET_TAB, "inicio")
            putExtra(EXTRA_OPEN_NOTIFICATIONS, true)
        }
        val pendingTap = PendingIntent.getActivity(
            context,
            9091,
            tapIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val largeIcon = runCatching {
            BitmapFactory.decodeResource(context.resources, R.drawable.bat_logo)
        }.getOrNull()

        val notification = NotificationCompat.Builder(context, CHANNEL_AMIGOS)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setLargeIcon(largeIcon)
            .setColor(Color.parseColor("#F5C518"))
            .setContentTitle("⚔️ Soldado em Combate • BatCaverna")
            .setContentText("Notificações nativas ativas! Você receberá alertas aqui sempre que amigos começarem a estudar.")
            .setStyle(
                NotificationCompat.BigTextStyle().bigText(
                    "Notificações nativas ativas! Sempre que amigos do seu esquadrão iniciarem uma sessão de estudos ou surgirem avisos importantes, você será alertado diretamente na barra do Android."
                )
            )
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pendingTap)
            .build()

        return try {
            NotificationManagerCompat.from(context).notify(9091, notification)
            true
        } catch (_: SecurityException) {
            false
        }
    }

    fun clearHistory(context: Context) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .clear()
            .apply()
    }
}
