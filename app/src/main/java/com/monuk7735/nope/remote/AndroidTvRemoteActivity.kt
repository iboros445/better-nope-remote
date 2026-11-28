package com.monuk7735.nope.remote

import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.monuk7735.nope.remote.composables.AndroidTvRemoteScreen
import com.monuk7735.nope.remote.ui.theme.NopeRemoteTheme
import com.monuk7735.nope.remote.ui.theme.rememberThemeSettings

class AndroidTvRemoteActivity : ComponentActivity() {

    private var volumeKeyHandler: ((KeyEvent) -> Boolean)? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        val host = intent.getStringExtra("host") ?: run {
            finish()
            return
        }
        val name = intent.getStringExtra("name") ?: "Android TV"
        // Remember this TV so the app can open straight into it next time.
        getSharedPreferences(getString(R.string.shared_pref_app_settings), MODE_PRIVATE).edit()
            .putString(PREF_LAST_TV_HOST, host)
            .putString(PREF_LAST_TV_NAME, name)
            .apply()

        setContent {
            val themeSettings = rememberThemeSettings()
            NopeRemoteTheme(
                useDarkTheme = themeSettings.useDarkTheme,
                useDynamicColors = themeSettings.useDynamicColors,
            ) {
                AndroidTvRemoteScreen(
                    host = host,
                    deviceName = name,
                    startLiveRemote = intent.getBooleanExtra(EXTRA_START_LIVE_REMOTE, false),
                    onBack = { finish() },
                    onRegisterVolumeHandler = { volumeKeyHandler = it },
                )
            }
        }
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.keyCode == KeyEvent.KEYCODE_VOLUME_UP ||
            event.keyCode == KeyEvent.KEYCODE_VOLUME_DOWN
        ) {
            if (volumeKeyHandler?.invoke(event) == true) {
                return true
            }
        }
        return super.dispatchKeyEvent(event)
    }

    companion object {
        const val PREF_LAST_TV_HOST = "pref_last_tv_host"
        const val PREF_LAST_TV_NAME = "pref_last_tv_name"
        const val PREF_OPEN_LAST_TV = "pref_open_last_tv"

        /** Start the live status-bar remote once the screen is up (used by the Quick Settings tile). */
        const val EXTRA_START_LIVE_REMOTE = "start_live_remote"
    }
}
