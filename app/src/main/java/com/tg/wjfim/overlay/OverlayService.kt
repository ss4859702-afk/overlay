package com.tg.wjfim.overlay

import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.RadialGradient
import android.graphics.Shader
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.TextView
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

data class Particle(
    var x: Float,
    var y: Float,
    var speed: Float,
    var drift: Float,
    var size: Float
)

class OverlayService : Service() {

    private lateinit var wm: WindowManager
    private val handler = Handler(Looper.getMainLooper())
    private var effectView: EffectView? = null
    private var bubble: View? = null

    private var sunShader: Shader? = null
    private var sunShaderKey: Int = 0
    private var sunAngle: Float = 0f

    private val tick = object : Runnable {
        override fun run() {
            sunAngle = (sunAngle + 0.02f) % (Math.PI.toFloat() * 2f)
            effectView?.invalidate()
            handler.postDelayed(this, 16L)
        }
    }

    override fun onCreate() {
        super.onCreate()
        wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager

        val overlayType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            overlayType,
            flags,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
        }

        val view = EffectView(this)
        effectView = view

        try {
            wm.addView(view, params)
        } catch (_: Exception) {
        }

        createBubble(overlayType)
        handler.post(tick)
    }

    private fun createBubble(overlayType: Int) {
        val bubbleView = TextView(this).apply {
            text = "OV"
            setTextColor(Color.WHITE)
            textSize = 12f
            gravity = Gravity.CENTER
            setBackgroundColor(Color.argb(150, 30, 30, 30))
        }

        val bParams = WindowManager.LayoutParams(
            dp(42),
            dp(42),
            overlayType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = dp(16)
            y = dp(120)
        }

        try {
            wm.addView(bubbleView, bParams)
            bubble = bubbleView
        } catch (_: Exception) {
        }
    }

    override fun onDestroy() {
        handler.removeCallbacks(tick)
        try {
            effectView?.let { wm.removeView(it) }
        } catch (_: Exception) {
        }
        try {
            bubble?.let { wm.removeView(it) }
        } catch (_: Exception) {
        }
        effectView = null
        bubble = null
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    private inner class EffectView(ctx: Context) : View(ctx) {
        private val prefs = ctx.getSharedPreferences("overlay_settings", Context.MODE_PRIVATE)
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val drops = ArrayList<Particle>()
        private var lastW = 0
        private var lastH = 0

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val w = width
            val h = height
            if (w <= 0 || h <= 0) return

            if (lastW != w || lastH != h || drops.isEmpty()) {
                lastW = w
                lastH = h
                drops.clear()
                repeat(160) {
                    drops.add(
                        Particle(
                            x = Random.nextFloat() * w,
                            y = Random.nextFloat() * h,
                            speed = 4f + Random.nextFloat() * 9f,
                            drift = -1f + Random.nextFloat() * 2f,
                            size = 1f + Random.nextFloat() * 3f
                        )
                    )
                }
            }

            drawSun(canvas, w, h)
            drawWeather(canvas, w, h)
            drawCrosshair(canvas, w, h)
        }

        private fun drawSun(canvas: Canvas, w: Int, h: Int) {
            if (!prefs.getBoolean("sun_enabled", false)) return

            val cx = w * 0.8f + cos(sunAngle) * dp(18)
            val cy = h * 0.2f + sin(sunAngle) * dp(12)
            val radius = dp(90).toFloat()
            val key = (w shl 16) xor h

            if (sunShader == null || sunShaderKey != key) {
                sunShaderKey = key
                sunShader = RadialGradient(
                    cx,
                    cy,
                    radius,
                    Color.argb(110, 255, 220, 120),
                    Color.TRANSPARENT,
                    Shader.TileMode.CLAMP
                )
            }

            paint.style = Paint.Style.FILL
            paint.shader = sunShader
            canvas.drawCircle(cx, cy, radius, paint)
            paint.shader = null
        }

        private fun drawWeather(canvas: Canvas, w: Int, h: Int) {
            if (!prefs.getBoolean("weather_enabled", false)) return

            paint.style = Paint.Style.FILL
            paint.color = Color.argb(120, 180, 220, 255)

            for (p in drops) {
                p.x += p.drift
                p.y += p.speed
                if (p.y > h) {
                    p.y = -p.size
                    p.x = Random.nextFloat() * w
                }
                if (p.x < 0f) p.x = w.toFloat()
                if (p.x > w) p.x = 0f
                canvas.drawCircle(p.x, p.y, p.size, paint)
            }
        }

        private fun drawCrosshair(canvas: Canvas, w: Int, h: Int) {
            val cx = w / 2f
            val cy = h / 2f
            val gap = dp(6).toFloat()
            val len = dp(14).toFloat()

            paint.style = Paint.Style.STROKE
            paint.strokeWidth = dp(2).toFloat().coerceAtLeast(2f)
            paint.color = Color.argb(220, 0, 255, 140)

            canvas.drawCircle(cx, cy,
                              
