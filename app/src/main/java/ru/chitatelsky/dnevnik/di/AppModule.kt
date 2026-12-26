package ru.chitatelsky.dnevnik.di

import android.content.Context
import androidx.room.Room
import com.google.gson.Gson
import com.google.gson.GsonBuilder
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import ru.chitatelsky.dnevnik.BuildConfig
import ru.chitatelsky.dnevnik.data.cover.CoverStorage
import ru.chitatelsky.dnevnik.data.db.AppDatabase
import ru.chitatelsky.dnevnik.data.remote.AuthorTodayAdapter
import ru.chitatelsky.dnevnik.data.remote.AuthorTodayApi
import ru.chitatelsky.dnevnik.data.remote.FlibustaAdapter
import ru.chitatelsky.dnevnik.data.remote.FlibustaApi
import ru.chitatelsky.dnevnik.data.remote.FantasyWorldsApi
import ru.chitatelsky.dnevnik.data.remote.LitmirAdapter
import ru.chitatelsky.dnevnik.data.remote.LitmirApi
import ru.chitatelsky.dnevnik.data.remote.LitnetAdapter
import ru.chitatelsky.dnevnik.data.remote.LitnetApi
import ru.chitatelsky.dnevnik.data.remote.MemoryCookieJar
import ru.chitatelsky.dnevnik.data.remote.RoyallibAdapter
import ru.chitatelsky.dnevnik.data.remote.RoyallibApi
import ru.chitatelsky.dnevnik.data.remote.SearchfloorAdapter
import ru.chitatelsky.dnevnik.data.remote.SearchfloorApi
import java.util.concurrent.TimeUnit
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule {
    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): AppDatabase =
        Room.databaseBuilder(context, AppDatabase::class.java, "reader_diary.db")
            .addMigrations(AppDatabase.MIGRATION_1_2)
            .build()

    @Provides
    @Singleton
    fun provideGson(): Gson = GsonBuilder().serializeNulls().create()

    @Provides
    @Singleton
    fun provideOkHttp(cookieJar: MemoryCookieJar): OkHttpClient {
        val builder = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .callTimeout(45, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .followRedirects(true)
            .cookieJar(cookieJar)
            .addInterceptor { chain ->
                chain.proceed(
                    chain.request().newBuilder()
                        .header("User-Agent", CoverStorage.USER_AGENT)
                        .build()
                )
            }
        if (BuildConfig.DEBUG) {
            builder.addInterceptor(HttpLoggingInterceptor().apply { level = HttpLoggingInterceptor.Level.BASIC })
        }
        return builder.build()
    }

    @Provides
    @Singleton
    fun provideAuthorTodayApi(client: OkHttpClient, gson: Gson): AuthorTodayApi =
        Retrofit.Builder()
            .baseUrl(AuthorTodayAdapter.BASE_URL)
            .client(client)
            .addConverterFactory(GsonConverterFactory.create(gson))
            .build()
            .create(AuthorTodayApi::class.java)

    @Provides
    @Singleton
    fun provideSearchfloorApi(client: OkHttpClient, gson: Gson): SearchfloorApi =
        Retrofit.Builder()
            .baseUrl(SearchfloorAdapter.BASE_URL)
            .client(client)
            .addConverterFactory(GsonConverterFactory.create(gson))
            .build()
            .create(SearchfloorApi::class.java)

    @Provides
    @Singleton
    fun provideLitmirApi(client: OkHttpClient, gson: Gson): LitmirApi =
        Retrofit.Builder()
            .baseUrl(LitmirAdapter.BASE_URL)
            .client(client)
            .addConverterFactory(GsonConverterFactory.create(gson))
            .build()
            .create(LitmirApi::class.java)

    @Provides
    @Singleton
    fun provideLitnetApi(client: OkHttpClient, gson: Gson): LitnetApi =
        Retrofit.Builder()
            .baseUrl(LitnetAdapter.BASE_URL)
            .client(client)
            .addConverterFactory(GsonConverterFactory.create(gson))
            .build()
            .create(LitnetApi::class.java)

    @Provides
    @Singleton
    fun provideRoyallibApi(client: OkHttpClient, gson: Gson): RoyallibApi =
        Retrofit.Builder()
            .baseUrl(RoyallibAdapter.BASE_URL)
            .client(client)
            .addConverterFactory(GsonConverterFactory.create(gson))
            .build()
            .create(RoyallibApi::class.java)

    @Provides
    @Singleton
    fun provideFlibustaApi(client: OkHttpClient, gson: Gson): FlibustaApi =
        Retrofit.Builder()
            .baseUrl(FlibustaAdapter.BASE_URL)
            // Flibusta's public search is noticeably slower than other catalogs.
            .client(client.newBuilder().callTimeout(100, TimeUnit.SECONDS).readTimeout(45, TimeUnit.SECONDS).build())
            .addConverterFactory(GsonConverterFactory.create(gson))
            .build()
            .create(FlibustaApi::class.java)

    @Provides
    @Singleton
    fun provideFantasyWorldsApi(client: OkHttpClient, gson: Gson): FantasyWorldsApi =
        Retrofit.Builder()
            .baseUrl(ru.chitatelsky.dnevnik.data.remote.FantasyWorldsAdapter.BASE_URL)
            .client(client)
            .addConverterFactory(GsonConverterFactory.create(gson))
            .build()
            .create(FantasyWorldsApi::class.java)
}
