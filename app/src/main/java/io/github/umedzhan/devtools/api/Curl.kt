package io.github.umedzhan.devtools.api

import io.github.umedzhan.devtools.core.Err
import io.github.umedzhan.devtools.core.encode.Codec
import io.github.umedzhan.devtools.core.fail
import io.github.umedzhan.devtools.core.text.JsonTool

object Curl {
    fun export(r: ApiRequest): String {
        val out = mutableListOf("curl")
        out += "-X ${r.method}"
        val query = r.params.filter { it.enabled && it.key.isNotBlank() }.map { it.key to it.value } +
            if (r.auth.type == AuthType.API_KEY && r.auth.inQuery) listOf(r.auth.name to r.auth.secret) else emptyList()
        val base = r.url.trim().substringBefore('#')
        val url = if (query.isEmpty()) base else base + (if ('?' in base) "&" else "?") + query.joinToString("&") { "${encode(it.first)}=${encode(it.second)}" }
        out += quote(url)
        val headers = r.headers.filter { it.enabled && it.key.isNotBlank() }
        headers.forEach { out += "-H " + quote("${it.key}: ${it.value}") }
        when (r.auth.type) {
            AuthType.BEARER -> out += "-H " + quote("Authorization: Bearer ${r.auth.secret}")
            AuthType.BASIC -> out += "-u " + quote("${r.auth.name}:${r.auth.secret}")
            AuthType.API_KEY -> if (!r.auth.inQuery) out += "-H " + quote("${r.auth.name}: ${r.auth.secret}")
            AuthType.NONE -> Unit
        }
        if (r.allowsBody) {
            val parts = r.form.filter { it.enabled && it.key.isNotBlank() }
            val typed = headers.any { it.key.equals("Content-Type", true) }
            when (r.bodyType) {
                BodyType.JSON, BodyType.TEXT -> {
                    if (!typed) out += "-H " + quote("Content-Type: " + if (r.bodyType == BodyType.JSON) "application/json" else "text/plain; charset=utf-8")
                    out += "--data-raw " + quote(r.body)
                }
                BodyType.FORM -> parts.filterNot { it.file }.forEach { out += "--data-urlencode " + quote("${encode(it.key)}=${it.value}") }
                BodyType.MULTIPART -> parts.forEach { out += if (it.file) "-F " + quote("${it.key}=@${it.fileName}") else "--form-string " + quote("${it.key}=${it.value}") }
                BodyType.NONE -> Unit
            }
        }
        return out.joinToString(" \\\n  ")
    }

    /** {{o'zgaruvchi}} belgilari kodlanmaydi. */
    private fun encode(s: String) = if ("{{" in s) s else Codec.urlEncode(s)
    private fun quote(s: String) = "'" + s.replace("'", "'\\''") + "'"

    private val withValue = setOf("-o", "--output", "-m", "--max-time", "--connect-timeout", "-x", "--proxy", "-c", "--cookie-jar", "--retry", "-w", "--write-out", "--cacert", "--cert", "--key", "-E", "--resolve", "--max-redirs", "-D", "--dump-header", "-r", "--range", "--ciphers", "-T", "--upload-file", "-K", "--config")

