@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package dev.cluvex.zedsecure.ui.servers

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import dev.cluvex.zedsecure.domain.config.AmneziaLink
import dev.cluvex.zedsecure.domain.config.AwgConfig
import dev.cluvex.zedsecure.domain.config.ConfigParser
import dev.cluvex.zedsecure.domain.config.CustomConfig
import dev.cluvex.zedsecure.domain.config.Protocol
import dev.cluvex.zedsecure.domain.config.ServerConfig
import dev.cluvex.zedsecure.domain.config.ShareLink
import dev.cluvex.zedsecure.domain.config.SingBoxJson
import dev.cluvex.zedsecure.shared.resources.Res
import dev.cluvex.zedsecure.shared.resources.*
import dev.cluvex.zedsecure.ui.platform.LocalPlatform
import dev.cluvex.zedsecure.ui.platform.appVerticalScroll
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

private fun parseWireguardText(text: String): ServerConfig? {
    val raw = text.trim()
    if (raw.isEmpty()) return null
    if (ConfigParser.looksLikeWireguardConf(raw)) {
        runCatching { ConfigParser.parseWireguardConf(raw) }.getOrNull()?.let { return it }
    }
    val decoded = runCatching { ConfigParser.decodeBase64Utf8(raw) }.getOrNull()?.trim().orEmpty()
    if (decoded.isNotEmpty() && ConfigParser.looksLikeWireguardConf(decoded)) {
        runCatching { ConfigParser.parseWireguardConf(decoded) }.getOrNull()?.let { return it }
    }
    val amneziaConf = runCatching { AmneziaLink.extractWireguardConf(raw) }.getOrNull()
        ?: decoded.takeIf { it.isNotEmpty() }?.let { runCatching { AmneziaLink.extractWireguardConf(it) }.getOrNull() }
    if (!amneziaConf.isNullOrBlank()) {
        runCatching { ConfigParser.parseWireguardConf(amneziaConf) }.getOrNull()?.let { return it }
    }
    for (candidate in listOf(raw, decoded)) {
        if (candidate.isBlank()) continue
        val scheme = candidate.substringBefore("://", "").lowercase()
        if (scheme in WG_SCHEMES) {
            runCatching { ConfigParser.parse(candidate) }.getOrNull()?.let { return it }
        }
    }
    return null
}

private fun isWireguardJson(text: String): Boolean {
    if (!text.contains("wireguard", ignoreCase = true)) return false
    return runCatching { CustomConfig.looksLikeCustomJson(text) }.getOrDefault(false) ||
        runCatching { SingBoxJson.shapeOf(text) != SingBoxJson.Shape.None }.getOrDefault(false)
}

private val WG_SCHEMES = setOf("wireguard", "wg", "awg", "amneziawg")

