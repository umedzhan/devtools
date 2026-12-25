package io.github.umedzhan.devtools.core.crypto

import io.github.umedzhan.devtools.core.Err
import io.github.umedzhan.devtools.core.encode.Codec
import io.github.umedzhan.devtools.core.fail
import java.security.GeneralSecurityException
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

internal val random = SecureRandom()
internal fun randomBytes(n: Int) = ByteArray(n).also(random::nextBytes)

/** Parol bilan shifrlash. Format: "DT1." + Base64(salt[16] | iv[12] | shifr + tag[16]). */
object AesPassword {
    const val ITERATIONS = 600_000
    private const val PREFIX = "DT1."
    /** Ilova nomi o'zgarishidan oldingi belgi; ichki format bir xil. */
    private const val OLD_PREFIX = "WT1."
    private const val SALT = 16
    private const val IV = 12
    private const val TAG = 16

    fun encrypt(text: String, password: String): String {
        if (password.isEmpty()) fail(Err.EMPTY_PASSWORD)
        val salt = randomBytes(SALT)
        val iv = randomBytes(IV)
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.ENCRYPT_MODE, derive(password, salt), GCMParameterSpec(TAG * 8, iv))
        return PREFIX + Codec.base64(salt + iv + c.doFinal(text.toByteArray()))
    }

    fun decrypt(payload: String, password: String): String {
        if (password.isEmpty()) fail(Err.EMPTY_PASSWORD)
        val p = payload.trim()
        if (!p.startsWith(PREFIX) && !p.startsWith(OLD_PREFIX)) fail(Err.BAD_FORMAT)
        val data = Codec.unbase64(p.drop(PREFIX.length))
        if (data.size < SALT + IV + TAG) fail(Err.BAD_FORMAT)
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.DECRYPT_MODE, derive(password, data.copyOf(SALT)), GCMParameterSpec(TAG * 8, data, SALT, IV))
        return try {
            String(c.doFinal(data, SALT + IV, data.size - SALT - IV))
        } catch (e: GeneralSecurityException) {
            fail(Err.WRONG_PASSWORD, cause = e)
        }
    }

    private fun derive(password: String, salt: ByteArray): SecretKeySpec {
        val spec = PBEKeySpec(password.toCharArray(), salt, ITERATIONS, 256)
        try {
            return SecretKeySpec(SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded, "AES")
        } finally {
            spec.clearPassword()
        }
    }
}

enum class AesMode(val transformation: String, val ivSize: Int) {
    GCM("AES/GCM/NoPadding", 12),
    CBC("AES/CBC/PKCS5Padding", 16),
}

/** Boshqa tizimlar bilan mos ishlash uchun tayyor kalitli AES. Kalit va IV: hex yoki Base64. */
object AesRaw {
    fun newKey(): String = Codec.hex(randomBytes(32))
    fun newIv(mode: AesMode): String = Codec.hex(randomBytes(mode.ivSize))

    fun encrypt(text: String, mode: AesMode, key: String, iv: String): String =
        Codec.base64(cipher(Cipher.ENCRYPT_MODE, mode, key, iv).doFinal(text.toByteArray()))

    fun decrypt(payload: String, mode: AesMode, key: String, iv: String): String {
        val data = Codec.unbase64(payload)
        val c = cipher(Cipher.DECRYPT_MODE, mode, key, iv)
        val plain = try { c.doFinal(data) } catch (e: GeneralSecurityException) { fail(Err.DECRYPT_FAILED, cause = e) }
        return Codec.utf8(plain)
    }

    private fun cipher(op: Int, mode: AesMode, key: String, iv: String): Cipher {
        val k = bytes(key, setOf(16, 24, 32)) ?: fail(Err.BAD_KEY)
        val v = bytes(iv, setOf(mode.ivSize)) ?: fail(Err.BAD_IV, mode.ivSize.toString())
        val spec = if (mode == AesMode.GCM) GCMParameterSpec(128, v) else IvParameterSpec(v)
        return Cipher.getInstance(mode.transformation).apply { init(op, SecretKeySpec(k, "AES"), spec) }
    }

    private fun bytes(s: String, sizes: Set<Int>): ByteArray? =
        runCatching { Codec.unhex(s) }.getOrNull()?.takeIf { it.size in sizes }
            ?: runCatching { Codec.unbase64(s) }.getOrNull()?.takeIf { it.size in sizes }
}
