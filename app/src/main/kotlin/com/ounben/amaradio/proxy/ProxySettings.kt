package com.ounben.amaradio.proxy

import android.content.SharedPreferences
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import android.util.Log
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.net.Proxy
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

@Serializable
class ProxySettings {
    var host: String = ""
    var port: Int = 0
    var login: String = ""
    var password: String = ""
    var type: Proxy.Type? = null

    fun toPreferences(sharedPrefEditor: SharedPreferences.Editor) {
        val plainPassword = this.password
        val encrypted = if (plainPassword.isNotEmpty() && !plainPassword.startsWith(ENC_PREFIX)) {
            encryptPassword(plainPassword)
        } else {
            plainPassword
        }
        val toStore = ProxySettings().apply {
            host = this@ProxySettings.host
            port = this@ProxySettings.port
            login = this@ProxySettings.login
            password = encrypted
            type = this@ProxySettings.type
        }
        val jsonStr = Json.encodeToString(toStore)
        sharedPrefEditor.putString(PREFERENCES_KEY, jsonStr)
    }

    companion object {
        private const val TAG = "ProxySettings"
        private const val PREFERENCES_KEY = "proxySettings"
        private const val KEY_ALIAS = "amaradio_proxy_secret_key"
        private const val ENC_PREFIX = "ENC:"
        private const val GCM_TAG_LENGTH = 128
        private const val GCM_IV_LENGTH = 12

        @JvmStatic
        fun fromPreferences(sharedPref: SharedPreferences): ProxySettings? {
            val jsonStr = sharedPref.getString(PREFERENCES_KEY, "") ?: ""
            if (jsonStr.isBlank()) return null
            return try {
                val settings = Json.decodeFromString<ProxySettings>(jsonStr)
                if (settings.password.startsWith(ENC_PREFIX)) {
                    settings.password = decryptPassword(settings.password)
                }
                settings
            } catch (_: Exception) {
                null
            }
        }

        private fun getOrCreateSecretKey(): SecretKey {
            val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
            val existingKey = keyStore.getKey(KEY_ALIAS, null)
            if (existingKey is SecretKey) return existingKey

            val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
            val spec = KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
            keyGenerator.init(spec)
            return keyGenerator.generateKey()
        }

        private fun encryptPassword(plain: String): String {
            return try {
                val cipher = Cipher.getInstance("AES/GCM/NoPadding")
                cipher.init(Cipher.ENCRYPT_MODE, getOrCreateSecretKey())
                val iv = cipher.iv
                val encryptedBytes = cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
                val combined = ByteArray(iv.size + encryptedBytes.size)
                System.arraycopy(iv, 0, combined, 0, iv.size)
                System.arraycopy(encryptedBytes, 0, combined, iv.size, encryptedBytes.size)
                ENC_PREFIX + Base64.encodeToString(combined, Base64.NO_WRAP)
            } catch (e: Exception) {
                Log.e(TAG, "Failed to encrypt proxy password; refusing plaintext fallback", e)
                ""
            }
        }

        private fun decryptPassword(encryptedPref: String): String {
            return try {
                val base64 = encryptedPref.removePrefix(ENC_PREFIX)
                val combined = Base64.decode(base64, Base64.NO_WRAP)
                if (combined.size <= GCM_IV_LENGTH) return ""
                val iv = combined.copyOfRange(0, GCM_IV_LENGTH)
                val ciphertext = combined.copyOfRange(GCM_IV_LENGTH, combined.size)
                val cipher = Cipher.getInstance("AES/GCM/NoPadding")
                cipher.init(Cipher.DECRYPT_MODE, getOrCreateSecretKey(), GCMParameterSpec(GCM_TAG_LENGTH, iv))
                String(cipher.doFinal(ciphertext), Charsets.UTF_8)
            } catch (e: Exception) {
                Log.e(TAG, "Failed to decrypt proxy password", e)
                ""
            }
        }
    }
}
