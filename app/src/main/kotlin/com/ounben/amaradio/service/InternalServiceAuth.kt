package com.ounben.amaradio.service

import android.content.Context
import android.content.Intent
import android.util.Base64
import java.security.MessageDigest
import java.security.SecureRandom

/**
 * Provides an app-private secret token to authenticate internal service commands
 * and internal AIDL bind intents across process restarts.
 */
object InternalServiceAuth {
    private const val PREFS_NAME = "amaradio_internal_ipc_auth"
    private const val KEY_TOKEN = "ipc_secret_token"
    const val ACTION_BIND_INTERNAL = "com.ounben.amaradio.action.BIND_INTERNAL_PLAYER"
    const val EXTRA_INTERNAL_TOKEN = "com.ounben.amaradio.extra.INTERNAL_TOKEN"

    @Volatile
    private var cachedToken: String? = null

    fun getToken(context: Context): String {
        cachedToken?.let { return it }
        return synchronized(this) {
            cachedToken?.let { return it }
            val appCtx = context.applicationContext ?: context
            val prefs = appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val existing = prefs.getString(KEY_TOKEN, null)
            val token = if (!existing.isNullOrBlank()) {
                existing
            } else {
                val bytes = ByteArray(32)
                SecureRandom().nextBytes(bytes)
                Base64.encodeToString(bytes, Base64.NO_WRAP).also { generated ->
                    prefs.edit().putString(KEY_TOKEN, generated).commit()
                }
            }
            cachedToken = token
            token
        }
    }

    fun attachToken(context: Context, intent: Intent): Intent {
        intent.putExtra(EXTRA_INTERNAL_TOKEN, getToken(context))
        return intent
    }

    fun isValidToken(context: Context, intent: Intent?): Boolean {
        val provided = intent?.getStringExtra(EXTRA_INTERNAL_TOKEN) ?: return false
        if (provided.isBlank()) return false
        val expected = getToken(context)
        return MessageDigest.isEqual(
            provided.toByteArray(Charsets.UTF_8),
            expected.toByteArray(Charsets.UTF_8)
        )
    }
}
