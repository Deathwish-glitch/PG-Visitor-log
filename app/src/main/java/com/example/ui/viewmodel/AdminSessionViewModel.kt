package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * In-memory, process-scoped admin session state.
 * Always starts unverified on fresh app launch so cached Firebase Auth sessions
 * can never bypass the Start screen or accidentally land on the Admin Dashboard.
 */
data class AdminSessionState(
    val isSessionVerified: Boolean = false,
    val verifiedUid: String? = null,
    val verifiedAtMillis: Long = 0L,
    val authNotice: String? = null
) {
    fun canAccessAdmin(
        firebaseUid: String?,
        isAnonymous: Boolean,
        nowMillis: Long = System.currentTimeMillis(),
        maxSessionAgeMillis: Long = DEFAULT_MAX_SESSION_AGE_MILLIS
    ): Boolean {
        if (!isSessionVerified) return false
        if (verifiedUid.isNullOrBlank() || firebaseUid.isNullOrBlank()) return false
        if (isAnonymous) return false
        if (verifiedUid != firebaseUid) return false
        if (nowMillis - verifiedAtMillis > maxSessionAgeMillis) return false
        return true
    }

    companion object {
        // Require fresh verification after 8 hours or any app restart / Visitor Mode switch
        const val DEFAULT_MAX_SESSION_AGE_MILLIS = 8L * 60L * 60L * 1000L
    }
}

class AdminSessionViewModel : ViewModel() {

    private val _sessionState = MutableStateFlow(AdminSessionState())
    val sessionState: StateFlow<AdminSessionState> = _sessionState.asStateFlow()

    fun markAdminVerified(uid: String, nowMillis: Long = System.currentTimeMillis()) {
        if (uid.isBlank()) return
        _sessionState.value = AdminSessionState(
            isSessionVerified = true,
            verifiedUid = uid,
            verifiedAtMillis = nowMillis,
            authNotice = null
        )
    }

    fun revokeAdminSession(
        auth: FirebaseAuth? = null,
        notice: String? = null
    ) {
        auth?.signOut()
        _sessionState.value = AdminSessionState(
            isSessionVerified = false,
            verifiedUid = null,
            verifiedAtMillis = 0L,
            authNotice = notice
        )
    }

    fun clearAuthNotice() {
        _sessionState.update { it.copy(authNotice = null) }
    }
}
