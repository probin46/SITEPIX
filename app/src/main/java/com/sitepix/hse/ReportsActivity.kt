package com.sitepix.hse

import android.content.ContentValues
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import java.io.File
import java.io.FileOutputStream

class ReportsActivity : AppCompatActivity() {
    private var latestReport: Uri? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL;setPadding(22,24,22,24);setBackgroundColor(0xFF080A18.toInt()) }
        root.addView(label("HSE REPORTS",22f,Color.WHITE,true))
        root.addView(label("Generate a PDF from the inspection records saved on this device.",13f,0xFFD0D3EA.toInt(),false))
        root.addView(label("Records: ${SitepixStore.inspections(this).length()}",15f,0xFFBBA8FF.toInt(),true))
        root.addView(button("GENERATE PDF REPORT") {
            try {
                latestReport=generateReport()
                Toast.makeText(this,"PDF report saved in Downloads/SITEPIX/Reports.",Toast.LENGTH_LONG).show()
            } catch(e:Exception) {
                Toast.makeText(this,"Could not create report: ${e.localizedMessage}",Toast.LENGTH_LONG).show()
            }
        })
        root.addView(button("SHARE LATEST REPORT") {
            val uri=latestReport
            if(uri==null) Toast.makeText(this,"Generate a report first.",Toast.LENGTH_SHORT).show()
            else {
                val send=Intent(Intent.ACTION_SEND).apply { type="application/pdf";putExtra(Intent.EXTRA_STREAM,uri);addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION) }
                startActivity(Intent.createChooser(send,"Share SITEPIX report"))
            }
        })
        root.addView(label("REPORT CONTENT",14f,0xFFBBA8FF.toInt(),true))
        root.addView(label("• Report title and generation date\n• Project and inspection details\n• Hazard category and severity\n• Observation and corrective action\n• Open status for follow-up",13f,0xFFE2E3F2.toInt(),false))
        setContentView(root)
    }

    private fun generateReport(): Uri {
        val pdf=PdfDocument()
        val inspections=SitepixStore.inspections(this)
        val projects=SitepixStore.projects(this)
        val paint=Paint(Paint.ANTI_ALIAS_FLAG).apply { color=Color.BLACK;textSize=11f }
        val heading=Paint(Paint.ANTI_ALIAS_FLAG).apply { color=Color.rgb(25,75,140);textSize=18f;typeface=android.graphics.Typeface.create("sans-serif",android.graphics.Typeface.BOLD) }
        var pageNumber=1
        var page=pdf.startPage(PdfDocument.PageInfo.Builder(595,842,pageNumber).create())
        var canvas=page.canvas
        var y=54f
        canvas.drawText("SITEPIX - HSE INSPECTION REPORT",40f,y,heading);y+=28
        canvas.drawText("Generated: ${SitepixStore.now()}",40f,y,paint);y+=22
        canvas.drawText("Projects recorded: ${projects.length()}   |   Inspections: ${inspections.length()}",40f,y,paint);y+=28
        fun line(value:String) {
            val parts=value.chunked(88)
            parts.forEach { part ->
                if(y>790) {
                    pdf.finishPage(page)
                    pageNumber++
                    page=pdf.startPage(PdfDocument.PageInfo.Builder(595,842,pageNumber).create())
                    canvas=page.canvas
                    y=48f
                }
                canvas.drawText(part,40f,y,paint)
                y+=17f
            }
        }
        if(inspections.length()==0) line("No inspection records have been added.")
        for(i in 0 until inspections.length()) {
            val item=inspections.getJSONObject(i)
            line("${i+1}. ${item.optString("severity")} - ${item.optString("category")} [${item.optString("status")}]")
            line("Project: ${item.optString("project")}")
            line("Date: ${item.optString("created")}")
            line("Observation: ${item.optString("observation")}")
            line("Corrective action: ${item.optString("correctiveAction")}")
            y+=10
        }
        pdf.finishPage(page)
        val name="SITEPIX_HSE_Report_${System.currentTimeMillis()}.pdf"
        val values=ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME,name)
            put(MediaStore.MediaColumns.MIME_TYPE,"application/pdf")
            if(Build.VERSION.SDK_INT>=Build.VERSION_CODES.Q) put(MediaStore.MediaColumns.RELATIVE_PATH,"Download/SITEPIX/Reports")
        }
        val uri=contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI,values) ?: throw IllegalStateException("Unable to create PDF file")
        contentResolver.openOutputStream(uri)?.use { pdf.writeTo(it) } ?: throw IllegalStateException("Unable to write PDF")
        pdf.close()
        return uri
    }

    private fun label(s:String,size:Float,color:Int,bold:Boolean)=TextView(this).apply { text=s;textSize=size;setTextColor(color);if(bold)setTypeface(null,1);setPadding(0,8,0,8) }
    private fun button(s:String,f:()->Unit)=TextView(this).apply { text=s;gravity=Gravity.CENTER;setTextColor(Color.WHITE);setPadding(12,16,12,16);setBackgroundColor(0xFF8B5CF6.toInt());setOnClickListener{f()};layoutParams=LinearLayout.LayoutParams(-1,-2).apply{bottomMargin=12} }
}
