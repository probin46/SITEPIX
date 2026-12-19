package com.sitepix.hse

import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.widget.*
import androidx.appcompat.app.AppCompatActivity

class SafetyAssistantActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL;setPadding(20,24,20,24);setBackgroundColor(0xFF080D18.toInt()) }
        root.addView(TextView(this).apply { text="SAFETY ASSISTANT";textSize=20f;setTextColor(Color.WHITE);setTypeface(null,1) })
        root.addView(TextView(this).apply { text="Enter what you actually observed. SITEPIX will prepare a draft for the inspector to review.";textSize=13f;setTextColor(0xFFB7C4D8.toInt());setPadding(0,8,0,14) })
        val input=EditText(this).apply { hint="Describe the site condition, task or equipment…";setHintTextColor(0xFF8795AA.toInt());setTextColor(Color.WHITE);minLines=4;gravity=Gravity.TOP;setPadding(14,12,14,12);setBackgroundColor(0xFF17243A.toInt()) }
        root.addView(input)
        val output=TextView(this).apply { setTextColor(0xFFD5DFEF.toInt());textSize=14f;setPadding(14,14,14,14);setBackgroundColor(0xFF111C30.toInt()) }
        root.addView(TextView(this).apply { text="DRAFT";textSize=12f;setTextColor(0xFF60A5FA.toInt());setPadding(0,16,0,8) })
        root.addView(output)
        root.addView(TextView(this).apply {
            text="CREATE SAFETY DRAFT";gravity=Gravity.CENTER;setTextColor(Color.WHITE);setPadding(12,16,12,16);setBackgroundColor(0xFF2563EB.toInt())
            setOnClickListener {
                val observation=input.text.toString().trim()
                if(observation.isEmpty()){input.error="Describe what you observed";return@setOnClickListener}
                output.text="OBSERVATION\n$observation\n\nINSPECTOR CHECKS\n• Confirm the exact location and people/equipment involved.\n• Check the applicable site procedure and risk assessment.\n• Record the actual risk and who may be exposed.\n\nPOSSIBLE CORRECTIVE ACTION\nAssess the condition, apply the relevant approved control measures, brief affected workers and verify the control before work continues.\n\nThis is a draft only. Verify all details on site before issuing."
            }
        },LinearLayout.LayoutParams(-1,-2).apply { topMargin=16 })
        setContentView(root)
    }
}
