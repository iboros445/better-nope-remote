package com.monuk7735.nope.remote.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import com.monuk7735.nope.remote.AndroidTvRemoteActivity
import com.monuk7735.nope.remote.R
import com.monuk7735.nope.remote.androidtv.proto.remote.Remotemessage
import com.monuk7735.nope.remote.androidtv.protocol.AndroidTvClient
import com.monuk7735.nope.remote.session.TvAppCatalog
import com.monuk7735.nope.remote.session.TvSessionManager
import androidx.annotation.RequiresApi
import androidx.core.app.NotificationCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * "Live" TV remote: keeps the TV connection open and shows an ongoing notification that
 * Android 16+ promotes to a Live Update (status-bar chip with the TV's current app, plus a
 * card with Vol− / Play-Pause / Vol+). Older Android shows it as a normal ongoing notification.
 */
@RequiresApi(Build.VERSION_CODES.O)
@OptIn(FlowPreview::class)
class TvLiveRemoteService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var session: TvSessionManager.Session? = null
    private var host: String? = null
    private var tvName: String = "TV"
    private var watchJob: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> {
                val newHost = intent.getStringExtra(EXTRA_HOST) ?: return stopAndForget()
                tvName = intent.getStringExtra(EXTRA_NAME) ?: "TV"
                startInForeground(placeholder())
                if (newHost != host) attach(newHost)
            }
            ACTION_STOP -> return stopAndForget()
            ACTION_VOLUME_DOWN -> sendKey(Remotemessage.RemoteKeyCode.KEYCODE_VOLUME_DOWN)
            ACTION_VOLUME_UP -> sendKey(Remotemessage.RemoteKeyCode.KEYCODE_VOLUME_UP)
            ACTION_PLAY_PAUSE -> sendKey(Remotemessage.RemoteKeyCode.KEYCODE_MEDIA_PLAY_PAUSE)
            else -> if (host == null) return stopAndForget()
        }
        return START_NOT_STICKY
    }

    private fun startInForeground(notification: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun attach(newHost: String) {
        session?.let { TvSessionManager.release(it, TvSessionManager.HOLDER_LIVE_REMOTE) }
        watchJob?.cancel()
        host = newHost
        _activeHost.value = newHost
        watchJob = scope.launch {
            val s = withContext(Dispatchers.IO) { TvSessionManager.get(this@TvLiveRemoteService, newHost) }
            session = s
            TvSessionManager.acquire(s, TvSessionManager.HOLDER_LIVE_REMOTE)
            launch { keepConnected(s) }
            combine(s.client.connectionState, s.client.currentApp, s.client.isOn, s.client.volumeState) { c, app, on, vol ->
                LiveState(c, app, on, vol)
            }
                .distinctUntilChanged()
                .debounce(150)
                .collect { notify(buildNotification(it)) }
        }
    }

    /** Reconnect while the live remote is on; give up after a long outage. */
    private suspend fun keepConnected(s: TvSessionManager.Session) {
        var downSince: Long? = null
        while (true) {
            when (s.client.connectionState.value) {
                is AndroidTvClient.ConnectionState.Connected -> downSince = null
                is AndroidTvClient.ConnectionState.Connecting -> Unit
                is AndroidTvClient.ConnectionState.NeedsPairing -> {
                    stopAndForget()
                    return
                }
                else -> {
                    val since = downSince ?: System.currentTimeMillis().also { downSince = it }
                    if (System.currentTimeMillis() - since > GIVE_UP_AFTER_MS) {
                        stopAndForget()
                        return
                    }
                    TvSessionManager.connectIfNeeded(s)
                }
            }
            delay(RECONNECT_CHECK_MS)
        }
    }

    private fun sendKey(key: Remotemessage.RemoteKeyCode) {
        session?.client?.sendKey(key)
    }

    private data class LiveState(
        val connection: AndroidTvClient.ConnectionState,
        val app: String?,
        val isOn: Boolean?,
        val volume: AndroidTvClient.VolumeState,
    )

    private fun placeholder(): Notification = baseBuilder()
        .setContentTitle(tvName)
        .setContentText("Connecting…")
        .build()

    private fun buildNotification(state: LiveState): Notification {
        val connected = state.connection is AndroidTvClient.ConnectionState.Connected
        val app = state.app?.takeIf { it.isNotBlank() }?.let { TvAppCatalog.resolve(it) }
        val appName = when {
            !connected -> null
            state.isOn == false -> "Standby"
            app == null -> null
            TvAppCatalog.isHomeScreen(app.packageName) -> "Home"
            else -> app.label
        }
        val title = appName ?: tvName
        val text = buildString {
            append(if (connected) tvName else "Reconnecting to $tvName…")
            if (connected && state.volume.reported && state.volume.max > 0) {
                append(" · ")
                append(if (state.volume.isMuted) "Muted" else "Vol ${state.volume.level}")
            }
        }

        return baseBuilder()
            .setContentTitle(title)
            .setContentText(text)
            // Status-bar chip text for the Live Update (kept short; the system truncates).
            .setShortCriticalText((appName ?: "TV").take(CHIP_MAX_CHARS))
            .addAction(R.drawable.ic_subtract, "Vol −", servicePending(ACTION_VOLUME_DOWN))
            .addAction(android.R.drawable.ic_media_pause, "Play/Pause", servicePending(ACTION_PLAY_PAUSE))
            .addAction(R.drawable.ic_add, "Vol +", servicePending(ACTION_VOLUME_UP))
            .build()
    }

    private fun baseBuilder(): NotificationCompat.Builder {
        ensureChannel(this)
        val open = PendingIntent.getActivity(
            this,
            0,
            Intent(this, AndroidTvRemoteActivity::class.java)
                .putExtra("host", host)
                .putExtra("name", tvName)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_tv_remote)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setShowWhen(false)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setContentIntent(open)
            .setDeleteIntent(servicePending(ACTION_STOP))
            // Android 16+: promote to a Live Update (status-bar chip, lock screen card).
            .setRequestPromotedOngoing(true)
    }

    private fun servicePending(action: String): PendingIntent = PendingIntent.getService(
        this,
        action.hashCode(),
        Intent(this, TvLiveRemoteService::class.java).setAction(action),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    private fun notify(notification: Notification) {
        val nm = getSystemService(NotificationManager::class.java)
        nm.notify(NOTIFICATION_ID, notification)
        _liveStatus.value = liveStatusOf(nm, notification)
    }

    /** Why the notification is (not) a Live Update, so the UI can explain / fix it. */
    private fun liveStatusOf(nm: NotificationManager, notification: Notification): LiveStatus {
        if (!nm.areNotificationsEnabled()) return LiveStatus.NOTIFICATIONS_OFF
        val channel = nm.getNotificationChannel(CHANNEL_ID)
        if (channel != null && channel.importance == NotificationManager.IMPORTANCE_NONE) {
            return LiveStatus.NOTIFICATIONS_OFF
        }
        if (Build.VERSION.SDK_INT < ANDROID_16) return LiveStatus.UNSUPPORTED
        if (!nm.canPostPromotedNotifications()) return LiveStatus.NOT_ALLOWED
        if (!notification.hasPromotableCharacteristics()) return LiveStatus.NOT_PROMOTABLE
        return LiveStatus.PROMOTED
    }

    private fun stopAndForget(): Int {
        watchJob?.cancel()
        session?.let { TvSessionManager.release(it, TvSessionManager.HOLDER_LIVE_REMOTE) }
        session = null
        host = null
        _activeHost.value = null
        _liveStatus.value = null
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        session?.let { TvSessionManager.release(it, TvSessionManager.HOLDER_LIVE_REMOTE) }
        _activeHost.value = null
        scope.cancel()
        super.onDestroy()
    }

    enum class LiveStatus {
        /** Shown as a Live Update (status-bar chip). */
        PROMOTED,

        /** Live Updates are turned off for this app (user or phone setting). */
        NOT_ALLOWED,

        /** The system says this notification doesn't qualify as a Live Update. */
        NOT_PROMOTABLE,

        /** Notifications (or this channel) are blocked, so nothing is visible. */
        NOTIFICATIONS_OFF,

        /** Android older than 16: shown as a normal ongoing notification. */
        UNSUPPORTED,
    }

    companion object {
        private const val CHANNEL_ID = "LiveTvRemote"
        private const val NOTIFICATION_ID = 4201
        private const val CHIP_MAX_CHARS = 10
        private const val ANDROID_16 = 36
        private const val RECONNECT_CHECK_MS = 5_000L
        private const val GIVE_UP_AFTER_MS = 10 * 60_000L

        const val ACTION_START = "io.github.iboros445.betternoperemote.live.START"
        const val ACTION_STOP = "io.github.iboros445.betternoperemote.live.STOP"
        private const val ACTION_VOLUME_DOWN = "io.github.iboros445.betternoperemote.live.VOL_DOWN"
        private const val ACTION_VOLUME_UP = "io.github.iboros445.betternoperemote.live.VOL_UP"
        private const val ACTION_PLAY_PAUSE = "io.github.iboros445.betternoperemote.live.PLAY_PAUSE"
        const val EXTRA_HOST = "host"
        const val EXTRA_NAME = "name"

        private val _activeHost = MutableStateFlow<String?>(null)

        /** Host the live remote is running for, or null when it is off. */
        val activeHost: StateFlow<String?> = _activeHost.asStateFlow()

        private val _liveStatus = MutableStateFlow<LiveStatus?>(null)

        /** Live Update status of the current notification; null while off. */
        val liveStatus: StateFlow<LiveStatus?> = _liveStatus.asStateFlow()

        /** Must be called while the app is in the foreground (FGS start restrictions). */
        fun start(context: Context, host: String, name: String) {
            context.startForegroundService(
                Intent(context, TvLiveRemoteService::class.java)
                    .setAction(ACTION_START)
                    .putExtra(EXTRA_HOST, host)
                    .putExtra(EXTRA_NAME, name),
            )
        }

        fun stop(context: Context) {
            if (_activeHost.value == null) return
            context.startService(Intent(context, TvLiveRemoteService::class.java).setAction(ACTION_STOP))
        }

        fun ensureChannel(context: Context) {
            val nm = context.getSystemService(NotificationManager::class.java)
            if (nm.getNotificationChannel(CHANNEL_ID) == null) {
                nm.createNotificationChannel(
                    NotificationChannel(CHANNEL_ID, "Live TV remote", NotificationManager.IMPORTANCE_DEFAULT).apply {
                        description = "Control your TV from the status bar and lock screen"
                        setShowBadge(false)
                        setSound(null, null)
                        enableVibration(false)
                    },
                )
            }
        }
    }
}
