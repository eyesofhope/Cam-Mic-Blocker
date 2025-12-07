package com.jblocker.app.service

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.content.Intent
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import com.jblocker.app.overlay.CameraBlockOverlayService
import com.jblocker.app.privacy.PrivacyController

/**
 * Accessibility Service that detects when ANY app is opened.
 * Shows blocking overlay when camera/mic apps are detected.
 */
class BlockerAccessibilityService : AccessibilityService() {

    companion object {
        private const val TAG = "BlockerAccessibility"
        var isRunning = false
            private set
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        isRunning = true
        Log.d(TAG, "Accessibility Service Connected!")
        
        val info = AccessibilityServiceInfo().apply {
            eventTypes = AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED
            feedbackType = AccessibilityServiceInfo.FEEDBACK_GENERIC
            flags = AccessibilityServiceInfo.FLAG_INCLUDE_NOT_IMPORTANT_VIEWS
            notificationTimeout = 50
        }
        serviceInfo = info
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        if (event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        
        val packageName = event.packageName?.toString() ?: return
        
        // Skip our own app and system UI
        if (packageName == this.packageName) return
        if (packageName == "com.android.systemui") return
        if (packageName == "com.android.launcher3") return
        if (packageName == "com.google.android.apps.nexuslauncher") return
        
        Log.d(TAG, "Window changed: $packageName")
        
        val cameraBlocked = PrivacyController.isCameraBlocked(this)
        val micBlocked = PrivacyController.isMicBlocked(this)
        
        if (!cameraBlocked && !micBlocked) {
            Log.d(TAG, "Blocking is disabled, skipping")
            return
        }

        val shouldBlock = shouldBlockApp(packageName, cameraBlocked, micBlocked)
        Log.d(TAG, "Should block $packageName: $shouldBlock (camera=$cameraBlocked, mic=$micBlocked)")
        
        if (shouldBlock) {
            Log.d(TAG, "BLOCKING: $packageName")
            CameraBlockOverlayService.start(this)
        }
    }

    private fun shouldBlockApp(packageName: String, cameraBlocked: Boolean, micBlocked: Boolean): Boolean {
        val lowerPkg = packageName.lowercase()
        
        // Camera apps - block if camera is blocked
        if (cameraBlocked) {
            if (isCameraApp(lowerPkg)) return true
        }
        
        // Mic apps - block if mic is blocked
        if (micBlocked) {
            if (isMicApp(lowerPkg)) return true
        }
        
        // Apps that use both camera and mic
        if (cameraBlocked || micBlocked) {
            if (isVideoCallApp(lowerPkg)) return true
            if (isBrowserApp(lowerPkg)) return true
            if (isSocialMediaApp(lowerPkg)) return true
        }
        
        return false
    }

    private fun isCameraApp(pkg: String): Boolean {
        val keywords = listOf("camera", "cam", "photo", "lens", "scanner", "qr", "barcode")
        if (keywords.any { pkg.contains(it) }) return true
        
        val packages = listOf(
            "com.google.android.googlecamera",
            "com.android.camera",
            "com.android.camera2",
            "com.sec.android.app.camera",
            "com.huawei.camera",
            "com.oppo.camera",
            "com.oneplus.camera",
            "com.xiaomi.camera",
            "com.miui.camera",
            "com.google.ar.lens"
        )
        return packages.any { pkg.contains(it) }
    }

    private fun isMicApp(pkg: String): Boolean {
        val keywords = listOf("voice", "record", "audio", "recorder", "speech", "dictation", "memo")
        if (keywords.any { pkg.contains(it) }) return true
        
        val packages = listOf(
            "com.google.android.apps.recorder",
            "com.sec.android.app.voicenote",
            "com.google.android.googlequicksearchbox"
        )
        return packages.any { pkg.contains(it) }
    }

    private fun isVideoCallApp(pkg: String): Boolean {
        val packages = listOf(
            "com.whatsapp",
            "org.telegram.messenger",
            "com.facebook.orca",
            "com.facebook.katana",
            "com.google.android.apps.meetings",
            "us.zoom.videomeetings",
            "com.microsoft.teams",
            "com.skype.raider",
            "com.google.android.apps.tachyon",
            "com.viber.voip",
            "com.discord"
        )
        return packages.any { pkg.contains(it) }
    }

    private fun isBrowserApp(pkg: String): Boolean {
        val keywords = listOf("browser", "chrome", "firefox", "opera", "brave", "edge", "safari")
        if (keywords.any { pkg.contains(it) }) return true
        
        val packages = listOf(
            "com.android.chrome",
            "org.mozilla.firefox",
            "com.opera.browser",
            "com.brave.browser",
            "com.microsoft.emmx",
            "com.UCMobile.intl",
            "com.amazon.cloud9"
        )
        return packages.any { pkg.contains(it) }
    }

    private fun isSocialMediaApp(pkg: String): Boolean {
        val packages = listOf(
            "com.instagram.android",
            "com.snapchat.android",
            "com.zhiliaoapp.musically",
            "com.twitter.android",
            "com.linkedin.android"
        )
        return packages.any { pkg.contains(it) }
    }

    override fun onInterrupt() {
        Log.d(TAG, "Accessibility Service Interrupted")
        isRunning = false
    }

    override fun onDestroy() {
        super.onDestroy()
        Log.d(TAG, "Accessibility Service Destroyed")
        isRunning = false
    }
}
