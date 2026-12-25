package io.github.umedzhan.devtools

import io.github.umedzhan.devtools.api.*
import io.github.umedzhan.devtools.core.Err
import io.github.umedzhan.devtools.core.ToolError
import kotlinx.coroutines.*
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.RequestBody.Companion.toRequestBody
import org.junit.*
import org.junit.Assert.*
import org.junit.rules.TemporaryFolder
import java.util.concurrent.TimeUnit

class ApiTest {
    @get:Rule val tmp = TemporaryFolder()
    private val server = MockWebServer()
    private val runner = HttpRunner { "file:$it".toByteArray().toRequestBody() }
    @Before fun up() = server.start()
    @After fun down() = server.close()
    private fun send(r: ApiRequest) = runBlocking { runner.send(r, tmp.newFile()) }
    private fun url(p: String = "/") = server.url(p).toString()

    @Test fun getWithParamsAuthAndVariables() {
        server.enqueue(MockResponse.Builder().code(404).addHeader("Content-Type", "application/json").body("""{"ok":false}""").build())
        val r = ApiRequest(url = "{{base}}/a?x=1", params = listOf(Pair("q", "a b&"), Pair("off", "1", false)), auth = Auth(AuthType.BEARER, secret = "{{t}}"))
            .resolve(mapOf("base" to url().trimEnd('/'), "t" to "abc"))
        val res = send(r)
        val got = server.takeRequest()
        assertEquals("/a?x=1&q=a%20b%26", got.target); assertEquals("Bearer abc", got.headers["Authorization"])
        assertEquals(404, res.status); assertEquals("""{"ok":false}""", res.text); assertEquals(12L, res.size)
    }

    @Test fun bodies() {
        repeat(4) { server.enqueue(MockResponse()) }
        send(ApiRequest(method = "POST", url = url(), bodyType = BodyType.JSON, body = "{}"))
        server.takeRequest().let { assertEquals("application/json", it.headers["Content-Type"]); assertEquals("{}", it.body!!.utf8()) }
        send(ApiRequest(method = "PUT", url = url(), bodyType = BodyType.FORM, form = listOf(FormPart("a", "1 &"))))
        assertEquals("a=1+%26", server.takeRequest().body!!.utf8())
        send(ApiRequest(method = "POST", url = url(), bodyType = BodyType.MULTIPART, form = listOf(FormPart("a", "1"), FormPart("f", "u", file = true, fileName = "x.txt"))))
        server.takeRequest().body!!.utf8().let { assertTrue(it.contains("filename=\"x.txt\"") && it.contains("file:u")) }
        send(ApiRequest(method = "GET", url = url(), bodyType = BodyType.JSON, body = "{}"))
        assertEquals(0L, server.takeRequest().bodySize)
    }

    @Test fun bigAndBinary() {
        server.enqueue(MockResponse.Builder().body("x".repeat(400_000)).build())
        send(ApiRequest(url = url())).let { assertTrue(it.truncated); assertEquals(HttpRunner.PREVIEW, it.text!!.length); assertEquals(400_000L, it.file.length()) }
        server.enqueue(MockResponse.Builder().body(okio.Buffer().write(byteArrayOf(0, 1, 2))).build())
        assertNull(send(ApiRequest(url = url())).text)
    }

    @Test fun errors() {
        fun code(r: ApiRequest) = assertThrows(ToolError::class.java) { send(r) }.code
        assertEquals(Err.UNKNOWN_VARIABLE, code(ApiRequest(url = "{{x}}/a"))); assertEquals(Err.BAD_URL, code(ApiRequest(url = "")))
        assertEquals(Err.BAD_HEADER, code(ApiRequest(url = url(), headers = listOf(Pair("a b", "x")))))
        assertEquals(Err.NETWORK, code(ApiRequest(url = "http://127.0.0.1:1")))
    }

    @Test fun cancelIsFast() = runBlocking {
        server.enqueue(MockResponse.Builder().headersDelay(20, TimeUnit.SECONDS).build())
        val start = System.nanoTime()
        val job = launch { runner.send(ApiRequest(url = url()), tmp.newFile()) }
        delay(300); job.cancelAndJoin()
        assertTrue(System.nanoTime() - start < 5_000_000_000)
    }

    @Test fun curlImport() {
        val r = Curl.import("curl -sSL -XPOST 'https://x.tj/a?b=1' \\\n -H \"Content-Type: application/json\" -H 'Authorization: Bearer T' --compressed --data-raw $'{\"a\":\"it\\'s\"}'")
        assertEquals("POST", r.method); assertEquals("https://x.tj/a?b=1", r.url); assertEquals("""{"a":"it's"}""", r.body)
        assertEquals(BodyType.JSON, r.bodyType); assertEquals("T", r.auth.secret)
        val f = Curl.import("curl x.tj -d a=1 -d 'b=2+3' -u u:p")
        assertEquals("POST", f.method); assertEquals(listOf("a" to "1", "b" to "2 3"), f.form.map { it.key to it.value }); assertEquals(Auth(AuthType.BASIC, "u", "p"), f.auth)
        assertEquals("x.tj?q=a%20b", Curl.import("curl -G x.tj --data-urlencode 'q=a b'").url)
        for (bad in listOf("wget x", "curl", "curl 'x", "curl x -H")) failsWith(Err.BAD_CURL) { Curl.import(bad) }
        failsWith(Err.CURL_FILE) { Curl.import("curl x -d @f") }
    }

    @Test fun curlRoundTrip() {
        val r = ApiRequest(method = "PATCH", url = "https://x.tj/a", params = listOf(Pair("q", "a b")), headers = listOf(Pair("X-A", "it's")), auth = Auth(AuthType.BASIC, "u", "p:q"), bodyType = BodyType.JSON, body = "{\"a\":\n1}")
        val b = Curl.import(Curl.export(r))
        assertEquals("https://x.tj/a?q=a%20b", b.url); assertEquals(r.method, b.method); assertEquals(r.body, b.body); assertEquals(r.auth, b.auth); assertEquals("it's", b.headers.first().value)
        val f = ApiRequest(method = "POST", url = "x.tj", bodyType = BodyType.FORM, form = listOf(FormPart("a&", "1 =2")))
        assertEquals(f.form, Curl.import(Curl.export(f)).form)
    }

    @Test fun postman() {
        val c = Postman.import("""{"info":{"name":"C"},"auth":{"type":"bearer","bearer":[{"key":"token","value":"{{t}}"}]},"item":[{"name":"Users","item":[
            {"name":"Create","request":{"method":"POST","header":[{"key":"X","value":"1","disabled":true}],"url":{"raw":"{{b}}/u?p=1","query":[{"key":"p","value":"1"}]},
            "body":{"mode":"raw","raw":"{}","options":{"raw":{"language":"json"}}}}}]},{"name":"S","request":"https://x.tj"}]}""")
        assertEquals("C", c.name); assertEquals(2, c.requests.size)
        c.requests[0].let { assertEquals("Users / Create", it.name); assertEquals("{{b}}/u", it.url); assertEquals("p", it.params.single().key); assertFalse(it.headers.single().enabled); assertEquals(BodyType.JSON, it.bodyType); assertEquals("{{t}}", it.auth.secret) }
        failsWith(Err.BAD_POSTMAN) { Postman.import("{}") }
    }
}
