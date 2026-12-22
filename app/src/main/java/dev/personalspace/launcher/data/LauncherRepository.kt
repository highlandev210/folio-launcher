package dev.personalspace.launcher.data

import android.content.ComponentName
import android.content.Context
import android.content.pm.LauncherApps
import android.os.Handler
import android.os.Looper
import android.os.UserHandle
import android.os.UserManager
import dagger.hilt.android.qualifiers.ApplicationContext
import java.text.Collator
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.withContext

data class LaunchableApp(
    val component: ComponentName,
    val user: UserHandle,
    val label: String,
    val userSerial: Long,
    val isSelf: Boolean = false,
) {
    val id: String = "${component.flattenToString()}@${userSerial}"
    val packageName: String get() = component.packageName
    val section: String = label.firstOrNull()?.uppercaseChar()?.takeIf { it in 'A'..'Z' }?.toString() ?: "#"
}

@Singleton
open class LauncherRepository @Inject constructor(@ApplicationContext private val context: Context) {
    private val launcherApps = context.getSystemService(LauncherApps::class.java)
    private val userManager = context.getSystemService(UserManager::class.java)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    /** Installed launchable apps, sorted by label, kept current while anyone listens. */
    open val apps: StateFlow<List<LaunchableApp>?> = callbackFlow {
        val callback = object : LauncherApps.Callback() {
            override fun onPackageRemoved(packageName: String, user: UserHandle) { trySend(Unit) }
            override fun onPackageAdded(packageName: String, user: UserHandle) { trySend(Unit) }
            override fun onPackageChanged(packageName: String, user: UserHandle) { trySend(Unit) }
            override fun onPackagesAvailable(packageNames: Array<out String>, user: UserHandle, replacing: Boolean) { trySend(Unit) }
            override fun onPackagesUnavailable(packageNames: Array<out String>, user: UserHandle, replacing: Boolean) { trySend(Unit) }
        }
        launcherApps.registerCallback(callback, Handler(Looper.getMainLooper()))
        trySend(Unit)
        awaitClose { launcherApps.unregisterCallback(callback) }
    }.conflate().mapLatest { load() }
        .stateIn(scope, SharingStarted.WhileSubscribed(30_000), null)

    private suspend fun load(): List<LaunchableApp> = withContext(Dispatchers.IO) {
        val collator = Collator.getInstance(Locale.getDefault())
        userManager.userProfiles.flatMap { user ->
            try {
                launcherApps.getActivityList(null, user).map { info ->
                    val self = info.componentName.packageName == context.packageName
                    LaunchableApp(
                        info.componentName, user,
                        if (self) "personal space" else info.label.toString(),
                        userManager.getSerialNumberForUser(user), self,
                    )
                }
            } catch (_: SecurityException) {
                emptyList()
            }
        }.distinctBy { it.id }
            .sortedWith { first, second ->
                val order = collator.compare(first.label, second.label)
                if (order != 0) order else first.id.compareTo(second.id)
            }
    }

    fun launch(app: LaunchableApp) {
        launcherApps.startMainActivity(app.component, app.user, null, null)
    }

    fun appInfo(app: LaunchableApp) {
        launcherApps.startAppDetailsActivity(app.component, app.user, null, null)
    }

    fun labelFor(packageName: String): String = try {
        val info = context.packageManager.getApplicationInfo(packageName, 0)
        context.packageManager.getApplicationLabel(info).toString()
    } catch (_: Exception) {
        packageName
    }
}
