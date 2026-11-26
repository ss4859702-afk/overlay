package com.tg.wjfim.overlay

import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PixelFormat
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.TextView

class OverlayService : Service() {

    private lateinit var wm: WindowManager
    private val handler = Handler(Looper.getMainLooper())
    private var crosshairView: CrosshairView? = null
    private var bubbleView: TextView? = null

    private val refreshTask = object : Runnable {
        override fun run() {
            crosshairView?.invalidate()
            handler.postDelayed(this, 32L)
        }
    }

    override fun onCreate() {
        super.onCreate()
        wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager

        val windowType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val view = CrosshairView(this)
        crosshairView = view

        val fullParams = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            windowType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
        }

        try {
            wm.addView(view, fullParams)
        } catch (_: Exception) {
        }

        addBubble(windowType)
        handler.post(refreshTask)
    }

    private fun addBubble(windowType: Int) {
        val b = TextView(this).apply {
            text = "OV"
            setTextColor(Color.WHITE)
            textSize = 12f
            gravity = Gravity.CENTER
            setBackgroundColor(Color.argb(170, 25, 25, 25))
        }

        val bParams = WindowManager.LayoutParams(
            dp(40),
            dp(40),
            windowType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = dp(16)
            y = dp(140)
        }

        try {
            wm.addView(b, bParams)
            bubbleView = b
        } catch (_: Exception) {
        }
    }

    override fun onDestroy() {
        handler.removeCallbacks(refreshTask)
        try {
            crosshairView?.let { wm.removeView(it) }
        } catch (_: Exception) {
        }
        try {
            bubbleView?.let { wm.removeView(it) }
        } catch (_: Exception) {
        }
        crosshairView = null
        
