package com.example

import com.example.domain.PgQrConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PgQrConfigTest {

    @Test
    fun defaultPgNameIsShriGaneshBoysPg() {
        assertEquals("Shri Ganesh Boys PG", PgQrConfig.DEFAULT_PG_NAME)
        assertEquals("Shri Ganesh Boys PG", PgQrConfig.normalizePgName(null))
        assertEquals("Shri Ganesh Boys PG", PgQrConfig.normalizePgName(""))
        assertEquals("Shri Ganesh Boys PG", PgQrConfig.normalizePgName("Green View PG"))
        assertEquals("Custom Hostels", PgQrConfig.normalizePgName("Custom Hostels"))
    }

    @Test
    fun canonicalQrUrlRemainsConsistentAcrossCallsAndWithoutConfiguredWebUrl() {
        val fromBlank = PgQrConfig.resolveCanonicalQrUrl("")
        val fromNull = PgQrConfig.resolveCanonicalQrUrl(null)
        val fromSpaces = PgQrConfig.resolveCanonicalQrUrl("   ")

        assertEquals(PgQrConfig.CANONICAL_QR_URL, fromBlank)
        assertEquals(fromBlank, fromNull)
        assertEquals(fromBlank, fromSpaces)
        assertTrue(fromBlank.startsWith("https://"))
    }

    @Test
    fun configuredPublicHttpsUrlIsPreservedVerbatimWithoutMutatingQueryParams() {
        val appsScriptUrl = "https://script.google.com/macros/s/AKfycb123/exec"
        assertTrue(PgQrConfig.isValidPublicHttpsUrl(appsScriptUrl))
        assertEquals(appsScriptUrl, PgQrConfig.resolveCanonicalQrUrl(appsScriptUrl))
    }

    @Test
    fun rejectsBrokenPreviewUrlsAndNonHttpsUrls() {
        assertFalse(PgQrConfig.isValidPublicHttpsUrl("https://ais-pre-abc123.asia-east1.run.app"))
        assertFalse(PgQrConfig.isValidPublicHttpsUrl("http://example.com/form"))
        assertFalse(PgQrConfig.isValidPublicHttpsUrl("pgvisitor://register"))
        assertEquals(
            PgQrConfig.CANONICAL_QR_URL,
            PgQrConfig.resolveCanonicalQrUrl("https://ais-pre-abc123.asia-east1.run.app")
        )
    }
}
