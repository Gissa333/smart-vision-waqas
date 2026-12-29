// © 2026 وقاص عباس جاويش — جميع الحقوق محفوظة.
package com.waqas.smartvision

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.media.ToneGenerator
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.speech.tts.TextToSpeech
import android.os.Bundle
import android.os.VibrationEffect
import android.os.Vibrator
import android.text.InputType
import android.util.Size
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
import androidx.camera.core.Camera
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
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetectorOptions
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.googlecode.tesseract.android.TessBaseAPI
import java.io.BufferedReader
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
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
    private var mode = "detect" // detect|motion|text|barcode|faces|colors
    private var soundOn = true
    private var nightOn = false
    private var camera: Camera? = null
    private var tts: TextToSpeech? = null
    private var lastSpoken = ""
    private var lastSpeakMs = 0L
    @Volatile private var lastFrame: Bitmap? = null
    @Volatile private var lastFrameMs = 0L
    private var lastOcrText = ""
    private var lastBarcode = ""
    private var lastFaces: List<BoxF> = emptyList()
    private var lastGalleryUri: Uri? = null
    private var lastGalleryBmp: Bitmap? = null
    private var sourceTextInput: EditText? = null
    private var sourceUrlInput: EditText? = null
    private var sourceResultsBox: LinearLayout? = null
    private var sourceStatus: TextView? = null
    private var sourceImageUri: Uri? = null
    private var aiTextInput: EditText? = null
    private var aiResultBox: LinearLayout? = null
    private var aiStatus: TextView? = null
    private var poseEnabled = true
    private var zoneEdit = false
    private val tracker = Tracker()
    private val analysisExecutor = Executors.newSingleThreadExecutor()
    @Volatile private var analyzing = false
    private var lastLabelMs = 0L
    private var lastZoneAlertMs = 0L
    private var colorCandidate = ""
    private var colorStreak = 0

    // تهيئة آمنة: إن تعذّر نموذج ML Kit على الجهاز يفتح التطبيق واجهته
    // برسالة واضحة بدل الانهيار عند بدء التشغيل.
    private val objectDetector by lazy {
        SafeInit.create { ObjectDetection.getClient(
            ObjectDetectorOptions.Builder()
                .setDetectorMode(ObjectDetectorOptions.SINGLE_IMAGE_MODE) // دقة أعلى من وضع البث
                .enableMultipleObjects()
                .enableClassification()
                .build()
        ) }
    }
    private val imageLabeler by lazy {
        SafeInit.create {
            ImageLabeling.getClient(
                ImageLabelerOptions.Builder().setConfidenceThreshold(0.65f).build()
            )
        }
    }
    // مصنّف قصاصات الإطارات: عتبة عالية حتى لا تُخترع أسماء وهمية
    private val cropLabeler by lazy {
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
    private val textRecognizer by lazy {
        SafeInit.create { TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS) }
    }
    private val barcodeScanner by lazy {
        SafeInit.create { BarcodeScanning.getClient() }
    }
    private val faceDetector by lazy {
        SafeInit.create { FaceDetection.getClient(
            FaceDetectorOptions.Builder()
                .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_FAST)
                .setMinFaceSize(0.12f).build()) }
    }
    @Volatile private var tess: TessBaseAPI? = null
    @Volatile private var tessFailed = false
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
    private val sourceImageLauncher =
        registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
            if (uri != null) {
                sourceImageUri = uri
                sourceStatus?.text = "اختيرت صورة. اضغط «ابحث عكسيًا» لعرض الصور المشابهة وأماكن نشرها."
            }
        }

    private val aiImageLauncher =
        registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
            if (uri != null) analyzeAiImage(uri)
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
            text = "كشف وتصنيف وتتبع ونص وباركود ووجوه وألوان ومصدر وكشف توليد"
            textSize = 13f; setTextColor(accent); gravity = Gravity.CENTER
            setPadding(16, 0, 16, 14)
        })
        content = FrameLayout(this)
        root.addView(content, LinearLayout.LayoutParams(-1, 0, 1f))

        pages["camera"] = buildCameraPage()
        pages["temp"] = buildTempPage()
        pages["history"] = buildHistoryPage()
        pages["source"] = buildSourcePage()
        pages["ai"] = buildAiPage()
        pages["about"] = buildAboutPage()
        pages.values.forEach { content.addView(it) }

        val tabs = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        listOf("camera" to "📷 الكاميرا", "source" to "🔎 المصدر", "ai" to "🤖 التوليد", "temp" to "🌡 الحرارة",
            "history" to "🗂 السجل", "about" to "© الحقوق").forEach { (key, title) ->
            val b = Button(this).apply {
                text = title; textSize = 13f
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
        val modeButtons = mutableMapOf<String, Button>()
        fun paintModes() {
            modeButtons.forEach { (k, b) ->
                b.setBackgroundColor(if (mode == k) accent else card)
                b.setTextColor(if (mode == k) Color.BLACK else Color.WHITE)
            }
            motionMode = mode == "motion"
        }
        val modeDefs = listOf(
            "detect" to "🔍 كشف", "motion" to "🏃 حركة", "text" to "🔤 نص",
            "barcode" to "▦ باركود", "faces" to "🙂 وجوه", "colors" to "🎨 ألوان")
        for (chunk in modeDefs.chunked(3)) {
            val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            for ((key, title) in chunk) {
                val b = btn(title) { mode = key; paintModes()
                    overlay.faces = emptyList(); overlay.invalidate() }
                modeButtons[key] = b
                row.addView(b, LinearLayout.LayoutParams(0, -2, 1f))
            }
            page.addView(row)
        }
        paintModes()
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
            if (zoneEdit) { mode = "motion"; paintModes() }
        }
        row2.addView(poseBtn, LinearLayout.LayoutParams(0, -2, 1f))
        row2.addView(zoneBtn, LinearLayout.LayoutParams(0, -2, 1f))
        row2.addView(btn("↺ تصفير العدّاد") {
            tracker.reset(); overlay.tracks = emptyList(); overlay.invalidate()
            toast("صُفّر عدّاد الحركة والمسارات.")
        }, LinearLayout.LayoutParams(0, -2, 1f))
        page.addView(row2)
        val row3 = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val soundBtn = btn("🔊 الصوت: يعمل") { }
        soundBtn.setOnClickListener {
            soundOn = !soundOn
            soundBtn.text = if (soundOn) "🔊 الصوت: يعمل" else "🔇 الصوت: صامت"
            if (!soundOn) tts?.stop()
        }
        val nightBtn = btn("🌙 ليلي/كشاف") { }
        nightBtn.setOnClickListener {
            nightOn = !nightOn
            val cam = camera
            if (cam == null || !cam.cameraInfo.hasFlashUnit()) {
                nightOn = false; toast("لا كشاف متاحًا في هذه الكاميرا.")
            } else {
                try { cam.cameraControl.enableTorch(nightOn) } catch (e: Throwable) { }
                nightBtn.text = if (nightOn) "🌙 الليلي: يعمل" else "🌙 ليلي/كشاف"
                toast(if (nightOn) "وضع المراقبة الليلي: الكشاف يعمل." else "أُطفئ الكشاف.")
            }
        }
        row3.addView(soundBtn, LinearLayout.LayoutParams(0, -2, 1f))
        row3.addView(nightBtn, LinearLayout.LayoutParams(0, -2, 1f))
        row3.addView(btn("📸 لقطة مؤطرة") { saveFramedSnapshot() },
            LinearLayout.LayoutParams(0, -2, 1f))
        page.addView(row3)
        val row4 = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        row4.addView(btn("📋 نسخ النص/الباركود") {
            val txt = when (mode) { "barcode" -> lastBarcode else -> lastOcrText }
            if (txt.isBlank()) toast("لا نص أو باركود مقروء بعد.")
            else { copyText(txt); toast("نُسخ إلى الحافظة.") }
        }, LinearLayout.LayoutParams(0, -2, 1f))
        row4.addView(btn("🔎 مصدر النص") {
            if (lastOcrText.isBlank()) toast("اقرأ نصًا أولًا في وضع النص.")
            else { showPage("source"); sourceTextInput?.setText(lastOcrText); startSourceTextSearch() }
        }, LinearLayout.LayoutParams(0, -2, 1f))
        row4.addView(btn("🙂 لقطة وجه") { saveFaceSnapshot() },
            LinearLayout.LayoutParams(0, -2, 1f))
        page.addView(row4)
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
                .setTargetResolution(Size(1920, 1080)) // تحليل أعلى دقة
                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                .build()
            analysis.setAnalyzer(analysisExecutor) { proxy -> analyzeFrame(proxy) }
            val selector = if (frontCamera) CameraSelector.DEFAULT_FRONT_CAMERA
                else CameraSelector.DEFAULT_BACK_CAMERA
            try {
                provider.unbindAll()
                camera = provider.bindToLifecycle(this, selector, preview, analysis)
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
        // حفظ إطار حديث للقطات والألوان وقراءة العربية
        if (now - lastFrameMs > 600) {
            lastFrameMs = now
            try {
                val bmp = proxy.toBitmap()
                val rotated = if (rotation == 0) bmp else {
                    val m = android.graphics.Matrix().apply { postRotate(rotation.toFloat()) }
                    Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, m, true)
                }
                lastFrame = if (frontCamera) {
                    val m = android.graphics.Matrix().apply { postScale(-1f, 1f) }
                    Bitmap.createBitmap(rotated, 0, 0, rotated.width, rotated.height, m, true)
                } else rotated
            } catch (e: Throwable) { }
        }

        var pending = 1
        fun done() { if (--pending == 0) { analyzing = false; proxy.close() } }

        when (mode) {
            "text" -> {
                if (now - lastLabelMs < 1800) { analyzing = false; proxy.close(); return }
                lastLabelMs = now
                val bmp = lastFrame
                val recognizer = textRecognizer
                if (recognizer != null) {
                    pending++
                    recognizer.process(input)
                        .addOnSuccessListener { result ->
                            val latin = result.text.trim()
                            // العربية بـTesseract في خيط التحليل نفسه
                            Thread {
                                val arabic = bmp?.let { ocrArabic(it) } ?: ""
                                val combined = listOf(arabic, latin)
                                    .filter { it.isNotBlank() }.distinct().joinToString("\n")
                                runOnUiThread {
                                    if (combined.isNotBlank()) {
                                        lastOcrText = combined
                                        camInfo.text = "النص المقروء:"
                                        labelsText.text = combined
                                    } else {
                                        camInfo.text = "وجّه الكاميرا نحو نص واضح وقريب…"
                                    }
                                }
                            }.start()
                        }
                        .addOnCompleteListener { done() }
                } else if (bmp != null) {
                    Thread {
                        val arabic = ocrArabic(bmp)
                        runOnUiThread {
                            if (arabic.isNotBlank()) {
                                lastOcrText = arabic; labelsText.text = arabic
                                camInfo.text = "النص المقروء:"
                            }
                        }
                    }.start()
                }
                done(); return
            }
            "barcode" -> {
                val scanner = barcodeScanner
                if (scanner == null) {
                    analyzing = false; proxy.close()
                    runOnUiThread { camInfo.text = "تعذّر تشغيل قارئ الباركود: " +
                        (SafeInit.lastError ?: "سبب غير معروف") }
                    return
                }
                scanner.process(input)
                    .addOnSuccessListener { codes ->
                        val first = codes.firstOrNull()
                        runOnUiThread {
                            if (first == null) {
                                camInfo.text = "وجّه الكاميرا نحو باركود أو رمز QR…"
                            } else {
                                val value = first.rawValue ?: first.displayValue ?: ""
                                lastBarcode = value
                                val kind = when (first.format) {
                                    Barcode.FORMAT_QR_CODE -> "QR"
                                    Barcode.FORMAT_EAN_13, Barcode.FORMAT_EAN_8 -> "EAN"
                                    Barcode.FORMAT_UPC_A, Barcode.FORMAT_UPC_E -> "UPC"
                                    Barcode.FORMAT_CODE_128, Barcode.FORMAT_CODE_39 -> "Code"
                                    else -> "باركود"
                                }
                                camInfo.text = "قُرئ $kind:"
                                labelsText.text = value
                                if (value != lastSpoken) speak("قُرئ باركود")
                                addHistoryOnce("باركود $kind: $value")
                            }
                        }
                    }
                    .addOnCompleteListener { done() }
                return
            }
            "faces" -> {
                val detector = faceDetector
                if (detector == null) {
                    analyzing = false; proxy.close()
                    runOnUiThread { camInfo.text = "تعذّر تشغيل كشف الوجوه: " +
                        (SafeInit.lastError ?: "سبب غير معروف") }
                    return
                }
                detector.process(input)
                    .addOnSuccessListener { faces ->
                        val boxes = faces.map { f ->
                            val b = f.boundingBox
                            BoxF(b.left.toFloat() / imgW, b.top.toFloat() / imgH,
                                b.right.toFloat() / imgW, b.bottom.toFloat() / imgH)
                        }
                        runOnUiThread {
                            lastFaces = boxes
                            overlay.imgW = imgW; overlay.imgH = imgH
                            overlay.faces = boxes; overlay.tracks = emptyList()
                            overlay.invalidate()
                            camInfo.text = "وجوه مكتشفة: ${boxes.size} (كشف وعدد فقط، دون تعرف على الهوية)"
                            labelsText.text = if (boxes.isEmpty()) "وجّه الكاميرا نحو وجه…"
                                else "اضغط «لقطة وجه» لحفظ لقطة مؤطرة في المعرض."
                        }
                    }
                    .addOnCompleteListener { done() }
                return
            }
            "colors" -> {
                analyzing = false; proxy.close()
                val bmp = lastFrame ?: return
                // متوسط لون منطقة المركز
                val cx = bmp.width / 2; val cy = bmp.height / 2
                val rad = maxOf(4, minOf(bmp.width, bmp.height) / 20)
                var r = 0L; var g = 0L; var b = 0L; var n = 0
                var yy = cy - rad
                while (yy <= cy + rad) {
                    var xx = cx - rad
                    while (xx <= cx + rad) {
                        if (xx in 0 until bmp.width && yy in 0 until bmp.height) {
                            val px = bmp.getPixel(xx, yy)
                            r += Color.red(px); g += Color.green(px); b += Color.blue(px); n++
                        }
                        xx += 4
                    }
                    yy += 4
                }
                if (n > 0) {
                    val rr = (r / n).toInt(); val gg = (g / n).toInt(); val bb = (b / n).toInt()
                    val name = ColorLogic.nameAr(rr, gg, bb)
                    runOnUiThread {
                        camInfo.text = "لون مركز الصورة: $name"
                        labelsText.text = "RGB($rr, $gg, $bb) — وجّه مركز الكاميرا نحو اللون المطلوب."
                        if (name == colorCandidate) colorStreak++
                        else { colorCandidate = name; colorStreak = 1 }
                        if (colorStreak == 3) speak(name)
                    }
                }
                return
            }
        }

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
                    // وسوم المشهد للعرض فقط، ولا تسمّي أي إطار أبدًا
                    val txt = labels.take(6).joinToString("  •  ") {
                        "${Labels.ar(it.text)} ${(it.confidence * 100).toInt()}%"
                    }
                    runOnUiThread {
                        labelsText.text = if (txt.isEmpty()) "تصنيف المشهد: لا وسوم واثقة بعد."
                            else "تصنيف المشهد: $txt"
                    }
                }
                .addOnCompleteListener { done() }
        }
        val detector = objectDetector
        if (detector == null) {
            analyzing = false; proxy.close()
            runOnUiThread {
                camInfo.text = "تعذّر تشغيل نموذج كشف الأشياء: " +
                    (SafeInit.lastError ?: "سبب غير معروف")
            }
            return
        }
        detector.process(input)
            .addOnSuccessListener { objects ->
                pending++
                labelCrops(lastFrame, objects.map { it.boundingBox }, imgW, imgH,
                    frontCamera) { cropLabels ->
                    val dets = Nms.filter(objects.mapIndexed { i, o ->
                        val b = o.boundingBox
                        val coarse = o.labels.maxByOrNull { it.confidence }
                            ?.let { it.text to it.confidence }
                        val pair = cropLabels.getOrElse(i) { emptyList<Pair<String, Float>>() to emptyList() }
                        val named = NameLogic.pick(pair.first, coarse, pair.second,
                            (b.width().toFloat() / imgW) * (b.height().toFloat() / imgH))
                        Detection(
                            BoxF(b.left.toFloat() / imgW, b.top.toFloat() / imgH,
                                b.right.toFloat() / imgW, b.bottom.toFloat() / imgH),
                            named.name, named.confidence, named.approximate, named.certain
                        )
                    })
                    val tracks = tracker.update(dets, now)
                    runOnUiThread { onTracks(tracks, imgW, imgH, now) }
                    done()
                }
            }
            .addOnCompleteListener { done() }
      } catch (e: Throwable) {
        analyzing = false
        analysisDisabled = true
        try { proxy.close() } catch (ignored: Throwable) { }
        runOnUiThread {
            camInfo.text = "تعذّر تحليل الكاميرا على هذا الجهاز فأُوقف الكشف الحي. " +
                "يمكنك استعمال صور المعرض وقسم الحرارة."
        }
      }
    }


    /**
     * تصنيف مزدوج لكل إطار: قصاصة ضيقة وسياق أوسع حوله، ولا اسم
     * إلا باتفاقهما أو هامش واضح (NameLogic). القصاصة الصغيرة أو
     * المشوشة أو المعتمة تُرفض فلا تُسمّى. يعيد لكل إطار زوج
     * (وسوم الضيقة، وسوم السياق).
     */
    private fun labelCrops(
        bmp: Bitmap?, boxes: List<Rect>, imgW: Int, imgH: Int, flipX: Boolean,
        cb: (List<Pair<List<Pair<String, Float>>, List<Pair<String, Float>>>>) -> Unit,
    ) {
        val labeler = cropLabeler
        if (bmp == null || labeler == null || boxes.isEmpty()) {
            cb(boxes.map { emptyList<Pair<String, Float>>() to emptyList() }); return
        }
        val results = MutableList(boxes.size) {
            emptyList<Pair<String, Float>>() to emptyList<Pair<String, Float>>()
        }
        fun cropOf(b: Rect, padFrac: Float): Bitmap? {
            val padX = (b.width() * padFrac).toInt(); val padY = (b.height() * padFrac).toInt()
            var l = ((b.left - padX).toFloat() / imgW * bmp.width).toInt()
            var r = ((b.right + padX).toFloat() / imgW * bmp.width).toInt()
            if (flipX) { val nl = bmp.width - r; r = bmp.width - l; l = nl }
            val t = ((b.top - padY).toFloat() / imgH * bmp.height).toInt()
            val bot = ((b.bottom + padY).toFloat() / imgH * bmp.height).toInt()
            l = l.coerceIn(0, bmp.width - 1); r = r.coerceIn(l + 1, bmp.width)
            val tt = t.coerceIn(0, bmp.height - 1); val bb = bot.coerceIn(tt + 1, bmp.height)
            if (r - l < 2 || bb - tt < 2) return null
            return Bitmap.createBitmap(bmp, l, tt, r - l, bb - tt)
        }
        fun qualityOk(crop: Bitmap): Boolean {
            // عينة رمادية مصغرة لقياس الحدة والإضاءة قبل التصنيف
            val w = minOf(96, crop.width); val h = minOf(96, crop.height)
            val small = Bitmap.createScaledBitmap(crop, w, h, true)
            val gray = IntArray(w * h); var bright = 0.0
            for (y in 0 until h) for (x in 0 until w) {
                val px = small.getPixel(x, y)
                val g = (Color.red(px) * 299 + Color.green(px) * 587 +
                    Color.blue(px) * 114) / 1000
                gray[y * w + x] = g; bright += g
            }
            return CropQuality.usable(crop.width, crop.height,
                CropQuality.sharpness(gray, w, h), bright / (w * h))
        }
        fun classify(crop: Bitmap, done: (List<Pair<String, Float>>) -> Unit) {
            var img = crop
            if (img.width < 320 || img.height < 320) {
                val scale = maxOf(320f / img.width, 320f / img.height)
                img = Bitmap.createScaledBitmap(img,
                    (img.width * scale).toInt().coerceAtLeast(1),
                    (img.height * scale).toInt().coerceAtLeast(1), true)
            }
            labeler.process(InputImage.fromBitmap(img, 0))
                .addOnSuccessListener { labels ->
                    done(labels.map { it.text to it.confidence })
                }
                .addOnFailureListener { done(emptyList()) }
        }
        fun step(i: Int) {
            if (i >= boxes.size) { cb(results); return }
            try {
                val tight = cropOf(boxes[i], 0.08f)
                if (tight == null || !qualityOk(tight)) { step(i + 1); return }
                classify(tight) { tightLabels ->
                    val context = cropOf(boxes[i], 0.45f)
                    if (context == null) {
                        results[i] = tightLabels to emptyList(); step(i + 1)
                    } else classify(context) { contextLabels ->
                        results[i] = tightLabels to contextLabels; step(i + 1)
                    }
                }
            } catch (e: Throwable) { step(i + 1) }
        }
        step(0)
    }

    private fun onTracks(tracks: List<Track>, imgW: Int, imgH: Int, now: Long) {
        overlay.imgW = imgW; overlay.imgH = imgH
        overlay.tracks = tracks
        val moving = tracks.count { it.moving }
        camInfo.text = if (motionMode)
            "متتبَّع الآن: ${tracks.size} • يتحرك: $moving • أحداث حركة: ${tracker.motionEvents}"
        else
            "أشياء مكتشفة: ${tracks.size}" +
                tracks.mapNotNull { it.confirmedLabel }.let {
                    if (it.isNotEmpty()) " — " + CountLogic.describe(it) else ""
                }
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
        // النطق لحظة ثبات الاسم بالتصويت فقط، لا كل نتيجة عابرة
        if (!motionMode)
            tracks.filter { it.justConfirmed }
                .maxByOrNull { it.confidence }?.confirmedLabel?.let { speak(it) }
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
            lastGalleryUri = uri; lastGalleryBmp = bmp
            val input = InputImage.fromBitmap(bmp, 0)
            val singleDetector = SafeInit.create {
                ObjectDetection.getClient(
                    ObjectDetectorOptions.Builder()
                        .setDetectorMode(ObjectDetectorOptions.SINGLE_IMAGE_MODE)
                        .enableMultipleObjects().enableClassification().build()
                )
            } ?: run {
                toast("تعذّر تشغيل نموذج كشف الأشياء: ${SafeInit.lastError ?: "سبب غير معروف"}")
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
                labelCrops(bmp, objects.map { it.boundingBox }, bmp.width, bmp.height,
                    false) { cropLabels ->
                val names = mutableListOf<String>()
                for ((i, o) in objects.withIndex()) {
                    val b = o.boundingBox
                    canvas.drawRect(RectF(b), paint)
                    val coarse = o.labels.maxByOrNull { it.confidence }
                        ?.let { it.text to it.confidence }
                    val pair = cropLabels.getOrElse(i) { emptyList<Pair<String, Float>>() to emptyList() }
                    val named = NameLogic.pick(pair.first, coarse, pair.second,
                        (b.width().toFloat() / bmp.width) * (b.height().toFloat() / bmp.height))
                    val shown = if (named.certain)
                        "${named.name} ${(named.confidence * 100).toInt()}%" else named.name
                    names.add(shown)
                    canvas.drawText(shown, b.left + 6f, maxOf(tp.textSize, b.top - 8f), tp)
                }
                // قراءة نص وباركود ووجوه ولون من الصورة نفسها
                Thread {
                    val arabic = ocrArabic(bmp)
                    runOnUiThread {
                        if (arabic.isNotBlank()) {
                            lastOcrText = arabic
                            labelsText.text = "نص الصورة: $arabic"
                        }
                    }
                }.start()
                textRecognizer?.process(input)?.addOnSuccessListener { result ->
                    val latin = result.text.trim()
                    if (latin.isNotBlank() && lastOcrText.isBlank()) lastOcrText = latin
                    else if (latin.isNotBlank() && !lastOcrText.contains(latin))
                        lastOcrText = lastOcrText + "\n" + latin
                }
                barcodeScanner?.process(input)?.addOnSuccessListener { codes ->
                    codes.firstOrNull()?.rawValue?.let { lastBarcode = it }
                }
                faceDetector?.process(input)?.addOnSuccessListener { faces ->
                    if (faces.isNotEmpty())
                        toast("وجوه في الصورة: ${faces.size} (عدد فقط، دون تعرف على الهوية)")
                }
                val labeler = imageLabeler
                if (labeler == null) {
                    showGalleryResult(drawn, names, "")
                    return@labelCrops
                }
                labeler.process(input).addOnSuccessListener { labels ->
                    val tags = labels.take(8).joinToString("  •  ") {
                        "${Labels.ar(it.text)} ${(it.confidence * 100).toInt()}%"
                    }
                    showGalleryResult(drawn, names, tags)
                    addHistory("صورة معرض: أشياء [${names.joinToString("، ").ifEmpty { "لا شيء" }}] وسوم [$tags]")
                }.addOnFailureListener { showGalleryResult(drawn, names, "") }
                }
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
            text = "الأشياء المكتشفة (${names.size}) — " +
                CountLogic.describe(names.map { it.substringBeforeLast(" ") }) + "\n" +
                names.joinToString("، ").ifEmpty { "لم يُكتشف شيء واضح" } +
                "\nتصنيف المشهد: " + tags.ifEmpty { "لا وسوم واثقة" }
            setTextColor(Color.WHITE); textSize = 16f; setPadding(8, 16, 8, 16)
        })
        val dialog = android.app.AlertDialog.Builder(this).setView(layout)
            .setPositiveButton("إغلاق", null).create()
        layout.addView(btn("📋 نسخ النص المقروء") {
            if (lastOcrText.isBlank()) toast("لا نص مقروءًا في الصورة بعد.")
            else { copyText(lastOcrText); toast("نُسخ النص.") }
        })
        layout.addView(btn("🔎 مصدر النص") {
            dialog.dismiss()
            if (lastOcrText.isBlank()) toast("لا نص مقروءًا في الصورة بعد.")
            else { showPage("source"); sourceTextInput?.setText(lastOcrText); startSourceTextSearch() }
        })
        layout.addView(btn("🔎 مصدر الصورة (بحث عكسي)") {
            dialog.dismiss(); showPage("source")
            sourceImageUri = lastGalleryUri; startSourceImageSearch()
        })
        layout.addView(btn("مشاركة التقرير") {
            shareText("تقرير عين وقاص الذكية\nالأشياء: ${names.joinToString("، ")}\nالتصنيف: $tags")
        })
        dialog.show()
    }


    // ---------- صوت ونسخ ولقطات وقراءة عربية ----------
    private var lastHistoryEntry = ""
    private fun addHistoryOnce(entry: String) {
        if (entry == lastHistoryEntry) return
        lastHistoryEntry = entry; addHistory(entry)
    }
    private fun copyText(txt: String) {
        val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("عين وقاص الذكية", txt))
    }
    private fun speak(text: String) {
        if (!soundOn || text.isBlank()) return
        val now = System.currentTimeMillis()
        if (text == lastSpoken && now - lastSpeakMs < 6000) return
        if (now - lastSpeakMs < 2500) return
        lastSpoken = text; lastSpeakMs = now
        try {
            if (tts == null) {
                tts = TextToSpeech(this) { status ->
                    if (status == TextToSpeech.SUCCESS) {
                        val ar = java.util.Locale("ar")
                        if (tts?.isLanguageAvailable(ar) ?: -1 >= TextToSpeech.LANG_AVAILABLE)
                            tts?.language = ar
                        tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "sv")
                    }
                }
            } else tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "sv")
        } catch (e: Throwable) { }
    }

    @Synchronized
    private fun ocrArabic(bmp: Bitmap): String {
        if (tessFailed) return ""
        return try {
            var api = tess
            if (api == null) {
                val dir = File(filesDir, "tesseract")
                val dataDir = File(dir, "tessdata"); dataDir.mkdirs()
                val dataFile = File(dataDir, "ara.traineddata")
                if (!dataFile.exists() || dataFile.length() == 0L) {
                    assets.open("tessdata/ara.traineddata").use { input ->
                        dataFile.outputStream().use { input.copyTo(it) }
                    }
                }
                api = TessBaseAPI()
                if (!api.init(dir.absolutePath, "ara")) {
                    tessFailed = true; return ""
                }
                api.pageSegMode = TessBaseAPI.PageSegMode.PSM_AUTO
                tess = api
            }
            val scaled = if (bmp.width > 1600)
                Bitmap.createScaledBitmap(bmp, 1600, bmp.height * 1600 / bmp.width, true) else bmp
            api.setImage(scaled)
            val text = api.utF8Text?.trim() ?: ""
            api.clear()
            // إبقاء الحروف العربية والأرقام وعلامات الترقيم فقط
            text.lines().map { it.trim() }.filter { line ->
                line.count { it in '\u0600'..'\u06FF' } >= 2
            }.joinToString("\n")
        } catch (e: Throwable) {
            tessFailed = true; ""
        }
    }

    private fun saveBitmapToGallery(bmp: Bitmap, prefix: String): Boolean {
        return try {
            val name = prefix + "-" +
                SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date()) + ".jpg"
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, name)
                put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                if (Build.VERSION.SDK_INT >= 29)
                    put(MediaStore.Images.Media.RELATIVE_PATH,
                        Environment.DIRECTORY_PICTURES + "/عين وقاص الذكية")
            }
            val uri = contentResolver.insert(
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return false
            contentResolver.openOutputStream(uri)?.use {
                bmp.compress(Bitmap.CompressFormat.JPEG, 92, it)
            } ?: return false
            true
        } catch (e: Throwable) { false }
    }

    private fun saveFramedSnapshot() {
        val bmp = lastFrame ?: run { toast("لا إطار كاميرا بعد."); return }
        val drawn = bmp.copy(Bitmap.Config.ARGB_8888, true)
        val canvas = Canvas(drawn)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = maxOf(4f, bmp.width / 180f)
            color = accent
        }
        val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE; textSize = maxOf(30f, bmp.width / 26f)
            isFakeBoldText = true; setShadowLayer(6f, 0f, 0f, Color.BLACK)
        }
        for (tr in tracker.tracks) {
            val r = RectF(tr.box.l * bmp.width, tr.box.t * bmp.height,
                tr.box.r * bmp.width, tr.box.b * bmp.height)
            canvas.drawRect(r, paint)
            canvas.drawText(
                if (tr.confirmedLabel != null)
                    "${tr.label} ${(tr.confidence * 100).toInt()}%" else tr.label,
                r.left + 8f, maxOf(tp.textSize, r.top - 10f), tp)
        }
        paint.color = Color.rgb(244, 114, 182)
        for ((i, f) in lastFaces.withIndex()) {
            val r = RectF(f.l * bmp.width, f.t * bmp.height, f.r * bmp.width, f.b * bmp.height)
            canvas.drawRect(r, paint)
            canvas.drawText("وجه ${i + 1}", r.left + 8f, maxOf(tp.textSize, r.top - 10f), tp)
        }
        canvas.drawText("عين وقاص الذكية — وقاص عباس جاويش",
            24f, bmp.height - 28f, tp)
        if (saveBitmapToGallery(drawn, "smart-vision")) {
            toast("حُفظت اللقطة المؤطرة في المعرض."); addHistory("حفظ لقطة مؤطرة في المعرض")
        } else toast("تعذّر حفظ اللقطة في المعرض.")
    }

    private fun saveFaceSnapshot() {
        val bmp = lastFrame ?: run { toast("لا إطار كاميرا بعد."); return }
        val face = lastFaces.maxByOrNull { it.w * it.h }
            ?: run { toast("لا وجه مكتشفًا الآن؛ فعّل وضع الوجوه ووجّه الكاميرا نحو وجه."); return }
        val padX = face.w * 0.25f; val padY = face.h * 0.35f
        val l = ((face.l - padX).coerceIn(0f, 1f) * bmp.width).toInt()
        val t = ((face.t - padY).coerceIn(0f, 1f) * bmp.height).toInt()
        val r = ((face.r + padX).coerceIn(0f, 1f) * bmp.width).toInt()
        val b = ((face.b + padY).coerceIn(0f, 1f) * bmp.height).toInt()
        if (r - l < 40 || b - t < 40) { toast("الوجه صغير جدًا؛ قرّب الكاميرا."); return }
        val crop = Bitmap.createBitmap(bmp, l, t, r - l, b - t)
            .copy(Bitmap.Config.ARGB_8888, true)
        val canvas = Canvas(crop)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = maxOf(5f, crop.width / 60f)
            color = Color.rgb(244, 114, 182)
        }
        canvas.drawRect(RectF(paint.strokeWidth, paint.strokeWidth,
            crop.width - paint.strokeWidth, crop.height - paint.strokeWidth), paint)
        if (saveBitmapToGallery(crop, "face")) {
            toast("حُفظت لقطة الوجه المؤطرة في المعرض.")
            addHistory("حفظ لقطة وجه مؤطرة في المعرض")
        } else toast("تعذّر حفظ لقطة الوجه.")
    }

    // ---------- مصدر الصورة والنص ----------
    private fun buildSourcePage(): View {
        val scroll = ScrollView(this)
        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setPadding(28, 20, 28, 28)
        }
        page.addView(TextView(this).apply {
            text = "🔎 مصدر الصورة والنص"; textSize = 22f
            setTextColor(Color.WHITE); typeface = Typeface.DEFAULT_BOLD
        })
        page.addView(TextView(this).apply {
            text = "ابحث عن الصور المشابهة وأماكن نشر الصورة، وعن مصادر النص وعدد مرات نشره " +
                "والحسابات التي نشرته — كل ذلك داخل التطبيق.\n" +
                "حدّ صدق: النتائج ما نُشر علنًا وفُهرس في محركات البحث فقط؛ " +
                "المنشورات الخاصة وغير المفهرسة لا تظهر. لا تعرّف على هوية أي شخص من وجهه."
            setTextColor(gold); textSize = 14f; setPadding(0, 12, 0, 16)
        })
        sourceTextInput = EditText(this).apply {
            hint = "النص المراد البحث عن مصدره…"; minLines = 3
            gravity = Gravity.TOP or Gravity.START
            setTextColor(Color.WHITE); setHintTextColor(Color.GRAY); textSize = 16f
        }
        page.addView(sourceTextInput)
        page.addView(btn("🔎 ابحث عن مصدر النص") { startSourceTextSearch() })
        sourceUrlInput = EditText(this).apply {
            hint = "أو رابط صورة منشورة https://…"
            setTextColor(Color.WHITE); setHintTextColor(Color.GRAY); textSize = 14f
        }
        page.addView(sourceUrlInput)
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        row.addView(btn("🖼 صورة من المعرض") { sourceImageLauncher.launch("image/*") },
            LinearLayout.LayoutParams(0, -2, 1f))
        row.addView(btn("📸 آخر لقطة كاميرا") {
            val bmp = lastFrame
            if (bmp == null) toast("لا لقطة كاميرا بعد؛ افتح الكاميرا أولًا.")
            else {
                sourceStatus?.text = "جارٍ البحث عن الصور المشابهة داخل التطبيق…"
                Thread {
                    val bytes = ByteArrayOutputStream().also {
                        bmp.compress(Bitmap.CompressFormat.JPEG, 90, it)
                    }.toByteArray()
                    val outcome = ImageSearchService.searchByImage(prepareJpeg(bytes))
                    runOnUiThread { showSimilarImages(outcome) }
                }.start()
            }
        }, LinearLayout.LayoutParams(0, -2, 1f))
        page.addView(row)
        page.addView(btn("🔎 ابحث عكسيًا عن الصورة") { startSourceImageSearch() })
        sourceStatus = TextView(this).apply {
            text = ""; setTextColor(accent); textSize = 14f; setPadding(0, 14, 0, 8)
        }
        page.addView(sourceStatus)
        sourceResultsBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        page.addView(sourceResultsBox)
        scroll.addView(page)
        return scroll
    }

    private data class FetchOutcome(
        val items: List<SearchLogic.ResultItem>,
        val okEngines: Int,
        val blockedEngines: Int
    )

    private fun startSourceTextSearch() {
        val text = sourceTextInput?.text?.toString()?.trim().orEmpty()
        if (text.length < 8) { toast("أدخل نصًا أطول قليلًا ليكون البحث دقيقًا."); return }
        sourceStatus?.text = "جارٍ البحث داخل التطبيق…"
        sourceResultsBox?.removeAllViews()
        Thread {
            val queries = SearchLogic.inAppQueries(text)
            val found = mutableListOf<SearchLogic.ResultItem>()
            var ok = 0; var blocked = 0; var duckBlocked = false
            queries.forEachIndexed { idx, q ->
                // DuckDuckGo يحجب الطلبات المتتالية: أول 4 استعلامات فقط وبفاصل
                val outcome = fetchQuery(q, useDuck = idx < 4 && !duckBlocked)
                if (outcome.blockedEngines > 0 && idx < 4) duckBlocked = true
                ok += outcome.okEngines; blocked += outcome.blockedEngines
                found += outcome.items.filter { SearchLogic.isRelevant(it, text, q) }
                if (idx < queries.lastIndex) Thread.sleep(350)
            }
            val results = SearchLogic.dedupeResults(found)
                .sortedWith(compareBy({ it.platform == "موقع ويب" }, { it.platform }))
            runOnUiThread { showSourceResults(text, results, ok, blocked) }
        }.start()
    }

    private fun showSourceResults(
        text: String, results: List<SearchLogic.ResultItem>, okSources: Int, blocked: Int
    ) {
        val box = sourceResultsBox ?: return
        box.removeAllViews()
        sourceStatus?.text = when {
            results.isNotEmpty() ->
                "اكتمل البحث داخل التطبيق: ${results.size} نتيجة مفهرسة" +
                    if (blocked > 0) " (بعض المحركات حجبت الطلب، فالعدد حدّ أدنى)." else "."
            okSources == 0 ->
                "تعذّر البحث الآن: محركات البحث حجبت الطلب أو تعذّر الوصول إليها. " +
                    "هذا لا يعني أن النص غير منشور؛ حاول بعد قليل."
            blocked > 0 ->
                "تعذّر إكمال البحث الآن: بعض المحركات حجبت الطلب ولم ترجع نتائج مطابقة من الباقي. " +
                    "هذا لا يعني أن النص غير منشور؛ حاول بعد قليل أو بجملة أخرى منه."
            else ->
                "بحثت المحركات ولم تظهر نتائج مفهرسة مطابقة علنًا. " +
                    "قد يكون النص منشورًا في أماكن غير مفهرسة؛ جرّب جملة أخرى منه."
        }
        if (results.isEmpty()) return
        val summary = StringBuilder()
        summary.append("عدد مرات النشر المكتشفة علنًا والمفهرسة: ${results.size}\n")
        for ((platform, count) in SearchLogic.countByPlatform(results))
            summary.append("- $platform: $count\n")
        summary.append("\nالحسابات التي نشرته (${SearchLogic.accountsOf(results).size}):\n")
        for (a in SearchLogic.accountsOf(results))
            summary.append("- ${a.account} (${a.platform}) ×${a.count}\n")
        box.addView(TextView(this).apply {
            this.text = summary.toString(); setTextColor(Color.WHITE); textSize = 15f
            setPadding(0, 8, 0, 12)
        })
        for (r in results.take(60)) {
            val cardLayout = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL; setBackgroundColor(card)
                setPadding(18, 14, 18, 14)
            }
            cardLayout.addView(TextView(this).apply {
                this.text = "[${r.platform}] ${r.account}"; setTextColor(accent)
                textSize = 13f; typeface = Typeface.DEFAULT_BOLD
            })
            cardLayout.addView(TextView(this).apply {
                this.text = r.title; setTextColor(Color.WHITE); textSize = 15f
            })
            if (r.snippet.isNotBlank()) cardLayout.addView(TextView(this).apply {
                this.text = r.snippet.take(220); setTextColor(Color.LTGRAY); textSize = 13f
            })
            cardLayout.addView(TextView(this).apply {
                this.text = r.url; setTextColor(gold); textSize = 12f
            })
            cardLayout.setOnClickListener { openExternal(r.url) }
            box.addView(cardLayout, LinearLayout.LayoutParams(-1, -2).apply {
                setMargins(0, 0, 0, 14)
            })
        }
        box.addView(btn("📤 مشاركة تقرير المصدر") {
            shareText(SearchLogic.buildReport("نص", SearchLogic.distinctivePhrase(text),
                SearchLogic.sha256Hex(text), results,
                SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date())))
        })
        addHistory("بحث مصدر نص: ${results.size} نتيجة مفهرسة")
    }

    private fun fetchQuery(query: String, useDuck: Boolean): FetchOutcome {
        val all = mutableListOf<SearchLogic.ResultItem>()
        var ok = 0; var blocked = 0
        fetchUrl(SearchLogic.bingSearchUrl(query))?.let { html ->
            if (SearchLogic.isBlockedPage(html)) blocked++
            else { ok++; all += SearchLogic.parseBingResults(html) }
        } ?: blocked++
        if (useDuck) {
            fetchUrl(SearchLogic.duckHtmlUrl(query))?.let { html ->
                if (SearchLogic.isBlockedPage(html)) blocked++
                else { ok++; all += SearchLogic.parseDuckResults(html) }
            } ?: blocked++
        }
        return FetchOutcome(SearchLogic.dedupeResults(all), ok, blocked)
    }

    private fun fetchUrl(url: String): String? {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(url).openConnection() as HttpURLConnection).apply {
                connectTimeout = 15000; readTimeout = 20000
                instanceFollowRedirects = true
                setRequestProperty("User-Agent",
                    "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/120 Mobile Safari/537.36")
                setRequestProperty("Accept-Language", "ar-SA,ar;q=0.9,en;q=0.7")
                setRequestProperty("Accept", "text/html,application/xhtml+xml")
            }
            if (conn.responseCode !in 200..299) return null
            BufferedReader(InputStreamReader(conn.inputStream, Charsets.UTF_8)).use { it.readText() }
        } catch (e: Exception) {
            null
        } finally {
            conn?.disconnect()
        }
    }

    private fun startSourceImageSearch() {
        val url = sourceUrlInput?.text?.toString()?.trim().orEmpty()
        if (url.startsWith("http")) {
            sourceStatus?.text = "جارٍ جلب الصورة والبحث عن مشابهاتها داخل التطبيق…"
            Thread {
                val bytes = runCatching {
                    val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                        connectTimeout = 20000; readTimeout = 30000
                        instanceFollowRedirects = true
                        setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 14)")
                    }
                    if (conn.responseCode in 200..299)
                        conn.inputStream.use { it.readBytes() } else null
                }.getOrNull()
                val outcome = bytes?.let { ImageSearchService.searchByImage(prepareJpeg(it)) }
                runOnUiThread {
                    if (outcome != null) showSimilarImages(outcome)
                    else sourceStatus?.text =
                        "تعذّر جلب الصورة من الرابط؛ تحقق أنه رابط صورة مباشر."
                }
            }.start()
            return
        }
        val uri = sourceImageUri ?: lastGalleryUri
        if (uri == null) {
            toast("اختر صورة من المعرض أو ضع رابط صورة منشورة."); return
        }
        sourceStatus?.text = "جارٍ البحث عن الصور المشابهة داخل التطبيق…"
        Thread {
            val bytes = runCatching {
                contentResolver.openInputStream(uri)?.readBytes()
            }.getOrNull()
            val outcome = bytes?.let { ImageSearchService.searchByImage(prepareJpeg(it)) }
            runOnUiThread {
                if (outcome != null) showSimilarImages(outcome)
                else sourceStatus?.text = "تعذّر قراءة الصورة المختارة."
            }
        }.start()
    }

    /** تجهيز الصورة للبحث العكسي: فك أي صيغة، تصغير، JPEG حقيقي. */
    private fun prepareJpeg(bytes: ByteArray): ByteArray {
        val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return bytes
        val maxSide = 1600
        val scale = minOf(1f, maxSide.toFloat() / maxOf(bmp.width, bmp.height))
        val scaled = if (scale < 1f)
            Bitmap.createScaledBitmap(bmp, (bmp.width * scale).toInt().coerceAtLeast(1),
                (bmp.height * scale).toInt().coerceAtLeast(1), true)
        else bmp
        return ByteArrayOutputStream().also {
            scaled.compress(Bitmap.CompressFormat.JPEG, 88, it)
        }.toByteArray()
    }

    /**
     * عرض الصور المشابهة بواجهة التطبيق الأصلية: شبكة مصغرات بعناوين ومواقع.
     * لا متصفح ولا WebView؛ النقر على نتيجة يفتح رابطها خارجيًا باختيار المستخدم فقط.
     */
    private fun showSimilarImages(outcome: ImageSearchService.Outcome) {
        val box = sourceResultsBox ?: return
        box.removeAllViews()
        val items = outcome.items
        sourceStatus?.text = when {
            items.isNotEmpty() -> {
                val exact = items.count { it.exact }
                "اكتمل البحث داخل التطبيق: ${items.size} صورة مشابهة" +
                    if (exact > 0) "، منها $exact في مواقع نشرت الصورة نفسها." else "."
            }
            outcome.blocked -> outcome.error.ifBlank {
                "حجبت خدمة البحث العكسي الطلب الآن؛ هذا لا يعني أن الصورة غير منشورة. حاول بعد قليل."
            }
            else -> "بحثت الخدمة ولم تظهر صور مشابهة مفهرسة علنًا لهذه الصورة."
        }
        if (items.isEmpty()) return
        addHistory("بحث صور مشابهة داخل التطبيق: ${items.size} نتيجة")
        val shown = items.take(60)
        var i = 0
        while (i < shown.size) {
            val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            for (item in shown.subList(i, minOf(i + 2, shown.size))) {
                val cell = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL; setBackgroundColor(card)
                    setPadding(10, 10, 10, 10)
                }
                val img = ImageView(this).apply {
                    scaleType = ImageView.ScaleType.CENTER_CROP
                    setBackgroundColor(Color.rgb(30, 41, 59))
                }
                cell.addView(img, LinearLayout.LayoutParams(-1, 340))
                loadThumb(item.thumbUrl, img)
                cell.addView(TextView(this).apply {
                    text = (if (item.exact) "📍 " else "") +
                        item.title.ifBlank { item.domain }
                    setTextColor(Color.WHITE); textSize = 13f; maxLines = 2
                    setPadding(0, 8, 0, 2)
                })
                cell.addView(TextView(this).apply {
                    text = item.domain; setTextColor(gold); textSize = 12f
                })
                cell.setOnClickListener { openExternal(item.pageUrl) }
                row.addView(cell, LinearLayout.LayoutParams(0, -2, 1f).apply {
                    setMargins(6, 6, 6, 6)
                })
            }
            if (shown.size - i == 1) {
                row.addView(View(this), LinearLayout.LayoutParams(0, -2, 1f))
            }
            box.addView(row)
            i += 2
        }
    }

    /** تحميل مصغرة نتيجة في خيط خلفي وعرضها في خلية الشبكة. */
    private fun loadThumb(url: String, target: ImageView) {
        if (url.isBlank()) return
        Thread {
            val bmp = runCatching {
                val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 15000; readTimeout = 20000
                    instanceFollowRedirects = true
                    setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 14)")
                }
                if (conn.responseCode in 200..299)
                    conn.inputStream.use { BitmapFactory.decodeStream(it) } else null
            }.getOrNull()
            if (bmp != null) runOnUiThread { target.setImageBitmap(bmp) }
        }.start()
    }

    /** فتح رابط نتيجة خارجيًا باختيار المستخدم فقط؛ النتائج نفسها داخل التطبيق. */
    private fun openExternal(url: String) {
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        } catch (e: Throwable) {
            toast("تعذّر فتح الرابط.")
        }
    }


    // ---------- كشف التوليد بالذكاء الاصطناعي ----------
    private fun buildAiPage(): View {
        val scroll = ScrollView(this)
        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setPadding(28, 20, 28, 28)
        }
        page.addView(TextView(this).apply {
            text = "🤖 كشف التوليد بالذكاء الاصطناعي"; textSize = 22f
            setTextColor(Color.WHITE); typeface = Typeface.DEFAULT_BOLD
        })
        page.addView(TextView(this).apply {
            text = "يفحص الصورة ببياناتها الوصفية وخصائصها البصرية المقاسة على الجهاز، " +
                "والنص بمؤشراته الأسلوبية، ويعرض الحكم مع الدليل لكل عامل.\n" +
                "حدّ صدق: هذا تقدير احتمالي بأدلة، لا إثبات قاطع؛ " +
                "صورة طبيعية محررة أو نص بشري رسمي قد يرجّحان خطأً."
            setTextColor(gold); textSize = 14f; setPadding(0, 12, 0, 16)
        })
        page.addView(btn("🖼 افحص صورة من المعرض") { aiImageLauncher.launch("image/*") })
        page.addView(btn("📸 افحص آخر لقطة كاميرا") {
            val bmp = lastFrame
            if (bmp == null) toast("لا لقطة كاميرا بعد؛ افتح الكاميرا أولًا.")
            else {
                aiStatus?.text = "جارٍ فحص لقطة الكاميرا…"
                Thread {
                    val bytes = ByteArrayOutputStream().also {
                        bmp.compress(Bitmap.CompressFormat.JPEG, 95, it)
                    }.toByteArray()
                    val verdict = judgeImageBytes(bytes, bmp)
                    runOnUiThread { showAiVerdict("لقطة الكاميرا", verdict) }
                }.start()
            }
        })
        aiTextInput = EditText(this).apply {
            hint = "أو الصق نصًا لفحصه…"; minLines = 4
            gravity = Gravity.TOP or Gravity.START
            setTextColor(Color.WHITE); setHintTextColor(Color.GRAY); textSize = 16f
        }
        page.addView(aiTextInput)
        page.addView(btn("🔤 افحص النص") {
            val text = aiTextInput?.text?.toString()?.trim().orEmpty()
            if (text.length < 30) toast("الصق نصًا أطول ليكون الفحص ذا معنى.")
            else showAiVerdict("النص", AiDetectLogic.judgeText(text))
        })
        aiStatus = TextView(this).apply {
            text = ""; setTextColor(accent); textSize = 14f; setPadding(0, 14, 0, 8)
        }
        page.addView(aiStatus)
        aiResultBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        page.addView(aiResultBox)
        scroll.addView(page)
        return scroll
    }

    private fun analyzeAiImage(uri: Uri) {
        aiStatus?.text = "جارٍ فحص الصورة: بيانات وصفية وخصائص بصرية…"
        Thread {
            val bytes = runCatching {
                contentResolver.openInputStream(uri)?.readBytes()
            }.getOrNull()
            val bmp = bytes?.let { BitmapFactory.decodeByteArray(it, 0, it.size) }
            runOnUiThread {
                if (bytes == null || bmp == null) aiStatus?.text = "تعذّر قراءة الصورة المختارة."
                else showAiVerdict("الصورة", judgeImageBytes(bytes, bmp))
            }
        }.start()
    }

    /** جمع إشارات الصورة: EXIF وC2PA وعلامات توليد وقياسات بصرية على الجهاز. */
    private fun judgeImageBytes(bytes: ByteArray, bmp: Bitmap): AiDetectLogic.Verdict {
        var make = ""; var model = ""; var software = ""
        var hasTime = false; var hasGps = false
        runCatching {
            val exif = android.media.ExifInterface(bytes.inputStream())
            make = exif.getAttribute(android.media.ExifInterface.TAG_MAKE) ?: ""
            model = exif.getAttribute(android.media.ExifInterface.TAG_MODEL) ?: ""
            software = exif.getAttribute(android.media.ExifInterface.TAG_SOFTWARE) ?: ""
            hasTime = exif.getAttribute(
                android.media.ExifInterface.TAG_DATETIME_ORIGINAL) != null
            hasGps = exif.getAttribute(android.media.ExifInterface.TAG_GPS_LATITUDE) != null
        }
        val (c2pa, markers) = AiDetectLogic.scanMarkers(bytes)
        val m = visualMetrics(bmp)
        return AiDetectLogic.judgeImage(AiDetectLogic.ImageSignals(
            cameraMake = make.trim(), cameraModel = model.trim(),
            software = software.trim(), hasCaptureTime = hasTime, hasGps = hasGps,
            hasC2pa = c2pa, generatorMarkers = markers,
            noiseLevel = m[0], textureRegularity = m[1],
            patternRepetition = m[2], edgeIrregularity = m[3]
        ))
    }

    /**
     * قياسات بصرية: [ضوضاء، انتظام نسيج، تكرار أنماط، تشوه حواف].
     * ضوضاء = متوسط القيمة المطلقة للابلاسيان؛ انتظام = 1 - تشتت التدرج النسبي؛
     * تكرار = تشابه متوسطات كتل 4×4؛ تشوه = نسبة حواف قوية معزولة بلا استمرار.
     */
    private fun visualMetrics(src: Bitmap): DoubleArray {
        val size = 256
        val bmp = Bitmap.createScaledBitmap(src, size, size, true)
        val gray = DoubleArray(size * size)
        for (y in 0 until size) for (x in 0 until size) {
            val px = bmp.getPixel(x, y)
            gray[y * size + x] = 0.299 * Color.red(px) +
                0.587 * Color.green(px) + 0.114 * Color.blue(px)
        }
        var lapSum = 0.0; var lapCount = 0
        val grads = mutableListOf<Double>()
        var isolatedEdges = 0; var strongEdges = 0
        for (y in 1 until size - 1) for (x in 1 until size - 1) {
            val c = gray[y * size + x]
            val lap = kotlin.math.abs(4 * c - gray[y * size + x - 1] -
                gray[y * size + x + 1] - gray[(y - 1) * size + x] -
                gray[(y + 1) * size + x])
            lapSum += lap; lapCount++
            val gx = kotlin.math.abs(gray[y * size + x + 1] - gray[y * size + x - 1])
            val gy = kotlin.math.abs(gray[(y + 1) * size + x] - gray[(y - 1) * size + x])
            val g = gx + gy
            if ((x + y) % 7 == 0) grads += g
            if (g > 60) {
                strongEdges++
                val gx2 = kotlin.math.abs(gray[y * size + x + 2.coerceAtMost(size - 1 - x)] - c)
                if (gx2 < 8 && gy < 8) isolatedEdges++
            }
        }
        val noise = if (lapCount > 0) lapSum / lapCount / 4.0 else 0.0
        val gMean = if (grads.isEmpty()) 0.0 else grads.average()
        val gSd = if (grads.size < 2) 0.0 else kotlin.math.sqrt(
            grads.sumOf { (it - gMean) * (it - gMean) } / grads.size)
        val regularity = if (gMean > 0)
            (1.0 - (gSd / (gMean * 2.2))).coerceIn(0.0, 1.0) else 0.0
        // تكرار الأنماط: تشابه متوسطات كتل 4×4
        val blocks = mutableListOf<Double>()
        val bs = size / 4
        for (by in 0 until 4) for (bx in 0 until 4) {
            var sum = 0.0
            for (y in by * bs until (by + 1) * bs step 4)
                for (x in bx * bs until (bx + 1) * bs step 4) sum += gray[y * size + x]
            blocks += sum
        }
        var simPairs = 0; var totalPairs = 0
        for (i in blocks.indices) for (j in i + 1 until blocks.size) {
            totalPairs++
            val d = kotlin.math.abs(blocks[i] - blocks[j]) /
                maxOf(1.0, maxOf(blocks[i], blocks[j]))
            if (d < 0.04) simPairs++
        }
        val repetition = if (totalPairs > 0) simPairs.toDouble() / totalPairs else 0.0
        val edge = if (strongEdges > 0)
            (isolatedEdges.toDouble() / strongEdges).coerceIn(0.0, 1.0) else 0.0
        return doubleArrayOf(noise, regularity, repetition, edge)
    }

    private fun showAiVerdict(kind: String, verdict: AiDetectLogic.Verdict) {
        val box = aiResultBox ?: return
        box.removeAllViews()
        aiStatus?.text = ""
        val color = when {
            verdict.aiScore >= 65 -> Color.rgb(248, 113, 113)
            verdict.aiScore <= 35 -> green
            else -> gold
        }
        box.addView(TextView(this).apply {
            text = "$kind: ${verdict.label}\n" +
                "درجة ترجيح التوليد: ${verdict.aiScore}٪"
            setTextColor(color); textSize = 19f; typeface = Typeface.DEFAULT_BOLD
            setPadding(0, 10, 0, 12)
        })
        box.addView(TextView(this).apply {
            text = "الأدلة:"; setTextColor(Color.WHITE)
            textSize = 16f; typeface = Typeface.DEFAULT_BOLD
        })
        for (e in verdict.evidence) {
            val sign = when {
                e.aiPoints > 0 -> "🤖 +${e.aiPoints}"
                e.aiPoints < 0 -> "📷 ${e.aiPoints}"
                else -> "⚖ 0"
            }
            box.addView(TextView(this).apply {
                text = "$sign  ${e.text}"
                setTextColor(Color.LTGRAY); textSize = 14f; setPadding(0, 6, 0, 6)
            })
        }
        box.addView(TextView(this).apply {
            text = "تقدير احتمالي بأدلة قابلة للقياس، لا إثبات قاطع."
            setTextColor(gold); textSize = 13f; setPadding(0, 12, 0, 8)
        })
        addHistory("كشف توليد $kind: ${verdict.label} (${verdict.aiScore}٪)")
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
            text = "👁 عين وقاص الذكية\nالإصدار 1.1.0"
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
        try { tts?.stop(); tts?.shutdown() } catch (ignored: Throwable) { }
        try { tess?.end() } catch (ignored: Throwable) { }
    }
}
