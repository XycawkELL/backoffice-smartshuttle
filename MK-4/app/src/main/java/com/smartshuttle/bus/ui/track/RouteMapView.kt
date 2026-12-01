package com.smartshuttle.bus.ui.track

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PathMeasure
import android.graphics.PointF
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View
import androidx.core.content.ContextCompat
import com.smartshuttle.bus.R

class RouteMapView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyle: Int = 0
) : View(context, attrs, defStyle) {

    var progress: Float = 0f
        set(value) {
            field = value.coerceIn(0f, 1f)
            invalidate()
        }

    private var originLabel = "Terminal asal"
    private var destinationLabel = "Terminal tujuan"

    private val path = Path()
    private val measure = PathMeasure()
    private val segment = Path()
    private val pos = FloatArray(2)
    private val tan = FloatArray(2)

    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#F3F8FF") }
    private val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#E3ECF8")
        style = Paint.Style.STROKE
        strokeWidth = dp(1f)
    }
    private val routePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#C9D9EA")
        style = Paint.Style.STROKE
        strokeWidth = dp(8f)
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val traveledPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ContextCompat.getColor(context, R.color.primary)
        style = Paint.Style.STROKE
        strokeWidth = dp(8f)
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val traveledGlowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#331264E8")
        style = Paint.Style.STROKE
        strokeWidth = dp(14f)
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val stopPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; style = Paint.Style.FILL }
    private val stopRingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ContextCompat.getColor(context, R.color.primary)
        style = Paint.Style.STROKE
        strokeWidth = dp(2.5f)
    }
    private val stopDonePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ContextCompat.getColor(context, R.color.primary)
        style = Paint.Style.FILL
    }
    private val busPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ContextCompat.getColor(context, R.color.primary)
        style = Paint.Style.FILL
        setShadowLayer(dp(6f), 0f, dp(2f), Color.parseColor("#401264E8"))
    }
    private val busInnerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; style = Paint.Style.FILL }
    private val busDotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = ContextCompat.getColor(context, R.color.primary_dark); style = Paint.Style.FILL }
    private val labelBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#F8FBFF") }
    private val labelStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#DCE8F5"); style = Paint.Style.STROKE; strokeWidth = dp(1f) }
    private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#334155")
        textSize = dp(10f)
        isFakeBoldText = true
    }

    init {
        setLayerType(LAYER_TYPE_SOFTWARE, null)
    }

    fun setLabels(origin: String, destination: String) {
        originLabel = origin
        destinationLabel = destination
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val radius = dp(18f)
        canvas.drawRoundRect(RectF(0f, 0f, width.toFloat(), height.toFloat()), radius, radius, bgPaint)

        val inset = dp(12f)
        val left = inset
        val top = inset
        val right = width - inset
        val bottom = height - dp(34f)
        val w = (right - left).coerceAtLeast(1f)
        val h = (bottom - top).coerceAtLeast(1f)
        if (w <= 1f || h <= 1f) return

        // Subtle grid for a cleaner "map preview" feel.
        val gridStep = dp(28f)
        var gx = left
        while (gx <= right) {
            canvas.drawLine(gx, top, gx, bottom, gridPaint)
            gx += gridStep
        }
        var gy = top
        while (gy <= bottom) {
            canvas.drawLine(left, gy, right, gy, gridPaint)
            gy += gridStep
        }

        path.reset()
        path.moveTo(left + w * 0.05f, top + h * 0.76f)
        path.cubicTo(
            left + w * 0.18f, top + h * 0.20f,
            left + w * 0.38f, top + h * 0.86f,
            left + w * 0.52f, top + h * 0.50f
        )
        path.cubicTo(
            left + w * 0.66f, top + h * 0.14f,
            left + w * 0.80f, top + h * 0.68f,
            left + w * 0.95f, top + h * 0.30f
        )

        canvas.drawPath(path, routePaint)
        measure.setPath(path, false)
        val length = measure.length
        if (length <= 0f) return

        segment.reset()
        if (progress > 0f) {
            measure.getSegment(0f, length * progress, segment, true)
            canvas.drawPath(segment, traveledGlowPaint)
            canvas.drawPath(segment, traveledPaint)
        }

        val fractions = listOf(0f, 0.34f, 0.68f, 1f)
        fractions.forEach { fraction ->
            measure.getPosTan(length * fraction, pos, tan)
            val done = progress >= fraction - 0.001f
            canvas.drawCircle(pos[0], pos[1], dp(7f), if (done) stopDonePaint else stopPaint)
            canvas.drawCircle(pos[0], pos[1], dp(7f), stopRingPaint)
            if (done) canvas.drawCircle(pos[0], pos[1], dp(2.5f), busInnerPaint)
        }

        measure.getPosTan(length * progress, pos, tan)
        // Bus marker (simple, clear at small size).
        canvas.drawCircle(pos[0], pos[1], dp(12f), busPaint)
        canvas.drawCircle(pos[0], pos[1], dp(5.5f), busInnerPaint)
        canvas.drawCircle(pos[0], pos[1], dp(2.2f), busDotPaint)

        drawLabel(canvas, originLabel, left + w * 0.05f, bottom + dp(16f), true)
        drawLabel(canvas, destinationLabel, left + w * 0.95f, bottom + dp(16f), false)
    }

    private fun drawLabel(canvas: Canvas, text: String, anchorX: Float, centerY: Float, alignLeft: Boolean) {
        val maxW = width * 0.42f
        var t = text.trim().ifBlank { "-" }
        while (labelPaint.measureText(t) > maxW && t.length > 4) t = t.dropLast(2).trimEnd() + "…"
        val textW = labelPaint.measureText(t)
        val padX = dp(8f)
        val padY = dp(5f)
        val boxW = textW + padX * 2
        val boxH = dp(22f)
        val left = if (alignLeft) (anchorX - dp(4f)).coerceAtLeast(dp(8f)) else (anchorX - boxW + dp(4f)).coerceAtMost(width - boxW - dp(8f))
        val top = (centerY - boxH / 2f).coerceIn(dp(4f), height - boxH - dp(4f))
        val rect = RectF(left, top, left + boxW, top + boxH)
        canvas.drawRoundRect(rect, dp(8f), dp(8f), labelBgPaint)
        canvas.drawRoundRect(rect, dp(8f), dp(8f), labelStrokePaint)
        val textY = top + boxH / 2f - (labelPaint.descent() + labelPaint.ascent()) / 2f
        canvas.drawText(t, left + padX, textY, labelPaint)
    }

    private fun dp(value: Float): Float = value * resources.displayMetrics.density
}
