package com.bharatvpn.app.overlay

import android.app.Service
import android.content.Intent
import android.graphics.PixelFormat
import android.os.IBinder
import android.view.Gravity
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import androidx.annotation.NonNull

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
    private var isColorGood: Boolean = false

    private val handler = android.os.Handler(android.os.Looper.getMainLooper())
    private val pingRunnable = Runnable {
        updatePingDisplay()
        handler.postDelayed(pingRunnable, 2000) // Update every 2 seconds
    }

    override fun onCreate() {
        super.onCreate()
        startPingUpdates()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent != null && intent.action == "com.bharatvpn.app.SHOW_OVERLAY") {
            showOverlayIfNeeded()
        }
        return START_STICKY
    }

    private fun startPingUpdates() {
        handler.postDelayed(pingRunnable, 2000)
    }

    private fun updatePingDisplay() {
        // Update ping to active Indian node
        // This would connect to the current VPN server's latency
        // For now, placeholder logic
        val ping = fetchCurrentPing()
        currentPing = ping

        // Color code the overlay
        isColorGood = ping < 60
        overlayView?.findViewById<View>(R.id.ping_dot)?.setBackgroundResource(
            if (isColorGood) R.drawable.dot_green
            else if (ping < 110) R.drawable.dot_amber
            else R.drawable.dot_red
        )

        overlayView?.findViewById<View>(R.id.ping_value)?.setText("$ping ms")
        handler.postDelayed(pingRunnable, 2000)
    }

    private fun fetchCurrentPing(): Int {
        // Fetch real ping from active VPN node
        // Placeholder - would use actual network measurement
        return 42 // Example: 42ms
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
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        )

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

                    // Edge snapping to left/right borders
                    val screenWidth = resources.displayMetrics.widthPixels
                    val snapDistance: Float = 40f

                    val finalX = when {
                        x < snapDistance -> 0f // Snap to left
                        x > screenWidth - snapDistance -> screenWidth - view.width.toFloat() // Snap to right
                        else -> x
                    }

                    val finalY = when {
                        y < snapDistance -> 0f // Snap to top
                        y > resources.displayMetrics.heightPixels - view.height.toFloat() - snapDistance ->
                            resources.displayMetrics.heightPixels - view.height.toFloat() // Snap to bottom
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
            // TODO: Show quick action bar with "Switch Node" and "Close"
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
    }

    override fun onBind(intent: Intent?): IBinder? {
        return null
    }
}