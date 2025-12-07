package com.jblocker.app.ui.permission

import android.Manifest
import android.app.AppOpsManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.jblocker.app.R
import com.jblocker.app.databinding.ActivityPermissionBinding
import com.jblocker.app.ui.main.MainActivity

/**
 * Permission Manager screen - shown on first launch to collect all required permissions.
 * Automatically detects permission states and redirects to appropriate settings.
 */
class PermissionActivity : AppCompatActivity() {

    private lateinit var binding: ActivityPermissionBinding

    // Track if we should show "go to settings" dialog
    private var cameraPermissionDeniedOnce = false
    private var micPermissionDeniedOnce = false

    private val cameraPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (!granted) {
            cameraPermissionDeniedOnce = true
        }
        updatePermissionStates()
    }

    private val micPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (!granted) {
            micPermissionDeniedOnce = true
        }
        updatePermissionStates()
    }

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { updatePermissionStates() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityPermissionBinding.inflate(layoutInflater)
        setContentView(binding.root)

        supportActionBar?.hide()

        setupClickListeners()
        updatePermissionStates()
    }

    override fun onResume() {
        super.onResume()
        updatePermissionStates()
    }

    private fun setupClickListeners() {
        // Device Usage State (Usage Stats) - Always opens settings
        binding.layoutUsageStats.setOnClickListener { handleUsageStatsClick() }
        binding.switchUsageStats.setOnClickListener { handleUsageStatsClick() }

        // Screen Overlay - Always opens settings
        binding.layoutOverlay.setOnClickListener { handleOverlayClick() }
        binding.switchOverlay.setOnClickListener { handleOverlayClick() }

        // Camera Permission
        binding.layoutCamera.setOnClickListener { handleCameraClick() }
        binding.switchCamera.setOnClickListener { handleCameraClick() }

        // Microphone Permission
        binding.layoutMic.setOnClickListener { handleMicClick() }
        binding.switchMic.setOnClickListener { handleMicClick() }

        // Notification Permission
        binding.layoutNotification.setOnClickListener { handleNotificationClick() }
        binding.switchNotification.setOnClickListener { handleNotificationClick() }

        // Accessibility Service (IMPORTANT for blocking to work)
        binding.layoutAccessibility.setOnClickListener { handleAccessibilityClick() }
        binding.switchAccessibility.setOnClickListener { handleAccessibilityClick() }

        // OK Button
        binding.btnOk.setOnClickListener {
            if (hasMinimumPermissions()) {
                goToMainActivity()
            } else {
                showMissingPermissionsDialog()
            }
        }
    }

    private fun handleUsageStatsClick() {
        if (hasUsageStatsPermission()) {
            Toast.makeText(this, "Usage access already granted", Toast.LENGTH_SHORT).show()
        } else {
            showPermissionDialog(
                "Device Usage Access",
                "This permission is needed to detect which apps are using camera/microphone. Please enable it for JBLOCKER in the next screen.",
                { openUsageAccessSettings() }
            )
        }
    }

    private fun handleOverlayClick() {
        if (hasOverlayPermission()) {
            Toast.makeText(this, "Overlay permission already granted", Toast.LENGTH_SHORT).show()
        } else {
            showPermissionDialog(
                "Screen Overlay",
                "This permission is required to show the blocking screen over other apps. Please enable it for JBLOCKER.",
                { openOverlaySettings() }
            )
        }
    }


    private fun handleCameraClick() {
        if (hasCameraPermission()) {
            Toast.makeText(this, "Camera permission already granted", Toast.LENGTH_SHORT).show()
        } else if (cameraPermissionDeniedOnce || !shouldShowRequestPermissionRationale(Manifest.permission.CAMERA)) {
            // Permission was denied, need to go to settings
            showPermissionDialog(
                "Camera Permission",
                "Camera permission was denied. Please enable it manually in app settings.",
                { openAppSettings() }
            )
        } else {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    private fun handleMicClick() {
        if (hasMicPermission()) {
            Toast.makeText(this, "Microphone permission already granted", Toast.LENGTH_SHORT).show()
        } else if (micPermissionDeniedOnce || !shouldShowRequestPermissionRationale(Manifest.permission.RECORD_AUDIO)) {
            // Permission was denied, need to go to settings
            showPermissionDialog(
                "Microphone Permission",
                "Microphone permission was denied. Please enable it manually in app settings.",
                { openAppSettings() }
            )
        } else {
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    private fun handleNotificationClick() {
        if (hasNotificationPermission()) {
            Toast.makeText(this, "Notification permission already granted", Toast.LENGTH_SHORT).show()
        } else {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                openNotificationSettings()
            }
        }
    }

    private fun handleAccessibilityClick() {
        if (isAccessibilityServiceEnabled()) {
            Toast.makeText(this, "Accessibility service already enabled", Toast.LENGTH_SHORT).show()
        } else {
            showPermissionDialog(
                "Accessibility Service",
                "This is REQUIRED for blocking to work. Please find 'JBLOCKER' in the list and enable it.",
                { openAccessibilitySettings() }
            )
        }
    }

    private fun showPermissionDialog(title: String, message: String, onPositive: () -> Unit) {
        AlertDialog.Builder(this)
            .setTitle(title)
            .setMessage(message)
            .setPositiveButton("Open Settings") { _, _ -> onPositive() }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun showMissingPermissionsDialog() {
        val missing = mutableListOf<String>()
        if (!hasOverlayPermission()) missing.add("Screen Overlay (Required)")
        if (!isAccessibilityServiceEnabled()) missing.add("Accessibility Service (Required)")
        if (!hasUsageStatsPermission()) missing.add("Device Usage Access (Recommended)")
        
        AlertDialog.Builder(this)
            .setTitle("Missing Permissions")
            .setMessage("Please grant the following permissions for blocking to work:\n\n• ${missing.joinToString("\n• ")}")
            .setPositiveButton("OK", null)
            .show()
    }

    private fun updatePermissionStates() {
        val usageGranted = hasUsageStatsPermission()
        val overlayGranted = hasOverlayPermission()
        val cameraGranted = hasCameraPermission()
        val micGranted = hasMicPermission()
        val notificationGranted = hasNotificationPermission()
        val accessibilityGranted = isAccessibilityServiceEnabled()

        // Update switches
        binding.switchUsageStats.isChecked = usageGranted
        binding.switchOverlay.isChecked = overlayGranted
        binding.switchCamera.isChecked = cameraGranted
        binding.switchMic.isChecked = micGranted
        binding.switchNotification.isChecked = notificationGranted
        binding.switchAccessibility.isChecked = accessibilityGranted

        // Update switch colors based on state
        updateSwitchAppearance(binding.switchUsageStats, usageGranted)
        updateSwitchAppearance(binding.switchOverlay, overlayGranted)
        updateSwitchAppearance(binding.switchCamera, cameraGranted)
        updateSwitchAppearance(binding.switchMic, micGranted)
        updateSwitchAppearance(binding.switchNotification, notificationGranted)
        updateSwitchAppearance(binding.switchAccessibility, accessibilityGranted)

        // Enable OK button when overlay AND accessibility are granted (required for blocking)
        val canProceed = overlayGranted && accessibilityGranted
        binding.btnOk.isEnabled = canProceed
        binding.btnOk.alpha = if (canProceed) 1.0f else 0.5f
    }

    private fun updateSwitchAppearance(switch: com.google.android.material.switchmaterial.SwitchMaterial, granted: Boolean) {
        // Switches are already styled by Material theme
        switch.isClickable = true
    }

    private fun hasMinimumPermissions(): Boolean {
        return hasOverlayPermission() && isAccessibilityServiceEnabled()
    }

    private fun isAccessibilityServiceEnabled(): Boolean {
        val serviceName = "$packageName/.service.BlockerAccessibilityService"
        val enabledServices = Settings.Secure.getString(
            contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: return false
        return enabledServices.contains(serviceName) || 
               enabledServices.contains("$packageName/com.jblocker.app.service.BlockerAccessibilityService")
    }

    private fun openAccessibilitySettings() {
        try {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        } catch (e: Exception) {
            startActivity(Intent(Settings.ACTION_SETTINGS))
        }
    }

    private fun hasUsageStatsPermission(): Boolean {
        val appOps = getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                android.os.Process.myUid(),
                packageName
            )
        } else {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                android.os.Process.myUid(),
                packageName
            )
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    private fun hasOverlayPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            Settings.canDrawOverlays(this)
        } else {
            true
        }
    }

    private fun hasCameraPermission(): Boolean {
        return ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == 
            PackageManager.PERMISSION_GRANTED
    }

    private fun hasMicPermission(): Boolean {
        return ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) == 
            PackageManager.PERMISSION_GRANTED
    }

    private fun hasNotificationPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) == 
                PackageManager.PERMISSION_GRANTED
        } else {
            NotificationManagerCompat.from(this).areNotificationsEnabled()
        }
    }

    private fun openUsageAccessSettings() {
        try {
            startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
        } catch (e: Exception) {
            startActivity(Intent(Settings.ACTION_SETTINGS))
        }
    }

    private fun openOverlaySettings() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            try {
                val intent = Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:$packageName")
                )
                startActivity(intent)
            } catch (e: Exception) {
                startActivity(Intent(Settings.ACTION_SETTINGS))
            }
        }
    }

    private fun openAppSettings() {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.parse("package:$packageName")
        }
        startActivity(intent)
    }

    private fun openNotificationSettings() {
        try {
            val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
            }
            startActivity(intent)
        } catch (e: Exception) {
            openAppSettings()
        }
    }

    private fun goToMainActivity() {
        // Save that permissions have been granted
        getSharedPreferences(PREFS_NAME, MODE_PRIVATE).edit()
            .putBoolean(KEY_PERMISSIONS_GRANTED, true)
            .apply()
        
        startActivity(Intent(this, MainActivity::class.java))
        finish()
    }

    companion object {
        private const val PREFS_NAME = "jblocker_prefs"
        private const val KEY_PERMISSIONS_GRANTED = "permissions_granted"
    }
}
