package com.karuhundeveloper.androidvps.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.wifi.WifiManager
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.karuhundeveloper.androidvps.AndroidVpsApp
import com.karuhundeveloper.androidvps.MainActivity
import com.karuhundeveloper.androidvps.R
import com.karuhundeveloper.androidvps.core.Rootfs
import com.karuhundeveloper.androidvps.core.ServerController
import com.karuhundeveloper.androidvps.core.ServerState
import com.karuhundeveloper.androidvps.core.SvcStatus
import com.karuhundeveloper.androidvps.ui.AppLanguage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** Keeps the proot processes and the tunnel alive while the screen is off. */
class ServerService : Service() {

    companion object {
        private const val CHANNEL = "server"
        private const val NOTIFICATION_ID = 42

        private val lock = Any()
        private val foreground = MutableStateFlow(false)
        private val operations = MutableStateFlow<Map<Long, String>>(emptyMap())
        private var nextKey = 0L
        private var packageOwner: Long? = null
        private var runningServer = false
        private var startRequested = false

        fun start(ctx: Context) = synchronized(lock) {
            requestForegroundLocked(ctx)
            runningServer = true
        }

        fun stop(ctx: Context) = synchronized(lock) {
            runningServer = false
            stopWhenIdleLocked(ctx)
        }

        /** Acquire from a user-initiated action while its Activity is still visible. */
        internal fun acquireWork(ctx: Context, label: String, packageWork: Boolean = false): WorkLease = synchronized(lock) {
            check(!packageWork || packageOwner == null) { "Another package operation is still running." }
            val app = ctx.applicationContext
            val key = ++nextKey
            if (packageWork) packageOwner = key
            operations.value += key to label
            try {
                requestForegroundLocked(app)
                WorkLease(app, key)
            } catch (e: Exception) {
                operations.value -= key
                if (packageOwner == key) packageOwner = null
                throw e
            }
        }

        private fun requestForegroundLocked(ctx: Context) {
            if (foreground.value || startRequested) return
            ContextCompat.startForegroundService(ctx, Intent(ctx, ServerService::class.java))
            startRequested = true
        }

        private fun stopWhenIdleLocked(ctx: Context) {
            if (runningServer || operations.value.isNotEmpty()) return
            foreground.value = false
            startRequested = false
            ctx.stopService(Intent(ctx, ServerService::class.java))
        }
    }

    internal class WorkLease(private val ctx: Context, private val key: Long) : AutoCloseable {
        suspend fun awaitForeground() {
            if (withTimeoutOrNull(10_000L) { foreground.first { it } } != true) {
                throw IllegalStateException("Android could not keep this job in the foreground. Open the app and retry.")
            }
        }

        override fun close() {
            synchronized(lock) {
                if (key in operations.value) {
                    operations.value -= key
                    if (packageOwner == key) packageOwner = null
                    stopWhenIdleLocked(ctx)
                }
            }
        }
    }

    private lateinit var controller: ServerController
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var collector: Job? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private var wifiLock: WifiManager.WifiLock? = null

    override fun onCreate() {
        super.onCreate()
        controller = (application as AndroidVpsApp).controller
        createChannel()
        startForegroundCompat(buildNotification(controller.state.value, operations.value.values))
        synchronized(lock) {
            foreground.value = true
            startRequested = false
        }

        runCatching {
            val power = getSystemService(PowerManager::class.java)
            wakeLock = power.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "AndroidVPS:server").apply {
                setReferenceCounted(false)
                acquire()
            }
        }
        runCatching {
            @Suppress("DEPRECATION")
            val wifi = (applicationContext.getSystemService(WIFI_SERVICE) as WifiManager)
                .createWifiLock(WifiManager.WIFI_MODE_FULL_HIGH_PERF, "AndroidVPS:wifi")
            wifi.setReferenceCounted(false)
            wifi.acquire()
            wifiLock = wifi
        }

        collector = scope.launch {
            combine(controller.state, operations) { state, work -> buildNotification(state, work.values) }
                .collect { notification ->
                    getSystemService(NotificationManager::class.java).notify(NOTIFICATION_ID, notification)
                }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int = START_NOT_STICKY

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        synchronized(lock) {
            foreground.value = false
            startRequested = false
        }
        collector?.cancel()
        scope.cancel()
        runCatching { wakeLock?.takeIf { it.isHeld }?.release() }
        runCatching { wifiLock?.takeIf { it.isHeld }?.release() }
        stopForeground(STOP_FOREGROUND_REMOVE)
        super.onDestroy()
    }

    private fun createChannel() {
        val localeContext = AppLanguage.wrap(this)
        val manager = getSystemService(NotificationManager::class.java)
        val channel = NotificationChannel(
            CHANNEL,
            localeContext.getString(R.string.notification_channel_name),
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = localeContext.getString(R.string.notification_channel_description)
            setShowBadge(false)
        }
        manager.createNotificationChannel(channel)
    }

    private fun buildNotification(state: ServerState, work: Collection<String>): Notification {
        val localeContext = AppLanguage.wrap(this)
        val running = state.services.count { it.status == SvcStatus.RUNNING }
        val total = state.services.size
        val phase = state.phase
        val debianWork = state.installing && !state.stackInstalling && work.isNotEmpty()
        val text = when {
            debianWork && phase is Rootfs.Phase.Downloading -> localeContext.getString(R.string.notification_debian_download)
            debianWork && phase is Rootfs.Phase.Verifying -> localeContext.getString(R.string.notification_debian_verify)
            debianWork && phase is Rootfs.Phase.Extracting -> localeContext.getString(R.string.notification_debian_unpack)
            work.isNotEmpty() -> work.first()
            state.services.isEmpty() -> localeContext.getString(R.string.notification_server_running)
            running == 0 -> localeContext.getString(R.string.notification_services_starting)
            else -> localeContext.getString(R.string.notification_services_running, running, total)
        }
        val open = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        return NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_server)
            .setContentTitle("AndroidVPS")
            .setContentText(text)
            .setContentIntent(open)
            .setOngoing(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .apply {
                if (debianWork && phase is Rootfs.Phase.Downloading && phase.total > 0) {
                    setProgress(100, ((100 * phase.bytes) / phase.total).toInt().coerceIn(0, 100), false)
                } else if (work.isNotEmpty()) {
                    setProgress(0, 0, true)
                }
            }
            .build()
    }

    private fun startForegroundCompat(notification: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }
}
