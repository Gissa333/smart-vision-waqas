// © 2026 وقاص عباس جاويش — جميع الحقوق محفوظة.
package com.waqas.smartvision

/** ترجمة عربية لأشهر وسوم ML Kit؛ ما لا ترجمة له يبقى بإنجليزيته. */
object Labels {
    private val map = mapOf(
        // فئات كشف الأشياء
        "home good" to "غرض منزلي", "fashion good" to "ملابس/أزياء",
        "food" to "طعام", "place" to "مكان", "plant" to "نبات",
        "animal" to "حيوان",
        // أشخاص وحيوانات
        "person" to "شخص", "people" to "أشخاص", "man" to "رجل", "woman" to "امرأة",
        "child" to "طفل", "face" to "وجه", "hand" to "يد", "dog" to "كلب",
        "cat" to "قطة", "bird" to "طائر", "horse" to "حصان", "cow" to "بقرة",
        "sheep" to "خروف", "goat" to "ماعز", "chicken" to "دجاجة", "fish" to "سمكة",
        // مركبات
        "car" to "سيارة", "vehicle" to "مركبة", "bicycle" to "دراجة",
        "motorcycle" to "دراجة نارية", "bus" to "حافلة", "truck" to "شاحنة",
        "airplane" to "طائرة", "boat" to "قارب", "wheel" to "عجلة", "tire" to "إطار",
        // أثاث ومنزل
        "chair" to "كرسي", "table" to "طاولة", "couch" to "أريكة", "sofa" to "أريكة",
        "bed" to "سرير", "desk" to "مكتب", "door" to "باب", "window" to "نافذة",
        "lamp" to "مصباح", "television" to "تلفاز", "computer" to "حاسوب",
        "laptop" to "حاسوب محمول", "mobile phone" to "هاتف", "phone" to "هاتف",
        "camera" to "كاميرا", "book" to "كتاب", "clock" to "ساعة",
        "cup" to "كوب", "bottle" to "زجاجة", "plate" to "طبق", "bowl" to "وعاء",
        "spoon" to "ملعقة", "fork" to "شوكة", "knife" to "سكين",
        "bag" to "حقيبة", "backpack" to "حقيبة ظهر", "shoe" to "حذاء",
        "hat" to "قبعة", "glasses" to "نظارة", "watch" to "ساعة يد",
        "umbrella" to "مظلة", "toy" to "لعبة", "ball" to "كرة",
        "keyboard" to "لوحة مفاتيح", "mouse" to "فأرة", "remote" to "جهاز تحكم",
        "refrigerator" to "ثلاجة", "oven" to "فرن", "microwave" to "ميكروويف",
        "sink" to "حوض", "toilet" to "مرحاض", "fan" to "مروحة",
        // طبيعة وأماكن
        "tree" to "شجرة", "flower" to "زهرة", "grass" to "عشب", "sky" to "سماء",
        "cloud" to "سحابة", "sun" to "شمس", "mountain" to "جبل", "water" to "ماء",
        "river" to "نهر", "sea" to "بحر", "beach" to "شاطئ", "road" to "طريق",
        "street" to "شارع", "building" to "مبنى", "house" to "بيت",
        "room" to "غرفة", "kitchen" to "مطبخ", "garden" to "حديقة",
        "field" to "حقل", "desert" to "صحراء", "forest" to "غابة",
        "bridge" to "جسر", "city" to "مدينة", "village" to "قرية",
        // طعام
        "fruit" to "فاكهة", "vegetable" to "خضار", "bread" to "خبز",
        "rice" to "أرز", "meat" to "لحم", "coffee" to "قهوة", "tea" to "شاي",
        "juice" to "عصير", "milk" to "حليب", "egg" to "بيضة", "cake" to "كيك",
        "banana" to "موز", "apple" to "تفاح", "orange" to "برتقال",
        "mango" to "مانجو", "date" to "تمر", "lemon" to "ليمون",
        // عام
        "text" to "نص", "document" to "مستند", "money" to "نقود",
        "tool" to "أداة", "machine" to "آلة", "electronics" to "إلكترونيات",
        "furniture" to "أثاث", "clothing" to "ملابس", "jewelry" to "مجوهرات",
        "musical instrument" to "آلة موسيقية", "sports" to "رياضة",
        "indoor" to "داخلي", "outdoor" to "خارجي", "night" to "ليل",
        "light" to "إضاءة", "fire" to "نار", "smoke" to "دخان",
        // منزل وأجهزة موسّعة
        "air conditioner" to "مكيف", "curtain" to "ستارة", "carpet" to "سجادة",
        "rug" to "سجادة", "pillow" to "وسادة", "blanket" to "بطانية",
        "wardrobe" to "خزانة ملابس", "cabinet" to "خزانة", "shelf" to "رف",
        "mirror" to "مرآة", "shower" to "دش", "bathtub" to "حوض استحمام",
        "washing machine" to "غسالة", "dryer" to "مجفف", "stove" to "موقد",
        "kettle" to "غلاية", "toaster" to "محمصة", "blender" to "خلاط",
        "vacuum cleaner" to "مكنسة كهربائية", "iron" to "مكواة",
        "sewing machine" to "ماكينة خياطة", "heater" to "مدفأة",
        "water heater" to "سخان ماء", "ceiling fan" to "مروحة سقف",
        "chandelier" to "ثريا", "candle" to "شمعة", "picture frame" to "إطار صورة",
        "painting" to "لوحة", "wall" to "جدار", "floor" to "أرضية",
        "ceiling" to "سقف", "stairs" to "درج", "balcony" to "شرفة",
        "fence" to "سور", "gate" to "بوابة", "roof" to "سطح",
        "armchair" to "كرسي بذراعين", "stool" to "مقعد صغير", "bench" to "مقعد",
        "mattress" to "مرتبة", "towel" to "منشفة", "soap" to "صابون",
        "toothbrush" to "فرشاة أسنان", "comb" to "مشط", "scissors" to "مقص",
        "hammer" to "مطرقة", "screwdriver" to "مفك", "drill" to "مثقاب",
        "ladder" to "سلم", "bucket" to "دلو", "broom" to "مكنسة",
        "trash can" to "سلة مهملات", "box" to "صندوق", "basket" to "سلة",
        "jar" to "برطمان", "can" to "علبة", "pot" to "قدر", "pan" to "مقلاة",
        "teapot" to "إبريق شاي", "mug" to "مج", "glass" to "كأس",
        "wine glass" to "كأس", "cutlery" to "أدوات مائدة",
        // إلكترونيات
        "smartphone" to "هاتف ذكي", "tablet" to "جهاز لوحي",
        "headphones" to "سماعات", "earphones" to "سماعات أذن",
        "speaker" to "مكبر صوت", "microphone" to "ميكروفون",
        "printer" to "طابعة", "monitor" to "شاشة", "screen" to "شاشة",
        "router" to "راوتر", "charger" to "شاحن", "cable" to "سلك",
        "battery" to "بطارية", "flashlight" to "كشاف", "radio" to "راديو",
        "game controller" to "يد تحكم", "console" to "جهاز ألعاب",
        "drone" to "طائرة مسيّرة", "electric fan" to "مروحة كهربائية",
        "air conditioning" to "مكيف", "dishwasher" to "غسالة صحون",
        "coffee maker" to "صانعة قهوة", "hair dryer" to "مجفف شعر",
        // مركبات موسّعة
        "pickup truck" to "بيك أب", "suv" to "سيارة دفع رباعي",
        "van" to "فان", "taxi" to "تاكسي", "train" to "قطار",
        "tram" to "ترام", "helicopter" to "مروحية", "ship" to "سفينة",
        "scooter" to "سكوتر", "wheelchair" to "كرسي متحرك",
        "stroller" to "عربة أطفال", "cart" to "عربة", "trailer" to "مقطورة",
        "license plate" to "لوحة سيارة", "traffic light" to "إشارة مرور",
        "gas station" to "محطة وقود", "parking" to "موقف سيارات",
        // حيوانات موسّعة
        "camel" to "جمل", "donkey" to "حمار", "rabbit" to "أرنب",
        "mouse animal" to "فأر", "snake" to "ثعبان", "frog" to "ضفدع",
        "butterfly" to "فراشة", "bee" to "نحلة", "ant" to "نملة",
        "spider" to "عنكبوت", "duck" to "بطة", "pigeon" to "حمامة",
        "owl" to "بومة", "eagle" to "نسر", "lion" to "أسد",
        "tiger" to "نمر", "elephant" to "فيل", "monkey" to "قرد",
        "bear" to "دب", "fox" to "ثعلب", "wolf" to "ذئب",
        "deer" to "غزال", "buffalo" to "جاموس", "crocodile" to "تمساح",
        "turtle" to "سلحفاة", "shark" to "قرش", "dolphin" to "دولفين",
        // ملابس
        "shirt" to "قميص", "t-shirt" to "تيشيرت", "dress" to "فستان",
        "pants" to "بنطلون", "jeans" to "جينز", "jacket" to "جاكيت",
        "coat" to "معطف", "suit" to "بدلة", "tie" to "ربطة عنق",
        "scarf" to "وشاح", "glove" to "قفاز", "sock" to "جورب",
        "sneakers" to "حذاء رياضي", "boots" to "حذاء طويل",
        "sandals" to "صندل", "belt" to "حزام", "wallet" to "محفظة",
        "sunglasses" to "نظارة شمسية", "veil" to "حجاب", "robe" to "عباءة",
        "uniform" to "زي رسمي", "swimsuit" to "ملابس سباحة",
        // طعام موسّع
        "pizza" to "بيتزا", "burger" to "برجر", "sandwich" to "ساندويتش",
        "salad" to "سلطة", "soup" to "شوربة", "pasta" to "معكرونة",
        "chicken dish" to "دجاج", "grilled meat" to "لحم مشوي",
        "fish dish" to "سمك", "shrimp" to "روبيان", "cheese" to "جبن",
        "butter" to "زبدة", "honey" to "عسل", "sugar" to "سكر",
        "salt" to "ملح", "chocolate" to "شوكولاتة", "ice cream" to "آيس كريم",
        "watermelon" to "بطيخ", "grapes" to "عنب", "strawberry" to "فراولة",
        "pineapple" to "أناناس", "peach" to "خوخ", "pear" to "كمثرى",
        "fig" to "تين", "pomegranate" to "رمان", "olive" to "زيتون",
        "tomato" to "طماطم", "potato" to "بطاطس", "onion" to "بصل",
        "carrot" to "جزر", "cucumber" to "خيار", "pepper" to "فلفل",
        "corn" to "ذرة", "wheat" to "قمح", "coffee cup" to "فنجان قهوة",
        // طبيعة وأماكن موسّعة
        "palm tree" to "نخلة", "pine tree" to "صنوبر", "leaf" to "ورقة شجر",
        "bush" to "شجيرة", "cactus" to "صبار", "rock" to "صخرة",
        "sand" to "رمل", "snow" to "ثلج", "rain" to "مطر",
        "lightning" to "برق", "rainbow" to "قوس قزح", "moon" to "قمر",
        "star" to "نجمة", "sunset" to "غروب", "sunrise" to "شروق",
        "lake" to "بحيرة", "pond" to "بركة", "waterfall" to "شلال",
        "island" to "جزيرة", "cave" to "كهف", "valley" to "وادي",
        "mosque" to "مسجد", "church" to "كنيسة", "school" to "مدرسة",
        "hospital" to "مستشفى", "market" to "سوق", "shop" to "محل",
        "restaurant" to "مطعم", "hotel" to "فندق", "office" to "مكتب",
        "airport" to "مطار", "station" to "محطة", "park" to "حديقة عامة",
        "playground" to "ملعب أطفال", "stadium" to "استاد",
        "skyscraper" to "ناطحة سحاب", "tower" to "برج", "castle" to "قلعة",
        "tent" to "خيمة", "campfire" to "نار مخيم",
        // رياضة وموسيقى وأدوات
        "football" to "كرة قدم", "basketball" to "كرة سلة",
        "tennis" to "تنس", "guitar" to "قيثارة", "piano" to "بيانو",
        "violin" to "كمان", "drum" to "طبل", "flute" to "ناي",
        "bicycle helmet" to "خوذة", "skateboard" to "لوح تزلج",
        "fishing rod" to "صنارة صيد", "gun" to "بندقية", "sword" to "سيف",
        "key" to "مفتاح", "lock" to "قفل", "chain" to "سلسلة",
        "rope" to "حبل", "tape" to "شريط لاصق", "pen" to "قلم",
        "pencil" to "قلم رصاص", "notebook" to "دفتر", "newspaper" to "جريدة",
        "magazine" to "مجلة", "envelope" to "ظرف", "stamp" to "طابع",
        "flag" to "علم", "sign" to "لافتة", "poster" to "ملصق",
        "map" to "خريطة", "globe" to "كرة أرضية", "toy car" to "سيارة لعبة",
        "doll" to "دمية", "teddy bear" to "دمية دب", "balloon" to "بالون",
        "gift" to "هدية", "flower bouquet" to "باقة ورد",
        "christmas tree" to "شجرة عيد", "fireworks" to "ألعاب نارية",
        "beard" to "لحية", "hair" to "شعر", "eye" to "عين",
        "smile" to "ابتسامة", "baby" to "رضيع", "elderly" to "مسن",
        "crowd" to "حشد", "wedding" to "زفاف", "birthday" to "عيد ميلاد",

    )
    fun known(english: String): Boolean {
        val key = english.trim().lowercase()
        return key in map || map.keys.any { key.contains(it) }
    }
    fun ar(english: String): String {
        val key = english.trim().lowercase()
        map[key]?.let { return it }
        // مطابقة جزئية: أي كلمة معروفة داخل الوسم
        for ((k, v) in map) if (key.contains(k)) return v
        return english
    }
}

