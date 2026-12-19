package com.sitepix.hse

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat

class MainActivity : AppCompatActivity() {
    private val permissions = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        val cameraGranted = result[Manifest.permission.CAMERA] == true
        if (cameraGranted) Toast.makeText(this, "Camera permission granted. Camera module is next.", Toast.LENGTH_SHORT).show()
        else Toast.makeText(this, "Camera permission is needed to capture evidence.", Toast.LENGTH_LONG).show()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = android.graphics.Color.rgb(8, 13, 24)
        window.navigationBarColor = android.graphics.Color.rgb(8, 13, 24)
        setContentView(buildHome())
    }

    private fun buildHome(): View {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(22), dp(24), dp(22), dp(24))
            setBackgroundColor(android.graphics.Color.rgb(8, 13, 24))
        }
        root.addView(label("SITEPIX", 30f, 0xFFFFFFFF.toInt(), true))
        root.addView(label("PROFESSIONAL HSE CAMERA", 11f, 0xFF60A5FA.toInt(), true))
        val hero = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(20), dp(18), dp(20))
            setBackgroundColor(0xFF111C30.toInt())
        }
        hero.addView(label("Capture site evidence.", 23f, 0xFFFFFFFF.toInt(), true))
        hero.addView(label("Photos, location stamps and inspection records — organised in one place.", 14f, 0xFFB7C4D8.toInt(), false))
        val camera = action("OPEN CAMERA", true) { requestCamera() }
        hero.addView(camera, LinearLayout.LayoutParams(-1, dp(54)).apply { topMargin = dp(18) })
        root.addView(hero, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(24) })
        root.addView(label("WORKSPACE", 12f, 0xFF60A5FA.toInt(), true).apply { setPadding(0, dp(26), 0, dp(10)) })
        val actions = listOf(
            "Projects" to "Create and organise site projects",
            "Inspections" to "Record hazards and corrective actions",
            "Evidence gallery" to "Original and stamped photo records",
            "Reports" to "Prepare inspection report PDFs",
            "Safety assistant" to "Draft observations for your review"
        )
        actions.forEach { (title, subtitle) ->
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(16), dp(14), dp(16), dp(14))
                setBackgroundColor(0xFF111C30.toInt())
                addView(label(title, 16f, 0xFFFFFFFF.toInt(), true))
                addView(label(subtitle, 12f, 0xFF9EACC2.toInt(), false))
                setOnClickListener { Toast.makeText(this@MainActivity, "$title module is being built.", Toast.LENGTH_SHORT).show() }
            }
            root.addView(card, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(10) })
        }
        root.addView(label("OFFLINE READY  •  EVIDENCE-FIRST WORKFLOW", 10f, 0xFF71829D.toInt(), true).apply {
            gravity = Gravity.CENTER
            setPadding(0, dp(14), 0, 0)
        })
        return root
    }

    private fun action(text: String, primary: Boolean, click: () -> Unit) = TextView(this).apply {
        this.text = text
        textSize = 14f
        gravity = Gravity.CENTER
        setTextColor(if (primary) 0xFFFFFFFF.toInt() else 0xFF60A5FA.toInt())
        setBackgroundColor(if (primary) 0xFF2563EB.toInt() else 0xFF17243A.toInt())
        setOnClickListener { click() }
    }

    private fun label(text: String, size: Float, color: Int, bold: Boolean) = TextView(this).apply {
        this.text = text
        textSize = size
        setTextColor(color)
        if (bold) setTypeface(typeface, android.graphics.Typeface.BOLD)
        setPadding(0, dp(3), 0, dp(3))
    }

    private fun requestCamera() {
        val needed = arrayOf(Manifest.permission.CAMERA, Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
            .filter { ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED }
        if (needed.isEmpty()) Toast.makeText(this, "Permissions ready.", Toast.LENGTH_SHORT).show()
        else permissions.launch(needed.toTypedArray())
    }

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()
}
