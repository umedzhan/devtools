package io.github.umedzhan.devtools

import io.github.umedzhan.devtools.core.Err
import io.github.umedzhan.devtools.core.ToolError
import io.github.umedzhan.devtools.core.crypto.*
import io.github.umedzhan.devtools.core.encode.Codec
import org.junit.Assert.*
import org.junit.Test

fun failsWith(code: Err, block: () -> Unit) {
    val e = assertThrows(ToolError::class.java) { block() }
    assertEquals(code, e.code)
}

class CryptoTest {
    @Test fun hashVectors() {
        val abc = "abc".toByteArray()
        assertEquals("900150983cd24fb0d6963f7d28e17f72", Digests.hash(HashAlg.MD5, abc))
        assertEquals("a9993e364706816aba3e25717850c26c9cd0d89d", Digests.hash(HashAlg.SHA1, abc))
        assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", Digests.hash(HashAlg.SHA256, abc))
        assertTrue(Digests.hash(HashAlg.SHA512, abc).startsWith("ddaf35a193617abacc417349ae204131"))
    }

    // RFC 4231, 2-misol
    @Test fun hmacVector() = assertEquals(
        "5bdcc146bf60754e6a042426089575c75a003f089d2739839dec58b964ec3843",
        Codec.hex(Digests.hmac(HashAlg.SHA256, "Jefe".toByteArray(), "what do ya want for nothing?".toByteArray())),
    )

    // NIST SP 800-38A F.2.5 (birinchi blok) va GCM spetsifikatsiyasi 13-14-misollar kaliti
    @Test fun aesVectors() {
        val key = "603deb1015ca71be2b73aef0857d77811f352c073b6108d72d9810a30914dff4"
        val plain = String(Codec.unhex("6bc1bee22e409f96e93d7e117393172a"), Charsets.ISO_8859_1)
        val c = javax.crypto.Cipher.getInstance(AesMode.CBC.transformation)
        c.init(1, javax.crypto.spec.SecretKeySpec(Codec.unhex(key), "AES"), javax.crypto.spec.IvParameterSpec(Codec.unhex("000102030405060708090a0b0c0d0e0f")))
        assertEquals("f58c4c04d6e5f1ba779eabfb5f7bfbd6", Codec.hex(c.doFinal(plain.toByteArray(Charsets.ISO_8859_1))).take(32))
        val empty = AesRaw.encrypt("", AesMode.GCM, "00".repeat(32), "00".repeat(12))
        assertEquals("530f8afbc74536b9a963b4f1c4cb738b", Codec.hex(Codec.unbase64(empty)))
    }

    @Test fun aesRawRoundTrip() = AesMode.entries.forEach { m ->
        val k = AesRaw.newKey(); val iv = AesRaw.newIv(m)
        assertEquals("Салом ӣӯқғҳҷ", AesRaw.decrypt(AesRaw.encrypt("Салом ӣӯқғҳҷ", m, k, iv), m, k, iv))
        failsWith(Err.BAD_KEY) { AesRaw.encrypt("x", m, "abcd", iv) }
        failsWith(Err.BAD_IV) { AesRaw.encrypt("x", m, k, "abcd") }
    }

    @Test fun aesPassword() {
        val a = AesPassword.encrypt("сирр 🔐", "p")
        assertNotEquals(a, AesPassword.encrypt("сирр 🔐", "p"))
        assertEquals("сирр 🔐", AesPassword.decrypt(a, "p"))
        assertEquals("сирр 🔐", AesPassword.decrypt("WT1." + a.drop(4), "p"))
        failsWith(Err.WRONG_PASSWORD) { AesPassword.decrypt(a, "q") }
        val i = a.length / 2
        failsWith(Err.WRONG_PASSWORD) { AesPassword.decrypt(a.replaceRange(i, i + 1, if (a[i] == 'A') "B" else "A"), "p") }
        failsWith(Err.BAD_FORMAT) { AesPassword.decrypt("hello", "p") }
        failsWith(Err.EMPTY_PASSWORD) { AesPassword.encrypt("x", "") }
    }

    @Test fun rsa() {
        val k = Rsa.generate(2048)
        assertEquals("salom", Rsa.decrypt(Rsa.encrypt("salom", k.publicPem), k.privatePem))
        failsWith(Err.TOO_LONG) { Rsa.encrypt("x".repeat(191), k.publicPem) }
        Rsa.encrypt("x".repeat(190), k.publicPem)
        failsWith(Err.BAD_KEY) { Rsa.encrypt("x", k.privatePem) }
        failsWith(Err.DECRYPT_FAILED) { Rsa.decrypt(Rsa.encrypt("x", Rsa.generate(2048).publicPem), k.privatePem) }
    }

    private val token = "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJzdWIiOiIxMjM0NTY3ODkwIiwibmFtZSI6IkpvaG4gRG9lIiwiaWF0IjoxNTE2MjM5MDIyfQ.SflKxwRJSMeKKF2QT4fwpMeJf36POk6yJV_adQssw5c"

    @Test fun jwt() {
        assertEquals(1516239022L, Jwt.decode(token).issuedAt)
        assertTrue(Jwt.verify(token, "your-256-bit-secret"))
        assertFalse(Jwt.verify(token, "other"))
        failsWith(Err.BAD_JWT) { Jwt.decode("a.b") }
        failsWith(Err.JWT_ALG) { Jwt.verify(Codec.base64("""{"alg":"none"}""".toByteArray(), true) + ".e30.", "x") }
    }

    @Test fun generators() {
        val sets = listOf(Generators.LOWER, Generators.DIGITS)
        repeat(50) { Generators.password(8, sets).let { p -> assertEquals(8, p.length); assertTrue(p.any { it.isDigit() } && p.any { it.isLowerCase() }) } }
        assertTrue(Regex("[0-9a-f]{8}-[0-9a-f]{4}-7[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}").matches(Generators.uuid7()))
        assertTrue(Generators.uuid7(0x0123456789ABL).startsWith("01234567-89ab-7"))
        assertEquals(4, java.util.UUID.fromString(Generators.uuid4()).version())
    }
}
