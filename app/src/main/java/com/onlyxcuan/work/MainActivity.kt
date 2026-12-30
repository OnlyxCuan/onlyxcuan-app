package com.onlyxcuan.work

import android.app.Activity
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.widget.*
import java.io.File

class MainActivity : Activity() {

    private val purple = Color.rgb(158, 96, 255)
    private val bg = Color.rgb(18, 16, 24)
    private lateinit var root: LinearLayout
    private lateinit var appList: LinearLayout
    private lateinit var search: EditText

    private val dpm by lazy {
        getSystemService(DevicePolicyManager::class.java)
    }

    private val admin by lazy {
        ComponentName(this, Admin::class.java)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        render()
    }

    private fun render() {
        val managed = dpm.isProfileOwnerApp(packageName)

        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(32, 40, 32, 24)
            setBackgroundColor(bg)
        }

        setContentView(root)

        label("ONLYXCUAN", 30f)
        label(
            if (managed) "WORK PROFILE • AKTIF"
            else "Ruang aplikasi terpisah",
            14f
        )

        if (!managed) {
            button("Buat profil kerja") {
                try {
                    startActivity(
                        Intent(DevicePolicyManager.ACTION_PROVISION_MANAGED_PROFILE)
                            .putExtra(
                                DevicePolicyManager.EXTRA_PROVISIONING_DEVICE_ADMIN_COMPONENT_NAME,
                                admin
                            )
                    )
                } catch (e: Exception) {
                    toast(e.message ?: "Profil tidak tersedia")
                }
            }
            return
        }

        button("Instal APK") {
            startActivityForResult(
                Intent(Intent.ACTION_OPEN_DOCUMENT)
                    .setType("application/vnd.android.package-archive")
                    .addCategory(Intent.CATEGORY_OPENABLE),
                1
            )
        }

        button("Pengaturan aplikasi") {
            startActivity(Intent(Settings.ACTION_MANAGE_APPLICATIONS_SETTINGS))
        }

        label("APP MANAGER", 19f)

        search = EditText(this).apply {
            hint = "Cari aplikasi..."
            setHintTextColor(Color.LTGRAY)
            setTextColor(Color.WHITE)
            setSingleLine(true)
            setPadding(20, 12, 20, 12)
            setBackgroundColor(Color.rgb(43, 38, 52))
        }
        root.addView(search)

        val scroll = ScrollView(this)
        appList = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        scroll.addView(appList)

        root.addView(
            scroll,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
        )

        search.addTextChangedListener(
            object : android.text.TextWatcher {
                override fun beforeTextChanged(
                    s: CharSequence?, start: Int, count: Int, after: Int
                ) {}

                override fun onTextChanged(
                    s: CharSequence?, start: Int, before: Int, count: Int
                ) {
                    loadApps(s.toString())
                }

                override fun afterTextChanged(s: android.text.Editable?) {}
            }
        )

        loadApps()
    }

    private fun label(text: String, size: Float) {
        root.addView(TextView(this).apply {
            this.text = text
            textSize = size
            setTextColor(Color.WHITE)
            setTypeface(null, Typeface.BOLD)
            setPadding(0, 12, 0, 18)
        })
    }

    private fun button(text: String, action: () -> Unit) {
        root.addView(Button(this).apply {
            this.text = text
            setTextColor(Color.WHITE)
            setBackgroundTintList(
                android.content.res.ColorStateList.valueOf(purple)
            )
            setOnClickListener { action() }
        })
    }

    private fun loadApps(filter: String = "") {
        appList.removeAllViews()

        val intent = Intent(Intent.ACTION_MAIN)
            .addCategory(Intent.CATEGORY_LAUNCHER)

        val apps = packageManager.queryIntentActivities(intent, 0)
            .filter { it.activityInfo.packageName != packageName }
            .distinctBy { it.activityInfo.packageName }
            .filter {
                it.loadLabel(packageManager).toString()
                    .contains(filter, ignoreCase = true)
            }
            .sortedBy { it.loadLabel(packageManager).toString() }

        if (apps.isEmpty()) {
            appList.addView(TextView(this).apply {
                text = "Tidak ada aplikasi ditemukan"
                setTextColor(Color.LTGRAY)
                setPadding(12, 24, 12, 24)
            })
            return
        }

        apps.forEach { info ->
            val pkg = info.activityInfo.packageName

            val card = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(12, 12, 12, 12)
                setBackgroundColor(Color.rgb(35, 31, 43))
            }

            val icon = ImageView(this).apply {
                setImageDrawable(info.loadIcon(packageManager))
            }

            card.addView(icon, LinearLayout.LayoutParams(52, 52))

            val name = TextView(this).apply {
                text = info.loadLabel(packageManager)
                textSize = 16f
                setTextColor(Color.WHITE)
                setPadding(16, 0, 8, 0)
            }

            card.addView(
                name,
                LinearLayout.LayoutParams(0, -2, 1f)
            )

            val open = Button(this).apply {
                text = "Buka"
                setOnClickListener {
                    packageManager.getLaunchIntentForPackage(pkg)?.let {
                        startActivity(it)
                    }
                }
            }

            card.addView(open)

            val uninstall = Button(this).apply {
                text = "Hapus"
                setOnClickListener {
                    try {
                        dpm.setUninstallBlocked(admin, pkg, false)
                        startActivity(
                            Intent(
                                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                Uri.parse("package:$pkg")
                            )
                        )
                    } catch (e: Exception) {
                        toast("Tidak bisa membuka pengaturan aplikasi")
                    }
                }
            }

            card.addView(uninstall)

            val params = LinearLayout.LayoutParams(-1, -2)
            params.setMargins(0, 8, 0, 8)
            appList.addView(card, params)
        }
    }

    override fun onActivityResult(
        requestCode: Int,
        resultCode: Int,
        data: Intent?
    ) {
        super.onActivityResult(requestCode, resultCode, data)

        if (requestCode == 1 && resultCode == RESULT_OK) {
            data?.data?.let { install(it) }
        }
    }

    private fun install(uri: Uri) {
        try {
            val file = File(cacheDir, "instal.apk")

            contentResolver.openInputStream(uri)!!.use { input ->
                file.outputStream().use { output ->
                    input.copyTo(output)
                }
            }

            val apkUri = Uri.parse("content://$packageName.apk/instal.apk")

            startActivity(
                Intent(Intent.ACTION_VIEW)
                    .setDataAndType(
                        apkUri,
                        "application/vnd.android.package-archive"
                    )
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            )
        } catch (e: Exception) {
            toast(e.message ?: "Gagal membuka APK")
        }
    }

    private fun toast(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show()
    }
}
