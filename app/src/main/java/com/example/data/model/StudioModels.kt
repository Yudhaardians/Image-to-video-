package com.example.data.model

import android.graphics.Bitmap
import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class VideoStyle(
    val displayName: String,
    val visualGuide: String
) {
    ULTRA_REALISTIC(
        "Ultra Realistic",
        "Photorealistic lighting, authentic physical inertia, true-to-life textures, zero artificial distortion."
    ),
    CINEMATIC_MOVIE(
        "Cinematic Movie",
        "Anamorphic depth of field, rich filmic contrast, motivated rim lighting, deliberate theatrical camera grammar."
    ),
    HORROR(
        "Horror",
        "Low-key chiaroscuro moonlight, drifting volumetric fog, eerie slow creep, tense shadows, deep cinematic contrast."
    ),
    DARK_FANTASY(
        "Dark Fantasy",
        "Atmospheric mist, arcane embers, brooding gothic tones, mystical depth and dramatic silhouette lighting."
    ),
    ACTION_MOVIE(
        "Action Movie",
        "Dynamic tracking momentum, crisp kinetic energy, dramatic sparks/debris, high-impact framing without losing subject."
    ),
    DOCUMENTARY(
        "Documentary",
        "Naturalistic field lighting, subtle handheld authenticity, restrained unexaggerated environmental motion."
    ),
    NATURE_CINEMATIC(
        "Nature Cinematic",
        "Golden-hour atmospheric depth, sweeping landscape parallax, organic wind, water, and cloud movement."
    ),
    ANIME(
        "Anime",
        "Expressive cel-shaded motion aesthetics, flowing hair and cloth arcs, luminous atmospheric particles."
    ),
    THREE_D_ANIMATION(
        "3D Animation",
        "Clean stylized CG lighting, appealing subsurface scattering, smooth articulated secondary motion."
    ),
    COMMERCIAL_AD(
        "Commercial Advertisement",
        "Polished studio key lighting, crisp product hero focus, silky motorized slider push-in, clean specular highlights."
    ),
    SCIENCE_FICTION(
        "Science Fiction",
        "Holographic accents, cool cyan/violet futuristic lighting, sleek atmospheric haze and precise mechanical motion."
    ),
    HISTORICAL_FILM(
        "Historical Film",
        "Period-authentic warm film stock, natural torch or daylight ambiance, stately composed camera movement."
    ),
    MYSTERY_EXPLORATION(
        "Mystery Exploration",
        "Slow inquisitive reveal, shifting dust motes and shadows, restrained suspenseful parallax."
    ),
    PRO_PHOTO_ANIMATION(
        "Professional Photography Animation",
        "Subtle cinemagraph living-photo elegance: locked frame or micro-parallax with delicate environmental motion."
    );

    companion object {
        fun fromDisplayName(name: String): VideoStyle =
            entries.firstOrNull { it.displayName.equals(name, ignoreCase = true) || it.name == name }
                ?: CINEMATIC_MOVIE
    }
}

enum class AspectRatioOption(val value: String, val label: String) {
    LANDSCAPE_16_9("16:9", "16:9 Landscape"),
    PORTRAIT_9_16("9:16", "9:16 Portrait"),
    SQUARE_1_1("1:1", "1:1 Square");

    companion object {
        fun fromValue(v: String): AspectRatioOption =
            entries.firstOrNull { it.value == v } ?: LANDSCAPE_16_9
    }
}

enum class ResolutionOption(val value: String, val label: String) {
    HD_720P("720p", "720p HD"),
    FHD_1080P("1080p", "1080p Full HD"),
    UHD_4K("4k", "4K Ultra HD");

    companion object {
        fun fromValue(v: String): ResolutionOption =
            entries.firstOrNull { it.value.equals(v, ignoreCase = true) } ?: HD_720P
    }
}

enum class QualityTier(val label: String) {
    STANDARD("Standard"),
    HIGH("High Quality"),
    MAXIMUM("Maximum Quality");

    companion object {
        fun fromLabel(v: String): QualityTier =
            entries.firstOrNull { it.label.equals(v, ignoreCase = true) || it.name == v } ?: HIGH
    }
}

