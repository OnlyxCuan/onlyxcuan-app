package com.onlyxcuan.work

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Build
import android.widget.Toast

class InstallResult : BroadcastReceiver() {
    companion object {
        fun save(context: Context, status: String, detail: String) {
            context.getSharedPreferences("install_status", Context.MODE_PRIVATE).edit()
                .putString("status", status).putString("detail", detail).apply()
        }
    }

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
                save(context, "Menunggu konfirmasi", "Ikuti konfirmasi pemasangan dari Android.")
                confirm?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                confirm?.let { context.startActivity(it) }
            }
            PackageInstaller.STATUS_SUCCESS -> {
                save(context, "Instalasi berhasil", intent.getStringExtra(PackageInstaller.EXTRA_PACKAGE_NAME) ?: "Aplikasi berhasil dipasang.")
                Toast.makeText(context, "Instalasi berhasil", Toast.LENGTH_LONG).show()
            }
            else -> {
                val detail = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE) ?: "Instalasi gagal"
                save(context, "Instalasi gagal", detail)
                Toast.makeText(context, detail, Toast.LENGTH_LONG).show()
            }
        }
    }
}
