// © 2026 وقاص عباس جاويش — جميع الحقوق محفوظة.
package com.waqas.smartvision

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.media.ToneGenerator
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.VibrationEffect
import android.os.Vibrator
import android.text.InputType
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.label.ImageLabeling
import com.google.mlkit.vision.label.defaults.ImageLabelerOptions
import com.google.mlkit.vision.objects.ObjectDetection
import com.google.mlkit.vision.objects.defaults.ObjectDetectorOptions
import com.google.mlkit.vision.pose.PoseDetection
import com.google.mlkit.vision.pose.PoseLandmark
import com.google.mlkit.vision.pose.defaults.PoseDetectorOptions
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors

class MainActivity : AppCompatActivity() {

    private val bg = Color.rgb(11, 18, 32)
    private val card = Color.rgb(21, 32, 54)
    private val accent = Color.rgb(56, 189, 248)
    private val gold = Color.rgb(250, 204, 21)
    private val green = Color.rgb(74, 222, 128)

    private lateinit var content: FrameLayout
    private val pages = mutableMapOf<String, View>()
    private val tabButtons = mutableMapOf<String, Button>()

    // الكاميرا والذكاء الاصطناعي
    private lateinit var previewView: PreviewView
    private lateinit var overlay: OverlayView
    private lateinit var camInfo: TextView
    private lateinit var labelsText: TextView
    private var frontCamera = false
    private var motionMode = false
    private var poseEnabled = true
    private var zoneEdit = false
    private val tracker = Tracker()
    private val analysisExecutor = Executors.newSingleThreadExecutor()
    @Volatile private var analyzing = false
    private var lastLabelMs = 0L
    private var lastZoneAlertMs = 0L

    // تهيئة آمنة: إن تعذّر نموذج ML Kit على الجهاز يفتح التطبيق واجهته
    // برسالة واضحة بدل الانهيار عند بدء التشغيل.
    private val objectDetector by lazy {
        SafeInit.create { ObjectDetection.getClient(
            ObjectDetectorOptions.Builder()
                .setDetectorMode(ObjectDetectorOptions.STREAM_MODE)
                .enableMultipleObjects()
                .enableClassification()
                .build()
        ) }
    }
    private val imageLabeler by lazy {
        SafeInit.create {
            ImageLabeling.getClient(
                ImageLabelerOptions.Builder().setConfidenceThreshold(0.55f).build()
            )
        }
    }
    private val poseDetector by lazy {
        SafeInit.create {
            PoseDetection.getClient(
                PoseDetectorOptions.Builder()
                    .setDetectorMode(PoseDetectorOptions.STREAM_MODE).build()
            )
        }
    }
    @Volatile private var analysisDisabled = false

    // الحرارة والسجل
    private lateinit var ble: BleThermometer
    private lateinit var tempStatus: TextView
    private lateinit var tempResult: TextView
    private lateinit var tempChart: TempChartView
    private lateinit var tempList: TextView
    private lateinit var historyText: TextView
    private val prefs by lazy { getSharedPreferences("smartvision", MODE_PRIVATE) }

