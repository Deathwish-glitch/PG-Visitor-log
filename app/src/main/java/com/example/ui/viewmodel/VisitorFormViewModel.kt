package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.AppPreferences
import com.example.data.repository.PgRepository
import com.example.data.repository.SubmitOutcome
import com.example.domain.IstTimeFormatter
import com.example.domain.PgQrConfig
import com.example.domain.ResidentMovementValidator
import com.example.domain.ValidationResult
import com.example.domain.VisitorValidator
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

enum class PortalFormMode(val label: String) {
    RESIDENT_OUT_IN("Resident Out / In"),
    VISITOR("Guest Visitor")
}

data class VisitorFormUiState(
    val pgName: String = PgQrConfig.DEFAULT_PG_NAME,
    val cachedWebAppUrl: String = "",
    val activeMode: PortalFormMode = PortalFormMode.VISITOR,
    val scanCapturedIst: String = IstTimeFormatter.formatInputDateTimeIst(),
    // Guest Visitor fields
    val visitorName: String = "",
    val purpose: String = "",
    val residentRoom: String = "",
    val mobileNumber: String = "",
    val visitorCount: Int = 1,
    val vehicleNumber: String = "",
    val remarks: String = "",
    val privacyAcknowledged: Boolean = false,
    // Resident / Student Out-In fields (all mandatory)
    val studentName: String = "",
    val roomNumber: String = "",
    val residentMobileNumber: String = "",
    val residentId: String = "",
    val residentPurpose: String = "",
    val timeOutIst: String = IstTimeFormatter.formatInputDateTimeIst(),
    val timeInIst: String = IstTimeFormatter.formatInputDateTimeIst(),
    val expectedReturnTime: String = "",
    val residentPrivacyAcknowledged: Boolean = false,
    // Common submission state
    val honeypot: String = "",
    val fieldErrors: Map<String, String> = emptyMap(),
    val isSubmitting: Boolean = false,
    val submitError: String? = null,
    val successOutcome: SubmitOutcome? = null,
    val lastSubmittedMode: PortalFormMode? = null,
    val requestId: String = UUID.randomUUID().toString()
)

