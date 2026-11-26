package com.tg.wjfim.overlay

import android.app.*
import android.content.Context
import android.content.Intent
import android.graphics.*
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.view.*
import android.widget.TextView
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

class OverlayService : Service() {
    private lateinit var wm: WindowManager
    private var effectView: EffectView? = null
    private var bubble: TextView? = null
    private val handler = Handler(Looper.getMainLooper())
    private val tick = object : Runnable {
        override fun run() {
            effectView?.invalidate()
            handler.postDelayed(this, 33)
        }
    }

    override fun onCreate() {
        super.onCreate()
        startForegroundNotice()
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        addEffectLayer()
        addBubble()
        handler.post(tick)
    }

    private fun startForegroundNotice() {
        val channelId = "tg_overlay_channel"
        if (Build.VERSION.SDK_INT >= 26) {
            val channel = NotificationChannel(channelId, "TG overlay", NotificationManager.IMPORTANCE_LOW)
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
        val notification = Notification.Builder(this, channelId)
            .setContentTitle("TG:@WjfIm працює")
            .setContentText("Візуальний шар активний. Натисни «Вимкнути» в застосунку, щоб зупинити.")
            .setSmallIcon(android.R.drawable.ic_menu_view)
            .setOngoing(true)
            .build()
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(7, notification, android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(7, notification)
        }
    }

    private fun overlayParams(): WindowManager.LayoutParams {
        val type = if (Build.VERSION.SDK_INT >= 26)
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        else WindowManager.LayoutParams.TYPE_PHONE
        return WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            type,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply { gravity = Gravity.TOP or Gravity.START }
    }

    private fun addEffectLayer() {
        effectView = EffectView(this)
        wm.addView(effectView, overlayParams())
    }

    private fun addBubble() {
        val type = if (Build.VERSION.SDK_INT >= 26)
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        else WindowManager.LayoutParams.TYPE_PHONE
        val params = WindowManager.LayoutParams(
            dp(48), dp(48), type,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = dp(12); y = dp(120)
        }
        bubble = TextView(this).apply {
            text = "W"
            textSize = 19f
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            setBackgroundColor(Color.rgb(180, 25, 40))
            setOnClickListener {
                val launch = packageManager.getLaunchIntentForPackage(packageName)
                launch?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                if (launch != null) startActivity(launch)
            }
            setOnTouchListener(object : View.OnTouchListener {
                var downX = 0f; var downY = 0f; var startX = 0; var startY = 0
                override fun onTouch(v: View, e: MotionEvent): Boolean {
                    when (e.action) {
                        MotionEvent.ACTION_DOWN -> {
                            downX = e.rawX; downY = e.rawY; startX = params.x; startY = params.y
                            return true
                        }
                        MotionEvent.ACTION_MOVE -> {
                            params.x = startX + (e.rawX - downX).toInt()
                            params.y = startY + (e.rawY - downY).toInt()
                            wm.updateViewLayout(v, params)
                            return true
                        }
                        MotionEvent.ACTION_UP -> {
                            if (kotlin.math.abs(e.rawX - downX) < dp(8) && kotlin.math.abs(e.rawY - downY) < dp(8)) v.performClick()
                            return true
                        }
                    }
                    return false
                }
            })
        }
        wm.addView(bubble, params)
    }

    override fun onDestroy() {
        handler.removeCallbacks(tick)
        try { effectView?.let { wm.removeView(it) } } catch (_: Exception) {}
        try { bubble?.let { wm.removeView(it) } } catch (_: Exception) {}
        effectView = null; bubble = null
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    inner class EffectView(ctx: Context) : View(ctx) {
        private val prefs = getSharedPreferences("overlay_settings", MODE_PRIVATE)
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val drops = ArrayList<Particle>()
        private var lastW = 0
        private var lastH = 0

        data class Particle(var x: Float, var y: Float, var speed: Float, var drift: Float, var size: Float)

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            if (width <= 0 || height <= 0) return
            if (lastW != width || lastH != height || drops.isEmpty()) {
                lastW = width; lastH = height
                drops.clear()
                repeat(160) {
                    drops.add(Particle(Random.nextFloat() * width, Random.nextFloat() * height,
                        4f + Random.nextFloat() * 9f, -1f + Random.nextFloat() * 2f,
                        1f + Random.nextFloat() * 3f))
                }
            }
            drawWeather(canvas)
            drawCrosshair(canvas)
        }

        private var sunShader: Shader? = null
        private var sunShaderKey = 0
        private var sunAngle = 0f

        private fun drawWeather(canvas: Canvas) {
            val weather = prefs.getString("weather", "Вимкнено") ?: "Вимкнено"
            if (weather == "Вимкнено") return
            val intensity = prefs.getInt("intensity", 50).coerceIn(0, 100)
            if (weather == "Сонце") {
                drawSun(canvas, intensity)
                return
            }
            val count = (drops.size * intensity / 100).coerceAtLeast(0)
            for (i in 0 until count) {
                val p = drops[i]
                if (weather == "Дощ") {
                    paint.style = Paint.Style.STROKE
                    paint.color = Color.argb(135, 185, 215, 255)
                    paint.strokeWidth = p.size.coerceAtLeast(1f)
                    canvas.drawLine(p.x, p.y, p.x - 5f, p.y + 16f, paint)
                    p.y += p.speed * 2.4f
                    p.x += p.drift
                } else {
                    paint.style = Paint.Style.FILL
                    paint.color = Color.argb(190, 255, 255, 255)
                    canvas.drawCircle(p.x, p.y, p.size + 1f, paint)
                    p.y += p.speed * 0.55f
                    p.x += sin((p.y / 28f).toDouble()).toFloat() * 1.3f
                }
                if (p.y > height + 20) { p.y = -20f; p.x = Random.nextFloat() * width }
                if (p.x < -20) p.x = width + 20f
                if (p.x > width + 20) p.x = -20f
            }
            paint.style = Paint.Style.STROKE
        }

        private fun drawSun(canvas: Canvas, intensity: Int) {
            if (intensity == 0) return
            val a = intensity / 100f
            val cx = width * 0.88f
            val cy = height * 0.10f
            val radius = width * 0.75f
            val key = width * 31 + height
            if (sunShader == null || sunShaderKey != key) {
                sunShader = RadialGradient(
                    cx, cy, radius,
                    intArrayOf(
                        Color.argb(235, 255, 244, 170),
                        Color.argb(110, 255, 200, 70),
                        Color.argb(0, 255, 180, 40)
                    ),
                    floatArrayOf(0f, 0.3f, 1f),
                    Shader.TileMode.CLAMP
                )
                sunShaderKey = key
            }
            // легке тепле забарвлення всього екрана
            canvas.drawColor(Color.argb((a * 40).toInt(), 255, 190, 60))
            // сяйво сонця
            paint.style = Paint.Style.FILL
            paint.shader = sunShader
            paint.alpha = (a * 255).toInt().coerceIn(0, 255)
            canvas.drawCircle(cx, cy, radius, paint)
            paint.shader = null
            // промені, що повільно обертаються
            sunAngle = (sunAngle + 0.15f) % 360f
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 5f
            paint.color = Color.argb((a * 90).toInt(), 255, 235, 150)
            val rays = 14
            for (i in 0 until rays) {
                val ang = Math.toRadians(sunAngle + i * (360.0 / rays))
                val c = cos(ang).toFloat()
                val s = sin(ang).toFloat()
                canvas.drawLine(
                    cx + c * radius * 0.12f, cy + s * radius * 0.12f,
                    cx + c * radius * 0.70f, cy + s * radius * 0.70f, paint
                )
            }
        }

        private fun drawCrosshair(canvas: Canvas) {
            val ring = prefs.getBoolean("ring", true)
            val dot = prefs.getBoolean("dot", false)
            val outline = prefs.getBoolean("outline", true)
            val glow = prefs.getBoolean("glow", false)
            val lines = prefs.getBoolean("lines", false)
            val size = prefs.getInt("size", 22).toFloat()
            val thick = prefs.getInt("thick", 2).toFloat()
            val alpha = (prefs.getInt("opacity", 90) * 2.55f).toInt().coerceIn(0, 255)
            val hue = prefs.getInt("hue", 0).toFloat()
            val color = Color.HSVToColor(floatArrayOf(hue, 1f, 1f))
            val cx = width / 2f
            val cy = height / 2f
            val shape = prefs.getString("shape", "Коло") ?: "Коло"

            if (glow) {
                paint.color = Color.argb(alpha / 3, Color.red(color), Color.green(color), Color.blue(color))
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = thick * 4f
                canvas.drawCircle(cx, cy, size, paint)
            }
            paint.color = Color.argb(alpha, Color.red(color), Color.green(color), Color.blue(color))
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = thick
            if (ring) {
                if (shape == "Коло") canvas.drawCircle(cx, cy, size, paint)
                else if (shape == "Квадрат") canvas.drawRect(cx-size, cy-size, cx+size, cy+size, paint)
                else canvas.drawRect(cx-size, cy-size, cx+size, cy+size, paint)
            }
            if (outline && ring) {
                paint.color = Color.argb(alpha / 2, 0, 0, 0)
                paint.strokeWidth = thick + 2f
                if (shape == "Коло") canvas.drawCircle(cx, cy, size, paint)
                else canvas.drawRect(cx-size, cy-size, cx+size, cy+size, paint)
                paint.color = Color.argb(alpha, Color.red(color), Color.green(color), Color.blue(color))
                paint.strokeWidth = thick
                if (shape == "Коло") canvas.drawCircle(cx, cy, size, paint)
                else canvas.drawRect(cx-size, cy-size, cx+size, cy+size, paint)
            }
            if (lines) {
                paint.strokeWidth = thick
                canvas.drawLine(cx-size-10, cy, cx-size/2, cy, paint)
                canvas.drawLine(cx+size/2, cy, cx+size+10, cy, paint)
                canvas.drawLine(cx, cy-size-10, cx, cy-size/2, paint)
                canvas.drawLine(cx, cy+size/2, cx, cy+size+10, paint)
            }
            if (dot) {
                paint.style = Paint.Style.FILL
                canvas.drawCircle(cx, cy, (thick + 1f), paint)
            }
            paint.style = Paint.Style.STROKE
        }
    }
}
