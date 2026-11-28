package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.outlined.AccessTime
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.MeetingRoom
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.domain.ResidentLeavePurpose
import com.example.domain.ResidentMovementValidator
import com.example.ui.theme.SuccessContainer
import com.example.ui.theme.SuccessEmerald
import com.example.ui.viewmodel.VisitorFormUiState
import com.example.ui.viewmodel.VisitorFormViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ResidentMovementFormContent(
    state: VisitorFormUiState,
    viewModel: VisitorFormViewModel,
    fieldColors: TextFieldColors,
    authenticatedUserId: String?,
    channel: String
) {
    var purposeExpanded by remember { mutableStateOf(false) }
    val returnQuickPresets = listOf("In 1 hr", "In 2 hrs", "08:00 PM Today", "10:00 PM Today", "Tomorrow Morning")

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Column {
            Text(
                text = "Resident / Student Out-In Log",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "All fields are mandatory. Time Out & Time In are auto-filled from your QR scan time.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Surface(
            shape = RoundedCornerShape(12.dp),
            color = SuccessContainer,
            border = BorderStroke(1.dp, SuccessEmerald.copy(alpha = 0.25f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "QR Scan Time Auto-Captured (IST)",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = SuccessEmerald
                    )
                    Text(
                        text = state.scanCapturedIst,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                IconButton(
                    onClick = viewModel::refreshScanTimestamp,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("refresh_scan_time_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "Refresh scan date-time",
                        tint = SuccessEmerald
                    )
                }
            }
        }

        OutlinedTextField(
            value = state.studentName,
            onValueChange = viewModel::updateStudentName,
            label = { Text("Resident / Student Full Name *") },
            placeholder = { Text("Enter full name") },
            leadingIcon = { Icon(Icons.Outlined.Person, contentDescription = null) },
            isError = state.fieldErrors.containsKey(ResidentMovementValidator.FIELD_STUDENT_NAME),
            supportingText = state.fieldErrors[ResidentMovementValidator.FIELD_STUDENT_NAME]?.let { msg -> { Text(msg) } },
            singleLine = true,
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Words,
                imeAction = ImeAction.Next
            ),
            shape = RoundedCornerShape(12.dp),
            colors = fieldColors,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("resident_student_name_input")
        )

        OutlinedTextField(
            value = state.roomNumber,
            onValueChange = viewModel::updateRoomNumber,
            label = { Text("Room Number *") },
            placeholder = { Text("e.g. B-204") },
            leadingIcon = { Icon(Icons.Outlined.MeetingRoom, contentDescription = null) },
            isError = state.fieldErrors.containsKey(ResidentMovementValidator.FIELD_ROOM_NUMBER),
            supportingText = state.fieldErrors[ResidentMovementValidator.FIELD_ROOM_NUMBER]?.let { msg -> { Text(msg) } },
            singleLine = true,
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Characters,
                imeAction = ImeAction.Next
            ),
            shape = RoundedCornerShape(12.dp),
            colors = fieldColors,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("resident_room_number_input")
        )

        OutlinedTextField(
            value = state.residentId,
            onValueChange = viewModel::updateResidentId,
            label = { Text("Student / PG ID Number *") },
            placeholder = { Text("e.g. STU-2026-104 or Roll No") },
            leadingIcon = { Icon(Icons.Outlined.Badge, contentDescription = null) },
            isError = state.fieldErrors.containsKey(ResidentMovementValidator.FIELD_RESIDENT_ID),
            supportingText = state.fieldErrors[ResidentMovementValidator.FIELD_RESIDENT_ID]?.let { msg -> { Text(msg) } },
            singleLine = true,
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Characters,
                imeAction = ImeAction.Next
            ),
            shape = RoundedCornerShape(12.dp),
            colors = fieldColors,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("resident_id_input")
        )

        OutlinedTextField(
            value = state.residentMobileNumber,
            onValueChange = viewModel::updateResidentMobileNumber,
            label = { Text("Mobile Number *") },
            placeholder = { Text("10-digit Indian mobile number") },
            prefix = { Text("+91 ") },
            leadingIcon = { Icon(Icons.Outlined.Phone, contentDescription = null) },
            isError = state.fieldErrors.containsKey(ResidentMovementValidator.FIELD_MOBILE),
            supportingText = state.fieldErrors[ResidentMovementValidator.FIELD_MOBILE]?.let { msg -> { Text(msg) } },
            singleLine = true,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Phone,
                imeAction = ImeAction.Next
            ),
            shape = RoundedCornerShape(12.dp),
            colors = fieldColors,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("resident_mobile_input")
        )

        ExposedDropdownMenuBox(
            expanded = purposeExpanded,
            onExpandedChange = { purposeExpanded = !purposeExpanded }
        ) {
            OutlinedTextField(
                value = state.residentPurpose,
                onValueChange = {},
                readOnly = true,
                label = { Text("Purpose for Leaving PG *") },
                placeholder = { Text("Select purpose") },
                leadingIcon = { Icon(Icons.Outlined.Description, contentDescription = null) },
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = purposeExpanded) },
                isError = state.fieldErrors.containsKey(ResidentMovementValidator.FIELD_PURPOSE),
                supportingText = state.fieldErrors[ResidentMovementValidator.FIELD_PURPOSE]?.let { msg -> { Text(msg) } },
                shape = RoundedCornerShape(12.dp),
                colors = fieldColors,
                modifier = Modifier
                    .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                    .fillMaxWidth()
                    .testTag("resident_purpose_dropdown")
            )
            ExposedDropdownMenu(
                expanded = purposeExpanded,
                onDismissRequest = { purposeExpanded = false },
                containerColor = MaterialTheme.colorScheme.surface
            ) {
                ResidentLeavePurpose.allLabels.forEach { label ->
                    DropdownMenuItem(
                        text = { Text(label) },
                        onClick = {
                            viewModel.updateResidentPurpose(label)
                            purposeExpanded = false
                        }
                    )
                }
            }
        }

        OutlinedTextField(
            value = state.timeOutIst,
            onValueChange = viewModel::updateTimeOutIst,
            label = { Text("Time Out (Auto-filled on Scan) *") },
            leadingIcon = { Icon(Icons.Outlined.AccessTime, contentDescription = null) },
            trailingIcon = {
                IconButton(onClick = viewModel::refreshScanTimestamp) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "Reset Time Out to now")
                }
            },
            isError = state.fieldErrors.containsKey(ResidentMovementValidator.FIELD_TIME_OUT),
            supportingText = state.fieldErrors[ResidentMovementValidator.FIELD_TIME_OUT]?.let { msg -> { Text(msg) } },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            colors = fieldColors,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("resident_time_out_input")
        )

        OutlinedTextField(
            value = state.timeInIst,
            onValueChange = viewModel::updateTimeInIst,
            label = { Text("Time In (Auto-filled on Scan) *") },
            leadingIcon = { Icon(Icons.Outlined.AccessTime, contentDescription = null) },
            trailingIcon = {
                IconButton(onClick = viewModel::refreshScanTimestamp) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "Reset Time In to now")
                }
            },
            isError = state.fieldErrors.containsKey(ResidentMovementValidator.FIELD_TIME_IN),
            supportingText = state.fieldErrors[ResidentMovementValidator.FIELD_TIME_IN]?.let { msg -> { Text(msg) } },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            colors = fieldColors,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("resident_time_in_input")
        )

        OutlinedTextField(
            value = state.expectedReturnTime,
            onValueChange = viewModel::updateExpectedReturnTime,
            label = { Text("Expected Return Time *") },
            placeholder = { Text("e.g. 08:30 PM Today") },
            leadingIcon = { Icon(Icons.Outlined.Schedule, contentDescription = null) },
            isError = state.fieldErrors.containsKey(ResidentMovementValidator.FIELD_EXPECTED_RETURN),
            supportingText = state.fieldErrors[ResidentMovementValidator.FIELD_EXPECTED_RETURN]?.let { msg -> { Text(msg) } },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            shape = RoundedCornerShape(12.dp),
            colors = fieldColors,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("resident_expected_return_input")
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            returnQuickPresets.forEach { preset ->
                FilterChip(
                    selected = state.expectedReturnTime == preset,
                    onClick = { viewModel.updateExpectedReturnTime(preset) },
                    label = { Text(preset, maxLines = 1, softWrap = false) }
                )
            }
        }

        Card(
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            border = if (state.fieldErrors.containsKey(ResidentMovementValidator.FIELD_PRIVACY)) {
                BorderStroke(1.dp, MaterialTheme.colorScheme.error)
            } else {
                null
            },
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .clickable { viewModel.updateResidentPrivacyAcknowledged(!state.residentPrivacyAcknowledged) }
        ) {
            Row(
                modifier = Modifier.padding(12.dp),
                verticalAlignment = Alignment.Top
            ) {
                Checkbox(
                    checked = state.residentPrivacyAcknowledged,
                    onCheckedChange = viewModel::updateResidentPrivacyAcknowledged,
                    modifier = Modifier.testTag("resident_privacy_checkbox")
                )
                Spacer(modifier = Modifier.width(6.dp))
                Column {
                    Text(
                        text = "I confirm all details are accurate for Shri Ganesh Boys PG safety and attendance register. *",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    state.fieldErrors[ResidentMovementValidator.FIELD_PRIVACY]?.let { errMsg ->
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = errMsg,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }

        if (!state.submitError.isNullOrBlank()) {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = state.submitError,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }

        Button(
            onClick = { viewModel.submit(authenticatedUserId = authenticatedUserId, channel = channel) },
            enabled = !state.isSubmitting,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .testTag("submit_resident_movement_button")
        ) {
            if (state.isSubmitting) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    color = MaterialTheme.colorScheme.onPrimary,
                    strokeWidth = 2.dp
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text("Recording Out-In Entry...", style = MaterialTheme.typography.labelLarge)
            } else {
                Text("Submit Resident Out / In", style = MaterialTheme.typography.labelLarge)
                Spacer(modifier = Modifier.width(8.dp))
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}
