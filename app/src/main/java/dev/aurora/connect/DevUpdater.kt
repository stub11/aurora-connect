package dev.aurora.connect

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.provider.Settings
import androidx.core.content.FileProvider
import org.json.JSONArray
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.net.URL
import java.security.MessageDigest
import javax.net.ssl.HttpsURLConnection
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

private const val REPOSITORY = "stub11/aurora-connect"
private const val MAX_APK_BYTES = 100L * 1024 * 1024
private val apkName = Regex("aurora-connect-0\\.1\\.0-([0-9a-f]{8})\\.apk")
private val checksum = Regex("sha256:([0-9a-f]{64})")

internal data class DevRelease(
    val versionCode: Long,
    val versionName: String,
    val url: String,
    val size: Long,
    val sha256: String,
    val channel: String,
)

internal class UpdateFailure(val messageId: String) : Exception(messageId)

internal class DevUpdater(private val context: Context) {
    private val manager = context.packageManager
    private val packageName = context.packageName
    private val channel = BuildConfig.UPDATE_CHANNEL
    private val pinnedCertificate = when (channel) {
        "release" -> BuildConfig.RELEASE_CERT_SHA256
        else -> BuildConfig.DEV_CERT_SHA256
    }

    @Suppress("DEPRECATION")
    private fun installed(): PackageInfo =
        manager.getPackageInfo(packageName, PackageManager.GET_SIGNING_CERTIFICATES)

    fun check(): DevRelease? {
        val local = installed()
        require(isPinned(local))
        require(!vpnActive())
        val json = open("https://api.github.com/repos/$REPOSITORY/releases?per_page=100") {
            val bytes = ByteArrayOutputStream()
            val buffer = ByteArray(8192)
            while (true) {
                val count = it.read(buffer)
                if (count < 0) break
                require(bytes.size() + count <= 2 * 1024 * 1024)
                bytes.write(buffer, 0, count)
            }
            JSONArray(bytes.toByteArray().toString(Charsets.UTF_8))
        }
        return newestChannelRelease(json, local.longVersionCode, channel)
    }

    fun canInstall(): Boolean = manager.canRequestPackageInstalls()

    /**
     * Candidate APK must match the installed APK certificate byte-for-byte and the channel pin.
     */
    @Suppress("DEPRECATION")
    internal fun sameSignerAsInstalled(archive: PackageInfo, installed: PackageInfo): Boolean {
        val installedSigner = installed.signingInfo?.apkContentsSigners?.singleOrNull() ?: return false
        val archiveSigner = archive.signingInfo?.apkContentsSigners?.singleOrNull() ?: return false
        return java.util.Arrays.equals(
            installedSigner.toByteArray(), archiveSigner.toByteArray()
        ) && isPinned(archive)
    }

    fun installSettings(): Intent =
        Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:$packageName"))

    @Suppress("DEPRECATION")
    suspend fun prepareInstaller(
        release: DevRelease,
        onDownload: suspend (Int) -> Unit,
        onVerify: suspend () -> Unit,
    ): Intent {
        val local = installed()
        require(release.channel == channel && isPinned(local) && release.versionCode > local.longVersionCode)
        require(!vpnActive())

        val directory = File(context.cacheDir, "updates")
        require(directory.isDirectory || directory.mkdirs())
        val cutoff = System.currentTimeMillis() - 24 * 60 * 60 * 1000L
        directory.listFiles()?.filter { it.lastModified() < cutoff }?.forEach { it.delete() }
        val apk = File.createTempFile("aurora-", ".apk", directory)
        var ready = false
        var stage = "Скачивание APK"
        try {
            val digest = MessageDigest.getInstance("SHA-256")
            var size = 0L
            var percentage = 0
            onDownload(percentage)
            open(release.url) { input ->
                apk.outputStream().use { output ->
                    val buffer = ByteArray(32 * 1024)
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val count = input.read(buffer)
                        if (count < 0) break
                        size += count
                        require(size <= release.size)
                        digest.update(buffer, 0, count)
                        output.write(buffer, 0, count)
                        currentCoroutineContext().ensureActive()
                        val current = (size * 100 / release.size).toInt()
                        if (current != percentage) {
                            percentage = current
                            onDownload(current)
                        }
                    }
                }
            }
            stage = "Проверка контрольной суммы APK"
            onVerify()
            require(size == release.size && digest.digest().hex() == release.sha256)
            stage = "Проверка пакета и подписи APK"
            val archive = requireNotNull(
                manager.getPackageArchiveInfo(apk.path, PackageManager.GET_SIGNING_CERTIFICATES)
            )
            require(archive.packageName == packageName &&
                archive.longVersionCode == release.versionCode &&
                archive.versionName == release.versionName &&
                sameSignerAsInstalled(archive, local))
            stage = "Подготовка установщика Android"
            val uri = FileProvider.getUriForFile(context, "$packageName.updates", apk)
            @Suppress("DEPRECATION")
            val installer = Intent(Intent.ACTION_INSTALL_PACKAGE, uri)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                .apply { clipData = ClipData.newRawUri("Aurora Connect APK", uri) }
            ready = true
            return installer
        } catch (e: java.util.concurrent.CancellationException) {
            throw e
        } catch (_: Exception) {
            throw UpdateFailure(stage)
        } finally {
            if (!ready) apk.delete()
        }
    }

    private fun vpnActive(): Boolean {
        val cm = context.getSystemService(ConnectivityManager::class.java) ?: return true
        val network = cm.activeNetwork ?: return false
        return cm.getNetworkCapabilities(network)?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true
    }

    private fun isPinned(info: PackageInfo): Boolean {
        val signer = info.signingInfo?.apkContentsSigners?.singleOrNull() ?: return false
        val actual = MessageDigest.getInstance("SHA-256").digest(signer.toByteArray()).hex()
        return pinnedCertificate.isNotBlank() && actual.equals(pinnedCertificate, ignoreCase = true)
    }
}

