package com.miqat.pro

import android.app.Activity
import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.CheckBox
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

class PrayerLockActivity : Activity() {
    companion object {
        const val EXTRA_PRAYER_NAME = "lock_prayer_name"
        const val EXTRA_PRAYER_TIME = "lock_prayer_time"
        const val EXTRA_REQUIRE_OATH = "lock_require_oath"
        const val EXTRA_IS_TEST = "lock_is_test"
    }

    private var mandatoryLockActive = false
    private var oathSatisfied = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // إيقاظ الشاشة والظهور فوق شاشة القفل حتى لو كانت الشاشة مطفأة تماماً
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
            val km = getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager
            km.requestDismissKeyguard(this, null)
        }
        window.addFlags(
            WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON or
                WindowManager.LayoutParams.FLAG_FULLSCREEN or
                WindowManager.LayoutParams.FLAG_DISMISS_KEYGUARD or
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
        )

        val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
        @Suppress("DEPRECATION")
        val wl = pm.newWakeLock(
            PowerManager.SCREEN_BRIGHT_WAKE_LOCK or PowerManager.ACQUIRE_CAUSES_WAKEUP,
            "miqat:prayer_lock_wake"
        )
        wl.acquire(10_000L)

        val prayerName = intent.getStringExtra(EXTRA_PRAYER_NAME) ?: "الصلاة"
        val prayerTime = intent.getStringExtra(EXTRA_PRAYER_TIME) ?: "--:--"
        val requireOath = intent.getBooleanExtra(EXTRA_REQUIRE_OATH, true)
        val isTest = intent.getBooleanExtra(EXTRA_IS_TEST, false)
        mandatoryLockActive = requireOath && !isTest

        setContentView(buildLuxuryUi(prayerName, prayerTime, requireOath, isTest))
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        // منع زر الرجوع عند تفعيل القفل الإجباري باليمين
        if (mandatoryLockActive && !oathSatisfied) {
            return
        }
        super.onBackPressed()
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (mandatoryLockActive && !oathSatisfied && keyCode == KeyEvent.KEYCODE_BACK) {
            return true
        }
        return super.onKeyDown(keyCode, event)
    }

    private fun buildLuxuryUi(
        prayerName: String,
        prayerTime: String,
        requireOath: Boolean,
        isTest: Boolean
    ): View {
        val d = resources.displayMetrics.density
        val px = { dp: Int -> (dp * d).toInt() }

        val bg = GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(
                Color.parseColor("#1F5A42"),
                Color.parseColor("#0B2A1F"),
                Color.parseColor("#030F0B")
            )
        )

        val root = ScrollView(this).apply {
            background = bg
            isFillViewport = true
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }

        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(px(24), px(40), px(24), px(36))
            alpha = 0f
            animate().alpha(1f).setDuration(450).start()
        }

        val badgeBg = GradientDrawable().apply {
            cornerRadius = 99f * d
            setColor(Color.parseColor(if (isTest) "#33D9B66F" else "#3338B27B"))
            setStroke(px(1), Color.parseColor("#D9B66F"))
        }
        val statusBadge = TextView(this).apply {
            text = if (isTest) {
                "وضع التجربة — لن يُقفل الهاتف فعلياً"
            } else if (mandatoryLockActive) {
                "قفل إجباري للصلاة · لا يُفتح إلا باليمين"
            } else {
                "تنبيه وقت الصلاة"
            }
            textSize = 12f
            setTextColor(Color.parseColor("#F2DC9F"))
            background = badgeBg
            setPadding(px(14), px(6), px(14), px(6))
            gravity = Gravity.CENTER
        }
        col.addView(statusBadge)
        col.addView(space(px(18)))

        val archBg = GradientDrawable().apply {
            cornerRadii = floatArrayOf(
                px(90).toFloat(), px(90).toFloat(),
                px(90).toFloat(), px(90).toFloat(),
                px(24).toFloat(), px(24).toFloat(),
                px(24).toFloat(), px(24).toFloat()
            )
            setColor(Color.parseColor("#22000000"))
            setStroke(px(2), Color.parseColor("#AAD9B66F"))
        }

        val arch = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            background = archBg
            setPadding(px(22), px(28), px(22), px(24))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }

        val crescent = TextView(this).apply {
            text = "☾"
            textSize = 58f
            setTextColor(Color.parseColor("#F2DC9F"))
            gravity = Gravity.CENTER
        }
        arch.addView(crescent)

        val title = TextView(this).apply {
            text = "حان الآن وقت صلاة $prayerName"
            textSize = 26f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor("#FBF6EB"))
            gravity = Gravity.CENTER
            setPadding(0, px(10), 0, px(6))
        }
        arch.addView(title)

        val timeText = TextView(this).apply {
            text = prayerTime
            textSize = 46f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor("#E8C97F"))
            gravity = Gravity.CENTER
        }
        arch.addView(timeText)

        val verse = TextView(this).apply {
            text = "﴿إِنَّ الصَّلَاةَ كَانَتْ عَلَى الْمُؤْمِنِينَ كِتَابًا مَوْقُوتًا﴾"
            textSize = 15f
            setTextColor(Color.parseColor("#C7D8CD"))
            gravity = Gravity.CENTER
            setPadding(0, px(12), 0, px(4))
        }
        arch.addView(verse)
        col.addView(arch)
        col.addView(space(px(18)))

        val cardBg = GradientDrawable().apply {
            cornerRadius = 22f * d
            setColor(Color.parseColor("#24FFFFFF"))
            setStroke(px(1), Color.parseColor("#88D9B66F"))
        }

        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = cardBg
            setPadding(px(18), px(18), px(18), px(18))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }

        val oathBox = CheckBox(this).apply {
            text = "أُقسم بالله العظيم أنني قد أدّيت صلاة $prayerName أو سأقوم الآن لأدائها بخشوع"
            textSize = 15f
            setTextColor(Color.parseColor("#F8F3E7"))
            setPadding(px(8), px(8), px(8), px(8))
            isChecked = false
        }

        val confirmBtn = Button(this).apply {
            text = "✓ أقسمت بالله — فتح الجهاز"
            textSize = 16f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor("#14231A"))
            background = resources.getDrawable(R.drawable.widget_btn_gold, theme)
            setPadding(px(18), px(14), px(18), px(14))
            isEnabled = !requireOath
            alpha = if (requireOath) 0.42f else 1f
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = px(14) }
            setOnClickListener {
                oathSatisfied = true
                stopService(Intent(this@PrayerLockActivity, AdhanForegroundService::class.java))
                stopService(Intent(this@PrayerLockActivity, AdhanOverlayService::class.java))
                finish()
            }
        }

        if (requireOath) {
            card.addView(oathBox)
            oathBox.setOnCheckedChangeListener { _, checked ->
                confirmBtn.isEnabled = checked
                confirmBtn.alpha = if (checked) 1f else 0.42f
            }
        }

        card.addView(confirmBtn)
        col.addView(card)

        // في وضع التجربة أو عدم إلزامية اليمين يظهر زر الإلغاء، أما في القفل الإجباري فيُفتح باليمين فقط
        if (!mandatoryLockActive) {
            val cancelBtn = Button(this).apply {
                text = if (isTest) "إنهاء التجربة" else "إلغاء / تأجيل"
                textSize = 14f
                setTextColor(Color.parseColor("#FFD2C9"))
                background = resources.getDrawable(R.drawable.widget_btn_cancel, theme)
                setPadding(px(22), px(12), px(22), px(12))
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = px(14) }
                setOnClickListener {
                    stopService(Intent(this@PrayerLockActivity, AdhanForegroundService::class.java))
                    stopService(Intent(this@PrayerLockActivity, AdhanOverlayService::class.java))
                    finish()
                }
            }
            col.addView(cancelBtn)
        } else {
            val hint = TextView(this).apply {
                text = "لا يمكن إغلاق هذه الشاشة إلا بعد الإقرار باليمين أعلاه."
                textSize = 12f
                setTextColor(Color.parseColor("#AAC7D8CD"))
                gravity = Gravity.CENTER
                setPadding(0, px(14), 0, 0)
            }
            col.addView(hint)
        }

        root.addView(col)
        return root
    }

    private fun space(heightPx: Int): View = View(this).apply {
        layoutParams = LinearLayout.LayoutParams(1, heightPx)
    }
}
