package com.jblocker.app.ui.main

import android.content.Intent
import android.os.Bundle
import android.util.Log
import androidx.appcompat.app.AppCompatActivity
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback
import com.jblocker.app.R
import com.jblocker.app.databinding.ActivityMainBinding
import com.jblocker.app.overlay.CameraBlockOverlayService
import com.jblocker.app.privacy.PrivacyController
import com.jblocker.app.service.CameraMonitorService
import com.jblocker.app.ui.appcontrol.AppControlActivity
import com.jblocker.app.ui.schedule.ScheduleBlockActivity
import com.jblocker.app.utils.NotificationHelper

/**
 * Main screen with camera/mic switches, block button, and navigation buttons.
 */
class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private var interstitialAd: InterstitialAd? = null
    private val adUnitId = "ca-app-pub-3940256099942544/1033173712" // Demo Ad Unit ID
    
    companion object {
        private const val TAG = "MainActivity"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setSupportActionBar(binding.toolbar)

        // Initialize AdMob
        MobileAds.initialize(this) {}
        loadInterstitialAd()
        
        // Initialize notification channel
        NotificationHelper.createNotificationChannel(this)

        setupSwitches()
        setupBlockButton()
        setupNavigationButtons()
    }

    override fun onResume() {
        super.onResume()
        updateUI()
    }

    private fun setupSwitches() {
        binding.switchCamera.setOnCheckedChangeListener { _, isChecked ->
            PrivacyController.setCameraBlocked(this, isChecked)
            updateBlockButtonAndOverlay()
        }

        binding.switchMic.setOnCheckedChangeListener { _, isChecked ->
            PrivacyController.setMicBlocked(this, isChecked)
            updateBlockButtonAndOverlay()
        }
    }

    private fun setupBlockButton() {
        binding.btnBlockContainer.setOnClickListener {
            val isCurrentlyBlocked = PrivacyController.isAnyBlocked(this)
            val newState = !isCurrentlyBlocked

            // Show interstitial ad only when blocking (newState = true)
            if (newState) {
                showInterstitialAd {
                    performBlockAction(newState)
                }
            } else {
                // Directly unblock without ad
                performBlockAction(newState)
            }
        }
    }
    
    private fun performBlockAction(newState: Boolean) {
        // Toggle both camera and mic
        PrivacyController.setBlockedStateDirectly(this, newState, newState)
        updateUI()
        updateBlockButtonAndOverlay()
    }

    private fun setupNavigationButtons() {
        binding.btnAppControl.setOnClickListener {
            startActivity(Intent(this, AppControlActivity::class.java))
        }

        binding.btnSchedule.setOnClickListener {
            startActivity(Intent(this, ScheduleBlockActivity::class.java))
        }
    }

    private fun updateUI() {
        val cameraBlocked = PrivacyController.isCameraBlocked(this)
        val micBlocked = PrivacyController.isMicBlocked(this)
        val isBlocked = cameraBlocked || micBlocked

        // Update switches without triggering listeners
        binding.switchCamera.setOnCheckedChangeListener(null)
        binding.switchMic.setOnCheckedChangeListener(null)
        binding.switchCamera.isChecked = cameraBlocked
        binding.switchMic.isChecked = micBlocked
        setupSwitches()

        // Update block button appearance
        if (isBlocked) {
            binding.btnBlockBackground.setBackgroundResource(R.drawable.bg_block_button_blocked)
            binding.ivLock.setImageResource(R.drawable.ic_lock)
            binding.tvBlockStatus.text = getString(R.string.unblock)
        } else {
            binding.btnBlockBackground.setBackgroundResource(R.drawable.bg_block_button)
            binding.ivLock.setImageResource(R.drawable.ic_lock_open)
            binding.tvBlockStatus.text = getString(R.string.block)
        }
    }

    private fun updateBlockButtonAndOverlay() {
        updateUI()
        
        val isBlocked = PrivacyController.isAnyBlocked(this)
        if (isBlocked) {
            // Start the monitor service to detect camera/mic usage
            CameraMonitorService.start(this)
        } else {
            // Stop all services when unblocked
            CameraMonitorService.stop(this)
            CameraBlockOverlayService.stop(this)
        }
    }
    
    private fun loadInterstitialAd() {
        val adRequest = AdRequest.Builder().build()
        
        InterstitialAd.load(this, adUnitId, adRequest, object : InterstitialAdLoadCallback() {
            override fun onAdFailedToLoad(adError: LoadAdError) {
                Log.d(TAG, "Ad failed to load: ${adError.message}")
                interstitialAd = null
            }
            
            override fun onAdLoaded(ad: InterstitialAd) {
                Log.d(TAG, "Ad loaded successfully")
                interstitialAd = ad
                
                // Set up ad callbacks
                interstitialAd?.fullScreenContentCallback = object : FullScreenContentCallback() {
                    override fun onAdClicked() {
                        Log.d(TAG, "Ad was clicked")
                    }
                    
                    override fun onAdDismissedFullScreenContent() {
                        Log.d(TAG, "Ad dismissed fullscreen content")
                        interstitialAd = null
                        loadInterstitialAd() // Load next ad
                    }
                    
                    override fun onAdFailedToShowFullScreenContent(adError: AdError) {
                        Log.e(TAG, "Ad failed to show fullscreen content: ${adError.message}")
                        interstitialAd = null
                    }
                    
                    override fun onAdImpression() {
                        Log.d(TAG, "Ad recorded an impression")
                    }
                    
                    override fun onAdShowedFullScreenContent() {
                        Log.d(TAG, "Ad showed fullscreen content")
                    }
                }
            }
        })
    }
    
    private fun showInterstitialAd(onAdClosed: () -> Unit) {
        if (interstitialAd != null) {
            interstitialAd?.fullScreenContentCallback = object : FullScreenContentCallback() {
                override fun onAdClicked() {
                    Log.d(TAG, "Ad was clicked")
                }
                
                override fun onAdDismissedFullScreenContent() {
                    Log.d(TAG, "Ad dismissed fullscreen content")
                    interstitialAd = null
                    loadInterstitialAd() // Load next ad
                    onAdClosed() // Execute the block action
                }
                
                override fun onAdFailedToShowFullScreenContent(adError: AdError) {
                    Log.e(TAG, "Ad failed to show fullscreen content: ${adError.message}")
                    interstitialAd = null
                    onAdClosed() // Execute the block action even if ad fails
                }
                
                override fun onAdImpression() {
                    Log.d(TAG, "Ad recorded an impression")
                }
                
                override fun onAdShowedFullScreenContent() {
                    Log.d(TAG, "Ad showed fullscreen content")
                }
            }
            interstitialAd?.show(this)
        } else {
            Log.d(TAG, "The interstitial ad wasn't ready yet")
            onAdClosed() // Execute the block action if ad is not ready
        }
    }
}
