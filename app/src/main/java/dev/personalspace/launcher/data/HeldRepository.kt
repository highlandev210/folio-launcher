package dev.personalspace.launcher.data

import android.app.PendingIntent
import dev.personalspace.launcher.data.db.HeldEntity
import dev.personalspace.launcher.data.db.SpaceDatabase
import java.time.LocalTime
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** A notification still showing in the shade, used for Home lines and counts. */
data class LiveNotification(val key: String, val packageName: String, val title: String, val text: String, val postedAt: Long)

/** Shared state between the notification listener and the UI. */
object NotificationBridge {
    private val _active = MutableStateFlow<List<LiveNotification>>(emptyList())
    val active: StateFlow<List<LiveNotification>> = _active.asStateFlow()
    private val _connected = MutableStateFlow(false)
    val connected: StateFlow<Boolean> = _connected.asStateFlow()
    val intents = java.util.concurrent.ConcurrentHashMap<String, PendingIntent>()

    fun setActive(list: List<LiveNotification>) { _active.value = list }
    fun setConnected(value: Boolean) { _connected.value = value }
}

/** One app's held notifications, newest first. */
data class HeldGroup(
    val packageName: String,
    val appLabel: String,
    val items: List<HeldEntity>,
) {
    val latest get() = items.first()
}

object Delivery {
    val slots: List<LocalTime> = listOf(LocalTime.NOON, LocalTime.of(18, 0))

    fun next(mode: HoldMode, now: ZonedDateTime = ZonedDateTime.now()): ZonedDateTime? = when (mode) {
        HoldMode.Off -> null
        HoldMode.Hourly -> now.truncatedTo(ChronoUnit.HOURS).plusHours(1)
        HoldMode.TwiceDaily -> {
            val today = slots.map { now.toLocalDate().atTime(it).atZone(now.zone) }.firstOrNull { it.isAfter(now) }
            today ?: now.toLocalDate().plusDays(1).atTime(slots.first()).atZone(now.zone)
        }
    }
}

@Singleton
class HeldRepository @Inject constructor(db: SpaceDatabase) {
    private val dao = db.held()
    val held = dao.held()

    suspend fun hold(item: HeldEntity) {
        dao.deleteKey(item.notificationKey)
        dao.insert(item)
    }

    suspend fun restore(items: List<HeldEntity>) {
        items.forEach { dao.insert(it.copy(id = 0)) }
    }

    suspend fun count() = dao.count()
    suspend fun clear() { dao.clear(); NotificationBridge.intents.clear() }
    suspend fun dismissPackage(packageName: String) = dao.deletePackage(packageName)
    suspend fun dismiss(key: String) { dao.deleteKey(key); NotificationBridge.intents.remove(key) }

    companion object {
        fun group(items: List<HeldEntity>): List<HeldGroup> = items.groupBy { it.packageName }
            .map { (pkg, list) -> HeldGroup(pkg, list.first().appLabel, list.sortedByDescending { it.postedAt }) }
            .sortedByDescending { it.latest.postedAt }
    }
}
