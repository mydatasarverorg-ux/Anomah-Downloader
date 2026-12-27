package com.anomah.downloader.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.anomah.downloader.BuildConfig
import com.anomah.downloader.MainUiState
import com.anomah.downloader.data.EngineInitState
import com.anomah.downloader.data.EngineUpdateChannel
import com.anomah.downloader.data.Formatters
import com.anomah.downloader.data.UpdateState
import com.anomah.downloader.ui.theme.AccentMutedBg
import com.anomah.downloader.ui.theme.AccentPrimary
import com.anomah.downloader.ui.theme.AccentPrimaryText
import com.anomah.downloader.ui.theme.BorderSubtle
import com.anomah.downloader.ui.theme.StatusError
import com.anomah.downloader.ui.theme.StatusErrorBg
import com.anomah.downloader.ui.theme.StatusInfo
import com.anomah.downloader.ui.theme.StatusSuccess
import com.anomah.downloader.ui.theme.StatusSuccessBg
import com.anomah.downloader.ui.theme.StatusWarn
import com.anomah.downloader.ui.theme.SurfaceCard
import com.anomah.downloader.ui.theme.SurfaceInput
import com.anomah.downloader.ui.theme.TextMuted
import com.anomah.downloader.ui.theme.TextPrimary
import com.anomah.downloader.ui.theme.TextSecondary

