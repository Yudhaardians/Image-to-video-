package com.example.data.video

import android.content.Context
import android.util.Base64
import com.example.data.model.AspectRatioOption
import com.example.data.model.AudioMode
import com.example.data.model.GenerationStep
import com.example.data.model.ResolutionOption
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit

object VideoProviderRegistry {
    val adapters: List<VideoProviderAdapter> = listOf(
        GeminiOmniAdapter(),
        VeoLongRunningAdapter(),
        CustomRestVideoAdapter()
    )

    fun getAdapter(providerId: String): VideoProviderAdapter =
        adapters.firstOrNull { it.providerId == providerId } ?: adapters.first()
}

internal object VideoHttpSupport {
    val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()

    val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(120, TimeUnit.SECONDS)
            .writeTimeout(60, TimeUnit.SECONDS)
            .build()
    }

    fun cacheBase64Video(context: Context, base64Data: String): String {
        val bytes = Base64.decode(base64Data, Base64.DEFAULT)
        val dir = File(context.cacheDir, "videos").apply { if (!exists()) mkdirs() }
        val outFile = File(dir, "motion_${System.currentTimeMillis()}.mp4")
        FileOutputStream(outFile).use { it.write(bytes) }
        return outFile.absolutePath
    }

    fun downloadVideoToCache(context: Context, url: String, apiKey: String): String {
        val requestBuilder = Request.Builder().url(url)
        if (apiKey.isNotBlank() && url.contains("googleapis.com", ignoreCase = true)) {
            requestBuilder.addHeader("x-goog-api-key", apiKey)
        }
        client.newCall(requestBuilder.build()).execute().use { response ->
            if (!response.isSuccessful) {
                throw IllegalStateException("Failed to download generated video (HTTP ${response.code}).")
            }
            val body = response.body ?: throw IllegalStateException("Empty video download body.")
            val dir = File(context.cacheDir, "videos").apply { if (!exists()) mkdirs() }
            val outFile = File(dir, "motion_${System.currentTimeMillis()}.mp4")
            body.byteStream().use { input ->
                FileOutputStream(outFile).use { output ->
                    input.copyTo(output)
                }
            }
            return outFile.absolutePath
        }
    }

    fun parseApiError(code: Int, rawBody: String): String {
        return try {
            val json = JSONObject(rawBody)
            val errObj = json.optJSONObject("error")
            val msg = errObj?.optString("message").orEmpty().ifBlank { rawBody.take(240) }
            when (code) {
                401, 403 -> "Authentication failed (HTTP $code): $msg"
                404 -> "Model or endpoint not found (HTTP 404): $msg"
                429 -> "Quota or rate limit reached (HTTP 429): $msg"
                else -> "Video API error (HTTP $code): $msg"
            }
        } catch (_: Exception) {
            "Video API error (HTTP $code): ${rawBody.take(220)}"
        }
    }
}

/**
 * Adapter 1 (Default): Google Gemini Omni 1.2 Flash via Gemini Interactions API (/v1beta/interactions).
 * Active successor in Gemini API following Veo preview sunset, supporting Image-to-Video & multi-turn edits.
 */
class GeminiOmniAdapter : VideoProviderAdapter {
    override val providerId: String = "gemini_omni"
    override val displayName: String = "Google Gemini Omni (Interactions API)"
    override val description: String = "Active Gemini API video engine with Image-to-Video, native audio, and multi-turn editing."
    override val defaultBaseUrl: String = "https://generativelanguage.googleapis.com"

    override val capabilities = VideoProviderCapabilities(
        supportedModels = listOf("gemini-omni-1.2-flash", "gemini-omni-1.1-flash"),
        supportedAspectRatios = listOf(
            AspectRatioOption.LANDSCAPE_16_9,
            AspectRatioOption.PORTRAIT_9_16,
            AspectRatioOption.SQUARE_1_1
        ),
        supportedDurationsSeconds = listOf(5, 8, 10, 15),
        supportedResolutions = listOf(ResolutionOption.HD_720P, ResolutionOption.FHD_1080P),
        supportsNativeAudio = true,
        supportsMultiTurnVideoEdit = true,
        maxVariations = 1
    )

