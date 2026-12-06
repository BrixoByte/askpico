package com.askpico.pico.data.net

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Refresh-token storage backed by the Android Keystore.
 * The web client uses an httpOnly refresh cookie; native captures the cookie value from the
 * login response Set-Cookie header, encrypts it with a Keystore-generated AES key and keeps it
 * in SharedPreferences. The access token is never persisted (memory only, see ApiClient).
 *
 * NOTE (spec O6): the native refresh flow is unverified against the deployed backend.
 * If the deployment rotates or binds the cookie in a way that rejects native replay,
 * switch TokenRefresher to the body-token variant.
 */
interface TokenStorage {
    var accessToken: String?
    fun saveRefreshToken(token: String)
    fun loadRefreshToken(): String?
    fun clear()
}

class TokenStore(context: Context) : TokenStorage {
    private val prefs = context.getSharedPreferences("pico_tokens", Context.MODE_PRIVATE)

    override var accessToken: String?
        get() = memoryAccessToken
        set(value) {
            memoryAccessToken = value
        }

    override fun saveRefreshToken(token: String) {
        prefs.edit().putString(KEY_REFRESH, encrypt(token)).apply()
    }

    override fun loadRefreshToken(): String? =
        prefs.getString(KEY_REFRESH, null)?.let { runCatching { decrypt(it) }.getOrNull() }

    override fun clear() {
        memoryAccessToken = null
        prefs.edit().clear().apply()
    }

    private fun encrypt(plain: String): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, key())
        val iv = cipher.iv
        val encrypted = cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
        val combined = ByteArray(iv.size + encrypted.size)
        System.arraycopy(iv, 0, combined, 0, iv.size)
        System.arraycopy(encrypted, 0, combined, iv.size, encrypted.size)
        return Base64.encodeToString(combined, Base64.NO_WRAP)
    }

    private fun decrypt(encoded: String): String {
        val combined = Base64.decode(encoded, Base64.NO_WRAP)
        val iv = combined.copyOfRange(0, GCM_IV_LENGTH)
        val encrypted = combined.copyOfRange(GCM_IV_LENGTH, combined.size)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(GCM_TAG_BITS, iv))
        return String(cipher.doFinal(encrypted), Charsets.UTF_8)
    }

    private fun key(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getEntry(KEY_ALIAS, null) as? KeyStore.SecretKeyEntry)?.let { return it.secretKey }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(
            KeyGenParameterSpec.Builder(KEY_ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build(),
        )
        return generator.generateKey()
    }

    private companion object {
        const val KEY_ALIAS = "pico_refresh_key"
        const val KEY_REFRESH = "refresh_token"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val GCM_IV_LENGTH = 12
        const val GCM_TAG_BITS = 128

        @Volatile
        var memoryAccessToken: String? = null
    }
}
