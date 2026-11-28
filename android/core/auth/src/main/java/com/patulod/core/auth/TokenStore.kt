package com.patulod.core.auth

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.core.content.edit
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Keeps the API token, and the account as last read with it, encrypted at
 * rest (stack.md §9): AES-GCM under a key that never leaves the Android
 * Keystore. Both apps have backups off, so the ciphertext stays on this
 * device, where the key is.
 */
internal class TokenStore(context: Context) {

    private val prefs = context.getSharedPreferences("patulod_session", Context.MODE_PRIVATE)

    fun read(): String? = prefs.getString(KEY_TOKEN, null)?.let { stored ->
        // A key that no longer opens the token (e.g. after a device reset of the keystore) means signed out.
        runCatching { decrypt(stored) }.getOrElse { clear(); null }
    }

    fun write(token: String) = prefs.edit { putString(KEY_TOKEN, encrypt(token)) }

    /** The account as JSON, as the API last showed it; null when none is kept or it can't be opened. */
    fun readUser(): String? = prefs.getString(KEY_USER, null)?.let { runCatching { decrypt(it) }.getOrNull() }

    fun writeUser(json: String) = prefs.edit { putString(KEY_USER, encrypt(json)) }

    fun clear() = prefs.edit {
        remove(KEY_TOKEN)
        remove(KEY_USER)
    }

    private fun encrypt(plain: String): String {
        val cipher = Cipher.getInstance(TRANSFORMATION).apply { init(Cipher.ENCRYPT_MODE, key()) }
        val sealed = cipher.iv + cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
        return Base64.encodeToString(sealed, Base64.NO_WRAP)
    }

    private fun decrypt(stored: String): String {
        val sealed = Base64.decode(stored, Base64.NO_WRAP)
        val cipher = Cipher.getInstance(TRANSFORMATION).apply {
            init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(TAG_BITS, sealed, 0, IV_BYTES))
        }
        return String(cipher.doFinal(sealed, IV_BYTES, sealed.size - IV_BYTES), Charsets.UTF_8)
    }

    private fun key(): SecretKey {
        val keyStore = KeyStore.getInstance(KEYSTORE).apply { load(null) }
        (keyStore.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE).apply {
            init(
                KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setKeySize(256)
                    .build(),
            )
        }.generateKey()
    }

    private companion object {
        const val KEYSTORE = "AndroidKeyStore"
        const val ALIAS = "patulod_session_key"
        const val KEY_TOKEN = "token"
        const val KEY_USER = "user"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val IV_BYTES = 12
        const val TAG_BITS = 128
    }
}
