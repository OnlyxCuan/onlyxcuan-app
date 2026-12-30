package com.onlyxcuan.work
import android.app.Activity
import android.app.admin.DevicePolicyManager
import android.content.*
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.widget.*
import java.io.File
class MainActivity : Activity() {
 private val purple = Color.rgb(158,96,255)
 private lateinit var root: LinearLayout
 override fun onCreate(savedInstanceState: Bundle?) { super.onCreate(savedInstanceState); render() }
 private fun render() {
  val dpm=getSystemService(DevicePolicyManager::class.java); val admin=ComponentName(this,Admin::class.java)
  val managed=dpm.isProfileOwnerApp(packageName)
  root=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; setPadding(48,72,48,32); setBackgroundColor(Color.rgb(18,16,24)) }; setContentView(root)
  fun label(s:String, size:Float=17f) { root.addView(TextView(this).apply { text=s; textSize=size; setTextColor(Color.WHITE); setPadding(0,12,0,24) }) }
  fun button(s:String, f:()->Unit) { root.addView(Button(this).apply { text=s; setTextColor(Color.WHITE); setBackgroundTintList(android.content.res.ColorStateList.valueOf(purple)); setOnClickListener { f() } }) }
  label("ONLYXCUAN",32f); label(if(managed) "PROFIL KERJA • AKTIF" else "Ruang aplikasi terpisah tanpa Play Store",16f)
  if(!managed) button("Buat profil kerja") { try { startActivity(Intent(DevicePolicyManager.ACTION_PROVISION_MANAGED_PROFILE).putExtra(DevicePolicyManager.EXTRA_PROVISIONING_DEVICE_ADMIN_COMPONENT_NAME,admin)) } catch(e:Exception) { label("Profil kerja tidak tersedia: ${e.message}") } }
  else {
   button("Instal APK") { startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).setType("application/vnd.android.package-archive").addCategory(Intent.CATEGORY_OPENABLE),1) }
   button("Izinkan instalasi APK") { startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:$packageName"))) }
   label("Aplikasi di profil kerja")
   val apps=packageManager.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER),0)
   val scroll=ScrollView(this); val list=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL }; scroll.addView(list); root.addView(scroll)
   apps.filter { it.activityInfo.packageName!=packageName }.distinctBy { it.activityInfo.packageName }.forEach { info -> list.addView(Button(this).apply { text=info.loadLabel(packageManager); setOnClickListener { packageManager.getLaunchIntentForPackage(info.activityInfo.packageName)?.let { startActivity(it) } } }) }
  }
 }
 override fun onActivityResult(requestCode:Int,resultCode:Int,data:Intent?) { super.onActivityResult(requestCode,resultCode,data); if(requestCode==1 && resultCode==RESULT_OK) data?.data?.let { install(it) } }
 private fun install(uri:Uri) {
  try { val file=File(cacheDir,"instal.apk"); contentResolver.openInputStream(uri)!!.use { input -> file.outputStream().use { input.copyTo(it) } }
   val share=androidxUri(file)
   startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(share,"application/vnd.android.package-archive").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
  } catch(e:Exception) { Toast.makeText(this,e.message,Toast.LENGTH_LONG).show() }
 }
 private fun androidxUri(file:File):Uri = Uri.parse("content://$packageName.apk/instal.apk")
}
