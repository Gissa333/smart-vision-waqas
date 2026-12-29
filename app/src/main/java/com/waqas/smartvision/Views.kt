// © 2026 وقاص عباس جاويش — جميع الحقوق محفوظة.
package com.waqas.smartvision

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.view.View

/** طبقة رسم فوق الكاميرا: إطارات الأشياء ومسارات التتبع ونقاط الوضعية ومنطقة التنبيه. */
class OverlayView(ctx: Context) : View(ctx) {
    var tracks: List<Track> = emptyList()
    var faces: List<BoxF> = emptyList()
    var posePoints: List<Pair<Float, Float>> = emptyList()
    var poseLines: List<Pair<Int, Int>> = emptyList()
    var zone: BoxF? = null
    var zoneAlert: Boolean = false
    var mirror: Boolean = false
    var imgW: Int = 0
    var imgH: Int = 0

    private val boxPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeWidth = 5f
    }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE; textSize = 40f; isFakeBoldText = true
        setShadowLayer(6f, 0f, 0f, Color.BLACK)
    }
    private val trailPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeWidth = 4f; strokeCap = Paint.Cap.ROUND
    }
    private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(250, 204, 21) }
    private val zonePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeWidth = 4f
        pathEffect = android.graphics.DashPathEffect(floatArrayOf(18f, 12f), 0f)
    }
    private val colors = intArrayOf(
        Color.rgb(56, 189, 248), Color.rgb(74, 222, 128), Color.rgb(250, 204, 21),
        Color.rgb(244, 114, 182), Color.rgb(167, 139, 250), Color.rgb(251, 146, 60),
        Color.rgb(45, 212, 191), Color.rgb(248, 113, 113),
    )

    // تحويل إحداثيات الصورة النسبية إلى الشاشة مع قصّ FILL_CENTER كما في المعاينة
    private fun scale(): Float =
        if (imgW <= 0 || imgH <= 0) 1f else maxOf(width.toFloat() / imgW, height.toFloat() / imgH)
    private fun x(fx: Float): Float {
        val f = if (mirror) 1f - fx else fx
        if (imgW <= 0) return f * width
        val dispW = imgW * scale(); val off = (width - dispW) / 2f
        return off + f * dispW
    }
    private fun y(fy: Float): Float {
        if (imgH <= 0) return fy * height
        val dispH = imgH * scale(); val off = (height - dispH) / 2f
        return off + fy * dispH
    }
    /** تحويل نقطة لمس على الشاشة إلى إحداثيات صورة نسبية. */
    fun toImage(px: Float, py: Float): Pair<Float, Float> {
        if (imgW <= 0 || imgH <= 0) return (px / width) to (py / height)
        val dispW = imgW * scale(); val dispH = imgH * scale()
        var fx = (px - (width - dispW) / 2f) / dispW
        val fy = (py - (height - dispH) / 2f) / dispH
        if (mirror) fx = 1f - fx
        return fx.coerceIn(0f, 1f) to fy.coerceIn(0f, 1f)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        zone?.let { z ->
            zonePaint.color = if (zoneAlert) Color.RED else Color.rgb(250, 204, 21)
            canvas.drawRect(RectF(x(z.l), y(z.t), x(z.r), y(z.b)), zonePaint)
            textPaint.color = zonePaint.color
            canvas.drawText(if (zoneAlert) "حركة في المنطقة!" else "منطقة التنبيه",
                x(z.l) + 8f, y(z.t) - 10f, textPaint)
        }
        for (tr in tracks) {
            val c = colors[tr.id % colors.size]
            boxPaint.color = if (tr.moving) Color.rgb(74, 222, 128) else c
            val rect = RectF(x(tr.box.l), y(tr.box.t), x(tr.box.r), y(tr.box.b))
            canvas.drawRoundRect(rect, 14f, 14f, boxPaint)
            // مسار الحركة
            if (tr.trail.size > 1) {
                trailPaint.color = c
                val path = Path()
                tr.trail.forEachIndexed { i, p ->
                    if (i == 0) path.moveTo(x(p.first), y(p.second))
                    else path.lineTo(x(p.first), y(p.second))
                }
                canvas.drawPath(path, trailPaint)
            }
            val pct = (tr.confidence * 100).toInt()
            val speedTxt = if (tr.moving) " • سرعة ${"%.2f".format(tr.speedPerSec)}" else ""
            val label = "#${tr.id} ${tr.label}" +
                (if (tr.confirmedLabel != null) " $pct%" else "") + speedTxt
            textPaint.color = Color.WHITE
            val tw = textPaint.measureText(label)
            val bg = Paint().apply { color = Color.argb(170, 0, 0, 0) }
            canvas.drawRoundRect(RectF(rect.left, rect.top - 52f, rect.left + tw + 20f, rect.top - 4f), 10f, 10f, bg)
            canvas.drawText(label, rect.left + 10f, rect.top - 14f, textPaint)
        }
        // إطارات الوجوه: كشف وعدد فقط، دون أي تعرف على الهوية
        faces.forEachIndexed { i, f ->
            boxPaint.color = Color.rgb(244, 114, 182)
            val rect = RectF(x(f.l), y(f.t), x(f.r), y(f.b))
            canvas.drawRoundRect(rect, 18f, 18f, boxPaint)
            textPaint.color = Color.WHITE
            canvas.drawText("وجه ${i + 1}", rect.left + 10f, rect.top - 14f, textPaint)
        }
        // هيكل وضعية الجسم
        if (posePoints.isNotEmpty()) {
            trailPaint.color = Color.rgb(250, 204, 21); trailPaint.strokeWidth = 5f
            for ((a, b) in poseLines) {
                val pa = posePoints.getOrNull(a) ?: continue
                val pb = posePoints.getOrNull(b) ?: continue
                canvas.drawLine(x(pa.first), y(pa.second), x(pb.first), y(pb.second), trailPaint)
            }
            for (p in posePoints) canvas.drawCircle(x(p.first), y(p.second), 8f, dotPaint)
        }
    }
}

