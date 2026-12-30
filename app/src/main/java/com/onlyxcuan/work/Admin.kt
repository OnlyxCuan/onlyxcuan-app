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
    }
}
