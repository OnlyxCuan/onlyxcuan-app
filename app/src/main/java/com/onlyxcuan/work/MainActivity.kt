package com.onlyxcuan.work

import android.app.Activity
import android.app.AlertDialog
import android.app.admin.DevicePolicyManager
import android.content.pm.CrossProfileApps
import android.os.Build
import android.content.ComponentName
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.app.PendingIntent
import android.content.pm.PackageInstaller
import java.util.zip.ZipInputStream
import java.io.FileOutputStream
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.widget.*
import java.io.File

class MainActivity : Activity() {

    companion object {
        private const val ACTION_IMPORT = "com.onlyxcuan.work.action.IMPORT_APP"
        private const val ACTION_PICK_PERSONAL = "com.onlyxcuan.work.action.PICK_PERSONAL"
        private const val ACTION_RECEIVE_APK = "com.onlyxcuan.work.action.RECEIVE_APK"
        private const val ACTION_OPEN_WORK_APPS = "com.onlyxcuan.work.action.OPEN_WORK_APPS"
        private const val ACTION_OPEN_WORK_PROFILE_CONTROLS = "com.onlyxcuan.work.action.OPEN_WORK_PROFILE_CONTROLS"
    }

    private val purple = Color.rgb(174, 105, 255)
    private val background = Color.rgb(12, 10, 18)
    private val surface = Color.rgb(29, 22, 40)
    private val muted = Color.rgb(190, 174, 207)

    private var lastHomeProfileState: Boolean? = null
    private lateinit var root: LinearLayout
    private fun rootOrNull(): TextView? = if (::root.isInitialized) root.tag as? TextView else null
    private lateinit var appList: LinearLayout
    private lateinit var search: EditText

    private val dpm by lazy { getSystemService(DevicePolicyManager::class.java) }
    private val admin by lazy { ComponentName(this, Admin::class.java) }
    private val isWorkProfile by lazy { dpm.isProfileOwnerApp(packageName) }
    private val crossProfileApps by lazy { getSystemService(CrossProfileApps::class.java) }

