package dev.personalspace.launcher.data

import android.content.Context
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.annotation.VisibleForTesting
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

private val Context.launcherDataStore by preferencesDataStore(name = "launcher")

enum class HoldMode { Off, TwiceDaily, Hourly }
enum class ThemeMode { System, Light, Dark }
enum class AppThemeStyle { Editorial, Expressive, Warm }

/** A Focus session that is running. */
data class FocusSession(
    val startedAt: Long,
    val endsAt: Long,
    val item: String?,
    val itemSource: String?,
    val allowed: Set<String>,
    val changedDnd: Boolean,
    val previousFilter: Int,
)

data class LauncherSettings(
    val favourites: List<String> = emptyList(),
    val hidden: Set<String> = emptySet(),
    val onboarded: Boolean = false,
    val pauseEnabled: Boolean = true,
    val pausedApps: Map<String, Int> = emptyMap(),
    val limits: Map<String, Int> = emptyMap(),
    val holdMode: HoldMode = HoldMode.TwiceDaily,
    val weekStartsMonday: Boolean = false,
    val showCompleted: Boolean = true,
    val rssIntervalMinutes: Int = 60,
    val lastRssCheck: Long = 0,
    val focus: FocusSession? = null,
    val focusMinutes: Int = 25,
    val focusAllowed: Set<String>? = null,
    val focusItem: String? = null,
    val focusItemSource: String? = null,
    val themeMode: ThemeMode = ThemeMode.System,
    val themeStyle: AppThemeStyle = AppThemeStyle.Editorial,
    val recentApps: List<String> = emptyList(),
    val pausesHonouredDay: Long = 0,
    val pausesHonouredCount: Int = 0,
) {
    fun pauseFor(appId: String): Int = if (pauseEnabled) pausedApps[appId] ?: 0 else 0
    fun limitFor(appId: String): Int = limits[appId] ?: 0
    fun pausesHonouredToday(epochDay: Long): Int = if (pausesHonouredDay == epochDay) pausesHonouredCount else 0

    /** The global pause choice shown in Launcher settings: 0, 5 or 15. */
    val globalPause: Int
        get() = if (!pauseEnabled) 0 else pausedApps.values.filter { it > 0 }
            .groupingBy { it }.eachCount().maxByOrNull { it.value }?.key ?: 5
}

@Singleton
class SettingsStore internal constructor(private val store: DataStore<Preferences>) {
    @Inject constructor(@ApplicationContext context: Context) : this(context.launcherDataStore)

    /** Clears every setting. The DataStore lives for the whole process, so tests start from here. */
    @VisibleForTesting
    internal suspend fun reset() {
        store.edit { it.clear() }
    }

    private object Keys {
        val favourites = stringPreferencesKey("favourites")
        val hidden = stringSetPreferencesKey("hidden")
        val onboarded = booleanPreferencesKey("onboarded")
        val pauseEnabled = booleanPreferencesKey("pause_enabled")
        val pausedApps = stringPreferencesKey("paused_apps")
        val limits = stringPreferencesKey("limits")
        val holdMode = stringPreferencesKey("hold_mode")
        val weekStartsMonday = booleanPreferencesKey("week_starts_monday")
        val showCompleted = booleanPreferencesKey("show_completed")
        val rssInterval = intPreferencesKey("rss_interval")
        val lastRssCheck = longPreferencesKey("last_rss_check")
        val focus = stringPreferencesKey("focus_session")
        val focusMinutes = intPreferencesKey("focus_minutes")
        val focusAllowed = stringSetPreferencesKey("focus_allowed")
        val focusItem = stringPreferencesKey("focus_item")
        val focusItemSource = stringPreferencesKey("focus_item_source")
        val themeMode = stringPreferencesKey("theme_mode")
        val themeStyle = stringPreferencesKey("theme_style")
        val recentApps = stringPreferencesKey("recent_apps")
        val pausesHonouredDay = longPreferencesKey("pauses_honoured_day")
        val pausesHonouredCount = intPreferencesKey("pauses_honoured_count")
    }

    val settings: Flow<LauncherSettings> = store.data
        .catch { error -> if (error is IOException) emit(emptyPreferences()) else throw error }
        .map(::decode)

    suspend fun current(): LauncherSettings = settings.first()

