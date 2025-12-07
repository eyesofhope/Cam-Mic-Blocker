package com.jblocker.app.ui.splash

import android.annotation.SuppressLint
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.edit
import com.jblocker.app.ui.main.MainActivity
import com.jblocker.app.ui.permission.PermissionActivity

/**
 * Splash screen that checks if permissions are granted.
 * If all required permissions are granted, goes directly to MainActivity.
 * Otherwise, shows PermissionActivity.
 */
@SuppressLint("CustomSplashScreen")
class SplashActivity : AppCompatActivity() {

    companion object {
        private const val PREFS_NAME = "jblocker_prefs"
        private const val KEY_PERMISSIONS_GRANTED = "permissions_granted"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (hasRequiredPermissions()) {
            // Go directly to main
            startActivity(Intent(this, MainActivity::class.java))
        } else {
            // Show permission screen
            startActivity(Intent(this, PermissionActivity::class.java))
        }
        finish()
    }

    private fun hasRequiredPermissions(): Boolean {
        // Check if overlay permission is granted (minimum required)
        val hasOverlay = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            Settings.canDrawOverlays(this)
        } else {
            true
        }

        // Also check if user has completed permission flow before
        val prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
        val completedBefore = prefs.getBoolean(KEY_PERMISSIONS_GRANTED, false)

        return hasOverlay && completedBefore
    }
}
