package com.sitepix.hse

import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.widget.*
import androidx.appcompat.app.AppCompatActivity

class ProjectsActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(22, 24, 22, 24); setBackgroundColor(0xFF080D18.toInt()) }
        root.addView(title("PROJECTS"))
        val name = field("Project / site name")
        val client = field("Company or client")
        val location = field("Site location")
        root.addView(name); root.addView(client); root.addView(location)
        root.addView(button("SAVE PROJECT") {
            if (name.text.isBlank()) { name.error = "Enter a project name"; return@button }
            SitepixStore.addProject(this, name.text.toString(), client.text.toString(), location.text.toString())
            name.text.clear(); client.text.clear(); location.text.clear()
            refresh(root)
            Toast.makeText(this, "Project saved on this device.", Toast.LENGTH_SHORT).show()
        })
        root.addView(title("SAVED PROJECTS"))
        refresh(root)
        setContentView(root)
    }

    private fun refresh(root: LinearLayout) {
        val old = root.findViewWithTag<LinearLayout>("project_list")
        if (old != null) root.removeView(old)
        val list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; tag = "project_list" }
        val data = SitepixStore.projects(this)
        if (data.length() == 0) list.addView(note("No projects yet. Add the first site above."))
        for (i in data.length() - 1 downTo 0) {
            val p = data.getJSONObject(i)
            list.addView(note(p.optString("name") + "\n" + p.optString("client") + " • " + p.optString("location") + "\n" + p.optString("created")))
        }
        root.addView(list)
    }

    private fun title(s: String) = TextView(this).apply { text=s; textSize=19f; setTextColor(Color.WHITE); setTypeface(null, 1); setPadding(0, 10, 0, 14) }
    private fun field(h: String) = EditText(this).apply { hint=h; setHintTextColor(0xFF8795AA.toInt()); setTextColor(Color.WHITE); textSize=14f; setSingleLine(); setPadding(14, 12, 14, 12); setBackgroundColor(0xFF17243A.toInt()) }
    private fun note(s: String) = TextView(this).apply { text=s; textSize=13f; setTextColor(0xFFD5DFEF.toInt()); setPadding(14, 14, 14, 14); setBackgroundColor(0xFF111C30.toInt()); layoutParams=LinearLayout.LayoutParams(-1,-2).apply { bottomMargin=10 } }
    private fun button(s: String, f: () -> Unit) = TextView(this).apply { text=s; gravity=Gravity.CENTER; setTextColor(Color.WHITE); setPadding(12,16,12,16); setBackgroundColor(0xFF2563EB.toInt()); setOnClickListener { f() } }
}
