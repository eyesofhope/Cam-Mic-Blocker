package com.jblocker.app.ui.appcontrol

import android.content.pm.ApplicationInfo
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.switchmaterial.SwitchMaterial
import com.jblocker.app.R

class AppListAdapter(
    private val onCameraToggle: (ApplicationInfo, Boolean) -> Unit,
    private val onMicToggle: (ApplicationInfo, Boolean) -> Unit,
    private val isCameraWhitelisted: (String) -> Boolean,
    private val isMicWhitelisted: (String) -> Boolean
) : ListAdapter<ApplicationInfo, AppListAdapter.AppViewHolder>(AppDiffCallback()) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): AppViewHolder {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.item_app, parent, false)
        return AppViewHolder(view)
    }

    override fun onBindViewHolder(holder: AppViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    inner class AppViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val ivAppIcon: ImageView = itemView.findViewById(R.id.ivAppIcon)
        private val tvAppName: TextView = itemView.findViewById(R.id.tvAppName)
        private val switchCamera: SwitchMaterial = itemView.findViewById(R.id.switchCamera)
        private val switchMic: SwitchMaterial = itemView.findViewById(R.id.switchMic)

        fun bind(appInfo: ApplicationInfo) {
            val pm = itemView.context.packageManager

            ivAppIcon.setImageDrawable(pm.getApplicationIcon(appInfo))
            tvAppName.text = pm.getApplicationLabel(appInfo)

            // Set camera switch state
            switchCamera.setOnCheckedChangeListener(null)
            switchCamera.isChecked = isCameraWhitelisted(appInfo.packageName)
            switchCamera.setOnCheckedChangeListener { _, isChecked ->
                onCameraToggle(appInfo, isChecked)
            }

            // Set mic switch state
            switchMic.setOnCheckedChangeListener(null)
            switchMic.isChecked = isMicWhitelisted(appInfo.packageName)
            switchMic.setOnCheckedChangeListener { _, isChecked ->
                onMicToggle(appInfo, isChecked)
            }
        }
    }

    class AppDiffCallback : DiffUtil.ItemCallback<ApplicationInfo>() {
        override fun areItemsTheSame(oldItem: ApplicationInfo, newItem: ApplicationInfo) =
            oldItem.packageName == newItem.packageName

        override fun areContentsTheSame(oldItem: ApplicationInfo, newItem: ApplicationInfo) =
            oldItem.packageName == newItem.packageName
    }
}
