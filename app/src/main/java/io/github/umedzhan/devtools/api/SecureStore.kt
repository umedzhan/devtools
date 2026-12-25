package io.github.umedzhan.devtools.api

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.AtomicFile
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.io.File
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** API ma'lumotlari Keystore kaliti bilan shifrlangan bitta faylda turadi (iv[12] | AES-GCM). */
class SecureStore(context: Context) {
    private val file = AtomicFile(File(context.filesDir, "api.bin"))
    private val json = Json { ignoreUnknownKeys = true }
    private val lock = Mutex()

    /** Ikkinchi qiymat: fayl bor, lekin o'qib bo'lmadi. Eski fayl .bad nomi bilan saqlab qo'yiladi. */
    suspend fun load(): kotlin.Pair<ApiData, Boolean> = withContext(Dispatchers.IO) {
        lock.withLock {
            if (!file.baseFile.exists()) return@withLock ApiData() to false
            try {
                val b = file.readFully()
                val c = Cipher.getInstance(MODE).apply { init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, b, 0, 12)) }
                json.decodeFromString<ApiData>(String(c.doFinal(b, 12, b.size - 12))) to false
            } catch (e: Exception) {
                Log.e("SecureStore", "load failed", e)
                file.baseFile.renameTo(File(file.baseFile.path + ".bad"))
                ApiData() to true
            }
        }
    }

    suspend fun save(data: ApiData) = withContext(Dispatchers.IO) {
        lock.withLock {
            val c = Cipher.getInstance(MODE).apply { init(Cipher.ENCRYPT_MODE, key()) }
            val out = c.iv + c.doFinal(json.encodeToString(ApiData.serializer(), data).toByteArray())
            val s = file.startWrite()
            try { s.write(out); file.finishWrite(s) } catch (e: Exception) { file.failWrite(s); throw e }
        }
    }

    private fun key(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").apply {
            init(KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).setKeySize(256).build())
        }.generateKey()
    }

    private companion object { const val ALIAS = "devtools.api"; const val MODE = "AES/GCM/NoPadding" }
}
