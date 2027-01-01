package ai.muse.gadgeteverywhere

import android.app.Activity
import android.content.Intent
import android.graphics.Outline
import android.graphics.Typeface
import android.icu.util.ChineseCalendar
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.TextUtils
import android.text.format.DateFormat
import android.text.format.DateUtils
import android.view.Gravity
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.ViewOutlineProvider
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextClock
import android.widget.TextView
import android.widget.Toast
import ai.muse.gadgeteverywhere.Ui.dp
import java.util.Calendar
import java.util.Locale

/**
 * Welfare Bear home screen (phase 2): big clock, static avatar, connection
 * state, Muse's latest card and placeholder shortcuts on the night-sky
 * background. Shortcut buttons and one-tap talk are wired in phase 3; for
 * now the talk button opens the existing chat page (ControlActivity page 5)
 * and 設定與配對 opens the original control screen, so pairing and service
 * controls stay reachable.
 */
class BearHomeActivity : Activity() {

    private lateinit var connection: TextView
    private lateinit var alarm: TextView
    private lateinit var cardTitle: TextView
    private lateinit var cardText: TextView
    private lateinit var lunar: TextView

    private val handler = Handler(Looper.getMainLooper())
    private val tick = object : Runnable {
        override fun run() {
            refresh()
            handler.postDelayed(this, 5000)
        }
    }

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        Alarms.restore(this) // same as ControlActivity: Android forgets alarms after force-stop

