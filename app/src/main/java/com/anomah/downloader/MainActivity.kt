package com.anomah.downloader

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.anomah.downloader.data.EngineInitState
import com.anomah.downloader.ui.screens.DownloadScreen
import com.anomah.downloader.ui.screens.EngineScreen
import com.anomah.downloader.ui.screens.LibraryScreen
import com.anomah.downloader.ui.theme.AccentMutedBg
import com.anomah.downloader.ui.theme.AnomahTheme
import com.anomah.downloader.ui.theme.BgPrimary
import com.anomah.downloader.ui.theme.BorderSubtle
import com.anomah.downloader.ui.theme.NavBarBg
import com.anomah.downloader.ui.theme.SurfaceCard
import com.anomah.downloader.ui.theme.TextMuted
import com.anomah.downloader.ui.theme.TextPrimary
import com.anomah.downloader.ui.theme.TextSecondary

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        requestNeededPermissions()
        handlePrefillIntent(intent)

        setContent {
            AnomahTheme {
                AnomahDownloaderApp(viewModel = viewModel)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handlePrefillIntent(intent)
    }

    override fun onResume() {
        super.onResume()
        viewModel.syncBubbleState()
    }

    private fun handlePrefillIntent(intent: Intent?) {
        val url = intent?.getStringExtra(EXTRA_PREFILL_URL)
        if (!url.isNullOrBlank()) {
            viewModel.acceptSharedUrl(url)
        }
    }

    private fun requestNeededPermissions() {
        val toRequest = mutableListOf<String>()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED
            ) {
                toRequest.add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.P) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.WRITE_EXTERNAL_STORAGE)
                != PackageManager.PERMISSION_GRANTED
            ) {
                toRequest.add(Manifest.permission.WRITE_EXTERNAL_STORAGE)
            }
        }
        if (toRequest.isNotEmpty()) {
            permissionLauncher.launch(toRequest.toTypedArray())
        }
    }

    companion object {
        const val EXTRA_PREFILL_URL = "extra_prefill_url"
    }
}

@Composable
private fun AnomahDownloaderApp(viewModel: MainViewModel) {
    val state by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    var selectedTab by remember { mutableIntStateOf(0) }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = BgPrimary,
        topBar = {
            Column {
                MinimalHeader(
                    initState = state.engineInitState,
                    onTapEngine = { selectedTab = 2 }
                )
                HorizontalDivider(color = BorderSubtle.copy(alpha = 0.6f), thickness = 1.dp)
            }
        },
        bottomBar = {
            Column {
                HorizontalDivider(color = BorderSubtle.copy(alpha = 0.6f), thickness = 1.dp)
                NavigationBar(
                    containerColor = NavBarBg,
                    tonalElevation = 0.dp
                ) {
                    val navColors = NavigationBarItemDefaults.colors(
                        selectedIconColor = TextPrimary,
                        selectedTextColor = TextPrimary,
                        indicatorColor = AccentMutedBg,
                        unselectedIconColor = TextMuted,
                        unselectedTextColor = TextMuted
                    )

                    NavigationBarItem(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        icon = {
                            Icon(
                                if (selectedTab == 0) Icons.Rounded.Download else Icons.Outlined.Download,
                                contentDescription = "Download"
                            )
                        },
                        label = { Text("Download", fontSize = 11.sp, fontWeight = FontWeight.Medium) },
                        colors = navColors
                    )
                    NavigationBarItem(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        icon = {
                            Icon(
                                if (selectedTab == 1) Icons.Rounded.Folder else Icons.Outlined.Folder,
                                contentDescription = "Library"
                            )
                        },
                        label = { Text("Library", fontSize = 11.sp, fontWeight = FontWeight.Medium) },
                        colors = navColors
                    )
                    NavigationBarItem(
                        selected = selectedTab == 2,
                        onClick = { selectedTab = 2 },
                        icon = {
                            Icon(
                                if (selectedTab == 2) Icons.Rounded.Settings else Icons.Outlined.Settings,
                                contentDescription = "Engine"
                            )
                        },
                        label = { Text("Engine", fontSize = 11.sp, fontWeight = FontWeight.Medium) },
                        colors = navColors
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (selectedTab) {
                0 -> DownloadScreen(
                    state = state,
                    onUrlChange = viewModel::onUrlChange,
                    onClearUrl = viewModel::clearUrl,
                    onFetchInfo = viewModel::fetchVideoInfo,
                    onSelectFormat = viewModel::selectFormat,
                    onToggleEmbedThumbnail = viewModel::toggleEmbedThumbnail,
                    onStartDownload = viewModel::startDownload,
                    onCancelDownload = viewModel::cancelActiveDownload,
                    onDismissBanner = viewModel::dismissDownloadBanner,
                    onOpenEngineTab = { selectedTab = 2 },
                    onOpenMedia = { viewModel.openMedia(context, it) },
                    onShareMedia = { viewModel.shareMedia(context, it) },
                    onRetryInit = viewModel::initializeEngine
                )
                1 -> LibraryScreen(
                    records = state.history,
                    onOpenMedia = { viewModel.openMedia(context, it) },
                    onShareMedia = { viewModel.shareMedia(context, it) },
                    onDeleteRecord = { viewModel.deleteRecord(it) }
                )
                2 -> EngineScreen(
                    state = state,
                    onSelectChannel = viewModel::selectUpdateChannel,
                    onToggleAutoUpdate = viewModel::toggleAutoUpdate,
                    onToggleFloatingBubble = { enabled -> viewModel.setFloatingBubble(enabled, context) },
                    onUpdateNow = { viewModel.checkForEngineUpdate(silentIfUpToDate = false) },
                    onRetryInit = viewModel::initializeEngine
                )
            }
        }
    }
}

@Composable
private fun MinimalHeader(
    initState: EngineInitState,
    onTapEngine: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(BgPrimary)
            .statusBarsPadding()
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column {
            Text(
                text = "Anomah",
                color = TextPrimary,
                fontSize = 20.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = (-0.3).sp
            )
            Text(
                text = "Media Downloader",
                color = TextMuted,
                fontSize = 11.sp
            )
        }

        val label = when (initState) {
            is EngineInitState.Ready -> "Engine"
            EngineInitState.Initializing -> "Starting"
            is EngineInitState.Error -> "Retry"
        }

        Surface(
            color = SurfaceCard,
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, BorderSubtle),
            modifier = Modifier.clickable(onClick = onTapEngine)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    Icons.Rounded.Sync,
                    contentDescription = "Update yt-dlp",
                    tint = TextSecondary,
                    modifier = Modifier.size(13.dp)
                )
                Spacer(Modifier.width(5.dp))
                Text(
                    text = label,
                    color = TextSecondary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }
    }
}
