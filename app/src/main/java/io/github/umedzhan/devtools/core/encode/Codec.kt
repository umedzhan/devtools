package io.github.umedzhan.devtools.core.encode

import io.github.umedzhan.devtools.core.Err
import io.github.umedzhan.devtools.core.fail
import java.net.URLDecoder
import java.net.URLEncoder
import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.util.Base64

object Codec {
    fun base64(b: ByteArray, url: Boolean = false): String =
        if (url) Base64.getUrlEncoder().withoutPadding().encodeToString(b) else Base64.getEncoder().encodeToString(b)

    /** Oddiy va URL alifbosini, bo'shliq va yetishmagan "=" ni ham qabul qiladi. */
    fun unbase64(s: String): ByteArray {
        val clean = s.filterNot { it.isWhitespace() }.replace('-', '+').replace('_', '/').trimEnd('=')
        return try { Base64.getDecoder().decode(clean) } catch (e: IllegalArgumentException) { fail(Err.BAD_BASE64, cause = e) }
    }

    fun hex(b: ByteArray, separator: String = ""): String = b.joinToString(separator) { "%02x".format(it) }

    fun unhex(s: String): ByteArray {
        val clean = s.replace(Regex("0[xX]|[\\s:,-]"), "")
        if (clean.length % 2 != 0 || clean.any { Character.digit(it, 16) < 0 || it.code > 127 }) fail(Err.BAD_HEX)
        return ByteArray(clean.length / 2) { clean.substring(it * 2, it * 2 + 2).toInt(16).toByte() }
    }

    /** Qat'iy UTF-8: ikkilik ma'lumot jimgina buzib ko'rsatilmaydi. */
    fun utf8(b: ByteArray): String =
        try { Charsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(b)).toString() } catch (e: CharacterCodingException) { fail(Err.NOT_TEXT, cause = e) }

    fun urlEncode(s: String): String = URLEncoder.encode(s, "UTF-8").replace("+", "%20").replace("%7E", "~").replace("*", "%2A")

    fun urlDecode(s: String, plusAsSpace: Boolean = true): String =
        try { URLDecoder.decode(if (plusAsSpace) s else s.replace("+", "%2B"), "UTF-8") } catch (e: IllegalArgumentException) { fail(Err.BAD_URL_ENCODING, cause = e) }

    fun htmlEncode(s: String): String = buildString(s.length + 16) {
        for (c in s) when (c) {
            '&' -> append("&amp;"); '<' -> append("&lt;"); '>' -> append("&gt;"); '"' -> append("&quot;"); '\'' -> append("&#39;")
            else -> append(c)
        }
    }

    private val entities = mapOf(
        "amp" to "&", "lt" to "<", "gt" to ">", "quot" to "\"", "apos" to "'", "nbsp" to "\u00a0", "copy" to "©", "reg" to "®", "trade" to "™",
        "hellip" to "…", "mdash" to "—", "ndash" to "–", "laquo" to "«", "raquo" to "»", "lsquo" to "‘", "rsquo" to "’", "ldquo" to "“", "rdquo" to "”",
        "euro" to "€", "pound" to "£", "sect" to "§", "deg" to "°", "times" to "×", "divide" to "÷", "middot" to "·", "bull" to "•", "larr" to "←", "rarr" to "→",
    )

    fun htmlDecode(s: String): String = Regex("&(#[xX][0-9a-fA-F]{1,6}|#[0-9]{1,7}|[A-Za-z]+);").replace(s) { m ->
        val e = m.groupValues[1]
        val code = when {
            e.startsWith("#x", true) -> e.drop(2).toInt(16)
            e.startsWith("#") -> e.drop(1).toInt()
            else -> return@replace entities[e] ?: m.value
        }
        if (Character.isValidCodePoint(code) && code !in 0xD800..0xDFFF) String(Character.toChars(code)) else m.value
    }
}
