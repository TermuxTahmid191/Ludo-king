package com.example

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.data.OkHttpRemoteKeyConfigService
import com.example.data.SharedPreferencesLockRepository
import com.example.ui.AppOneScreen
import com.example.ui.AppTwoScreen
import com.example.ui.DashboardScreen
import com.example.ui.LockScreen
import com.example.ui.LockViewModel
import com.example.ui.theme.KeyGateTheme
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.VaultAmber
import kotlinx.coroutines.launch

object Routes {
    const val ROUTE_DASHBOARD = "dashboard"
    const val ROUTE_APP_ONE = "app_1"
    const val ROUTE_APP_TWO = "app_2"
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val repository = SharedPreferencesLockRepository(applicationContext)
        val configService = OkHttpRemoteKeyConfigService()

        setContent {
            KeyGateTheme {
                val viewModel: LockViewModel = viewModel(
                    factory = LockViewModel.provideFactory(repository, configService),
                )
                KeyGateApp(viewModel = viewModel)
            }
        }
    }
}

@Composable
fun KeyGateApp(
    viewModel: LockViewModel,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    val telegramErrorText = stringResource(R.string.error_telegram_open)

    val openTelegram: () -> Unit = {
        val intent = Intent(
            Intent.ACTION_VIEW,
            Uri.parse(OkHttpRemoteKeyConfigService.TELEGRAM_URL),
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            coroutineScope.launch {
                snackbarHostState.showSnackbar(telegramErrorText)
            }
        } catch (_: Exception) {
            coroutineScope.launch {
                snackbarHostState.showSnackbar(telegramErrorText)
            }
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = ObsidianBg,
        contentWindowInsets = androidx.compose.foundation.layout.WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(ObsidianBg),
        ) {
            when {
                uiState.isLoading -> {
                    LoadingGateScreen()
                }
                !uiState.isUnlocked -> {
                    LockScreen(
                        uiState = uiState,
                        onKeyChange = viewModel::onKeyInputChanged,
                        onUnlockClick = viewModel::onUnlockClicked,
                        onGetKeyClick = openTelegram,
                        onRefreshConfigClick = viewModel::refreshConfig,
                    )
                }
                else -> {
                    val navController = rememberNavController()
                    Crossfade(targetState = true, label = "unlocked_nav") { _ ->
                        NavHost(
                            navController = navController,
                            startDestination = Routes.ROUTE_DASHBOARD,
                        ) {
                            composable(Routes.ROUTE_DASHBOARD) {
                                DashboardScreen(
                                    uiState = uiState,
                                    onOpenAppOne = { navController.navigate(Routes.ROUTE_APP_ONE) },
                                    onOpenAppTwo = { navController.navigate(Routes.ROUTE_APP_TWO) },
                                    onLockSession = viewModel::onLockSessionClicked,
                                )
                            }
                            composable(Routes.ROUTE_APP_ONE) {
                                AppOneScreen(
                                    onBack = { navController.popBackStack() },
                                    onLockSession = viewModel::onLockSessionClicked,
                                )
                            }
                            composable(Routes.ROUTE_APP_TWO) {
                                AppTwoScreen(
                                    onBack = { navController.popBackStack() },
                                    onLockSession = viewModel::onLockSessionClicked,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LoadingGateScreen() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg)
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        CircularProgressIndicator(
            modifier = Modifier.size(44.dp),
            color = VaultAmber,
            strokeWidth = 3.5.dp,
        )
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = stringResource(R.string.loading_gate),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
