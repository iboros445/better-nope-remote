package com.monuk7735.nope.remote

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.ui.draw.rotate
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.LinearEasing
import com.monuk7735.nope.remote.composables.AuroraBackground
import com.monuk7735.nope.remote.composables.GlassCard
import com.monuk7735.nope.remote.composables.LiveDot
import com.monuk7735.nope.remote.composables.OrbTone
import com.monuk7735.nope.remote.composables.Pebble
import com.monuk7735.nope.remote.composables.PebbleIconButton
import com.monuk7735.nope.remote.composables.PebbleStyle
import com.monuk7735.nope.remote.composables.PrimaryPill
import com.monuk7735.nope.remote.composables.SectionHeader
import com.monuk7735.nope.remote.composables.SignalOrb
import com.monuk7735.nope.remote.composables.StatusChip
import com.monuk7735.nope.remote.ui.theme.LiveGreen
import com.monuk7735.nope.remote.ui.theme.Mono
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.SettingsInputAntenna
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Tv
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.lifecycleScope
import com.monuk7735.nope.remote.androidtv.discovery.AndroidTvDiscoveryManager
import com.monuk7735.nope.remote.androidtv.discovery.DiscoveredTvDevice
import com.monuk7735.nope.remote.androidtv.ssl.AndroidTvSslManager
import com.monuk7735.nope.remote.composables.AppBar
import com.monuk7735.nope.remote.composables.EmptyState
import com.monuk7735.nope.remote.composables.MacroSequenceCard
import com.monuk7735.nope.remote.composables.RemoteTile
import com.monuk7735.nope.remote.composables.ReorderHomeSectionsDialog
import com.monuk7735.nope.remote.models.database.RemoteDataDBModel
import com.monuk7735.nope.remote.models.database.SavedTvDeviceDBModel
import com.monuk7735.nope.remote.ui.theme.NopeRemoteTheme
import com.monuk7735.nope.remote.ui.theme.rememberThemeSettings
import com.monuk7735.nope.remote.utils.HomeSection
import com.monuk7735.nope.remote.utils.VibrationHelper
import com.monuk7735.nope.remote.viewmodels.HomeActivityViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@ExperimentalFoundationApi
@OptIn(ExperimentalMaterial3Api::class, ExperimentalComposeUiApi::class)
class HomeActivity : ComponentActivity() {

