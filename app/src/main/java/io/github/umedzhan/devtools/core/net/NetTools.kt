package io.github.umedzhan.devtools.core.net

import io.github.umedzhan.devtools.core.Err
import io.github.umedzhan.devtools.core.encode.Codec
import io.github.umedzhan.devtools.core.fail
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.WriterException
import com.google.zxing.common.BitMatrix
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import java.net.URI
import java.net.URISyntaxException

object QrTool {
    /** Har katak bitta nuqta; 4 kataklik bo'sh hoshiya standart talabi. */
    fun matrix(text: String): BitMatrix = try {
        QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, 0, 0, mapOf(EncodeHintType.CHARACTER_SET to "UTF-8", EncodeHintType.MARGIN to 4, EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M))
    } catch (e: WriterException) { fail(Err.TOO_LARGE, cause = e) }
}

object UrlTool {
    data class Parts(val scheme: String?, val user: String?, val host: String?, val port: Int?, val path: String?, val query: List<Pair<String, String>>, val fragment: String?)

    fun parse(s: String): Parts {
        val u = try { URI(s.trim()) } catch (e: URISyntaxException) { fail(Err.BAD_URL, e.reason, e) }
        if (u.scheme == null || u.rawAuthority == null) fail(Err.BAD_URL)
        val q = u.rawQuery?.split('&')?.filter { it.isNotEmpty() }?.map { decode(it.substringBefore('=')) to decode(it.substringAfter('=', "")) }.orEmpty()
        return Parts(u.scheme, u.userInfo, u.host ?: u.rawAuthority, u.port.takeIf { it >= 0 }, u.path?.ifEmpty { null }, q, u.fragment)
    }

    private fun decode(s: String) = runCatching { Codec.urlDecode(s) }.getOrDefault(s)
}

object Subnet {
    data class Info(val network: String, val broadcast: String, val mask: String, val wildcard: String, val first: String, val last: String, val hosts: Long, val prefix: Int)

    fun parse(s: String): Info {
        val p = s.trim().split('/')
        if (p.size > 2) fail(Err.BAD_CIDR)
        val ip = ip(p[0])
        val prefix = when {
            p.size == 1 -> 32
            '.' in p[1] -> ip(p[1]).let { m -> (0..32).firstOrNull { mask(it) == m } ?: fail(Err.BAD_CIDR) }
            else -> p[1].toIntOrNull()?.takeIf { it in 0..32 } ?: fail(Err.BAD_CIDR)
        }
        val mask = mask(prefix)
        val net = ip and mask
        val cast = net or (mask xor 0xffffffffL)
        // /31 (RFC 3021) va /32 da tarmoq hamda broadcast manzili ajratilmaydi
        val small = prefix >= 31
        return Info(str(net), str(cast), str(mask), str(mask xor 0xffffffffL), str(if (small) net else net + 1), str(if (small) cast else cast - 1), if (small) cast - net + 1 else cast - net - 1, prefix)
    }

    private fun mask(prefix: Int) = if (prefix == 0) 0L else (0xffffffffL shl (32 - prefix)) and 0xffffffffL
    private fun ip(s: String): Long {
        val o = s.trim().split('.')
        if (o.size != 4 || o.any { !Regex("\\d{1,3}").matches(it) || it.toInt() > 255 }) fail(Err.BAD_CIDR)
        return o.fold(0L) { a, x -> (a shl 8) or x.toLong() }
    }
    private fun str(v: Long) = listOf(24, 16, 8, 0).joinToString(".") { ((v shr it) and 255).toString() }
}

object HttpStatus {
    /** Nomlar rasmiy RFC atamalari, tarjima qilinmaydi. */
    val all: List<Pair<Int, String>> = """
        100 Continue|101 Switching Protocols|102 Processing|103 Early Hints
        200 OK|201 Created|202 Accepted|203 Non-Authoritative Information|204 No Content|205 Reset Content|206 Partial Content|207 Multi-Status|208 Already Reported|226 IM Used
        300 Multiple Choices|301 Moved Permanently|302 Found|303 See Other|304 Not Modified|305 Use Proxy|307 Temporary Redirect|308 Permanent Redirect
        400 Bad Request|401 Unauthorized|402 Payment Required|403 Forbidden|404 Not Found|405 Method Not Allowed|406 Not Acceptable|407 Proxy Authentication Required|408 Request Timeout|409 Conflict|410 Gone|411 Length Required|412 Precondition Failed|413 Content Too Large|414 URI Too Long|415 Unsupported Media Type|416 Range Not Satisfiable|417 Expectation Failed|418 I'm a teapot|421 Misdirected Request|422 Unprocessable Content|423 Locked|424 Failed Dependency|425 Too Early|426 Upgrade Required|428 Precondition Required|429 Too Many Requests|431 Request Header Fields Too Large|451 Unavailable For Legal Reasons
        500 Internal Server Error|501 Not Implemented|502 Bad Gateway|503 Service Unavailable|504 Gateway Timeout|505 HTTP Version Not Supported|506 Variant Also Negotiates|507 Insufficient Storage|508 Loop Detected|510 Not Extended|511 Network Authentication Required
    """.trim().split(Regex("[|\\n]")).map { it.trim() }.map { it.take(3).toInt() to it.drop(4) }

    fun name(code: Int): String = all.firstOrNull { it.first == code }?.second.orEmpty()
}
