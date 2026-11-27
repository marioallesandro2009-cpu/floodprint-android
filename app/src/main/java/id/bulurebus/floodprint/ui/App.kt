package id.bulurebus.floodprint.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Newspaper
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.bulurebus.floodprint.R
import id.bulurebus.floodprint.data.Repo

private enum class Tab(val label: String) { MONITOR("Pantauan"), ALERTS("Peringatan"), NEWS("Berita"), LEARN("Edukasi"), ADMIN("Admin") }

@Composable
fun App() {
    var tab by rememberSaveable { mutableStateOf(Tab.MONITOR) }
    var alertId by rememberSaveable { mutableStateOf<String?>(null) }

    val alerts by remember { Repo.alerts() }.collectAsState(null)
    val sites by remember { Repo.sites() }.collectAsState(null)
    val open = alerts.orEmpty().filter { it.isOpen }.sortedByDescending { it.level.ordinal * 1_000_000_000_000_0L + it.createdAt }

    BackHandler(alertId != null || tab != Tab.MONITOR) {
        if (alertId != null) alertId = null else tab = Tab.MONITOR
    }

    Scaffold(
        topBar = {
            Column(Modifier.background(Color.White).statusBarsPadding()) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Image(painterResource(R.drawable.logo), contentDescription = null, Modifier.size(38.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Flood", color = Navy, fontWeight = FontWeight.ExtraBold, fontSize = 20.sp)
                    Text("Print", color = Sky, fontWeight = FontWeight.ExtraBold, fontSize = 20.sp)
                }
                open.firstOrNull()?.let { top ->
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .padding(start = 12.dp, end = 12.dp, bottom = 8.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(top.level.color)
                            .clickable { alertId = top.id }
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                    ) {
                        Text("${top.level.label} · ${top.siteName}", color = top.level.onColor, fontWeight = FontWeight.Bold)
                        Text(
                            "${top.cause.label}, air ${cm(top.waterLevelCm)} cm" + if (open.size > 1) " · ${open.size - 1} lainnya" else "",
                            color = top.level.onColor,
                            fontSize = 13.sp,
                        )
                    }
                }
            }
        },
        bottomBar = {
            NavigationBar(containerColor = Color.White) {
                Tab.entries.forEach { item ->
                    NavigationBarItem(
                        selected = tab == item && alertId == null,
                        onClick = {
                            tab = item
                            alertId = null
                        },
                        label = { Text(item.label, maxLines = 1, fontSize = 11.sp) },
                        icon = {
                            val icon = when (item) {
                                Tab.MONITOR -> Icons.Rounded.Map
                                Tab.ALERTS -> Icons.Rounded.Notifications
                                Tab.NEWS -> Icons.Rounded.Newspaper
                                Tab.LEARN -> Icons.AutoMirrored.Rounded.MenuBook
                                Tab.ADMIN -> Icons.Rounded.Shield
                            }
                            if (item == Tab.ALERTS && open.isNotEmpty()) {
                                BadgedBox(badge = { Badge(containerColor = Danger) { Text("${open.size}") } }) { Icon(icon, null) }
                            } else {
                                Icon(icon, null)
                            }
                        },
                    )
                }
            }
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            Spacer(Modifier.height(2.dp))
            val detail = alerts?.firstOrNull { it.id == alertId }
            when {
                detail != null -> AlertDetail(detail, sites.orEmpty().firstOrNull { it.id == detail.siteId }) { alertId = null }
                tab == Tab.MONITOR -> MonitorScreen(sites, alerts.orEmpty())
                tab == Tab.ALERTS -> AlertsScreen(alerts) { alertId = it }
                tab == Tab.NEWS -> NewsScreen()
                tab == Tab.LEARN -> EducationScreen()
                else -> AdminScreen(sites.orEmpty(), alerts.orEmpty())
            }
        }
    }
}
