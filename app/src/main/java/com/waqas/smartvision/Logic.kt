// © 2026 وقاص عباس جاويش — جميع الحقوق محفوظة.
package com.waqas.smartvision

import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

/** صندوق كشف بإحداثيات نسبية 0..1 داخل الصورة. */
data class BoxF(val l: Float, val t: Float, val r: Float, val b: Float) {
    val cx get() = (l + r) / 2f
    val cy get() = (t + b) / 2f
    val w get() = r - l
    val h get() = b - t
    fun iou(o: BoxF): Float {
        val il = max(l, o.l); val it = max(t, o.t)
        val ir = min(r, o.r); val ib = min(b, o.b)
        if (ir <= il || ib <= it) return 0f
        val inter = (ir - il) * (ib - it)
        val union = w * h + o.w * o.h - inter
        return if (union <= 0f) 0f else inter / union
    }
    fun centerDist(o: BoxF) = hypot(cx - o.cx, cy - o.cy)
    fun containsCenterOf(o: BoxF) = o.cx in l..r && o.cy in t..b
}

data class Detection(val box: BoxF, val label: String, val confidence: Float, val approximate: Boolean = false)

class Track(val id: Int, var box: BoxF, var label: String, var confidence: Float, nowMs: Long) {
    var approximate: Boolean = false
    val trail = ArrayDeque<Pair<Float, Float>>()
    var lastSeenMs: Long = nowMs
    var speedPerSec: Float = 0f   // نسبة من عرض الصورة في الثانية
    var totalPath: Float = 0f
    var moving: Boolean = false
    init { trail.addLast(box.cx to box.cy) }
}

/**
 * متتبّع حركة بسيط وفعّال: يربط كشوفات كل إطار بالمسارات القائمة
 * بأعلى IoU أو أقرب مركز، ويحسب السرعة والمسار وعدّاد الحركة.
 */
class Tracker(
    private val maxMissMs: Long = 1200,
    private val moveThreshold: Float = 0.03f, // سرعة دنيا لاعتبار الجسم متحركًا
) {
    private var nextId = 1
    val tracks = mutableListOf<Track>()
    var motionEvents: Int = 0
        private set
    private val wasMoving = mutableSetOf<Int>()

    fun update(dets: List<Detection>, nowMs: Long): List<Track> {
        val used = mutableSetOf<Track>()
        // الأقوى ثقة أولًا
        for (d in dets.sortedByDescending { it.confidence }) {
            var best: Track? = null; var bestScore = 0f
            for (tr in tracks) {
                if (tr in used) continue
                val iou = tr.box.iou(d.box)
                val dist = tr.box.centerDist(d.box)
                val score = if (iou > 0.05f) iou else if (dist < 0.18f) 0.05f - dist * 0.1f else -1f
                if (score > bestScore) { bestScore = score; best = tr }
            }
            if (best != null && bestScore > 0f) {
                val tr = best
                val dt = ((nowMs - tr.lastSeenMs).coerceAtLeast(1)) / 1000f
                val step = hypot(d.box.cx - tr.box.cx, d.box.cy - tr.box.cy)
                tr.speedPerSec = tr.speedPerSec * 0.6f + (step / dt) * 0.4f
                tr.totalPath += step
                tr.box = d.box; tr.label = d.label; tr.confidence = d.confidence; tr.approximate = d.approximate
                tr.lastSeenMs = nowMs
                tr.trail.addLast(d.box.cx to d.box.cy)
                while (tr.trail.size > 40) tr.trail.removeFirst()
                tr.moving = tr.speedPerSec >= moveThreshold
                if (tr.moving && tr.id !in wasMoving) { motionEvents++; wasMoving.add(tr.id) }
                if (!tr.moving) wasMoving.remove(tr.id)
                used.add(tr)
            } else {
                val tr = Track(nextId++, d.box, d.label, d.confidence, nowMs).also { it.approximate = d.approximate }
                tracks.add(tr); used.add(tr)
            }
        }
        tracks.removeAll { nowMs - it.lastSeenMs > maxMissMs }
        return tracks.toList()
    }

    fun reset() { tracks.clear(); motionEvents = 0; wasMoving.clear() }
}

/** تصنيف درجة حرارة الجسم — إرشادي فقط وليس تشخيصًا طبيًا. */
enum class TempClass(val ar: String) {
    LOW("منخفضة"), NORMAL("طبيعية"), ELEVATED("مرتفعة قليلًا"),
    FEVER("حمى"), HIGH_FEVER("حمى عالية"), INVALID("قراءة غير صالحة")
}

