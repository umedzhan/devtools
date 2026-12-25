package io.github.umedzhan.devtools.ui.api

import android.app.Application
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import io.github.umedzhan.devtools.api.*
import io.github.umedzhan.devtools.core.Err
import io.github.umedzhan.devtools.core.ToolError
import io.github.umedzhan.devtools.core.fail
import io.github.umedzhan.devtools.core.text.JsonTool
import io.github.umedzhan.devtools.ui.components.Outcome
import kotlinx.coroutines.*
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.RequestBody
import okio.BufferedSink
import okio.source
import java.io.File
import java.io.IOException

class ShownResponse(val response: ApiResponse, /** Ko'rsatishga tayyor qatorlar. */ val lines: List<String>, val copy: String)

class ApiModel(app: Application) : AndroidViewModel(app) {
    private val store = SecureStore(app)
    private val runner = HttpRunner(::fileBody)
    private var saving: Job? = null
    private var sending: Job? = null

    var ready by mutableStateOf(false); private set
    var loadFailed by mutableStateOf(false)
    var data by mutableStateOf(ApiData()); private set
    var result by mutableStateOf<Outcome<ShownResponse>>(Outcome.Idle); private set

    init {
        viewModelScope.launch {
            val (d, bad) = store.load()
            data = d; loadFailed = bad; ready = true
        }
    }

    /** Tez-tez yozilganda diskka faqat oxirgi holat tushadi. */
    fun update(block: (ApiData) -> ApiData) {
        if (!ready) return
        data = block(data)
        saving?.cancel()
        saving = viewModelScope.launch { delay(500); write() }
    }

    /** Ilova fonga o'tganda kutmasdan saqlash. */
    fun flush() { if (saving?.isActive == true) { saving?.cancel(); saving = viewModelScope.launch { write() } } }

    private suspend fun write() = withContext(NonCancellable) {
        try { store.save(data) } catch (e: Exception) { android.util.Log.e("ApiModel", "save failed", e) }
    }

    fun draft(block: (ApiRequest) -> ApiRequest) = update { it.copy(draft = block(it.draft)) }
    fun open(r: ApiRequest) { cancel(); result = Outcome.Idle; draft { r } }

    fun send() {
        if (sending?.isActive == true) return
        val request = data.draft
        val vars = data.variables
        result = Outcome.Busy
        sending = viewModelScope.launch {
            val start = System.currentTimeMillis()
            var status: Int? = null
            var millis = 0L
            val out = try {
                val file = File(getApplication<Application>().cacheDir, "response.bin")
                val res = runner.send(request.resolve(vars), file)
                status = res.status; millis = res.millis
                Outcome.Ok(withContext(Dispatchers.Default) { shown(res) })
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                millis = System.currentTimeMillis() - start
                Outcome.Failed(e.toToolError())
            }
            result = out
            // Yuborilmagan (manzili noto'g'ri) so'rov tarixga tushmaydi
            val code = (out as? Outcome.Failed)?.error?.code
            if (code == null || code in setOf(Err.NETWORK, Err.TIMEOUT, Err.TLS, Err.UNKNOWN_HOST))
                update { it.copy(history = (listOf(HistoryItem(time = start, request = request, status = status, millis = millis)) + it.history).take(100)) }
        }
    }

    fun cancel() { if (sending?.isActive == true) { sending?.cancel(); result = Outcome.Idle } }

    private fun shown(r: ApiResponse): ShownResponse {
        val raw = r.text.orEmpty()
        val text = if (!r.truncated && raw.trimStart().firstOrNull() in listOf('{', '[')) try { JsonTool.pretty(raw) } catch (_: ToolError) { raw } catch (_: StackOverflowError) { raw } else raw
        // Juda uzun qator bitta Text'da sekin chiziladi
        return ShownResponse(r, if (text.isEmpty()) emptyList() else text.lines().flatMap { if (it.length > 2000) it.chunked(2000) else listOf(it) }, text)
    }

    fun saveResponse(uri: Uri, done: (Boolean) -> Unit) {
        val file = (result as? Outcome.Ok)?.value?.response?.file ?: return done(false)
        viewModelScope.launch {
            done(withContext(Dispatchers.IO) {
                try { getApplication<Application>().contentResolver.openOutputStream(uri)!!.use { o -> file.inputStream().use { it.copyTo(o) } }; true } catch (_: Exception) { false }
            })
        }
    }

    fun importPostman(uri: Uri, done: (Outcome<Int>) -> Unit) {
        viewModelScope.launch {
            val r = withContext(Dispatchers.IO) {
                try {
                    val text = getApplication<Application>().contentResolver.openInputStream(uri)!!.use { s ->
                        val b = okio.Buffer()
                        val src = s.source()
                        while (src.read(b, 64 * 1024) >= 0) if (b.size > 20_000_000) fail(Err.TOO_LARGE)
                        b.readUtf8()
                    }
                    Outcome.Ok(Postman.import(text.removePrefix("\uFEFF")))
                } catch (e: ToolError) { Outcome.Failed(e) } catch (e: Exception) { Outcome.Failed(ToolError(Err.FILE_UNREADABLE, null, e)) }
            }
            when (r) {
                is Outcome.Ok -> { update { it.copy(collections = it.collections + r.value) }; done(Outcome.Ok(r.value.requests.size)) }
                is Outcome.Failed -> done(r)
                else -> Unit
            }
        }
    }

    fun fileName(uri: Uri): String {
        val cr = getApplication<Application>().contentResolver
        try { cr.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) } catch (_: SecurityException) { }
        return cr.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { if (it.moveToFirst()) it.getString(0) else null } ?: uri.lastPathSegment ?: "file"
    }

    private fun fileBody(uri: String): RequestBody {
        if (uri.isEmpty()) fail(Err.FILE_UNREADABLE)
        val cr = getApplication<Application>().contentResolver
        val u = Uri.parse(uri)
        val type = try { cr.openInputStream(u)?.close() ?: fail(Err.FILE_UNREADABLE); cr.getType(u) } catch (e: IOException) { fail(Err.FILE_UNREADABLE, cause = e) } catch (e: SecurityException) { fail(Err.FILE_UNREADABLE, cause = e) }
        return object : RequestBody() {
            override fun contentType() = (type ?: "application/octet-stream").toMediaTypeOrNull()
            override fun writeTo(sink: BufferedSink) { (cr.openInputStream(u) ?: throw IOException("file")).source().use { sink.writeAll(it) } }
        }
    }
}
