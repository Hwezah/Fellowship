package com.fellowship.app

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Color
import android.os.Bundle
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

class CrashActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val report = intent.getStringExtra("crash_report") ?: "No crash details."

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.BLACK)
            setPadding(36, 96, 36, 48)
        }
        val title = TextView(this).apply {
            text = "Fellowship Crash Log"
            setTextColor(Color.parseColor("#FF4B6E"))
            textSize = 20f
            setPadding(0, 0, 0, 20)
        }
        val copyBtn = Button(this).apply {
            text = "Copy Crash Log"
            setOnClickListener {
                val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText("fellowship_crash", report))
                Toast.makeText(this@CrashActivity, "Copied!", Toast.LENGTH_SHORT).show()
            }
        }
        val scroll = ScrollView(this)
        val body = TextView(this).apply {
            text = report
            setTextColor(Color.WHITE)
            textSize = 12f
            setPadding(0, 24, 0, 24)
            setTextIsSelectable(true)
        }
        scroll.addView(body)
        root.addView(title)
        root.addView(copyBtn)
        root.addView(scroll)
        setContentView(root)
    }
}
