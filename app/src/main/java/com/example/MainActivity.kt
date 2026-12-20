package com.example

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ai.configureAppCheck
import com.example.ui.NegmViewModel
import com.example.ui.components.ConfirmActionDialog
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.HomeAssistantScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SystemPermissionsScreen
import com.example.ui.theme.NegmAITheme
import com.example.ui.theme.NegmCyan
import com.example.ui.theme.NegmObsidian
import com.example.ui.theme.NegmSapphire
import com.example.ui.theme.NegmTextMuted
import com.example.ui.theme.NegmTextPrimary
import com.example.ui.theme.NegmVoid

enum class NegmTab(
    val route: String,
    val labelAr: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
) {
    ASSISTANT("assistant", "المساعد", Icons.Rounded.Mic, Icons.Outlined.Mic),
    HISTORY("history", "السجل", Icons.Rounded.History, Icons.Outlined.History),
    SYSTEM("system", "النظام", Icons.Rounded.Shield, Icons.Outlined.Shield),
    SETTINGS("settings", "الإعدادات", Icons.Rounded.Settings, Icons.Outlined.Settings),
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Step 1: Configure Firebase App Check safely before UI / ViewModels (skips cleanly if google-services.json is absent).
        configureAppCheck(this, intent)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )

        setContent {
            NegmAITheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    NegmAppRoot()
                }
            }
        }
    }
}

@Composable
fun NegmAppRoot(viewModel: NegmViewModel = viewModel()) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val runtime by viewModel.runtimeState.collectAsStateWithLifecycle()
    val messages by viewModel.messages.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val permissions by viewModel.permissions.collectAsStateWithLifecycle()
    val audioLevel by viewModel.audioLevel.collectAsStateWithLifecycle()
    val partialTranscript by viewModel.partialTranscript.collectAsStateWithLifecycle()
    val availableVoices by viewModel.availableVoices.collectAsStateWithLifecycle()
    val isSpeaking by viewModel.isSpeaking.collectAsStateWithLifecycle()
    val isWakeServiceRunning by viewModel.isWakeServiceRunning.collectAsStateWithLifecycle()
    val wakeServiceStatus by viewModel.wakeServiceStatus.collectAsStateWithLifecycle()

    var currentTab by rememberSaveable { mutableStateOf(NegmTab.ASSISTANT) }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        viewModel.refreshPermissions()
        if (granted) {
            viewModel.onOrbClick()
        }
    }

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) {
        viewModel.refreshPermissions()
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshPermissions()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // BackHandler returns secondary tabs cleanly to the main Assistant tab.
    BackHandler(enabled = currentTab != NegmTab.ASSISTANT) {
        currentTab = NegmTab.ASSISTANT
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(NegmVoid),
    ) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            containerColor = NegmVoid,
            contentWindowInsets = WindowInsets.safeDrawing,
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = NegmObsidian,
                        tonalElevation = 0.dp,
                        modifier = Modifier.navigationBarsPadding(),
                    ) {
                        NegmTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.labelAr,
                                    )
                                },
                                label = { Text(tab.labelAr) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = NegmCyan,
                                    selectedTextColor = NegmCyan,
                                    indicatorColor = NegmSapphire.copy(alpha = 0.22f),
                                    unselectedIconColor = NegmTextMuted,
                                    unselectedTextColor = NegmTextMuted,
                                ),
                                modifier = Modifier.testTag("nav_tab_${tab.route}"),
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                if (useRail) {
                    NavigationRail(containerColor = NegmObsidian) {
                        NegmTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.labelAr,
                                    )
                                },
                                label = { Text(tab.labelAr) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = NegmCyan,
                                    selectedTextColor = NegmCyan,
                                    indicatorColor = NegmSapphire.copy(alpha = 0.22f),
                                    unselectedIconColor = NegmTextMuted,
                                    unselectedTextColor = NegmTextMuted,
                                ),
                                modifier = Modifier.testTag("rail_tab_${tab.route}"),
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f)) {
                    AnimatedContent(
                        targetState = currentTab,
                        label = "tab_content",
                    ) { tab ->
                        when (tab) {
                            NegmTab.ASSISTANT -> HomeAssistantScreen(
                                runtime = runtime,
                                settings = settings,
                                audioLevel = audioLevel,
                                partialTranscript = partialTranscript,
                                isSpeaking = isSpeaking,
                                isWakeServiceRunning = isWakeServiceRunning,
                                onOrbClick = {
                                    val hasMic = permissions.firstOrNull { it.key == "mic" }?.isGranted == true
                                    if (!hasMic) {
                                        micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                    } else {
                                        viewModel.onOrbClick()
                                    }
                                },
                                onSendCommand = { viewModel.submitCommand(it) },
                                onToggleWakeWord = {
                                    val hasMic = permissions.firstOrNull { it.key == "mic" }?.isGranted == true
                                    if (!hasMic && !isWakeServiceRunning) {
                                        micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                    } else {
                                        viewModel.toggleWakeWord(!isWakeServiceRunning)
                                    }
                                },
                                onStopSpeaking = { viewModel.stopSpeaking() },
                                onOpenOverlayPreview = {
                                    context.startActivity(
                                        Intent(context, AssistantOverlayActivity::class.java),
                                    )
                                },
                                onOpenSettingsTab = { currentTab = NegmTab.SETTINGS },
                            )

                            NegmTab.HISTORY -> HistoryScreen(
                                messages = messages,
                                onDeleteMessage = { viewModel.deleteMessage(it) },
                                onClearAll = { viewModel.clearHistory() },
                            )

                            NegmTab.SYSTEM -> SystemPermissionsScreen(
                                permissions = permissions,
                                isWakeServiceRunning = isWakeServiceRunning,
                                wakeServiceStatus = wakeServiceStatus,
                                onRequestMic = { micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO) },
                                onRequestNotif = {
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                        notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    } else {
                                        viewModel.openPermissionSetting("notif")
                                    }
                                },
                                onOpenSetting = { viewModel.openPermissionSetting(it) },
                                onRefresh = { viewModel.refreshPermissions() },
                            )

                            NegmTab.SETTINGS -> SettingsScreen(
                                settings = settings,
                                runtime = runtime,
                                availableVoices = availableVoices,
                                onSaveSettings = { viewModel.saveSettings(it) },
                                onTestPocketPal = { viewModel.testPocketPal(it) },
                                onTestVoice = { viewModel.testVoice() },
                            )
                        }
                    }
                }
            }
        }

        runtime.pendingConfirmation?.let { pending ->
            ConfirmActionDialog(
                confirmation = pending,
                onConfirm = { viewModel.confirmPendingAction() },
                onDismiss = { viewModel.cancelPendingAction() },
            )
        }
    }
}