    private fun decode(p: Preferences): LauncherSettings {
        val hidden = p[Keys.hidden].orEmpty()
        return LauncherSettings(
            favourites = decodeList(p[Keys.favourites]).filterNot { it in hidden },
            hidden = hidden,
            onboarded = p[Keys.onboarded] ?: false,
            pauseEnabled = p[Keys.pauseEnabled] ?: true,
            pausedApps = decodeMap(p[Keys.pausedApps]),
            limits = decodeMap(p[Keys.limits]),
            holdMode = p[Keys.holdMode]?.let { runCatching { HoldMode.valueOf(it) }.getOrNull() } ?: HoldMode.TwiceDaily,
            weekStartsMonday = p[Keys.weekStartsMonday] ?: false,
            showCompleted = p[Keys.showCompleted] ?: true,
            rssIntervalMinutes = p[Keys.rssInterval] ?: 60,
            lastRssCheck = p[Keys.lastRssCheck] ?: 0,
            focus = decodeFocus(p[Keys.focus]),
            focusMinutes = p[Keys.focusMinutes] ?: 25,
            focusAllowed = p[Keys.focusAllowed],
            focusItem = p[Keys.focusItem],
            focusItemSource = p[Keys.focusItemSource],
            themeMode = p[Keys.themeMode]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() } ?: ThemeMode.System,
            themeStyle = p[Keys.themeStyle]?.let { runCatching { AppThemeStyle.valueOf(it) }.getOrNull() } ?: AppThemeStyle.Editorial,
            recentApps = decodeList(p[Keys.recentApps], max = MAX_RECENT),
            pausesHonouredDay = p[Keys.pausesHonouredDay] ?: 0,
            pausesHonouredCount = p[Keys.pausesHonouredCount] ?: 0,
        )
    }

    private suspend fun edit(block: (MutablePreferences) -> Unit) {
        store.edit { block(it) }
    }

    suspend fun setFavourite(id: String, favourite: Boolean, availableIds: Set<String>) = edit { p ->
        val current = decodeList(p[Keys.favourites]).filter { it in availableIds }
        val updated = if (favourite) (current + id).distinct().take(MAX_FAVOURITES) else current - id
        p[Keys.favourites] = JSONArray(updated).toString()
        if (favourite) p[Keys.hidden] = p[Keys.hidden].orEmpty() - id
    }

    /** Moves a favourite; returns nothing. Offset -1 moves it up one place, Int.MIN_VALUE to the top. */
    suspend fun moveFavourite(id: String, offset: Int) = edit { p ->
        val current = decodeList(p[Keys.favourites]).toMutableList()
        val index = current.indexOf(id)
        if (index < 0) return@edit
        val destination = if (offset == Int.MIN_VALUE) 0 else (index + offset).coerceIn(0, current.lastIndex)
        current.add(destination, current.removeAt(index))
        p[Keys.favourites] = JSONArray(current).toString()
    }

    suspend fun setHidden(id: String, hidden: Boolean) = edit { p ->
        val current = p[Keys.hidden].orEmpty()
        p[Keys.hidden] = if (hidden) current + id else current - id
        if (hidden) p[Keys.favourites] = JSONArray(decodeList(p[Keys.favourites]) - id).toString()
    }

    suspend fun setOnboarded() = edit { it[Keys.onboarded] = true }

    suspend fun setPause(appId: String, seconds: Int) = edit { p ->
        val map = decodeMap(p[Keys.pausedApps]).toMutableMap()
        if (seconds <= 0) map.remove(appId) else map[appId] = seconds
        p[Keys.pausedApps] = encodeMap(map)
        if (seconds > 0) p[Keys.pauseEnabled] = true
    }

    suspend fun setGlobalPause(seconds: Int) = edit { p ->
        p[Keys.pauseEnabled] = seconds > 0
        if (seconds > 0) {
            p[Keys.pausedApps] = encodeMap(decodeMap(p[Keys.pausedApps]).mapValues { seconds })
        }
    }

    suspend fun setLimit(appId: String, minutes: Int) = edit { p ->
        val map = decodeMap(p[Keys.limits]).toMutableMap()
        if (minutes <= 0) map.remove(appId) else map[appId] = minutes
        p[Keys.limits] = encodeMap(map)
    }

    suspend fun setHoldMode(mode: HoldMode) = edit { it[Keys.holdMode] = mode.name }
    suspend fun setWeekStartsMonday(monday: Boolean) = edit { it[Keys.weekStartsMonday] = monday }
    suspend fun setShowCompleted(show: Boolean) = edit { it[Keys.showCompleted] = show }
    suspend fun setRssInterval(minutes: Int) = edit { it[Keys.rssInterval] = minutes }
    suspend fun markRssChecked(at: Long) = edit { it[Keys.lastRssCheck] = at }
    suspend fun setFocusMinutes(minutes: Int) = edit { it[Keys.focusMinutes] = minutes }
    suspend fun setFocusAllowed(allowed: Set<String>) = edit { it[Keys.focusAllowed] = allowed }

    suspend fun setFocusItem(item: String?, source: String?) = edit { p ->
        if (item == null) {
            p.remove(Keys.focusItem); p.remove(Keys.focusItemSource)
        } else {
            p[Keys.focusItem] = item
            if (source != null) p[Keys.focusItemSource] = source else p.remove(Keys.focusItemSource)
        }
    }

    suspend fun setFocus(session: FocusSession?) = edit { p ->
        if (session == null) p.remove(Keys.focus) else p[Keys.focus] = encodeFocus(session)
    }

    suspend fun setThemeMode(mode: ThemeMode) = edit { it[Keys.themeMode] = mode.name }
    suspend fun setThemeStyle(style: AppThemeStyle) = edit { it[Keys.themeStyle] = style.name }

    suspend fun recordRecentApp(appId: String) = edit { p ->
        val current = decodeList(p[Keys.recentApps], max = MAX_RECENT)
        val updated = (listOf(appId) + current.filterNot { it == appId }).take(MAX_RECENT)
        p[Keys.recentApps] = JSONArray(updated).toString()
    }

    suspend fun recordPauseHonoured(todayEpochDay: Long) = edit { p ->
        val day = p[Keys.pausesHonouredDay] ?: 0L
        val count = if (day == todayEpochDay) (p[Keys.pausesHonouredCount] ?: 0) + 1 else 1
        p[Keys.pausesHonouredDay] = todayEpochDay
        p[Keys.pausesHonouredCount] = count
    }

    private fun decodeList(value: String?, max: Int = MAX_FAVOURITES): List<String> = try {
        val array = JSONArray(value ?: "[]")
        (0 until array.length()).mapNotNull { array.optString(it).takeIf(String::isNotBlank) }.distinct().take(max)
    } catch (_: JSONException) {
        emptyList()
    }

    private fun decodeMap(value: String?): Map<String, Int> = try {
        val json = JSONObject(value ?: "{}")
        json.keys().asSequence().associateWith { json.optInt(it) }
    } catch (_: JSONException) {
        emptyMap()
    }

    private fun encodeMap(map: Map<String, Int>) = JSONObject(map as Map<*, *>).toString()

    private fun encodeFocus(s: FocusSession) = JSONObject()
        .put("startedAt", s.startedAt).put("endsAt", s.endsAt)
        .put("item", s.item ?: JSONObject.NULL).put("itemSource", s.itemSource ?: JSONObject.NULL)
        .put("allowed", JSONArray(s.allowed.toList()))
        .put("changedDnd", s.changedDnd).put("previousFilter", s.previousFilter)
        .toString()

    private fun decodeFocus(value: String?): FocusSession? = try {
        value?.let {
            val json = JSONObject(it)
            val allowed = json.optJSONArray("allowed")
            FocusSession(
                startedAt = json.optLong("startedAt"),
                endsAt = json.getLong("endsAt"),
                item = json.optString("item").takeIf { s -> !json.isNull("item") && s.isNotBlank() },
                itemSource = json.optString("itemSource").takeIf { s -> !json.isNull("itemSource") && s.isNotBlank() },
                allowed = (0 until (allowed?.length() ?: 0)).map { i -> allowed!!.getString(i) }.toSet(),
                changedDnd = json.optBoolean("changedDnd"),
                previousFilter = json.optInt("previousFilter", 1),
            )
        }
    } catch (_: JSONException) {
        null
    }

    companion object {
        const val MAX_FAVOURITES = 6
        const val MAX_RECENT = 6
    }
}
