// © 2026 وقاص عباس جاويش — جميع الحقوق محفوظة.
package com.waqas.smartvision

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.assertFalse
import org.junit.Test

class LogicTest {

    @Test fun iouSameBoxIsOne() {
        val b = BoxF(0.1f, 0.1f, 0.5f, 0.5f)
        assertEquals(1f, b.iou(b), 0.001f)
        assertEquals(0f, b.iou(BoxF(0.6f, 0.6f, 0.9f, 0.9f)), 0.001f)
    }

    @Test fun trackerKeepsIdentityAndCountsMotion() {
        val tr = Tracker()
        var tracks = tr.update(listOf(Detection(BoxF(0.1f, 0.4f, 0.3f, 0.6f), "شخص", 0.9f)), 0)
        assertEquals(1, tracks.size)
        val id = tracks[0].id
        // تحرك واضح عبر إطارات متتالية
        var x = 0.1f
        for (i in 1..6) {
            x += 0.05f
            tracks = tr.update(listOf(Detection(BoxF(x, 0.4f, x + 0.2f, 0.6f), "شخص", 0.9f)), i * 200L)
        }
        assertEquals(1, tracks.size)
        assertEquals(id, tracks[0].id)
        assertTrue("يجب أن يُعدّ متحركًا", tracks[0].moving)
        assertTrue("سرعة موجبة", tracks[0].speedPerSec > 0f)
        assertTrue("حدث حركة واحد على الأقل", tr.motionEvents >= 1)
        assertTrue("مسار مسجل", tracks[0].trail.size > 3)
    }

    @Test fun trackerDropsStaleAndSeparatesObjects() {
        val tr = Tracker()
        tr.update(listOf(
            Detection(BoxF(0.05f, 0.1f, 0.2f, 0.3f), "سيارة", 0.8f),
            Detection(BoxF(0.7f, 0.1f, 0.9f, 0.3f), "شخص", 0.85f),
        ), 0)
        assertEquals(2, tr.tracks.size)
        val after = tr.update(emptyList(), 5000)
        assertEquals(0, after.size)
    }

    @Test fun zoneContainsCenter() {
        val zone = BoxF(0.4f, 0.4f, 0.6f, 0.6f)
        assertTrue(zone.containsCenterOf(BoxF(0.45f, 0.45f, 0.55f, 0.55f)))
        assertTrue(!zone.containsCenterOf(BoxF(0.05f, 0.05f, 0.15f, 0.15f)))
    }

    @Test fun tempClassification() {
        assertEquals(TempClass.LOW, TempLogic.classify(34.5))
        assertEquals(TempClass.NORMAL, TempLogic.classify(36.8))
        assertEquals(TempClass.NORMAL, TempLogic.classify(37.4))
        assertEquals(TempClass.ELEVATED, TempLogic.classify(37.8))
        assertEquals(TempClass.FEVER, TempLogic.classify(38.6))
        assertEquals(TempClass.HIGH_FEVER, TempLogic.classify(39.8))
        assertEquals(TempClass.INVALID, TempLogic.classify(20.0))
        assertEquals(TempClass.INVALID, TempLogic.classify(Double.NaN))
    }

    @Test fun fahrenheitConversion() {
        assertEquals(98.6, TempLogic.toFahrenheit(37.0), 0.01)
        assertEquals(37.0, TempLogic.fromFahrenheit(98.6), 0.01)
    }

    @Test fun parseBleTemperatureCelsius() {
        // 37.25°م: mantissa=3725 exponent=-2 flags=0
        val data = byteArrayOf(0x00, 0x8D.toByte(), 0x0E, 0x00, 0xFE.toByte())
        assertEquals(37.25, TempLogic.parseBleTemperature(data)!!, 0.001)
    }

    @Test fun parseBleTemperatureFahrenheit() {
        // 100.4°ف = 38.0°م: mantissa=1004 exponent=-1 flags=1
        val data = byteArrayOf(0x01, 0xEC.toByte(), 0x03, 0x00, 0xFF.toByte())
        assertEquals(38.0, TempLogic.parseBleTemperature(data)!!, 0.01)
    }

