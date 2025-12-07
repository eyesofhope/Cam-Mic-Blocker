package com.jblocker.app.privacy

import android.content.Context
import androidx.core.content.edit
import com.jblocker.app.utils.NotificationHelper

/**
 * PrivacyController manages camera/mic blocking state.
 * 
 * This app uses overlay-based blocking - when blocked, it shows a full-screen overlay
 * that prevents camera/mic access by covering the screen.
 * 
 * State is stored in SharedPreferences.
 */
object PrivacyController {

    private const val PREFS_NAME = "jblocker_prefs"
    private const val KEY_CAMERA_BLOCKED = "camera_blocked"
    private const val KEY_MIC_BLOCKED = "mic_blocked"

    /**
     * Check if camera is currently blocked.
     */
    fun isCameraBlocked(context: Context): Boolean {
        return getPrefs(context).getBoolean(KEY_CAMERA_BLOCKED, false)
    }

    /**
     * Set camera blocked state.
     */
    fun setCameraBlocked(context: Context, blocked: Boolean) {
        val wasBlocked = isAnyBlocked(context)
        getPrefs(context).edit { putBoolean(KEY_CAMERA_BLOCKED, blocked) }
        val isNowBlocked = isAnyBlocked(context)
        
        // Show notification if blocking state changed
        if (wasBlocked != isNowBlocked) {
            showBlockingNotification(context)
        }
    }

    /**
     * Check if microphone is currently blocked.
     */
    fun isMicBlocked(context: Context): Boolean {
        return getPrefs(context).getBoolean(KEY_MIC_BLOCKED, false)
    }

    /**
     * Set microphone blocked state.
     */
    fun setMicBlocked(context: Context, blocked: Boolean) {
        val wasBlocked = isAnyBlocked(context)
        getPrefs(context).edit { putBoolean(KEY_MIC_BLOCKED, blocked) }
        val isNowBlocked = isAnyBlocked(context)
        
        // Show notification if blocking state changed
        if (wasBlocked != isNowBlocked) {
            showBlockingNotification(context)
        }
    }

    /**
     * Check if either camera or mic is blocked.
     */
    fun isAnyBlocked(context: Context): Boolean {
        return isCameraBlocked(context) || isMicBlocked(context)
    }

    /**
     * Set both camera and mic blocked state.
     */
    fun setBlockedStateDirectly(context: Context, cameraBlocked: Boolean, micBlocked: Boolean) {
        getPrefs(context).edit {
            putBoolean(KEY_CAMERA_BLOCKED, cameraBlocked)
            putBoolean(KEY_MIC_BLOCKED, micBlocked)
        }
        
        // Show appropriate notification
        showBlockingNotification(context)
    }

    /**
     * Show notification based on current blocking state.
     */
    private fun showBlockingNotification(context: Context) {
        val cameraBlocked = isCameraBlocked(context)
        val micBlocked = isMicBlocked(context)
        
        if (cameraBlocked || micBlocked) {
            NotificationHelper.showBlockedNotification(context, cameraBlocked, micBlocked)
        } else {
            NotificationHelper.showUnblockedNotification(context)
        }
    }

    private fun getPrefs(context: Context) =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
}
