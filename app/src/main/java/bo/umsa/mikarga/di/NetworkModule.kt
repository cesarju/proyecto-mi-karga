package bo.umsa.mikarga.di

import bo.umsa.mikarga.BuildConfig
import bo.umsa.mikarga.core.AppConstants
import bo.umsa.mikarga.data.auth.AuthInterceptor
import bo.umsa.mikarga.data.auth.TokenProvider
import bo.umsa.mikarga.data.remote.MiKargaApi
import bo.umsa.mikarga.data.remote.firebase.FirebaseAuthApi
import com.jakewharton.retrofit2.converter.kotlinx.serialization.asConverterFactory
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import java.util.concurrent.TimeUnit
import javax.inject.Named
import javax.inject.Singleton

/** Modulo Hilt de red: OkHttp + Retrofit + kotlinx.serialization. */
@Module
@InstallIn(SingletonComponent::class)
object NetworkModule {
    private const val CLIENTE_FIREBASE = "firebase"
    private const val CLIENTE_SUPABASE = "supabase"

    @Provides
    @Singleton
    fun proporcionarJson(): Json =
        Json {
            ignoreUnknownKeys = true
            explicitNulls = false
        }

    @Provides
    @Singleton
    @Named(CLIENTE_FIREBASE)
    fun proporcionarOkHttpFirebase(): OkHttpClient = clienteBase().build()

    @Provides
    @Singleton
    @Named(CLIENTE_SUPABASE)
    fun proporcionarOkHttpSupabase(tokenProvider: TokenProvider): OkHttpClient =
        clienteBase()
            .addInterceptor(AuthInterceptor(tokenProvider, BuildConfig.SUPABASE_ANON_KEY))
            .build()

    @Provides
    @Singleton
    @Named(CLIENTE_SUPABASE)
    fun proporcionarRetrofitSupabase(
        @Named(CLIENTE_SUPABASE) cliente: OkHttpClient,
        json: Json,
    ): Retrofit {
        val baseUrl = BuildConfig.SUPABASE_URL.ifBlank { AppConstants.FALLBACK_BASE_URL }
        return retrofit(baseUrl, cliente, json)
    }

    @Provides
    @Singleton
    @Named(CLIENTE_FIREBASE)
    fun proporcionarRetrofitFirebase(
        @Named(CLIENTE_FIREBASE) cliente: OkHttpClient,
        json: Json,
    ): Retrofit = retrofit(AppConstants.FIREBASE_IDENTITY_BASE_URL, cliente, json)

    @Provides
    @Singleton
    fun proporcionarApi(
        @Named(CLIENTE_SUPABASE) retrofit: Retrofit,
    ): MiKargaApi = retrofit.create(MiKargaApi::class.java)

    @Provides
    @Singleton
    fun proporcionarFirebaseApi(
        @Named(CLIENTE_FIREBASE) retrofit: Retrofit,
    ): FirebaseAuthApi = retrofit.create(FirebaseAuthApi::class.java)

    private fun retrofit(
        baseUrl: String,
        cliente: OkHttpClient,
        json: Json,
    ): Retrofit {
        val urlNormalizada = if (baseUrl.endsWith("/")) baseUrl else "$baseUrl/"
        return Retrofit
            .Builder()
            .baseUrl(urlNormalizada)
            .client(cliente)
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()
    }

    private fun clienteBase(): OkHttpClient.Builder {
        val registro =
            HttpLoggingInterceptor().apply {
                level =
                    if (BuildConfig.DEBUG) {
                        HttpLoggingInterceptor.Level.BODY
                    } else {
                        HttpLoggingInterceptor.Level.NONE
                    }
            }
        return OkHttpClient
            .Builder()
            .addInterceptor(registro)
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
    }
}
