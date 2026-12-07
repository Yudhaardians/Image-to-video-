package com.example.data.ai

import android.graphics.Bitmap
import android.util.Log
import com.example.data.model.AudioMode
import com.example.data.model.ImageAnalysisResult
import com.example.data.model.MotionPlan
import com.example.data.model.VideoStyle
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject

class MotionAiEngine {
    private val imageAnalysisSchema = Schema.obj(
        properties = mapOf(
            "sceneTitle" to Schema.string(description = "Short 3-6 word descriptive title for the image scene"),
            "visualObjects" to Schema.string(description = "Detailed list of detected humans, animals, buildings, vehicles, trees, nature, objects, and background elements"),
            "visualComposition" to Schema.string(description = "Analysis of object positions, foreground, midground, background, perspective, and visual depth"),
            "characterAnalysis" to Schema.string(description = "Character count, positions, clothing, colors, body form, facial expression, pose, and gaze direction (or 'No characters detected')"),
            "environmentAnalysis" to Schema.string(description = "Location, weather, lighting direction/quality, atmosphere, and dominant color palette"),
            "movableElements" to Schema.array(
                items = Schema.string(),
                description = "Specific elements that can move naturally (e.g., hair in wind, drifting fog, flowing water, swaying leaves, blinking eyes, clouds)"
            ),
            "stableElements" to Schema.array(
                items = Schema.string(),
                description = "Static structural or identity elements that must remain stable and consistent (buildings, terrain, character facial identity, limb count)"
            ),
            "suggestedPrompt" to Schema.string(description = "A friendly beginner starter video prompt matching the scene")
        )
    )

    private val motionPlanSchema = Schema.obj(
        properties = mapOf(
            "cameraMovement" to Schema.string(description = "Chosen camera movement from standard film grammar (e.g., Slow Zoom In, Dolly In, Orbit Camera, Tracking Shot, Parallax Movement, Static Camera)"),
            "cameraAngle" to Schema.string(description = "Chosen camera angle (e.g., Eye Level, Low Angle, High Angle, Close Up, Medium Shot, Wide Shot)"),
            "motionEffects" to Schema.array(
                items = Schema.string(),
                description = "Restrained, realistic motion effects matching the scene (e.g., Moving Fog, Natural Wind, Hair Movement, Water Movement)"
            ),
            "characterConsistencyDirectives" to Schema.string(description = "Strict rules preserving face, clothing, colors, anatomy, character count, and background continuity"),
            "lightingAndAtmosphere" to Schema.string(description = "Cinematic lighting, contrast, color mood, and atmospheric treatment"),
            "professionalVideoPrompt" to Schema.string(description = "Technical, non-conflicting English prompt optimized for AI image-to-video generation, preserving user intent"),
            "qualityControlChecks" to Schema.array(
                items = Schema.string(),
                description = "Summary of 9 QC checks verifying prompt-image alignment, motion realism, camera restraint, non-contradiction, character consistency, focus, duration fit, complexity, and model fit"
            ),
            "autoFixesApplied" to Schema.string(description = "Any automatic refinements applied to prevent conflicting or excessive motion, or 'None needed'"),
            "needsClarification" to Schema.boolean(description = "True ONLY if the user prompt is extremely vague/ambiguous and could mean multiple contradictory directions"),
            "clarificationQuestion" to Schema.string(description = "Single crucial clarifying question in the user's language if needsClarification is true, else empty"),
            "clarificationSuggestions" to Schema.array(
                items = Schema.string(),
                description = "Up to 3 short selectable answers if needsClarification is true, else empty"
            ),
            "revisionSummary" to Schema.string(description = "Concise summary of the planned direction or revision applied")
        )
    )

    private val primaryAnalysisModel: GenerativeModel by lazy {
        createJsonModel("gemini-4-hydrogen", ThinkingLevel.LOW, imageAnalysisSchema)
    }

