package com.monuk7735.nope.remote

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.monuk7735.nope.remote.session.TvAppCatalog
import com.monuk7735.nope.remote.session.TvAppsStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE)
class TvAppsTest {
    private lateinit var context: Context
    private val host = "192.168.1.182"

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences("tv_apps", Context.MODE_PRIVATE).edit().clear().commit()
    }

    @Test
    fun knownAppsResolveToFriendlyNamesAndLinks() {
        val yt = TvAppCatalog.resolve("com.google.android.youtube.tv")
        assertEquals("YouTube", yt.label)
        assertEquals("https://www.youtube.com", yt.link)
        assertEquals("Moonfin", TvAppCatalog.resolve("org.moonfin.androidtv").label)
        assertEquals("market://launch?id=org.moonfin.androidtv", TvAppCatalog.resolve("org.moonfin.androidtv").link)
    }

    @Test
    fun unknownPackagesArePrettified() {
        assertEquals("Coolplayer", TvAppCatalog.prettify("com.example.coolplayer.tv"))
        assertEquals("Moonfin", TvAppCatalog.prettify("org.moonfin.androidtv"))
        val app = TvAppCatalog.resolve("net.someone.streamer.atv")
        assertEquals("Streamer", app.label)
        assertEquals("S", app.monogram)
        assertEquals(TvAppCatalog.marketLaunch("net.someone.streamer.atv"), app.link)
    }

    @Test
    fun seenAppsAreNewestFirstWithoutDuplicatesOrSystemApps() {
        val store = TvAppsStore(context)
        store.recordSeen(host, "com.google.android.youtube.tv")
        store.recordSeen(host, "org.moonfin.androidtv")
        store.recordSeen(host, "com.google.android.tvlauncher") // home screen: ignored
        store.recordSeen(host, "com.android.tv.settings") // settings: ignored
        store.recordSeen(host, "com.google.android.youtube.tv")
        assertEquals(listOf("com.google.android.youtube.tv", "org.moonfin.androidtv"), store.seen(host))
        assertTrue(store.seen("other-tv").isEmpty())
    }

    @Test
    fun launcherUsesSeenAppsUntilFavouritesAreSaved() {
        val store = TvAppsStore(context)
        store.recordSeen(host, "org.moonfin.androidtv")
        assertNull(store.favourites(host))
        assertEquals(listOf("Moonfin"), store.launcherApps(host).map { it.label })

        val netflix = TvAppCatalog.resolve("com.netflix.ninja")
        val custom = TvAppCatalog.resolve("com.example.thing").copy(label = "My Thing", link = "https://example.com")
        store.setFavourites(host, listOf(netflix, custom))

        val favs = store.launcherApps(host)
        assertEquals(listOf("Netflix", "My Thing"), favs.map { it.label })
        assertEquals("https://www.netflix.com/title", favs[0].link)
        assertEquals("https://example.com", favs[1].link)
    }
}
