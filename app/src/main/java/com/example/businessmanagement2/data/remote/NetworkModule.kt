package com.example.businessmanagement2.data.remote

import com.example.businessmanagement2.data.local.TokenStorage
import com.example.businessmanagement2.data.local.dao.UserDao
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import okhttp3.*
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.io.IOException
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

class AuthInterceptor @Inject constructor(
    private val tokenStorage: TokenStorage
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val original = chain.request()
        val token = tokenStorage.cachedAccessToken
        val request = if (!token.isNullOrBlank()) {
            original.newBuilder()
                .header("Authorization", "Bearer $token")
                .build()
        } else {
            original
        }
        return chain.proceed(request)
    }
}

class BusinessHeaderInterceptor @Inject constructor(
    private val tokenStorage: TokenStorage
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val original = chain.request()
        val businessId = tokenStorage.cachedActiveBusinessId ?: run {
            runBlocking { tokenStorage.activeBusinessIdFlow.first() }
        }
        val request = if (!businessId.isNullOrBlank()) {
            original.newBuilder()
                .header("X-Business-Id", businessId)
                .build()
        } else {
            original
        }
        return chain.proceed(request)
    }
}

class TokenAuthenticator @Inject constructor(
    private val tokenStorage: TokenStorage,
    private val userDao: UserDao
) : Authenticator {
    override fun authenticate(route: Route?, response: Response): Request? {
        if (response.priorResponse != null && response.priorResponse?.code == 401) {
            return null
        }

        val refreshToken = tokenStorage.cachedRefreshToken ?: run {
            runBlocking { tokenStorage.refreshTokenFlow.first() }
        } ?: return null

        synchronized(this) {
            var shouldLogout = false
            try {
                val client = OkHttpClient.Builder()
                    .addInterceptor(HttpLoggingInterceptor().apply { level = HttpLoggingInterceptor.Level.BODY })
                    .build()

                val json = Gson().toJson(RefreshTokenRequest(refreshToken))
                val body = json.toRequestBody("application/json; charset=utf-8".toMediaType())

                val refreshRequest = Request.Builder()
                    .url("https://businessmanagement2-production.up.railway.app/api/v1/auth/refresh")
                    .post(body)
                    .build()

                val refreshResponse = client.newCall(refreshRequest).execute()
                if (refreshResponse.isSuccessful && refreshResponse.body != null) {
                    val respString = refreshResponse.body!!.string()
                    val type = object : TypeToken<ApiResponse<AuthResponse>>() {}.type
                    val apiResponse = Gson().fromJson<ApiResponse<AuthResponse>>(respString, type)
                    if (apiResponse.success && apiResponse.data != null) {
                        val authData = apiResponse.data
                        runBlocking {
                            tokenStorage.saveTokens(authData.accessToken, authData.refreshToken)
                        }
                        return response.request.newBuilder()
                            .header("Authorization", "Bearer ${authData.accessToken}")
                            .build()
                    }
                } else if (refreshResponse.code == 401 || refreshResponse.code == 403) {
                    shouldLogout = true
                }
            } catch (e: IOException) {
                // Offline / network drop -- do NOT logout
                return null
            } catch (e: Exception) {
                // Other error
            }

            if (shouldLogout) {
                runBlocking {
                    tokenStorage.clearTokens()
                    userDao.clearActiveSessions()
                }
            }
            return null
        }
    }
}

@Module
@InstallIn(SingletonComponent::class)
object NetworkModule {

    private const val BASE_URL = "https://businessmanagement2-production.up.railway.app/"

    @Provides
    @Singleton
    fun provideHttpLoggingInterceptor(): HttpLoggingInterceptor {
        return HttpLoggingInterceptor().apply {
            level = HttpLoggingInterceptor.Level.BODY
        }
    }

    @Provides
    @Singleton
    fun provideAuthInterceptor(tokenStorage: TokenStorage): AuthInterceptor {
        return AuthInterceptor(tokenStorage)
    }

    @Provides
    @Singleton
    fun provideBusinessHeaderInterceptor(tokenStorage: TokenStorage): BusinessHeaderInterceptor {
        return BusinessHeaderInterceptor(tokenStorage)
    }

    @Provides
    @Singleton
    fun provideTokenAuthenticator(tokenStorage: TokenStorage, userDao: UserDao): TokenAuthenticator {
        return TokenAuthenticator(tokenStorage, userDao)
    }

    @Provides
    @Singleton
    fun provideOkHttpClient(
        loggingInterceptor: HttpLoggingInterceptor,
        authInterceptor: AuthInterceptor,
        businessHeaderInterceptor: BusinessHeaderInterceptor,
        tokenAuthenticator: TokenAuthenticator
    ): OkHttpClient {
        return OkHttpClient.Builder()
            .addInterceptor(authInterceptor)
            .addInterceptor(businessHeaderInterceptor)
            .addInterceptor(loggingInterceptor)
            .authenticator(tokenAuthenticator)
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .build()
    }

    @Provides
    @Singleton
    fun provideRetrofit(okHttpClient: OkHttpClient): Retrofit {
        return Retrofit.Builder()
            .baseUrl(BASE_URL)
            .client(okHttpClient)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
    }

    @Provides
    @Singleton
    fun provideAuthApiService(retrofit: Retrofit): AuthApiService {
        return retrofit.create(AuthApiService::class.java)
    }

    @Provides
    @Singleton
    fun provideBusinessApiService(retrofit: Retrofit): BusinessApiService {
        return retrofit.create(BusinessApiService::class.java)
    }

    @Provides
    @Singleton
    fun provideDashboardApiService(retrofit: Retrofit): DashboardApiService {
        return retrofit.create(DashboardApiService::class.java)
    }

    @Provides
    @Singleton
    fun provideProductApiService(retrofit: Retrofit): ProductApiService {
        return retrofit.create(ProductApiService::class.java)
    }

    @Provides
    @Singleton
    fun provideInventoryApiService(retrofit: Retrofit): InventoryApiService {
        return retrofit.create(InventoryApiService::class.java)
    }

    @Provides
    @Singleton
    fun providePosApiService(retrofit: Retrofit): PosApiService {
        return retrofit.create(PosApiService::class.java)
    }

    @Provides
    @Singleton
    fun provideAnalyticsApiService(retrofit: Retrofit): AnalyticsApiService {
        return retrofit.create(AnalyticsApiService::class.java)
    }

    @Provides
    @Singleton
    fun provideEmployeeApiService(retrofit: Retrofit): EmployeeApiService {
        return retrofit.create(EmployeeApiService::class.java)
    }

    @Provides
    @Singleton
    fun provideSyncApiService(retrofit: Retrofit): SyncApiService {
        return retrofit.create(SyncApiService::class.java)
    }

    @Provides
    @Singleton
    fun provideSubscriptionApiService(retrofit: Retrofit): SubscriptionApiService {
        return retrofit.create(SubscriptionApiService::class.java)
    }
}
