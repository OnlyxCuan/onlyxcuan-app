package com.onlyxcuan.work
import android.app.admin.DeviceAdminReceiver
import android.app.admin.DevicePolicyManager
import android.content.*
class Admin : DeviceAdminReceiver() {
 override fun onProfileProvisioningComplete(context: Context, intent: Intent) {
  val dpm = context.getSystemService(DevicePolicyManager::class.java)
  val admin = ComponentName(context, Admin::class.java)
  dpm.setProfileName(admin, "ONLYXCUAN")
  dpm.setProfileEnabled(admin)
  dpm.setApplicationHidden(admin, context.packageName, false)
 }
}
