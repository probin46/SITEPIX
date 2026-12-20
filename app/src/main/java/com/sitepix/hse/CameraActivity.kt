package com.sitepix.hse

import android.Manifest
import android.content.ContentValues
import android.content.pm.PackageManager
import android.graphics.*
import android.graphics.drawable.GradientDrawable
import android.location.Geocoder
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.camera2.interop.Camera2Interop
import androidx.camera.camera2.interop.CaptureRequestOptions
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import android.hardware.camera2.CaptureRequest
import android.view.MotionEvent
import android.os.Handler
import android.os.Looper
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import com.google.android.gms.location.LocationServices
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

class CameraActivity : AppCompatActivity(), SensorEventListener {
    private val ink = 0xFF090B18.toInt()
    private val purple = 0xFF8B5CF6.toInt()
    private val blue = 0xFF2588FF.toInt()
    private var compassHeading = "Compass unavailable"
    private var currentLocation: android.location.Location? = null
    private var currentAddress = "Getting site address…"
    private lateinit var sensorManager: SensorManager
    private lateinit var previewView: PreviewView
    private lateinit var capture: ImageCapture
    private var activeCamera: Camera? = null
    private var focusMarker: View? = null
    private lateinit var cameraExecutor: ExecutorService
    private lateinit var evidenceExecutor: ExecutorService
    private val locationClient by lazy { LocationServices.getFusedLocationProviderClient(this) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        cameraExecutor = Executors.newSingleThreadExecutor()
        evidenceExecutor = Executors.newFixedThreadPool(2)
        sensorManager = getSystemService(SENSOR_SERVICE) as SensorManager
        window.statusBarColor = ink
        window.navigationBarColor = ink
        showCameraUi()
        requestLocationAndStart()
    }

