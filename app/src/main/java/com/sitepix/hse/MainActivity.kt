package com.sitepix.hse

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat

class MainActivity : AppCompatActivity() {
    private val permissions = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        if (result[Manifest.permission.CAMERA] == true) startActivity(Intent(this, CameraActivity::class.java))
        else Toast.makeText(this, "Camera permission is required.", Toast.LENGTH_LONG).show()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.rgb(8, 13, 24)
        window.navigationBarColor = Color.rgb(8, 13, 24)
        setContentView(home())
    }

    private fun home(): LinearLayout {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(24), dp(20), dp(28))
            setBackgroundColor(0xFF080D18.toInt())
        }
        root.addView(text("SITEPIX", 30f, Color.WHITE, true))
        root.addView(text("PROFESSIONAL HSE CAMERA", 11f, 0xFF60A5FA.toInt(), true))
        val hero = panel()
        hero.addView(text("Capture site evidence.", 22f, Color.WHITE, true))
        hero.addView(text("Evidence-first photography, inspections and reports. Works offline on this device.", 13f, 0xFFB7C4D8.toInt(), false))
        hero.addView(button("OPEN CAMERA") { openCamera() }, LinearLayout.LayoutParams(-1, dp(52)).apply { topMargin = dp(16) })
        root.addView(hero, marginTop(20))
        root.addView(text("HSE WORKSPACE", 12f, 0xFF60A5FA.toInt(), true).apply { setPadding(0, dp(24), 0, dp(10)) })
        val items = listOf(
            Triple("Projects", "Create and manage site projects", ProjectsActivity::class.java),
            Triple("Inspections", "Log hazards, severity and corrective actions", InspectionActivity::class.java),
            Triple("Evidence gallery", "Browse saved original and stamped photos", GalleryActivity::class.java),
            Triple("Reports", "Generate and share PDF inspection reports", ReportsActivity::class.java),
            Triple("Safety assistant", "Draft hazard notes for inspector review", SafetyAssistantActivity::class.java)
        )
        items.forEach { (title, subtitle, target) ->
            val card = panel()
            card.addView(text(title, 16f, Color.WHITE, true))
            card.addView(text(subtitle, 12f, 0xFF9EACC2.toInt(), false))
            card.setOnClickListener { startActivity(Intent(this, target)) }
            root.addView(card, marginBottom(10))
        }
        root.addView(text("OFFLINE-FIRST  •  ORIGINAL EVIDENCE PRESERVED", 10f, 0xFF71829D.toInt(), true).apply {
            gravity = Gravity.CENTER
            setPadding(0, dp(12), 0, 0)
        })
        return root
    }

    private fun openCamera() {
        val needed = arrayOf(Manifest.permission.CAMERA, Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
            .filter { ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED }
        if (needed.isEmpty()) startActivity(Intent(this, CameraActivity::class.java))
        else permissions.launch(needed.toTypedArray())
    }

    private fun panel() = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(16), dp(14), dp(16), dp(14))
        setBackgroundColor(0xFF111C30.toInt())
    }

    private fun button(value: String, click: () -> Unit) = TextView(this).apply {
        text = value
        textSize = 14f
        gravity = Gravity.CENTER
        setTextColor(Color.WHITE)
        setBackgroundColor(0xFF2563EB.toInt())
        setOnClickListener { click() }
    }

    private fun text(value: String, size: Float, color: Int, bold: Boolean) = TextView(this).apply {
        text = value
        textSize = size
        setTextColor(color)
        if (bold) setTypeface(typeface, android.graphics.Typeface.BOLD)
        setPadding(0, dp(3), 0, dp(3))
    }

    private fun marginTop(value: Int) = LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(value) }
    private fun marginBottom(value: Int) = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(value) }
    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()
}