    private fun managedProfileHandle(): android.os.UserHandle? {
        return try {
            crossProfileApps.targetUserProfiles.firstOrNull {
                crossProfileApps.isManagedProfile(it)
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun hasManagedProfile(): Boolean =
        isWorkProfile || managedProfileHandle() != null

    private fun openWorkProfileManager(destination: String = ACTION_OPEN_WORK_APPS) {
        if (managedProfileHandle() == null) {
            toast("Profil Kerja belum bisa diakses. Pastikan OXC masih terpasang di Profil Kerja.")
            return
        }
        try {
            // Route through a DPM-approved cross-profile intent filter.
            // Unlike CrossProfileApps.startMainActivity, this does not require
            // the hidden launcher alias to remain enabled in the Work Profile.
            startActivity(Intent(destination).addCategory(Intent.CATEGORY_DEFAULT))
        } catch (e: Exception) {
            toast(e.message ?: "Tidak bisa membuka OXC di Work Profile.")
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (isWorkProfile) {
            packageManager.setComponentEnabledSetting(ComponentName(packageName, "$packageName.PersonalPicker"), android.content.pm.PackageManager.COMPONENT_ENABLED_STATE_DISABLED, android.content.pm.PackageManager.DONT_KILL_APP)
            // Existing profiles also need the cross-profile route; provisioning
            // callbacks do not run again when an installed app is updated.
            configureCrossProfileSharing()
            // Hide only the launcher alias. Keep MainActivity enabled so
            // Personal OXC can open this manager screen across profiles.
            showWorkProfileLauncherEntry()
        }
        if (!isWorkProfile) {
            packageManager.setComponentEnabledSetting(ComponentName(packageName, "$packageName.WorkBridge"), android.content.pm.PackageManager.COMPONENT_ENABLED_STATE_DISABLED, android.content.pm.PackageManager.DONT_KILL_APP)
        }
        if (isWorkProfile) {
            handleWorkIntent(intent)
        } else if (intent?.action == ACTION_PICK_PERSONAL) {
            showPersonalPicker()
        } else {
            showSplash()
            Handler(Looper.getMainLooper()).postDelayed({ if (!::root.isInitialized) showHome() }, 900L)
        }
    }

    override fun onResume() {
        super.onResume()
        (rootOrNull())?.let { view ->
            val prefs = getSharedPreferences("install_status", MODE_PRIVATE)
            view.text = "Status instalasi: " + (prefs.getString("status", "Belum ada") ?: "Belum ada")
        }
        if (!isWorkProfile && lastHomeProfileState != null && lastHomeProfileState != hasManagedProfile()) {
            showHome()
        }
    }

    override fun onNewIntent(newIntent: Intent?) {
        super.onNewIntent(newIntent)
        setIntent(newIntent)
        if (isWorkProfile) handleWorkIntent(newIntent)
        else if (newIntent?.action == ACTION_PICK_PERSONAL) showPersonalPicker()
    }

    private fun handleWorkIntent(request: Intent?) {
        if (!isWorkProfile && request?.action == ACTION_PICK_PERSONAL) { showPersonalPicker(); return }
        when (request?.action) {
            ACTION_IMPORT -> importPersonalPackage(request.getStringExtra("package"))
            Intent.ACTION_SEND, ACTION_RECEIVE_APK -> {
                @Suppress("DEPRECATION")
                val sharedUri = request.getParcelableExtra<Uri>(Intent.EXTRA_STREAM)
                if (sharedUri != null) installSelectedFile(sharedUri) else showAppManager()
            }
            ACTION_OPEN_WORK_PROFILE_CONTROLS -> { showHome(); confirmDeleteWorkProfile() }
            ACTION_OPEN_WORK_APPS -> showAppManager()
            else -> showHome()
        }
    }

    private fun configureCrossProfileSharing() {
        try {
            // Enable the non-launcher bridge only inside the managed profile.
            // Personal must not resolve its own bridge before Android forwards.
            packageManager.setComponentEnabledSetting(
                ComponentName(packageName, "$packageName.WorkBridge"),
                android.content.pm.PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                android.content.pm.PackageManager.DONT_KILL_APP
            )
            packageManager.setComponentEnabledSetting(
                ComponentName(packageName, "$packageName.WorkApkReceiver"),
                android.content.pm.PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                android.content.pm.PackageManager.DONT_KILL_APP
            )
            // Replace previously registered routes after updating the app.
            dpm.clearCrossProfileIntentFilters(admin)
            val shareFilter = android.content.IntentFilter(Intent.ACTION_SEND).apply {
                addCategory(Intent.CATEGORY_DEFAULT)
                addDataType("*/*")
            }
            dpm.addCrossProfileIntentFilter(
                admin,
                shareFilter,
                DevicePolicyManager.FLAG_MANAGED_CAN_ACCESS_PARENT
            )
            val managerFilter = android.content.IntentFilter(ACTION_OPEN_WORK_APPS).apply {
                addCategory(Intent.CATEGORY_DEFAULT)
            }
            managerFilter.addAction(ACTION_OPEN_WORK_PROFILE_CONTROLS)
            val apkFilter = android.content.IntentFilter(ACTION_RECEIVE_APK).apply { addCategory(Intent.CATEGORY_DEFAULT) }
            dpm.addCrossProfileIntentFilter(admin, apkFilter, DevicePolicyManager.FLAG_MANAGED_CAN_ACCESS_PARENT)
            val pickerFilter = android.content.IntentFilter(ACTION_PICK_PERSONAL).apply { addCategory(Intent.CATEGORY_DEFAULT) }
            dpm.addCrossProfileIntentFilter(admin, pickerFilter, DevicePolicyManager.FLAG_PARENT_CAN_ACCESS_MANAGED)
            val importFilter = android.content.IntentFilter(ACTION_IMPORT).apply { addCategory(Intent.CATEGORY_DEFAULT) }
            dpm.addCrossProfileIntentFilter(admin, importFilter, DevicePolicyManager.FLAG_MANAGED_CAN_ACCESS_PARENT)
            dpm.addCrossProfileIntentFilter(
                admin,
                managerFilter,
                DevicePolicyManager.FLAG_MANAGED_CAN_ACCESS_PARENT
            )
        } catch (_: Exception) {
            // Keep the app usable if this Android build restricts custom routing.
        }
    }

    private fun showWorkProfileLauncherEntry() {
        try {
            packageManager.setComponentEnabledSetting(
                ComponentName(packageName, "$packageName.LauncherActivity"),
                android.content.pm.PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                android.content.pm.PackageManager.DONT_KILL_APP
            )
        } catch (_: Exception) {
            // Keep the Work Profile usable if the launcher setting cannot be changed.
        }
    }

    private fun showSplash() {
        val splash = FrameLayout(this).apply {
            setBackgroundColor(this@MainActivity.background)
        }
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(28, 28, 28, 28)
        }

        val wordmark = TextView(this).apply {
            text = "OXC"
            textSize = 48f
            letterSpacing = 0.16f
            typeface = Typeface.create("sans-serif-black", Typeface.BOLD)
            setTextColor(Color.rgb(205, 165, 255))
            gravity = Gravity.CENTER
            setShadowLayer(22f, 0f, 0f, purple)
        }
        content.addView(wordmark, LinearLayout.LayoutParams(-1, -2))

        val brand = TextView(this).apply {
            text = "ONLYXCUAN"
            textSize = 12f
            letterSpacing = 0.28f
            setTextColor(muted)
            gravity = Gravity.CENTER
        }
        val brandParams = LinearLayout.LayoutParams(-1, -2)
        brandParams.topMargin = 8
        content.addView(brand, brandParams)

        val progress = ProgressBar(this).apply {
            isIndeterminate = true
            indeterminateTintList = android.content.res.ColorStateList.valueOf(purple)
        }
        val progressParams = LinearLayout.LayoutParams(dp(38), dp(38))
        progressParams.gravity = Gravity.CENTER
        progressParams.topMargin = dp(30)
        content.addView(progress, progressParams)

        val loading = TextView(this).apply {
            text = "MENYIAPKAN RUANG KERJA..."
            textSize = 10f
            letterSpacing = 0.12f
            setTextColor(muted)
            gravity = Gravity.CENTER
        }
        val loadingParams = LinearLayout.LayoutParams(-1, -2)
        loadingParams.topMargin = dp(16)
        content.addView(loading, loadingParams)

        splash.addView(content, FrameLayout.LayoutParams(-1, -1))
        setContentView(splash)
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()

    private fun prepareScreen(title: String, subtitle: String) {
        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(24, 24, 24, 16)
            setBackgroundColor(this@MainActivity.background)
        }
        val scroll = ScrollView(this)
        scroll.addView(root)
        setContentView(scroll)

        label(title, 28f, Color.WHITE)
        label(subtitle, 13f, muted, false)
    }

    private fun showHome() {
        prepareScreen("", "")

        val profileDetected = hasManagedProfile()
        lastHomeProfileState = profileDetected
        val status = when {
            isWorkProfile -> "PROFIL KERJA AKTIF"
            profileDetected -> "PROFIL KERJA TERDETEKSI"
            else -> "STATUS BELUM DAPAT DIVERIFIKASI"
        }
        val statusDetail = when {
            isWorkProfile -> "OXC berjalan di dalam Work Profile."
            profileDetected -> "Work Profile ditemukan pada perangkat ini."
            else -> "Android belum memberikan informasi yang cukup untuk memastikan status profil."
        }
        val installedApps = try {
            packageManager.queryIntentActivities(
                Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0
            ).count { it.activityInfo.packageName != packageName }
        } catch (_: Exception) { 0 }

        val hero = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(22), dp(20), dp(22))
            background = roundedBackground(Color.rgb(35, 23, 52), 22, Color.rgb(100, 62, 140))
        }
        val brand = TextView(this).apply {
            text = "ONLYXCUAN  /  WORKSPACE"
            textSize = 10f
            letterSpacing = 0.18f
            setTextColor(Color.rgb(211, 178, 255))
        }
        hero.addView(brand)
        val heading = TextView(this).apply {
            text = "OXC Work"
            textSize = 30f
            typeface = Typeface.create("sans-serif-black", Typeface.BOLD)
            setTextColor(Color.WHITE)
            setPadding(0, dp(5), 0, dp(3))
        }
        hero.addView(heading)
        val tagline = TextView(this).apply {
            text = "Kelola ruang kerja digital Anda."
            textSize = 13f
            setTextColor(muted)
        }
        hero.addView(tagline)
        val statusChip = TextView(this).apply {
            text = "●  $status"
            textSize = 10f
            letterSpacing = 0.04f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.rgb(220, 197, 255))
            setPadding(dp(11), dp(9), dp(11), dp(9))
            background = roundedBackground(Color.rgb(54, 38, 72), 30)
        }
        val chipParams = LinearLayout.LayoutParams(-2, -2)
        chipParams.topMargin = dp(17)
        hero.addView(statusChip, chipParams)
        val detail = TextView(this).apply {
            text = statusDetail
            textSize = 11f
            setTextColor(muted)
            setPadding(0, dp(10), 0, 0)
        }
        hero.addView(detail)
        root.addView(hero, LinearLayout.LayoutParams(-1, -2))

        val statsTitle = TextView(this).apply {
            text = "RINGKASAN"
            textSize = 11f
            letterSpacing = 0.14f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(muted)
            setPadding(2, dp(22), 2, dp(9))
        }
        root.addView(statsTitle)

        val stats = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
        }
        stats.addView(statTile("APLIKASI", installedApps.toString(), "Terdeteksi"), LinearLayout.LayoutParams(0, dp(100), 1f).apply { marginEnd = dp(7) })
        stats.addView(statTile("WORK PROFILE", if (profileDetected || isWorkProfile) "AKTIF" else "—", if (isWorkProfile) "Sedang digunakan" else "Status perangkat"), LinearLayout.LayoutParams(0, dp(100), 1f).apply { marginStart = dp(7) })
        root.addView(stats)

