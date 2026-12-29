package com.privateagent.private_agent.services

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.SurfaceTexture
import android.hardware.camera2.CameraCaptureSession
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraDevice
import android.hardware.camera2.CameraManager
import android.hardware.camera2.CaptureRequest
import android.os.Handler
import android.os.HandlerThread
import android.util.Size
import android.view.Surface
import android.view.TextureView
import androidx.core.content.ContextCompat
import androidx.core.graphics.scale

class CameraVisionController(private val context: Context) {

    private val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
    private var bgThread: HandlerThread? = null
    private var bgHandler: Handler? = null
    private var cameraDevice: CameraDevice? = null
    private var captureSession: CameraCaptureSession? = null
    private var previewSurface: Surface? = null
    private var activeTextureView: TextureView? = null
    private var previewRequestBuilder: CaptureRequest.Builder? = null
    private var torchEnabled = false

    var useFrontCamera: Boolean = true
        private set

    fun hasCameraPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
            PackageManager.PERMISSION_GRANTED

    private fun startBackgroundThread() {
        if (bgThread != null) return
        bgThread = HandlerThread("JarvisCameraVision").also {
            it.start()
            bgHandler = Handler(it.looper)
        }
    }

    private fun stopBackgroundThread() {
        bgThread?.quitSafely()
        runCatching { bgThread?.join(500L) }
        bgThread = null
        bgHandler = null
    }

    @SuppressLint("MissingPermission")
    fun startPreview(
        textureView: TextureView,
        frontCamera: Boolean = useFrontCamera,
        onError: (String) -> Unit = {}
    ) {
        useFrontCamera = frontCamera
        activeTextureView = textureView
        if (!hasCameraPermission()) {
            onError("Camera permission required.")
            return
        }
        val surfaceTexture = textureView.surfaceTexture ?: return
        stopCameraOnly()
        startBackgroundThread()

        val manager = cameraManager ?: run {
            onError("Camera service unavailable.")
            return
        }
        val cameraId = selectCameraId(manager, frontCamera) ?: run {
            onError("No camera found on this device.")
            return
        }

        val previewSize = choosePreviewSize(manager, cameraId, textureView.width, textureView.height)
        surfaceTexture.setDefaultBufferSize(previewSize.width, previewSize.height)
        val surface = Surface(surfaceTexture)
        previewSurface = surface

        runCatching {
            manager.openCamera(
                cameraId,
                object : CameraDevice.StateCallback() {
                    override fun onOpened(camera: CameraDevice) {
                        cameraDevice = camera
                        createPreviewSession(camera, surface, onError)
                    }

                    override fun onDisconnected(camera: CameraDevice) {
                        camera.close()
                        if (cameraDevice === camera) cameraDevice = null
                    }

                    override fun onError(camera: CameraDevice, error: Int) {
                        camera.close()
                        if (cameraDevice === camera) cameraDevice = null
                        onError("Camera error ($error).")
                    }
                },
                bgHandler
            )
        }.onFailure {
            onError(it.localizedMessage ?: "Failed to open camera.")
        }
    }

    private fun createPreviewSession(
        camera: CameraDevice,
        surface: Surface,
        onError: (String) -> Unit
    ) {
        val builder = runCatching {
            camera.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW).apply {
                addTarget(surface)
                set(CaptureRequest.CONTROL_AF_MODE, CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_PICTURE)
                set(CaptureRequest.CONTROL_AE_MODE, CaptureRequest.CONTROL_AE_MODE_ON)
                if (!useFrontCamera && torchEnabled) {
                    set(CaptureRequest.FLASH_MODE, CaptureRequest.FLASH_MODE_TORCH)
                }
            }
        }.getOrElse {
            onError(it.localizedMessage ?: "Preview request failed.")
            return
        }
        previewRequestBuilder = builder

