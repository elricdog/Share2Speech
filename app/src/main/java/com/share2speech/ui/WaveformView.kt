package com.share2speech.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.os.Handler
import android.os.Looper
import android.util.AttributeSet
import android.view.View
import com.share2speech.R
import kotlin.math.max
import kotlin.random.Random

/**
 * Visualització d'onada per a la lectura en veu alta i per a l'enregistrament del
 * micròfon.
 *
 * Dos modes:
 *  - **Animat** ([setAnimating]): barres que ballen mentre el motor TTS parla. El motor
 *    no exposa l'amplitud real de la síntesi, així que l'onada és estilitzada (sincronitzada
 *    amb l'estat de locució, no amb l'àudio).
 *  - **Nivells reals** ([setLevel]): barres proporcional a l'amplitud RMS rebuda mentre
 *    es grava amb el micròfon (Vosk).
 *
 * L'animació invalida-se amb [View.postInvalidateOnAnimation] des d'un [Runnable]
 * programat amb [Handler], cancel·lat a [onDetachedFromWindow] (invariant del projecte:
 * cap postDelayed sense cancel·lació).
 */
class WaveformView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private val barPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = context.getColor(R.color.brand_primary)
    }
    private val idlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = context.getColor(R.color.wave_idle)
    }

    private val handler = Handler(Looper.getMainLooper())
    private var tick: Runnable? = null

    private val barCount = BAR_COUNT
    private var phase = 0.0
    private var animating = false
    private var level = 0f

    private val primaryColor = context.getColor(R.color.brand_primary)
    private val idleColor = context.getColor(R.color.wave_idle)

    init {
        minimumHeight = (resources.displayMetrics.density * 56).toInt()
    }

    /** Activa/desactiva l'animació estilitzada (mentre el motor TTS parla). */
    fun setAnimating(value: Boolean) {
        if (animating == value) return
        animating = value
        if (value) {
            startTicking()
        } else {
            stopTicking()
            level = 0f
            invalidate()
        }
    }

    /**
     * Nivell d'amplitud real 0..1 (enumeració del micròfon). Només té efecte mentre
     * [setAnimating] és actiu o bé per mostrar l'últim nivell en repòs.
     */
    fun setLevel(value: Float) {
        level = value.coerceIn(0f, 1f)
        invalidate()
    }

    private fun startTicking() {
        if (tick != null) return
        val r = object : Runnable {
            override fun run() {
                if (!animating || !isAttachedToWindow) return
                phase += 0.18
                postInvalidateOnAnimation()
                handler.postDelayed(this, FRAME_MS)
            }
        }
        tick = r
        handler.post(r)
    }

    private fun stopTicking() {
        tick?.let { handler.removeCallbacks(it) }
        tick = null
    }

    override fun onDetachedFromWindow() {
        stopTicking()
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0 || h <= 0) return

        val gap = resources.displayMetrics.density * 4
        val barWidth = max(2f, (w - gap * (barCount - 1)) / barCount)
        val midY = h / 2
        val maxBar = h * 0.82f

        barPaint.color = if (animating) primaryColor else idleColor
        for (i in 0 until barCount) {
            val x = i * (barWidth + gap)
            val t = i.toDouble() / barCount
            val envelope = kotlin.math.sin(t * Math.PI).toFloat()
            val height: Float = if (animating) {
                val wave = (kotlin.math.sin(phase + t * 9.0) * 0.5 + 0.5).toFloat()
                val jitter = Random.nextFloat() * 0.25f
                val amp = (0.35f + 0.65f * wave) * envelope + jitter * envelope
                (amp * maxBar).coerceIn(maxBar * 0.08f, maxBar)
            } else {
                (level * envelope * maxBar).coerceIn(maxBar * 0.04f, maxBar)
            }
            canvas.drawRoundRect(
                x, midY - height / 2, x + barWidth, midY + height / 2,
                barWidth / 2, barWidth / 2, barPaint
            )
        }
    }

    companion object {
        private const val BAR_COUNT = 28
        private const val FRAME_MS = 90L
    }
}