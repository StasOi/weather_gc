package ru.rufp.weather.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStore
import androidx.room.Room
import com.google.gson.Gson
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import ru.rufp.weather.data.local.PreferencesKeys
import ru.rufp.weather.data.local.WeatherDatabase
import ru.rufp.weather.data.network.ProviderRegistry
import ru.rufp.weather.data.network.WeatherProvider
import ru.rufp.weather.data.network.provider.*
import ru.rufp.weather.data.repository.ForecastRepository
import ru.rufp.weather.data.update.UpdateChecker
import ru.rufp.weather.data.update.UpdateStorage
import javax.inject.Qualifier
import javax.inject.Singleton

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore("app_prefs")

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideWeatherDatabase(@ApplicationContext context: Context): WeatherDatabase {
        return Room.databaseBuilder(
            context.applicationContext,
            WeatherDatabase::class.java,
            WeatherDatabase.DATABASE_NAME
        )
            .addMigrations(*WeatherDatabase.ALL_MIGRATIONS)
            .fallbackToDestructiveMigration()
            .build()
    }

    @Provides
    fun provideLocationDao(db: WeatherDatabase) = db.locationDao()

    @Provides
    fun provideForecastSnapshotDao(db: WeatherDatabase) = db.forecastSnapshotDao()

    @Provides
    fun provideObservationDao(db: WeatherDatabase) = db.observationDao()

    @Provides
    fun provideSourceStateDao(db: WeatherDatabase) = db.sourceStateDao()

    @Provides
    fun provideSourceMetricsDao(db: WeatherDatabase) = db.sourceMetricsDao()
}

@Module
@InstallIn(SingletonComponent::class)
object NetworkModule {

    private const val OPEN_METEO_BASE = "https://api.open-meteo.com/"
    private const val MET_NORWAY_BASE = "https://api.met.no/"
    private const val OPEN_WEATHER_BASE = "https://api.openweathermap.org/"
    private const val WEATHERAPI_BASE = "https://api.weatherapi.com/"

    @Provides
    @Singleton
    fun provideGson(): Gson = Gson()

    @OpenMeteoRetrofit
    @Provides
    @Singleton
    fun provideOpenMeteoRetrofit(gson: Gson): Retrofit {
        return Retrofit.Builder()
            .baseUrl(OPEN_METEO_BASE)
            .addConverterFactory(GsonConverterFactory.create(gson))
            .build()
    }

    @MetNorwayRetrofit
    @Provides
    @Singleton
    fun provideMetNorwayRetrofit(gson: Gson): Retrofit {
        return Retrofit.Builder()
            .baseUrl(MET_NORWAY_BASE)
            .addConverterFactory(GsonConverterFactory.create(gson))
            .build()
    }

    @OpenWeatherRetrofit
    @Provides
    @Singleton
    fun provideOpenWeatherRetrofit(gson: Gson): Retrofit {
        return Retrofit.Builder()
            .baseUrl(OPEN_WEATHER_BASE)
            .addConverterFactory(GsonConverterFactory.create(gson))
            .build()
    }

    @WeatherApiRetrofit
    @Provides
    @Singleton
    fun provideWeatherApiRetrofit(gson: Gson): Retrofit {
        return Retrofit.Builder()
            .baseUrl(WEATHERAPI_BASE)
            .addConverterFactory(GsonConverterFactory.create(gson))
            .build()
    }

    @Provides
    @Singleton
    fun provideOpenMeteoProvider(@OpenMeteoRetrofit retrofit: Retrofit, gson: Gson) =
        OpenMeteoProvider(retrofit, gson)

    @Provides
    @Singleton
    fun provideMetNorwayProvider(@MetNorwayRetrofit retrofit: Retrofit) =
        MetNorwayProvider(retrofit)

    @Provides
    @Singleton
    fun provideOpenWeatherProvider(@OpenWeatherRetrofit retrofit: Retrofit) =
        OpenWeatherProvider(retrofit)

    @Provides
    @Singleton
    fun provideWeatherApiProvider(@WeatherApiRetrofit retrofit: Retrofit) =
        WeatherApiProvider(retrofit)

    @Provides
    @Singleton
    fun provideProviderRegistry(
        openMeteo: OpenMeteoProvider,
        metNorway: MetNorwayProvider,
        openWeather: OpenWeatherProvider,
        weatherApi: WeatherApiProvider
    ): ProviderRegistry {
        val registry = ProviderRegistry()
        registry.register(openMeteo)
        registry.register(metNorway)
        registry.register(openWeather)
        registry.register(weatherApi)
        return registry
    }
}

@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class OpenMeteoRetrofit

@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class MetNorwayRetrofit

@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class OpenWeatherRetrofit

@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class WeatherApiRetrofit

@Module
@InstallIn(SingletonComponent::class)
object RepositoryModule {

    @Provides
    @Singleton
    fun provideCacheStore(@ApplicationContext context: Context): PreferencesKeys.CacheStore {
        return PreferencesKeys.CacheStore(context.dataStore)
    }

    @Provides
    @Singleton
    fun provideForecastRepository(
        database: WeatherDatabase,
        cacheStore: PreferencesKeys.CacheStore,
        providerRegistry: ProviderRegistry
    ) = ForecastRepository(database, cacheStore, providerRegistry)

    @Provides
    @Singleton
    fun provideUpdateStorage(@ApplicationContext context: Context) =
        UpdateStorage(context)

    @Provides
    @Singleton
    fun provideUpdateChecker(
        @ApplicationContext context: Context,
        storage: UpdateStorage
    ) = UpdateChecker(context, storage)
}