    private val cameraPermLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) startCamera()
            else toast("يلزم إذن الكاميرا للكشف والتتبع. يمكنك استعمال صور المعرض وقسم الحرارة.")
        }
    private val blePermLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { res ->
            if (res.values.all { it }) ble.startScan()
            else toast("يلزم إذن البلوتوث لربط مقياس الحرارة.")
        }
    private val galleryLauncher =
        registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
            if (uri != null) analyzeGalleryImage(uri)
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        try {
            buildUi()
        } catch (e: Throwable) {
            // لا انهيار عند الفتح: واجهة بديلة برسالة عربية واضحة.
            setContentView(TextView(this).apply {
                text = "👁 عين وقاص الذكية\n\nتعذّر بدء بعض مكونات التطبيق على هذا الجهاز. " +
                    "أعد فتح التطبيق، وإن استمرت المشكلة حدّثه إلى أحدث إصدار.\n\n" +
                    "المطوّر: وقاص عباس جاويش — تيك توك @7_upu"
                textSize = 18f; setTextColor(Color.WHITE); setBackgroundColor(bg)
                gravity = Gravity.CENTER; setPadding(48, 48, 48, 48)
            })
        }
    }

    private fun buildUi() {
        ble = BleThermometer(this)
        ble.onStatus = { s -> runOnUiThread { if (::tempStatus.isInitialized) tempStatus.text = s } }
        ble.onTemperature = { t -> runOnUiThread { addTempRecord(t, "مقياس بلوتوث") } }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setBackgroundColor(bg)
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }
        root.addView(TextView(this).apply {
            text = "👁 عين وقاص الذكية"
            textSize = 24f; setTextColor(Color.WHITE); typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER; setPadding(16, 28, 16, 8)
        })
        root.addView(TextView(this).apply {
            text = "كشف أشياء وتصنيف وتتبع حركة بالذكاء الاصطناعي على الجهاز"
            textSize = 13f; setTextColor(accent); gravity = Gravity.CENTER
            setPadding(16, 0, 16, 14)
        })
        content = FrameLayout(this)
        root.addView(content, LinearLayout.LayoutParams(-1, 0, 1f))

        pages["camera"] = buildCameraPage()
        pages["temp"] = buildTempPage()
        pages["history"] = buildHistoryPage()
        pages["about"] = buildAboutPage()
        pages.values.forEach { content.addView(it) }

        val tabs = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        listOf("camera" to "📷 الكاميرا", "temp" to "🌡 الحرارة",
            "history" to "🗂 السجل", "about" to "© الحقوق").forEach { (key, title) ->
            val b = Button(this).apply {
                text = title; textSize = 15f
                setOnClickListener { showPage(key) }
            }
            tabButtons[key] = b
            tabs.addView(b, LinearLayout.LayoutParams(0, -2, 1f))
        }
        root.addView(tabs)
        setContentView(root)
        showPage("camera")

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA)
            == PackageManager.PERMISSION_GRANTED) startCamera()
        else cameraPermLauncher.launch(Manifest.permission.CAMERA)
    }

    private fun showPage(key: String) {
        pages.forEach { (k, v) -> v.visibility = if (k == key) View.VISIBLE else View.GONE }
        tabButtons.forEach { (k, b) ->
            b.setBackgroundColor(if (k == key) accent else card)
            b.setTextColor(if (k == key) Color.BLACK else Color.WHITE)
        }
        if (key == "history") refreshHistory()
        if (key == "temp") refreshTemp()
    }

    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_LONG).show()

    private fun btn(text: String, onClick: () -> Unit) = Button(this).apply {
        this.text = text; textSize = 14f
        setBackgroundColor(card); setTextColor(Color.WHITE)
        setOnClickListener { onClick() }
    }

    // ---------- صفحة الكاميرا ----------
    private fun buildCameraPage(): View {
        val page = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val modes = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val detectBtn = btn("🔍 كشف وتصنيف") { }
        val motionBtn = btn("🏃 تتبع حركة") { }
        fun paintModes() {
            detectBtn.setBackgroundColor(if (!motionMode) accent else card)
            detectBtn.setTextColor(if (!motionMode) Color.BLACK else Color.WHITE)
            motionBtn.setBackgroundColor(if (motionMode) accent else card)
            motionBtn.setTextColor(if (motionMode) Color.BLACK else Color.WHITE)
        }
        detectBtn.setOnClickListener { motionMode = false; paintModes() }
        motionBtn.setOnClickListener { motionMode = true; paintModes() }
        paintModes()
        modes.addView(detectBtn, LinearLayout.LayoutParams(0, -2, 1f))
        modes.addView(motionBtn, LinearLayout.LayoutParams(0, -2, 1f))
        page.addView(modes)

        val frame = FrameLayout(this)
        previewView = PreviewView(this).apply {
            scaleType = PreviewView.ScaleType.FILL_CENTER
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
        }
        overlay = OverlayView(this)
        frame.addView(previewView, FrameLayout.LayoutParams(-1, -1))
        frame.addView(overlay, FrameLayout.LayoutParams(-1, -1))
        page.addView(frame, LinearLayout.LayoutParams(-1, 0, 1f))
        setupZoneTouch()

        camInfo = TextView(this).apply {
            text = "وجّه الكاميرا نحو الأشياء أو الأشخاص…"
            setTextColor(gold); textSize = 15f; setPadding(18, 10, 18, 2)
        }
        page.addView(camInfo)
        labelsText = TextView(this).apply {
            text = "وسوم التصنيف ستظهر هنا."
            setTextColor(Color.WHITE); textSize = 14f; setPadding(18, 2, 18, 10)
        }
        page.addView(labelsText)

        val row1 = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        row1.addView(btn("🔄 تبديل كاميرا") {
            frontCamera = !frontCamera; tracker.reset(); startCamera()
        }, LinearLayout.LayoutParams(0, -2, 1f))
        row1.addView(btn("🖼 صورة من المعرض") {
            galleryLauncher.launch("image/*")
        }, LinearLayout.LayoutParams(0, -2, 1f))
        page.addView(row1)
        val row2 = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val poseBtn = btn("🦴 وضعية الجسم: تعمل") { }
        poseBtn.setOnClickListener {
            poseEnabled = !poseEnabled
            poseBtn.text = if (poseEnabled) "🦴 وضعية الجسم: تعمل" else "🦴 وضعية الجسم: متوقفة"
            if (!poseEnabled) { overlay.posePoints = emptyList(); overlay.invalidate() }
        }
        val zoneBtn = btn("🎯 منطقة تنبيه") { }
        zoneBtn.setOnClickListener {
            zoneEdit = !zoneEdit
            zoneBtn.text = if (zoneEdit) "🎯 اسحب على الصورة لتحديد المنطقة" else "🎯 منطقة تنبيه"
            if (zoneEdit) { motionMode = true; paintModes() }
        }
        row2.addView(poseBtn, LinearLayout.LayoutParams(0, -2, 1f))
        row2.addView(zoneBtn, LinearLayout.LayoutParams(0, -2, 1f))
        row2.addView(btn("↺ تصفير العدّاد") {
            tracker.reset(); overlay.tracks = emptyList(); overlay.invalidate()
            toast("صُفّر عدّاد الحركة والمسارات.")
        }, LinearLayout.LayoutParams(0, -2, 1f))
        page.addView(row2)
        return page
    }

    private fun setupZoneTouch() {
        var start: Pair<Float, Float>? = null
        overlay.setOnTouchListener { v, e ->
            if (!zoneEdit) return@setOnTouchListener false
            when (e.action) {
                MotionEvent.ACTION_DOWN -> {
                    start = overlay.toImage(e.x, e.y); true
                }
                MotionEvent.ACTION_MOVE -> {
                    val s = start ?: return@setOnTouchListener true
                    val cur = overlay.toImage(e.x, e.y)
                    overlay.zone = BoxF(minOf(s.first, cur.first), minOf(s.second, cur.second),
                        maxOf(s.first, cur.first), maxOf(s.second, cur.second))
                    overlay.invalidate(); true
                }
                MotionEvent.ACTION_UP -> {
                    zoneEdit = false
                    toast("حُددت منطقة التنبيه؛ سينبّهك التطبيق عند حركة داخلها.")
                    v.performClick(); true
                }
                else -> false
            }
        }
    }

    private fun startCamera() {
        if (analysisDisabled) return
        val future = try {
            ProcessCameraProvider.getInstance(this)
        } catch (e: Throwable) {
            camInfo.text = "تعذّرت تهيئة الكاميرا على هذا الجهاز. يمكنك استعمال صور المعرض وقسم الحرارة."
            return
        }
        future.addListener({
          try {
            val provider = future.get()
            val preview = Preview.Builder().build().also {
                it.setSurfaceProvider(previewView.surfaceProvider)
            }
            val analysis = ImageAnalysis.Builder()
                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                .build()
            analysis.setAnalyzer(analysisExecutor) { proxy -> analyzeFrame(proxy) }
            val selector = if (frontCamera) CameraSelector.DEFAULT_FRONT_CAMERA
                else CameraSelector.DEFAULT_BACK_CAMERA
            try {
                provider.unbindAll()
                provider.bindToLifecycle(this, selector, preview, analysis)
                overlay.mirror = frontCamera
            } catch (e: Throwable) {
                runOnUiThread {
                    camInfo.text = "تعذّر فتح الكاميرا على هذا الجهاز. يمكنك استعمال صور المعرض وقسم الحرارة."
                }
            }
          } catch (e: Throwable) {
            runOnUiThread {
                camInfo.text = "تعذّرت تهيئة الكاميرا على هذا الجهاز. يمكنك استعمال صور المعرض وقسم الحرارة."
            }
          }
        }, ContextCompat.getMainExecutor(this))
    }

    private fun analyzeFrame(proxy: ImageProxy) {
      try {
        val media = proxy.image
        if (media == null || analyzing) { proxy.close(); return }
        analyzing = true
        val rotation = proxy.imageInfo.rotationDegrees
        val imgW = if (rotation == 90 || rotation == 270) proxy.height else proxy.width
        val imgH = if (rotation == 90 || rotation == 270) proxy.width else proxy.height
        val input = InputImage.fromMediaImage(media, rotation)
        val now = System.currentTimeMillis()

        var pending = 1
        fun done() { if (--pending == 0) { analyzing = false; proxy.close() } }

        val pose = poseDetector
        if (motionMode && poseEnabled && pose != null) {
            pending++
            pose.process(input)
                .addOnSuccessListener { pose -> onPose(pose.allPoseLandmarks, imgW, imgH) }
                .addOnCompleteListener { done() }
        }
        val labeler = imageLabeler
        if (!motionMode && labeler != null && now - lastLabelMs > 1500) {
            lastLabelMs = now; pending++
            labeler.process(input)
                .addOnSuccessListener { labels ->
                    val txt = labels.take(6).joinToString("  •  ") {
                        "${Labels.ar(it.text)} ${(it.confidence * 100).toInt()}%"
                    }
                    runOnUiThread {
                        labelsText.text = if (txt.isEmpty()) "وسوم التصنيف: لا وسوم واثقة بعد."
                            else "تصنيف الصورة: $txt"
                    }
                }
                .addOnCompleteListener { done() }
        }
        val detector = objectDetector
        if (detector == null) {
            analyzing = false; proxy.close()
            runOnUiThread {
                camInfo.text = "تعذّر تشغيل نموذج كشف الأشياء على هذا الجهاز. " +
                    "جرّب صورة من المعرض أو قسم الحرارة، أو حدّث التطبيق."
            }
            return
        }
        detector.process(input)
            .addOnSuccessListener { objects ->
                val dets = objects.map { o ->
                    val b = o.boundingBox
                    val label = o.labels.maxByOrNull { it.confidence }
                    Detection(
                        BoxF(b.left.toFloat() / imgW, b.top.toFloat() / imgH,
                            b.right.toFloat() / imgW, b.bottom.toFloat() / imgH),
                        label?.let { Labels.ar(it.text) } ?: "شيء",
                        label?.confidence ?: 0.5f
                    )
                }
                val tracks = tracker.update(dets, now)
                runOnUiThread { onTracks(tracks, imgW, imgH, now) }
            }
            .addOnCompleteListener { done() }
      } catch (e: Throwable) {
        // أي فشل في تحليل إطار لا يُسقط التطبيق؛ نوقف التحليل ونبقي الواجهة.
        analyzing = false
        analysisDisabled = true
        try { proxy.close() } catch (ignored: Throwable) { }
        runOnUiThread {
            camInfo.text = "تعذّر تحليل الكاميرا على هذا الجهاز فأُوقف الكشف الحي. " +
                "يمكنك استعمال صور المعرض وقسم الحرارة."
        }
      }
    }

    private fun onTracks(tracks: List<Track>, imgW: Int, imgH: Int, now: Long) {
        overlay.imgW = imgW; overlay.imgH = imgH
        overlay.tracks = tracks
        val moving = tracks.count { it.moving }
        camInfo.text = if (motionMode)
            "متتبَّع الآن: ${tracks.size} • يتحرك: $moving • أحداث حركة: ${tracker.motionEvents}"
        else
            "أشياء مكتشفة: ${tracks.size}" +
                if (tracks.isNotEmpty()) " — " + tracks.joinToString("، ") {
                    "${it.label} ${(it.confidence * 100).toInt()}%"
                } else ""
        // تنبيه منطقة الحركة
        val zone = overlay.zone
        val alert = zone != null && tracks.any { it.moving && zone.containsCenterOf(it.box) }
        overlay.zoneAlert = alert
        if (alert && now - lastZoneAlertMs > 4000) {
            lastZoneAlertMs = now
            addHistory("تنبيه حركة داخل المنطقة المحددة")
            try {
                val vib = getSystemService(Vibrator::class.java)
                if (Build.VERSION.SDK_INT >= 26)
                    vib?.vibrate(VibrationEffect.createOneShot(250, VibrationEffect.DEFAULT_AMPLITUDE))
                else @Suppress("DEPRECATION") vib?.vibrate(250)
                ToneGenerator(AudioManager.STREAM_NOTIFICATION, 80)
                    .startTone(ToneGenerator.TONE_PROP_BEEP, 200)
            } catch (e: Exception) { }
            toast("⚠ حركة داخل منطقة التنبيه!")
        }
        overlay.invalidate()
    }

    private val poseOrder = listOf(
        PoseLandmark.NOSE, PoseLandmark.LEFT_SHOULDER, PoseLandmark.RIGHT_SHOULDER,
        PoseLandmark.LEFT_ELBOW, PoseLandmark.RIGHT_ELBOW,
        PoseLandmark.LEFT_WRIST, PoseLandmark.RIGHT_WRIST,
        PoseLandmark.LEFT_HIP, PoseLandmark.RIGHT_HIP,
        PoseLandmark.LEFT_KNEE, PoseLandmark.RIGHT_KNEE,
        PoseLandmark.LEFT_ANKLE, PoseLandmark.RIGHT_ANKLE,
    )
    private val posePairs = listOf(
        1 to 2, 1 to 3, 3 to 5, 2 to 4, 4 to 6, 1 to 7, 2 to 8,
        7 to 8, 7 to 9, 9 to 11, 8 to 10, 10 to 12, 0 to 1, 0 to 2,
    )

    private fun onPose(landmarks: List<PoseLandmark>, imgW: Int, imgH: Int) {
        if (landmarks.isEmpty()) {
            runOnUiThread { overlay.posePoints = emptyList(); overlay.invalidate() }
            return
        }
        val byType = landmarks.associateBy { it.landmarkType }
        val points = poseOrder.map { type ->
            val lm = byType[type]
            if (lm == null || lm.inFrameLikelihood < 0.4f) (-1f to -1f)
            else (lm.position.x / imgW) to (lm.position.y / imgH)
        }
        val lines = posePairs.filter { (a, b) ->
            points[a].first >= 0 && points[b].first >= 0
        }
        runOnUiThread {
            overlay.posePoints = points; overlay.poseLines = lines; overlay.invalidate()
        }
    }

    // ---------- تحليل صورة من المعرض ----------
    private fun analyzeGalleryImage(uri: Uri) {
        try {
            val bmp = decodeSampled(uri, 1280) ?: run { toast("تعذّر قراءة الصورة."); return }
            val input = InputImage.fromBitmap(bmp, 0)
            val singleDetector = SafeInit.create {
                ObjectDetection.getClient(
                    ObjectDetectorOptions.Builder()
                        .setDetectorMode(ObjectDetectorOptions.SINGLE_IMAGE_MODE)
                        .enableMultipleObjects().enableClassification().build()
                )
            } ?: run {
                toast("تعذّر تشغيل نموذج كشف الأشياء على هذا الجهاز.")
                return
            }
            singleDetector.process(input).addOnSuccessListener { objects ->
                val drawn = bmp.copy(Bitmap.Config.ARGB_8888, true)
                val canvas = Canvas(drawn)
                val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE; strokeWidth = maxOf(4f, bmp.width / 200f)
                    color = accent
                }
                val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.WHITE; textSize = maxOf(28f, bmp.width / 28f)
                    isFakeBoldText = true; setShadowLayer(6f, 0f, 0f, Color.BLACK)
                }
                val names = mutableListOf<String>()
                for (o in objects) {
                    val b = o.boundingBox
                    canvas.drawRect(RectF(b), paint)
                    val label = o.labels.maxByOrNull { it.confidence }
                    val name = label?.let { Labels.ar(it.text) } ?: "شيء"
                    val pct = ((label?.confidence ?: 0f) * 100).toInt()
                    names.add("$name $pct%")
                    canvas.drawText("$name $pct%", b.left + 6f, maxOf(tp.textSize, b.top - 8f), tp)
                }
                val labeler = imageLabeler
                if (labeler == null) {
                    showGalleryResult(drawn, names, "")
                    return@addOnSuccessListener
                }
                labeler.process(input).addOnSuccessListener { labels ->
                    val tags = labels.take(8).joinToString("  •  ") {
                        "${Labels.ar(it.text)} ${(it.confidence * 100).toInt()}%"
                    }
                    showGalleryResult(drawn, names, tags)
                    addHistory("صورة معرض: أشياء [${names.joinToString("، ").ifEmpty { "لا شيء" }}] وسوم [$tags]")
                }.addOnFailureListener { showGalleryResult(drawn, names, "") }
            }.addOnFailureListener { toast("فشل تحليل الصورة: ${it.message}") }
        } catch (e: Exception) {
            toast("تعذّر تحليل الصورة: ${e.message}")
        }
    }

    private fun decodeSampled(uri: Uri, maxDim: Int): Bitmap? {
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
        var sample = 1
        while (maxOf(opts.outWidth, opts.outHeight) / sample > maxDim) sample *= 2
        val o2 = BitmapFactory.Options().apply { inSampleSize = sample }
        return contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, o2) }
    }

    private fun showGalleryResult(bmp: Bitmap, names: List<String>, tags: String) {
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setBackgroundColor(bg); setPadding(24, 24, 24, 24)
        }
        layout.addView(ImageView(this).apply {
            setImageBitmap(bmp); adjustViewBounds = true
            layoutParams = LinearLayout.LayoutParams(-1, 0, 1f)
        })
        layout.addView(TextView(this).apply {
            text = "الأشياء المكتشفة (${names.size}): " +
                names.joinToString("، ").ifEmpty { "لم يُكتشف شيء واضح" } +
                "\nتصنيف الصورة: " + tags.ifEmpty { "لا وسوم واثقة" }
            setTextColor(Color.WHITE); textSize = 16f; setPadding(8, 16, 8, 16)
        })
        val dialog = android.app.AlertDialog.Builder(this).setView(layout)
            .setPositiveButton("إغلاق", null).create()
        layout.addView(btn("مشاركة التقرير") {
            shareText("تقرير عين وقاص الذكية\nالأشياء: ${names.joinToString("، ")}\nالتصنيف: $tags")
        })
        dialog.show()
    }

    // ---------- صفحة الحرارة ----------
    private fun buildTempPage(): View {
        val scroll = ScrollView(this)
        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setPadding(28, 20, 28, 28)
        }
        page.addView(TextView(this).apply {
            text = "🌡 درجة حرارة الجسم"
            textSize = 22f; setTextColor(Color.WHITE); typeface = Typeface.DEFAULT_BOLD
        })
        page.addView(TextView(this).apply {
            text = "بصراحة: كاميرا الهاتف العادية لا تقيس حرارة الجسم، ولا يخترع هذا التطبيق رقمًا منها. " +
                "القياس الحقيقي يكون بمقياس حرارة: اربط مقياس بلوتوث قياسيًا فتصل قراءته تلقائيًا، " +
                "أو أدخل قراءة مقياسك يدويًا، وسيصنّفها التطبيق ويسجّلها ويرسمها. " +
                "التصنيف إرشادي وليس تشخيصًا طبيًا."
            setTextColor(gold); textSize = 15f; setPadding(0, 14, 0, 18)
        })
        val input = EditText(this).apply {
            hint = "قراءة المقياس بالمئوية — مثال 37.2"
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
            setTextColor(Color.WHITE); setHintTextColor(Color.GRAY); textSize = 18f
        }
        page.addView(input)
        page.addView(btn("➕ إضافة القراءة اليدوية") {
            val v = input.text.toString().toDoubleOrNull()
            if (v == null) toast("أدخل رقمًا صحيحًا مثل 37.2")
            else { addTempRecord(v, "يدوي"); input.text.clear() }
        })
        page.addView(btn("🔵 ربط مقياس حرارة بلوتوث") {
            val perms = if (Build.VERSION.SDK_INT >= 31)
                arrayOf(Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT)
            else arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)
            if (perms.all { ContextCompat.checkSelfPermission(this, it) ==
                    PackageManager.PERMISSION_GRANTED })
                try { ble.startScan() } catch (e: Throwable) {
                    toast("تعذّر بدء بحث البلوتوث على هذا الجهاز.")
                }
            else blePermLauncher.launch(perms)
        })
        tempStatus = TextView(this).apply {
            text = "حالة المقياس: غير مربوط."
            setTextColor(accent); textSize = 14f; setPadding(0, 12, 0, 6)
        }
        page.addView(tempStatus)
        tempResult = TextView(this).apply {
            text = "لا قراءة بعد."
            setTextColor(Color.WHITE); textSize = 20f; typeface = Typeface.DEFAULT_BOLD
            setPadding(0, 10, 0, 10)
        }
        page.addView(tempResult)
        tempChart = TempChartView(this)
        page.addView(tempChart, LinearLayout.LayoutParams(-1, 520))
        tempList = TextView(this).apply {
            setTextColor(Color.WHITE); textSize = 15f; setPadding(0, 16, 0, 16)
        }
        page.addView(tempList)
        page.addView(btn("🗑 حذف سجل الحرارة") {
            prefs.edit().remove("temp_records").apply(); refreshTemp()
            toast("حُذف سجل الحرارة.")
        })
        scroll.addView(page)
        return scroll
    }

    private fun tempRecords(): List<TempRecord> =
        (prefs.getString("temp_records", "") ?: "")
            .split("\n").mapNotNull { TempRecord.parse(it) }

    private fun addTempRecord(celsius: Double, source: String) {
        val cls = TempLogic.classify(celsius)
        if (cls == TempClass.INVALID) {
            toast("قراءة غير صالحة: أدخل قيمة بين 30 و45 درجة مئوية."); return
        }
        val rec = TempRecord(System.currentTimeMillis(), celsius, source)
        val all = tempRecords() + rec
        prefs.edit().putString("temp_records",
            all.joinToString("\n") { it.serialize() }).apply()
        addHistory("حرارة ${"%.1f".format(celsius)}°م (${cls.ar}) — $source")
        refreshTemp()
        toast("سُجّلت الحرارة: ${"%.1f".format(celsius)}°م — ${cls.ar}")
    }

    private fun refreshTemp() {
        if (!::tempChart.isInitialized) return
        val records = tempRecords()
        tempChart.records = records; tempChart.invalidate()
        val last = records.maxByOrNull { it.timeMs }
        if (last == null) {
            tempResult.text = "لا قراءة بعد."
            tempList.text = ""
            return
        }
        val cls = TempLogic.classify(last.celsius)
        tempResult.text = "آخر قراءة: ${"%.1f".format(last.celsius)}°م " +
            "(${"%.1f".format(TempLogic.toFahrenheit(last.celsius))}°ف) — ${cls.ar}\n" +
            TempLogic.advice(cls)
        tempResult.setTextColor(when (cls) {
            TempClass.NORMAL -> green
            TempClass.ELEVATED -> gold
            TempClass.FEVER, TempClass.HIGH_FEVER -> Color.rgb(248, 113, 113)
            else -> accent
        })
        val fmt = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
        tempList.text = records.sortedByDescending { it.timeMs }.take(30).joinToString("\n") {
            "• ${fmt.format(Date(it.timeMs))} — ${"%.1f".format(it.celsius)}°م " +
                "(${TempLogic.classify(it.celsius).ar}) — ${it.source}"
        }
    }

    // ---------- السجل والحقوق ----------
    private fun addHistory(entry: String) {
        val fmt = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
        val line = "${fmt.format(Date())} — $entry"
        val old = prefs.getString("history", "") ?: ""
        val lines = (listOf(line) + old.split("\n").filter { it.isNotBlank() }).take(200)
        prefs.edit().putString("history", lines.joinToString("\n")).apply()
    }

    private fun buildHistoryPage(): View {
        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setPadding(28, 20, 28, 28)
        }
        page.addView(TextView(this).apply {
            text = "🗂 سجل النتائج"; textSize = 22f
            setTextColor(Color.WHITE); typeface = Typeface.DEFAULT_BOLD
        })
        val scroll = ScrollView(this)
        historyText = TextView(this).apply {
            setTextColor(Color.WHITE); textSize = 15f; setPadding(0, 16, 0, 16)
        }
        scroll.addView(historyText)
        page.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        page.addView(btn("📤 مشاركة تقرير كامل") {
            val temps = tempRecords().sortedByDescending { it.timeMs }.take(10)
                .joinToString("\n") {
                    "${"%.1f".format(it.celsius)}°م (${TempLogic.classify(it.celsius).ar}) — ${it.source}"
                }
            shareText("تقرير عين وقاص الذكية\n\nآخر قراءات الحرارة:\n" +
                temps.ifEmpty { "لا قراءات" } +
                "\n\nالسجل:\n" + (prefs.getString("history", "") ?: "فارغ") +
                "\n\nالمطوّر: وقاص عباس جاويش — تيك توك @7_upu")
        })
        page.addView(btn("🗑 حذف السجل") {
            prefs.edit().remove("history").apply(); refreshHistory()
        })
        return page
    }

    private fun refreshHistory() {
        if (!::historyText.isInitialized) return
        val h = prefs.getString("history", "") ?: ""
        historyText.text = h.ifEmpty { "السجل فارغ بعد. حلّل صورة أو سجّل حرارة أو فعّل تنبيه حركة." }
    }

    private fun buildAboutPage(): View {
        val scroll = ScrollView(this)
        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setPadding(32, 28, 32, 32)
        }
        page.addView(TextView(this).apply {
            text = "👁 عين وقاص الذكية\nالإصدار 1.0.1"
            textSize = 24f; setTextColor(Color.WHITE); typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
        })
        page.addView(TextView(this).apply {
            text = "\nكشف الأشياء وتصنيف الصور وتتبع الحركة ووضعية الجسم " +
                "بنماذج ML Kit تعمل على جهازك دون إرسال صورك إلى أي خادم.\n\n" +
                "درجة حرارة الجسم تُقاس بمقياس حرارة حقيقي (بلوتوث أو إدخال يدوي)؛ " +
                "كاميرا الهاتف العادية لا تقيس الحرارة، وتصنيف القراءات إرشادي لا تشخيص طبي.\n\n" +
                "المطوّر: وقاص عباس جاويش\n" +
                "البريد: wjaweesh@gmail.com\n" +
                "تيك توك: @7_upu\n\n" +
                "© 2026 وقاص عباس جاويش — جميع الحقوق محفوظة."
            setTextColor(Color.WHITE); textSize = 17f
        })
        scroll.addView(page)
        return scroll
    }

    private fun shareText(text: String) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "تقرير عين وقاص الذكية")
            putExtra(Intent.EXTRA_TEXT, text)
        }
        try {
            startActivity(Intent.createChooser(intent, "مشاركة التقرير"))
        } catch (e: Throwable) {
            toast("لا تطبيق متاحًا للمشاركة على هذا الجهاز.")
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        if (::ble.isInitialized) try { ble.close() } catch (ignored: Throwable) { }
        try { analysisExecutor.shutdown() } catch (ignored: Throwable) { }
    }
}
