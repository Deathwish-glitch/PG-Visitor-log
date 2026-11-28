package com.example.domain

import java.net.URI

/**
 * Single source of truth for PG identity and the permanent, unchanging entrance QR target URL.
 * Keeping the QR URL constant ensures every displayed, shared, and downloaded QR code matches
 * and never invalidates printed entrance posters.
 */
object PgQrConfig {
    const val DEFAULT_PG_NAME = "Shri Ganesh Boys PG"
    const val LEGACY_PLACEHOLDER_PG_NAME = "Green View PG"

    const val CANONICAL_HOST = "gen-lang-client-0828007517.web.app"
    const val CANONICAL_ALT_HOST = "gen-lang-client-0828007517.firebaseapp.com"
    const val CANONICAL_PATH = "/register"
    const val CANONICAL_QR_URL = "https://$CANONICAL_HOST$CANONICAL_PATH"
    const val CANONICAL_DEEP_LINK = "pgvisitor://register"

    fun normalizePgName(raw: String?): String {
        val trimmed = raw?.trim().orEmpty()
        if (trimmed.isEmpty() || trimmed.equals(LEGACY_PLACEHOLDER_PG_NAME, ignoreCase = true)) {
            return DEFAULT_PG_NAME
        }
        return trimmed
    }

    fun isValidPublicHttpsUrl(url: String?): Boolean {
        val trimmed = url?.trim().orEmpty()
        if (!trimmed.startsWith("https://", ignoreCase = true)) return false
        val lower = trimmed.lowercase()
        // Reject AI Studio IDE preview URLs that require AI Studio auth and do not host the visitor form
        if (lower.contains(".run.app") && (lower.contains("ais-dev-") || lower.contains("ais-pre-"))) {
            return false
        }
        val parsed = runCatching { URI(trimmed) }.getOrNull() ?: return false
        return !parsed.host.isNullOrBlank()
    }

    /**
     * Resolves ONE consistent QR target URL across Admin QR tab, Visitor screen, PNG download,
     * Poster share, and SVG export. Never injects dynamic user UIDs or mutable PG name params.
     */
    fun resolveCanonicalQrUrl(configuredWebUrl: String? = null): String {
        val trimmed = configuredWebUrl?.trim().orEmpty()
        return if (isValidPublicHttpsUrl(trimmed)) {
            trimmed
        } else {
            CANONICAL_QR_URL
        }
    }
}