    @Test fun parseBleTemperatureInvalid() {
        assertNull(TempLogic.parseBleTemperature(byteArrayOf(0x00, 0x01)))
        assertNull(TempLogic.parseBleTemperature(
            byteArrayOf(0x00, 0xFF.toByte(), 0xFF.toByte(), 0x7F, 0x00)))
    }

    @Test fun tempRecordRoundTrip() {
        val r = TempRecord(123456789L, 37.25, "يدوي")
        val back = TempRecord.parse(r.serialize())!!
        assertEquals(r.timeMs, back.timeMs)
        assertEquals(r.celsius, back.celsius, 0.001)
        assertEquals(r.source, back.source)
        assertNull(TempRecord.parse("garbage"))
    }

    @Test fun labelTranslation() {
        assertEquals("شخص", Labels.ar("Person"))
        assertEquals("سيارة", Labels.ar("car"))
        assertEquals("غرض منزلي", Labels.ar("Home good"))
        assertEquals("UnknownThing", Labels.ar("UnknownThing"))
    }

    @Test fun safeInitReturnsValueOnSuccess() {
        assertEquals(42, SafeInit.create { 42 })
    }

    @Test fun safeInitReturnsNullInsteadOfCrashing() {
        // محاكاة تعذّر نموذج/مكتبة أصلية عند بدء التشغيل: لا انهيار.
        assertNull(SafeInit.create<Int> { throw UnsatisfiedLinkError("native") })
        assertNull(SafeInit.create<Int> { throw IllegalStateException("model") })
    }

    @Test fun countSimilarGroupsAndSorts() {
        assertEquals(listOf("كرسي" to 3, "طاولة" to 1),
            CountLogic.countSimilar(listOf("كرسي", "طاولة", "كرسي", "كرسي")))
        assertEquals("", CountLogic.describe(emptyList()))
    }

    @Test fun colorNamesArabic() {
        assertEquals("أحمر", ColorLogic.nameAr(220, 30, 30))
        assertEquals("أخضر", ColorLogic.nameAr(30, 180, 60))
        assertEquals("أزرق", ColorLogic.nameAr(30, 80, 220))
        assertEquals("أبيض", ColorLogic.nameAr(250, 250, 250))
        assertEquals("أسود", ColorLogic.nameAr(5, 5, 5))
        assertEquals("أصفر", ColorLogic.nameAr(240, 220, 40))
    }

    @Test fun sourceSearchLogic() {
        val item = SearchLogic.ResultItem("منشور", "https://www.tiktok.com/@waqas/video/1", "نص مميز طويل")
        assertEquals("تيك توك", item.platform)
        assertEquals("@waqas", item.account)
        assertEquals(1, SearchLogic.accountsOf(listOf(item)).size)
        assertTrue(SearchLogic.exactQuery("جملة مميزة طويلة بما يكفي للبحث").startsWith("\""))
    }

    @Test fun bingParseNestedLi() {
        val html = "<li class=\"b_algo\" data-id iid=SERP.1><link rel=\"stylesheet\" href=\"/x.css\"/>" +
            "<ul><li>داخلي</li></ul><a href=\"https://example.com/post\"><h2>عنوان النتيجة</h2></a>" +
            "<p>مقتطف العلم في الصغر</p></li>" +
            "<li class=\"b_algo\"><h2><a href=\"https://example.org/a\">ثانية</a></h2><p>مقتطف</p></li>"
        val r = SearchLogic.parseBingResults(html)
        assertEquals(2, r.size)
        assertEquals("عنوان النتيجة", r[0].title)
    }

    @Test fun blockedPageDetection() {
        assertTrue(SearchLogic.isBlockedPage("<html>anomaly-modal captcha</html>"))
        assertFalse(SearchLogic.isBlockedPage("<html>نتائج بحث عادية</html>"))
    }

