package com.example.visualstreaming

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import android.util.Log
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.example.visualstreaming.databinding.ActivityMainBinding
import android.content.Intent
import android.net.Uri
import android.provider.Settings

class MainActivity : AppCompatActivity() {

    // 開啟 View Binding 功能時，Gradle 會自動為每個 layout/.xml 生成一個 Binding 類別，
    // 例如：layout/activity_main.xml -> ActivityMainBinding
    // 這樣就可以在程式碼中直接存取 layout 中的元件，而不需要使用 findViewById
    private lateinit var binding: ActivityMainBinding

    // 註冊權限請求啟動器，處理權限請求結果
    private val requestPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val allGranted = permissions.entries.all { it.value }
        when {
            allGranted -> {
                Log.d(TAG, "Permissions granted")
            }
        
            shouldShowRationale() -> {
                showPermissionRationaleDialog()
            }

            else -> {
                showPermissionDeniedAndFinish()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // inflate() 方法會將 layout/.xml 檔案轉換成 Binding 物件
        binding = ActivityMainBinding.inflate(layoutInflater)
        // 將 Binding 物件掛載到 Activity 中
        setContentView(binding.root)

        // Example of a call to a native method
        binding.sampleText.text = stringFromJNI()

        checkCameraPermissions()
    }

    /**
     * 檢查權限流程：
     * 1. 如果已有權限 -> 執行後續邏輯
     * 2. 如果系統建議顯示說明 -> 顯示教育說明對話框
     * 3. 否則 -> 直接發起權限請求
     */
    private fun checkCameraPermissions() {
        when {
            allPermissionsGranted() -> {
                Log.d(TAG, "Permissions already granted")
            }
            shouldShowRationale() -> {
                showPermissionRationaleDialog()
            }
            else -> {
                requestPermissionLauncher.launch(REQUIRED_PERMISSIONS)
            }
        }
    }

    private fun allPermissionsGranted(): Boolean {
        return REQUIRED_PERMISSIONS.all {
            ContextCompat.checkSelfPermission(baseContext, it) ==
                    PackageManager.PERMISSION_GRANTED
        }
    }

    private fun shouldShowRationale(): Boolean {
        return REQUIRED_PERMISSIONS.any {
            shouldShowRequestPermissionRationale(it)
        }
    }

    private fun showPermissionRationaleDialog() {
        AlertDialog.Builder(this)
            .setTitle("需要相機權限")
            .setMessage("此應用程式的核心功能需要相機來進行畫面串流與顯示，請授予權限以繼續使用。")
            .setPositiveButton("確定") { _, _ ->
                requestPermissionLauncher.launch(REQUIRED_PERMISSIONS)
            }
            .setNegativeButton("取消") { _, _ ->
                showPermissionDeniedAndFinish()
            }
            .setCancelable(false)
            .show()
    }

    private fun showPermissionDeniedAndFinish() {
        Toast.makeText(this, "未取得相機權限，即將關閉本應用程式，請至設定中手動開啟相機權限", Toast.LENGTH_LONG).show()
        navigateToAppSettings()
        finish()
    }

    private fun navigateToAppSettings() {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            val uri = Uri.fromParts("package", "com.example.visualstreaming", null)
            data = uri

            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        startActivity(intent)
    }

    /**
     * A native method that is implemented by the 'visualstreaming' native library, which is
     * packaged with this application.
     */
    external fun stringFromJNI(): String

    companion object {
        // 用來定位錯誤來源
        private const val TAG = "VisualStreaming"
        // 定義需要的權限列表，目前僅有相機權限
        private val REQUIRED_PERMISSIONS = arrayOf(Manifest.permission.CAMERA)

        // Used to load the 'visualstreaming' library on application startup.
        init {
            System.loadLibrary("visualstreaming")
        }
    }
}