internal fun newestChannelRelease(releases: JSONArray, installedCode: Long, channel: String): DevRelease? {
    require(channel == "dev" || channel == "release")
    val tagPrefix = "$channel-"
    var newest: DevRelease? = null
    for (index in 0 until releases.length()) {
        val release = releases.getJSONObject(index)
        if (!release.optBoolean("prerelease") || release.optBoolean("draft")) continue
        val tag = release.optString("tag_name")
        if (!tag.startsWith(tagPrefix)) continue
        val code = tag.removePrefix(tagPrefix).toLongOrNull() ?: continue
        if (code <= (newest?.versionCode ?: installedCode)) continue
        val assets = release.optJSONArray("assets") ?: continue
        val apk = (0 until assets.length()).map(assets::getJSONObject)
            .filter { apkName.matches(it.optString("name")) }.singleOrNull() ?: continue
        val manifestAsset = (0 until assets.length()).map(assets::getJSONObject)
            .singleOrNull { it.optString("name") == "update.json" } ?: continue
        val name = apk.optString("name")
        val shortSha = apkName.matchEntire(name)?.groupValues?.get(1) ?: continue
        val size = apk.optLong("size")
        val digest = checksum.matchEntire(apk.optString("digest"))?.groupValues?.get(1) ?: continue
        val url = "https://github.com/$REPOSITORY/releases/download/$tag/$name"
        if (apk.optString("browser_download_url") != url || size !in 1..MAX_APK_BYTES ||
            apk.optString("state") != "uploaded") continue
        val manifestUrl = "https://github.com/$REPOSITORY/releases/download/$tag/update.json"
        if (manifestAsset.optString("browser_download_url") != manifestUrl ||
            manifestAsset.optString("state") != "uploaded") continue
        val manifest = runCatching { fetchUpdateManifest(manifestUrl) }.getOrNull() ?: continue
        if (manifest.versionCode != code || manifest.versionName != "0.1.0-$shortSha" ||
            manifest.file != name || manifest.sha256 != digest || manifest.size != size ||
            manifest.channel != channel) continue
        newest = DevRelease(code, manifest.versionName, url, size, digest, channel)
    }
    return newest
}

internal fun newestDevRelease(releases: JSONArray, installedCode: Long): DevRelease? =
    newestChannelRelease(releases, installedCode, "dev")

private data class UpdateManifest(
    val versionCode: Long,
    val versionName: String,
    val file: String,
    val sha256: String,
    val size: Long,
    val channel: String,
)

private fun fetchUpdateManifest(address: String): UpdateManifest = open(address) { input ->
    val body = input.readBytes().toString(Charsets.UTF_8)
    val json = org.json.JSONObject(body)
    val code = json.getLong("versionCode")
    val versionName = json.getString("versionName")
    val file = json.getString("file")
    val sha256 = json.getString("sha256")
    val size = json.getLong("size")
    val channel = json.getString("channel")
    require(code > 0 && versionName.matches(Regex("0\\.1\\.0-[0-9a-f]{8}")))
    require(file.matches(apkName) && sha256.matches(Regex("[0-9a-f]{64}")) && size in 1..MAX_APK_BYTES)
    require(channel == "dev" || channel == "release")
    UpdateManifest(code, versionName, file, sha256, size, channel)
}

private fun ByteArray.hex(): String = joinToString("") { "%02x".format(it) }

private inline fun <T> open(address: String, consume: (InputStream) -> T): T {
    var url = URL(address)
    repeat(5) {
        require(url.protocol == "https" && url.userInfo == null &&
            (url.port == -1 || url.port == 443) &&
            url.host in setOf("api.github.com", "github.com",
                "release-assets.githubusercontent.com", "objects.githubusercontent.com"))
        val connection = url.openConnection() as HttpsURLConnection
        try {
            connection.instanceFollowRedirects = false
            connection.connectTimeout = 15_000
            connection.readTimeout = 20_000
            connection.setRequestProperty("Accept-Encoding", "identity")
            if (url.host == "api.github.com") {
                connection.setRequestProperty("Accept", "application/vnd.github+json")
            }
            when (connection.responseCode) {
                200 -> return connection.inputStream.use(consume)
                301, 302, 303, 307, 308 ->
                    url = URL(url, requireNotNull(connection.getHeaderField("Location")))
                else -> error("GitHub request failed")
            }
        } finally {
            connection.disconnect()
        }
    }
    error("Too many redirects")
}