@Composable
fun EngineScreen(
    state: MainUiState,
    onSelectChannel: (EngineUpdateChannel) -> Unit,
    onToggleAutoUpdate: (Boolean) -> Unit,
    onToggleFloatingBubble: (Boolean) -> Unit,
    onUpdateNow: () -> Unit,
    onRetryInit: () -> Unit
) {
    val scrollState = rememberScrollState()
    val currentVersion = when (val init = state.engineInitState) {
        is EngineInitState.Ready -> init.ytDlpVersion
        EngineInitState.Initializing -> "Loading..."
        is EngineInitState.Error -> "Error"
    }
    val ffmpegOk = (state.engineInitState as? EngineInitState.Ready)?.ffmpegReady == true
    val isUpdating = state.updateState is UpdateState.Checking

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Floating Quick Button & Background Settings Card
        Card(
            colors = CardDefaults.cardColors(containerColor = SurfaceCard),
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, BorderSubtle),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Floating Button",
                            color = TextPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = "Keep a small bubble on screen. Copy a link, tap the bubble, and download directly in the background.",
                            color = TextSecondary,
                            fontSize = 12.sp,
                            lineHeight = 16.sp
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Switch(
                        checked = state.floatingBubbleEnabled,
                        onCheckedChange = onToggleFloatingBubble,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = AccentPrimaryText,
                            checkedTrackColor = AccentPrimary,
                            uncheckedThumbColor = TextMuted,
                            uncheckedTrackColor = SurfaceInput
                        )
                    )
                }
                Text(
                    text = "Tip: Share → Anomah Downloader also opens the same compact popup without leaving your app.",
                    color = TextMuted,
                    fontSize = 11.sp,
                    lineHeight = 15.sp
                )
            }
        }

        // yt-dlp Updater Card
        Card(
            colors = CardDefaults.cardColors(containerColor = SurfaceCard),
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, BorderSubtle),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "yt-dlp Engine",
                    color = TextPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    StatCell("VERSION", currentVersion, Modifier.weight(1f))
                    StatCell(
                        "LAST CHECKED",
                        if (state.lastUpdateCheckMs > 0L) {
                            Formatters.formatDateTime(state.lastUpdateCheckMs).substringBefore(',')
                        } else "Never",
                        Modifier.weight(1f)
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    EngineUpdateChannel.entries.forEach { ch ->
                        val selected = state.updateChannel == ch
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (selected) AccentMutedBg else SurfaceInput)
                                .border(
                                    1.dp,
                                    if (selected) TextSecondary else BorderSubtle,
                                    RoundedCornerShape(10.dp)
                                )
                                .clickable(enabled = !isUpdating) { onSelectChannel(ch) }
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = selected,
                                onClick = { if (!isUpdating) onSelectChannel(ch) },
                                colors = RadioButtonDefaults.colors(
                                    selectedColor = TextPrimary,
                                    unselectedColor = TextMuted
                                )
                            )
                            Spacer(Modifier.width(4.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(ch.label, color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                                Text(ch.description, color = TextMuted, fontSize = 11.sp)
                            }
                        }
                    }
                }

                Button(
                    onClick = onUpdateNow,
                    enabled = !isUpdating && !state.downloadState.isDownloading,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AccentPrimary,
                        contentColor = AccentPrimaryText,
                        disabledContainerColor = AccentMutedBg,
                        disabledContentColor = TextMuted
                    ),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(46.dp)
                ) {
                    if (isUpdating) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 1.8.dp,
                            color = TextPrimary
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Updating...", color = TextPrimary, fontWeight = FontWeight.Medium)
                    } else {
                        Icon(Icons.Outlined.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            "Update yt-dlp (${state.updateChannel.label})",
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp
                        )
                    }
                }

                val checking = state.updateState as? UpdateState.Checking
                AnimatedVisibility(visible = checking != null) {
                    checking?.let { chk ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(SurfaceInput)
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(chk.statusText, color = TextSecondary, fontSize = 12.sp)
                            if (chk.progress >= 0f) {
                                LinearProgressIndicator(
                                    progress = { chk.progress.coerceIn(0f, 1f) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(5.dp)
                                        .clip(RoundedCornerShape(3.dp)),
                                    color = AccentPrimary,
                                    trackColor = BorderSubtle
                                )
                            } else {
                                LinearProgressIndicator(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(5.dp)
                                        .clip(RoundedCornerShape(3.dp)),
                                    color = AccentPrimary,
                                    trackColor = BorderSubtle
                                )
                            }
                        }
                    }
                }

                AnimatedVisibility(visible = state.updateState !is UpdateState.Idle && state.updateState !is UpdateState.Checking) {
                    when (val upd = state.updateState) {
                        is UpdateState.Success -> StatusNotice(StatusSuccessBg, StatusSuccess, upd.message, false)
                        is UpdateState.UpToDate -> StatusNotice(SurfaceInput, StatusInfo, "Already up to date (${upd.version})", false)
                        is UpdateState.Failed -> StatusNotice(StatusErrorBg, StatusError, upd.message, true)
                        else -> Unit
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(SurfaceInput)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Weekly auto-update", color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                        Text("Check every 7 days on launch", color = TextMuted, fontSize = 11.sp)
                    }
                    Switch(
                        checked = state.autoUpdateEnabled,
                        onCheckedChange = onToggleAutoUpdate,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = AccentPrimaryText,
                            checkedTrackColor = AccentPrimary,
                            uncheckedThumbColor = TextMuted,
                            uncheckedTrackColor = SurfaceCard
                        )
                    )
                }
            }
        }

        // System Details Card
        Card(
            colors = CardDefaults.cardColors(containerColor = SurfaceCard),
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, BorderSubtle),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("System", color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                DetailRow(
                    "FFmpeg",
                    if (ffmpegOk) "Ready" else if (state.engineInitState is EngineInitState.Initializing) "Loading" else "Unavailable",
                    if (ffmpegOk) StatusSuccess else StatusWarn
                )
                DetailRow("Save folder", "Download/AnomahDownloader")
                DetailRow("403 auto-fallback", "Enabled (4 strategies)")
                DetailRow("Version", "Anomah Downloader v${BuildConfig.VERSION_NAME}")
                if (state.engineInitState is EngineInitState.Error) {
                    Spacer(Modifier.height(4.dp))
                    Button(
                        onClick = onRetryInit,
                        colors = ButtonDefaults.buttonColors(containerColor = StatusError, contentColor = Color.White),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Retry initialization")
                    }
                }
            }
        }

        Text(
            text = "Download only content you own or have permission to save. DRM-protected streams are not supported.",
            color = TextMuted,
            fontSize = 11.sp,
            lineHeight = 15.sp,
            modifier = Modifier.padding(horizontal = 4.dp)
        )
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun StatCell(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(SurfaceInput)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Text(label, color = TextMuted, fontSize = 9.sp, fontWeight = FontWeight.Medium)
        Text(value, color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun DetailRow(label: String, value: String, valueColor: Color = TextSecondary) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, color = TextMuted, fontSize = 12.sp)
        Text(value, color = valueColor, fontSize = 12.sp)
    }
}

@Composable
private fun StatusNotice(bg: Color, accent: Color, message: String, isError: Boolean) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(bg)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            if (isError) Icons.Outlined.ErrorOutline else Icons.Outlined.CheckCircle,
            contentDescription = null,
            tint = accent,
            modifier = Modifier.size(16.dp)
        )
        Spacer(Modifier.width(8.dp))
        Text(message, color = TextPrimary, fontSize = 12.sp, lineHeight = 16.sp)
    }
}
