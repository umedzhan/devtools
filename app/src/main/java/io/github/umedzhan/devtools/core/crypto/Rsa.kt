package io.github.umedzhan.devtools.core.crypto

import io.github.umedzhan.devtools.core.Err
import io.github.umedzhan.devtools.core.encode.Codec
import io.github.umedzhan.devtools.core.fail
import java.security.GeneralSecurityException
import java.security.Key
import java.security.KeyFactory
import java.security.KeyPairGenerator
import java.security.interfaces.RSAKey
import java.security.spec.MGF1ParameterSpec
import java.security.spec.PKCS8EncodedKeySpec
import java.security.spec.X509EncodedKeySpec
import javax.crypto.Cipher
import javax.crypto.spec.OAEPParameterSpec
import javax.crypto.spec.PSource

/** RSA-OAEP, SHA-256 (MGF1 ham SHA-256: OpenSSL va WebCrypto bilan mos). */
object Rsa {
    data class Pair(val publicPem: String, val privatePem: String)

    private val oaep = OAEPParameterSpec("SHA-256", "MGF1", MGF1ParameterSpec.SHA256, PSource.PSpecified.DEFAULT)

    fun generate(bits: Int): Pair {
        val kp = KeyPairGenerator.getInstance("RSA").apply { initialize(bits, random) }.generateKeyPair()
        return Pair(pem("PUBLIC KEY", kp.public.encoded), pem("PRIVATE KEY", kp.private.encoded))
    }

    fun encrypt(text: String, publicPem: String): String {
        val key = key { KeyFactory.getInstance("RSA").generatePublic(X509EncodedKeySpec(der(publicPem, "PUBLIC KEY"))) }
        val data = text.toByteArray()
        val max = ((key as RSAKey).modulus.bitLength() + 7) / 8 - 66
        if (data.size > max) fail(Err.TOO_LONG, max.toString())
        return Codec.base64(cipher(Cipher.ENCRYPT_MODE, key).doFinal(data))
    }

    fun decrypt(payload: String, privatePem: String): String {
        val key = key { KeyFactory.getInstance("RSA").generatePrivate(PKCS8EncodedKeySpec(der(privatePem, "PRIVATE KEY"))) }
        val data = Codec.unbase64(payload)
        return try { Codec.utf8(cipher(Cipher.DECRYPT_MODE, key).doFinal(data)) } catch (e: GeneralSecurityException) { fail(Err.DECRYPT_FAILED, cause = e) }
    }

    private fun cipher(op: Int, key: Key) = Cipher.getInstance("RSA/ECB/OAEPPadding").apply { init(op, key, oaep) }

    private fun key(block: () -> Key): Key = try { block() } catch (e: GeneralSecurityException) { fail(Err.BAD_KEY, cause = e) }

    private fun pem(label: String, der: ByteArray) =
        "-----BEGIN $label-----\n" + Codec.base64(der).chunked(64).joinToString("\n") + "\n-----END $label-----"

    private fun der(pem: String, label: String): ByteArray {
        val m = Regex("-----BEGIN $label-----(.*?)-----END $label-----", RegexOption.DOT_MATCHES_ALL).find(pem) ?: fail(Err.BAD_KEY)
        return Codec.unbase64(m.groupValues[1])
    }
}
