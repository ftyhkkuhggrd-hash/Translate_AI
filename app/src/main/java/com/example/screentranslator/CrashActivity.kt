package com.example.screentranslator

import android.app.Activity
import android.os.Bundle
import android.widget.ScrollView
import android.widget.TextView

class CrashActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val tv = TextView(this).apply {
            text = "แอปล่ม รายละเอียด:\n\n" + intent.getStringExtra("trace")
            textSize = 11f
            setTextIsSelectable(true)
            setPadding(30, 90, 30, 30)
        }
        setContentView(ScrollView(this).apply { addView(tv) })
    }
}
