package com.example.ui.components

import android.util.Size
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.sensor.FingertipPpgAnalyzer
import com.example.sensor.PpgSignalSnapshot
import java.util.concurrent.Executors

/**
 * Headless lifecycle-bound CameraX controller that activates the rear camera + torch
 * and streams YUV frames to FingertipPpgAnalyzer when [isScanning] is true.
 */
@Composable
fun CameraPpgScannerEffect(
    isScanning: Boolean,
    onSnapshot: (PpgSignalSnapshot) -> Unit,
    onCameraError: (String) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val analyzer = remember { FingertipPpgAnalyzer(onSnapshot) }
    val analysisExecutor = remember { Executors.newSingleThreadExecutor() }

    DisposableEffect(isScanning, lifecycleOwner) {
        if (!isScanning) {
            analyzer.reset()
            onDispose { }
        } else {
            val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
            var boundProvider: ProcessCameraProvider? = null
            var boundCamera: androidx.camera.core.Camera? = null

            val listener = Runnable {
                try {
                    val provider = cameraProviderFuture.get()
                    boundProvider = provider
                    provider.unbindAll()

                    val resolutionSelector = ResolutionSelector.Builder()
                        .setResolutionStrategy(
                            ResolutionStrategy(
                                Size(320, 240),
                                ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER
                            )
                        )
                        .build()

                    val imageAnalysis = ImageAnalysis.Builder()
                        .setResolutionSelector(resolutionSelector)
                        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                        .build()
                        .also { it.setAnalyzer(analysisExecutor, analyzer) }

                    val camera = provider.bindToLifecycle(
                        lifecycleOwner,
                        CameraSelector.DEFAULT_BACK_CAMERA,
                        imageAnalysis
                    )
                    boundCamera = camera
                    if (camera.cameraInfo.hasFlashUnit()) {
                        camera.cameraControl.enableTorch(true)
                    }
                } catch (e: Exception) {
                    onCameraError(e.message ?: "Unable to start rear camera for optical pulse scan.")
                }
            }

            cameraProviderFuture.addListener(listener, ContextCompat.getMainExecutor(context))

            onDispose {
                try {
                    boundCamera?.cameraControl?.enableTorch(false)
                    boundProvider?.unbindAll()
                } catch (_: Exception) {
                }
                analyzer.reset()
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            analysisExecutor.shutdown()
        }
    }
}