/**
 * اختيار اسم الشيء من قصاصة إطاره نفسه وسياقها القريب فقط.
 * لا تُستعمل وسوم المشهد الكامل أبدًا لتسمية إطار، فهي مصدر
 * التسميات الوهمية لأشياء ليست في مرمى الكاميرا. لا اسم إلا
 * بثقة عالية واتفاق القصاصة وسياقها أو هامش واضح عن المنافس،
 * وإلا «غير مؤكد» ولا يُنطق.
 */
object NameLogic {
    data class Named(
        val name: String, val confidence: Float,
        val approximate: Boolean, val certain: Boolean = false,
    )

    const val UNCERTAIN = "غير مؤكد"
    const val CROP_MIN = 0.65f
    const val COARSE_MIN = 0.72f
    const val MARGIN = 0.12f

    private val generic = setOf(
        "home good", "fashion good", "food", "place", "plant", "animal",
        "indoor", "outdoor", "product", "object", "thing", "material",
        "electronics", "furniture", "clothing", "vehicle", "sports",
        "musical instrument", "tool", "machine", "text", "document",
        "wall", "floor", "ceiling", "room", "sky", "light", "nature",
        "landscape", "scene", "background", "pattern", "color", "art",
        "design", "graphic", "illustration", "photograph", "image",
        "cloud", "water", "grass", "wood", "metal", "plastic", "glass",
    )
    // وسوم لا تُقبل على إطار ضئيل من الصورة
    private val largeOnly = setOf(
        "car", "bus", "truck", "train", "airplane", "boat", "ship",
        "building", "house", "tree", "mountain", "bridge", "tower",
        "horse", "cow", "elephant", "giraffe", "person",
    )
    // وسوم لا تُقبل مهيمنة على أغلب الصورة
    private val tinyOnly = setOf(
        "insect", "bee", "ant", "butterfly", "coin", "key", "ring",
        "earring", "needle", "screw",
    )

