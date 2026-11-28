package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccessTime
import androidx.compose.material.icons.outlined.Apartment
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Summarize
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.model.PgSettings
import com.example.domain.DailySummaryReport
import com.example.domain.IstTimeFormatter
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.viewmodel.AdminDashboardViewModel
import com.example.ui.viewmodel.UiState

@Composable
fun AdminSettingsTab(
    viewModel: AdminDashboardViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val settingsState by viewModel.settingsState.collectAsStateWithLifecycle()
    val isSaving by viewModel.isSavingSettings.collectAsStateWithLifecycle()

    val loadedSettings = (settingsState as? UiState.Success)?.data

    var pgName by remember { mutableStateOf(com.example.domain.PgQrConfig.DEFAULT_PG_NAME) }
    var ownerEmails by remember { mutableStateOf("") }
    var summaryTime by remember { mutableStateOf("21:00") }
    var timeZone by remember { mutableStateOf(IstTimeFormatter.DEFAULT_TIMEZONE_ID) }
    var dailyEmailEnabled by remember { mutableStateOf(true) }
    var sendWhenEmpty by remember { mutableStateOf(true) }
    var webAppUrl by remember { mutableStateOf("") }
    var initializedFromRemote by remember { mutableStateOf(false) }

    LaunchedEffect(loadedSettings) {
        if (loadedSettings != null && !initializedFromRemote) {
            pgName = loadedSettings.pgName
            ownerEmails = loadedSettings.ownerEmails
            summaryTime = loadedSettings.dailySummaryTime
            timeZone = loadedSettings.timeZone
            dailyEmailEnabled = loadedSettings.dailyEmailEnabled
            sendWhenEmpty = loadedSettings.sendSummaryWhenNoVisitors
            webAppUrl = loadedSettings.webAppUrl
            initializedFromRemote = true
        }
    }

    var previewReport by remember { mutableStateOf<DailySummaryReport?>(null) }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 600.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Column {
                Text(
                    text = stringResource(R.string.settings_title),
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = stringResource(R.string.settings_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "PG Information",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )

                    OutlinedTextField(
                        value = pgName,
                        onValueChange = { pgName = it.take(100) },
                        label = { Text("PG Name") },
                        leadingIcon = { Icon(Icons.Outlined.Apartment, contentDescription = null) },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = ownerEmails,
                        onValueChange = { ownerEmails = it.take(300) },
                        label = { Text("Owner Email Addresses") },
                        placeholder = { Text("owner@pg.com, manager@pg.com") },
                        leadingIcon = { Icon(Icons.Outlined.Email, contentDescription = null) },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                        if (maxWidth < 340.dp) {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                OutlinedTextField(
                                    value = summaryTime,
                                    onValueChange = { summaryTime = it.take(20) },
                                    label = { Text("Summary Time") },
                                    leadingIcon = { Icon(Icons.Outlined.AccessTime, contentDescription = null) },
                                    singleLine = true,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                )

                                OutlinedTextField(
                                    value = timeZone,
                                    onValueChange = { timeZone = it.take(50) },
                                    label = { Text("Time Zone") },
                                    leadingIcon = { Icon(Icons.Outlined.Public, contentDescription = null) },
                                    singleLine = true,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                OutlinedTextField(
                                    value = summaryTime,
                                    onValueChange = { summaryTime = it.take(20) },
                                    label = { Text("Summary Time") },
                                    leadingIcon = { Icon(Icons.Outlined.AccessTime, contentDescription = null) },
                                    singleLine = true,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f)
                                )

                                OutlinedTextField(
                                    value = timeZone,
                                    onValueChange = { timeZone = it.take(50) },
                                    label = { Text("Time Zone") },
                                    leadingIcon = { Icon(Icons.Outlined.Public, contentDescription = null) },
                                    singleLine = true,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.NotificationsActive,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "Send Summary When No Visitors",
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                        Switch(
                            checked = sendWhenEmpty,
                            onCheckedChange = { sendWhenEmpty = it }
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Email,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "Daily Email Enabled",
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                        Switch(
                            checked = dailyEmailEnabled,
                            onCheckedChange = { dailyEmailEnabled = it }
                        )
                    }
                }
            }

            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Google Apps Script Web App (Optional)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Paste your deployed /exec URL to mirror new registrations to Google Sheets and point the entrance QR code to your web portal.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = webAppUrl,
                        onValueChange = { webAppUrl = it.take(500) },
                        label = { Text("Apps Script /exec URL") },
                        placeholder = { Text("https://script.google.com/macros/s/.../exec") },
                        leadingIcon = { Icon(Icons.Outlined.Link, contentDescription = null) },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            OutlinedButton(
                onClick = { previewReport = viewModel.buildDailySummaryReport() },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("preview_daily_report_button")
            ) {
                Icon(Icons.Outlined.Summarize, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Preview & Send Daily Report", style = MaterialTheme.typography.labelLarge)
            }

            Button(
                onClick = {
                    viewModel.saveSettings(
                        pgName = pgName,
                        ownerEmails = ownerEmails,
                        dailySummaryTime = summaryTime,
                        timeZone = timeZone,
                        dailyEmailEnabled = dailyEmailEnabled,
                        sendSummaryWhenNoVisitors = sendWhenEmpty,
                        webAppUrl = webAppUrl
                    )
                },
                enabled = !isSaving,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("save_settings_button")
            ) {
                if (isSaving) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text("Saving...", style = MaterialTheme.typography.labelLarge)
                } else {
                    Text("Save Settings", style = MaterialTheme.typography.labelLarge)
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
        }
    }

    previewReport?.let { report ->
        AlertDialog(
            onDismissRequest = { previewReport = null },
            title = {
                Text(report.subject, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    Text(
                        text = report.body,
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFamily),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val recipients = ownerEmails
                            .split(",")
                            .map { it.trim() }
                            .filter { it.contains("@") }
                            .toTypedArray()
                        val emailIntent = Intent(Intent.ACTION_SENDTO).apply {
                            data = Uri.parse("mailto:")
                            putExtra(Intent.EXTRA_EMAIL, recipients)
                            putExtra(Intent.EXTRA_SUBJECT, report.subject)
                            putExtra(Intent.EXTRA_TEXT, report.body)
                        }
                        runCatching {
                            context.startActivity(Intent.createChooser(emailIntent, "Send Daily Report"))
                        }
                        previewReport = null
                    }
                ) {
                    Text("Send Email")
                }
            },
            dismissButton = {
                TextButton(onClick = { previewReport = null }) {
                    Text("Close")
                }
            }
        )
    }
}
