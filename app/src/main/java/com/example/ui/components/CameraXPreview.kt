package com.example.ui.components

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Log
import android.view.Surface
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.dp
import androidx.compose.material3.Surface
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.io.ByteArrayOutputStream

@SuppressLint("RestrictedApi")
@Composable
fun CameraXPreview(
  onImageCaptured: (Bitmap) -> Unit,
  onError: (ImageCaptureException) -> Unit,
  modifier: Modifier = Modifier
) {
  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current
  val coroutineScope = rememberCoroutineScope()

  var imageCapture: ImageCapture? by remember { mutableStateOf(null) }

  Box(modifier = modifier) {
    AndroidView(factory = { ctx ->
      val previewView = PreviewView(ctx)
      previewView.scaleType = PreviewView.ScaleType.FILL_CENTER
      val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)
      cameraProviderFuture.addListener({
        try {
          val cameraProvider = cameraProviderFuture.get()
          val preview = Preview.Builder().build().also { it.setSurfaceProvider(previewView.surfaceProvider) }
          val ic = ImageCapture.Builder()
            .setTargetRotation(previewView.display.rotation)
            .build()
          imageCapture = ic
          val cameraSelector = CameraSelector.Builder().requireLensFacing(CameraSelector.LENS_FACING_BACK).build()
          cameraProvider.unbindAll()
          cameraProvider.bindToLifecycle(lifecycleOwner, cameraSelector, preview, ic)
        } catch (e: Exception) {
          Log.e("CameraXPreview", "Failed to start camera: ${e.message}")
        }
      }, ContextCompat.getMainExecutor(ctx))
      previewView
    }, modifier = Modifier.fillMaxSize())

    // Capture button overlay
    androidx.compose.material3.Surface(modifier = Modifier.align(androidx.compose.ui.Alignment.BottomCenter).padding(16.dp), color = androidx.compose.ui.graphics.Color.Transparent) {
      Button(onClick = {
        val ic = imageCapture
        if (ic == null) return@Button
        coroutineScope.launch(Dispatchers.IO) {
          try {
            ic.takePicture(ContextCompat.getMainExecutor(context), object : ImageCapture.OnImageCapturedCallback() {
              override fun onCaptureSuccess(image: ImageProxy) {
                val buffer = image.planes[0].buffer
                val bytes = ByteArray(buffer.remaining())
                buffer.get(bytes)
                val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                image.close()
                // Return to UI thread
                coroutineScope.launch(Dispatchers.Main) { onImageCaptured(bmp) }
              }

              override fun onError(exception: ImageCaptureException) {
                // no image to close here
                coroutineScope.launch(Dispatchers.Main) { onError(exception) }
              }
            })
          } catch (e: Exception) {
            Log.e("CameraXPreview", "capture failed: ${e.message}")
          }
        }
      }, modifier = Modifier.testTag("camera_preview_capture_button"), colors = ButtonDefaults.buttonColors(containerColor = androidx.compose.ui.graphics.Color.White.copy(alpha = 0.12f))) {
        Text("Capture")
      }
    }
  }
}
