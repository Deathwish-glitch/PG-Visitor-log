package com.example

import com.example.ui.viewmodel.AdminSessionState
import com.example.ui.viewmodel.AdminSessionViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AdminSessionGuardTest {

    @Test
    fun freshSessionDeniesAdminAccessEvenWhenCachedFirebaseUidExists() {
        val state = AdminSessionState()
        assertFalse(
            state.canAccessAdmin(
                firebaseUid = "cached-owner-uid",
                isAnonymous = false
            )
        )
    }

    @Test
    fun verifiedSessionGrantsAccessForMatchingNonAnonymousUserWithinWindow() {
        val vm = AdminSessionViewModel()
        val now = 1_700_000_000_000L
        vm.markAdminVerified(uid = "owner-123", nowMillis = now)

        val state = vm.sessionState.value
        assertTrue(
            state.canAccessAdmin(
                firebaseUid = "owner-123",
                isAnonymous = false,
                nowMillis = now + 60_000L
            )
        )
    }

    @Test
    fun anonymousUsersAreAlwaysDeniedAdminAccess() {
        val vm = AdminSessionViewModel()
        val now = 1_700_000_000_000L
        vm.markAdminVerified(uid = "anon-uid", nowMillis = now)

        assertFalse(
            vm.sessionState.value.canAccessAdmin(
                firebaseUid = "anon-uid",
                isAnonymous = true,
                nowMillis = now + 1_000L
            )
        )
    }

    @Test
    fun uidMismatchDeniesAdminAccess() {
        val vm = AdminSessionViewModel()
        val now = 1_700_000_000_000L
        vm.markAdminVerified(uid = "owner-123", nowMillis = now)

        assertFalse(
            vm.sessionState.value.canAccessAdmin(
                firebaseUid = "other-user-999",
                isAnonymous = false,
                nowMillis = now + 1_000L
            )
        )
    }

    @Test
    fun expiredAdminSessionDeniesAccess() {
        val vm = AdminSessionViewModel()
        val start = 1_700_000_000_000L
        vm.markAdminVerified(uid = "owner-123", nowMillis = start)

        val afterExpiry = start + AdminSessionState.DEFAULT_MAX_SESSION_AGE_MILLIS + 1L
        assertFalse(
            vm.sessionState.value.canAccessAdmin(
                firebaseUid = "owner-123",
                isAnonymous = false,
                nowMillis = afterExpiry
            )
        )
    }

    @Test
    fun revokeSessionClearsVerificationAndStoresNotice() {
        val vm = AdminSessionViewModel()
        vm.markAdminVerified(uid = "owner-123", nowMillis = 1_700_000_000_000L)
        vm.revokeAdminSession(notice = "Admin sign-in required.")

        val state = vm.sessionState.value
        assertFalse(state.isSessionVerified)
        assertNull(state.verifiedUid)
        assertEquals("Admin sign-in required.", state.authNotice)
        assertFalse(
            state.canAccessAdmin(
                firebaseUid = "owner-123",
                isAnonymous = false,
                nowMillis = 1_700_000_001_000L
            )
        )
    }
}
