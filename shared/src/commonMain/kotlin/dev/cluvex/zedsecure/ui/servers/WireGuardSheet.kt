@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package dev.cluvex.zedsecure.ui.servers

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import dev.cluvex.zedsecure.domain.config.ConfigParser
import dev.cluvex.zedsecure.domain.config.Protocol
import dev.cluvex.zedsecure.domain.config.ServerConfig
import dev.cluvex.zedsecure.domain.config.ShareLink
import dev.cluvex.zedsecure.shared.resources.Res
import dev.cluvex.zedsecure.shared.resources.*
import dev.cluvex.zedsecure.ui.platform.LocalPlatform
import dev.cluvex.zedsecure.ui.platform.appVerticalScroll
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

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
    var importError by remember { mutableStateOf(false) }

    val valid = server.isNotBlank() && privateKey.isNotBlank() && peerPublicKey.isNotBlank()

    fun splitList(text: String): List<String> = text.split(",", "\n")
        .map { it.trim() }
        .filter { it.isNotEmpty() }

    fun save() {
        if (!valid) return
        val config = ServerConfig(
            protocol = Protocol.WIREGUARD,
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
                        val parsed = runCatching {
                            if (!ConfigParser.looksLikeWireguardConf(text)) error("not wireguard")
                            ConfigParser.parseWireguardConf(text, remark = picked.name.substringBeforeLast('.'))
                        }.getOrNull()
                        if (parsed == null) {
                            importError = true
                            return@launch
                        }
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
                    }
                },
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().height(48.dp),
            ) {
                Icon(painterResource(Res.drawable.ic_description), null)
                Spacer(Modifier.width(8.dp))
                Text(stringResource(Res.string.wireguard_import_file), fontWeight = FontWeight.SemiBold)
            }
            if (importError) {
                Text(
                    stringResource(Res.string.wireguard_import_error),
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