        runCatching {
            @Suppress("DEPRECATION")
            camera.createCaptureSession(
                listOf(surface),
                object : CameraCaptureSession.StateCallback() {
                    override fun onConfigured(session: CameraCaptureSession) {
                        captureSession = session
                        runCatching {
                            session.setRepeatingRequest(builder.build(), null, bgHandler)
                        }
                    }

                    override fun onConfigureFailed(session: CameraCaptureSession) {
                        onError("Camera preview session failed.")
                    }
                },
                bgHandler
            )
        }.onFailure {
            onError(it.localizedMessage ?: "Camera session error.")
        }
    }

    fun switchLens(textureView: TextureView, onError: (String) -> Unit = {}) {
        torchEnabled = false
        startPreview(textureView, frontCamera = !useFrontCamera, onError = onError)
    }

    fun toggleTorch(): Boolean {
        if (useFrontCamera) return false
        torchEnabled = !torchEnabled
        val builder = previewRequestBuilder ?: return torchEnabled
        val session = captureSession ?: return torchEnabled
        runCatching {
            builder.set(
                CaptureRequest.FLASH_MODE,
                if (torchEnabled) CaptureRequest.FLASH_MODE_TORCH else CaptureRequest.FLASH_MODE_OFF
            )
            session.setRepeatingRequest(builder.build(), null, bgHandler)
        }
        return torchEnabled
    }

    fun captureFrame(maxDim: Int = 768): Bitmap? {
        val view = activeTextureView ?: return null
        if (!view.isAvailable) return null
        val raw = runCatching { view.bitmap }.getOrNull() ?: return null
        val w = raw.width
        val h = raw.height
        if (w <= maxDim && h <= maxDim) return raw
        val ratio = maxDim.toFloat() / maxOf(w, h).coerceAtLeast(1)
        val scaled = raw.scale(
            (w * ratio).toInt().coerceAtLeast(1),
            (h * ratio).toInt().coerceAtLeast(1)
        )
        if (scaled !== raw) raw.recycle()
        return scaled
    }

    private fun selectCameraId(manager: CameraManager, wantFront: Boolean): String? {
        val targetFacing = if (wantFront) {
            CameraCharacteristics.LENS_FACING_FRONT
        } else {
            CameraCharacteristics.LENS_FACING_BACK
        }
        val match = manager.cameraIdList.firstOrNull { id ->
            runCatching {
                manager.getCameraCharacteristics(id)
                    .get(CameraCharacteristics.LENS_FACING) == targetFacing
            }.getOrDefault(false)
        }
        return match ?: manager.cameraIdList.firstOrNull()
    }

    private fun choosePreviewSize(
        manager: CameraManager,
        cameraId: String,
        viewW: Int,
        viewH: Int
    ): Size {
        val map = runCatching {
            manager.getCameraCharacteristics(cameraId)
                .get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP)
        }.getOrNull()
        val sizes = map?.getOutputSizes(SurfaceTexture::class.java).orEmpty()
        if (sizes.isEmpty()) return Size(640, 480)
        // Prefer balanced ~720p-or-lower resolution for crisp preview & low vision latency
        val preferred = sizes
            .filter { it.width in 480..1280 && it.height in 360..960 }
            .minByOrNull {
                val targetRatio = if (viewH > 0) viewW.toFloat() / viewH else 4f / 3f
                kotlin.math.abs((it.width.toFloat() / it.height) - targetRatio)
            }
        return preferred ?: sizes.minByOrNull { kotlin.math.abs(it.width * it.height - 640 * 480) } ?: Size(640, 480)
    }

    private fun stopCameraOnly() {
        runCatching { captureSession?.close() }
        captureSession = null
        runCatching { cameraDevice?.close() }
        cameraDevice = null
        runCatching { previewSurface?.release() }
        previewSurface = null
        previewRequestBuilder = null
    }

    fun release() {
        stopCameraOnly()
        stopBackgroundThread()
        activeTextureView = null
        torchEnabled = false
    }
}
