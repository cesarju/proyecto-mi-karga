package bo.umsa.mikarga.di

import bo.umsa.mikarga.BuildConfig
import bo.umsa.mikarga.core.AppConstants
import bo.umsa.mikarga.data.remote.MiKargaApi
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
import javax.inject.Singleton

/** Modulo Hilt de red: OkHttp + Retrofit + kotlinx.serialization. */
@Module
@InstallIn(SingletonComponent::class)
object NetworkModule {
    @Provides
    @Singleton
    fun proporcionarJson(): Json =
        Json {
            ignoreUnknownKeys = true
            explicitNulls = false
        }

    @Provides
    @Singleton
    fun proporcionarOkHttp(): OkHttpClient {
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
            .addInterceptor { cadena ->
                val peticion =
                    cadena
                        .request()
                        .newBuilder()
                        .header("apikey", BuildConfig.SUPABASE_ANON_KEY)
                        .header("Authorization", "Bearer ${BuildConfig.SUPABASE_ANON_KEY}")
                        .build()
                cadena.proceed(peticion)
            }.connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .build()
    }

    @Provides
    @Singleton
    fun proporcionarRetrofit(
        cliente: OkHttpClient,
        json: Json,
    ): Retrofit {
        val baseUrl = BuildConfig.SUPABASE_URL.ifBlank { AppConstants.FALLBACK_BASE_URL }
        val urlNormalizada = if (baseUrl.endsWith("/")) baseUrl else "$baseUrl/"
        return Retrofit
            .Builder()
            .baseUrl(urlNormalizada)
            .client(cliente)
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()
    }

    @Provides
    @Singleton
    fun proporcionarApi(retrofit: Retrofit): MiKargaApi = retrofit.create(MiKargaApi::class.java)
}
