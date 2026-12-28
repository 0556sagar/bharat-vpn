package com.bharatvpn.app.data.remote

import android.content.Context
import com.bharatvpn.app.data.vpn.ServerInfo

/**
 * Server discovery is deliberately disabled until a trusted server directory
 * and a compatible VPN transport are configured. Public proxy lists are not
 * authenticated VPN endpoints and must not be presented as working VPN servers.
 */
class ServerFetcher private constructor() {
    companion object {
        @Volatile private var instance: ServerFetcher? = null

        fun getInstance(): ServerFetcher =
            instance ?: synchronized(this) {
                instance ?: ServerFetcher().also { instance = it }
            }
    }

    suspend fun fetchAllServers(context: Context): List<ServerInfo> = emptyList()
}
