package com.onlyxcuan.work

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Build
import android.widget.Toast

class InstallResult : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.getIntExtra(
            PackageInstaller.EXTRA_STATUS, -999
        )) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                val confirm = if (
                    Build.VERSION.SDK_INT >= 33
                ) {
                    intent.getParcelableExtra(
                        Intent.EXTRA_INTENT, Intent::class.java
                    )
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableExtra<Intent>(
                        Intent.EXTRA_INTENT
                    )
                }
                confirm?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                confirm?.let { context.startActivity(it) }
            }
            PackageInstaller.STATUS_SUCCESS ->
                Toast.makeText(context, "Instalasi berhasil",
                    Toast.LENGTH_LONG).show()
            else -> Toast.makeText(
                context,
                intent.getStringExtra(
                    PackageInstaller.EXTRA_STATUS_MESSAGE
                ) ?: "Instalasi gagal",
                Toast.LENGTH_LONG
            ).show()
        }
    }
}
