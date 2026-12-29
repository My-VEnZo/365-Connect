@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package dev.cluvex.zedsecure.ui.bento

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.cluvex.zedsecure.platform.fmt
import dev.cluvex.zedsecure.shared.resources.Res
import dev.cluvex.zedsecure.shared.resources.bento_sub_meta
import dev.cluvex.zedsecure.shared.resources.bento_updated_days
import dev.cluvex.zedsecure.shared.resources.bento_updated_hours
import dev.cluvex.zedsecure.shared.resources.bento_updated_minutes
import dev.cluvex.zedsecure.shared.resources.bento_updated_now
import dev.cluvex.zedsecure.shared.resources.config_active
import dev.cluvex.zedsecure.shared.resources.ic_check
import dev.cluvex.zedsecure.shared.resources.ic_more_vert
import dev.cluvex.zedsecure.shared.resources.ic_sync
import dev.cluvex.zedsecure.shared.resources.servers_actions
import dev.cluvex.zedsecure.shared.resources.subs_days_left
import dev.cluvex.zedsecure.shared.resources.subs_expired
import dev.cluvex.zedsecure.shared.resources.subs_expires_today
import dev.cluvex.zedsecure.shared.resources.subs_one_day_left
import dev.cluvex.zedsecure.shared.resources.subs_quota_exhausted
import dev.cluvex.zedsecure.shared.resources.subs_support
import dev.cluvex.zedsecure.shared.resources.subs_title
import dev.cluvex.zedsecure.shared.resources.subs_update
import dev.cluvex.zedsecure.shared.resources.subs_usage
import dev.cluvex.zedsecure.shared.resources.subs_usage_unlimited
import dev.cluvex.zedsecure.shared.resources.subs_website
import dev.cluvex.zedsecure.ui.format.formatBytes
import dev.cluvex.zedsecure.ui.format.ltrIsolate
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

private const val SING_BOX_SUFFIX = " · sing-box"

@Composable
fun BentoServerRow(
    name: String,
    detail: String,
    country: String?,
    pingMs: Int?,
    showPing: Boolean,
    active: Boolean,
    selecting: Boolean,
    selected: Boolean,
    shape: Shape,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    menu: @Composable ColumnScope.(close: () -> Unit) -> Unit,
) {
    val c = Bento.colors
    val singBox = detail.endsWith(SING_BOX_SUFFIX)
    val plain = if (singBox) detail.removeSuffix(SING_BOX_SUFFIX) else detail
    val highlight = (selecting && selected) || (!selecting && active)
    var menuOpen by remember { mutableStateOf(false) }
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = BentoMetrics.rowMin())
            .clip(shape)
            .background(if (highlight) c.selected else c.surface)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(start = 14.dp, end = 2.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (country != null) {
            BentoFlag(country, size = 38.dp, corner = 13.dp)
            Spacer(Modifier.width(12.dp))
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(name, style = BentoType.rowTitle(), color = c.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    plain,
                    style = BentoType.body().copy(fontSize = 12.5.sp),
                    color = c.muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (singBox) {
                    Box(
                        Modifier.height(18.dp).clip(RoundedCornerShape(9.dp)).background(c.lime).padding(horizontal = 7.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("sing-box", style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp, fontWeight = FontWeight.SemiBold), color = c.onLime, maxLines = 1)
                    }
                }
            }
        }
        if (showPing && pingMs != null) {
            Spacer(Modifier.width(8.dp))
            Text(
                if (pingMs > 0) dev.cluvex.zedsecure.ui.format.ltrIsolate("%d ms".fmt(pingMs)) else "—",
                style = BentoType.number(13.5.sp),
                color = c.pingColor(pingMs),
                maxLines = 1,
            )
        }
        if (highlight) {
            Spacer(Modifier.width(6.dp))
            Icon(painterResource(Res.drawable.ic_check), contentDescription = stringResource(Res.string.config_active), tint = c.ink, modifier = Modifier.size(22.dp))
        }
        Box {
            BentoIconButton(
                Res.drawable.ic_more_vert,
                stringResource(Res.string.servers_actions),
                { menuOpen = true },
                container = Color.Transparent,
                content = c.muted,
                size = 44.dp,
            )
            DropdownMenu(
                expanded = menuOpen,
                onDismissRequest = { menuOpen = false },
                shape = MaterialTheme.shapes.largeIncreased,
            ) {
                menu { menuOpen = false }
            }
        }
    }
}