@Composable
fun WireGuardSheet(
    onDismiss: () -> Unit,
    onSave: (link: String) -> Unit,
) {
    val platform = LocalPlatform.current
    val scope = rememberCoroutineScope()

    var name by remember { mutableStateOf("") }
    var server by remember { mutableStateOf("") }
    var port by remember { mutableStateOf("51820") }
    var privateKey by remember { mutableStateOf("") }
    var peerPublicKey by remember { mutableStateOf("") }
    var preSharedKey by remember { mutableStateOf("") }
    var localAddresses by remember { mutableStateOf("") }
    var allowedIps by remember { mutableStateOf("") }
    var dns by remember { mutableStateOf("") }
    var mtu by remember { mutableStateOf("") }
    var keepalive by remember { mutableStateOf("") }
    var reserved by remember { mutableStateOf("") }
    var awg by remember { mutableStateOf(AwgConfig()) }
    var importError by remember { mutableStateOf(false) }
    var qrError by remember { mutableStateOf(false) }

    val valid = server.isNotBlank() && privateKey.isNotBlank() && peerPublicKey.isNotBlank()

    fun splitList(text: String): List<String> = text.split(",", "\n")
        .map { it.trim() }
        .filter { it.isNotEmpty() }

    fun fill(parsed: ServerConfig) {
        name = parsed.remark
        server = parsed.address
        port = parsed.port.toString()
        privateKey = parsed.secretKey
        peerPublicKey = parsed.peerPublicKey
        preSharedKey = parsed.preSharedKey.orEmpty()
        localAddresses = parsed.localAddresses.joinToString(", ")
        allowedIps = parsed.allowedIps.joinToString(", ")
        dns = parsed.dnsServers.joinToString(", ")
        mtu = parsed.wireguardMtu?.toString().orEmpty()
        keepalive = parsed.wireguardKeepalive?.toString().orEmpty()
        reserved = parsed.reserved.orEmpty()
        awg = parsed.awg
    }

    fun acceptText(text: String, fallbackName: String = ""): Boolean {
        val parsed = parseWireguardText(text)
        if (parsed != null) {
            if (parsed.remark.isBlank() && fallbackName.isNotBlank()) {
                fill(parsed.copy(remark = fallbackName))
            } else {
                fill(parsed)
            }
            importError = false
            qrError = false
            return true
        }
        if (isWireguardJson(text)) {
            onSave(text.trim())
            return true
        }
        return false
    }

    fun save() {
        if (!valid) return
        val config = ServerConfig(
            protocol = if (awg.isEmpty) Protocol.WIREGUARD else Protocol.AMNEZIAWG,
            remark = name.trim().ifBlank { server.trim() },
            address = server.trim(),
            port = port.toIntOrNull() ?: 51820,
            secretKey = privateKey.trim(),
            peerPublicKey = peerPublicKey.trim(),
            preSharedKey = preSharedKey.trim().ifBlank { null },
            localAddresses = splitList(localAddresses),
            allowedIps = splitList(allowedIps),
            dnsServers = splitList(dns),
            reserved = reserved.trim().ifBlank { null },
            wireguardMtu = mtu.trim().toIntOrNull(),
            wireguardKeepalive = ConfigParser.keepaliveSeconds(keepalive),
            awg = awg,
        )
        onSave(ShareLink.build(config))
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberBottomSheetState(SheetValue.Hidden, setOf(SheetValue.Hidden, SheetValue.Expanded)),
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .appVerticalScroll(rememberScrollState())
                .imePadding()
                .padding(start = 20.dp, end = 20.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                stringResource(Res.string.wireguard_add_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )

            Button(
                onClick = {
                    scope.launch {
                        importError = false
                        val picked = platform.pickFileBytes() ?: return@launch
                        val text = picked.bytes.decodeToString()
                        val ok = acceptText(text, fallbackName = picked.name.substringBeforeLast('.'))
                        if (!ok) importError = true
                    }
                },
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().height(48.dp),
            ) {
                Icon(painterResource(Res.drawable.ic_description), null)
                Spacer(Modifier.width(8.dp))
                Text(stringResource(Res.string.wireguard_import_file), fontWeight = FontWeight.SemiBold)
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(
                    onClick = {
                        qrError = false
                        platform.scanQrCode { text ->
                            if (text != null && !acceptText(text)) qrError = true
                        }
                    },
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(painterResource(Res.drawable.ic_qr_code_2), null)
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(Res.string.servers_add_scan_qr))
                }
                OutlinedButton(
                    onClick = {
                        qrError = false
                        platform.scanQrFromImage { text ->
                            if (text != null && !acceptText(text)) qrError = true
                        }
                    },
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Text(stringResource(Res.string.servers_add_scan_image))
                }
            }
            if (importError) {
                Text(
                    stringResource(Res.string.wireguard_import_error),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
            if (qrError) {
                Text(
                    stringResource(Res.string.wireguard_qr_error),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }

            WgField(name, Res.string.manual_remark) { name = it }
            WgField(server, Res.string.wireguard_server, placeholder = "vpn.example.com") { server = it }
            WgField(port, Res.string.wireguard_port, placeholder = "51820", numeric = true) {
                port = it.filter(Char::isDigit).take(5)
            }
            WgField(privateKey, Res.string.manual_private_key, secret = true) { privateKey = it }
            WgField(peerPublicKey, Res.string.manual_peer_public_key) { peerPublicKey = it }
            WgField(preSharedKey, Res.string.manual_preshared_key) { preSharedKey = it }
            WgField(localAddresses, Res.string.manual_local_address, placeholder = "172.16.0.2/32") { localAddresses = it }
            WgField(allowedIps, Res.string.manual_allowed_ips, placeholder = "0.0.0.0/0, ::/0") { allowedIps = it }
            WgField(dns, Res.string.manual_wg_dns, placeholder = "1.1.1.1") { dns = it }
            WgField(mtu, Res.string.manual_mtu, placeholder = "1420", numeric = true) { mtu = it.filter(Char::isDigit).take(4) }
            WgField(keepalive, Res.string.manual_keepalive, numeric = true) { keepalive = it.filter(Char::isDigit).take(4) }
            WgField(reserved, Res.string.manual_reserved) { reserved = it }

            Button(
                onClick = { save() },
                enabled = valid,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().height(50.dp),
            ) {
                Text(stringResource(Res.string.wireguard_save), fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun WgField(
    value: String,
    label: StringResource,
    placeholder: String = "",
    numeric: Boolean = false,
    secret: Boolean = false,
    onChange: (String) -> Unit,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(stringResource(label)) },
        placeholder = if (placeholder.isNotBlank()) ({ Text(placeholder) }) else null,
        singleLine = true,
        visualTransformation = if (secret) PasswordVisualTransformation() else androidx.compose.ui.text.input.VisualTransformation.None,
        keyboardOptions = if (numeric) KeyboardOptions(keyboardType = KeyboardType.Number) else KeyboardOptions.Default,
        modifier = Modifier.fillMaxWidth(),
    )
}
