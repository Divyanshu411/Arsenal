package app.arsenal.update

import android.app.ActivityManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Build
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import app.arsenal.design.R as DesignR
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import uk.akane.omni.BuildConfig
import uk.akane.omni.R

private const val CHANNEL = "updates"
private const val NOTIFICATION = 0x0DA7E
private const val NOW = "now"
private const val ACTION_STATUS = "app.arsenal.update.STATUS"
private const val ACTION_INSTALL = "app.arsenal.update.INSTALL"

private val online = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()

/** Looks for a new release a few times a day. */
fun scheduleUpdates(context: Context) {
    WorkManager.getInstance(context).enqueueUniquePeriodicWork(
        "update",
        ExistingPeriodicWorkPolicy.KEEP,
        PeriodicWorkRequestBuilder<UpdateWorker>(6, TimeUnit.HOURS).setConstraints(online).build(),
    )
}

/** The release newer than this one, or null when this is the latest. */
suspend fun findUpdate(): Release? = withContext(Dispatchers.IO) {
    newerRelease(open(BuildConfig.UPDATE_URL).use { it.reader().readText() }, BuildConfig.VERSION_CODE)
}

/** Downloads and installs the latest release, closing the app. */
fun updateNow(context: Context) {
    WorkManager.getInstance(context).enqueueUniqueWork(
        "update-now",
        ExistingWorkPolicy.KEEP,
        OneTimeWorkRequestBuilder<UpdateWorker>()
            .setInputData(workDataOf(NOW to true))
            .setConstraints(online)
            .build(),
    )
}

private fun open(url: String) = (URL(url).openConnection() as HttpURLConnection).run {
    connectTimeout = 30_000
    readTimeout = 30_000
    if (responseCode != HttpURLConnection.HTTP_OK) throw IOException("$responseCode from $url")
    inputStream
}

class UpdateWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        try {
            val release = findUpdate() ?: return@withContext Result.success()
            // Installing closes the app, so while it is in use (or a torrent or the torch runs) only offer.
            if (!inputData.getBoolean(NOW, false) && inUse()) offer(applicationContext) else install(release)
            Result.success()
        } catch (e: IOException) {
            Result.retry()
        }
    }

    private fun inUse(): Boolean {
        val state = ActivityManager.RunningAppProcessInfo()
        ActivityManager.getMyMemoryState(state)
        return state.importance <= ActivityManager.RunningAppProcessInfo.IMPORTANCE_VISIBLE
    }

    private fun install(release: Release) {
        val installer = applicationContext.packageManager.packageInstaller
        installer.mySessions.forEach { runCatching { installer.abandonSession(it.sessionId) } }
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL)
        params.setAppPackageName(applicationContext.packageName)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            params.setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
        }
        val id = installer.createSession(params)
        installer.openSession(id).use { session ->
            open(release.apkUrl).use { input ->
                session.openWrite("apk", 0, -1).use { output ->
                    input.copyTo(output)
                    session.fsync(output)
                }
            }
            val status = Intent(applicationContext, UpdateReceiver::class.java).setAction(ACTION_STATUS)
            // Mutable: the installer adds the result to it.
            val mutable = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0
            session.commit(
                PendingIntent.getBroadcast(applicationContext, id, status, PendingIntent.FLAG_UPDATE_CURRENT or mutable)
                    .intentSender,
            )
        }
    }
}

class UpdateReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            ACTION_INSTALL -> updateNow(context)

            ACTION_STATUS -> {
                if (intent.getIntExtra(PackageInstaller.EXTRA_STATUS, 0) != PackageInstaller.STATUS_PENDING_USER_ACTION) return
                @Suppress("DEPRECATION")
                val confirm = intent.getParcelableExtra<Intent>(Intent.EXTRA_INTENT) ?: return
                // Allowed while the app is on screen; otherwise the notification is the way in.
                runCatching { context.startActivity(confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                notify(
                    context,
                    "Tap to finish installing the update",
                    PendingIntent.getActivity(context, 0, confirm, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE),
                )
            }
        }
    }
}

private fun offer(context: Context) {
    val install = Intent(context, UpdateReceiver::class.java).setAction(ACTION_INSTALL)
    notify(
        context,
        "Tap to update. Arsenal will close.",
        PendingIntent.getBroadcast(context, 0, install, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE),
    )
}

private fun notify(context: Context, text: String, tap: PendingIntent) {
    val manager = context.getSystemService(NotificationManager::class.java)
    manager.createNotificationChannel(NotificationChannel(CHANNEL, "App updates", NotificationManager.IMPORTANCE_DEFAULT))
    manager.notify(
        NOTIFICATION,
        Notification.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_notifications)
            .setColor(context.getColor(DesignR.color.arsenal_red))
            .setContentTitle("Arsenal update")
            .setContentText(text)
            .setContentIntent(tap)
            .setAutoCancel(true)
            .build(),
    )
}
