package com.monuk7735.nope.remote.service

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import androidx.annotation.RequiresApi
import androidx.compose.foundation.ExperimentalFoundationApi
import com.monuk7735.nope.remote.AndroidTvRemoteActivity
import com.monuk7735.nope.remote.HomeActivity
import com.monuk7735.nope.remote.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * Quick Settings tile: on = live TV remote running. Tapping it while off opens the remote for the
 * last used TV and starts the live remote from there (a foreground service can't be started from a
 * tile in the background); tapping it while on stops it.
 */
@RequiresApi(Build.VERSION_CODES.N)
@OptIn(ExperimentalFoundationApi::class) // HomeActivity is marked experimental-foundation
class TvRemoteTileService : TileService() {
    private var listenJob: Job? = null

    override fun onStartListening() {
        super.onStartListening()
        listenJob = CoroutineScope(Dispatchers.Main).launch {
            TvLiveRemoteService.activeHost.collect { updateTile(it) }
        }
    }

    override fun onStopListening() {
        listenJob?.cancel()
        listenJob = null
        super.onStopListening()
    }

    override fun onClick() {
        super.onClick()
        if (TvLiveRemoteService.activeHost.value != null) {
            TvLiveRemoteService.stop(this)
            return
        }
        val prefs = getSharedPreferences(getString(R.string.shared_pref_app_settings), Context.MODE_PRIVATE)
        val host = prefs.getString(AndroidTvRemoteActivity.PREF_LAST_TV_HOST, null)
        val intent = if (host != null) {
            Intent(this, AndroidTvRemoteActivity::class.java)
                .putExtra("host", host)
                .putExtra("name", prefs.getString(AndroidTvRemoteActivity.PREF_LAST_TV_NAME, null))
                .putExtra(AndroidTvRemoteActivity.EXTRA_START_LIVE_REMOTE, true)
        } else {
            Intent(this, HomeActivity::class.java)
        }.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        openAndCollapse(intent)
    }

    @SuppressLint("StartActivityAndCollapseDeprecated")
    private fun openAndCollapse(intent: Intent) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startActivityAndCollapse(
                PendingIntent.getActivity(this, 0, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT),
            )
        } else {
            @Suppress("DEPRECATION")
            startActivityAndCollapse(intent)
        }
    }

    private fun updateTile(activeHost: String?) {
        val tile = qsTile ?: return
        tile.state = if (activeHost != null) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.label = "TV Remote"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.subtitle = if (activeHost != null) "In status bar" else "Off"
        }
        tile.updateTile()
    }
}
