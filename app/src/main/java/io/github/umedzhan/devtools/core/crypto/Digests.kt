package io.github.umedzhan.devtools.core.crypto

import io.github.umedzhan.devtools.core.Err
import io.github.umedzhan.devtools.core.encode.Codec
import io.github.umedzhan.devtools.core.fail
import io.github.umedzhan.devtools.core.text.JsonTool
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import java.security.MessageDigest
import java.util.UUID
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec
import kotlin.math.log2

enum class HashAlg(val label: String, val jca: String, val hmac: String, val weak: Boolean) {
    MD5("MD5", "MD5", "HmacMD5", true),
    SHA1("SHA-1", "SHA-1", "HmacSHA1", true),
    SHA256("SHA-256", "SHA-256", "HmacSHA256", false),
    SHA512("SHA-512", "SHA-512", "HmacSHA512", false),
}

object Digests {
    fun hash(alg: HashAlg, data: ByteArray): String = Codec.hex(MessageDigest.getInstance(alg.jca).digest(data))

    fun hmac(alg: HashAlg, key: ByteArray, data: ByteArray): ByteArray = hmac(alg.hmac, key, data)

    internal fun hmac(jca: String, key: ByteArray, data: ByteArray): ByteArray {
        if (key.isEmpty()) fail(Err.BAD_KEY)
        return Mac.getInstance(jca).apply { init(SecretKeySpec(key, jca)) }.doFinal(data)
    }
}

object Jwt {
    data class Decoded(val header: String, val payload: String, val alg: String?, val issuedAt: Long?, val expiresAt: Long?)

    fun decode(token: String): Decoded {
        val p = parts(token)
        val header = section(p[0])
        val payload = section(p[1])
        fun time(k: String) = (payload[k] as? JsonPrimitive)?.content?.toDoubleOrNull()?.toLong()
        return Decoded(JsonTool.pretty(header), JsonTool.pretty(payload), alg(header), time("iat"), time("exp"))
    }

    /** Faqat HS256/384/512. Algoritm tokendan o'qiladi, shuning uchun "none" hech qachon o'tmaydi. */
    fun verify(token: String, secret: String): Boolean {
        val p = parts(token)
        val alg = alg(section(p[0]))
        val jca = when (alg) { "HS256" -> "HmacSHA256"; "HS384" -> "HmacSHA384"; "HS512" -> "HmacSHA512"; else -> fail(Err.JWT_ALG, alg ?: "?") }
        val expected = Digests.hmac(jca, secret.toByteArray(), "${p[0]}.${p[1]}".toByteArray())
        val actual = try { Codec.unbase64(p[2]) } catch (_: Exception) { return false }
        return MessageDigest.isEqual(expected, actual)
    }

    private fun alg(h: JsonObject) = (h["alg"] as? JsonPrimitive)?.content
    private fun parts(t: String) = t.trim().removePrefix("Bearer ").trim().split('.').also { if (it.size != 3) fail(Err.BAD_JWT) }
    private fun section(s: String): JsonObject =
        try { JsonTool.parse(Codec.utf8(Codec.unbase64(s))) as? JsonObject } catch (_: Exception) { null } ?: fail(Err.BAD_JWT)
}

object Generators {
    const val LOWER = "abcdefghijklmnopqrstuvwxyz"
    const val UPPER = "ABCDEFGHIJKLMNOPQRSTUVWXYZ"
    const val DIGITS = "0123456789"
    const val SYMBOLS = "!@#$%^&*()-_=+[]{};:,.?/"

    /** Har tanlangan to'plamdan kamida bitta belgi qatnashadi. */
    fun password(length: Int, sets: List<String>): String {
        if (sets.isEmpty()) fail(Err.NO_CHARSET)
        require(length >= sets.size)
        val all = sets.joinToString("")
        while (true) {
            val s = CharArray(length) { all[random.nextInt(all.length)] }.concatToString()
            if (sets.all { set -> s.any { it in set } }) return s
        }
    }

    fun entropyBits(length: Int, sets: List<String>): Int =
        if (sets.isEmpty()) 0 else (length * log2(sets.sumOf { it.length }.toDouble())).toInt()

    fun uuid4(): String = UUID.randomUUID().toString()

    /** Vaqt bo'yicha tartiblanadigan UUID (RFC 9562). */
    fun uuid7(now: Long = System.currentTimeMillis()): String {
        val r = randomBytes(10)
        val msb = (now shl 16) or 0x7000L or (((r[0].toLong() and 0x0f) shl 8) or (r[1].toLong() and 0xff))
        var lsb = 0L
        for (i in 2..9) lsb = (lsb shl 8) or (r[i].toLong() and 0xff)
        return UUID(msb, (lsb and 0x3fffffffffffffffL) or Long.MIN_VALUE).toString()
    }
}
