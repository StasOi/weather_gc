package ru.rufp.weather.ui

import android.app.Application
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.lifecycle.*
import dagger.hilt.android.lifecycle.HiltViewModel
import ru.rufp.weather.BuildConfig
import ru.rufp.weather.R
import ru.rufp.weather.data.local.entity.LocationEntity
import ru.rufp.weather.data.local.entity.SourceMetricsEntity
import ru.rufp.weather.data.local.entity.SourceStateEntity
import ru.rufp.weather.data.network.provider.OpenMeteoProvider
import ru.rufp.weather.data.network.provider.OpenMeteoGeoResult
import ru.rufp.weather.data.repository.ForecastRepository
import ru.rufp.weather.data.update.UpdateChecker
import ru.rufp.weather.data.update.UpdateInfo
import ru.rufp.weather.domain.model.*
import ru.rufp.weather.domain.util.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*
import javax.inject.Inject

@HiltViewModel
class MainViewModel @Inject constructor(
    private val application: Application,
    private val repository: ForecastRepository,
    private val updateChecker: UpdateChecker
) : ViewModel() {

    // Locations
    val locations = repository.getLocations().stateIn(viewModelScope, SharingStarted.Lazily, emptyList())
    val currentLocation = repository.getCurrentLocation().stateIn(viewModelScope, SharingStarted.Lazily, null)

    // Forecast cache
    val cachedForecast = repository.getCachedForecast().stateIn(viewModelScope, SharingStarted.Lazily, null)

    // Source states & metrics
    val sourceStates = repository.getSourceStates().stateIn(viewModelScope, SharingStarted.Lazily, emptyList())
    val sourceMetrics = currentLocation?.let { loc ->
        repository.getSourceMetrics(loc.id).stateIn(viewModelScope, SharingStarted.Lazily, emptyList())
    }

    // UI state
    private val _syncState = MutableStateFlow(SyncState.Idle)
    val syncState: StateFlow<SyncState> = _syncState

    private val _updateInfo = MutableStateFlow<UpdateInfo?>(null)
    val updateInfo: StateFlow<UpdateInfo?> = _updateInfo

    private val _showLocationDialog = MutableStateFlow(false)
    val showLocationDialog: StateFlow<Boolean> = _showLocationDialog

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery

    private val _searchResults = MutableStateFlow<List<OpenMeteoGeoResult>>(emptyList())
    val searchResults: StateFlow<List<OpenMeteoGeoResult>> = _searchResults

    private var searchJob: Job? = null

    // Download state
    private val _downloadProgress = MutableStateFlow(0f)
    val downloadProgress: StateFlow<Float> = _downloadProgress

    private val _installing = MutableStateFlow(false)
    val installing: StateFlow<Boolean> = _installing

    fun refresh() {
        viewModelScope.launch {
            _syncState.value = SyncState.Loading
            val success = repository.sync()
            if (success) {
                _syncState.value = SyncState.Success
            } else {
                _syncState.value = SyncState.Error
            }
        }
    }

    fun setCurrentLocation(id: String) {
        viewModelScope.launch {
            repository.setCurrentLocation(id)
        }
    }

    fun addLocation(name: String, lat: Double, lon: Double) {
        viewModelScope.launch {
            repository.addLocation(name, lat, lon)
        }
    }

    fun deleteLocation(id: String) {
        viewModelScope.launch {
            repository.deleteLocation(id)
        }
    }

    fun openLocationDialog() {
        _showLocationDialog.value = true
    }

    fun closeLocationDialog() {
        _showLocationDialog.value = false
        _searchQuery.value = ""
        _searchResults.value = emptyList()
    }

    fun onSearchQueryChanged(query: String) {
        _searchQuery.value = query
        searchJob?.cancel()
        if (query.length >= 2) {
            searchJob = viewModelScope.launch {
                val omProvider = repository::class.java.declaredMethods.find { it.name == "sync" }
                // Search via OpenMeteo geocoding — we need to expose it
                // For now, use a simple approach
                _searchResults.value = emptyList()
            }
        }
    }

    fun toggleSource(sourceId: String, enabled: Boolean) {
        viewModelScope.launch {
            repository.toggleSource(sourceId, enabled)
        }
    }

    fun checkUpdate() {
        viewModelScope.launch {
            val info = updateChecker.check()
            _updateInfo.value = info
        }
    }

    fun downloadAndInstall(updateInfo: UpdateInfo) {
        viewModelScope.launch {
            _installing.value = true
            _downloadProgress.value = 0f

            updateChecker.downloadApk(
                updateInfo.downloadUrl,
                updateInfo.expectedSha256,
                object : UpdateChecker.DownloadCallback {
                    override fun onProgress(bytesWritten: Long, total: Long) {
                        _downloadProgress.value = if (total > 0) bytesWritten.toFloat() / total else 0f
                    }

                    override fun onComplete(file: java.io.File) {
                        _downloadProgress.value = 1f
                        val intent = Intent(Intent.ACTION_VIEW)
                            .setDataAndType(Uri.fromFile(file), "application/vnd.android.package-archive")
                            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        application.startActivity(intent)
                        _installing.value = false
                    }

                    override fun onError(code: Int) {
                        _downloadProgress.value = -1f
                        _installing.value = false
                    }
                }
            )
        }
    }

    fun openSettings() {
        val intent = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES)
            .setData(Uri.parse("package:${application.packageName}"))
        application.startActivity(intent)
    }

    fun formatTime(epochSeconds: Long): String {
        val sdf = SimpleDateFormat("HH:mm", Locale.getDefault())
        sdf.timeZone = TimeZone.getDefault()
        return sdf.format(Date(epochSeconds * 1000))
    }

    fun formatDataTime(millis: Long): String {
        val sdf = SimpleDateFormat("HH:mm", Locale.getDefault())
        sdf.timeZone = TimeZone.getDefault()
        return sdf.format(Date(millis))
    }

    fun formatTemp(temp: Double?): String {
        if (temp == null) return "—°"
        return String.format(Locale.getDefault(), "%d°", temp.toInt())
    }

    fun formatPressure(hpa: Double): String {
        // hPa → mmHg: 1 hPa ≈ 0.750062 mmHg
        return String.format(Locale.getDefault(), "%.0f", hpa * 0.750062)
    }

    fun isPrecipitationType(type: PrecipType): Boolean = type.isPrecipitation

    fun precipTypeLabel(type: PrecipType): String {
        return when (type) {
            PrecipType.NONE -> "Ясно"
            PrecipType.DRIZZLE -> "Морось"
            PrecipType.RAIN -> "Дождь"
            PrecipType.HEAVY_RAIN -> "Сильный дождь"
            PrecipType.SNOW -> "Снег"
            PrecipType.WET_SNOW -> "Мокрый снег"
            PrecipType.FREEZING_RAIN -> "Ледяной дождь"
            PrecipType.HAIL -> "Град"
            PrecipType.THUNDERSTORM -> "Гроза"
        }
    }
}

sealed class SyncState {
    object Idle : SyncState()
    object Loading : SyncState()
    object Success : SyncState()
    object Error : SyncState()
}
