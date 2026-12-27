package com.anomah.downloader.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.anomah.downloader.MainUiState
import com.anomah.downloader.data.DownloadFormat
import com.anomah.downloader.data.DownloadRecord
import com.anomah.downloader.data.EngineInitState
import com.anomah.downloader.data.Formatters
import com.anomah.downloader.data.UpdateState
import com.anomah.downloader.ui.components.RemoteThumbnail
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DownloadScreen(
    state: MainUiState,
    onUrlChange: (String) -> Unit,
    onClearUrl: () -> Unit,
    onFetchInfo: () -> Unit,
    onSelectFormat: (DownloadFormat) -> Unit,
    onToggleEmbedThumbnail: (Boolean) -> Unit,
    onStartDownload: () -> Unit,
    onCancelDownload: () -> Unit,
    onDismissBanner: () -> Unit,
    onOpenEngineTab: () -> Unit,
    onOpenMedia: (DownloadRecord) -> Unit,
    onShareMedia: (DownloadRecord) -> Unit,
    onRetryInit: () -> Unit
) {
    val clipboard = LocalClipboardManager.current
    val scrollState = rememberScrollState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        EngineStatusRow(
            initState = state.engineInitState,
            updateState = state.updateState,
            onClick = onOpenEngineTab,
            onRetry = onRetryInit
        )

        // Link Input Card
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
                    text = "Media Link",
                    color = TextPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium
                )

                OutlinedTextField(
                    value = state.urlInput,
                    onValueChange = onUrlChange,
                    placeholder = {
                        Text(
                            "Paste URL or share from browser",
                            color = TextMuted,
                            fontSize = 13.sp
                        )
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    trailingIcon = {
                        if (state.urlInput.isNotEmpty()) {
                            IconButton(onClick = onClearUrl) {
                                Icon(Icons.Outlined.Clear, contentDescription = "Clear", tint = TextMuted, modifier = Modifier.size(18.dp))
                            }
                        }
                    },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = TextSecondary,
                        unfocusedBorderColor = BorderSubtle,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary,
                        cursorColor = TextPrimary,
                        focusedContainerColor = SurfaceInput,
                        unfocusedContainerColor = SurfaceInput
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            val clip = clipboard.getText()?.text.orEmpty()
                            val extracted = Formatters.extractFirstUrl(clip) ?: clip.trim()
                            if (extracted.isNotBlank()) onUrlChange(extracted)
                        },
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, BorderSubtle),
                        modifier = Modifier
                            .weight(1f)
                            .height(42.dp)
                    ) {
                        Icon(Icons.Outlined.ContentPaste, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Paste", color = TextPrimary, fontSize = 13.sp)
                    }

                    OutlinedButton(
                        onClick = onFetchInfo,
                        enabled = !state.isFetchingInfo && state.urlInput.isNotBlank(),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, BorderSubtle),
                        modifier = Modifier
                            .weight(1f)
                            .height(42.dp)
                    ) {
                        if (state.isFetchingInfo) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(14.dp),
                                strokeWidth = 1.8.dp,
                                color = TextSecondary
                            )
                        } else {
                            Icon(Icons.Outlined.Search, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(16.dp))
                        }
                        Spacer(Modifier.width(6.dp))
                        Text(
                            if (state.isFetchingInfo) "Checking" else "Preview",
                            color = TextPrimary,
                            fontSize = 13.sp
                        )
                    }
                }

                AnimatedVisibility(visible = state.infoError != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(StatusErrorBg)
                            .padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Outlined.ErrorOutline, contentDescription = null, tint = StatusError, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(state.infoError.orEmpty(), color = TextPrimary, fontSize = 12.sp, lineHeight = 16.sp)
                    }
                }
            }
        }

        // Video Preview Card
        AnimatedVisibility(visible = state.metadata != null) {
            state.metadata?.let { meta ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = SurfaceCard),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, BorderSubtle),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(width = 108.dp, height = 68.dp)
                                .clip(RoundedCornerShape(8.dp))
                        ) {
                            RemoteThumbnail(
                                url = meta.thumbnailUrl,
                                modifier = Modifier.fillMaxSize()
                            )
                            val dur = Formatters.formatDuration(meta.durationSeconds)
                            if (dur.isNotEmpty()) {
                                Surface(
                                    color = Color.Black.copy(alpha = 0.78f),
                                    shape = RoundedCornerShape(4.dp),
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .padding(4.dp)
                                ) {
                                    Text(
                                        text = dur,
                                        color = Color.White,
                                        fontSize = 10.sp,
                                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                    )
                                }
                            }
                        }

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(
                                text = meta.title,
                                color = TextPrimary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = meta.uploader,
                                color = TextSecondary,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = meta.extractor,
                                color = TextMuted,
                                fontSize = 11.sp
                            )
                        }
                    }
                }
            }
        }

        // Format Selection Card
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
                Text(
                    text = "Format",
                    color = TextPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium
                )

                Text("Video", color = TextMuted, fontSize = 11.sp)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    DownloadFormat.entries.filter { !it.isAudio }.forEach { fmt ->
                        val selected = state.selectedFormat == fmt
                        FilterChip(
                            selected = selected,
                            onClick = { onSelectFormat(fmt) },
                            label = {
                                Text(
                                    fmt.shortBadge,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                    fontSize = 12.sp
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = AccentPrimary,
                                selectedLabelColor = AccentPrimaryText,
                                containerColor = SurfaceInput,
                                labelColor = TextSecondary
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = selected,
                                borderColor = BorderSubtle,
                                selectedBorderColor = AccentPrimary
                            )
                        )
                    }
                }

                Text("Audio", color = TextMuted, fontSize = 11.sp)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    DownloadFormat.entries.filter { it.isAudio }.forEach { fmt ->
                        val selected = state.selectedFormat == fmt
                        FilterChip(
                            selected = selected,
                            onClick = { onSelectFormat(fmt) },
                            label = {
                                Text(
                                    fmt.label,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                    fontSize = 12.sp
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = AccentPrimary,
                                selectedLabelColor = AccentPrimaryText,
                                containerColor = SurfaceInput,
                                labelColor = TextSecondary
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = selected,
                                borderColor = BorderSubtle,
                                selectedBorderColor = AccentPrimary
                            )
                        )
                    }
                }

                AnimatedVisibility(visible = state.selectedFormat.isAudio) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Embed cover art", color = TextPrimary, fontSize = 13.sp)
                            Text("Save thumbnail inside audio file", color = TextMuted, fontSize = 11.sp)
                        }
                        Switch(
                            checked = state.embedThumbnail,
                            onCheckedChange = onToggleEmbedThumbnail,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = AccentPrimaryText,
                                checkedTrackColor = AccentPrimary,
                                uncheckedThumbColor = TextMuted,
                                uncheckedTrackColor = SurfaceInput
                            )
                        )
                    }
                }
            }
        }

        // Primary Download / Progress Section
        val dl = state.downloadState
        if (!dl.isDownloading) {
            Button(
                onClick = onStartDownload,
                enabled = state.urlInput.isNotBlank() && state.engineInitState is EngineInitState.Ready,
                colors = ButtonDefaults.buttonColors(
                    containerColor = AccentPrimary,
                    contentColor = AccentPrimaryText,
                    disabledContainerColor = AccentMutedBg,
                    disabledContentColor = TextMuted
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
            ) {
                Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Download ${state.selectedFormat.shortBadge}",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
            Text(
                text = "Runs in background. You can safely close the app after starting.",
                color = TextMuted,
                fontSize = 11.sp,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
        } else {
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
                                text = dl.title.ifBlank { "Downloading..." },
                                color = TextPrimary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = buildString {
                                    append("${dl.progress.toInt()}%")
                                    val eta = Formatters.formatEta(dl.etaSeconds)
                                    if (eta.isNotEmpty()) append(" · $eta")
                                    if (dl.formatBadge.isNotEmpty()) append(" · ${dl.formatBadge}")
                                },
                                color = TextSecondary,
                                fontSize = 12.sp
                            )
                        }
                        IconButton(onClick = onCancelDownload) {
                            Icon(Icons.Outlined.Close, contentDescription = "Cancel", tint = StatusError, modifier = Modifier.size(18.dp))
                        }
                    }

                    if (dl.progress > 0f) {
                        LinearProgressIndicator(
                            progress = { (dl.progress / 100f).coerceIn(0f, 1f) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp)),
                            color = AccentPrimary,
                            trackColor = SurfaceInput
                        )
                    } else {
                        LinearProgressIndicator(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp)),
                            color = AccentPrimary,
                            trackColor = SurfaceInput
                        )
                    }

                    if (dl.statusLine.isNotBlank()) {
                        Text(
                            text = dl.statusLine,
                            color = TextMuted,
                            fontSize = 11.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // Completed Card
        AnimatedVisibility(visible = dl.lastCompleted != null) {
            dl.lastCompleted?.let { record ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = StatusSuccessBg),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, StatusSuccess.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Outlined.CheckCircle, contentDescription = null, tint = StatusSuccess, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Column {
                                    Text(
                                        "Saved to Downloads/AnomahDownloader",
                                        color = StatusSuccess,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                    Text(
                                        record.fileName,
                                        color = TextPrimary,
                                        fontSize = 12.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            IconButton(onClick = onDismissBanner) {
                                Icon(Icons.Outlined.Close, contentDescription = "Dismiss", tint = TextMuted, modifier = Modifier.size(16.dp))
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = { onOpenMedia(record) },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = AccentPrimary,
                                    contentColor = AccentPrimaryText
                                ),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(40.dp)
                            ) {
                                Icon(Icons.Outlined.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Play", fontSize = 13.sp, fontWeight = FontWeight.Medium)
                            }
                            OutlinedButton(
                                onClick = { onShareMedia(record) },
                                border = BorderStroke(1.dp, BorderSubtle),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(40.dp)
                            ) {
                                Icon(Icons.Outlined.Share, contentDescription = null, tint = TextPrimary, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Share", color = TextPrimary, fontSize = 13.sp)
                            }
                        }
                    }
                }
            }
        }

        // Error Card
        AnimatedVisibility(visible = dl.errorMessage != null) {
            Card(
                colors = CardDefaults.cardColors(containerColor = StatusErrorBg),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, StatusError.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Outlined.ErrorOutline, contentDescription = null, tint = StatusError, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = dl.errorMessage.orEmpty(),
                        color = TextPrimary,
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = onDismissBanner) {
                        Icon(Icons.Outlined.Close, contentDescription = "Dismiss", tint = TextMuted, modifier = Modifier.size(16.dp))
                    }
                }
            }
        }

        Spacer(Modifier.height(10.dp))
    }
}