    @Test fun arabicNormalizationAndRelevance() {
        assertEquals("بسم الله الرحمن الرحيم",
            SearchLogic.normalizeArabic("بِسْمِ اللهِ الرَّحْمنِ الرَّحِيمِ"))
        val item = SearchLogic.ResultItem("العلم في الصغر كالنقش على الحجر",
            "https://example.com/x", "شرح العبارة")
        assertTrue(SearchLogic.isRelevant(item,
            "العِلمُ في الصِّغَرِ كالنقشِ على الحَجَرِ", "\"العلم\""))
        assertTrue(SearchLogic.distinctiveSegments(
            "جملة أولى مميزة طويلة بما يكفي. جملة ثانية مختلفة تماما عن الأولى").isNotEmpty())
    }

    @Test fun specificNameBeatsCoarseCategory() {
        // مكيف داخل فئة «غرض منزلي» الخشنة: الاسم المحدد يفوز
        val n = NameLogic.pick(
            listOf("Air conditioner" to 0.82f, "Home good" to 0.9f),
            "Home good" to 0.88f)
        assertEquals("مكيف", n.name); assertEquals(false, n.approximate)
        val chair = NameLogic.pick(listOf("Chair" to 0.77f), "Home good" to 0.9f)
        assertEquals("كرسي", chair.name)
    }

    @Test fun weakOrGenericLabelIsUncertainNotInvented() {
        // وسم ضعيف أو عام لا يخترع اسمًا: غير مؤكد ولا يُنطق
        val weak = NameLogic.pick(listOf("Window" to 0.38f), "Place" to 0.7f)
        assertEquals(NameLogic.UNCERTAIN, weak.name); assertFalse(weak.certain)
        val generic = NameLogic.pick(listOf("Home good" to 0.95f), "Home good" to 0.95f)
        assertEquals(NameLogic.UNCERTAIN, generic.name); assertFalse(generic.certain)
        val none = NameLogic.pick(emptyList(), null)
        assertEquals(NameLogic.UNCERTAIN, none.name); assertFalse(none.certain)
    }

    @Test fun ambiguousOrImplausibleLabelIsUncertain() {
        // منافس قريب بلا اتفاق سياق: التباس
        val amb = NameLogic.pick(listOf("Chair" to 0.70f, "Table" to 0.64f), null)
        assertEquals(NameLogic.UNCERTAIN, amb.name)
        // اتفاق السياق يحسم الالتباس
        val agreed = NameLogic.pick(listOf("Chair" to 0.70f, "Table" to 0.64f),
            null, listOf("Chair" to 0.80f))
        assertEquals("كرسي", agreed.name); assertTrue(agreed.certain)
        // سيارة على إطار ضئيل: وسم منافٍ للحجم يُرفض
        val tinyCar = NameLogic.pick(listOf("Car" to 0.92f), null, emptyList(), 0.002f)
        assertEquals(NameLogic.UNCERTAIN, tinyCar.name)
        val realCar = NameLogic.pick(listOf("Car" to 0.92f), null, emptyList(), 0.20f)
        assertEquals("سيارة", realCar.name); assertTrue(realCar.certain)
    }

    @Test fun nameConfirmedOnlyAfterThreeConsecutiveFrames() {
        val tr = Tracker()
        val box = BoxF(0.2f, 0.2f, 0.5f, 0.6f)
        fun det(label: String, certain: Boolean) =
            Detection(box, label, 0.9f, !certain, certain)
        var tracks = tr.update(listOf(det("كرسي", true)), 0)
        assertNull(tracks[0].confirmedLabel); assertFalse(tracks[0].justConfirmed)
        assertEquals(NameLogic.UNCERTAIN, tracks[0].label)
        tracks = tr.update(listOf(det("كرسي", true)), 200)
        assertNull(tracks[0].confirmedLabel)
        tracks = tr.update(listOf(det("كرسي", true)), 400)
        assertEquals("كرسي", tracks[0].confirmedLabel)
        assertTrue(tracks[0].justConfirmed) // لحظة النطق الوحيدة
        tracks = tr.update(listOf(det(NameLogic.UNCERTAIN, false)), 600)
        assertEquals("كرسي", tracks[0].confirmedLabel) // الشك لا يمحو الثابت
        assertFalse(tracks[0].justConfirmed)
        // اسم عابر مختلف لا يستبدل الثابت قبل ثباته هو
        tracks = tr.update(listOf(det("طاولة", true)), 800)
        assertEquals("كرسي", tracks[0].confirmedLabel)
    }

