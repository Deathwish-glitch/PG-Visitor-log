package com.example.data.remote

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit

class AppsScriptClient {
    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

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
}
