package io.github.umedzhan.devtools.api

import io.github.umedzhan.devtools.core.Err
import io.github.umedzhan.devtools.core.ToolError
import io.github.umedzhan.devtools.core.fail
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.Credentials
import okhttp3.FormBody
import okhttp3.Headers
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.io.InterruptedIOException
import java.net.UnknownHostException
import java.nio.charset.Charset
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLException

class ApiResponse(
    val status: Int,
    val message: String,
    val protocol: String,
    val millis: Long,
    val size: Long,
    val headers: List<kotlin.Pair<String, String>>,
    val contentType: String?,
    /** Ikkilik javobda null. */
    val text: String?,
    val truncated: Boolean,
    val file: File,
)

/** [openFile] multipart faylini o'qib, tana qaytaradi (Android'da ContentResolver orqali). */
class HttpRunner(private val openFile: (uri: String) -> RequestBody) {
    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS).readTimeout(60, TimeUnit.SECONDS).writeTimeout(60, TimeUnit.SECONDS).build()

    fun url(r: ApiRequest): HttpUrl {
        r.url.unresolved()?.let { fail(Err.UNKNOWN_VARIABLE, it) }
        val raw = r.url.trim()
        if (raw.isEmpty()) fail(Err.BAD_URL)
        val base = (if ("://" in raw) raw else "http://$raw").toHttpUrlOrNull() ?: fail(Err.BAD_URL)
        return base.newBuilder().apply {
            r.params.filter { it.enabled && it.key.isNotBlank() }.forEach { addQueryParameter(it.key, it.value) }
            if (r.auth.type == AuthType.API_KEY && r.auth.inQuery && r.auth.name.isNotBlank()) addQueryParameter(r.auth.name, r.auth.secret)
        }.build()
    }

    fun build(r: ApiRequest): Request {
        val headers = Headers.Builder()
        fun add(k: String, v: String) = try { headers.add(k.trim(), v.trim()) } catch (e: IllegalArgumentException) { fail(Err.BAD_HEADER, k.take(60), e) }
        r.headers.filter { it.enabled && it.key.isNotBlank() }.forEach { add(it.key, it.value) }
        // Qo'lda yozilgan Authorization ustun turadi
        when (r.auth.type) {
            AuthType.BEARER -> if (headers["Authorization"] == null) add("Authorization", "Bearer ${r.auth.secret}")
            AuthType.BASIC -> if (headers["Authorization"] == null) add("Authorization", Credentials.basic(r.auth.name, r.auth.secret, Charsets.UTF_8))
            AuthType.API_KEY -> if (!r.auth.inQuery && r.auth.name.isNotBlank()) add(r.auth.name, r.auth.secret)
            AuthType.NONE -> Unit
        }
        val custom = headers["Content-Type"]
        val body = if (r.allowsBody) body(r, custom) else null
        // Multipart chegarasi (boundary) faqat OkHttp yaratgan turda bo'ladi
        if (body?.contentType() != null) headers.removeAll("Content-Type")
        return Request.Builder().url(url(r)).headers(headers.build()).method(r.method, body).build()
    }

    private fun body(r: ApiRequest, custom: String?): RequestBody? {
        val parts = r.form.filter { it.enabled && it.key.isNotBlank() }
        return when (r.bodyType) {
            BodyType.JSON -> r.body.toByteArray().toRequestBody((custom ?: "application/json").toMediaTypeOrNull())
            BodyType.TEXT -> r.body.toByteArray().toRequestBody((custom ?: "text/plain; charset=utf-8").toMediaTypeOrNull())
            BodyType.FORM -> FormBody.Builder(Charsets.UTF_8).apply { parts.filterNot { it.file }.forEach { add(it.key, it.value) } }.build()
            BodyType.MULTIPART -> if (parts.isEmpty()) ByteArray(0).toRequestBody() else MultipartBody.Builder().setType(MultipartBody.FORM).apply {
                parts.forEach { if (it.file) addFormDataPart(it.key, it.fileName.ifEmpty { "file" }, openFile(it.value)) else addFormDataPart(it.key, it.value) }
            }.build()
            BodyType.NONE -> if (r.method == "DELETE" || r.method == "OPTIONS") null else ByteArray(0).toRequestBody()
        }
    }

    suspend fun send(request: ApiRequest, target: File): ApiResponse = withContext(Dispatchers.IO) {
        val call = client.newCall(build(request))
        // Bloklovchi o'qishni korutina bekor bo'lishi bilan uzadi
        val watcher = launch { try { awaitCancellation() } finally { call.cancel() } }
        val start = System.nanoTime()
        try {
            call.execute().use { res ->
                val head = ByteArrayOutputStream()
                var size = 0L
                target.outputStream().use { out ->
                    val input = res.body.byteStream()
                    val buf = ByteArray(64 * 1024)
                    while (true) {
                        val n = input.read(buf)
                        if (n < 0) break
                        out.write(buf, 0, n)
                        if (head.size() < PREVIEW) head.write(buf, 0, minOf(n, PREVIEW - head.size()))
                        size += n
                    }
                }
                val type = res.header("Content-Type")
                val charset = res.body.contentType()?.charset() ?: Charsets.UTF_8
                ApiResponse(
                    res.code, res.message, res.protocol.toString(), (System.nanoTime() - start) / 1_000_000, size,
                    res.headers.toList(), type, text(head.toByteArray(), charset), size > PREVIEW, target,
                )
            }
        } catch (e: IOException) {
            currentCoroutineContext().ensureActive()
            throw e.toToolError()
        } finally {
            watcher.cancel()
        }
    }

    private fun text(b: ByteArray, cs: Charset): String? = if (b.any { it == 0.toByte() } && cs == Charsets.UTF_8) null else String(b, cs)

    companion object { const val PREVIEW = 256 * 1024 }
}

fun Throwable.toToolError(): ToolError = when (this) {
    is ToolError -> this
    is CancellationException -> throw this
    is UnknownHostException -> ToolError(Err.UNKNOWN_HOST, message, this)
    is InterruptedIOException -> ToolError(Err.TIMEOUT, null, this)
    is SSLException -> ToolError(Err.TLS, message, this)
    else -> ToolError(Err.NETWORK, message, this)
}
