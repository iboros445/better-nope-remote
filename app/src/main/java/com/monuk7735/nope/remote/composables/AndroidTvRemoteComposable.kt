package com.monuk7735.nope.remote.composables

import com.monuk7735.nope.remote.service.TvRemoteTileService
import android.provider.Settings
import android.content.Intent
import android.content.ComponentName
import android.app.StatusBarManager
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.ui.platform.LocalConfiguration
import android.content.res.Configuration
import com.monuk7735.nope.remote.service.TvLiveRemoteService
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.filled.PushPin
import androidx.core.content.ContextCompat
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.rememberLauncherForActivityResult
import android.os.Build
import android.content.pm.PackageManager
import android.Manifest
import com.monuk7735.nope.remote.session.TvAppCatalog
import com.monuk7735.nope.remote.session.TvAppsStore
import com.monuk7735.nope.remote.session.TvSessionManager
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.Lifecycle
import androidx.compose.runtime.rememberUpdatedState
import com.monuk7735.nope.remote.composables.utils.HOLD_THRESHOLD_MS
import android.content.Context
import android.content.SharedPreferences
import android.view.KeyEvent
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.GridOn
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.PowerSettingsNew
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material.icons.outlined.Tv
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.monuk7735.nope.remote.R
import com.monuk7735.nope.remote.androidtv.pairing.AndroidTvPairingManager
import com.monuk7735.nope.remote.androidtv.proto.remote.Remotemessage
import com.monuk7735.nope.remote.androidtv.protocol.AndroidTvClient
import com.monuk7735.nope.remote.database.RemoteDatabase
import com.monuk7735.nope.remote.models.database.SavedTvDeviceDBModel
import com.monuk7735.nope.remote.utils.VibrationHelper
import kotlin.math.abs
import kotlin.math.sqrt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val AUTO_RECONNECT_DELAY_MS = 3000L
private const val PREF_TILE_OFFERED = "pref_quick_settings_tile_offered"

/** Touchpad: rest the finger this long after a swipe to start repeating that direction. */
private const val TOUCHPAD_REPEAT_DELAY_MS = 350L
private const val TOUCHPAD_REPEAT_INTERVAL_MS = 120L

/** Swipe speed (px/ms) at which a step needs half the distance. */
private const val TOUCHPAD_SPEED_FOR_DOUBLE = 1.2f
private const val TOUCHPAD_MAX_STEPS_PER_EVENT = 4

enum class PairingStatus {
    IDLE,
    PAIRING,
    CANCELLED,
    FAILED,
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AndroidTvRemoteScreen(
    host: String,
    deviceName: String,
    onBack: () -> Unit,
    onRegisterVolumeHandler: (((KeyEvent) -> Boolean)?) -> Unit = {},
    startLiveRemote: Boolean = false,
) {
    val context = LocalContext.current
    var session by remember { mutableStateOf<TvSessionManager.Session?>(null) }

    LaunchedEffect(host) {
        // Shared with the live status-bar remote, so both use the same connection.
        session = withContext(Dispatchers.IO) { TvSessionManager.get(context, host) }
    }

    val currentSession = session

    if (currentSession == null) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = {
                        Text(
                            text = deviceName,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                                contentDescription = "Back",
                            )
                        }
                    },
                )
            },
        ) { padding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(48.dp))
                    Text(
                        text = "Loading remote...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    } else {
        AndroidTvRemoteContent(
            host = host,
            deviceName = deviceName,
            onBack = onBack,
            session = currentSession,
            onRegisterVolumeHandler = onRegisterVolumeHandler,
            startLiveRemote = startLiveRemote,
        )
    }
}

@OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalFoundationApi::class,
    ExperimentalComposeUiApi::class,
)
@Composable
private fun AndroidTvRemoteContent(
    host: String,
    deviceName: String,
    onBack: () -> Unit,
    session: TvSessionManager.Session,
    onRegisterVolumeHandler: (((KeyEvent) -> Boolean)?) -> Unit,
    startLiveRemote: Boolean = false,
) {
    val client = session.client
    val pairingManager = session.pairingManager
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val db = remember(context) { RemoteDatabase.getDatabase(context) }
    val tvDeviceState by db.wifiRemoteDao().getWifiRemoteByHostFlow(host).collectAsState(
        initial = null,
    )
    val baseTvDevice = tvDeviceState ?: remember(host, deviceName) {
        SavedTvDeviceDBModel(name = deviceName, host = host)
    }

    val prefs = remember {
        context.getSharedPreferences(
            context.getString(R.string.shared_pref_app_settings),
            Context.MODE_PRIVATE,
        )
    }

    var dpadMode by remember {
        mutableStateOf(prefs.getInt("pref_android_tv_dpad_mode", 0))
    }

    var isEditingLayout by remember { mutableStateOf(false) }
    var localTvDevice by remember { mutableStateOf<SavedTvDeviceDBModel?>(null) }
    var gridHCount by remember { mutableIntStateOf(baseTvDevice.gridHCount) }
    var gridVCount by remember { mutableIntStateOf(baseTvDevice.gridVCount) }
    var showGridSettings by remember { mutableStateOf(false) }
    var showDiscardDialog by remember { mutableStateOf(false) }
    var showValidationErrorDialog by remember { mutableStateOf(false) }
    var validationErrorMessage by remember { mutableStateOf("") }
    var layoutLimits by remember { mutableStateOf(Rect(Offset.Zero, 0f)) }
    var showTouchpad by remember(dpadMode) { mutableStateOf(dpadMode == 1) }
    var headerCollapsed by remember {
        mutableStateOf(prefs.getBoolean("pref_android_tv_header_collapsed", false))
    }

    val hasChanges = isEditingLayout &&
        (
            localTvDevice != baseTvDevice ||
                gridHCount != baseTvDevice.gridHCount ||
                gridVCount != baseTvDevice.gridVCount
            )

    BackHandler(enabled = isEditingLayout) {
        if (hasChanges) {
            showDiscardDialog = true
        } else {
            isEditingLayout = false
            localTvDevice = null
        }
    }

    DisposableEffect(prefs) {
        val listener =
            SharedPreferences.OnSharedPreferenceChangeListener { sp, key ->
                if (key == "pref_android_tv_dpad_mode") {
                    dpadMode = sp.getInt("pref_android_tv_dpad_mode", 0)
                }
            }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        onDispose {
            prefs.unregisterOnSharedPreferenceChangeListener(listener)
        }
    }

    val vibrator = remember(context) {
        VibrationHelper.getVibrator(context)
    }

    fun vibrate() {
        VibrationHelper.vibrate(context, vibrator, 35)
    }

    fun sendKey(key: Remotemessage.RemoteKeyCode) {
        vibrate()
        client.sendKey(key)
    }

    // Long-press: START_LONG when the hold begins, END_LONG when the finger lifts.
    fun sendKeyHold(key: Remotemessage.RemoteKeyCode, pressed: Boolean) {
        if (pressed) {
            vibrate()
            client.sendKey(key, Remotemessage.RemoteDirection.START_LONG)
        } else {
            client.sendKey(key, Remotemessage.RemoteDirection.END_LONG)
        }
    }

    val connectionState by client.connectionState.collectAsState()

    DisposableEffect(connectionState) {
        onRegisterVolumeHandler { event ->
            val volumeKeysEnabled = prefs.getBoolean("pref_android_tv_volume_keys", true)
            if (!volumeKeysEnabled ||
                connectionState !is AndroidTvClient.ConnectionState.Connected
            ) {
                return@onRegisterVolumeHandler false
            }

            if (event.action == KeyEvent.ACTION_DOWN) {
                when (event.keyCode) {
                    KeyEvent.KEYCODE_VOLUME_UP -> {
                        sendKey(Remotemessage.RemoteKeyCode.KEYCODE_VOLUME_UP)
                    }
                    KeyEvent.KEYCODE_VOLUME_DOWN -> {
                        sendKey(Remotemessage.RemoteKeyCode.KEYCODE_VOLUME_DOWN)
                    }
                }
            }
            true
        }
        onDispose {
            onRegisterVolumeHandler(null)
        }
    }

    var isPaired by remember { mutableStateOf(false) }
    var pairingStatus by remember { mutableStateOf(PairingStatus.IDLE) }
    var pairingErrorMessage by remember { mutableStateOf<String?>(null) }

    var showKeyboardDialog by remember { mutableStateOf(false) }

    // Live status-bar remote ("Live Update" on Android 16+).
    val liveHost by TvLiveRemoteService.activeHost.collectAsState()
    val isLiveRemote = liveHost == host
    val notificationPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            TvLiveRemoteService.start(context, host, deviceName)
        } else {
            Toast.makeText(context, "Allow notifications to show the remote in the status bar", Toast.LENGTH_LONG).show()
        }
    }
    fun toggleLiveRemote() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        if (isLiveRemote) {
            TvLiveRemoteService.stop(context)
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            TvLiveRemoteService.start(context, host, deviceName)
        }
    }
    LaunchedEffect(startLiveRemote) {
        if (startLiveRemote && !isLiveRemote) toggleLiveRemote()
    }

    // Explain when the pinned remote can't be a Live Update, and offer the Quick Settings tile.
    val liveStatus by TvLiveRemoteService.liveStatus.collectAsState()
    var liveStatusHandled by remember { mutableStateOf<TvLiveRemoteService.LiveStatus?>(null) }
    var liveProblem by remember { mutableStateOf<TvLiveRemoteService.LiveStatus?>(null) }
    fun offerQuickSettingsTile() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        if (prefs.getBoolean(PREF_TILE_OFFERED, false)) return
        prefs.edit().putBoolean(PREF_TILE_OFFERED, true).apply()
        context.getSystemService(StatusBarManager::class.java)?.requestAddTileService(
            ComponentName(context, TvRemoteTileService::class.java),
            "TV Remote",
            android.graphics.drawable.Icon.createWithResource(context, R.drawable.ic_stat_tv_remote),
            context.mainExecutor,
        ) { }
    }
    LaunchedEffect(liveStatus, isLiveRemote) {
        val status = liveStatus
        if (!isLiveRemote || status == null) {
            if (!isLiveRemote) liveStatusHandled = null
            return@LaunchedEffect
        }
        if (status == liveStatusHandled) return@LaunchedEffect
        liveStatusHandled = status
        when (status) {
            TvLiveRemoteService.LiveStatus.PROMOTED -> {
                Toast.makeText(
                    context,
                    "Pinned. The live remote shows in the status bar when you leave the app.",
                    Toast.LENGTH_LONG,
                ).show()
                offerQuickSettingsTile()
            }
            TvLiveRemoteService.LiveStatus.UNSUPPORTED -> {
                Toast.makeText(
                    context,
                    "Pinned as a notification (Live Updates need Android 16).",
                    Toast.LENGTH_LONG,
                ).show()
                offerQuickSettingsTile()
            }
            else -> liveProblem = status
        }
    }
    liveProblem?.let { problem ->
        val (message, settingsAction) = when (problem) {
            TvLiveRemoteService.LiveStatus.NOT_ALLOWED ->
                "Live Updates are turned off for Better Nope Remote, so the remote shows as a normal " +
                    "notification. Turn on live notifications for the app to get the status-bar chip." to
                    (if (Build.VERSION.SDK_INT >= 36) Settings.ACTION_APP_NOTIFICATION_PROMOTION_SETTINGS else null)
            TvLiveRemoteService.LiveStatus.NOTIFICATIONS_OFF ->
                "Notifications are blocked for Better Nope Remote (or its \"Live TV remote\" channel), so " +
                    "the pinned remote isn't visible." to Settings.ACTION_APP_NOTIFICATION_SETTINGS
            else ->
                "This phone says the remote's notification doesn't qualify as a Live Update, so it shows " +
                    "as a normal notification in the shade. Please report this with your phone model." to null
        }
        AlertDialog(
            onDismissRequest = { liveProblem = null },
            title = { Text("No Live Update") },
            text = { Text(message) },
            confirmButton = {
                if (settingsAction != null) {
                    TextButton(onClick = {
                        liveProblem = null
                        context.startActivity(
                            Intent(settingsAction)
                                .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                        )
                    }) { Text("Open settings") }
                } else {
                    TextButton(onClick = { liveProblem = null }) { Text("OK") }
                }
            },
            dismissButton = if (settingsAction != null) {
                { TextButton(onClick = { liveProblem = null }) { Text("Not now") } }
            } else {
                null
            },
        )
    }

    // App launcher: favourites, or apps learned from what the TV reports in the foreground.
    val appsStore = remember(context) { TvAppsStore(context) }
    var launcherApps by remember(host) { mutableStateOf(appsStore.launcherApps(host)) }
    var seenApps by remember(host) {
        mutableStateOf(appsStore.seen(host).map { TvAppCatalog.resolve(it) })
    }
    val tvCurrentApp by client.currentApp.collectAsState()
    LaunchedEffect(tvCurrentApp) {
        val pkg = tvCurrentApp ?: return@LaunchedEffect
        appsStore.recordSeen(host, pkg)
        seenApps = appsStore.seen(host).map { TvAppCatalog.resolve(it) }
        if (appsStore.favourites(host) == null) launcherApps = appsStore.launcherApps(host)
    }
    // Text field the TV last asked us to type into (prefills the keyboard sheet).
    val imeRequest by client.imeRequest.collectAsState()
    var keyboardField by remember { mutableStateOf<AndroidTvClient.ImeField?>(null) }
    var lastAutoOpenedRequest by remember { mutableStateOf(0) }

    // Pairing dialog state
    var showPairingDialog by remember { mutableStateOf(false) }
    var isPairingLoading by remember { mutableStateOf(false) }
    var pairingPin by remember { mutableStateOf("") }
    var pairingError by remember { mutableStateOf<String?>(null) }
    var activePairingSession by remember {
        mutableStateOf<AndroidTvPairingManager.ActivePairingSession?>(null)
    }

    DisposableEffect(session) {
        TvSessionManager.acquire(session, TvSessionManager.HOLDER_SCREEN)
        onDispose {
            // Stays connected if the live status-bar remote also holds this TV.
            TvSessionManager.release(session, TvSessionManager.HOLDER_SCREEN)
            activePairingSession?.close()
        }
    }

    // Auto-reconnect: the TV drops the socket shortly after the app goes to the
    // background, so disconnect cleanly when the screen is hidden and reconnect as
    // soon as it is visible again, instead of leaving the user on "Reconnect".
    val lifecycleOwner = LocalLifecycleOwner.current
    var isInForeground by remember {
        mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED))
    }
    DisposableEffect(lifecycleOwner, host) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> {
                    isInForeground = true
                    if (pairingStatus == PairingStatus.IDLE) {
                        TvSessionManager.acquire(session, TvSessionManager.HOLDER_SCREEN)
                    }
                }
                Lifecycle.Event.ON_STOP -> {
                    isInForeground = false
                    if (pairingStatus != PairingStatus.PAIRING) {
                        TvSessionManager.release(session, TvSessionManager.HOLDER_SCREEN)
                    }
                }
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // While the remote is on screen, keep retrying a dropped connection every few
    // seconds (e.g. Wi-Fi blip, TV rebooting) rather than giving up after 3 tries.
    LaunchedEffect(connectionState, isInForeground, pairingStatus) {
        if (isInForeground &&
            pairingStatus == PairingStatus.IDLE &&
            (
                connectionState is AndroidTvClient.ConnectionState.Error ||
                    connectionState is AndroidTvClient.ConnectionState.Disconnected
                )
        ) {
            delay(AUTO_RECONNECT_DELAY_MS)
            client.connect(host)
        }
    }

    // Auto keyboard: when the TV focuses a text field, open the phone keyboard for it.
    LaunchedEffect(imeRequest, isInForeground) {
        val request = imeRequest ?: return@LaunchedEffect
        if (isInForeground &&
            request.requestId != lastAutoOpenedRequest &&
            prefs.getBoolean("pref_android_tv_auto_keyboard", true)
        ) {
            lastAutoOpenedRequest = request.requestId
            keyboardField = request
            showKeyboardDialog = true
        }
    }

    fun startPairing() {
        client.disconnect()
        pairingStatus = PairingStatus.PAIRING
        isPairingLoading = true
        pairingError = null
        showPairingDialog = true
        pairingPin = ""
        scope.launch {
            try {
                val session = pairingManager.startPairing(host)
                activePairingSession = session
                isPairingLoading = false
            } catch (e: Exception) {
                isPairingLoading = false
                pairingStatus = PairingStatus.FAILED
                val (_, desc) = AndroidTvClient.formatConnectionError(e, host)
                pairingErrorMessage = desc
                showPairingDialog = false
            }
        }
    }

    fun submitPin(pin: String) {
        val session = activePairingSession ?: return
        isPairingLoading = true
        pairingError = null
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                try {
                    session.submitPin(pin)
                    true
                } catch (e: Exception) {
                    pairingError = e.message ?: "Incorrect pairing code"
                    false
                }
            }
            isPairingLoading = false
            if (result) {
                session.close()
                activePairingSession = null
                showPairingDialog = false
                pairingStatus = PairingStatus.IDLE
                isPaired = true
                Toast.makeText(context, "Pairing successful", Toast.LENGTH_SHORT).show()
                client.connect(host)
            } else {
                pairingStatus = PairingStatus.FAILED
                pairingErrorMessage = pairingError ?: "Pairing failed"
            }
        }
    }

    LaunchedEffect(connectionState) {
        when (connectionState) {
            is AndroidTvClient.ConnectionState.Connected -> {
                isPaired = true
                pairingStatus = PairingStatus.IDLE
                showPairingDialog = false
            }
            is AndroidTvClient.ConnectionState.NeedsPairing -> {
                isPaired = false
                if (pairingStatus != PairingStatus.CANCELLED &&
                    pairingStatus != PairingStatus.FAILED
                ) {
                    startPairing()
                }
            }
            else -> {}
        }
    }

    if (showGridSettings) {
        AndroidTvGridSettingsDialog(
            hCount = gridHCount,
            vCount = gridVCount,
            onHCountChange = { gridHCount = it },
            onVCountChange = { gridVCount = it },
            onDismissRequest = { showGridSettings = false },
        )
    }

    if (showDiscardDialog) {
        AlertDialog(
            onDismissRequest = { showDiscardDialog = false },
            title = { Text("Discard Changes?") },
            text = { Text("Are you sure? You'll lose all your unsaved layout changes.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDiscardDialog = false
                        isEditingLayout = false
                        localTvDevice = null
                    },
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.error,
                    ),
                ) {
                    Text("Discard")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDiscardDialog = false }) {
                    Text("Keep Editing")
                }
            },
            shape = RoundedCornerShape(28.dp),
        )
    }

    if (showValidationErrorDialog) {
        AlertDialog(
            onDismissRequest = { showValidationErrorDialog = false },
            icon = {
                Icon(
                    imageVector = Icons.Outlined.ErrorOutline,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                )
            },
            title = { Text("Cannot Save Layout") },
            text = { Text(validationErrorMessage) },
            confirmButton = {
                TextButton(onClick = { showValidationErrorDialog = false }) {
                    Text("OK")
                }
            },
            shape = RoundedCornerShape(28.dp),
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = if (isEditingLayout) "Edit Layout" else deviceName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = {
                            if (isEditingLayout) {
                                if (hasChanges) {
                                    showDiscardDialog = true
                                } else {
                                    isEditingLayout = false
                                    localTvDevice = null
                                }
                            } else {
                                onBack()
                            }
                        },
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = "Back",
                        )
                    }
                },
                actions = {
                    if (isEditingLayout) {
                        IconButton(onClick = { showGridSettings = true }) {
                            Icon(
                                imageVector = Icons.Outlined.GridOn,
                                contentDescription = "Grid Settings",
                            )
                        }
                        IconButton(
                            onClick = {
                                val currentDevice = localTvDevice ?: baseTvDevice
                                val onScreen = currentDevice.getEffectiveOnScreenButtons()

                                val outOfBoundsButtons = onScreen.filter {
                                    it.gridCol == null ||
                                        it.gridCol !in 0 until gridHCount ||
                                        it.gridRow == null ||
                                        it.gridRow !in 0 until gridVCount
                                }

                                val collidingSlots = onScreen.filter {
                                    it.gridCol != null &&
                                        it.gridRow != null &&
                                        it.gridCol in 0 until gridHCount &&
                                        it.gridRow in 0 until gridVCount
                                }.groupBy { it.gridCol to it.gridRow }
                                    .filter { it.value.size > 1 }

                                val reservedCornerButtons = onScreen.filter {
                                    it.gridCol != null &&
                                        it.gridRow != null &&
                                        (
                                            (it.gridCol == 0 && it.gridRow == gridVCount - 1) ||
                                                (
                                                    it.gridCol == gridHCount - 1 &&
                                                        it.gridRow == gridVCount - 1
                                                    )
                                            )
                                }

                                if (outOfBoundsButtons.isNotEmpty() ||
                                    collidingSlots.isNotEmpty() ||
                                    reservedCornerButtons.isNotEmpty()
                                ) {
                                    val message = buildString {
                                        if (outOfBoundsButtons.isNotEmpty()) {
                                            val names = outOfBoundsButtons.take(3)
                                                .joinToString { it.name }
                                            val extra = if (outOfBoundsButtons.size > 3) {
                                                " and ${outOfBoundsButtons.size - 3} more"
                                            } else {
                                                ""
                                            }
                                            val btnCount = outOfBoundsButtons.size
                                            append(
                                                "$btnCount button(s) ($names$extra) " +
                                                    "are outside the current " +
                                                    "${gridHCount}x$gridVCount grid. ",
                                            )
                                        }
                                        if (collidingSlots.isNotEmpty()) {
                                            append(
                                                "Some buttons are overlapping " +
                                                    "in the same grid cell. ",
                                            )
                                        }
                                        if (reservedCornerButtons.isNotEmpty()) {
                                            append(
                                                "Bottom-left and bottom-right corners are reserved for Number and More Buttons. ",
                                            )
                                        }
                                        append(
                                            "Please place all buttons into " +
                                                "valid, empty grid cells or remove " +
                                                "them before saving.",
                                        )
                                    }
                                    validationErrorMessage = message
                                    showValidationErrorDialog = true
                                } else {
                                    val deviceToSave = currentDevice.copy(
                                        onScreenButtons =
                                        currentDevice.getEffectiveOnScreenButtons(),
                                        offScreenButtons =
                                        currentDevice.getEffectiveOffScreenButtons(),
                                        gridHCount = gridHCount,
                                        gridVCount = gridVCount,
                                    )
                                    scope.launch(Dispatchers.IO) {
                                        db.wifiRemoteDao().insertOrUpdate(deviceToSave)
                                    }
                                    isEditingLayout = false
                                    localTvDevice = null
                                }
                            },
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Save,
                                contentDescription = "Save",
                            )
                        }
                    } else {
                        val voiceSupported by client.voiceSupported.collectAsState()
                        if (isPaired && voiceSupported &&
                            connectionState is AndroidTvClient.ConnectionState.Connected
                        ) {
                            VoiceMicButton(
                                client = client,
                                bigEndian = prefs.getBoolean("pref_android_tv_voice_big_endian", true),
                                onFeedback = { vibrate() },
                            )
                        }
                        if (isPaired && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                            IconButton(onClick = {
                                vibrate()
                                toggleLiveRemote()
                            }) {
                                Icon(
                                    imageVector = if (isLiveRemote) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                                    contentDescription = if (isLiveRemote) {
                                        "Remove remote from status bar"
                                    } else {
                                        "Pin remote to status bar"
                                    },
                                    tint = if (isLiveRemote) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    },
                                )
                            }
                        }
                        if (dpadMode == 1) {
                            IconButton(onClick = { showTouchpad = !showTouchpad }) {
                                Icon(
                                    imageVector = if (showTouchpad) {
                                        Icons.Outlined.GridOn
                                    } else {
                                        Icons.Outlined.TouchApp
                                    },
                                    contentDescription = "Switch Layout",
                                )
                            }
                        }
                        if (isPaired) {
                            IconButton(
                                onClick = {
                                    localTvDevice = baseTvDevice.copy(
                                        onScreenButtons =
                                        baseTvDevice.getEffectiveOnScreenButtons(),
                                        offScreenButtons =
                                        baseTvDevice.getEffectiveOffScreenButtons(),
                                    )
                                    gridHCount = baseTvDevice.gridHCount
                                    gridVCount = baseTvDevice.gridVCount
                                    isEditingLayout = true
                                },
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Edit,
                                    contentDescription = "Edit Layout",
                                )
                            }
                            when (connectionState) {
                                is AndroidTvClient.ConnectionState.Connected -> {
                                    // Compact status: details live in the now-playing card.
                                    Box(
                                        modifier = Modifier
                                            .padding(start = 4.dp, end = 16.dp)
                                            .size(10.dp)
                                            .clip(CircleShape)
                                            .background(Color(0xFF4CAF50)),
                                    )
                                }
                                is AndroidTvClient.ConnectionState.Connecting -> {
                                    Surface(
                                        shape = CircleShape,
                                        color = MaterialTheme.colorScheme.secondaryContainer.copy(
                                            alpha = 0.5f,
                                        ),
                                        modifier = Modifier.padding(end = 12.dp),
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(
                                                horizontal = 10.dp,
                                                vertical = 6.dp,
                                            ),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(12.dp),
                                                strokeWidth = 2.dp,
                                                color = MaterialTheme.colorScheme.primary,
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = "Connecting...",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Medium,
                                            )
                                        }
                                    }
                                }
                                else -> {
                                    OutlinedButton(
                                        onClick = { client.connect(host) },
                                        contentPadding = PaddingValues(
                                            horizontal = 12.dp,
                                            vertical = 4.dp,
                                        ),
                                        shape = CircleShape,
                                        modifier = Modifier.padding(end = 12.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Refresh,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "Reconnect",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                    }
                                }
                            }
                        }
                    }
                },
            )
        },
    ) { paddingValues ->
        if (isPaired) {
            val isLandscape =
                LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
            val remoteHeader: @Composable () -> Unit = {
                NowPlayingBar(
                    client = client,
                    connectionLabel = null,
                    onFeedback = { vibrate() },
                    modifier = Modifier
                        .padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 8.dp)
                        .animateContentSize(),
                    onPower = { sendKey(Remotemessage.RemoteKeyCode.KEYCODE_POWER) },
                    // Folding only matters in portrait, where the header steals D-pad space.
                    collapsed = headerCollapsed && !isLandscape,
                    onToggleCollapsed = if (isLandscape) {
                        null
                    } else {
                        {
                            vibrate()
                            headerCollapsed = !headerCollapsed
                            prefs.edit().putBoolean("pref_android_tv_header_collapsed", headerCollapsed).apply()
                        }
                    },
                )
                AnimatedVisibility(visible = !(headerCollapsed && !isLandscape)) {
                    AppLauncherRow(
                        apps = launcherApps,
                        seenApps = seenApps,
                        onLaunch = { app ->
                            vibrate()
                            client.launchApp(app.link)
                        },
                        onSave = { apps ->
                            appsStore.setFavourites(host, apps)
                            launcherApps = apps
                        },
                        modifier = Modifier.padding(horizontal = 12.dp),
                    )
                }
            }
            val remoteControls: @Composable BoxScope.() -> Unit = {
                if (isEditingLayout) {
                    localTvDevice?.let { dev ->
                        AndroidTvEditableRemote(
                            tvDevice = dev,
                            onUpdate = { updated -> localTvDevice = updated },
                            layoutLimits = layoutLimits,
                            hCount = gridHCount,
                            vCount = gridVCount,
                        )
                    }
                } else if (showTouchpad && dpadMode == 1) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 24.dp, vertical = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterVertically),
                    ) {
                        // Gesture touchpad: takes the free space (Power lives in the now-playing card).
                        AndroidTvTouchpad(
                            modifier = Modifier
                                .weight(1f, fill = false)
                                .heightIn(min = 160.dp, max = 420.dp),
                            onSendKey = { sendKey(it) },
                            onHoldCenter = { pressed ->
                                sendKeyHold(Remotemessage.RemoteKeyCode.KEYCODE_DPAD_CENTER, pressed)
                            },
                        )

                        // System Row: Joined Back | Home | Menu
                        RemoteSystemButtonsRow(
                            onBack = { sendKey(Remotemessage.RemoteKeyCode.KEYCODE_BACK) },
                            onHome = { sendKey(Remotemessage.RemoteKeyCode.KEYCODE_HOME) },
                            onMenu = { sendKey(Remotemessage.RemoteKeyCode.KEYCODE_MENU) },
                            modifier = Modifier.fillMaxWidth(0.92f),
                            onBackHold = { pressed ->
                                sendKeyHold(Remotemessage.RemoteKeyCode.KEYCODE_BACK, pressed)
                            },
                            onHomeHold = { pressed ->
                                sendKeyHold(Remotemessage.RemoteKeyCode.KEYCODE_HOME, pressed)
                            },
                        )

                        RemoteMediaRow(
                            onPrevious = { sendKey(Remotemessage.RemoteKeyCode.KEYCODE_MEDIA_PREVIOUS) },
                            onPlayPause = { sendKey(Remotemessage.RemoteKeyCode.KEYCODE_MEDIA_PLAY_PAUSE) },
                            onNext = { sendKey(Remotemessage.RemoteKeyCode.KEYCODE_MEDIA_NEXT) },
                            modifier = Modifier.fillMaxWidth(0.7f),
                        )

                        // Bottom Controls: Numbers on left, Joined Volume in center, Extras on right
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            val digits = baseTvDevice.getAllDigits()
                            if (digits.isNotEmpty()) {
                                AndroidTvButtonDigits(
                                    digitButtons = digits,
                                    size = 64.dp,
                                    onClick = { button ->
                                        button.getRemoteKeyCode()?.let { sendKey(it) }
                                    },
                                )
                            } else {
                                Spacer(modifier = Modifier.size(64.dp))
                            }

                            RemoteVolumePill(
                                onVolumeUp = {
                                    sendKey(Remotemessage.RemoteKeyCode.KEYCODE_VOLUME_UP)
                                },
                                onVolumeDown = {
                                    sendKey(Remotemessage.RemoteKeyCode.KEYCODE_VOLUME_DOWN)
                                },
                            )

                            val offScreenNonDigits = baseTvDevice.getAllOffScreenNonDigits()
                            if (offScreenNonDigits.isNotEmpty()) {
                                AndroidTvButtonExtra(
                                    extraButtons = offScreenNonDigits,
                                    size = 64.dp,
                                    onClick = { button ->
                                        if (button.isKeyboardAction()) {
                                            showKeyboardDialog = true
                                        } else {
                                            button.getRemoteKeyCode()?.let { sendKey(it) }
                                        }
                                    },
                                )
                            } else {
                                Spacer(modifier = Modifier.size(64.dp))
                            }
                        }
                    }
                } else {
                    AndroidTvUniversalRemote(
                        tvDevice = baseTvDevice,
                        layoutLimits = layoutLimits,
                        onSendKey = { sendKey(it) },
                        onOpenKeyboard = { showKeyboardDialog = true },
                        onSendKeyHold = { key, pressed -> sendKeyHold(key, pressed) },
                    )
                }
            }
            val controlsModifier = Modifier.onGloballyPositioned { coordinates ->
                layoutLimits = coordinates.boundsInWindow()
            }

            if (isLandscape && !isEditingLayout) {
                // Landscape: info + apps on the left, controls on the right.
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(paddingValues),
                ) {
                    Column(
                        modifier = Modifier
                            .weight(0.42f)
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState()),
                    ) {
                        remoteHeader()
                    }
                    Box(
                        modifier = controlsModifier
                            .weight(0.58f)
                            .fillMaxHeight(),
                        content = remoteControls,
                    )
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(paddingValues),
                ) {
                    if (!isEditingLayout) remoteHeader()
                    Box(
                        modifier = controlsModifier
                            .fillMaxWidth()
                            .weight(1f),
                        content = remoteControls,
                    )
                }
            }
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
                    .padding(32.dp),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    when (pairingStatus) {
                        PairingStatus.PAIRING -> {
                            CircularProgressIndicator(
                                modifier = Modifier.size(48.dp),
                                strokeWidth = 4.dp,
                            )
                            Spacer(modifier = Modifier.height(24.dp))
                            Text(
                                text = "Pairing",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "Follow the prompt on your TV screen to pair",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                            )
                        }
                        PairingStatus.CANCELLED -> {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier.size(72.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Outlined.Tv,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(36.dp),
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(24.dp))
                            Text(
                                text = "Pairing Cancelled",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "Pairing is required to control this TV.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                            )
                            Spacer(modifier = Modifier.height(24.dp))
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                OutlinedButton(
                                    onClick = onBack,
                                    shape = RoundedCornerShape(24.dp),
                                ) {
                                    Text("Go Back")
                                }
                                Button(
                                    onClick = { startPairing() },
                                    shape = RoundedCornerShape(24.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Refresh,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Pair TV")
                                }
                            }
                        }
                        PairingStatus.FAILED -> {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.errorContainer,
                                modifier = Modifier.size(72.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Outlined.ErrorOutline,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onErrorContainer,
                                        modifier = Modifier.size(36.dp),
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(24.dp))
                            val isNotFound = pairingErrorMessage
                                ?.contains("find or reach", ignoreCase = true) == true
                            Text(
                                text = if (isNotFound) "Device Not Found" else "Pairing Failed",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.error,
                                textAlign = TextAlign.Center,
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = pairingErrorMessage
                                    ?: "Could not pair with the TV. Please try again.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                            )
                            Spacer(modifier = Modifier.height(24.dp))
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                OutlinedButton(
                                    onClick = onBack,
                                    shape = RoundedCornerShape(24.dp),
                                ) {
                                    Text("Go Back")
                                }
                                Button(
                                    onClick = { startPairing() },
                                    shape = RoundedCornerShape(24.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Refresh,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Try Again")
                                }
                            }
                        }
                        PairingStatus.IDLE -> {
                            val state = connectionState
                            if (state is AndroidTvClient.ConnectionState.Error) {
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.errorContainer,
                                    modifier = Modifier.size(72.dp),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Outlined.ErrorOutline,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onErrorContainer,
                                            modifier = Modifier.size(36.dp),
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(24.dp))
                                Text(
                                    text = state.title,
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.error,
                                    textAlign = TextAlign.Center,
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = state.message,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center,
                                )
                                Spacer(modifier = Modifier.height(24.dp))
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    OutlinedButton(
                                        onClick = onBack,
                                        shape = RoundedCornerShape(24.dp),
                                    ) {
                                        Text("Go Back")
                                    }
                                    Button(
                                        onClick = { client.connect(host) },
                                        shape = RoundedCornerShape(24.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Refresh,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text("Retry")
                                    }
                                }
                            } else {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(48.dp),
                                    strokeWidth = 4.dp,
                                )
                                Spacer(modifier = Modifier.height(24.dp))
                                Text(
                                    text = "Connecting...",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Keyboard sheet: opened by the Keyboard button, or automatically when the TV
    // focuses a text field. Typing is mirrored to the TV live.
    if (showKeyboardDialog) {
        val field = keyboardField ?: imeRequest
        TvKeyboardSheet(
            initialText = field?.text.orEmpty(),
            label = field?.label,
            onEdit = { deleteCount, insert -> client.editImeText(deleteCount, insert) },
            onSubmit = {
                vibrate()
                client.sendImeSubmit()
            },
            onDismiss = {
                showKeyboardDialog = false
                keyboardField = null
            },
        )
    }

    // Pairing Dialog
    if (showPairingDialog) {
        AlertDialog(
            onDismissRequest = {
                activePairingSession?.close()
                activePairingSession = null
                showPairingDialog = false
                pairingStatus = PairingStatus.CANCELLED
            },
            title = { Text("Pairing with TV") },
            text = {
                Column {
                    if (isPairingLoading && activePairingSession == null) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(24.dp))
                            Spacer(modifier = Modifier.width(16.dp))
                            Text("Initiating connection with TV...")
                        }
                    } else {
                        Text(
                            text = "Enter the 6-character alphanumeric code " +
                                "displayed on your TV screen:",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        OutlinedTextField(
                            value = pairingPin,
                            onValueChange = {
                                if (it.length <= 6) pairingPin = it.uppercase()
                            },
                            label = { Text("6-character code") },
                            placeholder = { Text("e.g. 1A2B3C") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(
                                capitalization = KeyboardCapitalization.Characters,
                            ),
                            modifier = Modifier.fillMaxWidth(),
                            isError = pairingError != null,
                        )
                        if (pairingError != null) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = pairingError ?: "",
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }
                }
            },
            confirmButton = {
                if (activePairingSession != null) {
                    Button(
                        onClick = { submitPin(pairingPin) },
                        enabled = pairingPin.length == 6 && !isPairingLoading,
                    ) {
                        if (isPairingLoading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                color = MaterialTheme.colorScheme.onPrimary,
                            )
                        } else {
                            Text("Pair")
                        }
                    }
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        activePairingSession?.close()
                        activePairingSession = null
                        showPairingDialog = false
                        pairingStatus = PairingStatus.CANCELLED
                    },
                ) {
                    Text("Cancel")
                }
            },
        )
    }
}

