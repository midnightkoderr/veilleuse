package com.veilleuse.overlay

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color
import android.graphics.PorterDuff
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import com.veilleuse.R
import com.veilleuse.core.LedSignal
import com.veilleuse.core.burnInShift
import com.veilleuse.core.holeOrDefault
import com.veilleuse.service.Message

/** Where the [DarkScreen] gets its icons and messages from, and what its buttons do. */
interface Messages {
    fun icon(signal: LedSignal): Drawable?
    fun read(signal: LedSignal): Message?
    fun reply(message: Message)
    fun markAsRead(message: Message)
}

/**
 * The black screen: the [light], and below the camera the icons of the waiting apps. Tapping one shows
 * its message for a moment. Everything is grey and thin, because lit pixels cost power.
 */
@SuppressLint("ViewConstructor")
class DarkScreen(context: Context, val light: LedView, private val messages: Messages) : FrameLayout(context) {

    private val icons = LinearLayout(context).apply { gravity = Gravity.CENTER }
    private val card = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER_HORIZONTAL
        visibility = GONE
    }
    private val column = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER_HORIZONTAL
        addView(icons)
        addView(card, LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
    }
    private val closeCard = Runnable { close() }
    private var shown: List<LedSignal> = emptyList()
    private var openKey: String? = null

    /** Whether tapping an icon shows what the notification says. */
    var readable = false

    init {
        addView(light)
        addView(column, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
    }

    /** One icon per app, for its first signal. */
    fun setSignals(signals: List<LedSignal>) {
        val apps = signals.filter { it.packageName.isNotEmpty() }.distinctBy { it.packageName }.take(MAX_ICONS)
        if (openKey != null && signals.none { it.key == openKey }) close()
        if (apps == shown) return
        shown = apps
        icons.removeAllViews()
        for (signal in apps) {
            val picture = messages.icon(signal) ?: continue
            icons.addView(
                ImageView(context).apply {
                    setImageDrawable(picture)
                    setColorFilter(if (signal == apps.first()) signal.color else GREY, PorterDuff.Mode.SRC_IN)
                    setPadding(dp(12), dp(12), dp(12), dp(12))
                    // Without a click listener, touches reach the light, which waits for a double tap.
                    if (readable) setOnClickListener { toggle(signal) }
                },
                LinearLayout.LayoutParams(dp(46), dp(46)),
            )
        }
    }

    override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
        val hole = screenShape(this, width.toFloat(), height.toFloat()).holeOrDefault()
        val margin = (hole.bottom + dp(ICONS_BELOW_CAMERA)).toInt()
        val params = column.layoutParams as LayoutParams
        if (params.topMargin != margin) {
            params.topMargin = margin
            post { column.requestLayout() }
        }
        super.onLayout(changed, left, top, right, bottom)
    }

    /** Moves the icons and the text against burn-in. The light does that by itself. */
    fun shift(elapsedMs: Long) {
        val place = burnInShift(elapsedMs)
        column.translationX = place.x
        column.translationY = place.y
    }

    override fun onDetachedFromWindow() {
        close()
        super.onDetachedFromWindow()
    }

    private fun toggle(signal: LedSignal) {
        val again = openKey == signal.key
        close()
        val message = if (again) null else messages.read(signal)
        if (message != null) open(message)
    }

    private fun open(message: Message) {
        openKey = message.key
        card.addView(text(message.app, 12f, GREY))
        if (message.title.isNotEmpty()) card.addView(text(message.title, 16f, LIGHT_GREY))
        for (line in message.lines) card.addView(text(line, 14f, GREY).apply { maxLines = 4 })
        val buttons = LinearLayout(context).apply { gravity = Gravity.CENTER }
        if (message.canReply) buttons.addView(button(R.string.reply) { messages.reply(message) })
        val done = if (message.canMarkAsRead) R.string.mark_as_read else R.string.dismiss
        buttons.addView(button(done) { messages.markAsRead(message) })
        card.addView(buttons)
        card.visibility = VISIBLE
        postDelayed(closeCard, CARD_MS)
    }

    /** Removes the text, and not just hides it. */
    private fun close() {
        removeCallbacks(closeCard)
        openKey = null
        card.removeAllViews()
        card.visibility = GONE
    }

    private fun text(content: String, sizeSp: Float, textColor: Int) = TextView(context).apply {
        text = content
        setTextColor(textColor)
        setTextSize(TypedValue.COMPLEX_UNIT_SP, sizeSp)
        gravity = Gravity.CENTER
        ellipsize = TextUtils.TruncateAt.END
        maxLines = 1
        setPadding(dp(32), dp(3), dp(32), dp(3))
    }

    private fun button(title: Int, onClick: () -> Unit) = text(context.getString(title), 14f, LIGHT_GREY).apply {
        background = GradientDrawable().apply {
            cornerRadius = dp(24).toFloat()
            setStroke(dp(1), DARK_GREY)
        }
        setPadding(dp(18), dp(12), dp(18), dp(12))
        layoutParams = LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT)
            .apply { setMargins(dp(6), dp(14), dp(6), 0) }
        setOnClickListener {
            close()
            onClick()
        }
    }

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()

    private companion object {
        const val MAX_ICONS = 6
        const val ICONS_BELOW_CAMERA = 36
        const val CARD_MS = 15_000L
        val GREY = Color.rgb(0x9E, 0x9E, 0x9E)
        val LIGHT_GREY = Color.rgb(0xD0, 0xD0, 0xD0)
        val DARK_GREY = Color.rgb(0x50, 0x50, 0x50)
    }
}
