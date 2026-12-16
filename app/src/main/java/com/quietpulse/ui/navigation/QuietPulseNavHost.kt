package com.quietpulse.ui.navigation

import android.app.Application
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Inbox
import androidx.compose.material.icons.rounded.Rule
import androidx.compose.material.icons.rounded.Snooze
import androidx.compose.material.icons.rounded.Today
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.quietpulse.data.local.entity.RuleEntity
import com.quietpulse.ui.screens.DigestsScreen
import com.quietpulse.ui.screens.OnboardingPermissionsScreen
import com.quietpulse.ui.screens.RulesScreen
import com.quietpulse.ui.screens.SnoozedScreen
import com.quietpulse.ui.screens.TodayScreen
import com.quietpulse.ui.viewmodel.DigestsViewModel
import com.quietpulse.ui.viewmodel.OnboardingViewModel
import com.quietpulse.ui.viewmodel.QuietPulseViewModelFactory
import com.quietpulse.ui.viewmodel.RulesViewModel
import com.quietpulse.ui.viewmodel.SnoozedViewModel
import com.quietpulse.ui.viewmodel.TodayViewModel

sealed class QuietPulseRoute(val route: String, val label: String, val icon: ImageVector) {
    data object Today : QuietPulseRoute("today", "Today", Icons.Rounded.Today)
    data object Rules : QuietPulseRoute("rules", "Rules", Icons.Rounded.Rule)
    data object Snoozed : QuietPulseRoute("snoozed", "Snoozed", Icons.Rounded.Snooze)
    data object Digests : QuietPulseRoute("digests", "Digests", Icons.Rounded.Inbox)
}

private const val ROUTE_PERMISSIONS = "permissions"

@Composable
fun QuietPulseNavHost(initialTab: String? = null) {
    val context = LocalContext.current.applicationContext as Application
    val factory = remember(context) { QuietPulseViewModelFactory(context) }

    val todayViewModel: TodayViewModel = viewModel(factory = factory)
    val rulesViewModel: RulesViewModel = viewModel(factory = factory)
    val snoozedViewModel: SnoozedViewModel = viewModel(factory = factory)
    val digestsViewModel: DigestsViewModel = viewModel(factory = factory)
    val onboardingViewModel: OnboardingViewModel = viewModel(factory = factory)

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    var pendingRuleForEditor by remember { mutableStateOf<RuleEntity?>(null) }

    val tabs = listOf(
        QuietPulseRoute.Today,
        QuietPulseRoute.Rules,
        QuietPulseRoute.Snoozed,
        QuietPulseRoute.Digests
    )

    val startDestination = when (initialTab) {
        "digests" -> QuietPulseRoute.Digests.route
        "snoozed" -> QuietPulseRoute.Snoozed.route
        else -> QuietPulseRoute.Today.route
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            if (currentRoute != ROUTE_PERMISSIONS) {
                NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                    tabs.forEach { tab ->
                        val selected = currentRoute == tab.route
                        NavigationBarItem(
                            selected = selected,
                            onClick = {
                                navController.navigate(tab.route) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = { Icon(tab.icon, contentDescription = tab.label) },
                            label = { Text(tab.label) }
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = startDestination,
            modifier = Modifier.padding(innerPadding)
        ) {
            composable(QuietPulseRoute.Today.route) {
                val state by todayViewModel.uiState.collectAsStateWithLifecycle()
                TodayScreen(
                    state = state,
                    onToggleFiltering = todayViewModel::setFilteringActive,
                    onSnoozeLog = todayViewModel::snoozeLogItem,
                    onBatchLog = todayViewModel::batchLogItem,
                    onDismissLog = todayViewModel::dismissLogItem,
                    onCreateRuleFromLog = { prefillRule ->
                        pendingRuleForEditor = prefillRule
                        navController.navigate(QuietPulseRoute.Rules.route) {
                            launchSingleTop = true
                        }
                    },
                    onOpenPermissions = { navController.navigate(ROUTE_PERMISSIONS) }
                )
            }

            composable(QuietPulseRoute.Rules.route) {
                val state by rulesViewModel.uiState.collectAsStateWithLifecycle()
                RulesScreen(
                    state = state,
                    editingRule = pendingRuleForEditor,
                    onOpenEditor = { pendingRuleForEditor = it },
                    onDismissEditor = { pendingRuleForEditor = null },
                    onSaveRule = rulesViewModel::saveRule,
                    onToggleRule = rulesViewModel::toggleRule,
                    onDeleteRule = rulesViewModel::deleteRule,
                    onMoveRule = rulesViewModel::moveRule,
                    onUpdateSandbox = rulesViewModel::updateSandbox
                )
            }

            composable(QuietPulseRoute.Snoozed.route) {
                val state by snoozedViewModel.uiState.collectAsStateWithLifecycle()
                SnoozedScreen(
                    state = state,
                    onUnsnoozeNow = snoozedViewModel::unsnoozeNow,
                    onDismissSnooze = snoozedViewModel::dismissSnoozed
                )
            }

            composable(QuietPulseRoute.Digests.route) {
                val state by digestsViewModel.uiState.collectAsStateWithLifecycle()
                DigestsScreen(
                    state = state,
                    onSaveSchedule = digestsViewModel::saveSchedule,
                    onToggleSchedule = digestsViewModel::toggleSchedule,
                    onDismissBatchedItem = digestsViewModel::dismissBatchedItem,
                    onClearAllBatched = digestsViewModel::clearAllBatched,
                    onToggleDebugSeed = digestsViewModel::setDebugSeedEnabled,
                    onOpenPermissions = { navController.navigate(ROUTE_PERMISSIONS) }
                )
            }

            composable(ROUTE_PERMISSIONS) {
                val permissions by onboardingViewModel.permissions.collectAsStateWithLifecycle()
                OnboardingPermissionsScreen(
                    status = permissions,
                    onRefresh = onboardingViewModel::refreshPermissions,
                    onContinue = {
                        onboardingViewModel.dismissOnboarding()
                        navController.popBackStack()
                    },
                    onBack = { navController.popBackStack() }
                )
            }
        }
    }
}
