package io.github.andrianleah.xtratv.core.update

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException

/**
 * The project's latest GitHub release, without a token (60 requests an hour per address: one per app start).
 * GitHub leaves drafts and pre-releases out of `releases/latest`. A 404 means nothing is published yet.
 */
class GitHubReleases(
    private val http: OkHttpClient,
    private val url: String = LATEST_URL,
    private val appVersion: String = "dev",
) : ReleaseSource {
    override suspend fun latest(): Release? = withContext(Dispatchers.IO) {
        val request = Request.Builder().url(url)
            .header("Accept", "application/vnd.github+json")
            .header("X-GitHub-Api-Version", "2022-11-28")
            .header("User-Agent", "XtraTV/$appVersion")
            .build()
        http.newCall(request).execute().use { response ->
            if (response.code == 404) return@withContext null
            if (!response.isSuccessful) throw IOException("GitHub answered ${response.code}")
            val json = JSON.decodeFromString<ReleaseJson>(response.body.string())
            val version = Version.parse(json.tag_name) ?: return@withContext null
            val apk = json.assets.firstOrNull { it.name.endsWith(".apk") } ?: return@withContext null
            Release(version, releaseNotes(json.body), apk.browser_download_url, apk.size)
        }
    }

    @Suppress("PropertyName")
    @Serializable private class ReleaseJson(val tag_name: String, val body: String? = null, val assets: List<AssetJson> = emptyList())

    @Suppress("PropertyName")
    @Serializable private class AssetJson(val name: String, val size: Long, val browser_download_url: String)

    companion object {
        const val LATEST_URL = "https://api.github.com/repos/AndrianLeah/xtra-tv/releases/latest"
        private val JSON = Json { ignoreUnknownKeys = true }
    }
}
