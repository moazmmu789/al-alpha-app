package com.alphaxk.bot

import android.Manifest
import android.animation.ObjectAnimator
import android.animation.PropertyValuesHolder
import android.animation.ValueAnimator
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.animation.AccelerateDecelerateInterpolator
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat

class MainActivity : AppCompatActivity() {

    private lateinit var statusIndicator: View
    private lateinit var statusLabel: TextView
    private lateinit var heroMicRing: View

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val density = resources.displayMetrics.density

        val scrollView = ScrollView(this).apply {
            setBackgroundColor(Color.parseColor("#070B14"))
            isFillViewport = true
        }

        val rootLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding((24 * density).toInt(), (48 * density).toInt(), (24 * density).toInt(), (32 * density).toInt())
            gravity = Gravity.CENTER_HORIZONTAL
        }

        // شارة الحالة العلوية
        val statusBadge = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding((16 * density).toInt(), (8 * density).toInt(), (16 * density).toInt(), (8 * density).toInt())
            background = GradientDrawable().apply {
                cornerRadius = 50 * density
                setColor(Color.parseColor("#111827"))
                setStroke((1 * density).toInt(), Color.parseColor("#1F2937"))
            }
        }

        statusIndicator = View(this).apply {
            layoutParams = LinearLayout.LayoutParams((10 * density).toInt(), (10 * density).toInt()).apply {
                marginEnd = (8 * density).toInt()
            }
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#10B981"))
            }
        }

        statusLabel = TextView(this).apply {
            text = "OFFLINE AI ENGINE • READY"
            textSize = 11f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor("#9CA3AF"))
        }
        statusBadge.addView(statusIndicator)
        statusBadge.addView(statusLabel)
        rootLayout.addView(statusBadge)

        // عنوان التطبيق
        val titleText = TextView(this).apply {
            text = "AlphaBot Pro"
            textSize = 32f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            setPadding(0, (16 * density).toInt(), 0, (4 * density).toInt())
        }
        rootLayout.addView(titleText)

        val subtitleText = TextView(this).apply {
            text = "مساعدك الذكي المدمج بدون إنترنت أو API"
            textSize = 14f
            setTextColor(Color.parseColor("#64748B"))
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, (28 * density).toInt())
        }
        rootLayout.addView(subtitleText)

        // دائرة الميكروفون التفاعلية في منتصف الشاشة
        val heroContainer = FrameLayout(this).apply {
            layoutParams = LinearLayout.LayoutParams((140 * density).toInt(), (140 * density).toInt()).apply {
                bottomMargin = (32 * density).toInt()
            }
        }

        heroMicRing = View(this).apply {
            layoutParams = FrameLayout.LayoutParams((130 * density).toInt(), (130 * density).toInt(), Gravity.CENTER)
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#1A00E5FF"))
                setStroke((2 * density).toInt(), Color.parseColor("#4400E5FF"))
            }
        }

        val heroCore = FrameLayout(this).apply {
            layoutParams = FrameLayout.LayoutParams((96 * density).toInt(), (96 * density).toInt(), Gravity.CENTER)
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.parseColor("#00E5FF"), Color.parseColor("#7C3AED"))
            ).apply {
                shape = GradientDrawable.OVAL
            }
            val icon = ImageView(this@MainActivity).apply {
                setImageResource(android.R.drawable.ic_btn_speak_now)
                setColorFilter(Color.WHITE)
                val p = (24 * density).toInt()
                setPadding(p, p, p, p)
            }
            addView(icon)
            setOnClickListener { checkPermissionsAndStart() }
        }

        heroContainer.addView(heroMicRing)
        heroContainer.addView(heroCore)
        rootLayout.addView(heroContainer)
        startHeroPulse()

        // بطاقات التحكم
        rootLayout.addView(createActionCard(
            "1. صلاحية التحكم وقراءة الشاشة",
            "تفعيل AccessibilityService لحقن اللمسات وقراءة النصوص",
            "#1E293B", "#38BDF8"
        ) {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        })

        rootLayout.addView(createActionCard(
            "2. صلاحية الفقاعة العائمة",
            "السماح بظهور زر الميكروفون فوق جميع التطبيقات",
            "#1E293B", "#A78BFA"
        ) {
            if (!Settings.canDrawOverlays(this)) {
                startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
            } else {
                Toast.makeText(this, "الصلاحية مفعلة بالفعل!", Toast.LENGTH_SHORT).show()
            }
        })

        rootLayout.addView(createActionCard(
            "3. تشغيل المساعد الذكي الآن",
            "بدء الاستماع الصوتي وتفعيل النموذج المحلي",
            "#064E3B", "#34D399"
        ) {
            checkPermissionsAndStart()
        })

        // صف الأزرار السفلية (إيقاف + إخفاء)
        val bottomRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = (12 * density).toInt()
            }
        }

        val stopBtn = createMiniButton("إيقاف البوت", "#3F1D2E", "#F87171") {
            stopService(Intent(this, BotService::class.java))
            stopService(Intent(this, FloatingBubbleService::class.java))
            statusLabel.text = "ENGINE STOPPED"
            Toast.makeText(this, "تم إيقاف المساعد", Toast.LENGTH_SHORT).show()
        }

        val hideBtn = createMiniButton("إخفاء الأيقونة", "#1E293B", "#94A3B8") {
            packageManager.setComponentEnabledSetting(
                ComponentName(this, MainActivity::class.java),
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                PackageManager.DONT_KILL_APP
            )
            Toast.makeText(this, "تم إخفاء الأيقونة، المساعد يعمل في الخلفية", Toast.LENGTH_LONG).show()
        }

        bottomRow.addView(stopBtn)
        bottomRow.addView(hideBtn)
        rootLayout.addView(bottomRow)

        scrollView.addView(rootLayout)
        setContentView(scrollView)
        requestRuntimePermissions()
    }

    private fun startHeroPulse() {
        val scaleDown = ObjectAnimator.ofPropertyValuesHolder(
            heroMicRing,
            PropertyValuesHolder.ofFloat("scaleX", 1.18f),
            PropertyValuesHolder.ofFloat("scaleY", 1.18f),
            PropertyValuesHolder.ofFloat("alpha", 0.35f)
        ).apply {
            duration = 1400
            repeatCount = ValueAnimator.INFINITE
            repeatMode = ValueAnimator.REVERSE
            interpolator = AccelerateDecelerateInterpolator()
        }
        scaleDown.start()
    }

    private fun createActionCard(title: String, desc: String, bgHex: String, accentHex: String, onClick: () -> Unit): LinearLayout {
        val density = resources.displayMetrics.density
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding((20 * density).toInt(), (18 * density).toInt(), (20 * density).toInt(), (18 * density).toInt())
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = (14 * density).toInt()
            }
            background = GradientDrawable().apply {
                cornerRadius = 18 * density
                setColor(Color.parseColor(bgHex))
                setStroke((1 * density).toInt(), Color.parseColor("#334155"))
            }

            val titleView = TextView(context).apply {
                text = title
                textSize = 16f
                setTypeface(null, Typeface.BOLD)
                setTextColor(Color.parseColor(accentHex))
            }
            val descView = TextView(context).apply {
                text = desc
                textSize = 12.5f
                setTextColor(Color.parseColor("#CBD5E1"))
                setPadding(0, (4 * density).toInt(), 0, 0)
            }
            addView(titleView)
            addView(descView)
            setOnClickListener { onClick() }
        }
    }

    private fun createMiniButton(label: String, bgHex: String, textHex: String, onClick: () -> Unit): TextView {
        val density = resources.displayMetrics.density
        return TextView(this).apply {
            text = label
            textSize = 14f
            gravity = Gravity.CENTER
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor(textHex))
            setPadding(0, (16 * density).toInt(), 0, (16 * density).toInt())
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = (6 * density).toInt()
                marginStart = (6 * density).toInt()
            }
            background = GradientDrawable().apply {
                cornerRadius = 14 * density
                setColor(Color.parseColor(bgHex))
            }
            setOnClickListener { onClick() }
        }
    }

    private fun requestRuntimePermissions() {
        val permissions = mutableListOf<String>()
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            permissions.add(Manifest.permission.RECORD_AUDIO)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                permissions.add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        if (permissions.isNotEmpty()) requestPermissions(permissions.toTypedArray(), 101)
    }

    private fun checkPermissionsAndStart() {
        if (!Settings.canDrawOverlays(this)) {
            Toast.makeText(this, "فعل صلاحية الفقاعة العائمة أولاً", Toast.LENGTH_SHORT).show()
            return
        }
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestRuntimePermissions()
            return
        }
        try {
            val botIntent = Intent(this, BotService::class.java)
            val floatIntent = Intent(this, FloatingBubbleService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                startForegroundService(botIntent)
                startForegroundService(floatIntent)
            } else {
                startService(botIntent)
                startService(floatIntent)
            }
            statusLabel.text = "ACTIVE • LISTENING"
            Toast.makeText(this, "AlphaBot يعمل الآن بالذكاء الاصطناعي المحلي!", Toast.LENGTH_LONG).show()
        } catch (e: Exception) {
            Toast.makeText(this, "خطأ: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }
}
