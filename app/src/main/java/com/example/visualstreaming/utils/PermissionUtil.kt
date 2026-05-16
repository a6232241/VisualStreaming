package com.example.visualstreaming.utils

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat

/**
 * 權限工具類別
 * 負責定義所需權限清單，以及檢查權限授權狀態。
 */
object PermissionUtil {

    /**
     * 權限組合定義
     */
    val CAMERA_PERMISSIONS = arrayOf(Manifest.permission.CAMERA)

    val STORAGE_PERMISSIONS = if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.P) {
        arrayOf(Manifest.permission.WRITE_EXTERNAL_STORAGE)
    } else {
        emptyArray()
    }

    val AUDIO_PERMISSIONS = arrayOf(Manifest.permission.RECORD_AUDIO)

    /**
     * 檢查指定權限是否已全數取得
     */
    fun hasPermissions(context: Context, permissions: Array<String>): Boolean {
        if (permissions.isEmpty()) return true
        return permissions.all {
            ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
        }
    }

    /**
     * 檢查是否應顯示指定權限的教育說明
     */
    fun shouldShowRationale(activity: Activity, permissions: Array<String>): Boolean {
        if (permissions.isEmpty()) return false
        return permissions.any {
            ActivityCompat.shouldShowRequestPermissionRationale(activity, it)
        }
    }
}
