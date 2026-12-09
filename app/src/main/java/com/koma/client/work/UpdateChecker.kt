package com.koma.client.work

import android.content.Context
import com.koma.client.di.BaseOkHttpClient
import com.koma.client.ui.settings.AppPrefsKeys
import com.koma.client.ui.settings.appPrefsDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
data class GithubRelease(
    @SerialName("tag_name") val tagName: String,
    @SerialName("html_url") val htmlUrl: String,
    val name: String? = null,
    val body: String? = null,
    val prerelease: Boolean = false,
    val draft: Boolean = false,
    val assets: List<GithubAsset> = emptyList(),
)

@Serializable
data class GithubAsset(
    val name: String,
    @SerialName("browser_download_url") val downloadUrl: String,
    val size: Long = 0,
)

data class UpdateInfo(
    val available: Boolean,
    val latestVersion: String = "",
    val currentVersion: String = "",
    val releaseUrl: String = "",
    val apkDownloadUrl: String? = null,
    val prerelease: Boolean = false,
)

@Singleton
class UpdateChecker @Inject constructor(
    @ApplicationContext private val context: Context,
    @BaseOkHttpClient private val okHttpClient: OkHttpClient,
    private val json: Json,
) {
    private val githubOwner = "ya0903"
    private val githubRepo = "Koma"

    private val _updateInfo = MutableStateFlow<UpdateInfo?>(null)
    val updateInfo: StateFlow<UpdateInfo?> = _updateInfo.asStateFlow()

    suspend fun checkForUpdate(): UpdateInfo = withContext(Dispatchers.IO) {
        val currentVersion = getCurrentVersion()
        try {
            val includePreviews = runCatching {
                context.appPrefsDataStore.data.first()[AppPrefsKeys.INCLUDE_PREVIEWS]
            }.getOrNull() ?: false

            // Preview channel reads the full release list and picks the newest build that
            // actually ships an APK (previews included). Stable channel reads /releases/latest,
            // which GitHub guarantees is the newest non-prerelease, non-draft release.
            val release = if (includePreviews) {
                fetchJson("releases")?.let { body ->
                    pickBest(json.decodeFromString<List<GithubRelease>>(body))
                }
            } else {
                fetchJson("releases/latest")?.let { body ->
                    json.decodeFromString<GithubRelease>(body)
                }
            } ?: return@withContext noUpdate(currentVersion)

            val latestVersion = extractVersion(release.tagName)
            val apkAsset = release.assets.firstOrNull { it.name.endsWith(".apk") }
            val isNewer = isVersionNewer(latestVersion, currentVersion)

            val info = UpdateInfo(
                available = isNewer && apkAsset != null,
                latestVersion = latestVersion,
                currentVersion = currentVersion,
                releaseUrl = release.htmlUrl,
                apkDownloadUrl = apkAsset?.downloadUrl,
                prerelease = release.prerelease,
            )
            _updateInfo.value = info
            info
        } catch (e: Exception) {
            noUpdate(currentVersion)
        }
    }

    private fun fetchJson(path: String): String? {
        val request = Request.Builder()
            .url("https://api.github.com/repos/$githubOwner/$githubRepo/$path")
            .header("Accept", "application/vnd.github.v3+json")
            .build()
        okHttpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return null
            return response.body?.string()
        }
    }

    private fun noUpdate(currentVersion: String): UpdateInfo {
        val info = UpdateInfo(available = false, currentVersion = currentVersion)
        _updateInfo.value = info
        return info
    }

    private fun getCurrentVersion(): String = try {
        context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "0.1.0"
    } catch (e: Exception) {
        "0.1.0"
    }

    companion object {
        /** Matches a dotted version anywhere in a tag: "v0.1.8" -> 0.1.8, "preview-0.3.0" -> 0.3.0. */
        private val VERSION_RE = Regex("""\d+(?:\.\d+)+""")

        /** The dotted version from a tag, stripping any "v"/"preview-" decoration; falls back to the raw tag. */
        fun extractVersion(tag: String): String =
            VERSION_RE.find(tag)?.value ?: tag.trimStart('v', 'V')

        private fun versionParts(raw: String): List<Int> =
            extractVersion(raw).split('.').mapNotNull { it.toIntOrNull() }

        /** Numeric semver compare; missing trailing parts count as 0 (1.2 == 1.2.0). */
        fun compareVersions(a: String, b: String): Int {
            val pa = versionParts(a)
            val pb = versionParts(b)
            for (i in 0 until maxOf(pa.size, pb.size)) {
                val x = pa.getOrElse(i) { 0 }
                val y = pb.getOrElse(i) { 0 }
                if (x != y) return x.compareTo(y)
            }
            return 0
        }

        fun isVersionNewer(latest: String, current: String): Boolean =
            compareVersions(latest, current) > 0

        /** Newest non-draft release that ships an APK, across stable + prerelease. */
        fun pickBest(releases: List<GithubRelease>): GithubRelease? =
            releases
                .filter { !it.draft && it.assets.any { a -> a.name.endsWith(".apk") } }
                .maxWithOrNull { a, b -> compareVersions(a.tagName, b.tagName) }
    }
}
