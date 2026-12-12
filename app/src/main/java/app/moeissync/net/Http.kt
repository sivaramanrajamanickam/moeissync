package app.moeissync.net

import android.webkit.CookieManager
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/** Tiny HTTP client that shares cookies with the login WebView. */
object Http {
    const val UA =
        "Mozilla/5.0 (Linux; Android 13; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0 Mobile Safari/537.36"

    class Resp(val code: Int, val body: String, val location: String?, val url: String)

    fun request(
        url: String,
        method: String = "GET",
        formBody: String? = null,
        headers: Map<String, String> = emptyMap(),
        withCookies: Boolean = true,
        timeoutMs: Int = 30_000,
    ): Resp {
        val conn = URL(url).openConnection() as HttpURLConnection
        try {
            conn.instanceFollowRedirects = false
            conn.requestMethod = method
            conn.connectTimeout = timeoutMs
            conn.readTimeout = timeoutMs
            conn.setRequestProperty("User-Agent", UA)
            val cm = if (withCookies) CookieManager.getInstance() else null
            cm?.getCookie(url)?.let { conn.setRequestProperty("Cookie", it) }
            headers.forEach { (k, v) -> conn.setRequestProperty(k, v) }
            if (formBody != null) {
                conn.doOutput = true
                conn.setRequestProperty("Content-Type", "application/x-www-form-urlencoded; charset=UTF-8")
                conn.outputStream.use { it.write(formBody.toByteArray(Charsets.UTF_8)) }
            }
            val code = conn.responseCode
            if (cm != null) {
                conn.headerFields.entries
                    .filter { it.key.equals("Set-Cookie", ignoreCase = true) }
                    .flatMap { it.value }
                    .forEach { cm.setCookie(url, it) }
                cm.flush()
            }
            val stream = if (code >= 400) conn.errorStream else conn.inputStream
            val body = stream?.bufferedReader()?.use { it.readText() } ?: ""
            return Resp(code, body, conn.getHeaderField("Location"), url)
        } catch (e: IOException) {
            throw IOException("Network error for ${URL(url).host}: ${e.message}", e)
        } finally {
            conn.disconnect()
        }
    }
}
