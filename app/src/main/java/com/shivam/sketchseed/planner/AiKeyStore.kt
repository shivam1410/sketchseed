package com.shivam.sketchseed.planner

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import android.util.Log
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import java.io.IOException
import java.security.GeneralSecurityException
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

/**
 * Keeps the user's own OpenAI API key.
 *
 * Encrypted by a key the Android Keystore will not give up, so the stored text is no use
 * off this phone. Backups are built from named pieces and this is not one of them.
 */
class AiKeyStore(private val dataStore: DataStore<Preferences>) {

    val hasKey: Flow<Boolean> = dataStore.data
        .catch { if (it is IOException) emit(emptyPreferences()) else throw it }
        .map { it[STORED] != null }
        .distinctUntilChanged()

    /** @return false when [key] does not look like one, and nothing was saved. */
    suspend fun save(key: String): Boolean {
        val trimmed = key.trim()
        if (!SHAPE.matches(trimmed)) return false
        return try {
            val cipher = Cipher.getInstance(TRANSFORMATION).apply { init(Cipher.ENCRYPT_MODE, secret()) }
            val sealed = cipher.iv + cipher.doFinal(trimmed.toByteArray())
            dataStore.edit {
                it[STORED] = Base64.encodeToString(sealed, Base64.NO_WRAP)
                it.remove(ANTHROPIC)
            }
            true
        } catch (e: GeneralSecurityException) {
            Log.e(TAG, "The keystore could not seal the key", e)
            false
        }
    }

    suspend fun remove() {
        dataStore.edit { it.remove(STORED) }
    }

    /** Null when there is none, or when this phone can no longer open it. */
    suspend fun read(): String? {
        val stored = dataStore.data.first()[STORED] ?: return null
        return try {
            val sealed = Base64.decode(stored, Base64.NO_WRAP)
            val cipher = Cipher.getInstance(TRANSFORMATION).apply {
                init(Cipher.DECRYPT_MODE, secret(), GCMParameterSpec(TAG_BITS, sealed, 0, IV_BYTES))
            }
            String(cipher.doFinal(sealed, IV_BYTES, sealed.size - IV_BYTES))
        } catch (e: GeneralSecurityException) {
            Log.e(TAG, "The saved key could not be opened", e)
            null
        } catch (e: IllegalArgumentException) {
            Log.e(TAG, "The saved key is damaged", e)
            null
        }
    }

    private fun secret(): SecretKey {
        val store = KeyStore.getInstance(PROVIDER).apply { load(null) }
        (store.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, PROVIDER).run {
            init(
                KeyGenParameterSpec.Builder(
                    ALIAS,
                    KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
                )
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .build(),
            )
            generateKey()
        }
    }

    private companion object {
        const val TAG = "AiKeyStore"
        const val PROVIDER = "AndroidKeyStore"
        const val ALIAS = "ai-key"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val TAG_BITS = 128
        const val IV_BYTES = 12

        /** Also keeps out anything that could not travel in a header. */
        val SHAPE = Regex("sk-(?!ant-)[A-Za-z0-9_-]{20,300}")
        val STORED = stringPreferencesKey("openai_key")

        /** Where 2.4 kept an Anthropic key. Never read, so it cannot reach OpenAI. */
        val ANTHROPIC = stringPreferencesKey("ai_key")
    }
}
