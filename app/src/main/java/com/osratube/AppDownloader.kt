package com.osratube

import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import okhttp3.RequestBody.Companion.toRequestBody
import org.schabi.newpipe.extractor.downloader.Downloader
import org.schabi.newpipe.extractor.downloader.Request
import org.schabi.newpipe.extractor.downloader.Response
import java.io.IOException
import java.util.concurrent.TimeUnit

class AppDownloader private constructor(builder: OkHttpClient.Builder) : Downloader() {

    // حفظ كوكيز يوتيوب مؤقتاً لتجاوز فحص الروبوت
    private val cookieStore = HashMap<String, MutableList<Cookie>>()

    private val client: OkHttpClient = builder
        .readTimeout(30, TimeUnit.SECONDS)
        .cookieJar(object : CookieJar {
            override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
                val host = url.host
                val existing = cookieStore.getOrPut(host) { mutableListOf() }
                existing.removeAll { old -> cookies.any { it.name == old.name } }
                existing.addAll(cookies)
            }

            override fun loadForRequest(url: HttpUrl): List<Cookie> {
                return cookieStore[url.host] ?: emptyList()
            }
        })
        .build()

    companion object {
        // هوية متصفح حقيقي لتفادي الحظر
        const val USER_AGENT = "Mozilla/5.0 (Windows NT 10.0; Win64; x64; rv:130.0) Gecko/20100101 Firefox/130.0"

        fun init(builder: OkHttpClient.Builder? = null): AppDownloader {
            return AppDownloader(builder ?: OkHttpClient.Builder())
        }
    }

    @Throws(IOException::class)
    override fun execute(request: Request): Response {
        val httpMethod = request.httpMethod()
        val url = request.url()
        val headers = request.headers()
        val dataToSend = request.dataToSend()

        val requestBody = dataToSend?.toRequestBody(null)

        val hasCustomUserAgent = headers.keys.any { it.equals("User-Agent", ignoreCase = true) }
        val okHttpRequest = okhttp3.Request.Builder()
            .method(httpMethod, requestBody)
            .url(url)
            .apply {
                if (!hasCustomUserAgent) {
                    header("User-Agent", USER_AGENT)
                }
                headers.forEach { (key, values) ->
                    values.forEach { value ->
                        addHeader(key, value)
                    }
                }
            }
            .build()

        val okHttpResponse = client.newCall(okHttpRequest).execute()
        val responseBody = okHttpResponse.body?.string()

        return Response(
            okHttpResponse.code,
            okHttpResponse.message,
            okHttpResponse.headers.toMultimap(),
            responseBody,
            okHttpResponse.request.url.toString()
        )
    }
}