package com.example.visualstreaming.utils

import android.app.Activity
import android.widget.Toast
import androidx.appcompat.app.AlertDialog

/**
 * 對話框工廠類別
 * 負責統一管理應用程式中的所有提示對話框。
 */
object DialogFactory {

    /**
     * 顯示相機教育說明對話框
     */
    fun showCameraRationaleDialog(
        activity: Activity,
        onConfirm: () -> Unit,
        onCancel: (String) -> Unit = {}
    ) {
        AlertDialog.Builder(activity)
            .setTitle("需要相機權限")
            .setMessage("此應用程式需要相機權限才能顯示預覽畫面。")
            .setPositiveButton("確定") { _, _ -> onConfirm() }
            .setNegativeButton("取消") { _, _ -> onCancel("未取得相機權限，應用程式即將關閉") }
            .setCancelable(false)
            .show()
    }

    /**
     * 顯示儲存教育說明對話框
     */
    fun showStorageRationaleDialog(
        activity: Activity,
        onConfirm: () -> Unit
    ) {
        AlertDialog.Builder(activity)
            .setTitle("需要儲存權限")
            .setMessage("需要儲存權限才能將照片儲存至您的相簿。")
            .setPositiveButton("確定") { _, _ -> onConfirm() }
            .setNegativeButton("取消") { _, _ -> /* 僅關閉提示框 */ }
            .show()
    }

    /**
     * 顯示錄影教育說明對話框 (音訊 + 儲存)
     */
    fun showVideoRationaleDialog(
        activity: Activity,
        onConfirm: () -> Unit
    ) {
        AlertDialog.Builder(activity)
            .setTitle("需要錄音與儲存權限")
            .setMessage("需要錄音與儲存權限才能進行影片錄製與存檔。")
            .setPositiveButton("確定") { _, _ -> onConfirm() }
            .setNegativeButton("取消") { _, _ -> /* 僅關閉提示框 */ }
            .show()
    }

    /**
     * 顯示永久拒絕提示對話框
     */
    fun showPermanentDenialDialog(
        activity: Activity,
        featureName: String,
        finishApp: Boolean,
        onGoToSettings: () -> Unit,
        onCancel: (String?) -> Unit = {}
    ) {
        AlertDialog.Builder(activity)
            .setTitle("${featureName}權限已被停用")
            .setMessage("您已永久拒絕${featureName}權限，請至「設定」中手動開啟。")
            .setPositiveButton("前往設定") { _, _ -> onGoToSettings() }
            .setNegativeButton("取消") { _, _ -> 
                if (finishApp) {
                    onCancel("未取得${featureName}權限，應用程式即將關閉")
                } else {
                    onCancel(null)
                }
            }
            .setCancelable(false)
            .show()
    }
}