object TempLogic {
    fun classify(celsius: Double): TempClass = when {
        celsius.isNaN() || celsius < 30.0 || celsius > 45.0 -> TempClass.INVALID
        celsius < 35.0 -> TempClass.LOW
        celsius < 37.5 -> TempClass.NORMAL
        celsius < 38.5 -> TempClass.ELEVATED
        celsius < 39.5 -> TempClass.FEVER
        else -> TempClass.HIGH_FEVER
    }
    fun advice(c: TempClass): String = when (c) {
        TempClass.LOW -> "قراءة منخفضة؛ أعد القياس وتأكد من موضع المقياس، وراجع مختصًا إن استمرت."
        TempClass.NORMAL -> "ضمن النطاق المعتاد لمعظم الناس."
        TempClass.ELEVATED -> "ارتفاع بسيط؛ راقب القراءة واشرب سوائل وراجع مختصًا عند الحاجة."
        TempClass.FEVER -> "حمى؛ راحة وسوائل، وراجع طبيبًا إن استمرت أو صاحبتها أعراض مقلقة."
        TempClass.HIGH_FEVER -> "حمى عالية؛ راجع الرعاية الطبية دون تأخير."
        TempClass.INVALID -> "أدخل قراءة بين 30 و45 درجة مئوية."
    }
    fun toFahrenheit(c: Double) = c * 9.0 / 5.0 + 32.0
    fun fromFahrenheit(f: Double) = (f - 32.0) * 5.0 / 9.0

    /**
     * فكّ قراءة مقياس حرارة بلوتوث قياسي (Health Thermometer 0x1809،
     * خاصية Temperature Measurement 0x2A1C) بصيغة IEEE-11073 FLOAT.
     * يعيد الدرجة بالمئوية أو null عند صيغة غير صالحة.
     */
    fun parseBleTemperature(data: ByteArray): Double? {
        if (data.size < 5) return null
        val flags = data[0].toInt() and 0xFF
        val fahrenheit = flags and 0x01 != 0
        var mantissa = (data[1].toInt() and 0xFF) or
            ((data[2].toInt() and 0xFF) shl 8) or
            ((data[3].toInt() and 0xFF) shl 16)
        if (mantissa and 0x800000 != 0) mantissa -= 0x1000000
        var exponent = data[4].toInt()
        if (exponent > 127) exponent -= 256
        if (mantissa == 0x7FFFFF || mantissa == -0x800000) return null // NaN/غير متاح
        var value = mantissa * Math.pow(10.0, exponent.toDouble())
        if (fahrenheit) value = fromFahrenheit(value)
        return value
    }
}

data class TempRecord(val timeMs: Long, val celsius: Double, val source: String) {
    fun serialize() = "$timeMs|${"%.2f".format(celsius)}|$source"
    companion object {
        fun parse(s: String): TempRecord? {
            val p = s.split("|"); if (p.size < 3) return null
            val t = p[0].toLongOrNull() ?: return null
            val c = p[1].toDoubleOrNull() ?: return null
            return TempRecord(t, c, p[2])
        }
    }
}


/**
 * تهيئة آمنة لمكونات قد تتعذر على بعض الأجهزة (نماذج ML Kit والمكتبات
 * الأصلية): تعيد null بدل رمي استثناء يُسقط التطبيق عند بدء التشغيل،
 * فيفتح التطبيق واجهته ويعرض رسالة واضحة.
 */
object SafeInit {
    @Volatile var lastError: String? = null
        private set
    fun <T> create(factory: () -> T): T? = try {
        factory()
    } catch (e: Throwable) {
        lastError = "${e.javaClass.simpleName}: ${e.message}"
        System.err.println("SmartVision SafeInit failed: $lastError")
        null
    }
}

/** عدّ الأشياء المتشابهة: تجميع التسميات مع عدد كل نوع، الأكثر أولًا. */
object CountLogic {
    fun countSimilar(labels: List<String>): List<Pair<String, Int>> =
        labels.filter { it.isNotBlank() }.groupingBy { it }.eachCount().entries
            .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
            .map { it.key to it.value }
    fun describe(labels: List<String>): String =
        countSimilar(labels).joinToString("، ") { "${it.first} ×${it.second}" }
}

/** تسمية لون عربية من RGB عبر HSV، مع درجة فاتح/غامق. */
object ColorLogic {
    fun nameAr(r: Int, g: Int, b: Int): String {
        val max = maxOf(r, g, b); val min = minOf(r, g, b)
        val v = max / 255f
        val s = if (max == 0) 0f else (max - min).toFloat() / max
        if (v < 0.12f) return "أسود"
        if (s < 0.12f) return when {
            v > 0.92f -> "أبيض"; v > 0.65f -> "رمادي فاتح"
            v > 0.35f -> "رمادي"; else -> "رمادي غامق"
        }
        var h = when (max) {
            r -> 60f * (((g - b).toFloat() / (max - min)) % 6f)
            g -> 60f * ((b - r).toFloat() / (max - min) + 2f)
            else -> 60f * ((r - g).toFloat() / (max - min) + 4f)
        }
        if (h < 0) h += 360f
        val base = when {
            h < 15 || h >= 345 -> "أحمر"
            h < 45 -> if (v < 0.55f) "بني" else "برتقالي"
            h < 70 -> "أصفر"
            h < 160 -> "أخضر"
            h < 195 -> "سماوي"
            h < 255 -> "أزرق"
            h < 290 -> "بنفسجي"
            else -> "وردي"
        }
        return when {
            v > 0.85f && s < 0.45f -> "$base فاتح"
            v < 0.35f -> "$base غامق"
            else -> base
        }
    }
}