    @Test fun nmsDropsDuplicatesAndTinyBoxes() {
        val dets = listOf(
            Detection(BoxF(0.1f, 0.1f, 0.5f, 0.5f), "كرسي", 0.9f, false, true),
            Detection(BoxF(0.11f, 0.11f, 0.51f, 0.51f), "طاولة", 0.8f, false, true),
            Detection(BoxF(0.8f, 0.8f, 0.81f, 0.81f), "سيارة", 0.95f, false, true),
        )
        val kept = Nms.filter(dets)
        assertEquals(1, kept.size); assertEquals("كرسي", kept[0].label)
    }

    @Test fun cropQualityRejectsSmallBlurryDark() {
        assertFalse(CropQuality.usable(30, 200, 500.0, 120.0))
        assertFalse(CropQuality.usable(200, 200, 2.0, 120.0))
        assertFalse(CropQuality.usable(200, 200, 500.0, 5.0))
        assertTrue(CropQuality.usable(200, 200, 500.0, 120.0))
        val flat = IntArray(100) { 128 }
        assertEquals(0.0, CropQuality.sharpness(flat, 10, 10), 0.001)
        val checker = IntArray(100) { if ((it % 10 + it / 10) % 2 == 0) 0 else 255 }
        assertTrue(CropQuality.sharpness(checker, 10, 10) > 1000.0)
    }

    @Test fun expandedDictionary() {
        assertEquals("مكيف", Labels.ar("Air conditioner"))
        assertEquals("ستارة", Labels.ar("Curtain"))
        assertEquals("هاتف ذكي", Labels.ar("Smartphone"))
        assertEquals("نخلة", Labels.ar("Palm tree"))
        assertEquals("حمامة", Labels.ar("Pigeon"))
        assertEquals(true, Labels.known("washing machine"))
        assertEquals(true, NameLogic.isGeneric("Home good"))
        assertEquals(false, NameLogic.isGeneric("Chair"))
    }

    @Test fun parseSimilarImagesSitesAndSimilar() {
        // استجابة مواقع نشر دقيقة كما ترجعها خدمة البحث العكسي
        val sites = "&quot;cbirSites&quot;:{&quot;sites&quot;:[{&quot;title&quot;:&quot;جوزيف ميرفي أبجد&quot;," +
            "&quot;description&quot;:&quot;نشر سنة 2022.&quot;," +
            "&quot;url&quot;:&quot;https://www.abjjad.com/author/1&quot;,&quot;domain&quot;:&quot;abjjad.com&quot;," +
            "&quot;thumb&quot;:{&quot;url&quot;:&quot;//avatars.mds.yandex.net/i?id=abc&amp;n=13&quot;,&quot;height&quot;:90}," +
            "&quot;originalImage&quot;:{&quot;url&quot;:&quot;https://cdn.abjjad.com/cover.png&quot;}}]}"
        val fromSites = SearchLogic.parseSimilarImages(sites)
        assertEquals(1, fromSites.size)
        assertEquals("https://avatars.mds.yandex.net/i?id=abc&n=13", fromSites[0].thumbUrl)
        assertEquals("جوزيف ميرفي أبجد", fromSites[0].title)
        assertEquals("abjjad.com", fromSites[0].domain)
        assertEquals("https://www.abjjad.com/author/1", fromSites[0].pageUrl)
        assertEquals("https://cdn.abjjad.com/cover.png", fromSites[0].origUrl)
        assertEquals(true, fromSites[0].exact)

        // استجابة صور مشابهة: thumb + snippet
        val similar = "\"thumb\":{\"url\":\"//avatars.mds.yandex.net/i?id=xyz&n=13\",\"w\":192}," +
            "\"snippet\":{\"title\":\"غلاف كتاب\",\"hasTitle\":true,\"text\":\"وصف\"," +
            "\"url\":\"https://example.com/book\",\"domain\":\"example.com\"}"
        val fromSimilar = SearchLogic.parseSimilarImages(similar)
        assertEquals(1, fromSimilar.size)
        assertEquals("غلاف كتاب", fromSimilar[0].title)
        assertEquals("example.com", fromSimilar[0].domain)
        assertEquals(false, fromSimilar[0].exact)
    }

