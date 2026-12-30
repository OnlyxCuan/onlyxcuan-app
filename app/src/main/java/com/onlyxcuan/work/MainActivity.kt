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

    private val purple = Color.rgb(174, 105, 255)
    private val background = Color.rgb(12, 10, 18)
    private val surface = Color.rgb(29, 22, 40)
    private val muted = Color.rgb(190, 174, 207)

    private lateinit var root: LinearLayout
    private lateinit var appList: LinearLayout
    private lateinit var search: EditText

    private val dpm by lazy { getSystemService(DevicePolicyManager::class.java) }
    private val admin by lazy { ComponentName(this, Admin::class.java) }
    private val isWorkProfile by lazy { dpm.isProfileOwnerApp(packageName) }
    private val crossProfileApps by lazy { getSystemService(CrossProfileApps::class.java) }

    private fun managedProfileHandle(): android.os.UserHandle? {
        if (Build.VERSION.SDK_INT < 35) return null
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

    private fun openWorkProfileApp() {
        val profile = managedProfileHandle()
        if (profile == null) {
            toast("Profil kerja terdeteksi, tetapi OXC belum tersedia untuk dibuka dari sini.")
            return
        }
        try {
            crossProfileApps.startMainActivity(
                ComponentName(packageName, MainActivity::class.java.name),
                profile
            )
        } catch (e: Exception) {
            toast(e.message ?: "Tidak bisa membuka OXC di Profil Kerja")
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        showSplash()
        Handler(Looper.getMainLooper()).postDelayed({
            showHome()
        }, 1300L)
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
        prepareScreen("OXC", "ONLYXCUAN  •  WORK PROFILE MANAGER")

        val profileDetected = hasManagedProfile()
        val status = when {
            isWorkProfile -> "PROFIL KERJA AKTIF"
            profileDetected -> "PROFIL KERJA TERDETEKSI"
            else -> "STATUS PROFIL BELUM DAPAT DIVERIFIKASI"
        }
        panel { box ->
            panelLabel(box, "STATUS PERANGKAT", 12f, muted, false)
            panelLabel(box, status, 20f, Color.WHITE)
            panelLabel(
                box,
                if (isWorkProfile) "OXC sedang berjalan di dalam Work Profile."
                else if (profileDetected) "Work Profile terdeteksi pada perangkat ini."
                else "Android belum memberikan informasi yang cukup untuk memastikan apakah Work Profile sudah dibuat. Periksa pengaturan perangkat sebelum membuat profil baru.",
                12f, muted, false
            )
        }

        label("MENU UTAMA", 17f, Color.WHITE)
        if (isWorkProfile) {
            actionButton("Kelola Aplikasi") { showAppManager() }
            actionButton("Instal APK") { chooseApk() }
            actionButton("Pengaturan Android") {
                startActivity(Intent(Settings.ACTION_SETTINGS))
            }
            actionButton("Kelola Profil Kerja") { showProfileManager() }
        } else if (profileDetected) {
            actionButton("Buka OXC di Profil Kerja") { openWorkProfileApp() }
            actionButton("Pengaturan Android") { startActivity(Intent(Settings.ACTION_SETTINGS)) }
        } else {
            actionButton("Buat Profil Kerja") { confirmCreateWorkProfile() }
            actionButton("Periksa Pengaturan Profil") {
                startActivity(Intent(Settings.ACTION_SETTINGS))
            }
        }

        panel { box ->
            panelLabel(box, "TENTANG OXC", 14f, Color.WHITE)
            panelLabel(box, "ONLYXCUAN Work Profile Manager", 12f, muted, false)
            panelLabel(box, "Dikembangkan oleh ONLYXCUAN", 11f, muted, false)
        }

        val contact = TextView(this).apply {
            text = "Bantuan Telegram: @xyzstnic99"
            textSize = 12f
            setTextColor(purple)
            setPadding(4, 18, 4, 12)
            setOnClickListener {
                startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://t.me/xyzstnic99")))
            }
        }
        root.addView(contact)
    }

    private fun showProfileManager() {
        prepareScreen("Profil Kerja", "Kontrol aman untuk profil ONLYXCUAN")

        panel { box ->
            panelLabel(box, "STATUS", 12f, muted, false)
            panelLabel(box, "PROFIL KERJA AKTIF", 19f, Color.WHITE)
            panelLabel(
                box,
                "OXC sedang berjalan di dalam profil yang dikelola.",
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
        if (!dpm.isProfileOwnerApp(packageName)) {
            toast("Penghapusan hanya dapat dimulai dari OXC yang berjalan di dalam Profil Kerja.")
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
        actionButton("← Kembali ke Dashboard") { showHome() }
        actionButton("Instal APK") { chooseApk() }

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
        try {
            val name = contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { if (it.moveToFirst()) it.getString(0) else null } ?: "file.apk"
            val safeName = name.substringAfterLast('/').replace(Regex("[^A-Za-z0-9._-]"), "_")
            val temp = File(cacheDir, safeName)
            contentResolver.openInputStream(uri)!!.use { input ->
                FileOutputStream(temp).use { output -> input.copyTo(output) }
            }
            when {
                temp.name.endsWith(".apk", true) -> installSingleApk(temp)
                temp.name.endsWith(".xapk", true) || temp.name.endsWith(".zip", true) -> installXapk(temp)
                else -> toast("Pilih file APK atau XAPK.")
            }
        } catch (e: Exception) {
            toast(e.message ?: "File tidak dapat dibaca.")
        }
    }

    private fun installSingleApk(file: File) {
        file.copyTo(File(cacheDir, "instal.apk"), overwrite = true)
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
                    session.commit(pending.intentSender)
                }
                toast("Permintaan pemasangan XAPK dikirim ke Android. Ikuti konfirmasi yang muncul.")
            } catch (e: Exception) {
                installer.abandonSession(sessionId)
                throw e
            }
        } catch (e: Exception) {
            toast(e.message ?: "Gagal memproses XAPK.")
        }
    }

    private fun toast(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show()
    }
}