@Composable
private fun AndroidTvButton(
    icon: ImageVector,
    contentDescription: String,
    tint: Color = MaterialTheme.colorScheme.onSurface,
    containerColor: Color = MaterialTheme.colorScheme.surfaceVariant,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = containerColor,
        modifier = Modifier.size(56.dp),
        tonalElevation = 2.dp,
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = tint,
                modifier = Modifier.size(26.dp),
            )
        }
    }
}

private enum class TouchpadDirection {
    UP,
    DOWN,
    LEFT,
    RIGHT,
}

@Composable
private fun AndroidTvTouchpad(
    onSendKey: (Remotemessage.RemoteKeyCode) -> Unit,
    modifier: Modifier = Modifier,
    onHoldCenter: ((pressed: Boolean) -> Unit)? = null,
) {
    val coroutineScope = rememberCoroutineScope()
    val currentOnHoldCenter by rememberUpdatedState(onHoldCenter)
    var isTouched by remember { mutableStateOf(false) }
    var touchPos by remember { mutableStateOf<Offset?>(null) }
    var activeDirection by remember { mutableStateOf<TouchpadDirection?>(null) }

    val primaryColor = MaterialTheme.colorScheme.primary
    val outlineColor = MaterialTheme.colorScheme.outlineVariant

    Box(
        modifier = modifier
            .fillMaxWidth(0.85f)
            .fillMaxHeight()
            .clip(RoundedCornerShape(32.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
            .border(
                width = 1.5.dp,
                color =
                if (isTouched) {
                    primaryColor.copy(alpha = 0.6f)
                } else {
                    outlineColor.copy(alpha = 0.8f)
                },
                shape = RoundedCornerShape(32.dp),
            )
            .pointerInput(Unit) {
                val touchSlop = viewConfiguration.touchSlop
                val swipeThreshold = 36.dp.toPx()
                val continuousStep = 52.dp.toPx()

                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val downTime = System.currentTimeMillis()
                    val startPos = down.position
                    var lastTriggerPos = down.position
                    var lastPos = down.position
                    var lastEventTime = downTime
                    var lastMoveTime = downTime
                    var lastRepeatTime = 0L
                    var lastDirectionKey: Remotemessage.RemoteKeyCode? = null
                    var totalMoved = 0f
                    var isSwipeTriggered = false
                    var isMultiTouch = false

                    touchPos = down.position
                    isTouched = true

                    fun sendDirection(key: Remotemessage.RemoteKeyCode, times: Int = 1) {
                        repeat(times) { onSendKey(key) }
                        activeDirection = when (key) {
                            Remotemessage.RemoteKeyCode.KEYCODE_DPAD_UP -> TouchpadDirection.UP
                            Remotemessage.RemoteKeyCode.KEYCODE_DPAD_DOWN -> TouchpadDirection.DOWN
                            Remotemessage.RemoteKeyCode.KEYCODE_DPAD_LEFT -> TouchpadDirection.LEFT
                            else -> TouchpadDirection.RIGHT
                        }
                        coroutineScope.launch {
                            delay(200)
                            activeDirection = null
                        }
                    }

                    // Holding still on the pad sends a real long-press of OK:
                    // START_LONG once the hold threshold passes, END_LONG on release.
                    var isHolding = false
                    try {
                        while (true) {
                            val now = System.currentTimeMillis()
                            // When to wake up without a pointer event: to start a long OK,
                            // or to auto-repeat the last swipe direction while the finger rests.
                            val timeout: Long? = when {
                                currentOnHoldCenter != null && !isHolding && !isSwipeTriggered &&
                                    !isMultiTouch && totalMoved < touchSlop ->
                                    HOLD_THRESHOLD_MS - (now - downTime)
                                isSwipeTriggered && lastDirectionKey != null && !isMultiTouch ->
                                    if (lastRepeatTime == 0L) {
                                        TOUCHPAD_REPEAT_DELAY_MS - (now - lastMoveTime)
                                    } else {
                                        TOUCHPAD_REPEAT_INTERVAL_MS - (now - lastRepeatTime)
                                    }
                                else -> null
                            }
                            val event = when {
                                timeout == null -> awaitPointerEvent(PointerEventPass.Main)
                                timeout > 0 -> withTimeoutOrNull(timeout) {
                                    awaitPointerEvent(PointerEventPass.Main)
                                }
                                else -> null
                            }
                            if (event == null) {
                                if (!isSwipeTriggered) {
                                    isHolding = true
                                    currentOnHoldCenter?.invoke(true)
                                } else {
                                    lastDirectionKey?.let { sendDirection(it) }
                                    lastRepeatTime = System.currentTimeMillis()
                                }
                                continue
                            }

                            val pressed = event.changes.filter { it.pressed }
                            if (pressed.size >= 2 && !isSwipeTriggered && !isHolding) {
                                isMultiTouch = true
                            }

                            if (pressed.isEmpty()) {
                                // All fingers lifted.
                                val duration = System.currentTimeMillis() - downTime
                                if (isMultiTouch && !isSwipeTriggered) {
                                    onSendKey(Remotemessage.RemoteKeyCode.KEYCODE_BACK)
                                } else if (!isHolding && !isSwipeTriggered && totalMoved < touchSlop &&
                                    duration < 600
                                ) {
                                    onSendKey(Remotemessage.RemoteKeyCode.KEYCODE_DPAD_CENTER)
                                }
                                event.changes.forEach { it.consume() }
                                break
                            }

                            val current = pressed.firstOrNull { it.id == down.id } ?: pressed.first()
                            val currentPos = current.position
                            touchPos = currentPos

                            if (isHolding || isMultiTouch) {
                                // No swiping during a long-press or a two-finger tap.
                                event.changes.forEach { it.consume() }
                                continue
                            }

                            val nowEvent = System.currentTimeMillis()
                            val moved = (currentPos - lastPos).getDistance()
                            val speed = moved / (nowEvent - lastEventTime).coerceAtLeast(1L) // px per ms
                            if (moved > touchSlop / 2) {
                                lastMoveTime = nowEvent
                                lastRepeatTime = 0L
                            }
                            lastPos = currentPos
                            lastEventTime = nowEvent

                            val dxTotal = currentPos.x - startPos.x
                            val dyTotal = currentPos.y - startPos.y
                            val distTotal = sqrt(dxTotal * dxTotal + dyTotal * dyTotal)
                            if (distTotal > totalMoved) totalMoved = distTotal

                            val dxStep = currentPos.x - lastTriggerPos.x
                            val dyStep = currentPos.y - lastTriggerPos.y

                            // Faster swipes need less distance per step (acceleration).
                            val speedFactor = (1f + speed / TOUCHPAD_SPEED_FOR_DOUBLE).coerceIn(1f, 3f)
                            val step = if (!isSwipeTriggered) swipeThreshold else continuousStep / speedFactor

                            if (abs(dxStep) >= step || abs(dyStep) >= step) {
                                val horizontal = abs(dxStep) > abs(dyStep)
                                val key = when {
                                    horizontal && dxStep > 0 -> Remotemessage.RemoteKeyCode.KEYCODE_DPAD_RIGHT
                                    horizontal -> Remotemessage.RemoteKeyCode.KEYCODE_DPAD_LEFT
                                    dyStep > 0 -> Remotemessage.RemoteKeyCode.KEYCODE_DPAD_DOWN
                                    else -> Remotemessage.RemoteKeyCode.KEYCODE_DPAD_UP
                                }
                                val distance = if (horizontal) abs(dxStep) else abs(dyStep)
                                val times = (distance / step).toInt().coerceIn(1, TOUCHPAD_MAX_STEPS_PER_EVENT)
                                sendDirection(key, times)
                                lastDirectionKey = key
                                isSwipeTriggered = true
                                lastTriggerPos = currentPos
                                current.consume()
                            }
                        }
                    } finally {
                        if (isHolding) currentOnHoldCenter?.invoke(false)
                    }

                    isTouched = false
                    touchPos = null
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        // Visual touch indicator / trail
        Canvas(modifier = Modifier.fillMaxSize()) {
            touchPos?.let { pos ->
                drawCircle(
                    color = primaryColor.copy(alpha = 0.15f),
                    radius = 36.dp.toPx(),
                    center = pos,
                )
                drawCircle(
                    color = primaryColor.copy(alpha = 0.5f),
                    radius = 8.dp.toPx(),
                    center = pos,
                )
            }
        }

        // Top Chevron (Up)
        Icon(
            imageVector = Icons.Outlined.KeyboardArrowUp,
            contentDescription = "Up",
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 10.dp)
                .size(32.dp),
            tint = if (activeDirection == TouchpadDirection.UP) {
                primaryColor
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
            },
        )

        // Bottom Chevron (Down)
        Icon(
            imageVector = Icons.Outlined.KeyboardArrowDown,
            contentDescription = "Down",
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 10.dp)
                .size(32.dp),
            tint = if (activeDirection == TouchpadDirection.DOWN) {
                primaryColor
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
            },
        )

        // Left Chevron (Left)
        Icon(
            imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowLeft,
            contentDescription = "Left",
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(start = 12.dp)
                .size(32.dp),
            tint = if (activeDirection == TouchpadDirection.LEFT) {
                primaryColor
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
            },
        )

        // Right Chevron (Right)
        Icon(
            imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
            contentDescription = "Right",
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 12.dp)
                .size(32.dp),
            tint = if (activeDirection == TouchpadDirection.RIGHT) {
                primaryColor
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
            },
        )

        // Center Hint / Status
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(54.dp)
                    .clip(CircleShape)
                    .background(
                        if (isTouched) {
                            primaryColor.copy(alpha = 0.2f)
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
                        },
                    )
                    .border(
                        1.dp,
                        if (isTouched) {
                            primaryColor
                        } else {
                            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                        },
                        CircleShape,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Outlined.TouchApp,
                    contentDescription = null,
                    modifier = Modifier.size(26.dp),
                    tint =
                    if (isTouched) {
                        primaryColor
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                    },
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Swipe to move • Tap for OK",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
            )
        }
    }
}
