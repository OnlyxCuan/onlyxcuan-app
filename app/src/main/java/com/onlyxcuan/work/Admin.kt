package com.onlyxcuan.work

import android.app.admin.DeviceAdminReceiver
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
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