    override suspend fun testConnection(config: VideoProviderConfig): Result<ConnectionTestResult> =
        withContext(Dispatchers.IO) {
            try {
                if (config.apiKey.isBlank()) {
                    return@withContext Result.failure(IllegalStateException("Video API key is not configured."))
                }
                val start = System.currentTimeMillis()
                val base = config.baseUrl.ifBlank { defaultBaseUrl }.trimEnd('/')
                val request = Request.Builder()
                    .url("$base/v1beta/models")
                    .addHeader("x-goog-api-key", config.apiKey)
                    .get()
                    .build()

                VideoHttpSupport.client.newCall(request).execute().use { resp ->
                    val elapsed = System.currentTimeMillis() - start
                    val bodyStr = resp.body?.string().orEmpty()
                    if (!resp.isSuccessful) {
                        return@withContext Result.failure(
                            IllegalStateException(VideoHttpSupport.parseApiError(resp.code, bodyStr))
                        )
                    }
                    val models = mutableListOf<String>()
                    val arr = JSONObject(bodyStr).optJSONArray("models")
                    if (arr != null) {
                        for (i in 0 until arr.length()) {
                            val name = arr.optJSONObject(i)?.optString("name")?.removePrefix("models/").orEmpty()
                            if (name.contains("omni", ignoreCase = true) || name.contains("veo", ignoreCase = true)) {
                                models.add(name)
                            }
                        }
                    }
                    Result.success(
                        ConnectionTestResult(
                            isConnected = true,
                            latencyMs = elapsed,
                            statusMessage = "Connected to Gemini API (${elapsed}ms)",
                            availableModels = models.ifEmpty { capabilities.supportedModels }
                        )
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    override suspend fun generateVideo(
        context: Context,
        request: VideoGenerationRequest,
        config: VideoProviderConfig,
        onStatus: (GenerationStep, String) -> Unit
    ): Result<VideoGenerationResult> = withContext(Dispatchers.IO) {
        try {
            if (config.apiKey.isBlank()) {
                return@withContext Result.failure(
                    IllegalStateException("Video Generation API key is not configured. Open AI Settings to connect your key.")
                )
            }
            val base = config.baseUrl.ifBlank { defaultBaseUrl }.trimEnd('/')
            val inputArray = JSONArray().apply {
                put(JSONObject().put("text", buildPromptWithAudio(request)))
                put(
                    JSONObject().put(
                        "inline_data",
                        JSONObject()
                            .put("mime_type", request.imageMimeType)
                            .put("data", request.imageBase64)
                    )
                )
            }

            val responseFormat = JSONObject()
                .put("type", "video")
                .put("duration", "${request.durationSeconds}s")
                .put("resolution", request.resolution.value)
                .put("aspect_ratio", request.aspectRatio.value)

            val payload = JSONObject()
                .put("model", config.modelName)
                .put("input", inputArray)
                .put("response_format", responseFormat)

            if (!request.previousInteractionId.isNullOrBlank()) {
                payload.put("previous_interaction_id", request.previousInteractionId)
            }

            onStatus(GenerationStep.GENERATING_VIDEO, "Submitting job to ${config.modelName}...")
            val httpReq = Request.Builder()
                .url("$base/v1beta/interactions")
                .addHeader("x-goog-api-key", config.apiKey)
                .addHeader("Content-Type", "application/json")
                .post(payload.toString().toRequestBody(VideoHttpSupport.JSON_MEDIA_TYPE))
                .build()

            var interactionJson: JSONObject
            VideoHttpSupport.client.newCall(httpReq).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    return@withContext Result.failure(
                        IllegalStateException(VideoHttpSupport.parseApiError(resp.code, raw))
                    )
                }
                interactionJson = JSONObject(raw)
            }

            val interactionId = interactionJson.optString("id").ifBlank { null }
            var status = interactionJson.optString("status").lowercase()
            var pollCount = 0
            while ((status == "in_progress" || status == "processing" || status == "pending") &&
                interactionId != null && pollCount < 45
            ) {
                pollCount++
                onStatus(GenerationStep.GENERATING_VIDEO, "Rendering video frames (poll $pollCount)...")
                delay(4000L)
                val pollReq = Request.Builder()
                    .url("$base/v1beta/interactions/$interactionId")
                    .addHeader("x-goog-api-key", config.apiKey)
                    .get()
                    .build()
                VideoHttpSupport.client.newCall(pollReq).execute().use { pollResp ->
                    val rawPoll = pollResp.body?.string().orEmpty()
                    if (!pollResp.isSuccessful) {
                        return@withContext Result.failure(
                            IllegalStateException(VideoHttpSupport.parseApiError(pollResp.code, rawPoll))
                        )
                    }
                    interactionJson = JSONObject(rawPoll)
                    status = interactionJson.optString("status").lowercase()
                }
            }

            if (status == "failed" || status == "error") {
                val errMsg = interactionJson.optJSONObject("error")?.optString("message")
                    ?: "Video generation job failed on provider."
                return@withContext Result.failure(IllegalStateException(errMsg))
            }

            onStatus(GenerationStep.FINALIZING, "Downloading rendered MP4 stream...")
            val extracted = extractVideoFromInteraction(context, interactionJson, config.apiKey)
                ?: return@withContext Result.failure(
                    IllegalStateException("Provider completed without a playable video payload.")
                )

            Result.success(
                VideoGenerationResult(
                    localVideoPath = extracted.first,
                    remoteVideoUri = extracted.second,
                    interactionId = interactionId,
                    modelUsed = config.modelName,
                    providerId = providerId,
                    revisionCapabilityNote = if (interactionId != null) {
                        "Multi-turn conversational video editing active (session linked)."
                    } else null
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun extractVideoFromInteraction(
        context: Context,
        json: JSONObject,
        apiKey: String
    ): Pair<String, String?>? {
        val outputVideo = json.optJSONObject("output_video")
        if (outputVideo != null) {
            val data = outputVideo.optString("data")
            if (data.isNotBlank()) {
                return VideoHttpSupport.cacheBase64Video(context, data) to null
            }
            val uri = outputVideo.optString("uri")
            if (uri.isNotBlank()) {
                return VideoHttpSupport.downloadVideoToCache(context, uri, apiKey) to uri
            }
        }
        val outputs = json.optJSONArray("outputs")
        if (outputs != null) {
            for (i in 0 until outputs.length()) {
                val item = outputs.optJSONObject(i) ?: continue
                val data = item.optString("data").ifBlank {
                    item.optJSONObject("inline_data")?.optString("data").orEmpty()
                }
                if (data.isNotBlank()) {
                    return VideoHttpSupport.cacheBase64Video(context, data) to null
                }
                val uri = item.optString("uri").ifBlank {
                    item.optJSONObject("file_data")?.optString("file_uri").orEmpty()
                }
                if (uri.isNotBlank()) {
                    return VideoHttpSupport.downloadVideoToCache(context, uri, apiKey) to uri
                }
            }
        }
        return null
    }

    private fun buildPromptWithAudio(request: VideoGenerationRequest): String {
        return when (request.audioMode) {
            AudioMode.NATIVE_AI -> "${request.prompt} Include realistic synchronized native audio and foley."
            AudioMode.AMBIENT -> "${request.prompt} Include subtle natural ambient soundscape."
            AudioMode.NO_AUDIO -> "${request.prompt} Silent visual clip with no audio."
        }
    }
}

/**
 * Adapter 2: Google Veo 3.1 / 3.0 (:predictLongRunning) for Vertex AI / enterprise-compatible endpoints.
 */
class VeoLongRunningAdapter : VideoProviderAdapter {
    override val providerId: String = "veo_ga"
    override val displayName: String = "Google Veo 3.1 (Long-Running API)"
    override val description: String = "Veo GA/Vertex :predictLongRunning video synthesis with operation polling."
    override val defaultBaseUrl: String = "https://generativelanguage.googleapis.com"

    override val capabilities = VideoProviderCapabilities(
        supportedModels = listOf("veo-3.1-generate-001", "veo-3.1-fast-generate-001", "veo-3.0-generate-001"),
        supportedAspectRatios = listOf(AspectRatioOption.LANDSCAPE_16_9, AspectRatioOption.PORTRAIT_9_16),
        supportedDurationsSeconds = listOf(4, 6, 8),
        supportedResolutions = listOf(
            ResolutionOption.HD_720P,
            ResolutionOption.FHD_1080P,
            ResolutionOption.UHD_4K
        ),
        supportsNativeAudio = true,
        supportsMultiTurnVideoEdit = false,
        maxVariations = 2
    )

    override suspend fun testConnection(config: VideoProviderConfig): Result<ConnectionTestResult> =
        GeminiOmniAdapter().testConnection(config)

    override suspend fun generateVideo(
        context: Context,
        request: VideoGenerationRequest,
        config: VideoProviderConfig,
        onStatus: (GenerationStep, String) -> Unit
    ): Result<VideoGenerationResult> = withContext(Dispatchers.IO) {
        try {
            if (config.apiKey.isBlank()) {
                return@withContext Result.failure(
                    IllegalStateException("Video Generation API key is not configured. Open AI Settings to add your key.")
                )
            }
            val base = config.baseUrl.ifBlank { defaultBaseUrl }.trimEnd('/')
            val endpoint = if (base.contains("aiplatform.googleapis.com")) {
                "$base/models/${config.modelName}:predictLongRunning"
            } else {
                "$base/v1beta/models/${config.modelName}:predictLongRunning"
            }

            val instance = JSONObject()
                .put("prompt", request.prompt)
                .put(
                    "image",
                    JSONObject()
                        .put("bytesBase64Encoded", request.imageBase64)
                        .put("mimeType", request.imageMimeType)
                )

            val parameters = JSONObject()
                .put("aspectRatio", request.aspectRatio.value)
                .put("durationSeconds", request.durationSeconds)
                .put("resolution", request.resolution.value)
                .put("sampleCount", request.sampleCount.coerceIn(1, capabilities.maxVariations))

            val payload = JSONObject()
                .put("instances", JSONArray().put(instance))
                .put("parameters", parameters)

            onStatus(GenerationStep.GENERATING_VIDEO, "Dispatching ${config.modelName} job...")
            val postReq = Request.Builder()
                .url(endpoint)
                .addHeader("x-goog-api-key", config.apiKey)
                .addHeader("Content-Type", "application/json")
                .post(payload.toString().toRequestBody(VideoHttpSupport.JSON_MEDIA_TYPE))
                .build()

            val opName: String
            VideoHttpSupport.client.newCall(postReq).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    return@withContext Result.failure(
                        IllegalStateException(VideoHttpSupport.parseApiError(resp.code, raw))
                    )
                }
                opName = JSONObject(raw).optString("name")
            }

            if (opName.isBlank()) {
                return@withContext Result.failure(IllegalStateException("Provider did not return an operation ID."))
            }

            var opJson = JSONObject()
            var done = false
            var poll = 0
            while (!done && poll < 60) {
                poll++
                onStatus(GenerationStep.GENERATING_VIDEO, "Veo rendering in progress (check $poll)...")
                delay(5000L)
                val pollUrl = if (opName.startsWith("http")) opName else "$base/v1beta/$opName"
                val pollReq = Request.Builder()
                    .url(pollUrl)
                    .addHeader("x-goog-api-key", config.apiKey)
                    .get()
                    .build()
                VideoHttpSupport.client.newCall(pollReq).execute().use { resp ->
                    val raw = resp.body?.string().orEmpty()
                    if (!resp.isSuccessful) {
                        return@withContext Result.failure(
                            IllegalStateException(VideoHttpSupport.parseApiError(resp.code, raw))
                        )
                    }
                    opJson = JSONObject(raw)
                    done = opJson.optBoolean("done", false)
                }
            }

            if (!done) {
                return@withContext Result.failure(IllegalStateException("Video generation timed out while polling operation."))
            }
            if (opJson.has("error")) {
                val msg = opJson.optJSONObject("error")?.optString("message") ?: "Veo generation failed."
                return@withContext Result.failure(IllegalStateException(msg))
            }

            onStatus(GenerationStep.FINALIZING, "Downloading generated MP4...")
            val responseObj = opJson.optJSONObject("response") ?: JSONObject()
            val videoUri = responseObj
                .optJSONObject("generateVideoResponse")
                ?.optJSONArray("generatedSamples")
                ?.optJSONObject(0)
                ?.optJSONObject("video")
                ?.optString("uri")
                ?.ifBlank { null }
                ?: responseObj.optJSONArray("videos")?.optJSONObject(0)?.optString("gcsUri")?.ifBlank { null }

            val base64Bytes = responseObj.optJSONArray("videos")
                ?.optJSONObject(0)
                ?.optString("bytesBase64Encoded")
                ?.ifBlank { null }

            val localPath = when {
                base64Bytes != null -> VideoHttpSupport.cacheBase64Video(context, base64Bytes)
                videoUri != null -> VideoHttpSupport.downloadVideoToCache(context, videoUri, config.apiKey)
                else -> return@withContext Result.failure(
                    IllegalStateException("Operation completed without downloadable video URI or bytes.")
                )
            }

            Result.success(
                VideoGenerationResult(
                    localVideoPath = localPath,
                    remoteVideoUri = videoUri,
                    interactionId = null,
                    modelUsed = config.modelName,
                    providerId = providerId,
                    revisionCapabilityNote = "Veo uses reference-image regeneration for conversational revisions."
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}

/**
 * Adapter 3: Extensible Custom Video REST Adapter for external/future providers.
 */
class CustomRestVideoAdapter : VideoProviderAdapter {
    override val providerId: String = "custom_rest"
    override val displayName: String = "Custom Video REST Endpoint"
    override val description: String = "Connect an external or enterprise proxy video generation endpoint."
    override val defaultBaseUrl: String = ""

    override val capabilities = VideoProviderCapabilities(
        supportedModels = listOf("custom-video-v1"),
        supportedAspectRatios = listOf(
            AspectRatioOption.LANDSCAPE_16_9,
            AspectRatioOption.PORTRAIT_9_16,
            AspectRatioOption.SQUARE_1_1
        ),
        supportedDurationsSeconds = listOf(4, 5, 6, 8, 10),
        supportedResolutions = listOf(ResolutionOption.HD_720P, ResolutionOption.FHD_1080P),
        supportsNativeAudio = true,
        supportsMultiTurnVideoEdit = false,
        maxVariations = 1
    )

    override suspend fun testConnection(config: VideoProviderConfig): Result<ConnectionTestResult> =
        withContext(Dispatchers.IO) {
            try {
                if (config.baseUrl.isBlank()) {
                    return@withContext Result.failure(IllegalStateException("Custom endpoint URL is required."))
                }
                val start = System.currentTimeMillis()
                val req = Request.Builder()
                    .url(config.baseUrl)
                    .apply {
                        if (config.apiKey.isNotBlank()) {
                            addHeader("Authorization", "Bearer ${config.apiKey}")
                        }
                    }
                    .get()
                    .build()
                VideoHttpSupport.client.newCall(req).execute().use { resp ->
                    val elapsed = System.currentTimeMillis() - start
                    if (resp.code in 200..405) {
                        Result.success(
                            ConnectionTestResult(
                                isConnected = true,
                                latencyMs = elapsed,
                                statusMessage = "Endpoint reachable (HTTP ${resp.code}, ${elapsed}ms)"
                            )
                        )
                    } else {
                        Result.failure(IllegalStateException("Endpoint returned HTTP ${resp.code}"))
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    override suspend fun generateVideo(
        context: Context,
        request: VideoGenerationRequest,
        config: VideoProviderConfig,
        onStatus: (GenerationStep, String) -> Unit
    ): Result<VideoGenerationResult> = withContext(Dispatchers.IO) {
        try {
            if (config.baseUrl.isBlank()) {
                return@withContext Result.failure(IllegalStateException("Custom endpoint URL is not configured."))
            }
            onStatus(GenerationStep.GENERATING_VIDEO, "Sending request to custom endpoint...")
            val payload = JSONObject()
                .put("model", config.modelName)
                .put("prompt", request.prompt)
                .put("imageBase64", request.imageBase64)
                .put("mimeType", request.imageMimeType)
                .put("aspectRatio", request.aspectRatio.value)
                .put("durationSeconds", request.durationSeconds)
                .put("resolution", request.resolution.value)
                .put("audioMode", request.audioMode.label)

            val req = Request.Builder()
                .url(config.baseUrl)
                .apply {
                    if (config.apiKey.isNotBlank()) {
                        addHeader("Authorization", "Bearer ${config.apiKey}")
                    }
                }
                .post(payload.toString().toRequestBody(VideoHttpSupport.JSON_MEDIA_TYPE))
                .build()

            VideoHttpSupport.client.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    return@withContext Result.failure(
                        IllegalStateException(VideoHttpSupport.parseApiError(resp.code, raw))
                    )
                }
                val json = JSONObject(raw)
                val videoUrl = json.optString("videoUrl").ifBlank { json.optString("uri") }
                val base64 = json.optString("videoBase64")
                val localPath = when {
                    base64.isNotBlank() -> VideoHttpSupport.cacheBase64Video(context, base64)
                    videoUrl.isNotBlank() -> VideoHttpSupport.downloadVideoToCache(context, videoUrl, config.apiKey)
                    else -> return@withContext Result.failure(
                        IllegalStateException("Custom endpoint response did not contain videoUrl or videoBase64.")
                    )
                }
                Result.success(
                    VideoGenerationResult(
                        localVideoPath = localPath,
                        remoteVideoUri = videoUrl.ifBlank { null },
                        interactionId = null,
                        modelUsed = config.modelName,
                        providerId = providerId,
                        revisionCapabilityNote = "Custom adapter regenerates from reference image."
                    )
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