    @Test fun parseCbirIdFromUploadResponse() {
        val resp = "{\"blocks\":[{\"params\":{\"cbirId\":\"1571230/abcDEF\"}}]}"
        assertEquals("1571230/abcDEF", SearchLogic.parseCbirId(resp))
        assertEquals("", SearchLogic.parseCbirId("{}"))
    }

    @Test fun aiImageCameraExifIsNatural() {
        val v = AiDetectLogic.judgeImage(AiDetectLogic.ImageSignals(
            cameraMake = "samsung", cameraModel = "SM-S918B",
            hasCaptureTime = true, hasGps = true,
            noiseLevel = 6.0, textureRegularity = 0.3,
            patternRepetition = 0.1, edgeIrregularity = 0.2))
        assertTrue(v.label.contains("طبيعية"))
        assertTrue(v.aiScore <= 35)
        assertTrue(v.evidence.any { it.text.contains("EXIF") })
    }

    @Test fun aiImageGeneratorMarkerIsGenerated() {
        val v = AiDetectLogic.judgeImage(AiDetectLogic.ImageSignals(
            hasC2pa = true, generatorMarkers = listOf("trainedalgorithmicmedia"),
            noiseLevel = 0.5, textureRegularity = 0.9, patternRepetition = 0.7))
        assertTrue(v.label.contains("مولّدة"))
        assertTrue(v.aiScore >= 65)
        assertTrue(v.evidence.any { it.text.contains("C2PA") })
    }

    @Test fun aiImageNoEvidenceIsUndecided() {
        val v = AiDetectLogic.judgeImage(AiDetectLogic.ImageSignals(
            cameraMake = "Canon", cameraModel = "EOS",
            noiseLevel = 0.5, textureRegularity = 0.9))
        assertTrue(v.evidence.isNotEmpty())
        assertTrue(v.aiScore in 3..97)
    }

    @Test fun scanMarkersFindsGenerator() {
        val bytes = "....c2pa....trainedAlgorithmicMedia....".toByteArray()
        val (c2pa, markers) = AiDetectLogic.scanMarkers(bytes)
        assertEquals(true, c2pa)
        assertTrue(markers.isNotEmpty())
        val clean = AiDetectLogic.scanMarkers("plain jpeg bytes".toByteArray())
        assertEquals(false, clean.first); assertTrue(clean.second.isEmpty())
    }

    @Test fun aiTextStockPhrasesAndRegularSentences() {
        val sentence = "من الجدير بالذكر أن هذا الأمر بالغ الأهمية في عالم اليوم المتغير بسرعة كبيرة. "
        val v = AiDetectLogic.judgeText(sentence.repeat(6))
        assertTrue(v.aiScore > 50)
        assertTrue(v.evidence.any { it.text.contains("نمطية") })
    }

    @Test fun aiTextShortIsUndecided() {
        val v = AiDetectLogic.judgeText("نص قصير جدا.")
        assertTrue(v.label.contains("غير حاسم"))
    }

    @Test fun aiTextHumanVaried() {
        val text = "مشيت أمس إلى السوق. كان مزدحمًا! " +
            "اشتريت خبزًا وتمرًا وقهوة، ثم جلست عند صديقي القديم نتحدث عن أيام المدرسة " +
            "وضحكنا كثيرًا حتى تعبنا. في الليل عدت متأخرًا، أمي كانت تنتظرني عند الباب، " +
            "سألتني عن يومي فحكيت لها كل شيء بالتفصيل الممل والمضحك معًا دون ترتيب."
        val v = AiDetectLogic.judgeText(text)
        assertTrue(v.evidence.isNotEmpty())
        assertTrue(v.aiScore < 65)
    }
}
