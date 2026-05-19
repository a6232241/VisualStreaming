package com.example.visualstreaming

import android.Manifest
import android.content.ContentValues
import android.content.pm.PackageManager
import android.os.Bundle
import android.util.Log
import android.widget.Toast
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import com.example.visualstreaming.utils.DialogFactory
import androidx.appcompat.app.AppCompatActivity
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.VideoCapture
import androidx.core.content.ContextCompat
import com.example.visualstreaming.databinding.ActivityMainBinding
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.provider.Settings
import androidx.camera.core.ImageCaptureException
import androidx.camera.video.FallbackStrategy
import androidx.camera.video.MediaStoreOutputOptions
import androidx.camera.video.Quality
import androidx.camera.video.QualitySelector
import androidx.camera.video.Recorder
import androidx.camera.video.Recording
import androidx.camera.video.VideoRecordEvent
import androidx.core.content.PermissionChecker
import java.text.SimpleDateFormat
import java.util.Locale
import com.example.visualstreaming.utils.PermissionUtil

class MainActivity : AppCompatActivity() {

    // 開啟 View Binding 功能時，Gradle 會自動為每個 layout/.xml 生成一個 Binding 類別，
    // 例如：layout/activity_main.xml -> ActivityMainBinding
    // 這樣就可以在程式碼中直接存取 layout 中的元件，而不需要使用 findViewById
    private lateinit var binding: ActivityMainBinding
    private lateinit var cameraExecutor: ExecutorService

