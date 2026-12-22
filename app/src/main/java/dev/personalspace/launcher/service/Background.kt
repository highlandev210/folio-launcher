package dev.personalspace.launcher.service

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import dev.personalspace.launcher.MainActivity
import dev.personalspace.launcher.R
import dev.personalspace.launcher.data.Access
import dev.personalspace.launcher.data.Delivery
import dev.personalspace.launcher.data.FocusSession
import dev.personalspace.launcher.data.HeldRepository
import dev.personalspace.launcher.data.HoldMode
import dev.personalspace.launcher.data.SettingsStore
import dev.personalspace.launcher.data.SpaceRepository
import java.time.Duration
import java.time.ZonedDateTime
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

@EntryPoint
@InstallIn(SingletonComponent::class)
interface WorkerEntryPoint {
    fun settings(): SettingsStore
    fun space(): SpaceRepository
    fun held(): HeldRepository
    fun focus(): FocusController
    fun scheduler(): Scheduler
}

private fun Context.entry() = EntryPointAccessors.fromApplication(applicationContext, WorkerEntryPoint::class.java)

object Channels {
    const val HELD = "held"
    const val FOCUS = "focus"

    fun create(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(HELD, "Held notifications", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "Tells you when held notifications are ready."
            },
        )
        manager.createNotificationChannel(
            NotificationChannel(FOCUS, "Focus", NotificationManager.IMPORTANCE_LOW).apply {
                description = "Shows when a Focus session ends."
            },
        )
    }

    fun post(context: Context, channel: String, id: Int, title: String, text: String, open: String) {
        if (!Access.granted(context, Manifest.permission.POST_NOTIFICATIONS) && android.os.Build.VERSION.SDK_INT >= 33) return
        val intent = PendingIntent.getActivity(
            context, id,
            Intent(context, MainActivity::class.java).putExtra(MainActivity.EXTRA_OPEN, open)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val notification = NotificationCompat.Builder(context, channel)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(text)
            .setContentIntent(intent)
            .setAutoCancel(true)
            .build()
        try {
            NotificationManagerCompat.from(context).notify(id, notification)
        } catch (_: SecurityException) {
        }
    }
}

@Singleton
open class Scheduler @Inject constructor(@ApplicationContext private val context: Context) {
    private val work get() = WorkManager.getInstance(context)

    open fun scheduleSync(intervalMinutes: Int) {
        if (intervalMinutes <= 0) {
            work.cancelUniqueWork(SYNC); return
        }
        val request = PeriodicWorkRequestBuilder<SyncWorker>(intervalMinutes.toLong().coerceAtLeast(15), TimeUnit.MINUTES)
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .build()
        work.enqueueUniquePeriodicWork(SYNC, ExistingPeriodicWorkPolicy.UPDATE, request)
    }

    open fun syncNow() {
        work.enqueueUniqueWork(
            "$SYNC-now", ExistingWorkPolicy.REPLACE,
            OneTimeWorkRequestBuilder<SyncWorker>()
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .build(),
        )
    }

    open fun scheduleDelivery(mode: HoldMode) {
        val next = Delivery.next(mode)
        if (next == null) {
            work.cancelUniqueWork(DELIVERY); return
        }
        val delay = Duration.between(ZonedDateTime.now(), next).toMillis().coerceAtLeast(0)
        work.enqueueUniqueWork(
            DELIVERY, ExistingWorkPolicy.REPLACE,
            OneTimeWorkRequestBuilder<DeliveryWorker>().setInitialDelay(delay, TimeUnit.MILLISECONDS).build(),
        )
    }

    open fun scheduleFocusEnd(endsAt: Long?) {
        if (endsAt == null) {
            work.cancelUniqueWork(FOCUS); return
        }
        val delay = (endsAt - System.currentTimeMillis()).coerceAtLeast(0)
        work.enqueueUniqueWork(
            FOCUS, ExistingWorkPolicy.REPLACE,
            OneTimeWorkRequestBuilder<FocusEndWorker>().setInitialDelay(delay, TimeUnit.MILLISECONDS).build(),
        )
    }

    companion object {
        const val SYNC = "sync"
        const val DELIVERY = "held-delivery"
        const val FOCUS = "focus-end"
    }
}

@Singleton
class FocusController @Inject constructor(
    @ApplicationContext private val context: Context,
    private val settings: SettingsStore,
    private val scheduler: Scheduler,
) {
    private val notifications get() = context.getSystemService(NotificationManager::class.java)

    suspend fun start(minutes: Int, item: String?, source: String?, allowed: Set<String>): FocusSession {
        val now = System.currentTimeMillis()
        val previous = notifications.currentInterruptionFilter
        var changed = false
        if (notifications.isNotificationPolicyAccessGranted) {
            try {
                notifications.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_PRIORITY)
                changed = true
            } catch (_: SecurityException) {
            }
        }
        val session = FocusSession(now, now + minutes * 60_000L, item, source, allowed, changed, previous)
        settings.setFocus(session)
        scheduler.scheduleFocusEnd(session.endsAt)
        return session
    }

    suspend fun end(finished: Boolean = false) {
        val session = settings.current().focus ?: return
        if (session.changedDnd && notifications.isNotificationPolicyAccessGranted) {
            try {
                val restore = if (session.previousFilter == NotificationManager.INTERRUPTION_FILTER_UNKNOWN) {
                    NotificationManager.INTERRUPTION_FILTER_ALL
                } else session.previousFilter
                notifications.setInterruptionFilter(restore)
            } catch (_: SecurityException) {
            }
        }
        settings.setFocus(null)
        scheduler.scheduleFocusEnd(null)
        if (finished) {
            Channels.post(context, Channels.FOCUS, 2, "Focus finished", session.item ?: "Time for a break.", "home")
        }
    }

    /** Ends a session whose time has passed, for example after a restart. */
    suspend fun endIfExpired() {
        val session = settings.current().focus ?: return
        if (session.endsAt <= System.currentTimeMillis()) end(finished = false)
    }
}

class SyncWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val entry = applicationContext.entry()
        entry.space().refreshFeeds()
        entry.space().refreshCalendars()
        entry.settings().markRssChecked(System.currentTimeMillis())
        return Result.success()
    }
}

class DeliveryWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val entry = applicationContext.entry()
        val settings = entry.settings().current()
        val count = entry.held().count()
        if (count > 0 && settings.holdMode != HoldMode.Off) {
            val text = if (count == 1) "1 notification is ready." else "$count notifications are ready."
            Channels.post(applicationContext, Channels.HELD, 1, "Held notifications", text, "held")
        }
        entry.scheduler().scheduleDelivery(settings.holdMode)
        return Result.success()
    }
}

class FocusEndWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val entry = applicationContext.entry()
        val session = entry.settings().current().focus ?: return Result.success()
        if (session.endsAt <= System.currentTimeMillis() + 5_000) entry.focus().end(finished = true)
        else entry.scheduler().scheduleFocusEnd(session.endsAt)
        return Result.success()
    }
}
