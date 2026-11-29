package com.monuk7735.nope.remote.ui.theme

import android.app.Activity
import android.content.Context
import android.content.SharedPreferences
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.monuk7735.nope.remote.R
import com.monuk7735.nope.remote.utils.SystemBarHelper

/** True when the app is drawn with the dark palette (used for glows and shadows). */
val LocalDarkTheme = staticCompositionLocalOf { true }

data class ThemeSettings(val useDarkTheme: Boolean, val useDynamicColors: Boolean)

@Composable
fun rememberThemeSettings(): ThemeSettings {
    val context = LocalContext.current
    val sharedPrefName = stringResource(R.string.shared_pref_app_settings)
    val sharedPrefs = remember {
        context.getSharedPreferences(
            sharedPrefName,
            Context.MODE_PRIVATE,
        )
    }

    val darkModeKey = stringResource(R.string.pref_settings_dark_mode)
    val dynamicColorKey = stringResource(R.string.pref_settings_dynamic_color)
    val systemInDarkTheme = isSystemInDarkTheme()

    val (settings, setSettings) = remember {
        mutableStateOf(
            ThemeSettings(
                useDarkTheme = when (sharedPrefs.getInt(darkModeKey, 0)) {
                    1 -> false
                    2 -> true
                    else -> systemInDarkTheme // Initial state using captured value
                },
                useDynamicColors = sharedPrefs.getBoolean(dynamicColorKey, false),
            ),
        )
    }

    DisposableEffect(sharedPrefs) {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { prefs, key ->
            if (key == darkModeKey || key == dynamicColorKey) {
                setSettings(
                    ThemeSettings(
                        useDarkTheme = when (prefs.getInt(darkModeKey, 0)) {
                            1 -> false
                            2 -> true
                            // Value ignored as it is overridden by finalDarkMode logic
                            else -> false
                        },
                        useDynamicColors = prefs.getBoolean(dynamicColorKey, false),
                    ),
                )
            }
        }
        sharedPrefs.registerOnSharedPreferenceChangeListener(listener)
        onDispose {
            sharedPrefs.unregisterOnSharedPreferenceChangeListener(listener)
        }
    }

    val finalDarkMode = remember(settings, systemInDarkTheme) {
        val prefMode = sharedPrefs.getInt(darkModeKey, 0)
        when (prefMode) {
            1 -> false
            2 -> true
            else -> systemInDarkTheme
        }
    }

    return settings.copy(useDarkTheme = finalDarkMode)
}

private val LightThemeColorScheme = lightColorScheme(
    primary = IrisDeep,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE4E0FF),
    onPrimaryContainer = Color(0xFF1C1366),
    inversePrimary = Iris,
    secondary = MintDeep,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD3F7EC),
    onSecondaryContainer = Color(0xFF00382A),
    tertiary = Color(0xFFE2702E),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFE3D2),
    onTertiaryContainer = Color(0xFF4A1C00),
    error = CoralDeep,
    onError = Color.White,
    errorContainer = Color(0xFFFFDDE0),
    onErrorContainer = Color(0xFF5C0712),
    background = Porcelain1,
    onBackground = PorcelainText,
    surface = Porcelain1,
    onSurface = PorcelainText,
    surfaceVariant = Porcelain3,
    onSurfaceVariant = PorcelainTextMuted,
    surfaceTint = IrisDeep,
    surfaceBright = Porcelain0,
    surfaceDim = Porcelain4,
    surfaceContainerLowest = Porcelain0,
    surfaceContainerLow = Porcelain0,
    surfaceContainer = Porcelain2,
    surfaceContainerHigh = Porcelain3,
    surfaceContainerHighest = Porcelain4,
    outline = PorcelainOutline,
    outlineVariant = Porcelain4,
    inverseSurface = Ink3,
    inverseOnSurface = InkText,
    scrim = Color.Black,
)

private val DarkThemeColorScheme = darkColorScheme(
    primary = Iris,
    onPrimary = Color(0xFF0D0830),
    primaryContainer = Color(0xFF2B2565),
    onPrimaryContainer = Color(0xFFE4E0FF),
    inversePrimary = IrisDeep,
    secondary = Mint,
    onSecondary = Color(0xFF00281E),
    secondaryContainer = Color(0xFF0D3D32),
    onSecondaryContainer = Color(0xFFBFF5E6),
    tertiary = Color(0xFFFFA06B),
    onTertiary = Color(0xFF3A1600),
    tertiaryContainer = Color(0xFF5A2A0C),
    onTertiaryContainer = Color(0xFFFFE3D2),
    error = Coral,
    onError = Color(0xFF3B0009),
    errorContainer = Color(0xFF5A1620),
    onErrorContainer = Color(0xFFFFDDE0),
    background = Ink1,
    onBackground = InkText,
    surface = Ink1,
    onSurface = InkText,
    surfaceVariant = Ink4,
    onSurfaceVariant = InkTextMuted,
    surfaceTint = Iris,
    surfaceBright = Ink5,
    surfaceDim = Ink0,
    surfaceContainerLowest = Ink0,
    surfaceContainerLow = Ink2,
    surfaceContainer = Ink3,
    surfaceContainerHigh = Ink4,
    surfaceContainerHighest = Ink5,
    outline = InkOutline,
    outlineVariant = Ink5,
    inverseSurface = InkText,
    inverseOnSurface = Ink2,
    scrim = Color.Black,
)

/** Generous, soft corners everywhere: the app is built from rounded "pebbles". */
val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(36.dp),
)

@Composable
fun NopeRemoteTheme(
    useDarkTheme: Boolean = isSystemInDarkTheme(),
    useDynamicColors: Boolean = false,
    content: @Composable () -> Unit,
) {
    val colorScheme = when {
        useDynamicColors && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (useDarkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        useDarkTheme -> DarkThemeColorScheme
        else -> LightThemeColorScheme
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window
            SystemBarHelper.setTransparentSystemBars(window)

            val insetsController = WindowCompat.getInsetsController(window, view)
            insetsController.isAppearanceLightStatusBars = !useDarkTheme
            insetsController.isAppearanceLightNavigationBars = !useDarkTheme
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = AppTypography,
        shapes = AppShapes,
    ) {
        CompositionLocalProvider(LocalDarkTheme provides useDarkTheme, content = content)
    }
}
