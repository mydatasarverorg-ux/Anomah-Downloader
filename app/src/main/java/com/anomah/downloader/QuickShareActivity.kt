package com.anomah.downloader

import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.anomah.downloader.data.AppPreferences
import com.anomah.downloader.data.DownloadFormat
import com.anomah.downloader.data.Formatters
import com.anomah.downloader.engine.DownloadService
import com.anomah.downloader.ui.theme.AccentMutedBg
import com.anomah.downloader.ui.theme.AccentPrimary
import com.anomah.downloader.ui.theme.AccentPrimaryText
import com.anomah.downloader.ui.theme.AnomahTheme
import com.anomah.downloader.ui.theme.BorderSubtle
import com.anomah.downloader.ui.theme.SurfaceCard
import com.anomah.downloader.ui.theme.SurfaceInput
import com.anomah.downloader.ui.theme.TextMuted
import com.anomah.downloader.ui.theme.TextPrimary
import com.anomah.downloader.ui.theme.TextSecondary

/**
 * Lightweight translucent popup activity launched when:
 *  - User taps Share -> Anomah Downloader from YouTube/Browser
 *  - User taps the Floating Bubble after copying a link
 * Reads clipboard safely while focused (compliant with Android 10–15 privacy rules)
 * and kicks off DownloadService directly in the background.
 */
class QuickShareActivity : ComponentActivity() {

    private val detectedUrlState = mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefs = AppPreferences(this)
        detectedUrlState.value = extractIncomingUrl(intent)

        setContent {
            AnomahTheme {
                QuickPopupContent(
                    url = detectedUrlState.value,
                    initialFormat = prefs.selectedFormat,
                    onStartDownload = { link, format ->
                        prefs.selectedFormat = format
                        DownloadService.start(
                            context = this,
                            url = link,
                            format = format,
                            embedThumbnail = prefs.embedThumbnail,
                            title = "Downloading media..."
                        )
                        Toast.makeText(
                            this,
                            "Downloading ${format.shortBadge} in background",
                            Toast.LENGTH_SHORT
                        ).show()
                        finish()
                    },
                    onOpenFullApp = { link ->
                        val open = Intent(this, MainActivity::class.java).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                            if (!link.isNullOrBlank()) {
                                putExtra(MainActivity.EXTRA_PREFILL_URL, link)
                            }
                        }
                        startActivity(open)
                        finish()
                    },
                    onDismiss = { finish() }
                )
            }
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        // Android 10+ allows clipboard read right when the popup gains window focus
        if (hasFocus && detectedUrlState.value.isNullOrBlank()) {
            val cb = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            val clipText = cb.primaryClip?.getItemAt(0)?.coerceToText(this)?.toString().orEmpty()
            val url = Formatters.extractFirstUrl(clipText)
            if (!url.isNullOrBlank()) {
                detectedUrlState.value = url
            }
        }
    }

    private fun extractIncomingUrl(intent: Intent?): String? {
        if (intent?.action == Intent.ACTION_SEND && intent.type == "text/plain") {
            val shared = intent.getStringExtra(Intent.EXTRA_TEXT).orEmpty()
            return Formatters.extractFirstUrl(shared)
        }
        return null
    }

    companion object {
        const val EXTRA_FROM_BUBBLE = "extra_from_bubble"
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun QuickPopupContent(
    url: String?,
    initialFormat: DownloadFormat,
    onStartDownload: (String, DownloadFormat) -> Unit,
    onOpenFullApp: (String?) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedFormat by remember { mutableStateOf(initialFormat) }
    val quickFormats = listOf(
        DownloadFormat.BEST,
        DownloadFormat.P720,
        DownloadFormat.P480,
        DownloadFormat.P360,
        DownloadFormat.MP3
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            )
            .padding(20.dp),
        contentAlignment = Alignment.BottomCenter
    ) {
        Card(
            colors = CardDefaults.cardColors(containerColor = SurfaceCard),
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.dp, BorderSubtle),
            modifier = Modifier
                .fillMaxWidth()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                )
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Quick Download",
                        color = TextPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    IconButton(onClick = onDismiss, modifier = Modifier.size(28.dp)) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close", tint = TextSecondary, modifier = Modifier.size(18.dp))
                    }
                }

                if (!url.isNullOrBlank()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(SurfaceInput, RoundedCornerShape(10.dp))
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        Text(
                            text = url,
                            color = TextSecondary,
                            fontSize = 12.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        quickFormats.forEach { fmt ->
                            val active = selectedFormat == fmt
                            FilterChip(
                                selected = active,
                                onClick = { selectedFormat = fmt },
                                label = { Text(fmt.shortBadge, fontSize = 12.sp) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = AccentPrimary,
                                    selectedLabelColor = AccentPrimaryText,
                                    containerColor = AccentMutedBg,
                                    labelColor = TextSecondary
                                ),
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = active,
                                    borderColor = BorderSubtle,
                                    selectedBorderColor = AccentPrimary
                                )
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(
                            onClick = { onOpenFullApp(url) },
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, BorderSubtle),
                            modifier = Modifier.height(44.dp)
                        ) {
                            Icon(Icons.Rounded.OpenInNew, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Open", color = TextPrimary, fontSize = 13.sp)
                        }
                        Button(
                            onClick = { onStartDownload(url, selectedFormat) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = AccentPrimary,
                                contentColor = AccentPrimaryText
                            ),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(44.dp)
                        ) {
                            Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Download ${selectedFormat.shortBadge}", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                        }
                    }
                } else {
                    Text(
                        text = "No link found in clipboard yet. Copy a video link first, then tap the floating button.",
                        color = TextMuted,
                        fontSize = 13.sp,
                        lineHeight = 18.sp
                    )
                    Button(
                        onClick = { onOpenFullApp(null) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = AccentMutedBg,
                            contentColor = TextPrimary
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Open Anomah Downloader")
                    }
                }
            }
        }
    }
}
