package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.AppPreferences
import com.example.data.repository.PgRepository
import com.example.data.repository.SubmitOutcome
import com.example.domain.PgQrConfig
import com.example.domain.ValidationResult
import com.example.domain.VisitorValidator
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

data class VisitorFormUiState(
    val pgName: String = PgQrConfig.DEFAULT_PG_NAME,
    val cachedWebAppUrl: String = "",
    val visitorName: String = "",
    val purpose: String = "",
    val residentRoom: String = "",
    val mobileNumber: String = "",
    val visitorCount: Int = 1,
    val vehicleNumber: String = "",
    val remarks: String = "",
    val privacyAcknowledged: Boolean = false,
    val honeypot: String = "",
    val fieldErrors: Map<String, String> = emptyMap(),
    val isSubmitting: Boolean = false,
    val submitError: String? = null,
    val successOutcome: SubmitOutcome? = null,
    val requestId: String = UUID.randomUUID().toString()
)

class VisitorFormViewModel(
    private val repository: PgRepository,
    private val preferences: AppPreferences
) : ViewModel() {

    private val _uiState = MutableStateFlow(VisitorFormUiState())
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

    fun submit(authenticatedUserId: String?, channel: String = "KIOSK") {
        val state = _uiState.value
        if (state.isSubmitting) return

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
                            successOutcome = outcome
                        )
                    }
                },
                onFailure = { err ->
                    // Preserve form input and requestId for safe retry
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

    fun startNewRegistration() {
        _uiState.update { current ->
            VisitorFormUiState(
                pgName = current.pgName,
                cachedWebAppUrl = current.cachedWebAppUrl,
                requestId = UUID.randomUUID().toString()
            )
        }
    }
}
