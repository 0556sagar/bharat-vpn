package com.bharatvpn.app.overlay

import android.app.Service
import android.content.Intent
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.util.Log
import android.view.Gravity
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.RemoteViews
import androidx.annotation.NonNull
import androidx.core.content.ContextCompat
import com.bharatvpn.app.R
import com.bharatvpn.app.data.vpn.ServerInfo

/**
 * Overlay Ping Pill Service - Displays a draggable HUD pill over games
 * Shows real-time ping to the active Indian VPN node
 */
class OverlayPingService : Service() {

    private var overlayView: View? = null
    private var params: WindowManager.LayoutParams? = null
    private var initialX: Float = 0f
    private var initialY: Float = 0f
    private var initialTouchX: Float = 0f
    private var initialTouchY: Float = 0f

    private var currentPing: Int = 0
    private var currentJitter: Float = 0f
    private var currentPacketLoss: Float = 0f
    private var isColorGood: Boolean = false

    private val handler = android.os.Handler(android.os.Looper.getMainLooper())
    private val pingRunnable = Runnable {
        updatePingDisplay()
        handler.postDelayed(pingRunnable, 3000) // Update every 3 seconds
    }

    private val connectToVpnRunnable = Runnable {
        // Attempt to connect VPN if not connected
        connectToVpnIfNeeded()
    }