    fun import(command: String): ApiRequest {
        val t = tokens(command)
        if (t.firstOrNull()?.substringAfterLast('/') !in listOf("curl", "curl.exe")) fail(Err.BAD_CURL)
        var method: String? = null
        var url: String? = null
        var get = false
        var json = false
        var auth = Auth()
        val headers = mutableListOf<Pair>()
        val data = mutableListOf<String>()
        val form = mutableListOf<FormPart>()
        var i = 1
        while (i < t.size) {
            var a = t[i++]
            var inline: String? = null
            if (a.startsWith("--") && '=' in a) { inline = a.substringAfter('='); a = a.substringBefore('=') }
            // -XPOST, -sSLd body kabi yopishgan qisqa bayroqlar
            if (a.length > 2 && a[0] == '-' && a[1] != '-') {
                val at = (1 until a.length).firstOrNull { a[it] in "XHdFuAebomxcwEDrTK" }
                if (at != null) { inline = a.substring(at + 1).ifEmpty { null }; if ('G' in a.substring(1, at)) get = true; if ('I' in a.substring(1, at)) method = method ?: "HEAD"; a = "-" + a[at] }
                else { if ('G' in a) get = true; if ('I' in a) method = method ?: "HEAD"; continue }
            }
            fun value() = inline ?: t.getOrNull(i++) ?: fail(Err.BAD_CURL, a)
            when (a) {
                "-X", "--request" -> method = value().uppercase()
                "-H", "--header" -> value().let { headers += Pair(it.substringBefore(':').trim(), it.substringAfter(':', "").trim()) }
                "-d", "--data", "--data-ascii", "--data-binary" -> value().let { if (it.startsWith("@")) fail(Err.CURL_FILE, it); data += it }
                "--data-raw" -> data += value()
                "--json" -> { data += value(); json = true }
                "--data-urlencode" -> value().let { data += if ('=' in it) it.substringBefore('=').let { k -> if (k.isEmpty()) "" else "$k=" } + Codec.urlEncode(it.substringAfter('=')) else Codec.urlEncode(it) }
                "-F", "--form", "--form-string" -> value().let {
                    val v = it.substringAfter('=', "")
                    form += if (a != "--form-string" && v.startsWith("@")) FormPart(it.substringBefore('='), "", file = true, fileName = v.drop(1).substringBefore(';').substringAfterLast('/')) else FormPart(it.substringBefore('='), v)
                }
                "-u", "--user" -> value().let { auth = Auth(AuthType.BASIC, it.substringBefore(':'), it.substringAfter(':', "")) }
                "-A", "--user-agent" -> headers += Pair("User-Agent", value())
                "-e", "--referer" -> headers += Pair("Referer", value())
                "-b", "--cookie" -> headers += Pair("Cookie", value())
                "-G", "--get" -> get = true
                "-I", "--head" -> method = method ?: "HEAD"
                "--url" -> url = value()
                in withValue -> value()
                else -> if (!a.startsWith("-") && url == null) url = a
            }
        }
        var u = url ?: fail(Err.BAD_CURL)
        if (get && data.isNotEmpty()) { u += (if ('?' in u) "&" else "?") + data.joinToString("&"); data.clear() }
        val verb = method ?: if (get || (data.isEmpty() && form.isEmpty())) "GET" else "POST"
        if (verb !in ApiRequest.METHODS) fail(Err.BAD_CURL, verb)
        headers.firstOrNull { it.key.equals("Authorization", true) && it.value.startsWith("Bearer ", true) }?.let { headers -= it; auth = Auth(AuthType.BEARER, secret = it.value.drop(7).trim()) }
        val base = ApiRequest(method = verb, url = u, headers = headers, auth = auth)
        if (form.isNotEmpty()) return base.copy(bodyType = BodyType.MULTIPART, form = form, headers = headers.filterNot { it.key.equals("Content-Type", true) })
        if (data.isEmpty()) return base
        val type = headers.firstOrNull { it.key.equals("Content-Type", true) }?.value.orEmpty()
        val body = data.joinToString(if (json) "" else "&")
        return when {
            json || "json" in type || (type.isEmpty() && body.trimStart().startsWith("{") && runCatching { JsonTool.parse(body) }.isSuccess) -> base.copy(bodyType = BodyType.JSON, body = body)
            type.isEmpty() || "x-www-form-urlencoded" in type -> {
                val parts = body.split('&').filter { it.isNotEmpty() }
                fun dec(s: String) = runCatching { Codec.urlDecode(s) }.getOrDefault(s)
                // Juftlik bo'lmagan tana o'zgarmasdan, matn sifatida ketadi
                if (parts.all { '=' in it }) base.copy(bodyType = BodyType.FORM, form = parts.map { FormPart(dec(it.substringBefore('=')), dec(it.substringAfter('='))) })
                else base.copy(bodyType = BodyType.TEXT, body = body, headers = if (type.isEmpty()) headers + Pair("Content-Type", "application/x-www-form-urlencoded") else headers)
            }
            else -> base.copy(bodyType = BodyType.TEXT, body = body)
        }
    }

    private fun tokens(s: String): List<String> {
        val out = mutableListOf<String>()
        val cur = StringBuilder()
        var open = false
        var i = 0
        while (i < s.length) {
            val c = s[i]
            when {
                c.isWhitespace() -> { if (open) { out += cur.toString(); cur.clear(); open = false } }
                c == '\\' -> { val n = s.getOrNull(++i); if (n == '\r' && s.getOrNull(i + 1) == '\n') i++ else if (n != null && n != '\n') { cur.append(n); open = true } }
                c == '\'' || (c == '$' && s.getOrNull(i + 1) == '\'') -> {
                    val ansi = c == '$'
                    if (ansi) i++
                    open = true
                    while (true) {
                        val x = s.getOrNull(++i) ?: fail(Err.BAD_CURL)
                        if (x == '\'') break
                        if (!ansi || x != '\\') { cur.append(x); continue }
                        when (val e = s.getOrNull(++i) ?: fail(Err.BAD_CURL)) {
                            'n' -> cur.append('\n'); 't' -> cur.append('\t'); 'r' -> cur.append('\r')
                            'u' -> { cur.append((s.drop(i + 1).take(4).toIntOrNull(16) ?: fail(Err.BAD_CURL)).toChar()); i += 4 }
                            else -> cur.append(e)
                        }
                    }
                }
                c == '"' -> {
                    open = true
                    while (true) {
                        val x = s.getOrNull(++i) ?: fail(Err.BAD_CURL)
                        if (x == '"') break
                        val n = s.getOrNull(i + 1)
                        if (x == '\\' && n != null && n in "\"\\$`\n") { i++; if (n != '\n') cur.append(n) } else cur.append(x)
                    }
                }
                else -> { cur.append(c); open = true }
            }
            i++
        }
        if (open) out += cur.toString()
        return out
    }
}