    // 1. 相機權限啟動器 (onCreate 使用)
    private val cameraPermissionLauncher: ActivityResultLauncher<Array<String>> = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        if (permissions[Manifest.permission.CAMERA] == true) {
            startCamera()
        } else {
            if (!PermissionUtil.shouldShowRationale(this, PermissionUtil.CAMERA_PERMISSIONS)) {
                showCameraPermanentDenial()
            } else {
                showCameraRationale()
            }
        }
    }

    // 2. 儲存權限啟動器 (拍照使用)
    private val storagePermissionLauncher: ActivityResultLauncher<Array<String>> = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        if (permissions[Manifest.permission.WRITE_EXTERNAL_STORAGE] == true) {
            takePhoto()
        } else {
            if (!PermissionUtil.shouldShowRationale(this, PermissionUtil.STORAGE_PERMISSIONS)) {
                showStoragePermanentDenial()
            } else {
                showStorageRationale()
            }
        }
    }

    // 3. 錄影權限啟動器 (錄影使用：音訊 + 儲存)
    private val videoPermissionLauncher: ActivityResultLauncher<Array<String>> = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val audioGranted = permissions[Manifest.permission.RECORD_AUDIO] ?: false
        val storageGranted = if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.P) {
            permissions[Manifest.permission.WRITE_EXTERNAL_STORAGE] ?: false
        } else true

        if (audioGranted && storageGranted) {
            captureVideo()
        } else {
            if (!PermissionUtil.shouldShowRationale(this, PermissionUtil.AUDIO_PERMISSIONS) ||
                !PermissionUtil.shouldShowRationale(this, PermissionUtil.STORAGE_PERMISSIONS)) {
                showVideoPermanentDenial()
            } else {
                showVideoRationale()
            }
        }
    }

    private var imageCapture: ImageCapture? = null
    private var videoCapture: VideoCapture<Recorder>? = null
    private var recording: Recording? = null
    private var isReturningFromSetting = false
    private var cameraSelector = CameraSelector.DEFAULT_BACK_CAMERA

    /**
     * 相機權限流程 (onCreate)
     */
    private fun checkCameraPermissionFlow() {
        when {
            PermissionUtil.hasPermissions(this, PermissionUtil.CAMERA_PERMISSIONS) -> startCamera()
            PermissionUtil.shouldShowRationale(this, PermissionUtil.CAMERA_PERMISSIONS) -> showCameraRationale()
            else -> cameraPermissionLauncher.launch(PermissionUtil.CAMERA_PERMISSIONS)
        }
    }

    /**
     * 拍照權限流程 (點擊拍照)
     */
    private fun checkPhotoPermissionFlow() {
        val perms = PermissionUtil.STORAGE_PERMISSIONS
        when {
            PermissionUtil.hasPermissions(this, perms) -> takePhoto()
            PermissionUtil.shouldShowRationale(this, perms) -> showStorageRationale()
            else -> storagePermissionLauncher.launch(perms)
        }
    }

    /**
     * 錄影權限流程 (點擊錄影)
     */
    private fun checkVideoPermissionFlow() {
        val perms = PermissionUtil.AUDIO_PERMISSIONS + PermissionUtil.STORAGE_PERMISSIONS
        when {
            PermissionUtil.hasPermissions(this, perms) -> captureVideo()
            PermissionUtil.shouldShowRationale(this, perms) -> showVideoRationale()
            else -> videoPermissionLauncher.launch(perms)
        }
    }

    // --- 權限對話框顯示方法 ---

    private fun showCameraRationale() {
        DialogFactory.showCameraRationaleDialog(
            this,
            onConfirm = { cameraPermissionLauncher.launch(PermissionUtil.CAMERA_PERMISSIONS) },
            onCancel = { msg ->
                Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
                finishAndRemoveTask()
            }
        )
    }

    private fun showCameraPermanentDenial() {
        DialogFactory.showPermanentDenialDialog(
            this, "相機", true,
            onGoToSettings = {
                isReturningFromSetting = true
                navigateToAppSettings()
            },
            onCancel = { msg ->
                msg?.let {
                    Toast.makeText(this, it, Toast.LENGTH_SHORT).show()
                    finishAndRemoveTask()
                }
            }
        )
    }

    private fun showStorageRationale() {
        DialogFactory.showStorageRationaleDialog(
            this,
            onConfirm = { storagePermissionLauncher.launch(PermissionUtil.STORAGE_PERMISSIONS) }
        )
    }

    private fun showStoragePermanentDenial() {
        DialogFactory.showPermanentDenialDialog(
            this, "儲存", false,
            onGoToSettings = {
                isReturningFromSetting = true
                navigateToAppSettings()
            }
        )
    }

    private fun showVideoRationale() {
        DialogFactory.showVideoRationaleDialog(
            this,
            onConfirm = {
                val perms = PermissionUtil.AUDIO_PERMISSIONS + PermissionUtil.STORAGE_PERMISSIONS
                videoPermissionLauncher.launch(perms)
            }
        )
    }

    private fun showVideoPermanentDenial() {
        DialogFactory.showPermanentDenialDialog(
            this, "錄音與儲存", false,
            onGoToSettings = {
                isReturningFromSetting = true
                navigateToAppSettings()
            }
        )
    }

    // --- 輔助方法 ---

    private fun navigateToAppSettings() {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", packageName, null)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        startActivity(intent)
    }

    private fun startCamera() {
        val cameraProviderFuture = ProcessCameraProvider.getInstance(this)

        cameraProviderFuture.addListener(
            {
                // Used to bind the lifecycle of cameras to the lifecycle owner
                val cameraProvider: ProcessCameraProvider = cameraProviderFuture.get()

                // Preview
                val preview =
                    Preview.Builder().build().also {
                        it.surfaceProvider = binding.viewFinder.surfaceProvider
                    }

                imageCapture = ImageCapture.Builder().build()

                val recorder = Recorder.Builder()
                    .setQualitySelector(QualitySelector.from(Quality.HIGHEST, FallbackStrategy.higherQualityOrLowerThan(Quality.SD)))
                    .build()
                videoCapture = VideoCapture.withOutput(recorder)


                try {
                    // Unbind use cases before rebinding
                    cameraProvider.unbindAll()

                    // Bind use cases to camera
                    cameraProvider.bindToLifecycle(this, cameraSelector, preview, imageCapture, videoCapture)
                } catch (exc: Exception) {
                    Log.e(TAG, "Use case binding failed", exc)
                }
            },
            ContextCompat.getMainExecutor(this)
        )
    }

    private fun takePhoto() {
        val imageCapture = imageCapture ?: return

        val name = SimpleDateFormat(FILENAME_FORMAT, Locale.TAIWAN)
            .format(System.currentTimeMillis())
        val contentValues = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, name)
            put(MediaStore.MediaColumns.MIME_TYPE, "image/jpeg")
            if (Build.VERSION.SDK_INT > Build.VERSION_CODES.P) {
                put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/CameraX-Images")
            }
        }

        val outputOptions =
            ImageCapture.OutputFileOptions
                .Builder(contentResolver,
                        MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                        contentValues)
                .build()

        imageCapture.takePicture(
            outputOptions,
            ContextCompat.getMainExecutor(this),
            object : ImageCapture.OnImageSavedCallback {
                override fun onError(exc: ImageCaptureException) {
                    Log.e(TAG, "Photo capture failed: ${exc.message}", exc)
                }

                override fun onImageSaved(output: ImageCapture.OutputFileResults) {
                    val msg = "Photo capture succeeded: ${output.savedUri}"
                    Toast.makeText(baseContext, msg, Toast.LENGTH_SHORT).show()
                    Log.d(TAG, msg)
                }
            }
        )
    }

    private fun captureVideo() {
        val videoCapture = this.videoCapture ?: return

        binding.videoCaptureButton.isEnabled = false

        val curRecording = recording
        if (curRecording != null) {
            // Stop the current recording session.
            curRecording.stop()
            recording = null
            return
        }

        // create and start a new recording session
        val name = SimpleDateFormat(FILENAME_FORMAT, Locale.US)
                    .format(System.currentTimeMillis())
        val contentValues = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, name)
            put(MediaStore.MediaColumns.MIME_TYPE, "video/mp4")
            if (Build.VERSION.SDK_INT > Build.VERSION_CODES.P) {
                put(MediaStore.Video.Media.RELATIVE_PATH, "Movies/CameraX-Video")
            }
        }

        val mediaStoreOutputOptions = MediaStoreOutputOptions
            .Builder(contentResolver, MediaStore.Video.Media.EXTERNAL_CONTENT_URI)
            .setContentValues(contentValues)
            .build()
        recording = videoCapture.output
            .prepareRecording(this, mediaStoreOutputOptions)
            .apply {
                if (PermissionChecker.checkSelfPermission(this@MainActivity,
                        Manifest.permission.RECORD_AUDIO) ==
                    PermissionChecker.PERMISSION_GRANTED)
                {
                    withAudioEnabled()
                }
            }
            .start(ContextCompat.getMainExecutor(this)) { recordEvent ->
                when(recordEvent) {
                    is VideoRecordEvent.Start -> {
                        binding.videoCaptureButton.apply {
                            text = getString(R.string.stop_capture)
                            isEnabled = true
                        }
                    }
                    is VideoRecordEvent.Finalize -> {
                        if (!recordEvent.hasError()) {
                            val msg = "Video capture succeeded: " +
                                "${recordEvent.outputResults.outputUri}"
                            Toast.makeText(baseContext, msg, Toast.LENGTH_SHORT)
                                    .show()
                            Log.d(TAG, msg)
                        } else {
                            recording?.close()
                            recording = null
                            Log.e(TAG, "Video capture ends with error: " +
                                "${recordEvent.error}")
                        }
                        binding.videoCaptureButton.apply {
                            text = getString(R.string.start_capture)
                            isEnabled = true
                        }
                    }
                }
            }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.sampleText.text = stringFromJNI()
        
        // 點擊事件改為先檢查權限
        binding.imageCaptureButton.setOnClickListener { checkPhotoPermissionFlow() }
        binding.videoCaptureButton.setOnClickListener { checkVideoPermissionFlow() }
        binding.switchCameraButton.setOnClickListener {
            cameraSelector = if (cameraSelector == CameraSelector.DEFAULT_BACK_CAMERA) {
                CameraSelector.DEFAULT_FRONT_CAMERA
            } else {
                CameraSelector.DEFAULT_BACK_CAMERA
            }
            startCamera()
        }

        // onCreate 只檢查相機權限
        checkCameraPermissionFlow()

        cameraExecutor = Executors.newSingleThreadExecutor()
    }

    override fun onDestroy() {
        super.onDestroy()
        cameraExecutor.shutdown()
    }

    override fun onResume() {
        super.onResume()
        if (isReturningFromSetting) {
            isReturningFromSetting = false
            checkCameraPermissionFlow()
        }
    }

    /**
     * A native method that is implemented by the 'visualstreaming' native library, which is
     * packaged with this application.
     */
    external fun stringFromJNI(): String

    companion object {
        // 用來定位錯誤來源
        private const val TAG = "VisualStreaming"
        private const val FILENAME_FORMAT = "yyyy-MM-dd-HH-mm-ss-SSS"

        // Used to load the 'visualstreaming' library on application startup.
        init {
            System.loadLibrary("visualstreaming")
        }
    }
}
