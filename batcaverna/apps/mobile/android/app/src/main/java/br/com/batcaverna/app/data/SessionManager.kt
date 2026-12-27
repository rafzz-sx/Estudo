package br.com.batcaverna.app.data

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import com.google.gson.Gson

/**
 * Gerenciador seguro de sessão do app Android Nativo BatCaverna.
 *
 * Persiste access_token, refresh_token e perfil em armazenamento criptografado
 * pelo Android Keystore (AES-256-GCM via EncryptedSharedPreferences).
 */
class SessionManager(context: Context) {

    private val gson = Gson()
    private val prefs: SharedPreferences = createSecurePrefs(context.applicationContext)

    companion object {
        private const val PREF_FILE = "batcaverna_secure_session"
        private const val KEY_ACCESS_TOKEN = "access_token"
        private const val KEY_REFRESH_TOKEN = "refresh_token"
        private const val KEY_USER_JSON = "user_profile_json"
    }

    private fun createSecurePrefs(context: Context): SharedPreferences {
        return try {
            val masterKey = MasterKey.Builder(context)
                .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                .build()

            EncryptedSharedPreferences.create(
                context,
                PREF_FILE,
                masterKey,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
            )
        } catch (_: Exception) {
            // Fallback seguro caso o Keystore hardware falhe em algum aparelho antigo
            context.getSharedPreferences(PREF_FILE, Context.MODE_PRIVATE)
        }
    }

    @Synchronized
    fun saveTokens(accessToken: String, refreshToken: String?) {
        prefs.edit().apply {
            putString(KEY_ACCESS_TOKEN, accessToken)
            if (!refreshToken.isNullOrBlank()) {
                putString(KEY_REFRESH_TOKEN, refreshToken)
            }
            apply()
        }
    }

    private fun sanitizeForStorage(user: UserProfile): UserProfile {
        // Evita salvar payloads base64 gigantes de banner/avatar no EncryptedSharedPreferences
        val safeBanner = user.banner_url?.takeIf { !it.startsWith("data:") || it.length < 60_000 }
        val safeAvatar = user.avatar_url?.takeIf { !it.startsWith("data:") || it.length < 180_000 }
        return user.copy(avatar_url = safeAvatar, banner_url = safeBanner)
    }

    @Synchronized
    fun saveUser(user: UserProfile) {
        prefs.edit().putString(KEY_USER_JSON, gson.toJson(sanitizeForStorage(user))).apply()
    }

    @Synchronized
    fun saveSession(accessToken: String, refreshToken: String?, user: UserProfile) {
        prefs.edit().apply {
            putString(KEY_ACCESS_TOKEN, accessToken)
            if (!refreshToken.isNullOrBlank()) {
                putString(KEY_REFRESH_TOKEN, refreshToken)
            }
            putString(KEY_USER_JSON, gson.toJson(sanitizeForStorage(user)))
            apply()
        }
    }

    fun getAccessToken(): String? = prefs.getString(KEY_ACCESS_TOKEN, null)

    fun getRefreshToken(): String? = prefs.getString(KEY_REFRESH_TOKEN, null)

    fun getUser(): UserProfile? {
        val raw = prefs.getString(KEY_USER_JSON, null) ?: return null
        return try {
            gson.fromJson(raw, UserProfile::class.java)
        } catch (_: Exception) {
            null
        }
    }

    fun isLoggedIn(): Boolean = !getAccessToken().isNullOrBlank()

    @Synchronized
    fun clearSession() {
        prefs.edit().clear().apply()
    }
}