enum class AudioMode(val label: String) {
    NATIVE_AI("Native AI Audio"),
    AMBIENT("Ambient Sound"),
    NO_AUDIO("No Audio");

    companion object {
        fun fromLabel(v: String): AudioMode =
            entries.firstOrNull { it.label.equals(v, ignoreCase = true) || it.name == v } ?: NATIVE_AI
    }
}

enum class GenerationStep(val label: String, val progress: Float) {
    IDLE("Ready", 0f),
    PREPARING("Preparing", 0.1f),
    ANALYZING("Analyzing", 0.25f),
    PLANNING_MOTION("Planning Motion", 0.42f),
    OPTIMIZING_PROMPT("Optimizing Prompt", 0.58f),
    GENERATING_VIDEO("Generating Video", 0.78f),
    FINALIZING("Finalizing", 0.92f),
    COMPLETED("Completed", 1f),
    FAILED("Failed", 0f)
}

enum class ProjectStatus {
    DRAFT,
    GENERATING,
    COMPLETED,
    FAILED;

    companion object {
        fun safeParse(raw: String): ProjectStatus =
            entries.firstOrNull { it.name == raw } ?: DRAFT
    }
}

data class UploadedImageInfo(
    val displayName: String,
    val mimeType: String,
    val originalWidth: Int,
    val originalHeight: Int,
    val originalSizeBytes: Long,
    val compressedSizeBytes: Long,
    val previewBitmap: Bitmap,
    val apiBase64: String,
    val thumbBase64: String,
    val wasCompressed: Boolean
)

data class ImageAnalysisResult(
    val sceneTitle: String,
    val visualObjects: String,
    val visualComposition: String,
    val characterAnalysis: String,
    val environmentAnalysis: String,
    val movableElements: List<String>,
    val stableElements: List<String>,
    val suggestedPrompt: String
)

data class MotionPlan(
    val cameraMovement: String,
    val cameraAngle: String,
    val motionEffects: List<String>,
    val characterConsistencyDirectives: String,
    val lightingAndAtmosphere: String,
    val userPrompt: String,
    val professionalVideoPrompt: String,
    val qualityControlChecks: List<String>,
    val autoFixesApplied: String,
    val needsClarification: Boolean = false,
    val clarificationQuestion: String = "",
    val clarificationSuggestions: List<String> = emptyList(),
    val revisionSummary: String = ""
)

@Keep
@IgnoreExtraProperties
data class VideoProject(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val imageThumbBase64: String = "",
    val imageWidth: Long = 0L,
    val imageHeight: Long = 0L,
    val userPrompt: String = "",
    val professionalPrompt: String = "",
    val style: String = VideoStyle.CINEMATIC_MOVIE.displayName,
    val aspectRatio: String = AspectRatioOption.LANDSCAPE_16_9.value,
    val durationSeconds: Long = 8L,
    val resolution: String = ResolutionOption.HD_720P.value,
    val quality: String = QualityTier.HIGH.label,
    val audioMode: String = AudioMode.NATIVE_AI.label,
    val providerId: String = "gemini_omni",
    val modelName: String = "gemini-omni-1.2-flash",
    val status: String = ProjectStatus.DRAFT.name,
    val videoUri: String? = null,
    val interactionId: String? = null,
    val analysisSummary: String = "",
    val motionPlanSummary: String = "",
    val revisionCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class StudioLogEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val level: String = "INFO",
    val source: String = "GEMINI_AI",
    val modelName: String = "",
    val message: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class StudioSettings(
    @DocumentId val id: String = "",
    val userId: String = "",
    val providerId: String = "gemini_omni",
    val defaultModel: String = "gemini-omni-1.2-flash",
    val customBaseUrl: String = "https://generativelanguage.googleapis.com",
    val defaultAspectRatio: String = AspectRatioOption.LANDSCAPE_16_9.value,
    val defaultResolution: String = ResolutionOption.HD_720P.value,
    val defaultQuality: String = QualityTier.HIGH.label,
    val defaultAudioMode: String = AudioMode.NATIVE_AI.label,
    @ServerTimestamp val updatedAt: Timestamp? = null
)