        val menuTitle = TextView(this).apply {
            text = "MENU UTAMA"
            textSize = 11f
            letterSpacing = 0.14f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(muted)
            setPadding(2, dp(22), 2, dp(9))
        }
        root.addView(menuTitle)

        if (isWorkProfile) {
            actionButton("Kelola Aplikasi  ›") { showAppManager() }
            actionButton("Instal APK / XAPK  ›") { chooseApk() }
            actionButton("Impor Aplikasi Personal  ›") { try { startActivity(Intent(ACTION_PICK_PERSONAL).addCategory(Intent.CATEGORY_DEFAULT)) } catch (_: Exception) { toast("Buka OXC di profil pribadi untuk memilih aplikasi.") } }
            val statusPrefs = getSharedPreferences("install_status", MODE_PRIVATE)
            val statusView = TextView(this).apply {
                text = "Status instalasi: " + (statusPrefs.getString("status", "Belum ada") ?: "Belum ada")
                textSize = 13f
                setTextColor(muted)
                setPadding(dp(4), dp(12), dp(4), dp(8))
                setOnClickListener {
                    val prefs = getSharedPreferences("install_status", MODE_PRIVATE)
                    AlertDialog.Builder(this@MainActivity)
                        .setTitle(prefs.getString("status", "Status instalasi"))
                        .setMessage(prefs.getString("detail", "Belum ada instalasi."))
                        .setPositiveButton("Tutup", null).show()
                }
            }
            root.addView(statusView)
            root.tag = statusView
 
        } else if (profileDetected) {
            actionButton("Impor Aplikasi ke Work  ›") { showPersonalPicker() }
            actionButton("Hapus Profil Kerja  ›") { confirmDeleteWorkProfile() }
            actionButton("Pengaturan Android  ›") {
                startActivity(Intent(Settings.ACTION_SETTINGS))
            }
        } else {
            actionButton("Buat Profil Kerja  ›") { confirmCreateWorkProfile() }
            actionButton("Periksa Pengaturan Profil  ›") {
                startActivity(Intent(Settings.ACTION_SETTINGS))
            }
        }

