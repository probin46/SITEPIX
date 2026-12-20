package com.sitepix.hse

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat

class MainActivity : AppCompatActivity() {
    private val ink = 0xFF080A18.toInt()
    private val muted = 0xFFADB5D4.toInt()
    private val purple = 0xFF8B5CF6.toInt()
    private val blue = 0xFF2588FF.toInt()
    private val permissions = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        if (result[Manifest.permission.CAMERA] == true) go(CameraActivity::class.java)
        else Toast.makeText(this, "Camera permission is required.", Toast.LENGTH_LONG).show()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = ink
        window.navigationBarColor = ink
        setContentView(buildHome())
    }

    private fun buildHome(): ScrollView {
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(22), dp(20), dp(28))
            setBackgroundColor(ink)
        }
        val header = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val mark = TextView(this).apply {
            text = "◉"; textSize = 27f; gravity = Gravity.CENTER; setTextColor(Color.WHITE)
            background = gradient(intArrayOf(purple, blue), 18)
        }
        header.addView(mark, LinearLayout.LayoutParams(dp(48), dp(48)))
        val brand = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(12), 0, 0, 0) }
        brand.addView(label("SITEPIX", 23f, Color.WHITE, true))
        brand.addView(label("CAPTURE  •  INSPECT  •  PROTECT", 9f, 0xFFB9A8FF.toInt(), true))
        header.addView(brand, LinearLayout.LayoutParams(0, -2, 1f))
        header.addView(pill("HSE PRO"))
        content.addView(header)

        val hero = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(20), dp(20), dp(18))
            background = gradient(intArrayOf(0xFF38206E.toInt(), 0xFF123D76.toInt()), 26)
        }
        hero.addView(label("Hello, Inspector", 22f, Color.WHITE, true))
        hero.addView(label("Work safe. Stay compliant.", 13f, 0xFFE1D9FF.toInt(), false))
        hero.addView(label("Your field companion for clear evidence, safer sites and professional HSE reports.", 12f, 0xFFD4DDF7.toInt(), false).apply { setPadding(0, dp(8), 0, dp(14)) })
        hero.addView(actionButton("OPEN CAMERA   →", purple) { openCamera() })
        content.addView(hero, topMargin(22))

        content.addView(sectionTitle("QUICK ACCESS"), topMargin(24))
        val grid = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val row1 = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        row1.addView(tile("◎", "Camera", "Capture evidence", purple) { openCamera() }, weighted())
        row1.addView(tile("▣", "Projects", "Manage your sites", blue) { go(ProjectsActivity::class.java) }, weighted().apply { leftMargin = dp(10) })
        grid.addView(row1)
        val row2 = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        row2.addView(tile("✓", "Inspections", "Log site findings", 0xFF09B981.toInt()) { go(InspectionActivity::class.java) }, weighted().apply { topMargin = dp(10) })
        row2.addView(tile("▧", "Gallery", "Photo evidence", 0xFFE28B36.toInt()) { go(GalleryActivity::class.java) }, weighted().apply { leftMargin = dp(10); topMargin = dp(10) })
        grid.addView(row2)
        val row3 = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        row3.addView(tile("▤", "Reports", "PDF documents", 0xFF3988E8.toInt()) { go(ReportsActivity::class.java) }, weighted().apply { topMargin = dp(10) })
        row3.addView(tile("✦", "AI Assistant", "Safety writing help", 0xFF9A62E8.toInt()) { go(SafetyAssistantActivity::class.java) }, weighted().apply { leftMargin = dp(10); topMargin = dp(10) })
        grid.addView(row3)
        content.addView(grid)

        val status = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(15), dp(14), dp(15), dp(14)); background = rounded(0xFF171A31.toInt(), 20)
        }
        status.addView(label("✓", 24f, 0xFF46E6A1.toInt(), true), LinearLayout.LayoutParams(dp(36), dp(36)))
        val statusText = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(10), 0, 0, 0) }
        statusText.addView(label("Ready for the field", 14f, Color.WHITE, true))
        statusText.addView(label("Offline-first  •  Original evidence preserved", 10f, muted, false))
        status.addView(statusText)
        content.addView(status, topMargin(18))
        content.addView(label("SITEPIX  •  BUILT FOR SAFER WORKPLACES", 9f, 0xFF747D9F.toInt(), true).apply { gravity = Gravity.CENTER; setPadding(0, dp(24), 0, 0) })
        return ScrollView(this).apply { isFillViewport = true; addView(content) }
    }

    private fun tile(icon: String, title: String, subtitle: String, color: Int, click: () -> Unit): LinearLayout {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setPadding(dp(15), dp(15), dp(10), dp(14))
            background = rounded(0xFF171A31.toInt(), 22); setOnClickListener { click() }
        }
        val glyph = TextView(this).apply {
            text = icon; textSize = 25f; gravity = Gravity.CENTER; setTextColor(Color.WHITE); background = rounded(color, 14)
        }
        box.addView(glyph, LinearLayout.LayoutParams(dp(45), dp(45)))
        box.addView(label(title, 14f, Color.WHITE, true).apply { setPadding(0, dp(12), 0, dp(2)) })
        box.addView(label(subtitle, 10f, muted, false))
        return box
    }
    private fun actionButton(value: String, color: Int, click: () -> Unit) = TextView(this).apply {
        text = value; textSize = 14f; gravity = Gravity.CENTER; setTextColor(Color.WHITE); typeface = Typeface.DEFAULT_BOLD
        background = gradient(intArrayOf(color, blue), 16); setPadding(dp(12), dp(15), dp(12), dp(15)); setOnClickListener { click() }
    }
    private fun pill(value: String) = TextView(this).apply {
        text = value; textSize = 9f; setTextColor(0xFFE8DEFF.toInt()); typeface = Typeface.DEFAULT_BOLD
        setPadding(dp(12), dp(8), dp(12), dp(8)); background = rounded(0xFF292044.toInt(), 30)
    }
    private fun sectionTitle(value: String) = label(value, 11f, 0xFFBBA8FF.toInt(), true)
    private fun label(value: String, size: Float, color: Int, bold: Boolean) = TextView(this).apply {
        text = value; textSize = size; setTextColor(color); if (bold) typeface = Typeface.DEFAULT_BOLD
    }
    private fun rounded(color: Int, radius: Int) = GradientDrawable().apply { setColor(color); cornerRadius = dp(radius).toFloat() }
    private fun gradient(colors: IntArray, radius: Int) = GradientDrawable(GradientDrawable.Orientation.TL_BR, colors).apply { cornerRadius = dp(radius).toFloat() }
    private fun weighted() = LinearLayout.LayoutParams(0, -2, 1f)
    private fun topMargin(v: Int) = LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(v) }
    private fun go(c: Class<*>) = startActivity(Intent(this, c))
    private fun openCamera() {
        val needed = arrayOf(Manifest.permission.CAMERA, Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
            .filter { ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED }
        if (needed.isEmpty()) go(CameraActivity::class.java) else permissions.launch(needed.toTypedArray())
    }
    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
}
