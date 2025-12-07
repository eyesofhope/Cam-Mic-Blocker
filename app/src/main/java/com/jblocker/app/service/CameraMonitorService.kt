package com.jblocker.app.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.media.AudioRecordingConfiguration
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import android.util.Log
import androidx.annotation.RequiresApi
import androidx.core.app.NotificationCompat
import com.jblocker.app.R
import com.jblocker.app.overlay.CameraBlockOverlayService
import com.jblocker.app.privacy.PrivacyController
import com.jblocker.app.ui.main.MainActivity

/**
 * Background service that monitors camera and microphone HARDWARE usage.
 * This detects when ANY app actually accesses the camera/mic hardware.
 */
class CameraMonitorService : Service() {

    private var cameraManager: CameraManager? = null
    private var audioManager: AudioManager? = null
    private val handler = Handler(Looper.getMainLooper())
    private var isMonitoring = false

    private var cameraCallback: CameraManager.AvailabilityCallback? = null
    private var audioCallback: AudioManager.AudioRecordingCallback? = null

    companion object {
        private const val TAG = "CameraMonitorService"
        private const val NOTIFICATION_ID = 2001
        private const val CHANNEL_ID = "monitor_channel"

        fun start(context: Context) {
            try {
                Log.d(TAG, "Starting CameraMonitorService")
                val intent = Intent(context, CameraMonitorService::class.java)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(intent)
                } else {
                    context.startService(intent)
                }
            } catch (e: Exception) {
                Log.e(TAG, "Failed to start service", e)
            }
        }

        fun stop(context: Context) {
            try {
                Log.d(TAG, "Stopping CameraMonitorService")
                context.stopService(Intent(context, CameraMonitorService::class.java))
            } catch (e: Exception) {
                Log.e(TAG, "Failed to stop service", e)
            }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        Log.d(TAG, "onCreate")
        createNotificationChannel()
        startForeground(NOTIFICATION_ID, createNotification())
        startMonitoring()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        Log.d(TAG, "onStartCommand")
        return START_STICKY
    }

    override fun onDestroy() {
        super.onDestroy()
        Log.d(TAG, "onDestroy")
        stopMonitoring()
    }

    private fun startMonitoring() {
        isMonitoring = true
        cameraManager = getSystemService(Context.CAMERA_SERVICE) as CameraManager
        audioManager = getSystemService(Context.AUDIO_SERVICE) as AudioManager

        setupCameraCallback()
        
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            setupAudioCallback()
        }
        
        Log.d(TAG, "Monitoring started")
    }

    private fun setupCameraCallback() {
        cameraCallback = object : CameraManager.AvailabilityCallback() {
            override fun onCameraUnavailable(cameraId: String) {
                Log.d(TAG, "Camera $cameraId is now UNAVAILABLE (being used)")
                handler.post {
                    if (PrivacyController.isCameraBlocked(this@CameraMonitorService)) {
                        Log.d(TAG, "Camera is blocked, showing overlay")
                        showBlockingOverlay(CameraBlockOverlayService.BLOCK_TYPE_CAMERA)
                    }
                }
            }

            override fun onCameraAvailable(cameraId: String) {
                Log.d(TAG, "Camera $cameraId is now AVAILABLE")
            }
        }
        cameraManager?.registerAvailabilityCallback(cameraCallback!!, handler)
        Log.d(TAG, "Camera callback registered")
    }

    @RequiresApi(Build.VERSION_CODES.N)
    private fun setupAudioCallback() {
        audioCallback = object : AudioManager.AudioRecordingCallback() {
            override fun onRecordingConfigChanged(configs: MutableList<AudioRecordingConfiguration>?) {
                Log.d(TAG, "Audio recording config changed: ${configs?.size ?: 0} active recordings")
                handler.post {
                    if (configs != null && configs.isNotEmpty()) {
                        if (PrivacyController.isMicBlocked(this@CameraMonitorService)) {
                            Log.d(TAG, "Mic is blocked and recording detected, showing overlay")
                            showBlockingOverlay(CameraBlockOverlayService.BLOCK_TYPE_MIC)
                        }
                    }
                }
            }
        }
        audioManager?.registerAudioRecordingCallback(audioCallback!!, handler)
        Log.d(TAG, "Audio callback registered")
    }

    private fun stopMonitoring() {
        isMonitoring = false
        handler.removeCallbacksAndMessages(null)

        cameraCallback?.let { 
            try { cameraManager?.unregisterAvailabilityCallback(it) } catch (e: Exception) {}
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            audioCallback?.let { 
                try { audioManager?.unregisterAudioRecordingCallback(it) } catch (e: Exception) {}
            }
        }
        Log.d(TAG, "Monitoring stopped")
    }

    private fun showBlockingOverlay(blockType: String) {
        if (canShowOverlay()) {
            CameraBlockOverlayService.start(this, blockType)
        } else {
            Log.w(TAG, "Cannot show overlay - permission not granted")
        }
    }

    private fun canShowOverlay(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            Settings.canDrawOverlays(this)
        } else {
            true
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Privacy Monitor",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Monitors camera and microphone access"
                setShowBadge(false)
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

        val blockedText = buildString {
            if (PrivacyController.isCameraBlocked(this@CameraMonitorService)) append("Camera ")
            if (PrivacyController.isMicBlocked(this@CameraMonitorService)) append("Microphone ")
            append("protection active")
        }

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("Privacy Protection Active")
            .setContentText(blockedText)
            .setSmallIcon(R.drawable.ic_lock)
            .setContentIntent(pendingIntent)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setOngoing(true)
            .build()
    }
}
