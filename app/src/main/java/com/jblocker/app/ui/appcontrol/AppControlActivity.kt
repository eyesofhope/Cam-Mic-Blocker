package com.jblocker.app.ui.appcontrol

import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.edit
import androidx.recyclerview.widget.LinearLayoutManager
import com.jblocker.app.databinding.ActivityAppControlBinding

class AppControlActivity : AppCompatActivity() {

    private lateinit var binding: ActivityAppControlBinding
    private lateinit var adapter: AppListAdapter
    private var allApps: List<ApplicationInfo> = emptyList()

    companion object {
        private const val PREFS_CAMERA_WHITELIST = "jblocker_camera_whitelist"
        private const val PREFS_MIC_WHITELIST = "jblocker_mic_whitelist"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityAppControlBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setupToolbar()
        setupRecyclerView()
        setupSearch()
        loadApps()
    }

    private fun setupToolbar() {
        binding.btnBack.setOnClickListener { finish() }
    }

    private fun setupRecyclerView() {
        adapter = AppListAdapter(
            onCameraToggle = { appInfo, isWhitelisted ->
                toggleWhitelist(PREFS_CAMERA_WHITELIST, appInfo.packageName, isWhitelisted)
            },
            onMicToggle = { appInfo, isWhitelisted ->
                toggleWhitelist(PREFS_MIC_WHITELIST, appInfo.packageName, isWhitelisted)
            },
            isCameraWhitelisted = { packageName ->
                isWhitelisted(PREFS_CAMERA_WHITELIST, packageName)
            },
            isMicWhitelisted = { packageName ->
                isWhitelisted(PREFS_MIC_WHITELIST, packageName)
            }
        )
        binding.rvApps.layoutManager = LinearLayoutManager(this)
        binding.rvApps.adapter = adapter
    }

    private fun setupSearch() {
        binding.etSearch.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) {
                filterApps(s.toString())
            }
        })
    }

    private fun loadApps() {
        val pm = packageManager
        allApps = pm.getInstalledApplications(PackageManager.GET_META_DATA)
            .filter { it.flags and ApplicationInfo.FLAG_SYSTEM == 0 }
            .sortedBy { pm.getApplicationLabel(it).toString().lowercase() }

        adapter.submitList(allApps)
    }

    private fun filterApps(query: String) {
        val pm = packageManager
        val filtered = if (query.isBlank()) {
            allApps
        } else {
            allApps.filter {
                pm.getApplicationLabel(it).toString().contains(query, ignoreCase = true)
            }
        }
        adapter.submitList(filtered)
    }

    private fun toggleWhitelist(prefsName: String, packageName: String, isWhitelisted: Boolean) {
        val prefs = getSharedPreferences(prefsName, MODE_PRIVATE)
        prefs.edit { putBoolean(packageName, isWhitelisted) }
    }

    private fun isWhitelisted(prefsName: String, packageName: String): Boolean {
        return getSharedPreferences(prefsName, MODE_PRIVATE)
            .getBoolean(packageName, false)
    }
}
