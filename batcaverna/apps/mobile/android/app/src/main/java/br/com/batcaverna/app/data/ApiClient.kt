package br.com.batcaverna.app.data

import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import okhttp3.Authenticator
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.Route
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

object ApiClient {

    const val BASE_URL = "https://estudo-tan.vercel.app/"
    private val gson = Gson()
    private val refreshLock = Any()

    @Volatile
    private var cachedApi: BatCavernaApi? = null

    fun getApi(sessionManager: SessionManager, onSessionExpired: () -> Unit): BatCavernaApi {
        return cachedApi ?: synchronized(this) {
            cachedApi ?: buildApi(sessionManager, onSessionExpired).also { cachedApi = it }
        }
    }

    fun reset() {
        cachedApi = null
    }

    private fun buildApi(
        sessionManager: SessionManager,
        onSessionExpired: () -> Unit
    ): BatCavernaApi {
        val refreshClient = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .build()

        val authenticator = object : Authenticator {
            override fun authenticate(route: Route?, response: Response): Request? {
                // Evita loop infinito em rotas de auth ou após retry
                val path = response.request.url.encodedPath
                if (path.contains("/api/auth/login") ||
                    path.contains("/api/auth/register") ||
                    path.contains("/api/auth/refresh")
                ) {
                    return null
                }
                if (responseCount(response) >= 2) return null

                val requestToken = response.request.header("Authorization")
                    ?.removePrefix("Bearer ")
                    ?.trim()

                synchronized(refreshLock) {
                    val currentToken = sessionManager.getAccessToken()
                    // Se outra chamada já renovou o token enquanto aguardávamos o lock, apenas reenvia
                    if (!currentToken.isNullOrBlank() && currentToken != requestToken) {
                        return response.request.newBuilder()
                            .header("Authorization", "Bearer $currentToken")
                            .build()
                    }

                    val refreshToken = sessionManager.getRefreshToken()
                    if (refreshToken.isNullOrBlank()) {
                        sessionManager.clearSession()
                        onSessionExpired()
                        return null
                    }

                    return try {
                        val jsonBody = gson.toJson(RefreshRequest(refreshToken))
                            .toRequestBody("application/json; charset=utf-8".toMediaType())

                        val refreshReq = Request.Builder()
                            .url("${BASE_URL}api/auth/refresh")
                            .post(jsonBody)
                            .header("Accept", "application/json")
                            .build()

                        refreshClient.newCall(refreshReq).execute().use { refreshRes ->
                            val raw = refreshRes.body?.string()
                            if (!refreshRes.isSuccessful || raw.isNullOrBlank()) {
                                sessionManager.clearSession()
                                onSessionExpired()
                                return null
                            }

                            val type = object : TypeToken<ApiResponse<RefreshData>>() {}.type
                            val parsed: ApiResponse<RefreshData>? = gson.fromJson(raw, type)
                            val newAccess = parsed?.data?.access_token
                            val newRefresh = parsed?.data?.refresh_token

                            if (newAccess.isNullOrBlank()) {
                                sessionManager.clearSession()
                                onSessionExpired()
                                return null
                            }

                            sessionManager.saveTokens(newAccess, newRefresh)

                            response.request.newBuilder()
                                .header("Authorization", "Bearer $newAccess")
                                .build()
                        }
                    } catch (_: Exception) {
                        null
                    }
                }
            }
        }

        val okHttp = OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(25, TimeUnit.SECONDS)
            .addInterceptor { chain ->
                val original = chain.request()
                val builder = original.newBuilder()
                    .header("Accept", "application/json")
                    .header("X-BatCaverna-Client", "android-native")

                val token = sessionManager.getAccessToken()
                if (!token.isNullOrBlank() && original.header("Authorization") == null) {
                    builder.header("Authorization", "Bearer $token")
                }
                chain.proceed(builder.build())
            }
            .authenticator(authenticator)
            .build()

        return Retrofit.Builder()
            .baseUrl(BASE_URL)
            .client(okHttp)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(BatCavernaApi::class.java)
    }

    private fun responseCount(response: Response): Int {
        var count = 1
        var prior = response.priorResponse
        while (prior != null) {
            count++
            prior = prior.priorResponse
        }
        return count
    }

    fun parseError(rawErrorBody: String?, fallback: String = "Erro de conexão. Tente novamente."): String {
        if (rawErrorBody.isNullOrBlank()) return fallback
        return try {
            val map = gson.fromJson(rawErrorBody, Map::class.java)
            (map["error"] as? String)?.takeIf { it.isNotBlank() } ?: fallback
        } catch (_: Exception) {
            fallback
        }
    }
}
