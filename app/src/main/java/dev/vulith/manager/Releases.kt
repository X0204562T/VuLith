package dev.vulith.manager

import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class Asset(val name: String, val url: String, val sha256: String?)
data class Release(val tag: String, val notes: String, val page: String, val assets: List<Asset>)

/** GitHub Releases. Only looks when the user asks; never installs anything by itself. */
object Releases {
    const val PANVK_REPO = "JimVulkan/mali-panvk"
    private val PANVK_ZIP = Regex("mali-panvk-\\d.*\\.zip")

    fun open(url: String): HttpURLConnection {
        require(url.startsWith("https://")) { "only https downloads are allowed" }
        return (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15_000
            readTimeout = 30_000
            setRequestProperty("User-Agent", "VULITH")
        }
    }

    fun latest(repository: String): Release {
        val connection = open("https://api.github.com/repos/$repository/releases/latest")
        connection.setRequestProperty("Accept", "application/vnd.github+json")
        val body = try {
            connection.inputStream.bufferedReader().readText()
        } finally {
            connection.disconnect()
        }
        val json = JSONObject(body)
        val list = json.getJSONArray("assets")
        val assets = (0 until list.length()).map { index ->
            val item = list.getJSONObject(index)
            val digest = item.optString("digest")
            Asset(
                item.getString("name"), item.getString("browser_download_url"),
                if (digest.startsWith("sha256:")) digest.removePrefix("sha256:") else null,
            )
        }
        return Release(json.getString("tag_name"), json.optString("body"), json.optString("html_url"), assets)
    }

    fun panvkAsset(release: Release): Asset? = release.assets.firstOrNull { PANVK_ZIP.matches(it.name) }
}
