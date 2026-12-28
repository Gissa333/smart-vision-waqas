// © 2026 وقاص عباس جاويش — جميع الحقوق محفوظة.
// المطوّر: وقاص عباس جاويش — wjaweesh@gmail.com — تيك توك @7_upu
package com.waqas.smartvision

import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * خدمة بحث الصور المشابهة المدمجة داخل التطبيق.
 * لها واجهتها البرمجية الخاصة: ترفع الصورة إلى خدمة بحث عكسي،
 * تستلم معرّف البحث، تجلب صفحتي «المواقع» و«المشابهة» برمجيًا،
 * وتحلّل الاستجابة إلى بيانات منظمة تعرضها واجهة التطبيق الأصلية.
 * لا متصفح ولا WebView في أي خطوة.
 */
object ImageSearchService {

    data class Outcome(
        val items: List<SearchLogic.SimilarImage>,
        val blocked: Boolean,
        val error: String = ""
    )

    private const val UA =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 " +
        "(KHTML, like Gecko) Chrome/120.0 Safari/537.36"

    /** بحث عكسي كامل عن بايتات صورة JPEG. يعمل على خيط خلفي. */
    fun searchByImage(jpegBytes: ByteArray): Outcome {
        val cbirId = upload(jpegBytes)
            ?: return Outcome(emptyList(), blocked = true,
                error = "تعذّر رفع الصورة إلى خدمة البحث العكسي أو حجبت الخدمة الطلب.")
        val items = mutableListOf<SearchLogic.SimilarImage>()
        var blocked = false
        for (page in listOf("sites", "similar")) {
            val url = "https://yandex.com/images/search?rpt=imageview" +
                "&cbir_id=" + URLEncoder.encode(cbirId, "UTF-8") +
                "&cbir_page=" + page
            val html = fetch(url)
            if (html == null || SearchLogic.isBlockedPage(html)) {
                blocked = true
                continue
            }
            items += SearchLogic.parseSimilarImages(html)
        }
        val seen = mutableSetOf<String>()
        val deduped = items.filter {
            seen.add(SearchLogic.normalizeUrl(it.pageUrl) + "|" + it.thumbUrl)
        }.sortedByDescending { it.exact }
        return Outcome(deduped, blocked = blocked && deduped.isEmpty(),
            error = if (deduped.isEmpty() && blocked)
                "حجبت خدمة البحث العكسي الطلب الآن؛ هذا لا يعني أن الصورة غير منشورة."
            else "")
    }

    /** رفع الصورة برمجيًا واستلام معرّف البحث العكسي cbirId. */
    private fun upload(jpegBytes: ByteArray): String? {
        var conn: HttpURLConnection? = null
        return try {
            val boundary = "----WaqasSmartVision" + System.currentTimeMillis()
            val request = URLEncoder.encode(
                "{\"blocks\":[{\"block\":\"b-page_type_search-by-image__link\"}]}", "UTF-8")
            val endpoint = "https://yandex.com/images/search?rpt=imageview" +
                "&format=json&request=" + request
            conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 20000; readTimeout = 30000
                doOutput = true
                setRequestProperty("User-Agent", UA)
                setRequestProperty("Accept-Language", "ar,en;q=0.8")
                setRequestProperty("Content-Type", "multipart/form-data; boundary=$boundary")
            }
            conn.outputStream.use { out ->
                out.write(("--$boundary\r\n").toByteArray())
                out.write(("Content-Disposition: form-data; name=\"upfile\"; " +
                    "filename=\"image.jpg\"\r\n").toByteArray())
                out.write("Content-Type: image/jpeg\r\n\r\n".toByteArray())
                out.write(jpegBytes)
                out.write(("\r\n--$boundary--\r\n").toByteArray())
            }
            if (conn.responseCode !in 200..299) return null
            val body = BufferedReader(
                InputStreamReader(conn.inputStream, Charsets.UTF_8)).use { it.readText() }
            SearchLogic.parseCbirId(body).ifBlank { null }
        } catch (e: Exception) {
            null
        } finally {
            conn?.disconnect()
        }
    }

    private fun fetch(url: String): String? {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(url).openConnection() as HttpURLConnection).apply {
                connectTimeout = 20000; readTimeout = 30000
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", UA)
                setRequestProperty("Accept-Language", "ar,en;q=0.8")
                setRequestProperty("Accept", "text/html,application/xhtml+xml")
            }
            if (conn.responseCode !in 200..299) return null
            BufferedReader(InputStreamReader(conn.inputStream, Charsets.UTF_8))
                .use { it.readText() }
        } catch (e: Exception) {
            null
        } finally {
            conn?.disconnect()
        }
    }
}
