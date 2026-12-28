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
    )
    fun ar(english: String): String {
        val key = english.trim().lowercase()
        map[key]?.let { return it }
        // مطابقة جزئية: أي كلمة معروفة داخل الوسم
        for ((k, v) in map) if (key.contains(k)) return v
        return english
    }
}
