package com.sitepix.hse

import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.widget.*
import androidx.appcompat.app.AppCompatActivity

class InspectionActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; setPadding(20,22,20,24); setBackgroundColor(0xFF080A18.toInt()) }
        root.addView(label("NEW HSE INSPECTION", 20f, Color.WHITE, true))
        val project = EditText(this).apply { hint="Project / site name"; setTextColor(Color.WHITE); setHintTextColor(0xFF969DBB.toInt()); setSingleLine(); setPadding(14,12,14,12); setBackgroundColor(0xFF191B34.toInt()) }
        root.addView(project)
        val category = Spinner(this).apply { adapter=ArrayAdapter(this@InspectionActivity, android.R.layout.simple_spinner_dropdown_item, listOf("Unsafe condition","Unsafe act","PPE","Fire safety","Work at height","Electrical safety","Housekeeping","Equipment defect","Environmental","Other")) }
        root.addView(category)
        val severity = Spinner(this).apply { adapter=ArrayAdapter(this@InspectionActivity, android.R.layout.simple_spinner_dropdown_item, listOf("Low","Medium","High","Critical")) }
        root.addView(severity)
        val observation = area("Describe the observed condition or hazard")
        val action = area("Recommended corrective action")
        root.addView(observation); root.addView(action)
        root.addView(button("SAVE INSPECTION") {
            if (observation.text.isBlank()) { observation.error="Add an observation"; return@button }
            SitepixStore.addInspection(this, project.text.toString(), category.selectedItem.toString(), severity.selectedItem.toString(), observation.text.toString(), action.text.toString())
            observation.text.clear(); action.text.clear()
            Toast.makeText(this, "Inspection saved offline.", Toast.LENGTH_LONG).show()
            refresh(root)
        })
        root.addView(label("RECENT INSPECTIONS", 14f, 0xFFBBA8FF.toInt(), true))
        refresh(root)
        setContentView(root)
    }

    private fun refresh(root: LinearLayout) {
        root.findViewWithTag<LinearLayout>("inspection_list")?.let { root.removeView(it) }
        val list=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; tag="inspection_list" }
        val all=SitepixStore.inspections(this)
        if (all.length()==0) list.addView(label("No inspection records yet.",13f,0xFFADB5D4.toInt(),false))
        for (i in all.length()-1 downTo 0) {
            val x=all.getJSONObject(i)
            list.addView(label("${x.optString("severity")} • ${x.optString("category")}\n${x.optString("observation")}\nAction: ${x.optString("correctiveAction")}\n${x.optString("project")} • ${x.optString("created")}",13f,0xFFE2E3F2.toInt(),false).apply { setPadding(12,12,12,12); setBackgroundColor(0xFF171A31.toInt()) })
        }
        root.addView(list)
    }
    private fun label(s:String,size:Float,color:Int,bold:Boolean)=TextView(this).apply { text=s;textSize=size;setTextColor(color);if(bold)setTypeface(null,1);setPadding(0,8,0,8) }
    private fun area(h:String)=EditText(this).apply { hint=h; setHintTextColor(0xFF969DBB.toInt());setTextColor(Color.WHITE);minLines=3;gravity=Gravity.TOP;setPadding(14,12,14,12);setBackgroundColor(0xFF191B34.toInt()) }
    private fun button(s:String,f:()->Unit)=TextView(this).apply { text=s;gravity=Gravity.CENTER;setTextColor(Color.WHITE);setPadding(12,16,12,16);setBackgroundColor(0xFF8B5CF6.toInt());setOnClickListener{f()} }
}
