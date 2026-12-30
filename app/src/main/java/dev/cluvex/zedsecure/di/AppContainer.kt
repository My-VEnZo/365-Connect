package dev.cluvex.zedsecure.di

import android.content.Context
import dev.cluvex.zedsecure.BuildConfig
import dev.cluvex.zedsecure.core.CoreProbe
import dev.cluvex.zedsecure.core.LogcatTail
import dev.cluvex.zedsecure.core.VpnManager
import dev.cluvex.zedsecure.core.XrayController
import dev.cluvex.zedsecure.data.assets.GeoAssetsRepository
import dev.cluvex.zedsecure.data.config.ConfigRepository
import dev.cluvex.zedsecure.data.settings.SettingsRepository
import dev.cluvex.zedsecure.domain.model.ConnectionState
import dev.cluvex.zedsecure.platform.AndroidKeyValueStore
import dev.cluvex.zedsecure.platform.AppInfo
import dev.cluvex.zedsecure.platform.DeviceIdentity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import libv2ray.Libv2ray

class AppContainer(context: Context) {
    val settingsRepository: SettingsRepository = SettingsRepository(context)
    val configRepository: ConfigRepository = ConfigRepository(AndroidKeyValueStore(context, "zed_configs"))

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    init {
        dev.cluvex.zedsecure.core.SshHostKeys.attach(AndroidKeyValueStore(context, "zed_ssh_keys"))

        AppInfo.versionName = BuildConfig.VERSION_NAME

        DeviceIdentity.id = runCatching {
            android.provider.Settings.Secure.getString(
                context.contentResolver,
                android.provider.Settings.Secure.ANDROID_ID,
            )
        }.getOrNull().orEmpty()

        dev.cluvex.zedsecure.data.net.AndroidMtuProbe.install(context)

        val connectivity = context.getSystemService(android.net.ConnectivityManager::class.java)
        VpnManager.deviceVpnProbe = { connectivity != null && anyVpnNetwork(connectivity) }
        CoreProbe.measureDelay = { url -> XrayController.measureDelay(url) }
        CoreProbe.measureDelayDetailed = { url -> XrayController.measureDelayDetailed(url) }
        CoreProbe.coreCarries = { XrayController.isRunning }
        CoreProbe.measureOutboundDelay = { cfg, url ->
            runCatching { Libv2ray.measureOutboundDelay(cfg, url) }.getOrDefault(-1L)
        }
        dev.cluvex.zedsecure.data.net.PingService.probeOptions = {
            dev.cluvex.zedsecure.domain.config.XrayJsonBuilder.BuildOptions(useSystemCa = settingsRepository.settings.value.useSystemCa)
        }

        dev.cluvex.zedsecure.core.AutoSelect.readStatus = {
            runCatching { Libv2ray.autoSelectStatus() }.getOrNull()
        }
        dev.cluvex.zedsecure.core.AutoSelect.pinMember = { group, member ->
            runCatching { Libv2ray.autoSelectPin(group, member) }.getOrDefault(false)
        }
        dev.cluvex.zedsecure.core.AutoSelect.networkChanged = {
            runCatching { Libv2ray.autoSelectNetworkChanged() }
        }
        dev.cluvex.zedsecure.core.AutoSelect.supportsPinning = true
        dev.cluvex.zedsecure.core.ConnectionFeed.reader = { after ->
            runCatching { Libv2ray.recentConnections(after) }.getOrNull()
        }
        dev.cluvex.zedsecure.core.ConnectionFeed.source = { active ->
            dev.cluvex.zedsecure.core.SingBoxEngine.watchConnections(active)
        }
        TrafficAccountant(configRepository, scope)

        LogcatTail.register(scope)

        runCatching {
            val region = runCatching {
                val telephony = context.getSystemService(Context.TELEPHONY_SERVICE) as? android.telephony.TelephonyManager
                listOfNotNull(
                    telephony?.simCountryIso,
                    telephony?.networkCountryIso,
                    android.content.res.Resources.getSystem().configuration.locales[0]?.country,
                ).map { it.trim().uppercase() }.firstOrNull { it.length == 2 }
            }.getOrNull()
            dev.cluvex.zedsecure.domain.config.RoutingMigration
                .seedIfFresh(settingsRepository.settings.value, region)
                ?.let { seeded -> settingsRepository.update { seeded } }
            dev.cluvex.zedsecure.domain.config.RoutingMigration
                .matchGeoSource(settingsRepository.settings.value, region)
                ?.let { matched -> settingsRepository.update { matched } }
        }

        scope.launch {
            runCatching {
                GeoAssetsRepository(context).seedBundled(context.packageManager.getPackageInfo(context.packageName, 0).lastUpdateTime)
            }
            dev.cluvex.zedsecure.data.assets.GeoAutoFetch.start(scope, GeoAssetsRepository(context), settingsRepository.settings)
        }

        scope.launch {
            var counted = -1
            VpnManager.status.collect { s ->
                if (s.state == ConnectionState.Connected && s.sessionId != counted) {
                    counted = s.sessionId
                    settingsRepository.update { it.copy(successfulConnections = it.successfulConnections + 1) }
                }
            }
        }
    }

}

@Suppress("DEPRECATION")
private fun anyVpnNetwork(connectivity: android.net.ConnectivityManager): Boolean =
    connectivity.allNetworks.any { network ->
        connectivity.getNetworkCapabilities(network)
            ?.hasTransport(android.net.NetworkCapabilities.TRANSPORT_VPN) == true
    }

private class TrafficAccountant(
    private val repository: ConfigRepository,
    scope: CoroutineScope,
) {
    init {
        scope.launch {
            var session = -1
            var lastDown = 0L
            var lastUp = 0L
            var activeId: String? = null
            var memberId: String? = null
            var pendingDown = 0L
            var pendingUp = 0L
            var lastFlush = 0L

            VpnManager.status.collect { s ->
                when (s.state) {
                    ConnectionState.Connected -> {
                        if (s.sessionId != session) {
                            session = s.sessionId
                            lastDown = 0
                            lastUp = 0
                            pendingDown = 0
                            pendingUp = 0
                            lastFlush = android.os.SystemClock.elapsedRealtime()
                            activeId = repository.activeId.value
                            memberId = activeId
                        }

                        val autoMember = dev.cluvex.zedsecure.core.AutoSelect.session.value
                            ?.takeIf { it.profileId == activeId }?.selectedProfileId
                        val id = autoMember ?: activeId ?: return@collect
                        memberId = id
                        val dDown = (s.totalDownload - lastDown).coerceAtLeast(0)
                        val dUp = (s.totalUpload - lastUp).coerceAtLeast(0)
                        if (dDown > 0 || dUp > 0) {
                            pendingDown += dDown
                            pendingUp += dUp
                            lastDown = s.totalDownload
                            lastUp = s.totalUpload
                        }
                        val now = android.os.SystemClock.elapsedRealtime()
                        if ((pendingDown > 0 || pendingUp > 0) && now - lastFlush >= 5000) {
                            repository.addUsage(id, pendingDown, pendingUp, persist = false)
                            pendingDown = 0
                            pendingUp = 0
                            lastFlush = now
                        }
                    }
                    ConnectionState.Idle, ConnectionState.Error -> {
                        memberId?.let { repository.addUsage(it, pendingDown, pendingUp, persist = true) }
                        activeId = null
                        memberId = null
                        session = -1
                        lastDown = 0
                        lastUp = 0
                        pendingDown = 0
                        pendingUp = 0
                    }
                    else -> Unit
                }
            }
        }
    }
}
