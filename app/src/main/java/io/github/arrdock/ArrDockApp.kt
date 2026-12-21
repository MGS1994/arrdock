package io.github.arrdock

import android.app.Application
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import io.github.arrdock.core.network.NetworkFactory

class ArrDockApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        registerNetworkResetCallback()
    }

    /**
     * Automatically clears cached working URLs whenever the device switches between
     * Wi-Fi, Cellular, or VPN/Tailscale so LAN <-> Remote switching stays instant.
     */
    private fun registerNetworkResetCallback() {
        runCatching {
            val cm = getSystemService(ConnectivityManager::class.java) ?: return
            val request = NetworkRequest.Builder()
                .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                .build()
            cm.registerNetworkCallback(request, object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) {
                    NetworkFactory.clearAllWorkingUrls()
                }

                override fun onLost(network: Network) {
                    NetworkFactory.clearAllWorkingUrls()
                }
            })
        }
    }
}
