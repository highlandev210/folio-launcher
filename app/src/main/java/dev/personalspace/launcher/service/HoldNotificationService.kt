package dev.personalspace.launcher.service

import android.app.Notification
import android.app.Person
import android.content.ComponentName
import android.content.Context
import android.os.Build
import android.provider.Telephony
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.telecom.TelecomManager
import dagger.hilt.android.AndroidEntryPoint
import dev.personalspace.launcher.data.ContactsRepository
import dev.personalspace.launcher.data.HeldRepository
import dev.personalspace.launcher.data.HoldMode
import dev.personalspace.launcher.data.LauncherSettings
import dev.personalspace.launcher.data.LiveNotification
import dev.personalspace.launcher.data.NotificationBridge
import dev.personalspace.launcher.data.SettingsStore
import dev.personalspace.launcher.data.db.HeldEntity
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Holds notifications until the next delivery, and during Focus.
 * Calls, alarms, Home favourites, starred contacts and sign-in codes ring through;
 * during Focus, the allowed apps, with Messages from starred contacts only.
 */
@AndroidEntryPoint
class HoldNotificationService : NotificationListenerService() {
    @Inject lateinit var settingsStore: SettingsStore
    @Inject lateinit var held: HeldRepository
    @Inject lateinit var contacts: ContactsRepository

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private lateinit var settings: StateFlow<LauncherSettings>

    override fun onCreate() {
        super.onCreate()
        settings = settingsStore.settings.stateIn(scope, SharingStarted.Eagerly, LauncherSettings())
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    override fun onListenerConnected() {
        NotificationBridge.setConnected(true)
        publishActive()
    }

    override fun onListenerDisconnected() {
        NotificationBridge.setConnected(false)
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        scope.launch {
            if (shouldHold(sbn)) hold(sbn)
            publishActive()
        }
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification) {
        scope.launch { publishActive() }
    }

    private fun publishActive() {
        val list = try {
            activeNotifications?.toList().orEmpty()
        } catch (_: Exception) {
            emptyList()
        }
        NotificationBridge.setActive(
            list.filter { it.packageName != packageName && !isGroupSummary(it) && !isOngoing(it) }
                .map { sbn ->
                    val extras = sbn.notification.extras
                    LiveNotification(
                        sbn.key, sbn.packageName,
                        extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty(),
                        (extras.getCharSequence(Notification.EXTRA_TEXT) ?: extras.getCharSequence(Notification.EXTRA_BIG_TEXT))?.toString().orEmpty(),
                        sbn.postTime,
                    )
                }
                .sortedByDescending { it.postedAt },
        )
    }

    private fun isGroupSummary(sbn: StatusBarNotification) = sbn.notification.flags and Notification.FLAG_GROUP_SUMMARY != 0
    private fun isOngoing(sbn: StatusBarNotification) =
        sbn.notification.flags and (Notification.FLAG_ONGOING_EVENT or Notification.FLAG_FOREGROUND_SERVICE) != 0 || !sbn.isClearable

    private fun shouldHold(sbn: StatusBarNotification): Boolean {
        val s = settings.value
        val focus = s.focus?.takeIf { it.endsAt > System.currentTimeMillis() }
        if (s.holdMode == HoldMode.Off && focus == null) return false
        if (sbn.packageName == packageName || isOngoing(sbn)) return false
        val n = sbn.notification
        val category = n.category
        if (category in setOf(
                Notification.CATEGORY_CALL, Notification.CATEGORY_ALARM, Notification.CATEGORY_NAVIGATION,
                Notification.CATEGORY_TRANSPORT, Notification.CATEGORY_SYSTEM, Notification.CATEGORY_SERVICE,
                Notification.CATEGORY_PROGRESS, Notification.CATEGORY_STOPWATCH, Notification.CATEGORY_MISSED_CALL,
            )
        ) return false
        if (sbn.packageName in systemPackages || sbn.packageName == dialerPackage()) return false
        if (looksLikeCode(n)) return false
        if (fromStarredContact(n)) return false
        val favouritePackages = s.favourites.map { ComponentName.unflattenFromString(it.substringBefore('@'))?.packageName }
        if (focus != null) {
            // During Focus, Messages rings through from favourite (starred) contacts only; those passed above.
            if (sbn.packageName == Telephony.Sms.getDefaultSmsPackage(this)) return true
            val allowed = focus.allowed.map { ComponentName.unflattenFromString(it.substringBefore('@'))?.packageName }
            return sbn.packageName !in allowed
        }
        return sbn.packageName !in favouritePackages
    }

    private suspend fun hold(sbn: StatusBarNotification) {
        if (isGroupSummary(sbn)) {
            cancelNotification(sbn.key)
            return
        }
        val extras = sbn.notification.extras
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val text = (extras.getCharSequence(Notification.EXTRA_TEXT) ?: extras.getCharSequence(Notification.EXTRA_BIG_TEXT))?.toString().orEmpty()
        sbn.notification.contentIntent?.let { NotificationBridge.intents[sbn.key] = it }
        held.hold(
            HeldEntity(
                notificationKey = sbn.key, packageName = sbn.packageName, appLabel = label(sbn.packageName),
                title = title, text = text, postedAt = sbn.postTime,
            ),
        )
        cancelNotification(sbn.key)
    }

    private fun label(pkg: String) = try {
        packageManager.getApplicationLabel(packageManager.getApplicationInfo(pkg, 0)).toString()
    } catch (_: Exception) {
        pkg
    }

    private fun dialerPackage(): String? = try {
        getSystemService(TelecomManager::class.java)?.defaultDialerPackage
    } catch (_: Exception) {
        null
    }

    private fun looksLikeCode(n: Notification): Boolean {
        val extras = n.extras
        val text = listOfNotNull(
            extras.getCharSequence(Notification.EXTRA_TITLE), extras.getCharSequence(Notification.EXTRA_TEXT),
        ).joinToString(" ")
        return codeWords.containsMatchIn(text) && codeDigits.containsMatchIn(text)
    }

    private fun fromStarredContact(n: Notification): Boolean {
        val people = if (Build.VERSION.SDK_INT >= 28) {
            @Suppress("DEPRECATION")
            n.extras.getParcelableArrayList<Person>(Notification.EXTRA_PEOPLE_LIST)?.mapNotNull { it.uri }.orEmpty()
        } else emptyList()
        return people.any { contacts.isStarred(it) }
    }

    companion object {
        private val systemPackages = setOf(
            "android", "com.android.systemui", "com.android.phone", "com.android.server.telecom",
            "com.google.android.dialer", "com.android.dialer", "com.google.android.deskclock", "com.android.deskclock",
        )
        private val codeWords = Regex("(?i)\\b(code|otp|passcode|verification|verify|2fa|one[- ]time)\\b")
        private val codeDigits = Regex("\\b\\d{4,8}\\b")

        fun isEnabled(context: Context) = dev.personalspace.launcher.data.Access.listenerGranted(context)
    }
}
