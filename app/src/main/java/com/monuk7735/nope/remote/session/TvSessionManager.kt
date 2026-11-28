package com.monuk7735.nope.remote.session

import android.content.Context
import com.monuk7735.nope.remote.androidtv.pairing.AndroidTvPairingManager
import com.monuk7735.nope.remote.androidtv.protocol.AndroidTvClient
import com.monuk7735.nope.remote.androidtv.ssl.AndroidTvSslManager

/**
 * One Android TV connection per host, shared by everything that controls that TV
 * (the remote screen, the live status-bar remote, the Quick Settings tile).
 *
 * Users of a session "hold" it; the connection is opened while at least one holder needs it
 * and closed when the last holder releases it.
 */
object TvSessionManager {
    const val HOLDER_SCREEN = "screen"
    const val HOLDER_LIVE_REMOTE = "live_remote"

    class Session(
        val host: String,
        val client: AndroidTvClient,
        val pairingManager: AndroidTvPairingManager,
    ) {
        internal val holders = mutableSetOf<String>()
    }

    private val sessions = mutableMapOf<String, Session>()

    /** May generate the client certificate on first use: call off the main thread. */
    @Synchronized
    fun get(context: Context, host: String): Session = sessions.getOrPut(host) {
        val ssl = AndroidTvSslManager.getInstance(context.applicationContext)
        Session(host, AndroidTvClient(ssl), AndroidTvPairingManager(ssl))
    }

    /** Existing session for [host], without creating one. */
    @Synchronized
    fun peek(host: String): Session? = sessions[host]

    /** Mark [holder] as needing the connection and connect if it isn't up already. */
    @Synchronized
    fun acquire(session: Session, holder: String) {
        session.holders += holder
        connectIfNeeded(session)
    }

    /** [holder] no longer needs the connection; disconnects when nobody else does. */
    @Synchronized
    fun release(session: Session, holder: String) {
        session.holders -= holder
        if (session.holders.isEmpty()) session.client.disconnect()
    }

    @Synchronized
    fun isHeldBy(session: Session, holder: String): Boolean = holder in session.holders

    fun connectIfNeeded(session: Session) {
        when (session.client.connectionState.value) {
            is AndroidTvClient.ConnectionState.Connected,
            is AndroidTvClient.ConnectionState.Connecting,
            is AndroidTvClient.ConnectionState.NeedsPairing,
            -> Unit
            else -> session.client.connect(session.host)
        }
    }
}
