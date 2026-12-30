package com.onlyxcuan.work
import android.content.*
import android.database.Cursor
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import java.io.File
class ApkProvider:ContentProvider(){
 override fun onCreate()=true
 override fun getType(uri:Uri)="application/vnd.android.package-archive"
 override fun openFile(uri:Uri,mode:String):ParcelFileDescriptor=ParcelFileDescriptor.open(File(context!!.cacheDir,"instal.apk"),ParcelFileDescriptor.MODE_READ_ONLY)
 override fun query(uri:Uri,projection:Array<out String>?,selection:String?,selectionArgs:Array<out String>?,sortOrder:String?):Cursor { val cols=projection?: arrayOf(OpenableColumns.DISPLAY_NAME,OpenableColumns.SIZE); val c=android.database.MatrixCursor(cols); c.addRow(cols.map { if(it==OpenableColumns.DISPLAY_NAME) "instal.apk" else if(it==OpenableColumns.SIZE) File(context!!.cacheDir,"instal.apk").length() else null }); return c }
 override fun insert(uri:Uri,values:ContentValues?) :Uri?=null
 override fun delete(uri:Uri,selection:String?,selectionArgs:Array<out String>?)=0
 override fun update(uri:Uri,values:ContentValues?,selection:String?,selectionArgs:Array<out String>?)=0
}
