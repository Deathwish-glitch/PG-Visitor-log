package com.example.data.remote

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class QrServerHealthResult(
    val url: String,
    val isReachable: Boolean,
    val httpCode: Int?,
    val summary: String,
    val requiresLoginWall: Boolean = false
)

class AppsScriptClient {
    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    suspend fun checkQrServerHealth(url: String): QrServerHealthResult = withContext(Dispatchers.IO) {
        val trimmed = url.trim()
        if (!trimmed.startsWith("https://")) {
            return@withContext QrServerHealthResult(
                url = trimmed,
                isReachable = false,
                httpCode = null,
                summary = "URL must start with https:// for Google Lens and mobile browsers."
            )
        }
        try {
            val request = Request.Builder()
                .url(trimmed)
                .get()
                .header("User-Agent", "PGVisitorRegisterHealthCheck/1.0")
                .build()

            client.newCall(request).execute().use { response ->
                val finalHost = response.request.url.host.lowercase()
                val bodySnippet = response.body?.string()?.take(2048).orEmpty()
                val loginWall = finalHost.contains("accounts.google.com") ||
                    bodySnippet.contains("accounts.google.com/ServiceLogin", ignoreCase = true)

                when {
                    loginWall -> QrServerHealthResult(
                        url = trimmed,
                        isReachable = false,
                        httpCode = response.code,
                        requiresLoginWall = true,
                        summary = "Server redirected to Google Sign-In. Set Web App access to 'Anyone' so visitors do not need to log in."
                    )
                    response.code == 404 || bodySnippet.contains("Site Not Found", ignoreCase = true) -> QrServerHealthResult(
                        url = trimmed,
                        isReachable = false,
                        httpCode = 404,
                        summary = "Server returned HTTP 404 (Site Not Found). Hosting is not deployed at this URL yet."
                    )
                    response.isSuccessful -> QrServerHealthResult(
                        url = trimmed,
                        isReachable = true,
                        httpCode = response.code,
                        summary = "Live (HTTP ${response.code}) — Google Lens and mobile browsers can open this form."
                    )
                    else -> QrServerHealthResult(
                        url = trimmed,
                        isReachable = false,
                        httpCode = response.code,
                        summary = "Server returned HTTP ${response.code}. Check deployment or try an Apps Script /exec URL."
                    )
                }
            }
        } catch (e: Exception) {
            QrServerHealthResult(
                url = trimmed,
                isReachable = false,
                httpCode = null,
                summary = "Server unreachable: ${e.localizedMessage ?: "Network timeout or DNS error"}"
            )
        }
    }

    suspend fun postVisitorEntry(
        webAppUrl: String,
        entryId: String,
        requestId: String,
        visitorName: String,
        purpose: String,
        residentRoom: String,
        mobileNumber: String?,
        visitorCount: Int,
        vehicleNumber: String?,
        remarks: String?,
        channel: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val trimmedUrl = webAppUrl.trim()
        if (!trimmedUrl.startsWith("https://")) {
            return@withContext Result.failure(IllegalArgumentException("Web App URL must start with https://"))
        }
        try {
            val json = JSONObject().apply {
                put("entryType", "VISITOR")
                put("entryId", entryId)
                put("requestId", requestId)
                put("visitorName", visitorName)
                put("purpose", purpose)
                put("residentRoom", residentRoom)
                put("mobileNumber", mobileNumber ?: "")
                put("visitorCount", visitorCount)
                put("vehicleNumber", vehicleNumber ?: "")
                put("remarks", remarks ?: "")
                put("submissionChannel", channel)
                put("privacyAcknowledged", true)
            }
            val body = json.toString().toRequestBody("application/json; charset=utf-8".toMediaType())
            val request = Request.Builder()
                .url(trimmedUrl)
                .post(body)
                .build()

            client.newCall(request).execute().use { response ->
                if (response.isSuccessful) {
                    Result.success(Unit)
                } else {
                    Result.failure(IllegalStateException("Apps Script sync returned HTTP ${response.code}"))
                }
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun postResidentMovement(
        webAppUrl: String,
        entryId: String,
        requestId: String,
        studentName: String,
        roomNumber: String,
        mobileNumber: String,
        residentId: String,
        purpose: String,
        timeOutIst: String,
        timeInIst: String,
        expectedReturnTime: String,
        channel: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val trimmedUrl = webAppUrl.trim()
        if (!trimmedUrl.startsWith("https://")) {
            return@withContext Result.failure(IllegalArgumentException("Web App URL must start with https://"))
        }
        try {
            val json = JSONObject().apply {
                put("entryType", "RESIDENT")
                put("entryId", entryId)
                put("requestId", requestId)
                put("studentName", studentName)
                put("roomNumber", roomNumber)
                put("mobileNumber", mobileNumber)
                put("residentId", residentId)
                put("purpose", purpose)
                put("timeOutIst", timeOutIst)
                put("timeInIst", timeInIst)
                put("expectedReturnTime", expectedReturnTime)
                put("submissionChannel", channel)
                put("privacyAcknowledged", true)
            }
            val body = json.toString().toRequestBody("application/json; charset=utf-8".toMediaType())
            val request = Request.Builder()
                .url(trimmedUrl)
                .post(body)
                .build()

            client.newCall(request).execute().use { response ->
                if (response.isSuccessful) {
                    Result.success(Unit)
                } else {
                    Result.failure(IllegalStateException("Apps Script sync returned HTTP ${response.code}"))
                }
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