    private lateinit var viewModel: HomeActivityViewModel

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        // The bottom bar draws its own background down to the screen edge.
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
            window.isNavigationBarContrastEnforced = false
        }

        viewModel = ViewModelProvider(this)[HomeActivityViewModel::class.java]

        // Open straight into the last used TV on a fresh launch (the list stays underneath,
        // so Back returns to it). Not on recreation (rotation) or when coming back from it.
        if (savedInstanceState == null && intent?.action == Intent.ACTION_MAIN) {
            val prefs = getSharedPreferences(getString(R.string.shared_pref_app_settings), MODE_PRIVATE)
            val lastHost = prefs.getString(AndroidTvRemoteActivity.PREF_LAST_TV_HOST, null)
            if (lastHost != null && prefs.getBoolean(AndroidTvRemoteActivity.PREF_OPEN_LAST_TV, true)) {
                startActivity(
                    Intent(this, AndroidTvRemoteActivity::class.java).apply {
                        putExtra("host", lastHost)
                        putExtra("name", prefs.getString(AndroidTvRemoteActivity.PREF_LAST_TV_NAME, null))
                    },
                )
            }
        }

        setContent {
            val themeSettings = rememberThemeSettings()
            NopeRemoteTheme(
                useDarkTheme = themeSettings.useDarkTheme,
                useDynamicColors = themeSettings.useDynamicColors,
            ) { Root() }
        }
    }

    @Composable
    fun Root() {
        val pageCount = if (viewModel.hasIrBlaster) 2 else 1
        val pagerState = rememberPagerState(pageCount = { pageCount })
        val coroutineScope = rememberCoroutineScope()

        val remotesGridState = rememberLazyGridState()
        val macrosListState = rememberLazyListState()

        val isFabExpanded by remember {
            derivedStateOf {
                if (pagerState.currentPage == 0) {
                    remotesGridState.firstVisibleItemIndex == 0
                } else {
                    macrosListState.firstVisibleItemIndex == 0
                }
            }
        }

        val context = LocalContext.current
        val allRemotes by viewModel.allRemotesInfo.observeAsState(emptyList())
        val allMacros by viewModel.allMacros.observeAsState(emptyList())
        val allWifiRemotes by viewModel.allWifiRemotes.observeAsState(emptyList())
        val homeSections by viewModel.homeSections.collectAsState()

        val isWifiEnabled = homeSections.find { it.section == HomeSection.WIFI }?.isEnabled == true
        val isIrEnabled = homeSections.find { it.section == HomeSection.IR }?.isEnabled == true

        val discoveryManager = remember { AndroidTvDiscoveryManager(context) }
        val discoveredTvs by discoveryManager.discoveredDevices.collectAsState()
        val isDiscovering by discoveryManager.isDiscovering.collectAsState()

        DisposableEffect(isWifiEnabled) {
            if (isWifiEnabled) {
                discoveryManager.startDiscovery()
            }
            onDispose {
                discoveryManager.stopDiscovery()
            }
        }

        val lifecycleOwner = LocalLifecycleOwner.current
        var openingTvHost by remember { mutableStateOf<String?>(null) }

        DisposableEffect(lifecycleOwner) {
            val observer = LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_RESUME) {
                    openingTvHost = null
                    viewModel.refreshSections()
                    if (isWifiEnabled && !discoveryManager.isDiscovering.value) {
                        discoveryManager.rescan()
                    }
                }
            }
            lifecycleOwner.lifecycle.addObserver(observer)
            onDispose {
                lifecycleOwner.lifecycle.removeObserver(observer)
            }
        }

        LaunchedEffect(Unit) {
            withContext(Dispatchers.IO) {
                try {
                    AndroidTvSslManager.getInstance(context)
                } catch (_: Exception) {}
            }
        }

        var showManualIpDialog by remember { mutableStateOf(false) }
        var showReorderSectionsDialog by remember { mutableStateOf(false) }
        var selectedRemoteForDeletion by remember { mutableStateOf<RemoteDataDBModel?>(null) }
        var selectedWifiRemoteForDeletion by remember {
            mutableStateOf<SavedTvDeviceDBModel?>(null)
        }

        val onlineTvCount = remember(discoveredTvs) { discoveredTvs.map { it.host }.distinct().size }
        var isRescanTriggered by remember { mutableStateOf(false) }
        LaunchedEffect(isDiscovering) {
            if (!isDiscovering) isRescanTriggered = false
        }
        val isSearchingTvs = isDiscovering || isRescanTriggered
        val unsavedDiscoveredTvs = remember(allWifiRemotes, discoveredTvs) {
            discoveredTvs.filter { d -> allWifiRemotes.none { s -> s.host == d.host } }
                .distinctBy { it.host }
        }

        AuroraBackground(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            topBar = {
                HomeHeader(
                    onlineCount = onlineTvCount,
                    isSearching = isDiscovering,
                    onCustomize = { showReorderSectionsDialog = true },
                    onSettings = { startActivity(Intent(context, SettingsActivity::class.java)) },
                )
            },
            bottomBar = {
                if (viewModel.hasIrBlaster) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.92f),
                        tonalElevation = 0.dp,
                    ) {
                        NavigationBarItem(
                            selected = pagerState.currentPage == 0,
                            onClick = {
                                coroutineScope.launch { pagerState.animateScrollToPage(0) }
                            },
                            label = {
                                Text(
                                    "Remotes",
                                    style = MaterialTheme.typography.labelMedium,
                                )
                            },
                            icon = {
                                Icon(
                                    painter = painterResource(id = R.drawable.ic_ir_remote),
                                    contentDescription = null,
                                    modifier = Modifier.size(24.dp),
                                )
                            },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.primary,
                                indicatorColor = MaterialTheme.colorScheme.primary
                                    .copy(alpha = 0.16f),
                            ),
                        )
                        NavigationBarItem(
                            selected = pagerState.currentPage == 1,
                            onClick = {
                                coroutineScope.launch { pagerState.animateScrollToPage(1) }
                            },
                            label = {
                                Text(
                                    "Macros",
                                    style = MaterialTheme.typography.labelMedium,
                                )
                            },
                            icon = {
                                Icon(
                                    painter = painterResource(id = R.drawable.ic_macro),
                                    contentDescription = null,
                                    modifier = Modifier.size(24.dp),
                                )
                            },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.primary,
                                indicatorColor = MaterialTheme.colorScheme.primary
                                    .copy(alpha = 0.16f),
                            ),
                        )
                    }
                }
            },
            floatingActionButton = {
                val fabColor = MaterialTheme.colorScheme.primary

                Pebble(
                    onClick = {
                        if (pagerState.currentPage == 0) {
                            if (isIrEnabled && viewModel.hasIrBlaster) {
                                startActivity(Intent(context, AddRemoteActivity::class.java))
                            } else {
                                showManualIpDialog = true
                            }
                        } else {
                            startActivity(Intent(context, AddEditMacroActivity::class.java))
                        }
                    },
                    shape = CircleShape,
                    style = PebbleStyle.Accent,
                    elevation = 14.dp,
                    modifier = Modifier
                        .navigationBarsPadding()
                        .padding(bottom = if (viewModel.hasIrBlaster) 0.dp else 8.dp),
                ) {
                    Row(
                        modifier = Modifier.padding(
                            horizontal = if (isFabExpanded) 24.dp else 16.dp,
                            vertical = 16.dp,
                        ),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Add,
                            contentDescription = null,
                            modifier = Modifier.size(24.dp),
                        )

                        AnimatedVisibility(
                            visible = isFabExpanded,
                            enter = expandHorizontally() + fadeIn(),
                            exit = shrinkHorizontally() + fadeOut(),
                        ) {
                            Row {
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(
                                    text = if (pagerState.currentPage == 0) {
                                        if (isIrEnabled && viewModel.hasIrBlaster) {
                                            "Add Remote"
                                        } else {
                                            "Connect TV"
                                        }
                                    } else {
                                        "Add Macro"
                                    },
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
            },
        ) { innerPadding ->
            val vibrator = remember(context) {
                VibrationHelper.getVibrator(context)
            }

            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .fillMaxSize()
                    .consumeWindowInsets(innerPadding),
            ) { pageIndex ->
                when (pageIndex) {
                    0 -> {
                        LazyVerticalGrid(
                            state = remotesGridState,
                            columns = GridCells.Adaptive(160.dp),
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(
                                start = 16.dp,
                                end = 16.dp,
                                top = innerPadding.calculateTopPadding() + 8.dp,
                                bottom = innerPadding.calculateBottomPadding() +
                                    WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 96.dp,
                            ),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            if (!viewModel.hasIrBlaster && isWifiEnabled) {
                                item(span = { GridItemSpan(maxLineSpan) }) {
                                    WifiRemoteModeBanner()
                                }
                            }

                            val enabledSections = homeSections.filter { it.isEnabled }
                            for (sectionItem in enabledSections) {
                                when (sectionItem.section) {
                                    HomeSection.WIFI -> {
                                        fun openTv(host: String, name: String) {
                                            openingTvHost = host
                                            viewModel.saveWifiRemote(name, host)
                                            startActivity(
                                                Intent(
                                                    context,
                                                    AndroidTvRemoteActivity::class.java,
                                                ).apply {
                                                    putExtra("host", host)
                                                    putExtra("name", name)
                                                },
                                            )
                                        }
                                        item(span = { GridItemSpan(maxLineSpan) }, key = "header_wifi") {
                                            AndroidTvSectionHeader(
                                                isSearching = isSearchingTvs,
                                                onRescan = {
                                                    isRescanTriggered = true
                                                    discoveryManager.rescan()
                                                },
                                                onAddManual = { showManualIpDialog = true },
                                            )
                                        }
                                        if (allWifiRemotes.isEmpty() && unsavedDiscoveredTvs.isEmpty()) {
                                            item(span = { GridItemSpan(maxLineSpan) }, key = "empty_wifi") {
                                                AndroidTvEmptyCard(
                                                    isSearching = isSearchingTvs,
                                                    onAddManual = { showManualIpDialog = true },
                                                )
                                            }
                                        }
                                        items(
                                            allWifiRemotes.size,
                                            key = { "tv_saved_${allWifiRemotes[it].host}" },
                                            span = { GridItemSpan(maxLineSpan) },
                                        ) { i ->
                                            val tv = allWifiRemotes[i]
                                            TvCard(
                                                name = tv.name,
                                                host = tv.host,
                                                isSaved = true,
                                                isOnline = discoveredTvs.any { it.host == tv.host },
                                                isOpening = tv.host == openingTvHost,
                                                onClick = { openTv(tv.host, tv.name) },
                                                onLongClick = { selectedWifiRemoteForDeletion = tv },
                                                modifier = Modifier.animateItem(),
                                            )
                                        }
                                        items(
                                            unsavedDiscoveredTvs.size,
                                            key = { "tv_found_${unsavedDiscoveredTvs[it].host}" },
                                            span = { GridItemSpan(maxLineSpan) },
                                        ) { i ->
                                            val tv = unsavedDiscoveredTvs[i]
                                            TvCard(
                                                name = tv.name,
                                                host = tv.host,
                                                isSaved = false,
                                                isOnline = true,
                                                isOpening = tv.host == openingTvHost,
                                                onClick = { openTv(tv.host, tv.name) },
                                                modifier = Modifier.animateItem(),
                                            )
                                        }
                                    }

                                    HomeSection.IR -> {
                                        if (allRemotes.isNotEmpty()) {
                                            item(span = {
                                                GridItemSpan(maxLineSpan)
                                            }, key = "header_ir") {
                                                SectionHeader(title = "IR remotes")
                                            }

                                            items(
                                                allRemotes.size,
                                                key = { "remote_${allRemotes[it].id}" },
                                            ) { i ->
                                                val remote = allRemotes[i]
                                                RemoteTile(
                                                    name = remote.name,
                                                    deviceType =
                                                    "${remote.brand} ${remote.type}",
                                                    icon = remote.getIcon(),
                                                    onClick = {
                                                        if (!viewModel.hasIrBlaster) {
                                                            Toast.makeText(
                                                                context,
                                                                "This remote requires an IR " +
                                                                    "blaster, which was not " +
                                                                    "found on this device.",
                                                                Toast.LENGTH_LONG,
                                                            ).show()
                                                        } else {
                                                            val intent = Intent(
                                                                context,
                                                                RemoteControlActivity::class.java,
                                                            ).apply {
                                                                putExtra("remote", remote)
                                                            }
                                                            startActivity(intent)
                                                        }
                                                    },
                                                    onLongClick = {
                                                        selectedRemoteForDeletion = remote
                                                    },
                                                    modifier = Modifier.height(148.dp),
                                                )
                                            }
                                        } else if (viewModel.hasIrBlaster) {
                                            item(span = {
                                                GridItemSpan(maxLineSpan)
                                            }, key = "empty_ir") {
                                                EmptyIrRemotesCard()
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    1 -> {
                        if (allMacros.isEmpty()) {
                            EmptyState(
                                text = "No Macros Yet",
                                secondaryText =
                                "Create sequences of commands for one-tap control",
                                icon = Icons.Outlined.AutoFixHigh,
                            )
                        } else {
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                state = macrosListState,
                                contentPadding = PaddingValues(
                                    top = innerPadding.calculateTopPadding() + 8.dp,
                                    bottom = innerPadding.calculateBottomPadding() + 96.dp,
                                ),
                            ) {
                                items(allMacros.size) { i ->
                                    MacroSequenceCard(
                                        name = allMacros[i].name,
                                        stepCount = allMacros[i].macroUnits.size,
                                        onExecute = {
                                            if (!viewModel.hasIrBlaster) {
                                                Toast.makeText(
                                                    context,
                                                    "IR macros require an IR blaster.",
                                                    Toast.LENGTH_SHORT,
                                                ).show()
                                            } else {
                                                lifecycleScope.launch(Dispatchers.Main) {
                                                    allMacros[i].execute(
                                                        viewModel.irController,
                                                        vibrator,
                                                    )
                                                }
                                            }
                                        },
                                        onEdit = {
                                            startActivity(
                                                Intent(
                                                    context,
                                                    AddEditMacroActivity::class.java,
                                                ).apply {
                                                    putExtra(
                                                        "macro_data",
                                                        allMacros[i],
                                                    )
                                                },
                                            )
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (showManualIpDialog) {
                ManualIpConnectDialog(
                    onDismiss = { showManualIpDialog = false },
                    onConnect = { host, name ->
                        showManualIpDialog = false
                        viewModel.saveWifiRemote(name, host)
                        startActivity(
                            Intent(context, AndroidTvRemoteActivity::class.java).apply {
                                putExtra("host", host)
                                putExtra("name", name)
                            },
                        )
                    },
                )
            }

            if (selectedRemoteForDeletion != null) {
                ModalBottomSheet(
                    onDismissRequest = { selectedRemoteForDeletion = null },
                    containerColor = MaterialTheme.colorScheme.surface,
                    sheetState = rememberModalBottomSheetState(),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp)
                            .padding(bottom = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = "Delete Remote?",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Are you sure you want to delete " +
                                "\"${selectedRemoteForDeletion?.name}\"? " +
                                "This action cannot be undone.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(modifier = Modifier.height(24.dp))
                        Button(
                            onClick = {
                                selectedRemoteForDeletion?.let { remote ->
                                    viewModel.deleteRemote(remote)
                                }
                                selectedRemoteForDeletion = null
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.error,
                                contentColor = MaterialTheme.colorScheme.onError,
                            ),
                            modifier = Modifier.fillMaxWidth(),
                        ) { Text("Delete") }
                        Spacer(modifier = Modifier.height(12.dp))
                        OutlinedButton(
                            onClick = { selectedRemoteForDeletion = null },
                            modifier = Modifier.fillMaxWidth(),
                        ) { Text("Cancel") }
                    }
                }
            }

            if (selectedWifiRemoteForDeletion != null) {
                ModalBottomSheet(
                    onDismissRequest = { selectedWifiRemoteForDeletion = null },
                    containerColor = MaterialTheme.colorScheme.surface,
                    sheetState = rememberModalBottomSheetState(),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp)
                            .padding(bottom = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = "Remove Saved TV?",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Are you sure you want to remove " +
                                "\"${selectedWifiRemoteForDeletion?.name}\" " +
                                "(${selectedWifiRemoteForDeletion?.host}) from saved TVs?",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(modifier = Modifier.height(24.dp))
                        Button(
                            onClick = {
                                selectedWifiRemoteForDeletion?.let { tv ->
                                    viewModel.deleteWifiRemote(tv)
                                }
                                selectedWifiRemoteForDeletion = null
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.error,
                                contentColor = MaterialTheme.colorScheme.onError,
                            ),
                            modifier = Modifier.fillMaxWidth(),
                        ) { Text("Remove") }
                        Spacer(modifier = Modifier.height(12.dp))
                        OutlinedButton(
                            onClick = { selectedWifiRemoteForDeletion = null },
                            modifier = Modifier.fillMaxWidth(),
                        ) { Text("Cancel") }
                    }
                }
            }

            if (showReorderSectionsDialog) {
                ReorderHomeSectionsDialog(
                    initialSections = homeSections,
                    onSave = { viewModel.updateSections(it) },
                    onDismiss = { showReorderSectionsDialog = false },
                )
            }
        }
        }
    }
}

@Composable
private fun HomeHeader(
    onlineCount: Int,
    isSearching: Boolean,
    onCustomize: () -> Unit,
    onSettings: () -> Unit,
) {
    val hour = remember { java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY) }
    val greeting = when (hour) {
        in 5..11 -> "Good morning"
        in 12..17 -> "Good afternoon"
        in 18..22 -> "Good evening"
        else -> "Late night viewing"
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(start = 24.dp, end = 16.dp, top = 16.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = greeting,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Your remotes",
                style = MaterialTheme.typography.headlineMedium,
            )
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                when {
                    onlineCount > 0 -> {
                        LiveDot(size = 6.dp)
                        Text(
                            text = if (onlineCount == 1) "1 TV online" else "$onlineCount TVs online",
                            style = MaterialTheme.typography.labelMedium,
                            color = LiveGreen,
                        )
                    }
                    isSearching -> {
                        CircularProgressIndicator(
                            modifier = Modifier
                                .padding(end = 8.dp)
                                .size(10.dp),
                            strokeWidth = 1.5.dp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = "Searching your network…",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    else -> Text(
                        text = "No TVs online right now",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        PebbleIconButton(
            icon = Icons.Outlined.Tune,
            contentDescription = "Customize Sections",
            onClick = onCustomize,
        )
        Spacer(Modifier.width(8.dp))
        PebbleIconButton(
            icon = Icons.Outlined.Settings,
            contentDescription = "Settings",
            onClick = onSettings,
        )
    }
}

@Composable
private fun WifiRemoteModeBanner(modifier: Modifier = Modifier) {
    GlassCard(modifier = modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp)) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Wifi,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp),
                )
            }
            Spacer(modifier = Modifier.width(16.dp))
            Column {
                Text(
                    text = "Wi-Fi remote mode",
                    style = MaterialTheme.typography.titleSmall,
                )
                Text(
                    text = "No IR blaster on this phone, so it controls Android TVs over Wi-Fi.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun EmptyIrRemotesCard(modifier: Modifier = Modifier) {
    GlassCard(modifier = modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp)) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Outlined.SettingsInputAntenna,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = "No IR remotes yet. Tap Add remote to set one up for your TV, AC or box.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** Header for the Android TV section, with Add-by-IP and a rescan that spins while searching. */
@Composable
private fun AndroidTvSectionHeader(
    isSearching: Boolean,
    onRescan: () -> Unit,
    onAddManual: () -> Unit,
) {
    val spin = rememberInfiniteTransition(label = "rescan")
    val angle by spin.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(1000, easing = LinearEasing)),
        label = "rescanAngle",
    )
    SectionHeader(title = "Android TV") {
        PebbleIconButton(
            icon = Icons.Outlined.Add,
            contentDescription = "Add TV by IP",
            onClick = onAddManual,
            size = 36.dp,
            iconSize = 18.dp,
        )
        Spacer(Modifier.width(8.dp))
        Box(modifier = Modifier.rotate(if (isSearching) angle else 0f)) {
            PebbleIconButton(
                icon = Icons.Outlined.Refresh,
                contentDescription = "Rescan",
                onClick = onRescan,
                enabled = !isSearching,
                size = 36.dp,
                iconSize = 18.dp,
            )
        }
    }
}

/** No TVs yet: a radar-like orb while searching, otherwise guidance and a clear next step. */
@Composable
private fun AndroidTvEmptyCard(isSearching: Boolean, onAddManual: () -> Unit) {
    GlassCard(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(28.dp)) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            SignalOrb(
                icon = Icons.Outlined.Tv,
                tone = if (isSearching) OrbTone.Searching else OrbTone.Idle,
                size = 56.dp,
            )
            Text(
                text = if (isSearching) "Looking for TVs…" else "No TVs found yet",
                style = MaterialTheme.typography.titleMedium,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Turn the TV on and connect it to the same Wi-Fi as this phone. " +
                    "On another network or VLAN? Add it by IP.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(16.dp))
            PrimaryPill(
                text = "Connect by IP",
                icon = Icons.Outlined.Add,
                style = PebbleStyle.Ghost,
                onClick = onAddManual,
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TvCard(
    name: String,
    host: String,
    isSaved: Boolean,
    isOnline: Boolean,
    isOpening: Boolean,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(28.dp)
    GlassCard(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .combinedClickable(
                enabled = !isOpening,
                onClick = onClick,
                onLongClick = onLongClick,
            ),
        shape = shape,
        tint = if (isOnline) MaterialTheme.colorScheme.primary else null,
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Pebble(
                modifier = Modifier.size(56.dp),
                shape = RoundedCornerShape(18.dp),
                style = if (isOnline) PebbleStyle.Accent else PebbleStyle.Raised,
            ) {
                Icon(
                    imageVector = Icons.Outlined.Tv,
                    contentDescription = null,
                    modifier = Modifier.size(26.dp),
                )
            }
            Spacer(Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = name,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = if (isSaved) host else "New TV · Tap to pair",
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = if (isSaved) Mono else null,
                    maxLines = 1,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.width(8.dp))
            when {
                isOpening -> CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    strokeWidth = 2.dp,
                )
                isOnline -> StatusChip(
                    text = if (isSaved) "Online" else "New",
                    color = LiveGreen,
                    leading = if (isSaved) {
                        { LiveDot(size = 5.dp) }
                    } else {
                        null
                    },
                )
                else -> StatusChip(
                    text = "Offline",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun ManualIpConnectDialog(
    onDismiss: () -> Unit,
    onConnect: (host: String, name: String) -> Unit,
) {
    var ipInput by remember { mutableStateOf("") }
    var nameInput by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Connect to Android TV") },
        text = {
            Column {
                Text(
                    text = "Enter the IP address of your Android TV or " +
                        "Google TV on your local network.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(16.dp))
                OutlinedTextField(
                    value = ipInput,
                    onValueChange = { input ->
                        ipInput = input.filter { it.isLetterOrDigit() || it == '.' || it == '-' }
                    },
                    label = { Text("TV IP Address or Hostname") },
                    placeholder = { Text("e.g. 192.168.1.100") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = nameInput,
                    onValueChange = { nameInput = it },
                    label = { Text("TV Name (Optional)") },
                    placeholder = { Text("Android TV") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val host = ipInput.trim()
                    val name = nameInput.trim().ifEmpty { "Android TV" }
                    onConnect(host, name)
                },
                enabled = ipInput.trim().isNotEmpty(),
            ) {
                Text("Connect")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
    )
}
