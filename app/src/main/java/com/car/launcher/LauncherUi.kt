package com.car.launcher

import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val Bg = Color(0xFF0B0F14)
private val CardBg = Color(0xFF151C24)
private val Accent = Color(0xFF4FC3F7)
private val TextDim = Color(0xFF8FA3B5)

@Composable
fun LauncherApp(vm: LauncherViewModel) {
    MaterialTheme(colorScheme = darkColorScheme(primary = Accent, background = Bg, surface = CardBg)) {
        var showDrawer by remember { mutableStateOf(false) }
        val ctx = LocalContext.current
        BackHandler(enabled = showDrawer) { showDrawer = false }

        Row(Modifier.fillMaxSize().background(Bg)) {
            Dock(
                onHome = { showDrawer = false },
                onApps = { showDrawer = !showDrawer },
                onSettings = {
                    ctx.startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                },
            )
            Box(Modifier.weight(1f).fillMaxHeight()) {
                if (showDrawer) AppDrawer(vm, onLaunched = { showDrawer = false }) else HomeCards(vm)
            }
        }
    }
}

// ---------- Dock (thanh trái) ----------

@Composable
private fun Dock(onHome: () -> Unit, onApps: () -> Unit, onSettings: () -> Unit) {
    Column(
        Modifier.fillMaxHeight().width(112.dp).background(Color(0xFF0E141A)).padding(vertical = 24.dp),
        verticalArrangement = Arrangement.SpaceEvenly,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        DockButton(Icons.Filled.Home, onHome)
        DockButton(Icons.Filled.Apps, onApps)
        DockButton(Icons.Filled.Settings, onSettings)
    }
}

@Composable
private fun DockButton(icon: ImageVector, onClick: () -> Unit) {
    Box(
        Modifier.size(80.dp).clip(RoundedCornerShape(24.dp)).background(CardBg).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, null, tint = Color.White, modifier = Modifier.size(40.dp)) }
}

// ---------- Màn hình chính dạng card ----------

