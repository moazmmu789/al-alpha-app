package com.alphaxk.bot

import android.animation.AnimatorSet
import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.app.Service
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.animation.AccelerateDecelerateInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.Toast

class FloatingBubbleService : Service() {
    private var windowManager: WindowManager? = null
    private var floatingView: FrameLayout? = null
    private var coreCircle: FrameLayout? = null
    private var outerWave1: View? = null
    private var outerWave2: View? = null
    private var waveAnimatorSet: AnimatorSet? = null

    companion object {
        private var instance: FloatingBubbleService? = null
        fun setListeningState(listening: Boolean) {
            instance?.updateVisualState(listening)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        instance = this
        try {
            windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
            val density = resources.displayMetrics.density
            val containerSize = (105 * density).toInt()
            val coreSize = (68 * density).toInt()

            floatingView = FrameLayout(this)

            // موجة الطاقة الخارجية 1
            outerWave1 = View(this).apply {
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(Color.parseColor("#3300E5FF"))
                }
                layoutParams = FrameLayout.LayoutParams(coreSize, coreSize, Gravity.CENTER)
            }

            // موجة الطاقة الخارجية 2
            outerWave2 = View(this).apply {
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(Color.parseColor("#228B5CF6"))
                }
                layoutParams = FrameLayout.LayoutParams(coreSize, coreSize, Gravity.CENTER)
            }

            // الدائرة الرئيسية للميكروفون بتدرج لوني نيون
            coreCircle = FrameLayout(this).apply {
                background = GradientDrawable(
                    GradientDrawable.Orientation.TL_BR,
                    intArrayOf(Color.parseColor("#0F172A"), Color.parseColor("#1E1B4B"))
                ).apply {
                    shape = GradientDrawable.OVAL
                    setStroke((2.5f * density).toInt(), Color.parseColor("#00E5FF"))
                }
                elevation = 12 * density
                layoutParams = FrameLayout.LayoutParams(coreSize, coreSize, Gravity.CENTER)

                val micIcon = ImageView(this@FloatingBubbleService).apply {
                    setImageResource(android.R.drawable.ic_btn_speak_now)
                    setColorFilter(Color.parseColor("#00E5FF"))
                    val pad = (16 * density).toInt()
                    setPadding(pad, pad, pad, pad)
                }
                addView(micIcon)
            }

            floatingView?.addView(outerWave2)
            floatingView?.addView(outerWave1)
            floatingView?.addView(coreCircle)

            val params = WindowManager.LayoutParams(
                containerSize, containerSize,
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY else WindowManager.LayoutParams.TYPE_PHONE,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.TOP or Gravity.START
                x = 60
                y = 450
            }

            windowManager?.addView(floatingView, params)
            startFluidMicAnimation(isActive = false)

            floatingView?.setOnTouchListener(object : View.OnTouchListener {
                private var initialX = 0; private var initialY = 0
                private var initialTouchX = 0f; private var initialTouchY = 0f
                private var isDragging = false

                override fun onTouch(v: View?, event: MotionEvent?): Boolean {
                    when (event?.action) {
                        MotionEvent.ACTION_DOWN -> {
                            initialX = params.x; initialY = params.y
                            initialTouchX = event.rawX; initialTouchY = event.rawY
                            isDragging = false
                            coreCircle?.animate()?.scaleX(0.9f)?.scaleY(0.9f)?.setDuration(120)?.start()
                            return true
                        }
                        MotionEvent.ACTION_MOVE -> {
                            if (Math.abs(event.rawX - initialTouchX) > 10 || Math.abs(event.rawY - initialTouchY) > 10) {
                                isDragging = true
                                params.x = initialX + (event.rawX - initialTouchX).toInt()
                                params.y = initialY + (event.rawY - initialTouchY).toInt()
                                windowManager?.updateViewLayout(floatingView, params)
                            }
                            return true
                        }
                        MotionEvent.ACTION_UP -> {
                            coreCircle?.animate()?.scaleX(1f)?.scaleY(1f)?.setDuration(150)?.start()
                            if (!isDragging) {
                                updateVisualState(true)
                                val intent = Intent(this@FloatingBubbleService, BotService::class.java).apply {
                                    action = "FORCE_LISTEN"
                                }
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) startForegroundService(intent)
                                else startService(intent)
                            }
                            return true
                        }
                    }
                    return false
                }
            })
        } catch (e: Exception) {
            Toast.makeText(this, "يرجى تفعيل صلاحية الظهور فوق التطبيقات", Toast.LENGTH_SHORT).show()
            stopSelf()
        }
    }

    private fun updateVisualState(listening: Boolean) {
        floatingView?.post {
            startFluidMicAnimation(listening)
        }
    }

    private fun startFluidMicAnimation(isActive: Boolean) {
        waveAnimatorSet?.cancel()
        val maxScale = if (isActive) 1.55f else 1.28f
        val duration = if (isActive) 850L else 1800L

        val scaleX1 = ObjectAnimator.ofFloat(outerWave1, "scaleX", 1f, maxScale).apply {
            repeatCount = ValueAnimator.INFINITE
            repeatMode = ValueAnimator.REVERSE
        }
        val scaleY1 = ObjectAnimator.ofFloat(outerWave1, "scaleY", 1f, maxScale).apply {
            repeatCount = ValueAnimator.INFINITE
            repeatMode = ValueAnimator.REVERSE
        }
        val alpha1 = ObjectAnimator.ofFloat(outerWave1, "alpha", 0.7f, 0.05f).apply {
            repeatCount = ValueAnimator.INFINITE
            repeatMode = ValueAnimator.REVERSE
        }

        val scaleX2 = ObjectAnimator.ofFloat(outerWave2, "scaleX", 1f, maxScale + 0.15f).apply {
            repeatCount = ValueAnimator.INFINITE
            repeatMode = ValueAnimator.REVERSE
            startDelay = 250L
        }
        val scaleY2 = ObjectAnimator.ofFloat(outerWave2, "scaleY", 1f, maxScale + 0.15f).apply {
            repeatCount = ValueAnimator.INFINITE
            repeatMode = ValueAnimator.REVERSE
            startDelay = 250L
        }

        waveAnimatorSet = AnimatorSet().apply {
            playTogether(scaleX1, scaleY1, alpha1, scaleX2, scaleY2)
            this.duration = duration
            interpolator = AccelerateDecelerateInterpolator()
            start()
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        instance = null
        waveAnimatorSet?.cancel()
        if (floatingView != null && floatingView!!.isAttachedToWindow) {
            windowManager?.removeView(floatingView)
        }
    }
}
