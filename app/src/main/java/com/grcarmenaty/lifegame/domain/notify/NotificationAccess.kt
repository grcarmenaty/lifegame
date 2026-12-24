package com.grcarmenaty.lifegame.domain.notify

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat

/** What Android itself allows, as opposed to the in-app switches. */
object NotificationAccess {

    /** False too when only our channel was silenced from a notification. */
    fun isAllowed(context: Context): Boolean {
        val manager = NotificationManagerCompat.from(context)
        val channel = manager.getNotificationChannelCompat(NotificationChannels.DAEMON_NUDGES)
        return manager.areNotificationsEnabled() &&
            channel?.importance != NotificationManagerCompat.IMPORTANCE_NONE
    }

    /** The runtime permission is still missing, so asking can help. */
    fun needsPermission(context: Context): Boolean = permission?.let {
        ContextCompat.checkSelfPermission(context, it) != PackageManager.PERMISSION_GRANTED
    } ?: false

    /** The runtime permission to request, or null where none is needed. */
    val permission: String?
        get() = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU)
            Manifest.permission.POST_NOTIFICATIONS else null

    fun systemSettingsIntent(context: Context): Intent =
        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
            .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
}
