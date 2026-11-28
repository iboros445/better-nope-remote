package com.monuk7735.nope.remote.session

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/** An app on the TV: what to show and how to open it. */
data class TvApp(
    val packageName: String,
    val label: String,
    /** ARGB brand colour for the monogram. */
    val color: Long,
    /** remote_app_link_launch_request link. */
    val link: String,
) {
    val monogram: String get() = label.firstOrNull { it.isLetterOrDigit() }?.uppercase() ?: "?"
}

/** Known TV apps, plus fallbacks for anything else the TV reports. */
object TvAppCatalog {
    private fun app(pkg: String, label: String, color: Long, link: String? = null) =
        TvApp(pkg, label, color, link ?: marketLaunch(pkg))

    /** Opens an installed app by package (Android TV handles market://launch as "launch"). */
    fun marketLaunch(pkg: String) = "market://launch?id=$pkg"

    private val known: Map<String, TvApp> = listOf(
        app("com.google.android.youtube.tv", "YouTube", 0xFFFF0000, "https://www.youtube.com"),
        app("com.google.android.youtube.tvmusic", "YouTube Music", 0xFFFF0000),
        app("com.teamsmart.videomanager.tv", "SmartTube", 0xFFE53935),
        app("app.smarttube.fdroid", "SmartTube", 0xFFE53935),
        app("com.netflix.ninja", "Netflix", 0xFFE50914, "https://www.netflix.com/title"),
        app("com.amazon.amazonvideo.livingroom", "Prime Video", 0xFF00A8E1, "https://app.primevideo.com"),
        app("com.disney.disneyplus", "Disney+", 0xFF113CCF, "https://www.disneyplus.com"),
        app("com.wbd.stream", "Max", 0xFF002BE7),
        app("com.apple.atve.androidtv.appletv", "Apple TV", 0xFF555555),
        app("org.jellyfin.androidtv", "Jellyfin", 0xFFAA5CC3),
        app("org.moonfin.androidtv", "Moonfin", 0xFF6B4EFF),
        app("com.plexapp.android", "Plex", 0xFFE5A00D),
        app("org.xbmc.kodi", "Kodi", 0xFF17B2E7),
        app("com.stremio.one", "Stremio", 0xFF7B5BF5),
        app("tv.twitch.android.app", "Twitch", 0xFF9146FF),
        app("com.spotify.tv.android", "Spotify", 0xFF1DB954),
        app("il.co.stingtv.atv", "Sting+", 0xFFF5B700),
        app("com.phlox.tvwebbrowser", "TV Bro", 0xFF1565C0),
        app("com.phlox.tvwebbrowser.gecko", "TV Bro", 0xFF1565C0),
        app("com.android.tv.settings", "Settings", 0xFF607D8B),
        app("com.google.android.tvlauncher", "Home", 0xFF4285F4),
        app("com.google.android.apps.tv.launcherx", "Home", 0xFF4285F4),
    ).associateBy { it.packageName }

    /** Shown as suggestions in the launcher editor even before they are seen on the TV. */
    val suggestions: List<TvApp> = listOf(
        "com.google.android.youtube.tv", "com.netflix.ninja", "com.amazon.amazonvideo.livingroom",
        "com.disney.disneyplus", "org.jellyfin.androidtv", "com.plexapp.android", "org.xbmc.kodi",
        "com.spotify.tv.android",
    ).mapNotNull { known[it] }

    private val launchers = setOf("com.google.android.tvlauncher", "com.google.android.apps.tv.launcherx")

    fun isHomeScreen(pkg: String) = pkg in launchers

    /** Packages that are not useful as launcher favourites. */
    fun isSystem(pkg: String) = pkg in launchers || pkg == "com.android.tv.settings" ||
        pkg.startsWith("com.google.android.katniss") || pkg.startsWith("com.android.systemui")

    fun resolve(pkg: String): TvApp = known[pkg] ?: TvApp(
        packageName = pkg,
        label = prettify(pkg),
        color = colorFor(pkg),
        link = marketLaunch(pkg),
    )

    /** "org.moonfin.androidtv" -> "Moonfin", "com.example.coolplayer.tv" -> "Coolplayer". */
    fun prettify(pkg: String): String {
        val noise = setOf(
            "com", "org", "net", "io", "app", "apps", "android", "tv", "androidtv", "atv", "google",
            "mobile", "client", "leanback", "fdroid", "free", "pro", "release",
        )
        val part = pkg.split('.').lastOrNull { it.lowercase() !in noise && it.length > 1 } ?: pkg
        return part.replaceFirstChar { it.uppercase() }
    }

    private fun colorFor(pkg: String): Long {
        val palette = listOf(0xFF5C6BC0, 0xFF26A69A, 0xFFEF5350, 0xFFAB47BC, 0xFF42A5F5, 0xFFFFA726, 0xFF66BB6A)
        return palette[(pkg.hashCode() and 0x7fffffff) % palette.size]
    }
}

/**
 * Per-TV app lists, kept in SharedPreferences:
 * - seen: every package the TV reported in the foreground (newest first), so the launcher
 *   learns what is installed without any extra permissions on the TV;
 * - favourites: the user's own launcher list (null until they edit it).
 */
class TvAppsStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("tv_apps", Context.MODE_PRIVATE)

    fun seen(host: String): List<String> = readList("seen_$host") ?: emptyList()

    fun recordSeen(host: String, pkg: String) {
        if (pkg.isBlank() || TvAppCatalog.isSystem(pkg)) return
        val list = seen(host).toMutableList()
        if (list.firstOrNull() == pkg) return
        list.remove(pkg)
        list.add(0, pkg)
        writeList("seen_$host", list.take(MAX_SEEN))
    }

    fun favourites(host: String): List<TvApp>? = prefs.getString("fav_$host", null)?.let { json ->
        val arr = JSONArray(json)
        (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            val base = TvAppCatalog.resolve(o.getString("pkg"))
            base.copy(
                label = o.optString("label", base.label),
                link = o.optString("link", base.link),
            )
        }
    }

    fun setFavourites(host: String, apps: List<TvApp>) {
        val arr = JSONArray()
        apps.forEach {
            arr.put(JSONObject().put("pkg", it.packageName).put("label", it.label).put("link", it.link))
        }
        prefs.edit().putString("fav_$host", arr.toString()).apply()
    }

    /** What the launcher row shows: the user's favourites, or the apps learned on this TV. */
    fun launcherApps(host: String): List<TvApp> =
        favourites(host) ?: seen(host).map { TvAppCatalog.resolve(it) }.take(DEFAULT_ROW_SIZE)

    private fun readList(key: String): List<String>? = prefs.getString(key, null)?.let { json ->
        val arr = JSONArray(json)
        (0 until arr.length()).map { arr.getString(it) }
    }

    private fun writeList(key: String, list: List<String>) {
        prefs.edit().putString(key, JSONArray(list).toString()).apply()
    }

    companion object {
        private const val MAX_SEEN = 30
        private const val DEFAULT_ROW_SIZE = 10
    }
}