@Composable
private fun EngineStatusRow(
    initState: EngineInitState,
    updateState: UpdateState,
    onClick: () -> Unit,
    onRetry: () -> Unit
) {
    val dotColor: Color
    val text: String
    val trailing: String

    when {
        updateState is UpdateState.Checking -> {
            dotColor = StatusInfo
            text = updateState.statusText
            trailing = "Wait"
        }
        initState is EngineInitState.Initializing -> {
            dotColor = StatusWarn
            text = "Preparing yt-dlp engine..."
            trailing = ""
        }
        initState is EngineInitState.Ready -> {
            dotColor = StatusSuccess
            text = "yt-dlp ${initState.ytDlpVersion} · ${if (initState.ffmpegReady) "FFmpeg ready" else "No FFmpeg"}"
            trailing = "Update"
        }
        initState is EngineInitState.Error -> {
            dotColor = StatusError
            text = "Engine error: ${initState.message}"
            trailing = "Retry"
        }
        else -> {
            dotColor = TextMuted
            text = "Idle"
            trailing = ""
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(SurfaceCard)
            .border(1.dp, BorderSubtle, RoundedCornerShape(10.dp))
            .clickable {
                if (initState is EngineInitState.Error) onRetry() else onClick()
            }
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
            if (initState is EngineInitState.Initializing || updateState is UpdateState.Checking) {
                CircularProgressIndicator(
                    modifier = Modifier.size(12.dp),
                    strokeWidth = 1.6.dp,
                    color = dotColor
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(dotColor)
                )
            }
            Spacer(Modifier.width(10.dp))
            Text(
                text = text,
                color = TextSecondary,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (trailing.isNotEmpty()) {
            Spacer(Modifier.width(8.dp))
            Text(
                text = trailing,
                color = if (initState is EngineInitState.Error) StatusError else TextPrimary,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium
            )
        }
    }
}
