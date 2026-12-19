package com.sitepix.hse

import android.Manifest
import android.content.ContentValues
import android.content.pm.PackageManager
import android.graphics.*
import android.location.Geocoder
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import android.hardware.Sensor\nimport android.hardware.SensorEvent\nimport android.hardware.SensorEventListener\nimport android.hardware.SensorManager\nimport android.view.Gravity
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import com.google.android.gms.location.LocationServices
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.UUID
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

class CameraActivity : AppCompatActivity(), SensorEventListener {\n    private var compassHeading: String = "Compass unavailable"\n    private lateinit var sensorManager: SensorManager
    private lateinit var previewView: PreviewView
    private lateinit var capture: ImageCapture
    private lateinit var cameraExecutor: ExecutorService
    private val locationClient by lazy { LocationServices.getFusedLocationProviderClient(this) }

    private val locationPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) {
        startCamera()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        cameraExecutor = Executors.newSingleThreadExecutor()\n        sensorManager = getSystemService(SENSOR_SERVICE) as SensorManager
        window.statusBarColor = Color.BLACK
        window.navigationBarColor = Color.BLACK
        buildCameraUi()
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            locationPermission.launch(Manifest.permission.ACCESS_FINE_LOCATION)
        } else startCamera()
    }

    private fun buildCameraUi() {
        val frame = FrameLayout(this).apply { setBackgroundColor(Color.BLACK) }
        previewView = PreviewView(this).apply { scaleType = PreviewView.ScaleType.FILL_CENTER }
        frame.addView(previewView, FrameLayout.LayoutParams(-1, -1))
        val top = TextView(this).apply {
            text = "SITEPIX  •  EVIDENCE CAMERA"
            textSize = 13f
            setTextColor(Color.WHITE)
            setPadding(20, 22, 20, 22)
            setBackgroundColor(0x99080D18.toInt())
        }
        frame.addView(top, FrameLayout.LayoutParams(-1, -2, Gravity.TOP))
        val bottom = FrameLayout(this).apply { setBackgroundColor(0xCC080D18.toInt()) }
        val hint = TextView(this).apply {
            text = "Original photo is preserved separately. GPS stamp is added to a copy."
            textSize = 11f
            setTextColor(0xFFCFD8E8.toInt())
            gravity = Gravity.CENTER
            setPadding(14, 12, 14, 8)
        }
        bottom.addView(hint, FrameLayout.LayoutParams(-1, -2, Gravity.TOP))
        val shutter = TextView(this).apply {
            text = "●"
            textSize = 42f
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            setOnClickListener { takePhoto() }
        }
        bottom.addView(shutter, FrameLayout.LayoutParams(90, 84, Gravity.CENTER))
        val back = TextView(this).apply {
            text = "CLOSE"
            textSize = 12f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            setOnClickListener { finish() }
        }
        bottom.addView(back, FrameLayout.LayoutParams(80, 54, Gravity.BOTTOM or Gravity.START))
        frame.addView(bottom, FrameLayout.LayoutParams(-1, 150, Gravity.BOTTOM))
        setContentView(frame)
    }

    private fun startCamera() {
        val future = ProcessCameraProvider.getInstance(this)
        future.addListener({
            val provider = future.get()
            val preview = Preview.Builder().build().also { it.setSurfaceProvider(previewView.surfaceProvider) }
            capture = ImageCapture.Builder()
                .setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY)
                .setJpegQuality(100)
                .build()
            try {
                provider.unbindAll()
                provider.bindToLifecycle(this, CameraSelector.DEFAULT_BACK_CAMERA, preview, capture)
            } catch (e: Exception) {
                Toast.makeText(this, "Could not start camera: ${e.localizedMessage}", Toast.LENGTH_LONG).show()
            }
        }, ContextCompat.getMainExecutor(this))
    }

    private fun takePhoto() {
        if (!::capture.isInitialized) {
            Toast.makeText(this, "Camera is starting. Try again.", Toast.LENGTH_SHORT).show()
            return
        }
        val temp = File(cacheDir, "sitepix_${System.currentTimeMillis()}.jpg")
        val options = ImageCapture.OutputFileOptions.Builder(temp).build()
        capture.takePicture(options, ContextCompat.getMainExecutor(this), object : ImageCapture.OnImageSavedCallback {
            override fun onError(exception: ImageCaptureException) {
                Toast.makeText(this@CameraActivity, "Capture failed: ${exception.message}", Toast.LENGTH_LONG).show()
            }
            override fun onImageSaved(output: ImageCapture.OutputFileResults) {
                Toast.makeText(this@CameraActivity, "Photo captured. Saving evidence copies…", Toast.LENGTH_SHORT).show()
                saveEvidence(temp)
            }
        })
    }

    private fun saveEvidence(file: File) {
        val finishSave: (android.location.Location?) -> Unit = { location ->
            cameraExecutor.execute {
                try {
                    val name = "SITEPIX_${SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())}"
                    val originalUri = saveToGallery(file, "Pictures/SITEPIX/Original", "$name.jpg", "image/jpeg")
                    val bitmap = decodeStampBitmap(file.absolutePath)
                    if (bitmap == null) throw IllegalStateException("Unable to read captured image")
                    val address = location?.let { reverseGeocode(it.latitude, it.longitude) } ?: "Location unavailable"
                    val stamp = makeStamp(bitmap, location, address, name)
                    val stampedFile = File(cacheDir, "$name-stamped.jpg")
                    FileOutputStream(stampedFile).use { stamp.compress(Bitmap.CompressFormat.JPEG, 96, it) }
                    val stampedUri = saveToGallery(stampedFile, "Pictures/SITEPIX/Geo-Stamped", "$name-stamped.jpg", "image/jpeg")
                    runOnUiThread {
                        Toast.makeText(this, "Saved original and geo-stamped copy.", Toast.LENGTH_LONG).show()
                    }
                    bitmap.recycle()
                    stamp.recycle()
                    file.delete()
                    stampedFile.delete()
                } catch (e: Exception) {
                    runOnUiThread { Toast.makeText(this, "Save error: ${e.localizedMessage}", Toast.LENGTH_LONG).show() }
                }
            }
        }
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
            try {
                locationClient.lastLocation.addOnSuccessListener { finishSave(it) }.addOnFailureListener { finishSave(null) }
            } catch (_: SecurityException) { finishSave(null) }
        } else finishSave(null)
    }

    private fun reverseGeocode(lat: Double, lon: Double): String {
        return try {
            if (!Geocoder.isPresent()) return "Address unavailable"
            @Suppress("DEPRECATION")
            val list = Geocoder(this, Locale.getDefault()).getFromLocation(lat, lon, 1)
            list?.firstOrNull()?.getAddressLine(0) ?: "Address unavailable"
        } catch (_: Exception) { "Address unavailable" }
    }

    private fun makeStamp(source: Bitmap, location: android.location.Location?, address: String, ref: String): Bitmap {
        val result = source.copy(Bitmap.Config.ARGB_8888, true)
        val canvas = Canvas(result)
        val scale = result.width / 1080f
        val pad = (30 * scale).coerceAtLeast(12f)
        val textSize = (26 * scale).coerceAtLeast(14f)
        val line = (textSize * 1.45f)
        val time = SimpleDateFormat("dd MMM yyyy  •  HH:mm:ss z", Locale.getDefault()).format(Date())
        val coords = location?.let { String.format(Locale.US, "%.6f, %.6f", it.latitude, it.longitude) } ?: "GPS unavailable"
        val altitude = if (location?.hasAltitude() == true) String.format(Locale.US, "%.1f m above sea level", location.altitude) else "Altitude unavailable"\n        val lines = listOf("SITEPIX  |  HSE EVIDENCE", time, "GPS: $coords", address, compassHeading, altitude, "REF: $ref")
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; this.textSize = textSize; typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL) }
        val boxHeight = pad * 2 + line * lines.size
        val top = result.height - boxHeight
        val bg = Paint().apply { color = 0xCC08111F.toInt() }
        canvas.drawRect(0f, top, result.width.toFloat(), result.height.toFloat(), bg)
        var y = top + pad + textSize
        lines.forEachIndexed { index, value ->
            paint.color = if (index == 0) 0xFF7DB5FF.toInt() else Color.WHITE
            canvas.drawText(value.take(110), pad, y, paint)
            y += line
        }
        return result
    }

    private fun saveToGallery(file: File, relativePath: String, displayName: String, mime: String): Uri {
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, displayName)
            put(MediaStore.MediaColumns.MIME_TYPE, mime)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.MediaColumns.RELATIVE_PATH, relativePath)
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
        }
        val uri = contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            ?: throw IllegalStateException("Could not create gallery entry")
        contentResolver.openOutputStream(uri)?.use { output -> file.inputStream().use { it.copyTo(output) } }
            ?: throw IllegalStateException("Could not write gallery image")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val done = ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }
            contentResolver.update(uri, done, null, null)
        }
        return uri
    }

    private fun decodeStampBitmap(path: String): Bitmap? {\n        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }\n        BitmapFactory.decodeFile(path, bounds)\n        var sample = 1\n        while (bounds.outWidth / sample > 4096 || bounds.outHeight / sample > 4096) sample *= 2\n        val options = BitmapFactory.Options().apply { inSampleSize = sample; inPreferredConfig = Bitmap.Config.ARGB_8888 }\n        return BitmapFactory.decodeFile(path, options)\n    }\n\n    override fun onResume() {\n        super.onResume()\n        val sensor = sensorManager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)\n        if (sensor != null) sensorManager.registerListener(this, sensor, SensorManager.SENSOR_DELAY_UI)\n    }\n\n    override fun onPause() {\n        super.onPause()\n        sensorManager.unregisterListener(this)\n    }\n\n    override fun onSensorChanged(event: SensorEvent) {\n        if (event.sensor.type == Sensor.TYPE_ROTATION_VECTOR) {\n            val matrix = FloatArray(9)\n            val orientation = FloatArray(3)\n            SensorManager.getRotationMatrixFromVector(matrix, event.values)\n            SensorManager.getOrientation(matrix, orientation)\n            val degrees = ((Math.toDegrees(orientation[0].toDouble()).toInt() + 360) % 360)\n            val directions = listOf("N", "NE", "E", "SE", "S", "SW", "W", "NW")\n            compassHeading = "$degrees° ${directions[((degrees + 22) / 45) % 8]}"\n        }\n    }\n\n    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}\n\n    override fun onDestroy() {
        super.onDestroy()
        if (::cameraExecutor.isInitialized) cameraExecutor.shutdown()
    }
}
