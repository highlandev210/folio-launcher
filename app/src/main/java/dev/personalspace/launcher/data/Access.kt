package dev.personalspace.launcher.data

import android.Manifest
import android.app.AppOpsManager
import android.app.NotificationManager
import android.app.role.RoleManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Process
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import dev.personalspace.launcher.service.HoldNotificationService

/** What personal space may use on this phone. */
data class AccessState(
    val isHome: Boolean = false,
    val usage: Boolean = false,
    val notificationListener: Boolean = false,
    val dnd: Boolean = false,
    val contacts: Boolean = false,
    val calendar: Boolean = false,
    val postNotifications: Boolean = false,
)

object Access {
    fun read(context: Context) = AccessState(
        isHome = isHome(context),
        usage = usageGranted(context),
        notificationListener = listenerGranted(context),
        dnd = context.getSystemService(NotificationManager::class.java).isNotificationPolicyAccessGranted,
        contacts = granted(context, Manifest.permission.READ_CONTACTS),
        calendar = granted(context, Manifest.permission.READ_CALENDAR),
        postNotifications = Build.VERSION.SDK_INT < 33 || granted(context, Manifest.permission.POST_NOTIFICATIONS),
    )

    fun granted(context: Context, permission: String) =
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

    fun isHome(context: Context): Boolean {
        val roles = context.getSystemService(RoleManager::class.java)
        return roles.isRoleAvailable(RoleManager.ROLE_HOME) && roles.isRoleHeld(RoleManager.ROLE_HOME)
    }

    fun usageGranted(context: Context): Boolean {
        val ops = context.getSystemService(AppOpsManager::class.java)
        val mode = ops.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
        return if (mode == AppOpsManager.MODE_DEFAULT) {
            context.checkCallingOrSelfPermission(Manifest.permission.PACKAGE_USAGE_STATS) == PackageManager.PERMISSION_GRANTED
        } else {
            mode == AppOpsManager.MODE_ALLOWED
        }
    }

    fun listenerGranted(context: Context) =
        context.packageName in NotificationManagerCompat.getEnabledListenerPackages(context)

    fun usageSettings(context: Context) = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)
        .setData(Uri.fromParts("package", context.packageName, null))

    fun listenerSettings(context: Context): Intent =
        if (Build.VERSION.SDK_INT >= 30) {
            Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS).putExtra(
                Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME,
                ComponentName(context, HoldNotificationService::class.java).flattenToString(),
            )
        } else {
            Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
        }

    fun dndSettings() = Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)

    fun appInfo(context: Context) = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
        .setData(Uri.fromParts("package", context.packageName, null))

    fun homeSettings() = Intent(Settings.ACTION_HOME_SETTINGS)

    /** Starts the first intent that resolves; falls back to App info. */
    fun open(context: Context, vararg intents: Intent) {
        for (intent in intents) {
            try {
                context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                return
            } catch (_: Exception) {
                // Try the next one.
            }
        }
        runCatching { context.startActivity(appInfo(context).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }
}
