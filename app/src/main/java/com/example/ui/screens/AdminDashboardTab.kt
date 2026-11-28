package com.example.ui.screens

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Login
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.CheckCircleOutline
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.HowToReg
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Today
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.clip
import com.example.data.model.PgSettings
import com.example.data.model.ResidentMovement
import com.example.data.model.VisitorEntry
import com.example.domain.IstTimeFormatter
import com.example.domain.VisitPurpose
import com.example.ui.components.PurposeBreakdownChart
import com.example.ui.components.ResidentMovementRowCard
import com.example.ui.components.StatMetricCard
import com.example.ui.components.VisitorEntryRowCard
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.MossOlive
import com.example.ui.theme.OchreGold
import com.example.ui.theme.SuccessEmerald
import com.example.ui.theme.TealSpruce
import com.example.ui.viewmodel.AdminDashboardViewModel
import com.example.ui.viewmodel.DateFilter
import com.example.ui.viewmodel.StatusFilter
import com.example.ui.viewmodel.UiState
import com.example.util.CsvExporter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminDashboardTab(
    viewModel: AdminDashboardViewModel,
    onOpenKioskMode: () -> Unit,
    onContinueAsVisitor: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val visitorsState by viewModel.visitorsState.collectAsStateWithLifecycle()
    val residentMovementsState by viewModel.residentMovementsState.collectAsStateWithLifecycle()
    val settingsState by viewModel.settingsState.collectAsStateWithLifecycle()
    val metrics by viewModel.dashboardMetrics.collectAsStateWithLifecycle()
    val pendingCount by viewModel.pendingCount.collectAsStateWithLifecycle()
    val isSyncing by viewModel.isSyncingPending.collectAsStateWithLifecycle()

    val settings = (settingsState as? UiState.Success)?.data ?: PgSettings()
    val tzId = settings.timeZone.ifBlank { IstTimeFormatter.DEFAULT_TIMEZONE_ID }

    var showAllEntriesSheet by remember { mutableStateOf(false) }
    var selectedEntry by remember { mutableStateOf<VisitorEntry?>(null) }
    var selectedMovement by remember { mutableStateOf<ResidentMovement?>(null) }
    var showResidentLogs by remember { mutableStateOf(false) }

    BoxWithConstraints(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        val horizontalPadding = if (maxWidth < 360.dp) 14.dp else 20.dp
        val isWide = maxWidth >= 600.dp

        LazyColumn(
            modifier = Modifier
                .widthIn(max = 880.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(horizontal = horizontalPadding, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Dashboard",
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                text = "Daily check-in & check-out activity for ${settings.pgName}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        OutlinedButton(
                            onClick = onOpenKioskMode,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.testTag("kiosk_mode_button")
                        ) {
                            Text("Visitor Mode", style = MaterialTheme.typography.labelMedium, maxLines = 1, softWrap = false)
                        }
                    }

                    // Front-page Portal Tabs on Admin Panel (Admin Panel | Continue as Visitor)
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(4.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surface,
                                shadowElevation = 1.dp,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("admin_front_tab_panel")
                            ) {
                                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 8.dp)) {
                                    Text(
                                        text = "Admin Panel",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable(onClick = onContinueAsVisitor)
                                    .testTag("admin_front_tab_visitor")
                            ) {
                                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 8.dp)) {
                                    Text(
                                        text = "Continue as Visitor",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (pendingCount > 0) {
                item {
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CloudSync,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = "$pendingCount local kiosk ${if (pendingCount == 1) "entry" else "entries"} awaiting cloud sync",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                            Button(
                                onClick = viewModel::syncPendingEntries,
                                enabled = !isSyncing,
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Text(if (isSyncing) "Syncing..." else "Sync Now")
                            }
                        }
                    }
                }
            }

            when (val vis = visitorsState) {
                is UiState.Loading -> {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 48.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator()
                        }
                    }
                }
                is UiState.Error -> {
                    item {
                        Card(
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.errorContainer
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = vis.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    }
                }
                is UiState.Success -> {
                    item {
                        if (isWide) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                StatMetricCard(
                                    title = "Today Check-Ins",
                                    value = metrics.todayRegistrations.toString(),
                                    icon = Icons.Outlined.Today,
                                    accentColor = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.weight(1f)
                                )
                                StatMetricCard(
                                    title = "Today Visitors",
                                    value = metrics.todayVisitors.toString(),
                                    icon = Icons.Outlined.Groups,
                                    accentColor = TealSpruce,
                                    modifier = Modifier.weight(1f)
                                )
                                StatMetricCard(
                                    title = "Month Registrations",
                                    value = metrics.monthRegistrations.toString(),
                                    icon = Icons.Outlined.CalendarMonth,
                                    accentColor = OchreGold,
                                    modifier = Modifier.weight(1f)
                                )
                                StatMetricCard(
                                    title = "Month Visitors",
                                    value = metrics.monthVisitors.toString(),
                                    icon = Icons.Outlined.HowToReg,
                                    accentColor = MossOlive,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    StatMetricCard(
                                        title = "Today\nCheck-Ins",
                                        value = metrics.todayRegistrations.toString(),
                                        icon = Icons.Outlined.Today,
                                        accentColor = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.weight(1f)
                                    )
                                    StatMetricCard(
                                        title = "Today\nVisitors",
                                        value = metrics.todayVisitors.toString(),
                                        icon = Icons.Outlined.Groups,
                                        accentColor = TealSpruce,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    StatMetricCard(
                                        title = "This Month\nRegistrations",
                                        value = metrics.monthRegistrations.toString(),
                                        icon = Icons.Outlined.CalendarMonth,
                                        accentColor = OchreGold,
                                        modifier = Modifier.weight(1f)
                                    )
                                    StatMetricCard(
                                        title = "This Month\nVisitors",
                                        value = metrics.monthVisitors.toString(),
                                        icon = Icons.Outlined.HowToReg,
                                        accentColor = MossOlive,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }

                    // Daily Check-In vs Check-Out Review Strip
                    item {
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("daily_checkin_checkout_strip")
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 16.dp, end = 8.dp, top = 10.dp, bottom = 6.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Today's Check-In & Check-Out",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    TextButton(
                                        onClick = {
                                            viewModel.updateDateFilter(DateFilter.TODAY)
                                            showAllEntriesSheet = true
                                        },
                                        modifier = Modifier.testTag("review_today_logs_button")
                                    ) {
                                        Text("Today Log", maxLines = 1, softWrap = false)
                                    }
                                }

                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                                BoxWithConstraints(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp)
                                ) {
                                    val stackVertically = maxWidth < 310.dp
                                    if (stackVertically) {
                                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                            DailyStatusTile(
                                                count = metrics.todayCheckedInCount,
                                                title = "Checked In",
                                                subtitle = "Active on premises",
                                                isCheckIn = true,
                                                modifier = Modifier.fillMaxWidth()
                                            )
                                            DailyStatusTile(
                                                count = metrics.todayCheckedOutCount,
                                                title = "Checked Out",
                                                subtitle = "Completed today",
                                                isCheckIn = false,
                                                modifier = Modifier.fillMaxWidth()
                                            )
                                        }
                                    } else {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            DailyStatusTile(
                                                count = metrics.todayCheckedInCount,
                                                title = "Checked In",
                                                subtitle = "Active on premises",
                                                isCheckIn = true,
                                                modifier = Modifier.weight(1f)
                                            )
                                            DailyStatusTile(
                                                count = metrics.todayCheckedOutCount,
                                                title = "Checked Out",
                                                subtitle = "Completed today",
                                                isCheckIn = false,
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Resident / Student Out-In Today Strip
                    item {
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("resident_out_in_summary_strip")
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 16.dp, end = 8.dp, top = 10.dp, bottom = 6.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Resident Out / In Today",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    TextButton(
                                        onClick = { showResidentLogs = true },
                                        modifier = Modifier.testTag("switch_to_resident_logs_button")
                                    ) {
                                        Text("View Residents", maxLines = 1, softWrap = false)
                                    }
                                }
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                BoxWithConstraints(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp)
                                ) {
                                    val stackVertically = maxWidth < 310.dp
                                    if (stackVertically) {
                                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                            DailyStatusTile(
                                                count = metrics.todayResidentsOutCount,
                                                title = "Residents Out",
                                                subtitle = "Awaiting return",
                                                isCheckIn = false,
                                                modifier = Modifier.fillMaxWidth()
                                            )
                                            DailyStatusTile(
                                                count = metrics.todayResidentsReturnedCount,
                                                title = "Returned Today",
                                                subtitle = "Logged back in",
                                                isCheckIn = true,
                                                modifier = Modifier.fillMaxWidth()
                                            )
                                        }
                                    } else {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            DailyStatusTile(
                                                count = metrics.todayResidentsOutCount,
                                                title = "Residents Out",
                                                subtitle = "Awaiting return",
                                                isCheckIn = false,
                                                modifier = Modifier.weight(1f)
                                            )
                                            DailyStatusTile(
                                                count = metrics.todayResidentsReturnedCount,
                                                title = "Returned Today",
                                                subtitle = "Logged back in",
                                                isCheckIn = true,
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    item {
                        Card(
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Text(
                                    text = "Purpose Breakdown",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(modifier = Modifier.height(14.dp))
                                PurposeBreakdownChart(stats = metrics.purposeBreakdown)
                            }
                        }
                    }

                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (showResidentLogs) "Recent Resident Out / In" else "Recent Check-Ins & Outs",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onBackground,
                                    modifier = Modifier.weight(1f)
                                )
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    val movementsList = (residentMovementsState as? UiState.Success)?.data.orEmpty()
                                    if (!showResidentLogs && vis.data.isNotEmpty()) {
                                        IconButton(
                                            onClick = {
                                                CsvExporter.exportVisitorsCsv(
                                                    context = context,
                                                    pgName = settings.pgName,
                                                    entries = vis.data,
                                                    timeZone = tzId
                                                ).onSuccess { uri ->
                                                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                                        type = "text/csv"
                                                        putExtra(Intent.EXTRA_STREAM, uri)
                                                        putExtra(Intent.EXTRA_SUBJECT, "${settings.pgName} Visitor Log")
                                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                                    }
                                                    context.startActivity(
                                                        Intent.createChooser(shareIntent, "Export Visitor Log CSV")
                                                    )
                                                }
                                            }
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.FileDownload,
                                                contentDescription = "Export visitor log as CSV"
                                            )
                                        }
                                    } else if (showResidentLogs && movementsList.isNotEmpty()) {
                                        IconButton(
                                            onClick = {
                                                CsvExporter.exportResidentMovementsCsv(
                                                    context = context,
                                                    movements = movementsList,
                                                    timeZone = tzId
                                                ).onSuccess { uri ->
                                                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                                        type = "text/csv"
                                                        putExtra(Intent.EXTRA_STREAM, uri)
                                                        putExtra(Intent.EXTRA_SUBJECT, "${settings.pgName} Resident Out-In Log")
                                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                                    }
                                                    context.startActivity(
                                                        Intent.createChooser(shareIntent, "Export Resident Log CSV")
                                                    )
                                                }
                                            }
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.FileDownload,
                                                contentDescription = "Export resident log as CSV"
                                            )
                                        }
                                    }
                                    if (!showResidentLogs) {
                                        TextButton(
                                            onClick = { showAllEntriesSheet = true },
                                            modifier = Modifier.testTag("view_all_entries_button")
                                        ) {
                                            Text("View All")
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                FilterChip(
                                    selected = !showResidentLogs,
                                    onClick = { showResidentLogs = false },
                                    label = { Text("Visitor Entries (${vis.data.size})", maxLines = 1, softWrap = false) },
                                    modifier = Modifier.testTag("dashboard_log_tab_visitors")
                                )
                                val residentCount = (residentMovementsState as? UiState.Success)?.data?.size ?: 0
                                FilterChip(
                                    selected = showResidentLogs,
                                    onClick = { showResidentLogs = true },
                                    label = { Text("Resident Out / In ($residentCount)", maxLines = 1, softWrap = false) },
                                    modifier = Modifier.testTag("dashboard_log_tab_residents")
                                )
                            }
                        }
                    }

                    if (!showResidentLogs) {
                        if (metrics.recentEntries.isEmpty()) {
                            item {
                                Card(
                                    shape = RoundedCornerShape(16.dp),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(24.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Text(
                                            text = "No visitor entries yet",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Text(
                                            text = "Tap Visitor Mode above or display your PG QR code at the entrance to start recording visits.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        } else {
                            items(metrics.recentEntries, key = { it.id.ifEmpty { it.requestId } }) { entry ->
                                VisitorEntryRowCard(
                                    entry = entry,
                                    timeZone = tzId,
                                    onClick = { selectedEntry = entry },
                                    onCheckOut = if (entry.id.isNotBlank()) {
                                        { viewModel.checkOutVisitor(entry.id) }
                                    } else null
                                )
                            }
                        }
                    } else {
                        val allMovements = (residentMovementsState as? UiState.Success)?.data.orEmpty()
                        if (allMovements.isEmpty()) {
                            item {
                                Card(
                                    shape = RoundedCornerShape(16.dp),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(24.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Text(
                                            text = "No resident out/in entries yet",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Text(
                                            text = "Residents scanning the entrance QR can log their out-in details immediately.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        } else {
                            items(allMovements.take(25), key = { it.id.ifEmpty { it.requestId } }) { movement ->
                                ResidentMovementRowCard(
                                    movement = movement,
                                    timeZone = tzId,
                                    onClick = { selectedMovement = movement },
                                    onMarkReturned = if (movement.id.isNotBlank()) {
                                        { viewModel.markResidentReturned(movement.id) }
                                    } else null
                                )
                            }
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(12.dp)) }
        }
    }

    if (showAllEntriesSheet) {
        AllVisitorEntriesBottomSheet(
            viewModel = viewModel,
            timeZone = tzId,
            onDismiss = { showAllEntriesSheet = false },
            onSelectEntry = { selectedEntry = it }
        )
    }

    selectedEntry?.let { entry ->
        VisitorEntryDetailDialog(
            entry = entry,
            timeZone = tzId,
            onCheckOut = {
                if (entry.id.isNotBlank()) {
                    viewModel.checkOutVisitor(entry.id)
                }
                selectedEntry = null
            },
            onDelete = {
                if (entry.id.isNotBlank()) {
                    viewModel.deleteEntry(entry.id)
                }
                selectedEntry = null
            },
            onDismiss = { selectedEntry = null }
        )
    }

    selectedMovement?.let { movement ->
        ResidentMovementDetailDialog(
            movement = movement,
            timeZone = tzId,
            onMarkReturned = {
                if (movement.id.isNotBlank()) {
                    viewModel.markResidentReturned(movement.id)
                }
                selectedMovement = null
            },
            onDelete = {
                if (movement.id.isNotBlank()) {
                    viewModel.deleteResidentMovement(movement.id)
                }
                selectedMovement = null
            },
            onDismiss = { selectedMovement = null }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AllVisitorEntriesBottomSheet(
    viewModel: AdminDashboardViewModel,
    timeZone: String,
    onDismiss: () -> Unit,
    onSelectEntry: (VisitorEntry) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val purposeFilter by viewModel.purposeFilter.collectAsStateWithLifecycle()
    val dateFilter by viewModel.dateFilter.collectAsStateWithLifecycle()
    val statusFilter by viewModel.statusFilter.collectAsStateWithLifecycle()
    val filteredEntries by viewModel.filteredVisitors.collectAsStateWithLifecycle()

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Check-In / Out Log (${filteredEntries.size})",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close visitor log")
                }
            }

            OutlinedTextField(
                value = searchQuery,
                onValueChange = viewModel::updateSearchQuery,
                placeholder = { Text("Search name, room, mobile, or vehicle...") },
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { viewModel.updateSearchQuery("") }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                DateFilter.entries.forEach { df ->
                    FilterChip(
                        selected = dateFilter == df,
                        onClick = { viewModel.updateDateFilter(df) },
                        label = { Text(df.label) }
                    )
                }
                StatusFilter.entries.forEach { sf ->
                    FilterChip(
                        selected = statusFilter == sf,
                        onClick = { viewModel.updateStatusFilter(sf) },
                        label = { Text(sf.label) }
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                VisitPurpose.allLabels.forEach { label ->
                    FilterChip(
                        selected = purposeFilter == label,
                        onClick = {
                            viewModel.updatePurposeFilter(if (purposeFilter == label) null else label)
                        },
                        label = { Text(label) }
                    )
                }
            }

            if (filteredEntries.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No matching visitor registrations.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(360.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(filteredEntries, key = { it.id.ifEmpty { it.requestId } }) { entry ->
                        VisitorEntryRowCard(
                            entry = entry,
                            timeZone = timeZone,
                            onClick = { onSelectEntry(entry) },
                            onCheckOut = if (entry.id.isNotBlank()) {
                                { viewModel.checkOutVisitor(entry.id) }
                            } else null
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun VisitorEntryDetailDialog(
    entry: VisitorEntry,
    timeZone: String,
    onCheckOut: () -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit
) {
    val isCheckedOut = entry.visitStatus == VisitorEntry.STATUS_CHECKED_OUT

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Column {
                Text(entry.visitorName, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text(
                    text = entry.entryId,
                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFamily),
                    color = MaterialTheme.colorScheme.primary
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                DetailRow("Status", if (isCheckedOut) "Checked Out" else "Checked In")
                DetailRow("Checked In (IST)", IstTimeFormatter.formatFullIst(entry.submittedAt, timeZone))
                if (isCheckedOut && entry.checkedOutAt != null) {
                    DetailRow("Checked Out (IST)", IstTimeFormatter.formatFullIst(entry.checkedOutAt, timeZone))
                }
                DetailRow("Purpose", entry.purpose)
                DetailRow("Resident / Room", entry.residentRoom)
                DetailRow("Visitors", entry.visitorCount.toString())
                if (!entry.mobileNumber.isNullOrBlank()) {
                    DetailRow("Mobile", entry.mobileNumber)
                }
                if (!entry.vehicleNumber.isNullOrBlank()) {
                    DetailRow("Vehicle", entry.vehicleNumber)
                }
                if (!entry.remarks.isNullOrBlank()) {
                    DetailRow("Remarks", entry.remarks)
                }
                DetailRow("Channel", entry.submissionChannel)
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!isCheckedOut && entry.id.isNotBlank()) {
                    Button(
                        onClick = onCheckOut,
                        modifier = Modifier.testTag("dialog_check_out_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.CheckCircleOutline,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Check Out")
                    }
                }
                TextButton(onClick = onDismiss) {
                    Text("Close")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDelete) {
                Icon(
                    imageVector = Icons.Outlined.DeleteOutline,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text("Remove", color = MaterialTheme.colorScheme.error)
            }
        }
    )
}

@Composable
private fun ResidentMovementDetailDialog(
    movement: ResidentMovement,
    timeZone: String,
    onMarkReturned: () -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit
) {
    val isReturned = movement.movementStatus == ResidentMovement.STATUS_RETURNED

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Column {
                Text(movement.studentName, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text(
                    text = movement.entryId,
                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFamily),
                    color = MaterialTheme.colorScheme.primary
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                DetailRow("Status", if (isReturned) "Returned" else "Out of PG")
                DetailRow("Room Number", movement.roomNumber)
                DetailRow("Student / PG ID", movement.residentId)
                DetailRow("Mobile Number", movement.mobileNumber)
                DetailRow("Purpose for Leaving", movement.purpose)
                DetailRow("Time Out (Scan IST)", movement.timeOutIst)
                DetailRow("Time In (Scan IST)", movement.timeInIst)
                DetailRow("Expected Return", movement.expectedReturnTime)
                DetailRow("Recorded (Server IST)", IstTimeFormatter.formatFullIst(movement.submittedAt, timeZone))
                if (isReturned && movement.returnedAt != null) {
                    DetailRow("Returned (IST)", IstTimeFormatter.formatFullIst(movement.returnedAt, timeZone))
                }
                DetailRow("Channel", movement.submissionChannel)
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!isReturned && movement.id.isNotBlank()) {
                    Button(
                        onClick = onMarkReturned,
                        modifier = Modifier.testTag("dialog_mark_returned_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.CheckCircleOutline,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Mark Returned")
                    }
                }
                TextButton(onClick = onDismiss) {
                    Text("Close")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDelete) {
                Icon(
                    imageVector = Icons.Outlined.DeleteOutline,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text("Remove", color = MaterialTheme.colorScheme.error)
            }
        }
    )
}

@Composable
private fun DetailRow(label: String, value: String) {
    Column {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        HorizontalDivider(
            modifier = Modifier.padding(top = 6.dp),
            color = MaterialTheme.colorScheme.outlineVariant
        )
    }
}

@Composable
private fun DailyStatusTile(
    count: Int,
    title: String,
    subtitle: String,
    isCheckIn: Boolean,
    modifier: Modifier = Modifier
) {
    val borderColor = if (isCheckIn) {
        SuccessEmerald.copy(alpha = 0.3f)
    } else {
        MaterialTheme.colorScheme.outlineVariant
    }
    val iconTint = if (isCheckIn) {
        SuccessEmerald
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, borderColor)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = if (isCheckIn) {
                        Icons.AutoMirrored.Outlined.Login
                    } else {
                        Icons.AutoMirrored.Outlined.Logout
                    },
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = count.toString(),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = if (isCheckIn) SuccessEmerald else MaterialTheme.colorScheme.onSurface
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
