package com.example.data.video

import android.content.Context
import com.example.data.model.AspectRatioOption
import com.example.data.model.AudioMode
import com.example.data.model.GenerationStep
import com.example.data.model.QualityTier
import com.example.data.model.ResolutionOption

data class VideoProviderCapabilities(
    val supportedModels: List<String>,
    val supportedAspectRatios: List<AspectRatioOption>,
    val supportedDurationsSeconds: List<Int>,
    val supportedResolutions: List<ResolutionOption>,
    val supportsNativeAudio: Boolean,
    val supportsMultiTurnVideoEdit: Boolean,
    val maxVariations: Int
)

data class VideoProviderConfig(
    val providerId: String,
    val modelName: String,
    val baseUrl: String,
    val apiKey: String
)

data class VideoGenerationRequest(
    val prompt: String,
    val imageBase64: String,
    val imageMimeType: String,
    val aspectRatio: AspectRatioOption,
    val durationSeconds: Int,
    val resolution: ResolutionOption,
    val quality: QualityTier,
    val audioMode: AudioMode,
    val sampleCount: Int = 1,
    val previousInteractionId: String? = null
)

data class VideoGenerationResult(
    val localVideoPath: String,
    val remoteVideoUri: String?,
    val interactionId: String?,
    val modelUsed: String,
    val providerId: String,
    val revisionCapabilityNote: String? = null
)

data class ConnectionTestResult(
    val isConnected: Boolean,
    val latencyMs: Long,
    val statusMessage: String,
    val availableModels: List<String> = emptyList()
)

interface VideoProviderAdapter {
    val providerId: String
    val displayName: String
    val description: String
    val defaultBaseUrl: String
    val capabilities: VideoProviderCapabilities

    suspend fun testConnection(config: VideoProviderConfig): Result<ConnectionTestResult>

    suspend fun generateVideo(
        context: Context,
        request: VideoGenerationRequest,
        config: VideoProviderConfig,
        onStatus: (GenerationStep, String) -> Unit
    ): Result<VideoGenerationResult>
}
