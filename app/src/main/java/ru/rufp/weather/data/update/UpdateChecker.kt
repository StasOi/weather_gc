package ru.rufp.weather.data.update

import android.content.Context
import android.util.Log
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.Callback
import okhttp3.OkHttpClient
import okhttp3.Request
import okio.buffer
import okio.sink
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import com.google.gson.Gson

/**
 * Проверка обновлений через GitHub Releases.
 */
class UpdateChecker(
    private val context: Context,
    private val storage: UpdateStorage
) {
    companion object {
        private const val TAG = "UpdateChecker"
        private const val GITHUB_LATEST = "https://api.github.com/repos/rufp/weather/releases/latest"
        private const val ASSET_PATTERN = "Weather-v%s-%d-release.apk"
    }

    private val client = OkHttpClient.Builder().connectTimeout(10, java.util.concurrent.TimeUnit.SECONDS)
        .readTimeout(10, java.util.concurrent.TimeUnit.SECONDS).build()

    /**
     * Проверить наличие обновления.
     * @return UpdateInfo если обновление доступно, null если нет
     */
    suspend fun check(): UpdateInfo? = withContext(Dispatchers.IO) {
        try {
            val request = Request.Builder().url(GITHUB_LATEST).build()
            val response = client.newCall(request).execute()
            if (!response.isSuccessful) {
                Log.w(TAG, "Update check failed: ${response.code}")
                return@withContext null
            }

            val body = response.body?.string() ?: return@withContext null
            val json = Gson().fromJson(body, GitHubRelease::class.java)

            val remoteVersionCode = json.tag_name?.substringAfter("v")?.toIntOrNull()
                ?: return@withContext null

            val localVersionCode = ru.rufp.weather.BuildConfig.VERSION_CODE

            if (remoteVersionCode <= localVersionCode) {
                return@withContext null
            }

            val remoteVersion = json.tag_name ?: return@withContext null
            val releaseUrl = json.html_url ?: return@withContext null
            val assetName = String.format(ASSET_PATTERN, remoteVersion, remoteVersionCode)

            // Ищем asset в релизе
            val asset = json.assets?.find { it.name == assetName }
                ?: return@withContext null

            // Скачиваем .sha256 для проверки
            val sha256Url = asset.browser_url + ".sha256"
            val expectedSha256 = downloadSha256(sha256Url)

            val updateInfo = UpdateInfo(
                version = remoteVersion,
                versionCode = remoteVersionCode,
                downloadUrl = asset.browser_url,
                sha256Url = sha256Url,
                expectedSha256 = expectedSha256,
                releaseUrl = releaseUrl
            )

            storage.saveUpdateInfo(updateInfo)
            updateInfo
        } catch (e: Exception) {
            Log.e(TAG, "Update check error", e)
            null
        }
    }

    private suspend fun downloadSha256(url: String): String? = withContext(Dispatchers.IO) {
        try {
            val request = Request.Builder().url(url).build()
            val response = client.newCall(request).execute()
            if (response.isSuccessful) {
                response.body?.string()?.trim()
            } else {
                null
            }
        } catch (e: Exception) {
            null
        }
    }

    /**
     * Скачать APK и проверить SHA-256.
     * @param callback колбэк для прогресса: bytesWritten/total или -1 при ошибке
     */
    fun downloadApk(
        url: String,
        expectedSha256: String?,
        callback: DownloadCallback
    ) {
        val request = Request.Builder().url(url).build()
        client.newCall(request).enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                callback.onError(-1)
            }

            override fun onResponse(call: Call, response: okhttp3.Response) {
                if (!response.isSuccessful) {
                    callback.onError(-1)
                    return
                }

                val body = response.body ?: run {
                    callback.onError(-1)
                    return
                }

                val contentLength = body.contentLength()
                val cacheDir = context.cacheDir

                val file = File(cacheDir, "Weather-update.apk")
                val md = MessageDigest.getInstance("SHA-256")

                try {
                    body.byteStream().use { input ->
                        file.sink().buffer().use { output ->
                            val source = input.buffer()
                            var total = 0L
                            var hashAccum = ByteArray(0)
                            val buffer = ByteArray(8192)
                            var bytes: Int
                            while (source.read(buffer).also { bytes = it } != -1) {
                                output.write(buffer, 0, bytes)
                                md.update(buffer, 0, bytes)
                                total += bytes
                                callback.onProgress(total, contentLength)
                            }
                            hashAccum = md.digest()
                        }
                    }

                    val actualSha256 = hashAccum.joinToString("") { "%02x".format(it) }
                    if (expectedSha256 != null && actualSha256 != expectedSha256) {
                        file.delete()
                        callback.onError(-1)
                        return
                    }

                    callback.onComplete(file)
                } catch (e: Exception) {
                    file.delete()
                    callback.onError(-1)
                }
            }
        })
    }

    fun interface DownloadCallback {
        fun onProgress(bytesWritten: Long, total: Long)
        fun onComplete(file: java.io.File)
        fun onError(code: Int)
    }
}

/**
 * Хранение информации об обновлении.
 */
class UpdateStorage(context: Context) {
    private val dataStore: DataStore<Preferences> = context.preferencesDataStore("update_prefs")
    private val UPDATE_INFO_KEY = stringPreferencesKey("update_info")

    private val gson = Gson()

    val info: Flow<UpdateInfo?> = dataStore.data.map { prefs ->
        val json = prefs[UPDATE_INFO_KEY]
        if (json.isNullOrEmpty()) null else gson.fromJson(json, UpdateInfo::class.java)
    }

    suspend fun saveUpdateInfo(info: UpdateInfo) {
        dataStore.edit { prefs ->
            prefs[UPDATE_INFO_KEY] = gson.toJson(info)
        }
    }

    suspend fun clear() {
        dataStore.edit { prefs ->
            prefs.remove(UPDATE_INFO_KEY)
        }
    }

    /**
     * Очистка устаревших записей (если версия совпадает с локальной).
     */
    suspend fun purgeOutdated() {
        val current = info.first()
        if (current != null && current.versionCode <= ru.rufp.weather.BuildConfig.VERSION_CODE) {
            clear()
        }
    }
}

private fun Context.preferencesDataStore(name: String): DataStore<Preferences> {
    val delegate = androidx.datastore.preferences.preferencesDataStore(name)
    return delegate.getValue(this, ::preferencesDataStore)
}

data class UpdateInfo(
    val version: String,
    val versionCode: Int,
    val downloadUrl: String,
    val sha256Url: String,
    val expectedSha256: String?,
    val releaseUrl: String
)

// GitHub API models
data class GitHubRelease(
    val tag_name: String?,
    val html_url: String?,
    val assets: List<GitHubAsset>?
)

data class GitHubAsset(
    val name: String,
    val browser_url: String
)
