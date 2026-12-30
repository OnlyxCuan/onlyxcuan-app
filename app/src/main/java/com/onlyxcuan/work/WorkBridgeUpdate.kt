package com.onlyxcuan.work

import android.app.admin.DevicePolicyManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager

class WorkBridgeUpdate : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_MY_PACKAGE_REPLACED) configure(context)
    }

    companion object {
        fun configure(context: Context) {
            val dpm = context.getSystemService(DevicePolicyManager::class.java)
            if (!dpm.isProfileOwnerApp(context.packageName)) return
            val admin = ComponentName(context, Admin::class.java)
            context.packageManager.setComponentEnabledSetting(
                ComponentName(context.packageName, "${context.packageName}.LauncherActivity"),
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                PackageManager.DONT_KILL_APP
            )
            context.packageManager.setComponentEnabledSetting(
                ComponentName(context.packageName, "${context.packageName}.WorkBridge"),
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                PackageManager.DONT_KILL_APP
            )
            context.packageManager.setComponentEnabledSetting(
                ComponentName(context.packageName, "${context.packageName}.WorkApkReceiver"),
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                PackageManager.DONT_KILL_APP
            )
            val apkFilter = IntentFilter("com.onlyxcuan.work.action.RECEIVE_APK").apply { addCategory(Intent.CATEGORY_DEFAULT) }
            dpm.addCrossProfileIntentFilter(admin, apkFilter, DevicePolicyManager.FLAG_MANAGED_CAN_ACCESS_PARENT)
            context.packageManager.setComponentEnabledSetting(
                ComponentName(context.packageName, "${context.packageName}.PersonalPicker"),
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                PackageManager.DONT_KILL_APP
            )
            val filter = IntentFilter("com.onlyxcuan.work.action.OPEN_WORK_APPS").apply {
                addAction("com.onlyxcuan.work.action.OPEN_WORK_PROFILE_CONTROLS")
                addAction("com.onlyxcuan.work.action.IMPORT_APP")
                addCategory(Intent.CATEGORY_DEFAULT)
            }
            dpm.addCrossProfileIntentFilter(
                admin, filter, DevicePolicyManager.FLAG_MANAGED_CAN_ACCESS_PARENT
            )
            val share = IntentFilter(Intent.ACTION_SEND).apply {
                addCategory(Intent.CATEGORY_DEFAULT)
                addDataType("*/*")
            }
            dpm.addCrossProfileIntentFilter(
                admin, share, DevicePolicyManager.FLAG_MANAGED_CAN_ACCESS_PARENT
            )
        }
    }
}