class VisitorFormViewModel(
    private val repository: PgRepository,
    private val preferences: AppPreferences,
    initialMode: PortalFormMode = PortalFormMode.VISITOR
) : ViewModel() {

    private val initialScanIst = IstTimeFormatter.formatInputDateTimeIst()
    private val _uiState = MutableStateFlow(
        VisitorFormUiState(
            activeMode = initialMode,
            scanCapturedIst = initialScanIst,
            timeOutIst = initialScanIst,
            timeInIst = initialScanIst
        )
    )
    val uiState: StateFlow<VisitorFormUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            preferences.cachedPgName.collect { name ->
                _uiState.update { it.copy(pgName = name) }
            }
        }
        viewModelScope.launch {
            preferences.cachedWebAppUrl.collect { url ->
                _uiState.update { it.copy(cachedWebAppUrl = url) }
            }
        }
    }

    fun resolveVisitorQrUrl(): String {
        return PgQrConfig.resolveCanonicalQrUrl(_uiState.value.cachedWebAppUrl)
    }

    fun selectMode(mode: PortalFormMode) {
        val nowIst = IstTimeFormatter.formatInputDateTimeIst()
        _uiState.update {
            it.copy(
                activeMode = mode,
                scanCapturedIst = nowIst,
                timeOutIst = if (it.timeOutIst.isBlank()) nowIst else it.timeOutIst,
                timeInIst = if (it.timeInIst.isBlank()) nowIst else it.timeInIst,
                fieldErrors = emptyMap(),
                submitError = null
            )
        }
    }

    fun refreshScanTimestamp() {
        val nowIst = IstTimeFormatter.formatInputDateTimeIst()
        _uiState.update {
            it.copy(
                scanCapturedIst = nowIst,
                timeOutIst = nowIst,
                timeInIst = nowIst,
                fieldErrors = it.fieldErrors - ResidentMovementValidator.FIELD_TIME_OUT - ResidentMovementValidator.FIELD_TIME_IN,
                submitError = null
            )
        }
    }

    // --- Guest Visitor Updaters ---
    fun updateVisitorName(value: String) {
        _uiState.update {
            it.copy(
                visitorName = value.take(80),
                fieldErrors = it.fieldErrors - VisitorValidator.FIELD_NAME,
                submitError = null
            )
        }
    }

    fun updatePurpose(value: String) {
        _uiState.update {
            it.copy(
                purpose = value,
                fieldErrors = it.fieldErrors - VisitorValidator.FIELD_PURPOSE - VisitorValidator.FIELD_REMARKS,
                submitError = null
            )
        }
    }

    fun updateResidentRoom(value: String) {
        _uiState.update {
            it.copy(
                residentRoom = value.take(100),
                fieldErrors = it.fieldErrors - VisitorValidator.FIELD_RESIDENT,
                submitError = null
            )
        }
    }

    fun updateMobileNumber(value: String) {
        val filtered = value.filter { it.isDigit() || it == '+' || it == ' ' || it == '-' }.take(16)
        _uiState.update {
            it.copy(
                mobileNumber = filtered,
                fieldErrors = it.fieldErrors - VisitorValidator.FIELD_MOBILE,
                submitError = null
            )
        }
    }

    fun incrementVisitorCount() {
        _uiState.update {
            val next = (it.visitorCount + 1).coerceAtMost(20)
            it.copy(
                visitorCount = next,
                fieldErrors = it.fieldErrors - VisitorValidator.FIELD_COUNT,
                submitError = null
            )
        }
    }

    fun decrementVisitorCount() {
        _uiState.update {
            val next = (it.visitorCount - 1).coerceAtLeast(1)
            it.copy(
                visitorCount = next,
                fieldErrors = it.fieldErrors - VisitorValidator.FIELD_COUNT,
                submitError = null
            )
        }
    }

    fun updateVehicleNumber(value: String) {
        _uiState.update {
            it.copy(
                vehicleNumber = value.uppercase().take(20),
                fieldErrors = it.fieldErrors - VisitorValidator.FIELD_VEHICLE,
                submitError = null
            )
        }
    }

    fun updateRemarks(value: String) {
        _uiState.update {
            it.copy(
                remarks = value.take(300),
                fieldErrors = it.fieldErrors - VisitorValidator.FIELD_REMARKS,
                submitError = null
            )
        }
    }

    fun updatePrivacyAcknowledged(checked: Boolean) {
        _uiState.update {
            it.copy(
                privacyAcknowledged = checked,
                fieldErrors = it.fieldErrors - VisitorValidator.FIELD_PRIVACY,
                submitError = null
            )
        }
    }

    // --- Resident / Student Out-In Updaters (All Mandatory) ---
    fun updateStudentName(value: String) {
        _uiState.update {
            it.copy(
                studentName = value.take(80),
                fieldErrors = it.fieldErrors - ResidentMovementValidator.FIELD_STUDENT_NAME,
                submitError = null
            )
        }
    }

    fun updateRoomNumber(value: String) {
        _uiState.update {
            it.copy(
                roomNumber = value.take(30),
                fieldErrors = it.fieldErrors - ResidentMovementValidator.FIELD_ROOM_NUMBER,
                submitError = null
            )
        }
    }

    fun updateResidentMobileNumber(value: String) {
        val filtered = value.filter { it.isDigit() || it == '+' || it == ' ' || it == '-' }.take(16)
        _uiState.update {
            it.copy(
                residentMobileNumber = filtered,
                fieldErrors = it.fieldErrors - ResidentMovementValidator.FIELD_MOBILE,
                submitError = null
            )
        }
    }

    fun updateResidentId(value: String) {
        _uiState.update {
            it.copy(
                residentId = value.take(40),
                fieldErrors = it.fieldErrors - ResidentMovementValidator.FIELD_RESIDENT_ID,
                submitError = null
            )
        }
    }

    fun updateResidentPurpose(value: String) {
        _uiState.update {
            it.copy(
                residentPurpose = value,
                fieldErrors = it.fieldErrors - ResidentMovementValidator.FIELD_PURPOSE,
                submitError = null
            )
        }
    }

    fun updateTimeOutIst(value: String) {
        _uiState.update {
            it.copy(
                timeOutIst = value.take(40),
                fieldErrors = it.fieldErrors - ResidentMovementValidator.FIELD_TIME_OUT,
                submitError = null
            )
        }
    }

    fun updateTimeInIst(value: String) {
        _uiState.update {
            it.copy(
                timeInIst = value.take(40),
                fieldErrors = it.fieldErrors - ResidentMovementValidator.FIELD_TIME_IN,
                submitError = null
            )
        }
    }

    fun updateExpectedReturnTime(value: String) {
        _uiState.update {
            it.copy(
                expectedReturnTime = value.take(60),
                fieldErrors = it.fieldErrors - ResidentMovementValidator.FIELD_EXPECTED_RETURN,
                submitError = null
            )
        }
    }

    fun updateResidentPrivacyAcknowledged(checked: Boolean) {
        _uiState.update {
            it.copy(
                residentPrivacyAcknowledged = checked,
                fieldErrors = it.fieldErrors - ResidentMovementValidator.FIELD_PRIVACY,
                submitError = null
            )
        }
    }

    fun submit(authenticatedUserId: String?, channel: String = "KIOSK") {
        val state = _uiState.value
        if (state.isSubmitting) return

        if (state.activeMode == PortalFormMode.RESIDENT_OUT_IN) {
            submitResidentMovement(authenticatedUserId, channel)
        } else {
            submitGuestVisitor(authenticatedUserId, channel)
        }
    }

    private fun submitGuestVisitor(authenticatedUserId: String?, channel: String) {
        val state = _uiState.value
        val validation = VisitorValidator.validate(
            visitorName = state.visitorName,
            purpose = state.purpose,
            residentRoom = state.residentRoom,
            mobileNumber = state.mobileNumber,
            visitorCount = state.visitorCount,
            vehicleNumber = state.vehicleNumber,
            remarks = state.remarks,
            privacyAcknowledged = state.privacyAcknowledged,
            honeypot = state.honeypot
        )

        if (validation is ValidationResult.Invalid) {
            _uiState.update {
                it.copy(
                    fieldErrors = validation.fieldErrors,
                    submitError = validation.summary
                )
            }
            return
        }

        val validForm = (validation as ValidationResult.Valid).value
        _uiState.update { it.copy(isSubmitting = true, submitError = null, fieldErrors = emptyMap()) }

        viewModelScope.launch {
            val webAppUrl = preferences.cachedWebAppUrl.first()
            val result = if (!authenticatedUserId.isNullOrBlank()) {
                repository.submitVisitorToFirestore(
                    userId = authenticatedUserId,
                    form = validForm,
                    requestId = state.requestId,
                    channel = channel,
                    webAppUrl = webAppUrl
                )
            } else {
                repository.submitVisitorOfflineOrExternal(
                    form = validForm,
                    requestId = state.requestId,
                    channel = channel,
                    webAppUrl = webAppUrl
                )
            }

            result.fold(
                onSuccess = { outcome ->
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            submitError = null,
                            successOutcome = outcome,
                            lastSubmittedMode = PortalFormMode.VISITOR
                        )
                    }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            submitError = err.localizedMessage
                                ?: "Unable to record registration. Please check your connection and retry."
                        )
                    }
                }
            )
        }
    }

    private fun submitResidentMovement(authenticatedUserId: String?, channel: String) {
        val state = _uiState.value
        val validation = ResidentMovementValidator.validate(
            studentName = state.studentName,
            roomNumber = state.roomNumber,
            mobileNumber = state.residentMobileNumber,
            residentId = state.residentId,
            purpose = state.residentPurpose,
            timeOutIst = state.timeOutIst,
            timeInIst = state.timeInIst,
            expectedReturnTime = state.expectedReturnTime,
            privacyAcknowledged = state.residentPrivacyAcknowledged,
            honeypot = state.honeypot
        )

        if (validation is ValidationResult.Invalid) {
            _uiState.update {
                it.copy(
                    fieldErrors = validation.fieldErrors,
                    submitError = validation.summary
                )
            }
            return
        }

        val validForm = (validation as ValidationResult.Valid).value
        _uiState.update { it.copy(isSubmitting = true, submitError = null, fieldErrors = emptyMap()) }

        viewModelScope.launch {
            val webAppUrl = preferences.cachedWebAppUrl.first()
            val result = if (!authenticatedUserId.isNullOrBlank()) {
                repository.submitResidentMovementToFirestore(
                    userId = authenticatedUserId,
                    form = validForm,
                    requestId = state.requestId,
                    channel = channel,
                    webAppUrl = webAppUrl
                )
            } else {
                repository.submitResidentMovementOfflineOrExternal(
                    form = validForm,
                    requestId = state.requestId,
                    channel = channel,
                    webAppUrl = webAppUrl
                )
            }

            result.fold(
                onSuccess = { outcome ->
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            submitError = null,
                            successOutcome = outcome,
                            lastSubmittedMode = PortalFormMode.RESIDENT_OUT_IN
                        )
                    }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            submitError = err.localizedMessage
                                ?: "Unable to record resident out/in log. Please retry."
                        )
                    }
                }
            )
        }
    }

    fun startNewRegistration() {
        val nowIst = IstTimeFormatter.formatInputDateTimeIst()
        _uiState.update { current ->
            VisitorFormUiState(
                pgName = current.pgName,
                cachedWebAppUrl = current.cachedWebAppUrl,
                activeMode = current.lastSubmittedMode ?: current.activeMode,
                scanCapturedIst = nowIst,
                timeOutIst = nowIst,
                timeInIst = nowIst,
                requestId = UUID.randomUUID().toString()
            )
        }
    }
}