/** رسم بياني خطي لسجل قراءات الحرارة. */
class TempChartView(ctx: Context) : View(ctx) {
    var records: List<TempRecord> = emptyList()
    private val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(56, 189, 248); style = Paint.Style.STROKE; strokeWidth = 5f
        strokeCap = Paint.Cap.ROUND
    }
    private val gridPaint = Paint().apply { color = Color.argb(70, 255, 255, 255); strokeWidth = 2f }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 34f }
    private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG)

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (records.isEmpty()) {
            canvas.drawText("لا قراءات بعد — أضف قراءة لتظهر هنا", 30f, height / 2f, textPaint)
            return
        }
        val minT = 34.0; val maxT = 41.0
        val padL = 90f; val padR = 30f; val padT = 30f; val padB = 50f
        val w = width - padL - padR; val h = height - padT - padB
        for (t in 35..40) {
            val yy = padT + h * (1 - (t - minT) / (maxT - minT)).toFloat()
            canvas.drawLine(padL, yy, width - padR, yy, gridPaint)
            canvas.drawText("$t°", 10f, yy + 12f, textPaint)
        }
        // خط الحمى 38.5
        val feverY = padT + h * (1 - (38.5 - minT) / (maxT - minT)).toFloat()
        val feverPaint = Paint().apply { color = Color.RED; strokeWidth = 3f
            pathEffect = android.graphics.DashPathEffect(floatArrayOf(14f, 10f), 0f) }
        canvas.drawLine(padL, feverY, width - padR, feverY, feverPaint)
        val sorted = records.sortedBy { it.timeMs }
        val path = Path()
        sorted.forEachIndexed { i, r ->
            val xx = if (sorted.size == 1) padL + w / 2
                else padL + w * i / (sorted.size - 1)
            val clamped = r.celsius.coerceIn(minT, maxT)
            val yy = padT + h * (1 - (clamped - minT) / (maxT - minT)).toFloat()
            if (i == 0) path.moveTo(xx, yy) else path.lineTo(xx, yy)
            dotPaint.color = when (TempLogic.classify(r.celsius)) {
                TempClass.NORMAL -> Color.rgb(74, 222, 128)
                TempClass.ELEVATED -> Color.rgb(250, 204, 21)
                TempClass.FEVER, TempClass.HIGH_FEVER -> Color.RED
                else -> Color.rgb(56, 189, 248)
            }
            canvas.drawCircle(xx, yy, 10f, dotPaint)
        }
        if (sorted.size > 1) canvas.drawPath(path, linePaint)
    }
}