    private val fallbackAnalysisModel: GenerativeModel by lazy {
        createJsonModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, imageAnalysisSchema)
    }

    private val primaryDirectorModel: GenerativeModel by lazy {
        createJsonModel("gemini-4-hydrogen", ThinkingLevel.LOW, motionPlanSchema)
    }

    private val fallbackDirectorModel: GenerativeModel by lazy {
        createJsonModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, motionPlanSchema)
    }

    private fun createJsonModel(
        modelName: String,
        level: ThinkingLevel,
        schema: Schema
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = modelName,
        generationConfig = generationConfig {
            responseMimeType = "application/json"
            responseSchema = schema
            maxOutputTokens = 4096
            thinkingConfig = thinkingConfig {
                thinkingLevel = level
            }
        }
    )

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient failure; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    private suspend fun streamJson(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        promptContent: Content
    ): JSONObject {
        val rawJson = runWithFallback(primary, fallback) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(promptContent).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                }
            }
            buffer.toString()
        }
        if (rawJson.isBlank()) {
            throw IllegalStateException("Gemini returned an empty response.")
        }
        return JSONObject(rawJson)
    }

    suspend fun analyzeImage(bitmap: Bitmap): Result<ImageAnalysisResult> {
        return try {
            val prompt = content {
                image(bitmap)
                text(
                    """
                    You are an expert Cinematographer and Visual Scene Analyst for Motion AI Studio.
                    Analyze this image thoroughly across 5 dimensions:
                    A. Visual Objects (humans, animals, buildings, vehicles, trees, nature, objects, background).
                    B. Visual Composition (positions, foreground, midground, background, perspective, depth).
                    C. Character Analysis (count, positions, clothing, colors, body shape, expression, pose, gaze).
                    D. Environment Analysis (location, weather, lighting, atmosphere, dominant colors).
                    E. Motion Possibilities: strictly separate which elements CAN move naturally (movableElements) vs which elements MUST stay anchored/consistent (stableElements). Do not animate everything indiscriminately.
                    Also suggest a natural, beginner-friendly 1-sentence motion prompt in Indonesian/English matching the scene.
                    """.trimIndent()
                )
            }
            val json = streamJson(primaryAnalysisModel, fallbackAnalysisModel, prompt)
            Result.success(
                ImageAnalysisResult(
                    sceneTitle = json.optString("sceneTitle", "Untitled Scene"),
                    visualObjects = json.optString("visualObjects", ""),
                    visualComposition = json.optString("visualComposition", ""),
                    characterAnalysis = json.optString("characterAnalysis", ""),
                    environmentAnalysis = json.optString("environmentAnalysis", ""),
                    movableElements = json.optJSONArray("movableElements").toStringList(),
                    stableElements = json.optJSONArray("stableElements").toStringList(),
                    suggestedPrompt = json.optString("suggestedPrompt", "")
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Image analysis failed", e)
            Result.failure(e)
        }
    }

    suspend fun planAndOptimizeMotion(
        bitmap: Bitmap,
        analysis: ImageAnalysisResult?,
        userPrompt: String,
        style: VideoStyle,
        aspectRatio: String,
        durationSeconds: Int,
        resolution: String,
        audioMode: AudioMode,
        targetModelName: String,
        skipClarification: Boolean = false
    ): Result<MotionPlan> {
        return try {
            val effectiveUserPrompt = userPrompt.ifBlank {
                analysis?.suggestedPrompt?.ifBlank { "Animate this scene with subtle cinematic motion." }
                    ?: "Animate this scene with subtle cinematic motion."
            }
            val prompt = content {
                image(bitmap)
                text(
                    """
                    You are the AI Director, Prompt Engineer, Character Consistency Engine, and Quality Control Lead for Motion AI Studio.
                    
                    USER INSTRUCTION (any language, preserve core intent): "$effectiveUserPrompt"
                    SELECTED STYLE: ${style.displayName} (${style.visualGuide})
                    VIDEO PARAMETERS: Aspect Ratio=$aspectRatio, Duration=${durationSeconds}s, Resolution=$resolution, Audio=${audioMode.label}, Target Video Model=$targetModelName
                    
                    PRIOR IMAGE ANALYSIS:
                    - Objects: ${analysis?.visualObjects ?: "Analyze directly from image"}
                    - Composition: ${analysis?.visualComposition ?: "Analyze directly from image"}
                    - Characters: ${analysis?.characterAnalysis ?: "Analyze directly from image"}
                    - Environment: ${analysis?.environmentAnalysis ?: "Analyze directly from image"}
                    - Movable Elements: ${analysis?.movableElements?.joinToString(", ") ?: "Natural elements"}
                    - Stable Elements: ${analysis?.stableElements?.joinToString(", ") ?: "Structures and character identity"}

                    RULES:
                    1. Select ONE cohesive camera movement from: [Slow Zoom In, Slow Zoom Out, Dolly In, Dolly Out, Tracking Shot, Pan Left, Pan Right, Tilt Up, Tilt Down, Orbit Camera, Crane Movement, Handheld Camera, Cinematic Push In, Parallax Movement, Static Camera].
                    2. Select ONE camera angle from: [Eye Level, Low Angle, High Angle, Bird's Eye View, Worm's Eye View, Dutch Angle, Close Up, Extreme Close Up, Medium Shot, Wide Shot].
                    3. Select ONLY appropriate motion effects from: [Natural Wind, Floating Particles, Moving Fog, Rain, Smoke, Fire, Water Movement, Hair Movement, Cloth Movement, Character Movement, Environmental Animation]. Never force all effects at once.
                    4. CHARACTER CONSISTENCY ENGINE: Preserve exact face, outfit, colors, body proportions, character count, anatomy (no extra limbs), and background continuity. If the user asks for character stillness with moving environment, explicitly lock character stillness.
                    5. QUALITY CONTROL: Verify prompt matches the image, motion fits ${durationSeconds}s, no contradictory camera/motion directives, main subject remains hero focus, and optimize the final `professionalVideoPrompt` in clean English for $targetModelName.
                    6. CLARIFICATION CHECK: Set `needsClarification` = ${if (skipClarification) "false (user already confirmed)" else "true ONLY if the user prompt is fewer than 3 vague words or genuinely ambiguous; otherwise false"}. If true, ask ONE crucial clarifying question in the same language as the user's prompt with up to 3 short options.
                    """.trimIndent()
                )
            }
            val json = streamJson(primaryDirectorModel, fallbackDirectorModel, prompt)
            Result.success(parseMotionPlan(json, effectiveUserPrompt))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Motion planning failed", e)
            Result.failure(e)
        }
    }

    suspend fun reviseMotionPlan(
        bitmap: Bitmap,
        previousPlan: MotionPlan,
        revisionInstruction: String,
        style: VideoStyle,
        durationSeconds: Int,
        targetModelName: String
    ): Result<MotionPlan> {
        return try {
            val prompt = content {
                image(bitmap)
                text(
                    """
                    You are the AI Conversational Video Editor & Director for Motion AI Studio.
                    The user wants to REVISE an already generated video while keeping the reference image, character identity, visual style (${style.displayName}), and all unmodified elements consistent.
                    
                    PREVIOUS USER PROMPT: "${previousPlan.userPrompt}"
                    PREVIOUS TECHNICAL PROMPT: "${previousPlan.professionalVideoPrompt}"
                    PREVIOUS CAMERA: ${previousPlan.cameraMovement} (${previousPlan.cameraAngle})
                    PREVIOUS MOTION EFFECTS: ${previousPlan.motionEffects.joinToString(", ")}
                    
                    USER REVISION REQUEST: "$revisionInstruction"
                    TARGET MODEL: $targetModelName (${durationSeconds}s)
                    
                    Apply ONLY the requested revision (e.g., slower camera, thicker fog, darker lighting, keep face unchanged, new subject trajectory) while preserving everything else from the reference image and previous plan.
                    Set `needsClarification` = false. Provide a clear `revisionSummary` explaining what changed.
                    """.trimIndent()
                )
            }
            val json = streamJson(primaryDirectorModel, fallbackDirectorModel, prompt)
            val combinedUserPrompt = "${previousPlan.userPrompt} | Revision: $revisionInstruction"
            Result.success(parseMotionPlan(json, combinedUserPrompt))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Conversational revision failed", e)
            Result.failure(e)
        }
    }

    private fun parseMotionPlan(json: JSONObject, userPrompt: String): MotionPlan {
        return MotionPlan(
            cameraMovement = json.optString("cameraMovement", "Slow Zoom In"),
            cameraAngle = json.optString("cameraAngle", "Eye Level"),
            motionEffects = json.optJSONArray("motionEffects").toStringList(),
            characterConsistencyDirectives = json.optString(
                "characterConsistencyDirectives",
                "Preserve exact character identity, wardrobe, anatomy, and background continuity."
            ),
            lightingAndAtmosphere = json.optString("lightingAndAtmosphere", "Cinematic balanced lighting"),
            userPrompt = userPrompt,
            professionalVideoPrompt = json.optString("professionalVideoPrompt", userPrompt),
            qualityControlChecks = json.optJSONArray("qualityControlChecks").toStringList(),
            autoFixesApplied = json.optString("autoFixesApplied", "None needed"),
            needsClarification = json.optBoolean("needsClarification", false),
            clarificationQuestion = json.optString("clarificationQuestion", ""),
            clarificationSuggestions = json.optJSONArray("clarificationSuggestions").toStringList(),
            revisionSummary = json.optString("revisionSummary", "")
        )
    }

    private fun JSONArray?.toStringList(): List<String> {
        if (this == null) return emptyList()
        return (0 until length()).mapNotNull { idx ->
            optString(idx).takeIf { it.isNotBlank() }
        }
    }

    private companion object {
        const val TAG = "MotionAiEngine"
        const val PRIMARY_TIMEOUT_MS = 25_000L
        const val FALLBACK_TIMEOUT_MS = 35_000L
        val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
        val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
        val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
            "unavailable",
            "overloaded",
            "high demand",
            "resource exhausted",
            "resource_exhausted",
            "quota",
            "rate limit",
            "too many requests",
            "deadline exceeded"
        )
    }
}