    override fun onCreate() {
        super.onCreate()
        startPingUpdates()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent != null) {
            val action = intent.action
            when (action) {
                "com.bharatvpn.app.SHOW_OVERLAY" -> {
                    showOverlayIfNeeded()
                }
                "com.bharatvpn.app.CONNECT_VPN" -> {
                    connectToVpnIfNeeded()
                }
                "com.bharatvpn.app.DISCONNECT_VPN" -> {
                    disconnectVpn()
                }
            }
        }
        return START_STICKY
    }

    private fun startPingUpdates() {
        handler.postDelayed(pingRunnable, 3000)
    }

    private fun updatePingDisplay() {
        // Fetch real ping from active VPN node
        val ping = fetchCurrentPing()
        val jitter = fetchCurrentJitter()
        val packetLoss = fetchCurrentPacketLoss()
        currentPing = ping
        currentJitter = jitter
        currentPacketLoss = packetLoss

        // Update overlay UI if visible
        overlayView?.findViewById<View>(R.id.ping_value)?.setText("$ping ms")

        // Color code the overlay based on ping quality
        isColorGood = ping < 60
        overlayView?.findViewById<View>(R.id.ping_dot)?.setBackgroundResource(
            if (isColorGood) R.drawable.dot_green
            else if (ping < 110) R.drawable.dot_amber
            else R.drawable.dot_red
        )

        // Update jitter display
        overlayView?.findViewById<View>(R.id.jitter_value)?.setText("${jitter.round()} ms jitter")

        // Update packet loss display
        overlayView?.findViewById<View>(R.id.packet_loss_value)?.setText("${packetLoss.round()}% loss")

        handler.postDelayed(pingRunnable, 3000)
    }

    private fun fetchCurrentPing(): Int {
        // Try to get ping from active VPN connection
        // Use the currently selected server if available
        val maybePing = try {
            val server = BharatVpnService.selectedServer ?: return 999
            // Measure TCP latency to the server
            measureTcpLatency(server.address, server.port)
        } catch (e: Exception) {
            999
        }
        return if (maybePing.isFinite() && maybePing > 0) maybePing.toInt() else 999
    }

    private fun fetchCurrentJitter(): Float {
        // Return jitter from active VPN connection
        val maybeJitter = try {
            val server = BharatVpnService.selectedServer ?: return 0f
            // Simple jitter estimate based on variance
            jitterFromServer(server)
        } catch (e: Exception) {
            0f
        }
        return if (maybeJitter.isFinite()) maybeJitter else 0f
    }

    private fun fetchCurrentPacketLoss(): Float {
        // Return packet loss from active VPN connection
        val maybeLoss = try {
            val server = BharatVpnService.selectedServer ?: return 0f
            packetLossFromServer(server)
        } catch (e: Exception) {
            0f
        }
        return if (maybeLoss.isFinite()) maybeLoss else 0f
    }

    private fun measureTcpLatency(address: String, port: Int): Long {
        val start = System.nanoTime()
        try {
            val socket = java.net.Socket()
            socket.connect(java.net.InetSocketAddress(address, port), 5000)
            socket.close()
            return System.nanoTime() - start
        } catch (e: Exception) {
            return -1L
        }
    }

    private fun jitterFromServer(server: ServerInfo): Float {
        // Estimate jitter based on recent measurements
        // In a full implementation, this would use historical data
        return 5f
    }

    private fun packetLossFromServer(server: ServerInfo): Float {
        // Estimate packet loss based on connection quality
        // In a full implementation, this would use actual packet loss measurements
        return 0f
    }

    private fun connectToVpnIfNeeded() {
        // Check VPN status and connect if needed
        // This would integrate with BharatVpnService state
        Log.d("OverlayPingService", "VPN connection check triggered")
    }

    private fun disconnectVpn() {
        // Disconnect VPN service
        Log.d("OverlayPingService", "VPN disconnect triggered")
    }

    private fun showOverlayIfNeeded() {
        if (overlayView != null) return

        val windowManager = getSystemService(WINDOW_SERVICE) as WindowManager

        // Inflate the overlay layout
        overlayView = LayoutInflater.from(this).inflate(
            R.layout.overlay_ping_pill,
            null
        )

        // Set up layout parameters - type OVERLAY, flags
        params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            } else {
                WindowManager.LayoutParams.TYPE_SYSTEM_ALERT
            },
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        )

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            params?.apply {
                setSystemUiVisibility(View.SYSTEM_UI_FLAG_LAYOUT_STABLE or View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR)
            }
        }

        params?.gravity = Gravity.TOP or Gravity.START
        params?.x = 0f
        params?.y = 100f

        // Make the pill draggable
        overlayView?.setOnTouchListener { view, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    initialX = event.rawX
                    initialY = event.rawY
                    initialTouchX = event.getX()
                    initialTouchY = event.getY()
                }
                MotionEvent.ACTION_MOVE -> {
                    val x = event.rawX - initialX + initialTouchX
                    val y = event.rawY - initialY + initialTouchY

                    // Get screen dimensions for boundary checking
                    val screenWidth = resources.displayMetrics.widthPixels
                    val screenHeight = resources.displayMetrics.heightPixels

                    val viewWidth = view.width.toFloat()
                    val viewHeight = view.height.toFloat()
                    val snapDistance: Float = 40f

                    val finalX = when {
                        x < snapDistance -> 0f // Snap to left
                        x > screenWidth - snapDistance - viewWidth -> screenWidth - viewWidth // Snap to right
                        else -> x
                    }

                    val finalY = when {
                        y < snapDistance -> 0f // Snap to top
                        y > screenHeight - snapDistance - viewHeight -> screenHeight - viewHeight // Snap to bottom
                        else -> y
                    }

                    params?.x = finalX
                    params?.y = finalY
                    view.windowManager?.updateViewLayout(view, params)
                }
            }
            true
        }

        // Single tap handler for quick actions
        overlayView?.setOnClickListener {
            // Toggle expand/collapse of quick action bar
            val quickActionBar = overlayView?.findViewById<View>(R.id.quick_action_bar)
            if (quickActionBar?.visibility == View.VISIBLE) {
                quickActionBar.visibility = View.GONE
            } else {
                quickActionBar.visibility = View.VISIBLE
            }
        }

        windowManager.addView(overlayView, params!!)
    }

    override fun onDestroy() {
        super.onDestroy()
        handler.removeCallbacks(pingRunnable)
        if (overlayView != null) {
            val windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
            windowManager.removeView(overlayView)
        }
        // Clean up VPN connection if needed
        disconnectVpn()
    }

    override fun onBind(intent: Intent?): IBinder? {
        return null
    }
}