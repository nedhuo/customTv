package com.nedhuo.customtv.data.remote

import com.google.gson.GsonBuilder
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import okhttp3.OkHttpClient
import okhttp3.ResponseBody
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Converter
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.lang.reflect.Type
import java.util.concurrent.TimeUnit
import javax.inject.Singleton

/**
 * Network configuration constants
 */
object NetworkConfig {
    const val DEFAULT_TIMEOUT = 30L
    const val READ_TIMEOUT = 30L
    const val WRITE_TIMEOUT = 30L
    const val MEOWTV_BASE_URL = "http://www.meowtv.vip/"
}

/**
 * Hilt module for network dependencies
 */
@Module
@InstallIn(SingletonComponent::class)
object NetworkModule {

    @Provides
    @Singleton
    fun provideLoggingInterceptor(): HttpLoggingInterceptor {
        return HttpLoggingInterceptor().apply {
            level = HttpLoggingInterceptor.Level.BODY
        }
    }

    @Provides
    @Singleton
    fun provideOkHttpClient(
        loggingInterceptor: HttpLoggingInterceptor
    ): OkHttpClient {
        return OkHttpClient.Builder()
            .addInterceptor(loggingInterceptor)
            .addInterceptor { chain ->
                val originalRequest = chain.request()
                val host = originalRequest.url.host
                val builder = originalRequest.newBuilder()

                // MeowTV Config Source requires non-browser User-Agent to return JSON
                // Otherwise it redirects to the HTML landing page
                // For other sites, we mimic a browser to avoid blocking
                if (!host.contains("meowtv.vip")) {
                    builder.header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36")
                    builder.header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,image/webp,*/*;q=0.8")
                    builder.header("Accept-Language", "zh-CN,zh;q=0.9,en;q=0.8")
                }

                chain.proceed(builder.build())
            }
            .connectTimeout(NetworkConfig.DEFAULT_TIMEOUT, TimeUnit.SECONDS)
            .readTimeout(NetworkConfig.READ_TIMEOUT, TimeUnit.SECONDS)
            .writeTimeout(NetworkConfig.WRITE_TIMEOUT, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .retryOnConnectionFailure(true)
            .build()
    }

    @Provides
    @Singleton
    fun provideRetrofit(okHttpClient: OkHttpClient): Retrofit {
        // 创建宽容模式的 Gson
        val gson = GsonBuilder()
            .setLenient()
            .create()

        return Retrofit.Builder()
            .baseUrl(NetworkConfig.MEOWTV_BASE_URL)
            .client(okHttpClient)
            // 优先添加 String 转换器，处理返回类型为 String 的请求
            .addConverterFactory(StringConverterFactory())
            // 然后添加 Gson 转换器，处理其他对象类型
            .addConverterFactory(GsonConverterFactory.create(gson))
            .build()
    }

    @Provides
    @Singleton
    fun provideVideoApiService(retrofit: Retrofit): VideoApiService {
        return retrofit.create(VideoApiService::class.java)
    }

    /**
     * 自定义 String Converter Factory
     * 用于直接返回 ResponseBody 的字符串内容，避免 Gson 解析非 JSON 响应（如 HTML）时报错
     */
    class StringConverterFactory : Converter.Factory() {
        override fun responseBodyConverter(
            type: Type,
            annotations: Array<out Annotation>,
            retrofit: Retrofit
        ): Converter<ResponseBody, *>? {
            if (type == String::class.java) {
                return Converter<ResponseBody, String> { value -> value.string() }
            }
            return null
        }
    }
}
