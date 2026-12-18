package com.krishna.ksflix.ui.screens

import com.krishna.ksflix.ui.theme.liquidGlass
import com.krishna.ksflix.ui.theme.liquidGlassChip
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.Coil
import coil.annotation.ExperimentalCoilApi
import com.krishna.ksflix.BuildConfig
import com.krishna.ksflix.data.config.ApiConfigManager
import com.krishna.ksflix.data.local.CatalogCache
import com.krishna.ksflix.data.local.LocalDatabaseHelper
import com.krishna.ksflix.data.model.MediaItem
import com.krishna.ksflix.data.model.WatchHistoryEntry
import com.krishna.ksflix.ui.theme.UkBlack
import com.krishna.ksflix.ui.theme.UkBorder
import com.krishna.ksflix.ui.theme.UkRed
import com.krishna.ksflix.ui.theme.UkSurface
import com.krishna.ksflix.ui.theme.UkTextPrimary
import com.krishna.ksflix.ui.theme.UkTextSecondary
import com.krishna.ksflix.updater.AppUpdater
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

@OptIn(ExperimentalCoilApi::class)
@Composable
fun SettingsScreen(
    config: ApiConfigManager,
    cache: CatalogCache,
    db: LocalDatabaseHelper,
    updater: AppUpdater
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var defaultQuality by remember { mutableStateOf(config.defaultQuality) }
    var subSize by remember { mutableFloatStateOf(config.subtitleFontSizeSp) }
    var updateStatus by remember { mutableStateOf("Current version: v${BuildConfig.VERSION_NAME}") }
    var checkingUpdate by remember { mutableStateOf(false) }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        runCatching {
            val wlArr = JSONArray()
            db.getWatchlist().forEach { w ->
                wlArr.put(
                    JSONObject()
                        .put("subjectId", w.subjectId)
                        .put("title", w.title)
                        .put("poster", w.poster)
                        .put("score", w.score)
                        .put("releaseYear", w.releaseYear)
                        .put("subjectType", w.subjectType)
                )
            }
            val histArr = JSONArray()
            db.getWatchHistory(200).forEach { h ->
                histArr.put(
                    JSONObject()
                        .put("subjectId", h.subjectId)
                        .put("title", h.title)
                        .put("poster", h.poster)
                        .put("subjectType", h.subjectType)
                        .put("season", h.season)
                        .put("episode", h.episode)
                        .put("positionMs", h.positionMs)
                        .put("durationMs", h.durationMs)
                        .put("updatedAt", h.updatedAt)
                )
            }
            val root = JSONObject()
                .put("app", "KSFlix")
                .put("version", BuildConfig.VERSION_NAME)
                .put("watchlist", wlArr)
                .put("history", histArr)

            context.contentResolver.openOutputStream(uri)?.use { os ->
                os.write(root.toString(2).toByteArray(Charsets.UTF_8))
                os.flush()
            }
            Toast.makeText(
                context,
                "Backed up ${wlArr.length()} watchlist & ${histArr.length()} history items",
                Toast.LENGTH_SHORT
            ).show()
        }.onFailure { e ->
            Toast.makeText(context, "Backup failed: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        runCatching {
            val raw = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }.orEmpty()
            val root = JSONObject(raw)
            var wlCount = 0
            var histCount = 0

            val wlArr = root.optJSONArray("watchlist")
            if (wlArr != null) {
                for (i in 0 until wlArr.length()) {
                    val o = wlArr.optJSONObject(i) ?: continue
                    val sid = o.optString("subjectId")
                    if (sid.isNotBlank() && !db.isInWatchlist(sid)) {
                        db.toggleWatchlist(
                            MediaItem(
                                subjectId = sid,
                                title = o.optString("title", "Untitled"),
                                poster = o.optString("poster", ""),
                                score = o.optString("score", "N/A"),
                                releaseYear = o.optString("releaseYear", ""),
                                subjectType = o.optInt("subjectType", 1)
                            )
                        )
                        wlCount++
                    }
                }
            }

            val histArr = root.optJSONArray("history")
            if (histArr != null) {
                for (i in 0 until histArr.length()) {
                    val o = histArr.optJSONObject(i) ?: continue
                    val sid = o.optString("subjectId")
                    if (sid.isNotBlank()) {
                        db.upsertHistory(
                            WatchHistoryEntry(
                                subjectId = sid,
                                title = o.optString("title", "Untitled"),
                                poster = o.optString("poster", ""),
                                subjectType = o.optInt("subjectType", 1),
                                season = o.optInt("season", 1),
                                episode = o.optInt("episode", 1),
                                positionMs = o.optLong("positionMs", 0L),
                                durationMs = o.optLong("durationMs", 0L),
                                updatedAt = o.optLong("updatedAt", System.currentTimeMillis())
                            )
                        )
                        histCount++
                    }
                }
            }

            Toast.makeText(
                context,
                "Restored $wlCount watchlist & $histCount history items",
                Toast.LENGTH_SHORT
            ).show()
        }.onFailure { e ->
            Toast.makeText(context, "Restore failed: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(UkBlack)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text("Settings", color = UkTextPrimary, fontSize = 22.sp, fontWeight = FontWeight.Black)

        SettingsCard("Default Streaming Quality") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("360p", "480p", "720p", "1080p").forEach { q ->
                    val selected = defaultQuality.equals(q, ignoreCase = true)
                    Text(
                        text = q,
                        color = if (selected) Color.White else UkTextSecondary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .liquidGlassChip(selected = selected, radius = 12.dp)
                            .clickable {
                                defaultQuality = q
                                config.defaultQuality = q
                            }
                            .padding(horizontal = 14.dp, vertical = 8.dp)
                    )
                }
            }
        }

        SettingsCard("Subtitle Font Size (${subSize.toInt()}sp)") {
            Slider(
                value = subSize,
                onValueChange = {
                    subSize = it
                    config.subtitleFontSizeSp = it
                },
                valueRange = 12f..30f,
                colors = SliderDefaults.colors(
                    thumbColor = UkRed,
                    activeTrackColor = UkRed,
                    inactiveTrackColor = UkBorder
                )
            )
        }

        SettingsCard("Backup & Restore Library") {
            Text(
                text = "Save or restore your Watchlist and Watch History as a JSON file.",
                color = UkTextSecondary,
                fontSize = 12.sp
            )
            Spacer(modifier = Modifier.height(10.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    modifier = Modifier.weight(1f).height(44.dp),
                    onClick = { exportLauncher.launch("ksflix_backup.json") },
                    colors = ButtonDefaults.buttonColors(containerColor = UkRed),
                    shape = RoundedCornerShape(14.dp)
                ) { Text("Export JSON", fontWeight = FontWeight.Bold) }

                Button(
                    modifier = Modifier.weight(1f).height(44.dp),
                    onClick = { importLauncher.launch(arrayOf("application/json", "*/*")) },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1F1F1F)),
                    shape = RoundedCornerShape(14.dp)
                ) { Text("Restore JSON", color = Color.White) }
            }
        }

        SettingsCard("Storage & App Updates") {
            Text(updateStatus, color = UkTextSecondary, fontSize = 12.sp)
            Spacer(modifier = Modifier.height(10.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    modifier = Modifier.weight(1f).height(44.dp),
                    enabled = !checkingUpdate,
                    onClick = {
                        scope.launch {
                            checkingUpdate = true
                            updateStatus = "Checking for updates..."
                            updater.checkForUpdate().onSuccess { info ->
                                if (info.isUpdateAvailable) {
                                    updateStatus = "Downloading v${info.versionName}..."
                                    updater.downloadUpdateApk(info.apkUrl) { pct ->
                                        updateStatus = "Downloading v${info.versionName}: $pct%"
                                    }.onSuccess { file ->
                                        updateStatus = "Ready to install v${info.versionName}"
                                        updater.installApk(file)
                                    }.onFailure { e ->
                                        updateStatus = "Download failed: ${e.message}"
                                    }
                                } else {
                                    updateStatus = "You are on the latest version (v${BuildConfig.VERSION_NAME})"
                                }
                            }.onFailure { e ->
                                updateStatus = "Update check failed: ${e.message}"
                            }
                            checkingUpdate = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = UkRed),
                    shape = RoundedCornerShape(14.dp)
                ) { Text("Check Updates", fontWeight = FontWeight.Bold) }

                Button(
                    modifier = Modifier.weight(1f).height(44.dp),
                    onClick = {
                        runCatching {
                            Coil.imageLoader(context).memoryCache?.clear()
                            Coil.imageLoader(context).diskCache?.clear()
                            cache.clear()
                            context.cacheDir.deleteRecursively()
                        }
                        Toast.makeText(context, "Cache cleared", Toast.LENGTH_SHORT).show()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1F1F1F)),
                    shape = RoundedCornerShape(14.dp)
                ) { Text("Clear Cache", color = Color.White) }
            }
        }

        // Founder & Developer Card (KrishnaS)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(
                    Brush.linearGradient(
                        colors = listOf(Color(0xFF4A080C), Color(0xFF190608))
                    )
                )
                .border(1.dp, Color(0x66E50914), RoundedCornerShape(20.dp))
                .padding(16.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(CircleShape)
                        .background(Color(0x33E50914))
                        .border(1.5.dp, Color(0x99E50914), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Code,
                        contentDescription = "Developer",
                        tint = UkRed,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Spacer(modifier = Modifier.width(14.dp))
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "KrishnaS",
                            color = Color.White,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Black
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Icon(
                            imageVector = Icons.Rounded.Verified,
                            contentDescription = "Verified",
                            tint = UkRed,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Founder & Developer · KSFlix",
                        color = Color(0xFFC9B3B5),
                        fontSize = 12.5.sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0x88140809))
                        .border(1.dp, Color(0x33FFFFFF), RoundedCornerShape(14.dp))
                        .clickable {
                            runCatching {
                                context.startActivity(
                                    Intent(Intent.ACTION_VIEW, Uri.parse("https://ksflix4u.blogspot.com"))
                                )
                            }
                        }
                        .padding(vertical = 11.dp, horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Language,
                        contentDescription = "Website",
                        tint = UkRed,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "ksflix4u",
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0x88140809))
                        .border(1.dp, Color(0x33FFFFFF), RoundedCornerShape(14.dp))
                        .clickable {
                            runCatching {
                                context.startActivity(
                                    Intent(
                                        Intent.ACTION_VIEW,
                                        Uri.parse("https://github.com/newcontents43-create/ksflix-app/releases/latest/download/KSFlix.apk")
                                    )
                                )
                            }
                        }
                        .padding(vertical = 11.dp, horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Send,
                        contentDescription = "Latest APK",
                        tint = UkRed,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Latest APK",
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsCard(title: String, content: @Composable () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .liquidGlass(radius = 20.dp)
            .padding(14.dp)
    ) {
        Text(title, color = UkTextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.height(10.dp))
        content()
    }
}
