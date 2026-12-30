package com.onlyxcuan.work

import android.app.admin.DeviceAdminReceiver
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.UserManager

class Admin : DeviceAdminReceiver() {
    override fun onProfileProvisioningComplete(
        context: Context, intent: Intent
    ) {
        val dpm = context.getSystemService(DevicePolicyManager::class.java)
        val admin = ComponentName(context, Admin::class.java)

        dpm.setProfileName(admin, "ONLYXCUAN")
        dpm.clearUserRestriction(
            admin,
            UserManager.DISALLOW_INSTALL_UNKNOWN_SOURCES
        )
        dpm.setProfileEnabled(admin)

        // Register the Personal-to-Work bridge for newly created profiles.
        WorkBridgeUpdate.configure(context)

        // Allow APK/XAPK sharing from Personal into this managed profile.
        try {
            val shareFilter = IntentFilter(Intent.ACTION_SEND).apply {
                addCategory(Intent.CATEGORY_DEFAULT)
                addDataType("*/*")
            }
            dpm.addCrossProfileIntentFilter(
                admin,
                shareFilter,
                DevicePolicyManager.FLAG_MANAGED_CAN_ACCESS_PARENT
            )
        } catch (_: Exception) {
            // Android may already provide the standard cross-profile share route.
        }

        // Keep OXC installed as the profile owner, but remove its launcher
        // entry from the managed profile so only user-installed apps appear.
        try {
            context.packageManager.setComponentEnabledSetting(
                ComponentName(context.packageName, "${context.packageName}.LauncherActivity"),
                android.content.pm.PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                android.content.pm.PackageManager.DONT_KILL_APP
            )
        } catch (_: Exception) {
            // MainActivity also applies this rule when opened in the work profile.
        }
    }
}
