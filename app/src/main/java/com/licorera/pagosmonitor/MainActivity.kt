package com.licorera.pagosmonitor

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import com.licorera.pagosmonitor.ui.MainViewModel
import com.licorera.pagosmonitor.ui.screens.FinanceScreen
import com.licorera.pagosmonitor.ui.screens.LiveMonitorScreen
import com.licorera.pagosmonitor.ui.screens.SettingsScreen
import com.licorera.pagosmonitor.ui.theme.AccentGreen
import com.licorera.pagosmonitor.ui.theme.BgDark
import com.licorera.pagosmonitor.ui.theme.MonitorPagosTheme
import com.licorera.pagosmonitor.ui.theme.SurfaceDark
import com.licorera.pagosmonitor.ui.theme.TextSecondary

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            MonitorPagosTheme {
                val viewModel: MainViewModel = viewModel()
                var currentTab by remember { mutableIntStateOf(0) }

                val payments by viewModel.filteredPayments.collectAsState()
                val deletedPayments by viewModel.deletedPayments.collectAsState()
                val stats by viewModel.financeStats.collectAsState()
                val searchQuery by viewModel.searchQuery.collectAsState()
                val selectedFilter by viewModel.selectedFilter.collectAsState()
                val chartRange by viewModel.chartRange.collectAsState()
                val notifSettings by viewModel.notifSettings.collectAsState()
                val isListenerConnected by viewModel.isListenerConnected.collectAsState()
                val shiftConfig by viewModel.shiftConfig.collectAsState()
                val rawNotifications by viewModel.rawNotifications.collectAsState()

                Scaffold(
                    containerColor = BgDark,
                    bottomBar = {
                        NavigationBar(containerColor = SurfaceDark) {
                            NavigationBarItem(
                                selected = currentTab == 0,
                                onClick = { currentTab = 0 },
                                icon = { Icon(Icons.AutoMirrored.Filled.List, contentDescription = "Monitor") },
                                label = { Text("Monitor") },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = AccentGreen,
                                    selectedTextColor = AccentGreen,
                                    unselectedIconColor = TextSecondary,
                                    unselectedTextColor = TextSecondary
                                )
                            )
                            NavigationBarItem(
                                selected = currentTab == 1,
                                onClick = { currentTab = 1 },
                                icon = { Icon(Icons.Default.BarChart, contentDescription = "Finanzas") },
                                label = { Text("Finanzas") },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = AccentGreen,
                                    selectedTextColor = AccentGreen,
                                    unselectedIconColor = TextSecondary,
                                    unselectedTextColor = TextSecondary
                                )
                            )
                            NavigationBarItem(
                                selected = currentTab == 2,
                                onClick = { currentTab = 2 },
                                icon = { Icon(Icons.Default.Settings, contentDescription = "Ajustes") },
                                label = { Text("Ajustes") },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = AccentGreen,
                                    selectedTextColor = AccentGreen,
                                    unselectedIconColor = TextSecondary,
                                    unselectedTextColor = TextSecondary
                                )
                            )
                        }
                    }
                ) { innerPadding ->
                    Box(modifier = Modifier.padding(innerPadding)) {
                        when (currentTab) {
                            0 -> LiveMonitorScreen(
                                payments = payments,
                                deletedPayments = deletedPayments,
                                stats = stats,
                                searchQuery = searchQuery,
                                selectedFilter = selectedFilter,
                                isListenerConnected = isListenerConnected,
                                onSearchChange = viewModel::setSearchQuery,
                                onFilterChange = viewModel::setFilter,
                                onToggleDispatch = viewModel::toggleDispatch,
                                onEditPayment = viewModel::editPayment,
                                onMoveToTrash = viewModel::moveToTrash,
                                onRestoreFromTrash = viewModel::restoreFromTrash,
                                onDeletePermanently = viewModel::deletePermanently,
                                onEmptyTrash = viewModel::emptyTrash,
                                onForceReconnectListener = viewModel::forceReconnectListener
                            )
                            1 -> FinanceScreen(
                                stats = stats,
                                shiftConfig = shiftConfig,
                                selectedRange = chartRange,
                                onRangeChange = viewModel::setChartRange,
                                onSaveShiftEvent = viewModel::saveShiftEvent
                            )
                            2 -> SettingsScreen(
                                notifSettings = notifSettings,
                                isListenerConnected = isListenerConnected,
                                shiftConfig = shiftConfig,
                                rawNotifications = rawNotifications,
                                onToggleTts = viewModel::toggleTts,
                                onSetTtsRepeatCount = viewModel::setTtsRepeatCount,
                                onToggleTtsAnnounceSender = viewModel::toggleTtsAnnounceSender,
                                onSetTtsMinAmount = viewModel::setTtsMinAmount,
                                onToggleDnd = viewModel::toggleDnd,
                                onUpdateDndHours = viewModel::updateDndHours,
                                onSetDuplicateAlertMinutes = viewModel::setDuplicateAlertMinutes,
                                onToggleSms = viewModel::toggleSms,
                                onToggleGmailNotif = viewModel::toggleGmailNotification,
                                onForceReconnectListener = viewModel::forceReconnectListener,
                                onUpdateShiftHours = viewModel::updateShiftHours,
                                onSimulatePayment = viewModel::simulateTestPayment,
                                onClearRawLogs = viewModel::clearRawLogs
                            )
                        }
                    }
                }
            }
        }
    }
}
