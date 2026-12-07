package com.example.ui.viewmodel

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ai.MotionAiEngine
import com.example.data.model.AspectRatioOption
import com.example.data.model.AudioMode
import com.example.data.model.GenerationStep
import com.example.data.model.ImageAnalysisResult
import com.example.data.model.MotionPlan
import com.example.data.model.ProjectStatus
import com.example.data.model.QualityTier
import com.example.data.model.ResolutionOption
import com.example.data.model.StudioLogEntry
import com.example.data.model.StudioSettings
import com.example.data.model.UploadedImageInfo
import com.example.data.model.VideoProject
import com.example.data.model.VideoStyle
import com.example.data.repository.SecretKeyStore
import com.example.data.repository.StudioRepository
import com.example.data.video.ConnectionTestResult
import com.example.data.video.VideoGenerationRequest
import com.example.data.video.VideoGenerationResult
import com.example.data.video.VideoProviderConfig
import com.example.data.video.VideoProviderRegistry
import com.example.util.MediaUtils
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface UiState<out T> {
    data object Idle : UiState<Nothing>
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

data class StudioUiState(
    // Create Studio - Panel Kiri
    val uploadedImage: UploadedImageInfo? = null,
    val imageError: String? = null,
    val isProcessingImage: Boolean = false,
    val userPrompt: String = "",
    val editableProfessionalPrompt: String = "",
    val selectedStyle: VideoStyle = VideoStyle.CINEMATIC_MOVIE,
    val aspectRatio: AspectRatioOption = AspectRatioOption.LANDSCAPE_16_9,
    val durationSeconds: Int = 8,
    val resolution: ResolutionOption = ResolutionOption.HD_720P,
    val quality: QualityTier = QualityTier.HIGH,
    val audioMode: AudioMode = AudioMode.NATIVE_AI,
    val sampleCount: Int = 1,

    // Create Studio - Panel Kanan
    val analysisState: UiState<ImageAnalysisResult> = UiState.Idle,
    val motionPlanState: UiState<MotionPlan> = UiState.Idle,
    val generationStep: GenerationStep = GenerationStep.IDLE,
    val generationDetail: String = "",
    val generatedResult: VideoGenerationResult? = null,
    val videoGenerationError: String? = null,
    val needsApiConfigurationNotice: Boolean = false,
    val activeProjectId: String? = null,
    val revisionCount: Long = 0L,

    // Conversational Video Editor
    val revisionInput: String = "",
    val isRevising: Boolean = false,
    val revisionNotice: String? = null,

    // Export & notifications
    val statusBannerMessage: String? = null,

    // Admin / Settings state
    val providerId: String = "gemini_omni",
    val modelName: String = "gemini-omni-1.2-flash",
    val customBaseUrl: String = "https://generativelanguage.googleapis.com",
    val maskedApiKey: String = "Not configured",
    val hasApiKey: Boolean = false,
    val connectionTestState: UiState<ConnectionTestResult> = UiState.Idle,
    val isSavingSettings: Boolean = false
)

class StudioViewModel(
    private val repository: StudioRepository,
    private val aiEngine: MotionAiEngine,
    private val keyStore: SecretKeyStore,
    private val currentUserId: String,
    private val appContext: Context
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        StudioUiState(
            maskedApiKey = keyStore.getMaskedApiKey(),
            hasApiKey = keyStore.hasApiKey()
        )
    )
    val uiState: StateFlow<StudioUiState> = _uiState.asStateFlow()

    val projectsState: StateFlow<UiState<List<VideoProject>>> = repository.observeProjects(currentUserId)
        .map<List<VideoProject>, UiState<List<VideoProject>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing projects", rootError)
            emit(UiState.Error(rootError.message ?: "Failed to load projects"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = UiState.Loading
        )

    val logsState: StateFlow<UiState<List<StudioLogEntry>>> = repository.observeLogs(currentUserId)
        .map<List<StudioLogEntry>, UiState<List<StudioLogEntry>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing logs", rootError)
            emit(UiState.Error(rootError.message ?: "Failed to load logs"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = UiState.Loading
        )

    init {
        viewModelScope.launch {
            repository.observeSettings(currentUserId)
                .catch { error ->
                    if (error is CancellationException) throw error
                    Log.w(TAG, "Settings observer warning", error)
                }
                .collect { saved ->
                    if (saved != null) {
                        val adapter = VideoProviderRegistry.getAdapter(saved.providerId)
                        val caps = adapter.capabilities
                        val safeModel = if (saved.defaultModel in caps.supportedModels || saved.providerId == "custom_rest") {
                            saved.defaultModel
                        } else {
                            caps.supportedModels.first()
                        }
                        _uiState.update { cur ->
                            cur.copy(
                                providerId = adapter.providerId,
                                modelName = safeModel,
                                customBaseUrl = saved.customBaseUrl.ifBlank { adapter.defaultBaseUrl },
                                aspectRatio = AspectRatioOption.fromValue(saved.defaultAspectRatio)
                                    .takeIf { it in caps.supportedAspectRatios }
                                    ?: caps.supportedAspectRatios.first(),
                                resolution = ResolutionOption.fromValue(saved.defaultResolution)
                                    .takeIf { it in caps.supportedResolutions }
                                    ?: caps.supportedResolutions.first(),
                                quality = QualityTier.fromLabel(saved.defaultQuality),
                                audioMode = AudioMode.fromLabel(saved.defaultAudioMode),
                                durationSeconds = cur.durationSeconds.takeIf { it in caps.supportedDurationsSeconds }
                                    ?: caps.supportedDurationsSeconds.first()
                            )
                        }
                    }
                }
        }
    }

    fun onImagePicked(uri: Uri) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isProcessingImage = true,
                    imageError = null,
                    analysisState = UiState.Idle,
                    motionPlanState = UiState.Idle,
                    generatedResult = null,
                    videoGenerationError = null,
                    needsApiConfigurationNotice = false,
                    generationStep = GenerationStep.IDLE,
                    activeProjectId = null,
                    revisionCount = 0L
                )
            }
            val result = withContext(Dispatchers.IO) {
                MediaUtils.processSelectedImage(appContext, uri)
            }
            result.onSuccess { info ->
                _uiState.update {
                    it.copy(
                        uploadedImage = info,
                        isProcessingImage = false,
                        imageError = null
                    )
                }
                analyzeUploadedImage()
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isProcessingImage = false,
                        imageError = err.localizedMessage ?: "Failed to process selected image."
                    )
                }
                repository.addLog("WARN", "GEMINI_AI", "image-validator", err.message ?: "Invalid image upload")
            }
        }
    }

    fun removeUploadedImage() {
        _uiState.update {
            it.copy(
                uploadedImage = null,
                imageError = null,
                analysisState = UiState.Idle,
                motionPlanState = UiState.Idle,
                generatedResult = null,
                videoGenerationError = null,
                needsApiConfigurationNotice = false,
                generationStep = GenerationStep.IDLE,
                activeProjectId = null,
                revisionCount = 0L
            )
        }
    }

    fun analyzeUploadedImage() {
        val img = _uiState.value.uploadedImage ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(analysisState = UiState.Loading) }
            val result = aiEngine.analyzeImage(img.previewBitmap)
            result.onSuccess { analysis ->
                _uiState.update { state ->
                    state.copy(
                        analysisState = UiState.Success(analysis),
                        userPrompt = if (state.userPrompt.isBlank()) analysis.suggestedPrompt else state.userPrompt
                    )
                }
                repository.addLog(
                    level = "INFO",
                    source = "GEMINI_AI",
                    modelName = "gemini-4-hydrogen",
                    message = "Image analyzed: ${analysis.sceneTitle}"
                )
            }.onFailure { err ->
                if (err is CancellationException) throw err
                val msg = err.localizedMessage ?: "Gemini image analysis failed."
                _uiState.update { it.copy(analysisState = UiState.Error(msg)) }
                repository.addLog("ERROR", "GEMINI_AI", "gemini-4-hydrogen", "Analysis error: $msg")
            }
        }
    }

    fun updateUserPrompt(value: String) {
        _uiState.update { it.copy(userPrompt = value) }
    }

    fun updateEditableProfessionalPrompt(value: String) {
        _uiState.update { it.copy(editableProfessionalPrompt = value) }
    }

    fun selectStyle(style: VideoStyle) {
        _uiState.update { it.copy(selectedStyle = style) }
    }

    fun applyQuickPreset(style: VideoStyle, promptText: String) {
        _uiState.update {
            it.copy(
                selectedStyle = style,
                userPrompt = promptText
            )
        }
    }

    fun selectAspectRatio(ratio: AspectRatioOption) {
        _uiState.update { it.copy(aspectRatio = ratio) }
    }

    fun selectDuration(seconds: Int) {
        _uiState.update { it.copy(durationSeconds = seconds) }
    }

    fun selectResolution(resolution: ResolutionOption) {
        _uiState.update { it.copy(resolution = resolution) }
    }

    fun selectQuality(quality: QualityTier) {
        _uiState.update { it.copy(quality = quality) }
    }

    fun selectAudioMode(audioMode: AudioMode) {
        _uiState.update { it.copy(audioMode = audioMode) }
    }

    fun selectSampleCount(count: Int) {
        _uiState.update { it.copy(sampleCount = count.coerceIn(1, 2)) }
    }

    fun updateRevisionInput(text: String) {
        _uiState.update { it.copy(revisionInput = text) }
    }

    fun clearStatusBanner() {
        _uiState.update { it.copy(statusBannerMessage = null) }
    }

    /**
     * Runs AI Prompt Engineer + AI Director + Quality Control without calling the video provider yet.
     */
    fun prepareMotionPlanOnly() {
        val state = _uiState.value
        val img = state.uploadedImage ?: run {
            _uiState.update { it.copy(imageError = "Please upload an image first.") }
            return
        }
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    motionPlanState = UiState.Loading,
                    generationStep = GenerationStep.PLANNING_MOTION,
                    generationDetail = "AI Director planning camera, lighting & character consistency...",
                    videoGenerationError = null
                )
            }
            val analysis = (state.analysisState as? UiState.Success)?.data
            val planResult = aiEngine.planAndOptimizeMotion(
                bitmap = img.previewBitmap,
                analysis = analysis,
                userPrompt = state.userPrompt,
                style = state.selectedStyle,
                aspectRatio = state.aspectRatio.value,
                durationSeconds = state.durationSeconds,
                resolution = state.resolution.value,
                audioMode = state.audioMode,
                targetModelName = state.modelName,
                skipClarification = false
            )
            planResult.onSuccess { plan ->
                _uiState.update {
                    it.copy(
                        motionPlanState = UiState.Success(plan),
                        editableProfessionalPrompt = plan.professionalVideoPrompt,
                        generationStep = GenerationStep.IDLE,
                        generationDetail = "Motion Plan & Quality Control ready."
                    )
                }
                repository.addLog("INFO", "GEMINI_AI", "gemini-4-hydrogen", "Motion plan & QC completed")
            }.onFailure { err ->
                if (err is CancellationException) throw err
                val msg = err.localizedMessage ?: "Motion planning failed."
                _uiState.update {
                    it.copy(
                        motionPlanState = UiState.Error(msg),
                        generationStep = GenerationStep.FAILED,
                        generationDetail = msg
                    )
                }
                repository.addLog("ERROR", "GEMINI_AI", "gemini-4-hydrogen", msg)
            }
        }
    }

    fun submitClarificationAnswer(answer: String) {
        val current = _uiState.value.userPrompt.trim()
        val enriched = if (current.isBlank()) answer else "$current. $answer"
        _uiState.update { it.copy(userPrompt = enriched) }
        generateVideo(skipClarification = true)
    }

    fun generateVideo(skipClarification: Boolean = false) {
        val state = _uiState.value
        val img = state.uploadedImage ?: run {
            _uiState.update { it.copy(imageError = "Please upload an image first.") }
            return
        }

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    generationStep = GenerationStep.PREPARING,
                    generationDetail = "Preparing reference frame & studio pipeline...",
                    videoGenerationError = null,
                    needsApiConfigurationNotice = false
                )
            }

            // Step 2: Ensure Image Analysis is available
            var analysis = (state.analysisState as? UiState.Success)?.data
            if (analysis == null) {
                _uiState.update {
                    it.copy(
                        generationStep = GenerationStep.ANALYZING,
                        generationDetail = "Gemini multimodal analyzing objects, characters & lighting...",
                        analysisState = UiState.Loading
                    )
                }
                val analysisRes = aiEngine.analyzeImage(img.previewBitmap)
                if (analysisRes.isFailure) {
                    val err = analysisRes.exceptionOrNull()!!
                    if (err is CancellationException) throw err
                    val msg = err.localizedMessage ?: "Image analysis failed."
                    _uiState.update {
                        it.copy(
                            analysisState = UiState.Error(msg),
                            generationStep = GenerationStep.FAILED,
                            videoGenerationError = msg
                        )
                    }
                    repository.addLog("ERROR", "GEMINI_AI", "gemini-4-hydrogen", msg)
                    return@launch
                }
                analysis = analysisRes.getOrThrow()
                _uiState.update {
                    it.copy(
                        analysisState = UiState.Success(analysis),
                        userPrompt = if (it.userPrompt.isBlank()) analysis.suggestedPrompt else it.userPrompt
                    )
                }
            }

            // Step 3-5: Motion Planning, Prompt Optimization & Quality Control
            _uiState.update {
                it.copy(
                    generationStep = GenerationStep.PLANNING_MOTION,
                    generationDetail = "AI Director designing camera grammar & character locks...",
                    motionPlanState = UiState.Loading
                )
            }
            val latestState = _uiState.value
            val planResult = aiEngine.planAndOptimizeMotion(
                bitmap = img.previewBitmap,
                analysis = analysis,
                userPrompt = latestState.userPrompt,
                style = latestState.selectedStyle,
                aspectRatio = latestState.aspectRatio.value,
                durationSeconds = latestState.durationSeconds,
                resolution = latestState.resolution.value,
                audioMode = latestState.audioMode,
                targetModelName = latestState.modelName,
                skipClarification = skipClarification
            )

            if (planResult.isFailure) {
                val err = planResult.exceptionOrNull()!!
                if (err is CancellationException) throw err
                val msg = err.localizedMessage ?: "AI Motion Planning failed."
                _uiState.update {
                    it.copy(
                        motionPlanState = UiState.Error(msg),
                        generationStep = GenerationStep.FAILED,
                        videoGenerationError = msg
                    )
                }
                repository.addLog("ERROR", "GEMINI_AI", "gemini-4-hydrogen", msg)
                return@launch
            }

            val plan = planResult.getOrThrow()
            val finalPrompt = if (latestState.editableProfessionalPrompt.isNotBlank() &&
                latestState.motionPlanState is UiState.Success
            ) {
                latestState.editableProfessionalPrompt
            } else {
                plan.professionalVideoPrompt
            }

            _uiState.update {
                it.copy(
                    motionPlanState = UiState.Success(plan),
                    editableProfessionalPrompt = finalPrompt
                )
            }

            // Check single clarifying question if prompt was ultra-ambiguous
            if (plan.needsClarification && !skipClarification && plan.clarificationQuestion.isNotBlank()) {
                _uiState.update {
                    it.copy(
                        generationStep = GenerationStep.IDLE,
                        generationDetail = "Waiting for clarification to ensure exact creative intent."
                    )
                }
                return@launch
            }

            _uiState.update {
                it.copy(
                    generationStep = GenerationStep.OPTIMIZING_PROMPT,
                    generationDetail = "Quality Control verified. Preparing Video Engine payload..."
                )
            }

            // Check Video API configuration before dispatching
            val apiKey = keyStore.getApiKey()
            val adapter = VideoProviderRegistry.getAdapter(latestState.providerId)
            if (apiKey.isBlank() && latestState.providerId != "custom_rest") {
                val notice = "Video Generation API key is not configured yet. Your AI Image Analysis, Motion Plan, and Professional Prompt are ready above — add your Video API key in AI Settings to render the MP4."
                _uiState.update {
                    it.copy(
                        generationStep = GenerationStep.FAILED,
                        videoGenerationError = notice,
                        needsApiConfigurationNotice = true
                    )
                }
                saveProjectInternal(
                    title = analysis.sceneTitle,
                    img = img,
                    userPrompt = plan.userPrompt,
                    professionalPrompt = finalPrompt,
                    analysis = analysis,
                    plan = plan,
                    status = ProjectStatus.DRAFT,
                    videoUri = null,
                    interactionId = null
                )
                return@launch
            }

            // Save initial GENERATING project
            val projectId = saveProjectInternal(
                title = analysis.sceneTitle,
                img = img,
                userPrompt = plan.userPrompt,
                professionalPrompt = finalPrompt,
                analysis = analysis,
                plan = plan,
                status = ProjectStatus.GENERATING,
                videoUri = null,
                interactionId = null
            )

            val config = VideoProviderConfig(
                providerId = latestState.providerId,
                modelName = latestState.modelName,
                baseUrl = latestState.customBaseUrl.ifBlank { adapter.defaultBaseUrl },
                apiKey = apiKey
            )
            val request = VideoGenerationRequest(
                prompt = finalPrompt,
                imageBase64 = img.apiBase64,
                imageMimeType = img.mimeType,
                aspectRatio = latestState.aspectRatio,
                durationSeconds = latestState.durationSeconds,
                resolution = latestState.resolution,
                quality = latestState.quality,
                audioMode = latestState.audioMode,
                sampleCount = latestState.sampleCount
            )

            val genResult = adapter.generateVideo(
                context = appContext,
                request = request,
                config = config
            ) { step, detail ->
                _uiState.update { it.copy(generationStep = step, generationDetail = detail) }
            }

            genResult.onSuccess { videoRes ->
                _uiState.update {
                    it.copy(
                        generationStep = GenerationStep.COMPLETED,
                        generationDetail = "Video rendered and ready for preview & export.",
                        generatedResult = videoRes,
                        videoGenerationError = null,
                        revisionNotice = videoRes.revisionCapabilityNote
                    )
                }
                saveProjectInternal(
                    existingId = projectId,
                    title = analysis.sceneTitle,
                    img = img,
                    userPrompt = plan.userPrompt,
                    professionalPrompt = finalPrompt,
                    analysis = analysis,
                    plan = plan,
                    status = ProjectStatus.COMPLETED,
                    videoUri = videoRes.remoteVideoUri ?: videoRes.localVideoPath,
                    interactionId = videoRes.interactionId
                )
                repository.addLog(
                    "INFO",
                    "VIDEO_API",
                    videoRes.modelUsed,
                    "Video generated successfully (${latestState.durationSeconds}s, ${latestState.resolution.value})"
                )
            }.onFailure { err ->
                if (err is CancellationException) throw err
                val msg = err.localizedMessage ?: "Video generation failed."
                _uiState.update {
                    it.copy(
                        generationStep = GenerationStep.FAILED,
                        generationDetail = msg,
                        videoGenerationError = msg
                    )
                }
                saveProjectInternal(
                    existingId = projectId,
                    title = analysis.sceneTitle,
                    img = img,
                    userPrompt = plan.userPrompt,
                    professionalPrompt = finalPrompt,
                    analysis = analysis,
                    plan = plan,
                    status = ProjectStatus.FAILED,
                    videoUri = null,
                    interactionId = null
                )
                repository.addLog("ERROR", "VIDEO_API", latestState.modelName, msg)
            }
        }
    }

    fun submitConversationalRevision(instruction: String) {
        val state = _uiState.value
        val img = state.uploadedImage ?: return
        val currentPlan = (state.motionPlanState as? UiState.Success)?.data ?: return
        if (instruction.isBlank()) return

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isRevising = true,
                    generationStep = GenerationStep.PLANNING_MOTION,
                    generationDetail = "AI Director applying conversational revision...",
                    videoGenerationError = null
                )
            }
            val revResult = aiEngine.reviseMotionPlan(
                bitmap = img.previewBitmap,
                previousPlan = currentPlan,
                revisionInstruction = instruction,
                style = state.selectedStyle,
                durationSeconds = state.durationSeconds,
                targetModelName = state.modelName
            )

            if (revResult.isFailure) {
                val err = revResult.exceptionOrNull()!!
                if (err is CancellationException) throw err
                val msg = err.localizedMessage ?: "Revision planning failed."
                _uiState.update {
                    it.copy(
                        isRevising = false,
                        generationStep = GenerationStep.FAILED,
                        videoGenerationError = msg
                    )
                }
                repository.addLog("ERROR", "GEMINI_AI", "gemini-4-hydrogen", "Revision error: $msg")
                return@launch
            }

            val revisedPlan = revResult.getOrThrow()
            val adapter = VideoProviderRegistry.getAdapter(state.providerId)
            val prevInteraction = state.generatedResult?.interactionId
            val modeNotice = if (adapter.capabilities.supportsMultiTurnVideoEdit && !prevInteraction.isNullOrBlank()) {
                "Multi-turn edit applied using active video interaction session: ${revisedPlan.revisionSummary}"
            } else {
                "Provider ${adapter.displayName} does not support stateful video-to-video editing; regenerating from original reference image with revised directives: ${revisedPlan.revisionSummary}"
            }

            _uiState.update {
                it.copy(
                    motionPlanState = UiState.Success(revisedPlan),
                    editableProfessionalPrompt = revisedPlan.professionalVideoPrompt,
                    revisionInput = "",
                    revisionNotice = modeNotice,
                    revisionCount = it.revisionCount + 1L
                )
            }

            val apiKey = keyStore.getApiKey()
            if (apiKey.isBlank() && state.providerId != "custom_rest") {
                _uiState.update {
                    it.copy(
                        isRevising = false,
                        generationStep = GenerationStep.FAILED,
                        videoGenerationError = "Prompt & Motion Plan revised! Add your Video API key in AI Settings to render the updated video.",
                        needsApiConfigurationNotice = true
                    )
                }
                return@launch
            }

            val config = VideoProviderConfig(
                providerId = state.providerId,
                modelName = state.modelName,
                baseUrl = state.customBaseUrl.ifBlank { adapter.defaultBaseUrl },
                apiKey = apiKey
            )
            val request = VideoGenerationRequest(
                prompt = revisedPlan.professionalVideoPrompt,
                imageBase64 = img.apiBase64,
                imageMimeType = img.mimeType,
                aspectRatio = state.aspectRatio,
                durationSeconds = state.durationSeconds,
                resolution = state.resolution,
                quality = state.quality,
                audioMode = state.audioMode,
                sampleCount = 1,
                previousInteractionId = if (adapter.capabilities.supportsMultiTurnVideoEdit) prevInteraction else null
            )

            val genResult = adapter.generateVideo(appContext, request, config) { step, detail ->
                _uiState.update { it.copy(generationStep = step, generationDetail = detail) }
            }

            genResult.onSuccess { videoRes ->
                _uiState.update {
                    it.copy(
                        isRevising = false,
                        generationStep = GenerationStep.COMPLETED,
                        generationDetail = "Revised video ready.",
                        generatedResult = videoRes,
                        videoGenerationError = null
                    )
                }
                val analysis = (state.analysisState as? UiState.Success)?.data
                saveProjectInternal(
                    existingId = state.activeProjectId,
                    title = analysis?.sceneTitle ?: "Revised Motion Project",
                    img = img,
                    userPrompt = revisedPlan.userPrompt,
                    professionalPrompt = revisedPlan.professionalVideoPrompt,
                    analysis = analysis,
                    plan = revisedPlan,
                    status = ProjectStatus.COMPLETED,
                    videoUri = videoRes.remoteVideoUri ?: videoRes.localVideoPath,
                    interactionId = videoRes.interactionId
                )
                repository.addLog("INFO", "VIDEO_API", videoRes.modelUsed, "Conversational revision rendered")
            }.onFailure { err ->
                if (err is CancellationException) throw err
                val msg = err.localizedMessage ?: "Revised video generation failed."
                _uiState.update {
                    it.copy(
                        isRevising = false,
                        generationStep = GenerationStep.FAILED,
                        videoGenerationError = msg
                    )
                }
                repository.addLog("ERROR", "VIDEO_API", state.modelName, "Revision render failed: $msg")
            }
        }
    }

    fun saveCurrentProjectManually() {
        val state = _uiState.value
        val img = state.uploadedImage ?: run {
            _uiState.update { it.copy(statusBannerMessage = "Upload an image before saving a project.") }
            return
        }
        viewModelScope.launch {
            val analysis = (state.analysisState as? UiState.Success)?.data
            val plan = (state.motionPlanState as? UiState.Success)?.data
            val savedId = saveProjectInternal(
                existingId = state.activeProjectId,
                title = analysis?.sceneTitle ?: "Motion Studio Project",
                img = img,
                userPrompt = state.userPrompt,
                professionalPrompt = state.editableProfessionalPrompt.ifBlank { plan?.professionalVideoPrompt ?: state.userPrompt },
                analysis = analysis,
                plan = plan,
                status = if (state.generatedResult != null) ProjectStatus.COMPLETED else ProjectStatus.DRAFT,
                videoUri = state.generatedResult?.remoteVideoUri ?: state.generatedResult?.localVideoPath,
                interactionId = state.generatedResult?.interactionId
            )
            if (savedId != null) {
                _uiState.update { it.copy(statusBannerMessage = "Project saved to cloud history.") }
            }
        }
    }

    private suspend fun saveProjectInternal(
        existingId: String? = _uiState.value.activeProjectId,
        title: String,
        img: UploadedImageInfo,
        userPrompt: String,
        professionalPrompt: String,
        analysis: ImageAnalysisResult?,
        plan: MotionPlan?,
        status: ProjectStatus,
        videoUri: String?,
        interactionId: String?
    ): String? {
        val state = _uiState.value
        val analysisSummary = analysis?.let {
            "Objects: ${it.visualObjects}\nEnvironment: ${it.environmentAnalysis}"
        } ?: ""
        val motionSummary = plan?.let {
            "Camera: ${it.cameraMovement} (${it.cameraAngle})\nEffects: ${it.motionEffects.joinToString(", ")}"
        } ?: ""

        val project = VideoProject(
            id = existingId.orEmpty(),
            userId = currentUserId,
            title = title,
            imageThumbBase64 = img.thumbBase64,
            imageWidth = img.originalWidth.toLong(),
            imageHeight = img.originalHeight.toLong(),
            userPrompt = userPrompt,
            professionalPrompt = professionalPrompt,
            style = state.selectedStyle.displayName,
            aspectRatio = state.aspectRatio.value,
            durationSeconds = state.durationSeconds.toLong(),
            resolution = state.resolution.value,
            quality = state.quality.label,
            audioMode = state.audioMode.label,
            providerId = state.providerId,
            modelName = state.modelName,
            status = status.name,
            videoUri = videoUri,
            interactionId = interactionId,
            analysisSummary = analysisSummary,
            motionPlanSummary = motionSummary,
            revisionCount = state.revisionCount
        )
        val res = repository.saveProject(project)
        res.onSuccess { id ->
            _uiState.update { it.copy(activeProjectId = id) }
        }
        return res.getOrNull()
    }

    fun openProjectInStudio(project: VideoProject) {
        val bmp = MediaUtils.decodeBase64Bitmap(project.imageThumbBase64)
        val restoredImage = bmp?.let {
            UploadedImageInfo(
                displayName = "${project.title}.jpg",
                mimeType = "image/jpeg",
                originalWidth = project.imageWidth.toInt(),
                originalHeight = project.imageHeight.toInt(),
                originalSizeBytes = 0L,
                compressedSizeBytes = 0L,
                previewBitmap = it,
                apiBase64 = project.imageThumbBase64,
                thumbBase64 = project.imageThumbBase64,
                wasCompressed = false
            )
        }
        val restoredPlan = MotionPlan(
            cameraMovement = "Restored from project",
            cameraAngle = "Eye Level",
            motionEffects = emptyList(),
            characterConsistencyDirectives = "Preserve original subject and character identity.",
            lightingAndAtmosphere = project.style,
            userPrompt = project.userPrompt,
            professionalVideoPrompt = project.professionalPrompt,
            qualityControlChecks = listOf("Loaded from saved project"),
            autoFixesApplied = "None needed",
            revisionSummary = project.motionPlanSummary
        )
        val restoredVideo = project.videoUri?.takeIf { it.isNotBlank() }?.let { uri ->
            VideoGenerationResult(
                localVideoPath = uri,
                remoteVideoUri = uri.takeIf { it.startsWith("http") },
                interactionId = project.interactionId,
                modelUsed = project.modelName,
                providerId = project.providerId
            )
        }

        _uiState.update {
            it.copy(
                uploadedImage = restoredImage,
                userPrompt = project.userPrompt,
                editableProfessionalPrompt = project.professionalPrompt,
                selectedStyle = VideoStyle.fromDisplayName(project.style),
                aspectRatio = AspectRatioOption.fromValue(project.aspectRatio),
                durationSeconds = project.durationSeconds.toInt(),
                resolution = ResolutionOption.fromValue(project.resolution),
                quality = QualityTier.fromLabel(project.quality),
                audioMode = AudioMode.fromLabel(project.audioMode),
                motionPlanState = UiState.Success(restoredPlan),
                generatedResult = restoredVideo,
                generationStep = if (restoredVideo != null) GenerationStep.COMPLETED else GenerationStep.IDLE,
                activeProjectId = project.id,
                revisionCount = project.revisionCount,
                videoGenerationError = null,
                needsApiConfigurationNotice = false
            )
        }
    }

    fun deleteProject(projectId: String) {
        viewModelScope.launch {
            repository.deleteProject(projectId).onSuccess {
                _uiState.update {
                    if (it.activeProjectId == projectId) {
                        it.copy(activeProjectId = null, statusBannerMessage = "Project deleted.")
                    } else {
                        it.copy(statusBannerMessage = "Project deleted.")
                    }
                }
            }.onFailure { err ->
                if (err is CancellationException) throw err
                _uiState.update { it.copy(statusBannerMessage = err.localizedMessage ?: "Failed to delete project.") }
            }
        }
    }

    fun deleteProjectVideo(projectId: String) {
        viewModelScope.launch {
            repository.clearProjectVideo(projectId).onSuccess {
                _uiState.update {
                    if (it.activeProjectId == projectId) {
                        it.copy(
                            generatedResult = null,
                            generationStep = GenerationStep.IDLE,
                            statusBannerMessage = "Video result removed from project."
                        )
                    } else {
                        it.copy(statusBannerMessage = "Video result removed.")
                    }
                }
            }
        }
    }

    fun downloadGeneratedVideo() {
        val result = _uiState.value.generatedResult ?: return
        val title = (_uiState.value.analysisState as? UiState.Success)?.data?.sceneTitle ?: "motion_ai_video"
        viewModelScope.launch {
            val exportRes = withContext(Dispatchers.IO) {
                MediaUtils.saveVideoToDeviceGallery(appContext, result.localVideoPath, title)
            }
            exportRes.onSuccess { dest ->
                _uiState.update { it.copy(statusBannerMessage = "Video saved to $dest") }
            }.onFailure { err ->
                _uiState.update { it.copy(statusBannerMessage = err.localizedMessage ?: "Download failed.") }
            }
        }
    }

    // --- Admin / Settings Operations ---

    fun selectProvider(providerId: String) {
        val adapter = VideoProviderRegistry.getAdapter(providerId)
        val caps = adapter.capabilities
        _uiState.update {
            it.copy(
                providerId = adapter.providerId,
                modelName = caps.supportedModels.first(),
                customBaseUrl = adapter.defaultBaseUrl,
                aspectRatio = it.aspectRatio.takeIf { r -> r in caps.supportedAspectRatios }
                    ?: caps.supportedAspectRatios.first(),
                durationSeconds = it.durationSeconds.takeIf { d -> d in caps.supportedDurationsSeconds }
                    ?: caps.supportedDurationsSeconds.first(),
                resolution = it.resolution.takeIf { r -> r in caps.supportedResolutions }
                    ?: caps.supportedResolutions.first(),
                connectionTestState = UiState.Idle
            )
        }
    }

    fun selectVideoModel(model: String) {
        _uiState.update { it.copy(modelName = model) }
    }

    fun updateCustomBaseUrl(url: String) {
        _uiState.update { it.copy(customBaseUrl = url) }
    }

    fun saveApiKey(rawKey: String) {
        if (rawKey.isBlank()) return
        keyStore.saveApiKey(rawKey)
        _uiState.update {
            it.copy(
                maskedApiKey = keyStore.getMaskedApiKey(),
                hasApiKey = keyStore.hasApiKey(),
                needsApiConfigurationNotice = false,
                statusBannerMessage = "Video API key saved securely on device."
            )
        }
    }

    fun clearApiKey() {
        keyStore.clearApiKey()
        _uiState.update {
            it.copy(
                maskedApiKey = keyStore.getMaskedApiKey(),
                hasApiKey = false,
                connectionTestState = UiState.Idle,
                statusBannerMessage = "Stored Video API key cleared."
            )
        }
    }

    fun testApiConnection() {
        val state = _uiState.value
        val adapter = VideoProviderRegistry.getAdapter(state.providerId)
        val config = VideoProviderConfig(
            providerId = state.providerId,
            modelName = state.modelName,
            baseUrl = state.customBaseUrl.ifBlank { adapter.defaultBaseUrl },
            apiKey = keyStore.getApiKey()
        )
        viewModelScope.launch {
            _uiState.update { it.copy(connectionTestState = UiState.Loading) }
            val testRes = adapter.testConnection(config)
            testRes.onSuccess { res ->
                _uiState.update { it.copy(connectionTestState = UiState.Success(res)) }
                repository.addLog("INFO", "VIDEO_API", state.modelName, res.statusMessage)
            }.onFailure { err ->
                if (err is CancellationException) throw err
                val msg = err.localizedMessage ?: "API connection test failed."
                _uiState.update { it.copy(connectionTestState = UiState.Error(msg)) }
                repository.addLog("ERROR", "VIDEO_API", state.modelName, "Connection test failed: $msg")
            }
        }
    }

    fun saveStudioDefaults() {
        val state = _uiState.value
        viewModelScope.launch {
            _uiState.update { it.copy(isSavingSettings = true) }
            val settings = StudioSettings(
                userId = currentUserId,
                providerId = state.providerId,
                defaultModel = state.modelName,
                customBaseUrl = state.customBaseUrl,
                defaultAspectRatio = state.aspectRatio.value,
                defaultResolution = state.resolution.value,
                defaultQuality = state.quality.label,
                defaultAudioMode = state.audioMode.label
            )
            repository.saveStudioSettings(settings).onSuccess {
                _uiState.update {
                    it.copy(
                        isSavingSettings = false,
                        statusBannerMessage = "Studio defaults synced to cloud."
                    )
                }
            }.onFailure { err ->
                if (err is CancellationException) throw err
                _uiState.update {
                    it.copy(
                        isSavingSettings = false,
                        statusBannerMessage = err.localizedMessage ?: "Failed to save studio defaults."
                    )
                }
            }
        }
    }

    private companion object {
        const val TAG = "StudioViewModel"
        const val STOP_TIMEOUT_MS = 5000L
    }
}