        val footer = TextView(this).apply {
            text = "ONLYXCUAN  •  PREMIUM WORKSPACE\\n© 2026 ONLYXCUAN. All Rights Reserved.\\nDeveloped by ONLYXCUAN"
            textSize = 10f
            gravity = Gravity.CENTER
            setTextColor(muted)
            setPadding(0, dp(25), 0, dp(12))
            setLineSpacing(dp(4).toFloat(), 1f)
        }
        root.addView(footer, LinearLayout.LayoutParams(-1, -2))

        val contact = TextView(this).apply {
            text = "Bantuan Telegram: @xyzstnic99"
            textSize = 12f
            gravity = Gravity.CENTER
            setTextColor(purple)
            setPadding(4, dp(8), 4, dp(18))
            setOnClickListener {
                startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://t.me/xyzstnic99")))
            }
        }
        root.addView(contact)
    }

    private fun roundedBackground(color: Int, radiusDp: Int, strokeColor: Int? = null): android.graphics.drawable.GradientDrawable =
        android.graphics.drawable.GradientDrawable().apply {
            setColor(color)
            cornerRadius = dp(radiusDp).toFloat()
            if (strokeColor != null) setStroke(dp(1), strokeColor)
        }

    private fun statTile(title: String, value: String, detail: String): View {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(13), dp(12), dp(13), dp(12))
            background = roundedBackground(surface, 17, Color.rgb(65, 49, 82))
            addView(TextView(this@MainActivity).apply {
                text = title
                textSize = 9f
                letterSpacing = 0.08f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(muted)
            })
            addView(TextView(this@MainActivity).apply {
                text = value
                textSize = 19f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(Color.WHITE)
                setPadding(0, dp(4), 0, dp(2))
            })
            addView(TextView(this@MainActivity).apply {
                text = detail
                textSize = 9f
                setTextColor(muted)
            })
        }
    }

    private fun showProfileManager() {
        prepareScreen("Profil Kerja", "Kontrol aman untuk profil ONLYXCUAN")

        panel { box ->
            panelLabel(box, "STATUS", 12f, muted, false)
            panelLabel(box, if (isWorkProfile) "PROFIL KERJA AKTIF" else if (hasManagedProfile()) "PROFIL KERJA TERDETEKSI" else "STATUS BELUM DAPAT DIVERIFIKASI", 19f, Color.WHITE)
            panelLabel(
                box,
                if (isWorkProfile) "OXC sedang berjalan di dalam profil yang dikelola." else "OXC sedang berjalan di ruang pribadi.",
                12f, muted, false
            )
        }

        label("JEDA DAN LANJUTKAN", 16f, Color.WHITE)
        panel { box ->
            panelLabel(
                box,
                "Untuk menjaga keamanan, OXC tidak memaksa perubahan status profil. Gunakan tombol Profil Kerja di panel Pengaturan Cepat Android atau kontrol profil kerja di Pengaturan.",
                12f, muted, false
            )
        }
        actionButton("Panduan Jeda Profil") { requestProfileQuietMode(true) }
        actionButton("Panduan Lanjutkan Profil") { requestProfileQuietMode(false) }

        label("HAPUS PROFIL KERJA", 16f, Color.WHITE)
        panel { box ->
            panelLabel(
                box,
                "Penghapusan akan menghapus aplikasi, akun, dan seluruh data yang tersimpan di Profil Kerja. Data di ruang pribadi tidak ditargetkan.",
                12f, muted, false
            )
        }
        actionButton("Hapus Profil Kerja") { confirmDeleteWorkProfile() }
        actionButton("← Kembali ke Dashboard") { showHome() }
    }


    private fun requestProfileQuietMode(enableQuietMode: Boolean) {
        val title = if (enableQuietMode) "Cara Menjeda Profil Kerja" else "Cara Melanjutkan Profil Kerja"
        val steps = if (enableQuietMode) {
            "1. Tarik panel notifikasi dari bagian atas layar dua kali.\n2. Cari tombol \"Profil Kerja\" atau \"Aplikasi kerja\".\n3. Ketuk tombol tersebut sampai statusnya nonaktif.\n\nJika tombol tidak tersedia, buka Pengaturan Android lalu cari menu Profil Kerja atau Akun."
        } else {
            "1. Tarik panel notifikasi dari bagian atas layar dua kali.\n2. Cari tombol \"Profil Kerja\" atau \"Aplikasi kerja\".\n3. Ketuk tombol tersebut untuk mengaktifkan kembali aplikasi kerja.\n\nJika tombol tidak tersedia, buka Pengaturan Android lalu cari menu Profil Kerja atau Akun."
        }

        AlertDialog.Builder(this)
            .setTitle(title)
            .setMessage("$steps\n\nNama menu dapat berbeda tergantung merek dan versi Android. OXC tidak mengubah status profil secara langsung.")
            .setPositiveButton("Buka Pengaturan") { _, _ ->
                try {
                    startActivity(Intent(Settings.ACTION_SETTINGS))
                } catch (_: Exception) {
                    toast("Tidak dapat membuka Pengaturan Android.")
                }
            }
            .setNegativeButton("Tutup", null)
            .show()
    }

    private fun confirmDeleteWorkProfile() {
        if (!isWorkProfile) {
            if (!hasManagedProfile()) {
                toast("Profil Kerja tidak ditemukan.")
                return
            }
            AlertDialog.Builder(this)
                .setTitle("Hapus Profil Kerja?")
                .setMessage("Semua aplikasi, akun, dan data kerja akan dihapus permanen, termasuk WhatsApp Business. Data pribadi tidak menjadi sasaran.")
                .setNegativeButton("Batal", null)
                .setPositiveButton("Lanjutkan") { _, _ ->
                    try {
                        startActivity(Intent(ACTION_OPEN_WORK_PROFILE_CONTROLS).addCategory(Intent.CATEGORY_DEFAULT))
                    } catch (_: Exception) {
                        AlertDialog.Builder(this)
                            .setMessage("OXC tidak dapat membuka konfirmasi di Profil Kerja. Buka OXC Work secara langsung atau gunakan Pengaturan Android.")
                            .setNegativeButton("Tutup", null)
                            .setPositiveButton("Buka Pengaturan") { _, _ -> startActivity(Intent(Settings.ACTION_SETTINGS)) }
                            .show()
                    }
                }
                .show()
            return
        }

        AlertDialog.Builder(this)
            .setTitle("Hapus Profil Kerja?")
            .setMessage(
                "Tindakan ini permanen. Semua aplikasi, akun, dan data di Profil Kerja akan dihapus. Data di ruang pribadi tidak menjadi sasaran. Lanjutkan hanya jika Anda yakin."
            )
            .setNegativeButton("Batal", null)
            .setPositiveButton("Hapus Profil") { _, _ ->
                try {
                    dpm.wipeData(0, "Profil Kerja ONLYXCUAN dihapus atas permintaan pengguna")
                } catch (e: SecurityException) {
                    toast("Android menolak penghapusan. Pastikan OXC masih menjadi pemilik Profil Kerja.")
                } catch (e: Exception) {
                    toast(e.message ?: "Profil Kerja tidak dapat dihapus pada perangkat ini.")
                }
            }
            .show()
    }

    private fun confirmCreateWorkProfile() {
        AlertDialog.Builder(this)
            .setTitle("Buat Profil Kerja?")
            .setMessage("OXC belum dapat mendeteksi Profil Kerja. Jika profil sebenarnya masih ada, Android dapat menolak proses atau meminta pemeriksaan. Pastikan profil lama memang sudah dihapus sebelum melanjutkan.")
            .setNegativeButton("Batal", null)
            .setPositiveButton("Lanjutkan") { _, _ -> createWorkProfile() }
            .show()
    }

    private fun createWorkProfile() {
        try {
            startActivity(
                Intent(DevicePolicyManager.ACTION_PROVISION_MANAGED_PROFILE)
                    .putExtra(
                        DevicePolicyManager.EXTRA_PROVISIONING_DEVICE_ADMIN_COMPONENT_NAME,
                        admin
                    )
            )
        } catch (e: Exception) {
            toast(e.message ?: "Profil kerja tidak tersedia di perangkat ini")
        }
    }

    private fun chooseApk() {
        startActivityForResult(
            Intent(Intent.ACTION_OPEN_DOCUMENT)
                .setType("*/*")
                .addCategory(Intent.CATEGORY_OPENABLE),
            1
        )
    }

    private fun showAppManager() {
        prepareScreen("Kelola Aplikasi", "Aplikasi yang tersedia di Work Profile")
        if (isWorkProfile) {
            actionButton("Tutup Pengelola") { finish() }
            actionButton("Instal APK / XAPK ke Work Profile") { chooseApk() }
        } else {
            actionButton("← Kembali ke Dashboard") { showHome() }
            actionButton("Buka Pengelola Work Profile") { openWorkProfileManager() }
        }

        search = EditText(this).apply {
            hint = "Cari aplikasi..."
            setHintTextColor(muted)
            setTextColor(Color.WHITE)
            setSingleLine(true)
            setPadding(16, 12, 16, 12)
            setBackgroundColor(surface)
        }
        root.addView(search)

        appList = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        root.addView(appList)

        search.addTextChangedListener(object : android.text.TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                loadApps(s.toString())
            }
            override fun afterTextChanged(s: android.text.Editable?) {}
        })
        loadApps()
    }

    private fun showPersonalPicker() {
        if (isWorkProfile) return
        prepareScreen("Impor Aplikasi", "Pilih aplikasi dari profil pribadi untuk dipasang di profil kerja.")
        val list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        root.addView(list)
        fun render(filter: String) {
            list.removeAllViews()
            val apps = packageManager.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
                .filter { it.activityInfo.packageName != packageName }
                .distinctBy { it.activityInfo.packageName }
                .filter { it.loadLabel(packageManager).toString().contains(filter, true) }
                .sortedBy { it.loadLabel(packageManager).toString() }
            apps.forEach { info ->
                val pkg = info.activityInfo.packageName
                actionButton(info.loadLabel(packageManager).toString() + "  ›") {
                    AlertDialog.Builder(this).setTitle("Impor aplikasi?")
                        .setMessage("Aplikasi akan dipasang di profil kerja tanpa menyalin akun atau data.")
                        .setNegativeButton("Batal", null)
                        .setPositiveButton("Impor") { _, _ ->
                            try {
                                startActivity(Intent(ACTION_IMPORT).addCategory(Intent.CATEGORY_DEFAULT).putExtra("package", pkg))
                            } catch (e: Exception) { toast("Tidak bisa membuka pemasang Work: ${e.message}") }
                        }.show()
                }
                val button = root.getChildAt(root.childCount - 1)
                root.removeView(button)
                list.addView(button)
            }
        }
        val input = EditText(this).apply { hint = "Cari aplikasi"; setTextColor(Color.WHITE) }
        root.addView(input, root.indexOfChild(list))
        input.addTextChangedListener(object : android.text.TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) { render(s.toString()) }
            override fun afterTextChanged(s: android.text.Editable?) {}
        })
        render("")
        actionButton("← Kembali") { showHome() }
    }

    private fun sharePersonalApk(pkg: String) {
        try {
            val info = packageManager.getApplicationInfo(pkg, 0)
            val splits = info.splitSourceDirs ?: emptyArray()
            val file = File(cacheDir, if (splits.isEmpty()) "personal.apk" else "personal.xapk")
            if (splits.isEmpty()) File(info.sourceDir).copyTo(file, overwrite = true)
            else java.util.zip.ZipOutputStream(FileOutputStream(file)).use { zip ->
                (listOf(info.sourceDir) + splits.toList()).forEachIndexed { index, path ->
                    zip.putNextEntry(java.util.zip.ZipEntry(if (index == 0) "base.apk" else "split${index}.apk"))
                    File(path).inputStream().use { it.copyTo(zip) }
                    zip.closeEntry()
                }
            }
            sendFileToWorkProfile(Uri.parse("content://$packageName.apk/${file.name}"))
        } catch (e: Exception) {
            toast("APK tidak bisa disalin: ${e.message}")
        }
    }

    private fun importPersonalPackage(pkg: String?) {
        if (!isWorkProfile || pkg.isNullOrBlank() || pkg == packageName) return
        try {
            if (dpm.installExistingPackage(admin, pkg)) {
                toast("Aplikasi berhasil diimpor.")
                showAppManager()
                return
            }
            throw IllegalStateException("Android tidak mengizinkan pemasangan paket yang sudah ada.")
        } catch (e: Exception) {
            val detail = e.message ?: e.javaClass.simpleName
            InstallResult.save(this, "Impor gagal", detail)
            AlertDialog.Builder(this)
                .setTitle("Impor tidak didukung Android")
                .setMessage("Perangkat menolak pemasangan langsung aplikasi dari profil pribadi.\\n\\n$detail\\n\\nGunakan Instal APK / XAPK dari profil kerja jika memiliki file APK.")
                .setPositiveButton("OK", null).show()
        }
    }

    private fun loadApps(filter: String = "") {
        appList.removeAllViews()
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val apps = packageManager.queryIntentActivities(intent, 0)
            .filter { it.activityInfo.packageName != packageName }
            .distinctBy { it.activityInfo.packageName }
            .filter { it.loadLabel(packageManager).toString().contains(filter, true) }
            .sortedBy { it.loadLabel(packageManager).toString() }

        if (apps.isEmpty()) {
            appList.addView(TextView(this).apply {
                text = "Tidak ada aplikasi ditemukan"
                textSize = 13f
                setTextColor(muted)
                setPadding(2, 12, 2, 12)
            })
            return
        }

        apps.forEach { info ->
            val pkg = info.activityInfo.packageName
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(10, 10, 10, 10)
                setBackgroundColor(surface)
            }
            val icon = ImageView(this).apply { setImageDrawable(info.loadIcon(packageManager)) }
            card.addView(icon, LinearLayout.LayoutParams(48, 48))

            val name = TextView(this).apply {
                text = info.loadLabel(packageManager)
                textSize = 14f
                setTextColor(Color.WHITE)
                setPadding(12, 0, 6, 0)
            }
            card.addView(name, LinearLayout.LayoutParams(0, -2, 1f))

            val open = Button(this).apply {
                text = "Buka"
                setOnClickListener {
                    packageManager.getLaunchIntentForPackage(pkg)?.let { startActivity(it) }
                }
            }
            card.addView(open)

            val remove = Button(this).apply {
                text = "Hapus"
                setOnClickListener {
                    try {
                        startActivity(
                            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                Uri.parse("package:$pkg"))
                        )
                    } catch (_: Exception) {
                        toast("Tidak bisa membuka detail aplikasi")
                    }
                }
            }
            card.addView(remove)
            val params = LinearLayout.LayoutParams(-1, -2)
            params.setMargins(0, 6, 0, 6)
            appList.addView(card, params)
        }
    }

    private fun panel(content: (LinearLayout) -> Unit) {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(16, 14, 16, 14)
            setBackgroundColor(surface)
        }
        content(box)
        val params = LinearLayout.LayoutParams(-1, -2)
        params.setMargins(0, 10, 0, 18)
        root.addView(box, params)
    }

    private fun panelLabel(
        box: LinearLayout,
        text: String,
        size: Float,
        color: Int = Color.WHITE,
        bold: Boolean = true
    ) {
        box.addView(TextView(this).apply {
            this.text = text
            textSize = size
            setTextColor(color)
            if (bold) setTypeface(null, Typeface.BOLD)
            setPadding(2, 7, 2, 7)
        })
    }

    private fun label(
        text: String,
        size: Float,
        color: Int = Color.WHITE,
        bold: Boolean = true
    ) {
        root.addView(TextView(this).apply {
            this.text = text
            textSize = size
            setTextColor(color)
            if (bold) setTypeface(null, Typeface.BOLD)
            setPadding(2, 7, 2, 7)
        })
    }

    private fun actionButton(text: String, action: () -> Unit) {
        val button = Button(this).apply {
            this.text = text
            setTextColor(Color.WHITE)
            setBackgroundTintList(android.content.res.ColorStateList.valueOf(purple))
            setOnClickListener { action() }
        }
        val params = LinearLayout.LayoutParams(-1, -2)
        params.setMargins(0, 5, 0, 5)
        root.addView(button, params)
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == 1 && resultCode == RESULT_OK) {
            data?.data?.let { installSelectedFile(it) }
        }
    }

    private fun installSelectedFile(uri: Uri) {
        if (!isWorkProfile && managedProfileHandle() != null) {
            sendFileToWorkProfile(uri)
            return
        }
        try {
            InstallResult.save(this, "Membaca file", "Menyiapkan APK/XAPK.")
            val name = contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { if (it.moveToFirst()) it.getString(0) else null } ?: "file.apk"
            val safeName = name.substringAfterLast('/').replace(Regex("[^A-Za-z0-9._-]"), "_")
            InstallResult.save(this, "Membaca file", name)
            val temp = File(File(cacheDir, "incoming").apply { mkdirs() }, safeName)
            contentResolver.openInputStream(uri)!!.use { input ->
                FileOutputStream(temp).use { output -> input.copyTo(output) }
            }
            when {
                temp.name.endsWith(".apk", true) -> installSingleApk(temp)
                temp.name.endsWith(".xapk", true) || temp.name.endsWith(".zip", true) -> installXapk(temp)
                else -> throw IllegalArgumentException("Pilih file APK atau XAPK.")
            }
        } catch (e: Exception) {
            InstallResult.save(this, "Instalasi gagal", e.message ?: "File tidak dapat dibaca.")
            toast(e.message ?: "File tidak dapat dibaca.")
        }
    }

    private fun sendFileToWorkProfile(uri: Uri) {
        try {
            val send = Intent(ACTION_RECEIVE_APK).apply {
                addCategory(Intent.CATEGORY_DEFAULT)
                putExtra(Intent.EXTRA_STREAM, uri)
                clipData = android.content.ClipData.newUri(contentResolver, "APK atau XAPK", uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            // Do not wrap this package-scoped intent in Android's share sheet.
            // The personal bridge is disabled, so resolution must cross to Work.
            startActivity(send)
            toast("Membuka pemasang di Profil Kerja…")
        } catch (e: Exception) {
            toast(e.message ?: "File tidak bisa dikirim ke Profil Kerja.")
        }
    }

    private fun installSingleApk(file: File) {
        InstallResult.save(this, "Menunggu konfirmasi", "APK biasa dibuka melalui pemasang Android. Hasil akhir diperiksa di sana.")
        val target = File(cacheDir, "instal.apk")
        if (file.canonicalFile != target.canonicalFile) file.copyTo(target, overwrite = true)
        val apkUri = Uri.parse("content://$packageName.apk/instal.apk")
        startActivity(Intent(Intent.ACTION_VIEW)
            .setDataAndType(apkUri, "application/vnd.android.package-archive")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
    }

    private fun installXapk(file: File) {
        val extracted = File(cacheDir, "xapk_install").apply {
            deleteRecursively()
            mkdirs()
        }
        val extractedApks = mutableListOf<File>()
        try {
            InstallResult.save(this, "Memeriksa XAPK", file.name)
            // XAPK is a ZIP archive. ZipFile reads each entry independently,
            // avoiding stream-boundary issues when extracting large APK entries.
            java.util.zip.ZipFile(file).use { archive ->
                val entries = archive.entries()
                while (entries.hasMoreElements()) {
                    val entry = entries.nextElement()
                    if (entry.isDirectory || !entry.name.endsWith(".apk", true)) continue

                    val safeName = entry.name.substringAfterLast('/')
                        .replace(Regex("[^A-Za-z0-9._-]"), "_")
                    val out = File(extracted, "${extractedApks.size}_$safeName")
                    archive.getInputStream(entry).use { input ->
                        FileOutputStream(out).use { output -> input.copyTo(output) }
                    }
                    if (!out.isFile || out.length() == 0L) {
                        out.delete()
                        throw IllegalArgumentException("APK di dalam XAPK tidak memiliki data: $safeName")
                    }
                    extractedApks.add(out)
                }
            }

            if (extractedApks.isEmpty()) {
                throw IllegalArgumentException("XAPK ini tidak berisi file APK yang dapat dipasang.")
            }

            // Parse the base APK first. Some valid configuration splits (for
            // example 1_config.xhdpi.apk) are not independently parseable by
            // PackageManager, so identify those by their XAPK entry filename.
            val archiveInfos = extractedApks.map { apk ->
                apk to packageManager.getPackageArchiveInfo(apk.absolutePath, 0)
            }
            val configSplitPattern = Regex(
                """^\d+_(?:\d+_)?config\.(.+)\.apk$""",
                RegexOption.IGNORE_CASE
            )
            val baseCandidates = archiveInfos.filter { (apk, info) ->
                info != null && info.splitNames.isNullOrEmpty() &&
                    !configSplitPattern.matches(apk.name)
            }
            if (baseCandidates.size != 1) {
                throw IllegalArgumentException("XAPK harus berisi tepat satu base APK. Ditemukan: ${baseCandidates.size}.")
            }
            val basePackageName = baseCandidates.single().second!!.packageName

            val parsed = archiveInfos.map { (apk, info) ->
                val configMatch = configSplitPattern.find(apk.name)
                when {
                    configMatch != null -> Triple(apk, basePackageName, "config.${configMatch.groupValues[1].replace("-", "_")}")
                    info != null -> Triple(apk, info.packageName, info.splitNames?.firstOrNull())
                    else -> throw IllegalArgumentException("Isi XAPK bukan APK valid: ${apk.name}")
                }
            }

            val packageNames = parsed.map { it.second }.distinct()
            if (packageNames.size != 1) {
                throw IllegalArgumentException("XAPK berisi APK dari paket yang berbeda.")
            }

            val baseApks = parsed.filter { it.third.isNullOrBlank() }
            if (baseApks.size != 1) {
                throw IllegalArgumentException("XAPK harus berisi tepat satu base APK. Ditemukan: ${baseApks.size}.")
            }

            val duplicateSplits = parsed
                .filter { !it.third.isNullOrBlank() }
                .groupBy { it.third!! }
                .filterValues { it.size > 1 }
            if (duplicateSplits.isNotEmpty()) {
                val details = duplicateSplits.entries.joinToString("; ") { (name, files) ->
                    "$name (${files.joinToString { it.first.name }})"
                }
                throw IllegalArgumentException("Nama split APK bentrok: $details")
            }

            InstallResult.save(this, "Menyiapkan pemasangan", basePackageName)
            val installer = packageManager.packageInstaller
            val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL)
            val sessionId = installer.createSession(params)
            try {
                installer.openSession(sessionId).use { session ->
                    parsed.forEach { (apk, _, splitName) ->
                        val sessionName = if (splitName.isNullOrBlank()) "base.apk" else "split_${splitName}.apk"
                        session.openWrite(sessionName, 0, apk.length()).use { output ->
                            apk.inputStream().use { input -> input.copyTo(output) }
                            session.fsync(output)
                        }
                    }
                    val callback = Intent(this, InstallResult::class.java)
                    val pending = PendingIntent.getBroadcast(
                        this, sessionId, callback,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
                    )
                    InstallResult.save(this, "Dikirim ke Android", basePackageName)
                    session.commit(pending.intentSender)
                }
                toast("Permintaan pemasangan XAPK dikirim ke Android. Ikuti konfirmasi yang muncul.")
            } catch (e: Exception) {
                installer.abandonSession(sessionId)
                throw e
            }
        } catch (e: Exception) {
            InstallResult.save(this, "Instalasi gagal", e.message ?: "Gagal memproses XAPK.")
            toast(e.message ?: "Gagal memproses XAPK.")
        }
    }

    private fun toast(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show()
    }
}