@Composable
private fun HomeCards(vm: LauncherViewModel) {
    val apps by vm.apps.collectAsStateWithLifecycle()
    // Bản đồ ưu tiên Vietmap Live, nếu chưa cài thì dùng Google Maps
    val navApp = remember(apps) {
        apps.firstOrNull { it.label.contains("vietmap", true) || it.packageName.contains("vietmap", true) }
            ?: apps.firstOrNull { it.packageName == "com.google.android.apps.maps" }
    }
    Row(
        Modifier.fillMaxSize().padding(24.dp),
        horizontalArrangement = Arrangement.spacedBy(24.dp),
    ) {
        MapCard(navApp, onClick = { navApp?.let { vm.launch(it.packageName) } }, modifier = Modifier.weight(1.2f).fillMaxHeight())
        Column(Modifier.weight(1.6f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(24.dp)) {
            Row(Modifier.weight(1.3f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                MusicCard(vm, Modifier.weight(1f).fillMaxHeight())
                ClockCard(Modifier.weight(1f).fillMaxHeight())
            }
            ShortcutsCard(vm, Modifier.weight(0.8f).fillMaxWidth())
        }
    }
}

@Composable
private fun MapCard(nav: AppInfo?, onClick: () -> Unit, modifier: Modifier) {
    CardBox(modifier.clickable(enabled = nav != null, onClick = onClick)) {
        if (nav == null) {
            Text(stringResource(R.string.map_not_found), fontSize = 24.sp, color = TextDim, modifier = Modifier.align(Alignment.Center))
        } else {
            Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                Image(nav.icon, nav.label, Modifier.size(160.dp))
                Spacer(Modifier.height(16.dp))
                Text(nav.label, fontSize = 36.sp, color = Color.White)
                Text(stringResource(R.string.map_tap), fontSize = 22.sp, color = TextDim)
            }
        }
    }
}

@Composable
private fun CardBox(modifier: Modifier, content: @Composable BoxScope.() -> Unit) {
    Box(
        modifier.clip(RoundedCornerShape(32.dp))
            .background(Brush.linearGradient(listOf(CardBg, Color(0xFF1B2530))))
            .padding(24.dp),
        content = content,
    )
}

@Composable
private fun ClockCard(modifier: Modifier) {
    var now by remember { mutableStateOf(Date()) }
    LaunchedEffect(Unit) { while (true) { now = Date(); delay(1000) } }
    val time = remember(now) { SimpleDateFormat("HH:mm", Locale.getDefault()).format(now) }
    val date = remember(now) { SimpleDateFormat("EEEE, dd/MM/yyyy", Locale.getDefault()).format(now) }
    CardBox(modifier) {
        Column(Modifier.align(Alignment.CenterStart)) {
            Text(time, fontSize = 88.sp, color = Color.White)
            Text(date, fontSize = 22.sp, color = TextDim)
        }
    }
}

@Composable
private fun MusicCard(vm: LauncherViewModel, modifier: Modifier) {
    val ui by vm.media.state.collectAsStateWithLifecycle()
    val ctx = LocalContext.current
    CardBox(modifier) {
        when {
            !ui.hasAccess -> Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(stringResource(R.string.music_need_access), fontSize = 24.sp, color = Color.White)
                Spacer(Modifier.height(16.dp))
                Button(onClick = {
                    ctx.startActivity(
                        Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    )
                }) { Text(stringResource(R.string.open_settings), fontSize = 20.sp) }
            }

            !ui.active -> Text(stringResource(R.string.music_none), fontSize = 26.sp, color = TextDim, modifier = Modifier.align(Alignment.Center))

            else -> Column(
                Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(Modifier.weight(1f).aspectRatio(1f).clip(RoundedCornerShape(24.dp)).background(Bg)) {
                    ui.art?.let {
                        Image(it.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                    } ?: Icon(Icons.Filled.MusicNote, null, tint = TextDim, modifier = Modifier.align(Alignment.Center).size(80.dp))
                }
                Spacer(Modifier.height(12.dp))
                Text(ui.title ?: stringResource(R.string.music_unknown), fontSize = 28.sp, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(ui.artist.orEmpty(), fontSize = 20.sp, color = TextDim, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(32.dp), verticalAlignment = Alignment.CenterVertically) {
                    MediaButton(Icons.Filled.SkipPrevious, 72.dp) { vm.media.previous() }
                    MediaButton(if (ui.playing) Icons.Filled.Pause else Icons.Filled.PlayArrow, 88.dp, filled = true) { vm.media.playPause() }
                    MediaButton(Icons.Filled.SkipNext, 72.dp) { vm.media.next() }
                }
            }
        }
    }
}

@Composable
private fun MediaButton(icon: ImageVector, size: androidx.compose.ui.unit.Dp, filled: Boolean = false, onClick: () -> Unit) {
    Box(
        Modifier.size(size).clip(CircleShape).background(if (filled) Accent else Color(0xFF26323F)).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, null, tint = if (filled) Color.Black else Color.White, modifier = Modifier.size(size * 0.55f)) }
}

@Composable
private fun ShortcutsCard(vm: LauncherViewModel, modifier: Modifier) {
    val apps by vm.apps.collectAsStateWithLifecycle()
    val pinned by vm.pinned.collectAsStateWithLifecycle()
    // Chưa ghim gì thì mặc định hiện YouTube và Google Maps (nếu có)
    val items = remember(apps, pinned) {
        if (pinned.isNotEmpty()) pinned.mapNotNull { p -> apps.firstOrNull { it.packageName == p } }
        else listOfNotNull(
            apps.firstOrNull { it.packageName == "com.google.android.youtube" },
            apps.firstOrNull { it.packageName == "com.google.android.apps.maps" },
        )
    }
    CardBox(modifier) {
        if (items.isEmpty()) {
            Text(
                stringResource(R.string.pin_hint),
                fontSize = 22.sp, color = TextDim, modifier = Modifier.align(Alignment.Center),
            )
        } else {
            Row(
                Modifier.align(Alignment.Center),
                horizontalArrangement = Arrangement.spacedBy(24.dp),
            ) {
                SplitButton(apps, vm)
                items.take(3).forEach { app -> AppTile(app, onClick = { vm.launch(app.packageName) }) }
            }
        }
    }
}

/** Nút "2 cửa sổ": bản đồ (Vietmap, nếu không có thì Google Maps) bên trái, YouTube bên phải. */
@Composable
private fun SplitButton(apps: List<AppInfo>, vm: LauncherViewModel) {
    val ctx = LocalContext.current
    val nav = apps.firstOrNull { it.label.contains("vietmap", true) || it.packageName.contains("vietmap", true) }
        ?: apps.firstOrNull { it.packageName == "com.google.android.apps.maps" }
    val yt = apps.firstOrNull { it.packageName == "com.google.android.youtube" }
    Column(
        Modifier.clip(RoundedCornerShape(20.dp)).clickable {
            val err = if (nav == null || yt == null) ctx.getString(R.string.split_need_apps)
            else vm.startSplit(nav.packageName, yt.packageName)
            err?.let { android.widget.Toast.makeText(ctx, it, android.widget.Toast.LENGTH_LONG).show() }
        }.padding(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.size(84.dp).clip(CircleShape).background(Accent), contentAlignment = Alignment.Center) {
            Icon(Icons.Filled.VerticalSplit, null, tint = Color.Black, modifier = Modifier.size(44.dp))
        }
        Spacer(Modifier.height(6.dp))
        Text(stringResource(R.string.split_label), fontSize = 18.sp, color = Color.White, maxLines = 1)
    }
}

// ---------- Danh sách app ----------

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AppTile(app: AppInfo, pinned: Boolean = false, onLongClick: (() -> Unit)? = null, onClick: () -> Unit) {
    Column(
        Modifier.clip(RoundedCornerShape(20.dp))
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box {
            Image(app.icon, app.label, Modifier.size(84.dp))
            if (pinned) Icon(Icons.Filled.PushPin, null, tint = Accent, modifier = Modifier.align(Alignment.TopEnd).size(24.dp))
        }
        Spacer(Modifier.height(6.dp))
        Text(app.label, fontSize = 18.sp, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun AppDrawer(vm: LauncherViewModel, onLaunched: () -> Unit) {
    val apps by vm.apps.collectAsStateWithLifecycle()
    val pinned by vm.pinned.collectAsStateWithLifecycle()
    LazyVerticalGrid(
        columns = GridCells.Adaptive(130.dp),
        contentPadding = PaddingValues(24.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        items(apps, key = { it.packageName }) { app ->
            AppTile(
                app,
                pinned = app.packageName in pinned,
                onLongClick = { vm.togglePin(app.packageName) },
                onClick = { vm.launch(app.packageName); onLaunched() },
            )
        }
    }
}
