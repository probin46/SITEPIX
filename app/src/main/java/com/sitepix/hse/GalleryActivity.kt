package com.sitepix.hse

import android.graphics.Color
import android.os.Bundle
import android.provider.MediaStore
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity

class GalleryActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL;setPadding(20,24,20,24);setBackgroundColor(0xFF080D18.toInt()) }
        root.addView(TextView(this).apply { text="EVIDENCE GALLERY";textSize=20f;setTextColor(Color.WHITE);setTypeface(null,1) })
        root.addView(TextView(this).apply { text="Original photos and geo-stamped copies are saved in your phone gallery.";textSize=13f;setTextColor(0xFF9EACC2.toInt());setPadding(0,8,0,16) })
        val cursor=contentResolver.query(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, arrayOf(MediaStore.Images.Media.DISPLAY_NAME,MediaStore.Images.Media.RELATIVE_PATH,MediaStore.Images.Media.DATE_ADDED), null,null, "${MediaStore.Images.Media.DATE_ADDED} DESC")
        var count=0
        cursor?.use {
            val n=it.getColumnIndexOrThrow(MediaStore.Images.Media.DISPLAY_NAME)
            val p=it.getColumnIndexOrThrow(MediaStore.Images.Media.RELATIVE_PATH)
            while(it.moveToNext()) {
                val path=it.getString(p) ?: ""
                if(path.contains("SITEPIX",true)) {
                    count++
                    root.addView(TextView(this).apply { text="${it.getString(n)}\n$path";textSize=12f;setTextColor(0xFFD5DFEF.toInt());setPadding(12,12,12,12);setBackgroundColor(0xFF111C30.toInt()) },LinearLayout.LayoutParams(-1,-2).apply { bottomMargin=8 })
                }
            }
        }
        if(count==0) root.addView(TextView(this).apply { text="No SITEPIX photos found yet.";setTextColor(0xFFB7C4D8.toInt());setPadding(0,20,0,0) })
        setContentView(root)
    }
}
