package dev.personalspace.launcher.data

import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext

/** Screen time for today and this week. Times are in milliseconds. */
data class UsageSnapshot(
    val granted: Boolean = false,
    val todayTotal: Long = 0,
    val perPackage: Map<String, Long> = emptyMap(),
    val opens: Map<String, Int> = emptyMap(),
    val unlocks: Int = 0,
    /** Monday to Sunday. */
    val week: List<Long> = List(7) { 0L },
    val todayIndex: Int = 0,
    val loadedAt: Long = 0,
)

@Singleton
open class UsageRepository @Inject constructor(@ApplicationContext private val context: Context) {
    private val manager = context.getSystemService(UsageStatsManager::class.java)
    private val _snapshot = MutableStateFlow(UsageSnapshot())
    open val snapshot: StateFlow<UsageSnapshot> = _snapshot.asStateFlow()

    /** Packages that are not screen time: the system UI and this launcher while it is Home. */
    private val ignored = setOf("com.android.systemui", "android")

    open suspend fun refresh(): UsageSnapshot = withContext(Dispatchers.IO) {
        if (!Access.usageGranted(context)) {
            return@withContext UsageSnapshot(granted = false).also { _snapshot.value = it }
        }
        val zone = ZoneId.systemDefault()
        val today = LocalDate.now(zone)
        val now = System.currentTimeMillis()
        val todayStats = day(today.atStartOfDay(zone).toInstant().toEpochMilli(), now)
        val monday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val week = (0 until 7).map { offset ->
            val date = monday.plusDays(offset.toLong())
            when {
                date.isAfter(today) -> 0L
                date == today -> todayStats.total
                else -> day(
                    date.atStartOfDay(zone).toInstant().toEpochMilli(),
                    date.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli(),
                ).total
            }
        }
        UsageSnapshot(
            granted = true,
            todayTotal = todayStats.total,
            perPackage = todayStats.perPackage,
            opens = todayStats.opens,
            unlocks = todayStats.unlocks,
            week = week,
            todayIndex = today.dayOfWeek.value - 1,
            loadedAt = now,
        ).also { _snapshot.value = it }
    }

    private class DayStats(val total: Long, val perPackage: Map<String, Long>, val opens: Map<String, Int>, val unlocks: Int)

    private fun day(start: Long, end: Long): DayStats {
        val events = try {
            manager.queryEvents(start, end)
        } catch (_: Exception) {
            return DayStats(0, emptyMap(), emptyMap(), 0)
        }
        val time = HashMap<String, Long>()
        val opens = HashMap<String, Int>()
        var unlocks = 0
        var current: String? = null
        var since = start
        var screenOn = true
        val event = UsageEvents.Event()
        fun close(at: Long) {
            val pkg = current ?: return
            if (pkg !in ignored && screenOn) time[pkg] = (time[pkg] ?: 0L) + (at - since).coerceAtLeast(0)
            current = null
        }
        while (events.hasNextEvent()) {
            events.getNextEvent(event)
            when (event.eventType) {
                UsageEvents.Event.ACTIVITY_RESUMED -> {
                    if (current != event.packageName) {
                        close(event.timeStamp)
                        if (event.packageName !in ignored) opens[event.packageName] = (opens[event.packageName] ?: 0) + 1
                    } else {
                        close(event.timeStamp)
                    }
                    current = event.packageName
                    since = event.timeStamp
                }
                UsageEvents.Event.ACTIVITY_PAUSED, UsageEvents.Event.ACTIVITY_STOPPED -> {
                    if (event.packageName == current) close(event.timeStamp)
                }
                UsageEvents.Event.SCREEN_NON_INTERACTIVE -> {
                    close(event.timeStamp)
                    screenOn = false
                }
                UsageEvents.Event.SCREEN_INTERACTIVE -> screenOn = true
                UsageEvents.Event.KEYGUARD_HIDDEN -> unlocks++
            }
        }
        close(minOf(end, System.currentTimeMillis()))
        return DayStats(time.values.sum(), time, opens, unlocks)
    }

    /** Minutes used today for one package, from the last snapshot. */
    fun minutesToday(packageName: String): Int = ((snapshot.value.perPackage[packageName] ?: 0L) / 60_000L).toInt()
}