    fun isGeneric(english: String): Boolean =
        english.trim().lowercase() in generic

    /** اتساق الوسم مع حجم إطاره من الصورة كلها. */
    fun plausible(english: String, boxAreaFrac: Float): Boolean {
        val key = english.trim().lowercase()
        if (key in largeOnly && boxAreaFrac < 0.008f) return false
        if (key in tinyOnly && boxAreaFrac > 0.40f) return false
        return true
    }

    private fun specific(
        labels: List<Pair<String, Float>>, boxAreaFrac: Float,
    ): List<Pair<String, Float>> = labels
        .filter { it.second > 0f && !isGeneric(it.first) && plausible(it.first, boxAreaFrac) }
        .groupBy { it.first.trim().lowercase() }
        .map { (_, v) -> v.maxByOrNull { it.second }!! }
        .sortedByDescending { it.second }

    /**
     * @param cropLabels وسوم قصاصة الإطار الضيقة
     * @param coarse فئة كشف الأشياء الخشنة إن وجدت
     * @param contextLabels وسوم القصاصة بسياق أوسع حول الإطار نفسه
     * @param boxAreaFrac مساحة الإطار نسبة من الصورة
     */
    fun pick(
        cropLabels: List<Pair<String, Float>>,
        coarse: Pair<String, Float>? = null,
        contextLabels: List<Pair<String, Float>> = emptyList(),
        boxAreaFrac: Float = 1f,
    ): Named {
        val crop = specific(cropLabels, boxAreaFrac)
        val context = specific(contextLabels, boxAreaFrac)
        val top = crop.firstOrNull()
        if (top != null && top.second >= CROP_MIN) {
            val second = crop.getOrNull(1)?.second ?: 0f
            val contextAgrees = context.firstOrNull()?.let {
                it.first.trim().lowercase() == top.first.trim().lowercase() &&
                    it.second >= 0.55f
            } ?: false
            val coarseAgrees = coarse != null &&
                coarse.first.trim().lowercase() == top.first.trim().lowercase()
            if (top.second - second >= MARGIN || contextAgrees || coarseAgrees) {
                val conf = if (contextAgrees)
                    (top.second * 0.7f + context.first().second * 0.3f) else top.second
                return Named(Labels.ar(top.first), conf.coerceIn(0f, 0.99f), false, true)
            }
            return Named(UNCERTAIN, 0f, true, false) // منافس قريب: التباس
        }
        // فئة الكشف المحددة (شخص/سيارة) بثقة عالية، بلا قصاصة واثقة تناقضها
        if (coarse != null && !isGeneric(coarse.first) &&
            plausible(coarse.first, boxAreaFrac) && coarse.second >= COARSE_MIN &&
            (top == null || top.second < CROP_MIN)
        ) return Named(Labels.ar(coarse.first), coarse.second, false, true)
        return Named(UNCERTAIN, 0f, true, false)
    }
}
