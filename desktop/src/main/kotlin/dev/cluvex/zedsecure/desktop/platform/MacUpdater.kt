package dev.cluvex.zedsecure.desktop.platform

import dev.cluvex.zedsecure.core.LogBus
import dev.cluvex.zedsecure.core.VpnManager
import dev.cluvex.zedsecure.data.update.UpdateInfo
import dev.cluvex.zedsecure.desktop.core.Os
import dev.cluvex.zedsecure.domain.model.ConnectionState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.InetSocketAddress
import java.net.Proxy
import java.net.URI
import kotlin.system.exitProcess

/** Downloads the DMG and copies the app into /Applications, then opens it again. */
object MacUpdater {
    private const val CONNECT_TIMEOUT_MS = 15_000
    private const val READ_TIMEOUT_MS = 60_000
    private const val BUFFER = 64 * 1024

    fun dmgName(version: String) = "365Connect-$version.dmg"

    fun supports(info: UpdateInfo): Boolean =
        Os.current == Os.MACOS && dmgName(info.versionName) in info.assets

    suspend fun install(info: UpdateInfo, progress: (Float) -> Unit): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val name = dmgName(info.versionName)
            val url = info.assets.getValue(name)
            val dir = File(System.getProperty("java.io.tmpdir"), "365connect-update").apply { mkdirs() }
            dir.listFiles()?.forEach { it.deleteRecursively() }
            val dmg = File(dir, name)
            download(url, dmg, progress)
            progress(1f)

            val mount = File(dir, "mount").apply { mkdirs() }
            run(listOf("hdiutil", "attach", dmg.absolutePath, "-nobrowse", "-quiet", "-mountpoint", mount.absolutePath))
            try {
                val app = mount.listFiles()?.firstOrNull { it.name.endsWith(".app") }
                    ?: error("the disk image holds no app")
                val target = File("/Applications", app.name)
                if (target.exists() && !target.deleteRecursively()) {
                    error("could not replace ${target.absolutePath}")
                }
                LogBus.append("I/Update copying ${app.name} to /Applications")
                run(listOf("ditto", app.absolutePath, target.absolutePath))
                ProcessBuilder("open", target.absolutePath).start()
            } finally {
                runCatching { run(listOf("hdiutil", "detach", mount.absolutePath, "-quiet", "-force")) }
            }
            exitProcess(0)
        }
    }

    private fun run(command: List<String>) {
        val code = ProcessBuilder(command).redirectErrorStream(true).start().waitFor()
        if (code != 0) error("${command.first()} exited with code $code")
    }

    private fun download(url: String, target: File, progress: (Float) -> Unit) = withProxyFallback { proxy ->
        val connection = (URI(url).toURL().openConnection(proxy) as HttpURLConnection).apply {
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "365 Connect")
        }
        try {
            if (connection.responseCode !in 200..299) error("HTTP ${connection.responseCode}")
            val total = connection.contentLengthLong
            val part = File(target.parentFile, "${target.name}.part")
            connection.inputStream.use { input ->
                part.outputStream().use { output ->
                    val buffer = ByteArray(BUFFER)
                    var done = 0L
                    var reported = -1
                    while (true) {
                        val read = input.read(buffer)
                        if (read < 0) break
                        output.write(buffer, 0, read)
                        done += read
                        if (total > 0) {
                            val percent = (done * 100 / total).toInt()
                            if (percent != reported) {
                                reported = percent
                                progress(done.toFloat() / total)
                            }
                        }
                    }
                }
            }
            if (part.length() == 0L) error("the download is empty")
            target.delete()
            if (!part.renameTo(target)) error("could not keep the download")
        } finally {
            connection.disconnect()
        }
    }

    private fun <T> withProxyFallback(block: (Proxy) -> T): T {
        val socks = VpnManager.activeSocksPort.takeIf { VpnManager.status.value.state == ConnectionState.Connected }
        if (socks != null) {
            val proxied = runCatching { block(Proxy(Proxy.Type.SOCKS, InetSocketAddress.createUnresolved("127.0.0.1", socks))) }
            if (proxied.isSuccess) return proxied.getOrThrow()
        }
        return block(Proxy.NO_PROXY)
    }
}
