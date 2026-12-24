package com.grcarmenaty.lifegame.domain.notify

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.grcarmenaty.lifegame.LifegameApplication
import com.grcarmenaty.lifegame.MainActivity
import com.grcarmenaty.lifegame.R
import com.grcarmenaty.lifegame.domain.LocalDay
import java.util.Calendar
import kotlinx.coroutines.flow.first

/**
 * Periodic nudge sweep, roughly every 2 hours via WorkManager. Most runs
 * do nothing: [NudgePolicy] allows one notification a day for the whole
 * pantheon, and only about something that can still be done.
 */
class NudgeWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as LifegameApplication
        val prefs = NotificationPrefs(applicationContext)

        if (!prefs.isMasterEnabled()) return Result.success()
        if (!NotificationAccess.isAllowed(applicationContext)) return Result.success()

        val repo = app.repository
        val now = Calendar.getInstance()
        val startOfToday = (now.clone() as Calendar).apply {
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val (quietStart, quietEnd) = prefs.getQuietHours()
        val today = LocalDay.of(now.timeInMillis)
        val lastVisit = repo.lastVisitDay() ?: today
        val decision = NudgePolicy.decide(
            daemons = repo.allDaemonsForNudge(),
            hour = now.get(Calendar.HOUR_OF_DAY),
            notBeforeHour = prefs.notBefore.first(),
            quietStart = quietStart,
            quietEnd = quietEnd,
            startOfToday = startOfToday,
            daysAway = today - lastVisit,
            letterSent = prefs.letterFor.first() == lastVisit,
        )
        when (decision) {
            NudgePolicy.Decision.Silence -> Unit
            is NudgePolicy.Decision.Nudge -> for (entry in decision.from) {
                val text = repo.pickNudgeLine(entry.daemonId) ?: continue
                post(entry.daemonId, entry.daemonName, text)
                repo.recordNudgeShown(entry.daemonId)
                break
            }
            is NudgePolicy.Decision.Letter -> repo.letterFrom(decision.from.daemonId)?.let { text ->
                post(decision.from.daemonId, "A letter from ${decision.from.daemonName}", text)
                repo.recordNudgeShown(decision.from.daemonId)
                prefs.setLetterFor(lastVisit)
            }
        }
        return Result.success()
    }

    private fun post(daemonId: Long, title: String, text: String) {
        val intent = Intent(applicationContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_DAEMON_ID, daemonId)
        }
        val pendingFlags = PendingIntent.FLAG_UPDATE_CURRENT or
            (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) PendingIntent.FLAG_IMMUTABLE else 0)
        val pi = PendingIntent.getActivity(
            applicationContext, daemonId.toInt(), intent, pendingFlags,
        )
        val notification = NotificationCompat.Builder(applicationContext, NotificationChannels.DAEMON_NUDGES)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setSmallIcon(R.drawable.ic_notification)
            .setAutoCancel(true)
            .setContentIntent(pi)
            .build()
        try {
            NotificationManagerCompat.from(applicationContext)
                .notify(daemonId.toInt(), notification)
        } catch (_: SecurityException) {
            // POST_NOTIFICATIONS revoked between our check and post. Skip.
        }
    }

    companion object {
        const val EXTRA_DAEMON_ID = "com.grcarmenaty.lifegame.NUDGE_DAEMON_ID"
    }
}
