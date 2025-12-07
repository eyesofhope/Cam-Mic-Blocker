package com.jblocker.app.overlay

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.PixelFormat
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.util.Log
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.ImageView
import android.widget.TextView
import androidx.core.app.NotificationCompat
import com.jblocker.app.R
import com.jblocker.app.privacy.PrivacyController
import com.jblocker.app.ui.main.MainActivity

/**
 * Foreground service that displays a full-screen overlay when camera/mic is blocked.
 */
class CameraBlockOverlayService : Service() {

    private var windowManager: WindowManager? = null
    private var overlayView: View? = null
    private var blockType: String = BLOCK_TYPE_CAMERA
    private var isOverlayShowing = false
    private val handler = Handler(Looper.getMainLooper())

    companion object {
        private const val TAG = "OverlayService"
        private const val NOTIFICATION_ID = 1001
        private const val CHANNEL_ID = "overlay_channel"
        
        const val EXTRA_BLOCK_TYPE = "block_type"
        const val BLOCK_TYPE_CAMERA = "camera"
        const val BLOCK_TYPE_MIC = "mic"
        
        // No cooldown - always show overlay when camera/mic is accessed while blocked
        
        fun start(context: Context, blockType: String = BLOCK_TYPE_CAMERA) {
            Log.d(TAG, "Starting overlay for blockType: $blockType")
            
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                if (!android.provider.Settings.canDrawOverlays(context)) {
                    Log.w(TAG, "No overlay permission")
                    return
                }
            }
            
            try {
                val intent = Intent(context, CameraBlockOverlayService::class.java).apply {
                    putExtra(EXTRA_BLOCK_TYPE, blockType)
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(intent)
                } else {
                    context.startService(intent)
                }
            } catch (e: Exception) {
                Log.e(TAG, "Failed to start overlay service", e)
            }
        }

        fun stop(context: Context) {
            try {
                context.stopService(Intent(context, CameraBlockOverlayService::class.java))
            } catch (e: Exception) {
                Log.e(TAG, "Failed to stop overlay service", e)
            }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        Log.d(TAG, "onCreate")
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        Log.d(TAG, "onStartCommand")
        blockType = intent?.getStringExtra(EXTRA_BLOCK_TYPE) ?: BLOCK_TYPE_CAMERA
        startForeground(NOTIFICATION_ID, createNotification())
        
        if (!isOverlayShowing) {
            showOverlay()
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        Log.d(TAG, "onDestroy")
        super.onDestroy()
        removeOverlay()
        handler.removeCallbacksAndMessages(null)
    }


    private fun showOverlay() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            if (!android.provider.Settings.canDrawOverlays(this)) {
                Log.w(TAG, "No overlay permission, stopping")
                stopSelf()
                return
            }
        }

        // Remove existing overlay first
        removeOverlay()

        try {
            windowManager = getSystemService(WINDOW_SERVICE) as WindowManager

            val layoutParams = WindowManager.LayoutParams().apply {
                width = WindowManager.LayoutParams.MATCH_PARENT
                height = WindowManager.LayoutParams.MATCH_PARENT
                type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                } else {
                    @Suppress("DEPRECATION")
                    WindowManager.LayoutParams.TYPE_PHONE
                }
                flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                        WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                        WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                format = PixelFormat.TRANSLUCENT
                gravity = Gravity.CENTER
            }

            overlayView = LayoutInflater.from(this).inflate(R.layout.overlay_camera_blocked, null)
            
            // Update UI based on block type
            val iconView = overlayView?.findViewById<ImageView>(R.id.ivBlockedIcon)
            val titleView = overlayView?.findViewById<TextView>(R.id.tvBlockedTitle)
            val unblockBtn = overlayView?.findViewById<Button>(R.id.btnUnblockCamera)
            
            if (blockType == BLOCK_TYPE_MIC) {
                iconView?.setImageResource(R.drawable.ic_mic_blocked)
                titleView?.text = getString(R.string.mic_blocked)
                unblockBtn?.text = getString(R.string.unblock_mic)
            } else {
                iconView?.setImageResource(R.drawable.ic_camera_blocked)
                titleView?.text = getString(R.string.camera_blocked)
                unblockBtn?.text = getString(R.string.unblock_camera)
            }
            
            // Close App button - go to home and dismiss overlay
            overlayView?.findViewById<View>(R.id.btnCloseApp)?.setOnClickListener {
                Log.d(TAG, "Close App clicked")
                dismissAndGoHome()
            }

            // Unblock button - unblock and stop everything
            overlayView?.findViewById<View>(R.id.btnUnblockCamera)?.setOnClickListener {
                Log.d(TAG, "Unblock clicked")
                unblockAndStop()
            }

            windowManager?.addView(overlayView, layoutParams)
            isOverlayShowing = true
            Log.d(TAG, "Overlay shown")
        } catch (e: Exception) {
            Log.e(TAG, "Failed to show overlay", e)
            stopSelf()
        }
    }

    private fun removeOverlay() {
        if (overlayView != null && windowManager != null) {
            try {
                windowManager?.removeView(overlayView)
                Log.d(TAG, "Overlay removed")
            } catch (e: Exception) {
                Log.e(TAG, "Error removing overlay", e)
            }
            overlayView = null
        }
        isOverlayShowing = false
    }

    private fun dismissAndGoHome() {
        // First remove the overlay
        removeOverlay()
        
        // Go to home screen
        try {
            val homeIntent = Intent(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_HOME)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            startActivity(homeIntent)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to go home", e)
        }
        
        // Stop the service after a short delay
        handler.postDelayed({
            stopSelf()
        }, 300)
    }

    private fun unblockAndStop() {
        // Unblock camera and mic
        PrivacyController.setBlockedStateDirectly(this, false, false)
        
        // Stop monitor service
        try {
            val monitorIntent = Intent(this, Class.forName("com.jblocker.app.service.CameraMonitorService"))
            stopService(monitorIntent)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to stop monitor service", e)
        }
        
        // Remove overlay and stop
        removeOverlay()
        stopSelf()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.overlay_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.overlay_channel_desc)
            }
            val notificationManager = getSystemService(NotificationManager::class.java)
            notificationManager.createNotificationChannel(channel)
        }
    }

    private fun createNotification(): Notification {
        val pendingIntent = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE
        )

        val title = if (blockType == BLOCK_TYPE_MIC) 
            getString(R.string.mic_blocked) else getString(R.string.camera_blocked)

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(title)
            .setContentText(getString(R.string.camera_mic_blocked))
            .setSmallIcon(R.drawable.ic_lock)
            .setContentIntent(pendingIntent)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }
}