        val root = FrameLayout(this).apply { setBackgroundColor(getColor(R.color.bg)) }
        root.addView(ImageView(this).apply {
            setImageResource(R.drawable.bg_main)
            scaleType = ImageView.ScaleType.CENTER_CROP
        }, FrameLayout.LayoutParams(-1, -1))

        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(dp(28), dp(18), dp(28), dp(18))
        }
        row.addView(leftColumn(), LinearLayout.LayoutParams(0, -1, 1.05f))
        row.addView(rightColumn(), LinearLayout.LayoutParams(0, -1, 1.35f).apply { marginStart = dp(24) })
        root.addView(row, FrameLayout.LayoutParams(-1, -1))
        setContentView(root)

        // Dedicated display: bring the service up like the home page button does.
        if (GadgetService.lastState in listOf("stopped", "error")) {
            val missing = Startup.missingPermissions(this, Startup.NOTIFICATION_PERMISSIONS)
            if (missing.isNotEmpty()) requestPermissions(missing.toTypedArray(), 2)
            GadgetService.start(this)
        }
    }

    private fun leftColumn(): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER_VERTICAL

        addView(ImageView(this@BearHomeActivity).apply {
            setImageResource(R.drawable.bear_avatar)
            scaleType = ImageView.ScaleType.CENTER_CROP
            outlineProvider = object : ViewOutlineProvider() {
                override fun getOutline(view: View, outline: Outline) {
                    outline.setOval(0, 0, view.width, view.height)
                }
            }
            clipToOutline = true
            contentDescription = "福利熊"
        }, LinearLayout.LayoutParams(dp(104), dp(104)))

        addView(TextClock(this@BearHomeActivity).apply {
            format24Hour = "HH:mm"
            format12Hour = "h:mm"
            textSize = 68f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            setTextColor(getColor(R.color.accent))
            includeFontPadding = false
        })

        val pattern = DateFormat.getBestDateTimePattern(Locale.getDefault(), "EEEEMMMMd")
        addView(TextClock(this@BearHomeActivity).apply {
            format24Hour = pattern
            format12Hour = pattern
            textSize = 19f
            setTextColor(getColor(R.color.ink))
        })

        lunar = Ui.bodyText(this@BearHomeActivity, 15f).apply { setTextColor(getColor(R.color.ink_dim)) }
        addView(lunar)
    }

    private fun rightColumn(): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL

        connection = Ui.bodyText(this@BearHomeActivity, 15f).apply {
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        addView(connection)

        alarm = Ui.bodyText(this@BearHomeActivity, 13f).apply { setTextColor(getColor(R.color.ink_dim)) }
        addView(alarm)

        val card = Ui.card(this@BearHomeActivity)
        cardTitle = Ui.bodyText(this@BearHomeActivity, 19f).apply {
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
        }
        cardText = Ui.bodyText(this@BearHomeActivity, 16f).apply {
            maxLines = 5
            ellipsize = TextUtils.TruncateAt.END
            setPadding(0, dp(4), 0, 0)
        }
        card.addView(cardTitle)
        card.addView(cardText)
        addView(card, LinearLayout.LayoutParams(-1, 0, 1f).apply { topMargin = dp(8) })

        val shortcuts = LinearLayout(this@BearHomeActivity).apply {
            orientation = LinearLayout.HORIZONTAL
            isBaselineAligned = false
        }
        for (label in listOf("天氣（汐止）", "今日行程", "台股", "提醒")) {
            val button = Ui.secondaryButton(this@BearHomeActivity, label).apply {
                textSize = 14f
                minHeight = dp(48)
                setOnClickListener {
                    Toast.makeText(this@BearHomeActivity, "$label：第三期接通", Toast.LENGTH_SHORT).show()
                }
            }
            shortcuts.addView(button, LinearLayout.LayoutParams(0, -2, 1f).apply {
                topMargin = dp(10)
                if (shortcuts.childCount > 0) marginStart = dp(8)
            })
        }
        addView(shortcuts)

        val talk = Ui.primaryButton(this@BearHomeActivity, "按一下說話").apply {
            textSize = 20f
            minHeight = dp(60)
            setOnClickListener {
                startActivity(Intent(this@BearHomeActivity, ControlActivity::class.java).putExtra("page", 5))
            }
        }
        addView(talk, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(10) })

        val bottom = LinearLayout(this@BearHomeActivity).apply { orientation = LinearLayout.HORIZONTAL }
        val settings = Ui.secondaryButton(this@BearHomeActivity, "設定與配對").apply {
            textSize = 14f
            minHeight = dp(44)
            setOnClickListener {
                startActivity(Intent(this@BearHomeActivity, ControlActivity::class.java).putExtra("page", 0))
            }
        }
        val standby = Ui.secondaryButton(this@BearHomeActivity, "待機畫面").apply {
            textSize = 14f
            minHeight = dp(44)
            setOnClickListener { startActivity(Intent(this@BearHomeActivity, StandbyActivity::class.java)) }
        }
        bottom.addView(settings, LinearLayout.LayoutParams(0, -2, 1f).apply { topMargin = dp(8) })
        bottom.addView(standby, LinearLayout.LayoutParams(0, -2, 1f).apply { topMargin = dp(8); marginStart = dp(8) })
        addView(bottom)
    }

    private fun refresh() {
        val state = DeviceBridge.current?.connection?.optString("state") ?: GadgetService.lastState
        connection.text = getString(GadgetService.stateLabel(state))
        connection.setTextColor(getColor(when (state) {
            "connected" -> R.color.ok
            "error" -> R.color.bad
            else -> R.color.ink_dim
        }))

        val next = Alarms.next(this)
        alarm.text = if (next == null) "" else {
            val time = DateUtils.formatDateTime(
                this, next.at,
                DateUtils.FORMAT_SHOW_TIME or DateUtils.FORMAT_SHOW_WEEKDAY or DateUtils.FORMAT_ABBREV_WEEKDAY,
            )
            getString(R.string.standby_next, listOf(time, next.label).filter { it.isNotEmpty() }.joinToString(" · "))
        }
        alarm.visibility = if (alarm.text.isEmpty()) View.GONE else View.VISIBLE

        val card = LastCard.current(this)
        cardTitle.text = card?.title?.ifEmpty { "今日重點" } ?: "今日重點"
        cardText.text = card?.text?.ifEmpty { "還沒有卡片，Muse 推播後會出現在這裡。" }
            ?: "還沒有卡片，Muse 推播後會出現在這裡。"

        lunar.text = lunarText()
    }

    private fun lunarText(): String = try {
        val cal = ChineseCalendar()
        val months = arrayOf("正", "二", "三", "四", "五", "六", "七", "八", "九", "十", "冬", "臘")
        val days = arrayOf(
            "初一", "初二", "初三", "初四", "初五", "初六", "初七", "初八", "初九", "初十",
            "十一", "十二", "十三", "十四", "十五", "十六", "十七", "十八", "十九", "二十",
            "廿一", "廿二", "廿三", "廿四", "廿五", "廿六", "廿七", "廿八", "廿九", "三十",
        )
        val leap = if (cal.get(ChineseCalendar.IS_LEAP_MONTH) == 1) "閏" else ""
        val month = months.getOrNull(cal.get(Calendar.MONTH)) ?: return ""
        val day = days.getOrNull(cal.get(Calendar.DAY_OF_MONTH) - 1) ?: return ""
        "農曆$leap${month}月$day"
    } catch (_: Exception) {
        ""
    }

    override fun onResume() {
        super.onResume()
        handler.post(tick)
    }

    override fun onPause() {
        handler.removeCallbacks(tick)
        super.onPause()
    }

    // A press here is a user's, so Hey Muse may listen again (same as ControlActivity).
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        WakeWord.userActed(this, event)
        return super.dispatchKeyEvent(event)
    }

    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        WakeWord.userActed(this, event)
        return super.dispatchTouchEvent(event)
    }
}
