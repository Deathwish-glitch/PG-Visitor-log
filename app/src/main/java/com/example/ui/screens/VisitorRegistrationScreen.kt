package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.MeetingRoom
import androidx.compose.material.icons.outlined.Notes
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import android.widget.Toast
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.repository.SubmitOutcome
import com.example.domain.VisitPurpose
import com.example.domain.VisitorValidator
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.SuccessContainer
import com.example.ui.theme.SuccessEmerald
import com.example.ui.viewmodel.PortalFormMode
import com.example.ui.viewmodel.VisitorFormViewModel
import com.example.util.QrCodeGenerator

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VisitorRegistrationScreen(
    viewModel: VisitorFormViewModel,
    authenticatedUserId: String?,
    isKioskMode: Boolean,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var showExitKioskDialog by remember { mutableStateOf(false) }

    val handleExitRequest = {
        if (isKioskMode) {
            showExitKioskDialog = true
        } else {
            onNavigateBack()
        }
    }

    BackHandler(onBack = handleExitRequest)

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = state.pgName.ifBlank { stringResource(R.string.brand_title) },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = handleExitRequest,
                        modifier = Modifier.testTag("visitor_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back to start screen"
                        )
                    }
                },
                actions = {
                    IconButton(onClick = handleExitRequest) {
                        Icon(
                            imageVector = Icons.Outlined.Home,
                            contentDescription = "Start screen"
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding(),
            contentAlignment = Alignment.TopCenter
        ) {
            val outcome = state.successOutcome
            if (outcome != null) {
                RegistrationSuccessView(
                    outcome = outcome,
                    submittedMode = state.lastSubmittedMode ?: state.activeMode,
                    onRegisterAnother = { viewModel.startNewRegistration() },
                    onDone = handleExitRequest
                )
            } else {
                VisitorFormContent(
                    viewModel = viewModel,
                    authenticatedUserId = authenticatedUserId,
                    channel = if (isKioskMode) "KIOSK" else "QR"
                )
            }
        }
    }

    if (showExitKioskDialog) {
        AlertDialog(
            onDismissRequest = { showExitKioskDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Exit Visitor Mode?") },
            text = {
                Text(
                    "Returning to the start screen signs out Visitor Kiosk mode. Admin login will be required to open the owner dashboard.",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showExitKioskDialog = false
                        onNavigateBack()
                    }
                ) {
                    Text("Exit to Start")
                }
            },
            dismissButton = {
                TextButton(onClick = { showExitKioskDialog = false }) {
                    Text("Stay in Visitor Form")
                }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun VisitorFormContent(
    viewModel: VisitorFormViewModel,
    authenticatedUserId: String?,
    channel: String
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var purposeExpanded by remember { mutableStateOf(false) }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedContainerColor = MaterialTheme.colorScheme.surface,
        unfocusedContainerColor = MaterialTheme.colorScheme.surface,
        focusedBorderColor = MaterialTheme.colorScheme.primary,
        unfocusedBorderColor = MaterialTheme.colorScheme.outline
    )

    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    val qrUrl = remember(state.cachedWebAppUrl) {
        viewModel.resolveVisitorQrUrl()
    }
    val qrBitmap = remember(qrUrl) { QrCodeGenerator.generateQrBitmap(qrUrl, 640) }

    Column(
        modifier = Modifier
            .widthIn(max = 560.dp)
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Direct Entrance QR Code Card at the top of the Visitor Menu
        Card(
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("visitor_menu_qr_card")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "Scan Entrance QR",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Scan with Google Lens / Camera or fill in the form below",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(12.dp))
                Box(
                    modifier = Modifier
                        .background(Color.White)
                        .padding(6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        bitmap = qrBitmap.asImageBitmap(),
                        contentDescription = "PG entrance registration QR code",
                        filterQuality = FilterQuality.None,
                        modifier = Modifier.size(176.dp)
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Text(
                        text = qrUrl,
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(
                    onClick = {
                        clipboardManager.setText(AnnotatedString(qrUrl))
                        Toast.makeText(context, "QR link copied", Toast.LENGTH_SHORT).show()
                    },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("copy_visitor_qr_link_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.ContentCopy,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Copy QR Link", style = MaterialTheme.typography.labelMedium)
                }
                if (!com.example.domain.PgQrConfig.isValidPublicHttpsUrl(state.cachedWebAppUrl)) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Tip: Ask Admin to link a live Apps Script /exec URL in QR Code tab for browser scans, or register directly below.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }

        // Form Mode Selector: Resident / Student Out-In vs Guest Visitor Check-In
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
                listOf(
                    PortalFormMode.RESIDENT_OUT_IN to "mode_tab_resident",
                    PortalFormMode.VISITOR to "mode_tab_visitor"
                ).forEach { (mode, tag) ->
                    val isSelected = state.activeMode == mode
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (isSelected) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.surfaceVariant,
                        shadowElevation = if (isSelected) 1.dp else 0.dp,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { viewModel.selectMode(mode) }
                            .testTag(tag)
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 8.dp)) {
                            Text(
                                text = mode.label,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        if (state.activeMode == PortalFormMode.RESIDENT_OUT_IN) {
            ResidentMovementFormContent(
                state = state,
                viewModel = viewModel,
                fieldColors = fieldColors,
                authenticatedUserId = authenticatedUserId,
                channel = channel
            )
            Spacer(modifier = Modifier.height(16.dp))
        } else {
        Column {
            Text(
                text = stringResource(R.string.visitor_reg_title),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.visitor_reg_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // Field 1: Visitor Name (Required)
        OutlinedTextField(
            value = state.visitorName,
            onValueChange = viewModel::updateVisitorName,
            label = { Text("Visitor Name *") },
            placeholder = { Text("Enter full name") },
            leadingIcon = { Icon(Icons.Outlined.Person, contentDescription = null) },
            isError = state.fieldErrors.containsKey(VisitorValidator.FIELD_NAME),
            supportingText = state.fieldErrors[VisitorValidator.FIELD_NAME]?.let { msg ->
                { Text(msg) }
            },
            singleLine = true,
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Words,
                imeAction = ImeAction.Next
            ),
            shape = RoundedCornerShape(12.dp),
            colors = fieldColors,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("visitor_name_input")
        )

        // Field 2: Purpose of Visit (Required Dropdown)
        ExposedDropdownMenuBox(
            expanded = purposeExpanded,
            onExpandedChange = { purposeExpanded = !purposeExpanded }
        ) {
            OutlinedTextField(
                value = state.purpose,
                onValueChange = {},
                readOnly = true,
                label = { Text("Purpose of Visit *") },
                placeholder = { Text("Select purpose") },
                leadingIcon = { Icon(Icons.Outlined.Badge, contentDescription = null) },
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = purposeExpanded) },
                isError = state.fieldErrors.containsKey(VisitorValidator.FIELD_PURPOSE),
                supportingText = state.fieldErrors[VisitorValidator.FIELD_PURPOSE]?.let { msg ->
                    { Text(msg) }
                },
                shape = RoundedCornerShape(12.dp),
                colors = fieldColors,
                modifier = Modifier
                    .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                    .fillMaxWidth()
                    .testTag("purpose_dropdown")
            )
            ExposedDropdownMenu(
                expanded = purposeExpanded,
                onDismissRequest = { purposeExpanded = false },
                containerColor = MaterialTheme.colorScheme.surface
            ) {
                VisitPurpose.allLabels.forEach { label ->
                    DropdownMenuItem(
                        text = { Text(label) },
                        onClick = {
                            viewModel.updatePurpose(label)
                            purposeExpanded = false
                        }
                    )
                }
            }
        }

        // Field 3: Resident Name / Room Number (Required)
        OutlinedTextField(
            value = state.residentRoom,
            onValueChange = viewModel::updateResidentRoom,
            label = { Text("Resident Name / Room Number *") },
            placeholder = { Text("e.g. Arjun / B-204") },
            leadingIcon = { Icon(Icons.Outlined.MeetingRoom, contentDescription = null) },
            isError = state.fieldErrors.containsKey(VisitorValidator.FIELD_RESIDENT),
            supportingText = state.fieldErrors[VisitorValidator.FIELD_RESIDENT]?.let { msg ->
                { Text(msg) }
            },
            singleLine = true,
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Words,
                imeAction = ImeAction.Next
            ),
            shape = RoundedCornerShape(12.dp),
            colors = fieldColors,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("resident_room_input")
        )

        // Field 4: Mobile Number (Optional, +91 Indian format)
        OutlinedTextField(
            value = state.mobileNumber,
            onValueChange = viewModel::updateMobileNumber,
            label = { Text("Mobile Number (Optional)") },
            placeholder = { Text("10-digit Indian number") },
            leadingIcon = { Icon(Icons.Outlined.Phone, contentDescription = null) },
            prefix = {
                Text(
                    text = "+91 ",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            isError = state.fieldErrors.containsKey(VisitorValidator.FIELD_MOBILE),
            supportingText = state.fieldErrors[VisitorValidator.FIELD_MOBILE]?.let { msg ->
                { Text(msg) }
            },
            singleLine = true,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Phone,
                imeAction = ImeAction.Next
            ),
            shape = RoundedCornerShape(12.dp),
            colors = fieldColors,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("mobile_number_input")
        )

        // Field 5: Number of Visitors (Required stepper 1..20)
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.Groups,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "Number of Visitors *",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "1 to 20 visitors",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    IconButton(
                        onClick = viewModel::decrementVisitorCount,
                        enabled = state.visitorCount > 1,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("visitor_count_decrement")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Remove,
                            contentDescription = "Decrease number of visitors"
                        )
                    }
                    Text(
                        text = state.visitorCount.toString(),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.widthIn(min = 24.dp),
                        textAlign = TextAlign.Center
                    )
                    IconButton(
                        onClick = viewModel::incrementVisitorCount,
                        enabled = state.visitorCount < 20,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("visitor_count_increment")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "Increase number of visitors"
                        )
                    }
                }
            }
        }

        // Field 6: Vehicle Number (Optional)
        OutlinedTextField(
            value = state.vehicleNumber,
            onValueChange = viewModel::updateVehicleNumber,
            label = { Text("Vehicle Number (Optional)") },
            placeholder = { Text("e.g. MH12AB1234") },
            leadingIcon = { Icon(Icons.Outlined.DirectionsCar, contentDescription = null) },
            isError = state.fieldErrors.containsKey(VisitorValidator.FIELD_VEHICLE),
            supportingText = state.fieldErrors[VisitorValidator.FIELD_VEHICLE]?.let { msg ->
                { Text(msg) }
            },
            singleLine = true,
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Characters,
                imeAction = ImeAction.Next
            ),
            shape = RoundedCornerShape(12.dp),
            colors = fieldColors,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("vehicle_number_input")
        )

        // Field 7: Additional Remarks (Optional, required explanation if Purpose == Other)
        val isOtherPurpose = VisitPurpose.fromLabel(state.purpose) == VisitPurpose.OTHER
        OutlinedTextField(
            value = state.remarks,
            onValueChange = viewModel::updateRemarks,
            label = {
                Text(
                    if (isOtherPurpose) "Purpose Explanation / Remarks *"
                    else "Additional Remarks (Optional)"
                )
            },
            placeholder = {
                Text(
                    if (isOtherPurpose) "Please briefly explain the purpose of visit"
                    else "Any additional information (max 300 chars)"
                )
            },
            leadingIcon = { Icon(Icons.Outlined.Notes, contentDescription = null) },
            isError = state.fieldErrors.containsKey(VisitorValidator.FIELD_REMARKS),
            supportingText = {
                val err = state.fieldErrors[VisitorValidator.FIELD_REMARKS]
                if (err != null) {
                    Text(err)
                } else {
                    Text("${state.remarks.length}/300")
                }
            },
            minLines = 2,
            maxLines = 4,
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Sentences,
                imeAction = ImeAction.Done
            ),
            shape = RoundedCornerShape(12.dp),
            colors = fieldColors,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("remarks_input")
        )

        // Required Privacy Acknowledgement
        val privacyError = state.fieldErrors[VisitorValidator.FIELD_PRIVACY]
        Card(
            shape = RoundedCornerShape(12.dp),
            colors = CardDefaults.cardColors(
                containerColor = if (privacyError != null) {
                    MaterialTheme.colorScheme.errorContainer
                } else {
                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                }
            ),
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .clickable { viewModel.updatePrivacyAcknowledged(!state.privacyAcknowledged) }
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Checkbox(
                    checked = state.privacyAcknowledged,
                    onCheckedChange = viewModel::updatePrivacyAcknowledged,
                    modifier = Modifier.testTag("privacy_checkbox")
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.privacy_consent_text),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
        if (privacyError != null) {
            Text(
                text = privacyError,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
        }

        if (!state.submitError.isNullOrBlank()) {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = state.submitError ?: "",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    IconButton(
                        onClick = { viewModel.submit(authenticatedUserId, channel) }
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Retry submission",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }

        Button(
            onClick = { viewModel.submit(authenticatedUserId, channel) },
            enabled = !state.isSubmitting,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .testTag("submit_registration_button")
        ) {
            if (state.isSubmitting) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    color = MaterialTheme.colorScheme.onPrimary,
                    strokeWidth = 2.dp
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text("Recording Entry...", style = MaterialTheme.typography.labelLarge)
            } else {
                Text(
                    text = stringResource(R.string.submit_registration),
                    style = MaterialTheme.typography.labelLarge
                )
                Spacer(modifier = Modifier.width(8.dp))
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun RegistrationSuccessView(
    outcome: SubmitOutcome,
    submittedMode: PortalFormMode,
    onRegisterAnother: () -> Unit,
    onDone: () -> Unit
) {
    val isResidentMode = submittedMode == PortalFormMode.RESIDENT_OUT_IN
    Column(
        modifier = Modifier
            .widthIn(max = 480.dp)
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(84.dp)
                .clip(CircleShape)
                .background(SuccessContainer),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.CheckCircle,
                contentDescription = "Registration successful",
                tint = SuccessEmerald,
                modifier = Modifier.size(48.dp)
            )
        }

        Spacer(modifier = Modifier.height(22.dp))

        Text(
            text = if (isResidentMode) "Resident Out-In Recorded" else stringResource(R.string.reg_success_title),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = if (isResidentMode) {
                "Your Shri Ganesh Boys PG movement log has been recorded with your IST scan timestamp."
            } else {
                stringResource(R.string.reg_success_message)
            },
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(20.dp))

        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "Entry Reference",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = outcome.entryId,
                    style = MaterialTheme.typography.titleLarge.copy(fontFamily = JetBrainsMonoFamily),
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                if (!outcome.storedInCloud && !outcome.syncedToSheets) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Saved securely on entrance device (pending owner sync).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(28.dp))

        Button(
            onClick = onRegisterAnother,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("register_another_button")
        ) {
            Text(
                text = if (isResidentMode) "Submit Another Out-In Log" else "Register Another Visitor",
                style = MaterialTheme.typography.labelLarge
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        OutlinedButton(
            onClick = onDone,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
        ) {
            Text("Done", style = MaterialTheme.typography.labelLarge)
        }
    }
}
