package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.data.local.TablePresetEntity
import com.example.ui.components.UpdatePromptDialog
import com.example.ui.components.UpdateSettingsDialog
import com.example.ui.screens.HostSetupScreen
import com.example.ui.screens.JoinLanScreen
import com.example.ui.screens.LobbyScreen
import com.example.ui.screens.SessionHistoryScreen
import com.example.ui.screens.TableSessionScreen
import com.example.ui.theme.FeltStackTheme
import com.example.ui.viewmodel.TableSessionViewModel
import com.example.ui.viewmodel.UpdateViewModel

private const val ROUTE_LOBBY = "lobby"
private const val ROUTE_HOST_SETUP = "host_setup"
private const val ROUTE_PASS_AND_PLAY_SETUP = "pass_and_play_setup"
private const val ROUTE_JOIN_LAN = "join_lan"
private const val ROUTE_TABLE = "table"
private const val ROUTE_HISTORY = "history"

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            FeltStackTheme {
                FeltStackApp()
            }
        }
    }
}

@Composable
fun FeltStackApp(
    viewModel: TableSessionViewModel = viewModel(),
    updateViewModel: UpdateViewModel = viewModel()
) {
    val navController = rememberNavController()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val updateUiState by updateViewModel.uiState.collectAsStateWithLifecycle()
    val presets by viewModel.presets.collectAsStateWithLifecycle()
    val history by viewModel.sessionHistory.collectAsStateWithLifecycle()
    val discoveredTables by viewModel.discoveredTables.collectAsStateWithLifecycle()

    var selectedPresetForSetup by remember { mutableStateOf<TablePresetEntity?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(uiState.bannerMessage) {
        val msg = uiState.bannerMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.consumeBannerMessage()
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        NavHost(
            navController = navController,
            startDestination = ROUTE_LOBBY
        ) {
            composable(ROUTE_LOBBY) {
                LobbyScreen(
                    presets = presets,
                    historyCount = history.size,
                    lastJoinedTarget = uiState.lastJoinedTarget,
                    updateStatus = updateUiState.status,
                    onOpenUpdateSettings = { updateViewModel.openSettingsDialog() },
                    onDownloadUpdate = { updateViewModel.downloadAndInstall(it) },
                    onOpenHostSetup = { preset ->
                        selectedPresetForSetup = preset
                        navController.navigate(ROUTE_HOST_SETUP)
                    },
                    onOpenJoinLan = {
                        navController.navigate(ROUTE_JOIN_LAN)
                    },
                    onOpenPassAndPlaySetup = { preset ->
                        selectedPresetForSetup = preset
                        navController.navigate(ROUTE_PASS_AND_PLAY_SETUP)
                    },
                    onOpenHistory = {
                        navController.navigate(ROUTE_HISTORY)
                    },
                    onReconnectLast = {
                        viewModel.reconnectLastSession()
                        navController.navigate(ROUTE_TABLE)
                    },
                    onDeletePreset = { viewModel.deletePreset(it) }
                )
            }

            composable(ROUTE_HOST_SETUP) {
                HostSetupScreen(
                    initialPreset = selectedPresetForSetup,
                    defaultHostName = uiState.savedPlayerName,
                    isPassAndPlayOnly = false,
                    onBack = { navController.popBackStack() },
                    onStartHostTable = { config, hostName, hostPlays, viewMode, savePreset ->
                        viewModel.createLanHostedTable(
                            config = config,
                            hostName = hostName,
                            hostParticipates = hostPlays,
                            initialViewMode = viewMode,
                            saveAsPreset = savePreset
                        )
                        navController.navigate(ROUTE_TABLE) {
                            popUpTo(ROUTE_LOBBY)
                        }
                    },
                    onStartSingleTablet = { _, _, _ -> }
                )
            }

            composable(ROUTE_PASS_AND_PLAY_SETUP) {
                HostSetupScreen(
                    initialPreset = selectedPresetForSetup,
                    defaultHostName = uiState.savedPlayerName,
                    isPassAndPlayOnly = true,
                    onBack = { navController.popBackStack() },
                    onStartHostTable = { _, _, _, _, _ -> },
                    onStartSingleTablet = { config, names, savePreset ->
                        viewModel.createSingleTabletSession(
                            config = config,
                            playerNames = names,
                            saveAsPreset = savePreset
                        )
                        navController.navigate(ROUTE_TABLE) {
                            popUpTo(ROUTE_LOBBY)
                        }
                    }
                )
            }

            composable(ROUTE_JOIN_LAN) {
                JoinLanScreen(
                    discoveredTables = discoveredTables,
                    defaultPlayerName = uiState.savedPlayerName,
                    onStartDiscovery = { viewModel.startLanDiscovery() },
                    onStopDiscovery = { viewModel.stopLanDiscovery() },
                    onBack = { navController.popBackStack() },
                    onJoinTable = { ip, port, pin, playerName, viewMode ->
                        viewModel.joinLanTable(
                            hostIp = ip,
                            port = port,
                            pin = pin,
                            playerName = playerName,
                            viewMode = viewMode
                        )
                        navController.navigate(ROUTE_TABLE) {
                            popUpTo(ROUTE_LOBBY)
                        }
                    }
                )
            }

            composable(ROUTE_TABLE) {
                TableSessionScreen(
                    uiState = uiState,
                    onSetViewMode = { viewModel.setViewMode(it) },
                    onSelectPassAndPlayPlayer = { viewModel.selectPassAndPlayPlayer(it) },
                    onPokerAction = { action, amount -> viewModel.submitPokerAction(action, amount) },
                    onFreeAction = { action, amount, target -> viewModel.submitFreeAction(action, amount, target) },
                    onRequestRebuy = { viewModel.requestRebuy(it) },
                    onResolveRebuy = { reqId, approve -> viewModel.resolveRebuy(reqId, approve) },
                    onStartNewHand = { viewModel.startNewHand() },
                    onAdvanceRound = { viewModel.advanceRoundManually() },
                    onAwardPot = { potId, winners -> viewModel.awardPot(potId, winners) },
                    onSwitchGameMode = { viewModel.switchGameMode(it) },
                    onAddLocalPlayer = { name, stack -> viewModel.addLocalPlayer(name, stack) },
                    onRemovePlayer = { viewModel.removePlayer(it) },
                    onAdjustStack = { id, stack, reason -> viewModel.adjustPlayerStack(id, stack, reason) },
                    onUpdateBlinds = { sb, bb, ante -> viewModel.updateBlinds(sb, bb, ante) },
                    onUndo = { viewModel.undoLastAction() },
                    onLeaveOrFinish = {
                        viewModel.finishAndArchiveSession()
                        navController.popBackStack(ROUTE_LOBBY, inclusive = false)
                    }
                )
            }

            composable(ROUTE_HISTORY) {
                SessionHistoryScreen(
                    history = history,
                    onDeleteEntry = { viewModel.deleteHistoryEntry(it) },
                    onBack = { navController.popBackStack() }
                )
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 12.dp)
        )
    }

    if (updateUiState.showPromptDialog) {
        UpdatePromptDialog(
            status = updateUiState.status,
            onDownloadAndInstall = { updateViewModel.downloadAndInstall(it) },
            onRetryInstall = { release, file -> updateViewModel.retryInstall(release, file) },
            onOpenPermissionSettings = { updateViewModel.openInstallPermissionSettings() },
            onOpenInBrowser = { updateViewModel.openReleaseInBrowser(it) },
            onDismiss = { updateViewModel.dismissPromptDialog() }
        )
    }

    if (updateUiState.showSettingsDialog) {
        UpdateSettingsDialog(
            uiState = updateUiState,
            onSelectFrequency = { updateViewModel.setFrequency(it) },
            onSaveGithubRepo = { updateViewModel.saveGithubRepo(it) },
            onCheckNow = { updateViewModel.checkForUpdates(manual = true) },
            onDownloadAndInstall = {
                updateViewModel.closeSettingsDialog()
                updateViewModel.downloadAndInstall(it)
            },
            onOpenInBrowser = { updateViewModel.openReleaseInBrowser(it) },
            onDismiss = { updateViewModel.closeSettingsDialog() }
        )
    }
}