    private fun showCameraUi() {
        val root = FrameLayout(this).apply { setBackgroundColor(Color.BLACK) }
        previewView = PreviewView(this).apply { scaleType = PreviewView.ScaleType.FILL_CENTER }
        root.addView(previewView, FrameLayout.LayoutParams(-1, -1))
        previewView.implementationMode = PreviewView.ImplementationMode.COMPATIBLE
        previewView.setOnTouchListener { _, event ->
            if (event.action == MotionEvent.ACTION_UP) focusAt(event.x, event.y)
            true
        }
        focusMarker = View(this).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(9).toFloat()
                setColor(Color.TRANSPARENT)
                setStroke(dp(2), 0xFFFFD54F.toInt())
            }
            visibility = View.GONE
        }
        root.addView(focusMarker, FrameLayout.LayoutParams(dp(76), dp(76)))

        val top = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(18), dp(12), dp(18), dp(12))
            background = panel(0xCC0A0B1B.toInt(), 0)
        }
        val back = textButton("‹", 30f) { finish() }
        top.addView(back, LinearLayout.LayoutParams(dp(42), dp(44)))
        val brand = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(8), 0, 0, 0) }
        brand.addView(text("SITEPIX CAMERA", 14f, Color.WHITE, true))
        brand.addView(text("EVIDENCE CAPTURE", 9f, 0xFFB8A9FF.toInt(), true))
        top.addView(brand, LinearLayout.LayoutParams(0, -2, 1f))
        top.addView(pill("AUTO STAMP ON"))
        root.addView(top, FrameLayout.LayoutParams(-1, -2, Gravity.TOP))

        val bottom = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(16), dp(10), dp(16), dp(18))
            background = panel(0xE6090B18.toInt(), 24)
        }
        val metadata = metadataCard()
        bottom.addView(metadata, LinearLayout.LayoutParams(-1, -2))
        val actions = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER; setPadding(0, dp(12), 0, 0) }
        val gallery = textButton("▧", 25f) {
            startActivity(android.content.Intent(this@CameraActivity, GalleryActivity::class.java))
        }
        actions.addView(gallery, LinearLayout.LayoutParams(dp(54), dp(54)))
        val shutter = TextView(this).apply {
            text = "●"
            textSize = 48f
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.WHITE)
                setStroke(dp(6), purple)
            }
            elevation = dp(8).toFloat()
            setOnClickListener { takePhoto() }
        }
        actions.addView(shutter, LinearLayout.LayoutParams(dp(86), dp(86)).apply { leftMargin = dp(38); rightMargin = dp(38) })
        val switch = textButton("⟳", 29f) { Toast.makeText(this, "Rear evidence camera selected.", Toast.LENGTH_SHORT).show() }
        actions.addView(switch, LinearLayout.LayoutParams(dp(54), dp(54)))
        bottom.addView(actions)
        bottom.addView(text("PHOTO  •  ORIGINAL PRESERVED  •  STAMPED COPY SAVED", 8f, 0xFF929BB9.toInt(), true).apply {
            gravity = Gravity.CENTER
            setPadding(0, dp(8), 0, 0)
        })
        root.addView(bottom, FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM))
        setContentView(root)
        refreshLocationPreview(metadata)
    }

    private fun metadataCard(): LinearLayout {
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(12), dp(14), dp(12))
            background = panel(0xD91A1B32.toInt(), 18)
        }
        card.tag = "sitepix_metadata"
        card.addView(text("LIVE LOCATION DETAILS", 9f, 0xFFC2B1FF.toInt(), true))
        card.addView(text("⌖  $currentAddress", 12f, Color.WHITE, true).apply { tag = "address" })
        val coords = currentLocation?.let { String.format(Locale.US, "%.6f, %.6f", it.latitude, it.longitude) } ?: "Waiting for GPS fix…"
        card.addView(text("◎  $coords", 11f, 0xFFE0E4F5.toInt(), false).apply { tag = "coords"; setPadding(0, dp(5), 0, 0) })
        card.addView(text("◷  ${stampTime()}", 11f, 0xFFE0E4F5.toInt(), false).apply { tag = "datetime"; setPadding(0, dp(5), 0, 0) })
        val altitude = if (currentLocation?.hasAltitude() == true) String.format(Locale.US, "%.1f m", currentLocation!!.altitude) else "Unavailable"
        card.addView(text("↗  $compassHeading     ⛰  $altitude", 10f, 0xFFB8C1DA.toInt(), false).apply { tag = "direction"; setPadding(0, dp(5), 0, 0) })
        return card
    }

    private fun refreshLocationPreview(card: LinearLayout) {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION) != PackageManager.PERMISSION_GRANTED) return
        try {
            locationClient.lastLocation.addOnSuccessListener { loc ->
                if (loc != null) {
                    currentLocation = loc
                    cameraExecutor.execute {
                        val address = reverseGeocode(loc.latitude, loc.longitude)
                        runOnUiThread {
                            currentAddress = address
                            card.findViewWithTag<TextView>("address")?.text = "⌖  $address"
                            card.findViewWithTag<TextView>("coords")?.text = "◎  " + String.format(Locale.US, "%.6f, %.6f", loc.latitude, loc.longitude)
                            card.findViewWithTag<TextView>("direction")?.text = "↗  $compassHeading     ⛰  " + if (loc.hasAltitude()) String.format(Locale.US, "%.1f m", loc.altitude) else "Unavailable"
                        }
                    }
                }
            }
        } catch (_: SecurityException) {}
    }

    private fun requestLocationAndStart() {
        val fine = ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (!fine && !coarse) {
            requestPermissions(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION), 440)
        } else startCamera()
    }

    private fun startCamera() {
        val future = ProcessCameraProvider.getInstance(this)
        future.addListener({
            val provider = future.get()
            val resolutionSelector = ResolutionSelector.Builder()
                .setAspectRatioStrategy(AspectRatioStrategy.RATIO_4_3_FALLBACK_AUTO_STRATEGY)
                .setResolutionStrategy(ResolutionStrategy.HIGHEST_AVAILABLE_STRATEGY)
                .build()
            val previewBuilder = Preview.Builder()
                .setResolutionSelector(resolutionSelector)
            Camera2Interop.Extender(previewBuilder)
                .setCaptureRequestOption(CaptureRequest.CONTROL_AF_MODE, CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_PICTURE)
                .setCaptureRequestOption(CaptureRequest.CONTROL_AE_MODE, CaptureRequest.CONTROL_AE_MODE_ON)
                .setCaptureRequestOption(CaptureRequest.CONTROL_AWB_MODE, CaptureRequest.CONTROL_AWB_MODE_AUTO)
                .setCaptureRequestOption(CaptureRequest.NOISE_REDUCTION_MODE, CaptureRequest.NOISE_REDUCTION_MODE_HIGH_QUALITY)
                .setCaptureRequestOption(CaptureRequest.EDGE_MODE, CaptureRequest.EDGE_MODE_HIGH_QUALITY)
            val preview = previewBuilder.build().also { it.setSurfaceProvider(previewView.surfaceProvider) }
            val captureBuilder = ImageCapture.Builder()
                .setResolutionSelector(resolutionSelector)
                .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                .setJpegQuality(96)
                .setFlashMode(ImageCapture.FLASH_MODE_AUTO)
            Camera2Interop.Extender(captureBuilder)
                .setCaptureRequestOption(CaptureRequest.CONTROL_AF_MODE, CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_PICTURE)
                .setCaptureRequestOption(CaptureRequest.CONTROL_AE_MODE, CaptureRequest.CONTROL_AE_MODE_ON)
                .setCaptureRequestOption(CaptureRequest.CONTROL_AWB_MODE, CaptureRequest.CONTROL_AWB_MODE_AUTO)
                .setCaptureRequestOption(CaptureRequest.NOISE_REDUCTION_MODE, CaptureRequest.NOISE_REDUCTION_MODE_FAST)
                .setCaptureRequestOption(CaptureRequest.EDGE_MODE, CaptureRequest.EDGE_MODE_FAST)
            capture = captureBuilder.build()
            try {
                provider.unbindAll()
                activeCamera = provider.bindToLifecycle(this, CameraSelector.DEFAULT_BACK_CAMERA, preview, capture)
            } catch (e: Exception) {
                Toast.makeText(this, "Could not start camera: ${e.localizedMessage}", Toast.LENGTH_LONG).show()
            }
        }, ContextCompat.getMainExecutor(this))
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 440) startCamera()
    }

    private fun focusAt(x: Float, y: Float) {
        val camera = activeCamera ?: return
        val point = previewView.meteringPointFactory.createPoint(x, y)
        val action = FocusMeteringAction.Builder(point, FocusMeteringAction.FLAG_AF or FocusMeteringAction.FLAG_AE)
            .setAutoCancelDuration(4, java.util.concurrent.TimeUnit.SECONDS)
            .build()
        camera.cameraControl.startFocusAndMetering(action)
        focusMarker?.let { marker ->
            val size = dp(76)
            marker.x = x - size / 2f
            marker.y = y - size / 2f
            marker.alpha = 1f
            marker.visibility = View.VISIBLE
            marker.animate().cancel()
            marker.postDelayed({
                marker.animate().alpha(0f).setDuration(350).withEndAction {
                    marker.visibility = View.GONE
                }.start()
            }, 900)
        }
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
                saveEvidence(temp)
            }
        })
    }

    private fun showPhotoReview(file: File) {
        val root = FrameLayout(this).apply { setBackgroundColor(ink) }
        val bitmap = decodePreviewBitmap(file.absolutePath)
        val image = ImageView(this).apply {
            setImageBitmap(bitmap)
            scaleType = ImageView.ScaleType.FIT_CENTER
            background = Color.BLACK.let { panel(it, 0) }
        }
        root.addView(image, FrameLayout.LayoutParams(-1, -1))
        val overlay = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(13), dp(16), dp(13))
            background = panel(0xE6090B18.toInt(), 18)
        }
        overlay.addView(text("PHOTO PREVIEW  •  GEO STAMP", 10f, 0xFFC2B1FF.toInt(), true))
        overlay.addView(text("⌖  $currentAddress", 12f, Color.WHITE, true))
        val loc = currentLocation
        overlay.addView(text("◎  " + (loc?.let { String.format(Locale.US, "%.6f, %.6f", it.latitude, it.longitude) } ?: "GPS unavailable"), 11f, Color.WHITE, false))
        overlay.addView(text("◷  ${stampTime()}", 11f, Color.WHITE, false))
        overlay.addView(text("↗  $compassHeading", 11f, Color.WHITE, false))
        root.addView(overlay, FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM).apply { setMargins(dp(12), 0, dp(12), dp(112)) })

        val actions = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(dp(14), dp(14), dp(14), dp(18))
            background = panel(0xFF101226.toInt(), 20)
        }
        actions.addView(actionButton("RETAKE", 0xFF282A43.toInt()) {
            file.delete()
            showCameraUi()
            startCamera()
        }, LinearLayout.LayoutParams(0, dp(54), 1f).apply { rightMargin = dp(8) })
        actions.addView(actionButton("✓   SAVE EVIDENCE", purple) {
            saveEvidence(file)
        }, LinearLayout.LayoutParams(0, dp(54), 1f).apply { leftMargin = dp(8) })
        root.addView(actions, FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM))
        setContentView(root)
    }

    private fun saveEvidence(file: File) {
        val capturedLocation = currentLocation?.let { android.location.Location(it) }
        val capturedHeading = compassHeading
        val capturedAt = Date()
        val name = "SITEPIX_${SimpleDateFormat("yyyyMMdd_HHmmss_SSS", Locale.US).format(capturedAt)}"
        evidenceExecutor.execute {
            var originalSaved = false
            try {
                saveToGallery(file, "Pictures/SITEPIX/Original", "$name.jpg", "image/jpeg")
                originalSaved = true
                val bitmap = decodeStampBitmap(file.absolutePath)
                    ?: throw IllegalStateException("Unable to read captured image")
                val address = capturedLocation?.let {
                    reverseGeocode(it.latitude, it.longitude)
                } ?: "Location unavailable"
                val stamped = makeStamp(bitmap, capturedLocation, address, name, capturedHeading, capturedAt)
                val stampedFile = File(cacheDir, "$name-stamped.jpg")
                FileOutputStream(stampedFile).use {
                    stamped.compress(Bitmap.CompressFormat.JPEG, 96, it)
                }
                saveToGallery(
                    stampedFile,
                    "Pictures/SITEPIX/Geo-Stamped",
                    "$name-stamped.jpg",
                    "image/jpeg"
                )
                bitmap.recycle()
                stamped.recycle()
                stampedFile.delete()
                val aiFile = File(cacheDir, "$name-ai.jpg")
                if (OnDeviceAiEnhancer.enhance(this, file, aiFile)) {
                    saveToGallery(
                        aiFile,
                        "Pictures/SITEPIX/Enhanced",
                        "$name-ai.jpg",
                        "image/jpeg"
                    )
                }
                aiFile.delete()
                file.delete()
                runOnUiThread {
                    Toast.makeText(this, "Evidence saved to SITEPIX.", Toast.LENGTH_SHORT).show()
                }
            } catch (e: Exception) {
                runOnUiThread {
                    val message = if (originalSaved) {
                        "Original saved. Stamped copy could not be created."
                    } else {
                        "Could not save evidence: ${e.localizedMessage}"
                    }
                    Toast.makeText(this, message, Toast.LENGTH_LONG).show()
                }
                if (originalSaved) file.delete()
            }
        }
    }

    private fun reverseGeocode(lat: Double, lon: Double): String {
        return try {
            if (!Geocoder.isPresent()) return "Address unavailable"
            @Suppress("DEPRECATION")
            Geocoder(this, Locale.getDefault()).getFromLocation(lat, lon, 1)?.firstOrNull()?.getAddressLine(0) ?: "Address unavailable"
        } catch (_: Exception) { "Address unavailable" }
    }

    private fun makeStamp(source: Bitmap, location: android.location.Location?, address: String, ref: String, heading: String, capturedAt: Date): Bitmap {
        val result = source.copy(Bitmap.Config.ARGB_8888, true)
        val canvas = Canvas(result)
        val scale = result.width / 1080f
        val pad = (30 * scale).coerceAtLeast(12f)
        val textSize = (26 * scale).coerceAtLeast(14f)
        val line = textSize * 1.45f
        val time = SimpleDateFormat("dd MMM yyyy  •  HH:mm:ss z", Locale.getDefault()).format(capturedAt)
        val coords = location?.let { String.format(Locale.US, "%.6f, %.6f", it.latitude, it.longitude) } ?: "GPS unavailable"
        val altitude = if (location?.hasAltitude() == true) String.format(Locale.US, "%.1f m above sea level", location.altitude) else "Altitude unavailable"
        val lines = listOf("SITEPIX  |  HSE EVIDENCE", time, "GPS: $coords", address, heading, altitude, "REF: $ref")
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; this.textSize = textSize; typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL) }
        val boxHeight = pad * 2 + line * lines.size
        val top = result.height - boxHeight
        canvas.drawRect(0f, top, result.width.toFloat(), result.height.toFloat(), Paint().apply { color = 0xCC090B18.toInt() })
        var y = top + pad + textSize
        lines.forEachIndexed { index, value ->
            paint.color = if (index == 0) 0xFFB99BFF.toInt() else Color.WHITE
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
        val uri = contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: throw IllegalStateException("Could not create gallery entry")
        contentResolver.openOutputStream(uri)?.use { output -> file.inputStream().use { it.copyTo(output) } } ?: throw IllegalStateException("Could not write gallery image")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val done = ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }
            contentResolver.update(uri, done, null, null)
        }
        return uri
    }

    private fun decodePreviewBitmap(path: String): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, bounds)
        var sample = 1
        while (bounds.outWidth / sample > 2048 || bounds.outHeight / sample > 2048) sample *= 2
        return BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = sample; inPreferredConfig = Bitmap.Config.RGB_565 })
    }

    private fun decodeStampBitmap(path: String): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, bounds)
        var sample = 1
        while (bounds.outWidth / sample > 4096 || bounds.outHeight / sample > 4096) sample *= 2
        return BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = sample; inPreferredConfig = Bitmap.Config.ARGB_8888 })
    }

    override fun onResume() {
        super.onResume()
        sensorManager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)?.let { sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_UI) }
    }
    override fun onPause() { super.onPause(); sensorManager.unregisterListener(this) }
    override fun onSensorChanged(event: SensorEvent) {
        if (event.sensor.type == Sensor.TYPE_ROTATION_VECTOR) {
            val matrix = FloatArray(9)
            val orientation = FloatArray(3)
            SensorManager.getRotationMatrixFromVector(matrix, event.values)
            SensorManager.getOrientation(matrix, orientation)
            val degrees = (Math.toDegrees(orientation[0].toDouble()).toInt() + 360) % 360
            val directions = listOf("N", "NE", "E", "SE", "S", "SW", "W", "NW")
            compassHeading = "$degrees° ${directions[((degrees + 22) / 45) % 8]}"
        }
    }
    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}

    private fun stampTime() = SimpleDateFormat("dd MMM yyyy  •  HH:mm:ss z", Locale.getDefault()).format(Date())
    private fun text(value: String, size: Float, color: Int, bold: Boolean) = TextView(this).apply {
        text = value; textSize = size; setTextColor(color); if (bold) typeface = android.graphics.Typeface.DEFAULT_BOLD
    }
    private fun pill(value: String) = TextView(this).apply {
        text = value; textSize = 8f; gravity = Gravity.CENTER; setTextColor(0xFFE8DEFF.toInt())
        setPadding(dp(11), dp(8), dp(11), dp(8)); background = panel(0xFF30214F.toInt(), 30)
    }
    private fun panel(color: Int, radius: Int) = GradientDrawable().apply {
        setColor(color); cornerRadius = dp(radius).toFloat()
        if (radius > 0) setStroke(dp(1), 0x334D4A78)
    }
    private fun textButton(value: String, size: Float, click: () -> Unit) = TextView(this).apply {
        text = value; textSize = size; gravity = Gravity.CENTER; setTextColor(Color.WHITE)
        background = panel(0xFF20223B.toInt(), 18); setOnClickListener { click() }
    }
    private fun actionButton(value: String, color: Int, click: () -> Unit) = TextView(this).apply {
        text = value; textSize = 12f; gravity = Gravity.CENTER; setTextColor(Color.WHITE)
        typeface = android.graphics.Typeface.DEFAULT_BOLD; background = panel(color, 16)
        setOnClickListener { click() }
    }
    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    override fun onDestroy() { super.onDestroy(); if (::cameraExecutor.isInitialized) cameraExecutor.shutdown(); if (::evidenceExecutor.isInitialized) evidenceExecutor.shutdown() }
}