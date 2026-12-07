package com.example.ui.screens

import android.content.ClipDescription
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.draganddrop.dragAndDropTarget
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.MovieFilter
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draganddrop.DragAndDropEvent
import androidx.compose.ui.draganddrop.DragAndDropTarget
import androidx.compose.ui.draganddrop.mimeTypes
import androidx.compose.ui.draganddrop.toAndroidDragEvent
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.AudioMode
import com.example.data.model.GenerationStep
import com.example.data.model.ImageAnalysisResult
import com.example.data.model.MotionPlan
import com.example.data.model.QualityTier
import com.example.data.model.VideoStyle
import com.example.data.video.VideoProviderRegistry
import com.example.ui.components.GenerationPipelineStepper
import com.example.ui.components.StudioCard
import com.example.ui.components.VideoPlayerCard
import com.example.ui.theme.AmberWarn
import com.example.ui.theme.BorderSubtle
import com.example.ui.theme.CharcoalElevated
import com.example.ui.theme.CharcoalHigh
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.EmeraldReady
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.ObsidianBg
import com.example.ui.viewmodel.StudioUiState
import com.example.ui.viewmodel.UiState
import com.example.util.MediaUtils

@Composable
fun CreateStudioScreen(
    uiState: StudioUiState,
    onImagePicked: (android.net.Uri) -> Unit,
    onRemoveImage: () -> Unit,
    onRetryAnalysis: () -> Unit,
    onUserPromptChanged: (String) -> Unit,
    onProfessionalPromptChanged: (String) -> Unit,
    onSelectStyle: (VideoStyle) -> Unit,
    onSelectAspectRatio: (com.example.data.model.AspectRatioOption) -> Unit,
    onSelectDuration: (Int) -> Unit,
    onSelectResolution: (com.example.data.model.ResolutionOption) -> Unit,
    onSelectQuality: (QualityTier) -> Unit,
    onSelectAudioMode: (AudioMode) -> Unit,
    onSelectSampleCount: (Int) -> Unit,
    onPlanOnly: () -> Unit,
    onGenerateVideo: () -> Unit,
    onSubmitClarification: (String) -> Unit,
    onRevisionInputChanged: (String) -> Unit,
    onSubmitRevision: (String) -> Unit,
    onDownloadVideo: () -> Unit,
    onSaveProject: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) onImagePicked(uri)
    }

    val openPicker: () -> Unit = {
        photoPickerLauncher.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
        )
    }

    var focusPromptEdit by remember { mutableStateOf(false) }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWideStudio = maxWidth >= 840.dp

        if (isWideStudio) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // PANEL KIRI
                LazyColumn(
                    modifier = Modifier
                        .weight(0.46f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    contentPadding = PaddingValues(bottom = 24.dp)
                ) {
                    item {
                        LeftPanelContent(
                            uiState = uiState,
                            onPickImage = openPicker,
                            onImageDropped = onImagePicked,
                            onRemoveImage = onRemoveImage,
                            onUserPromptChanged = onUserPromptChanged,
                            onSelectStyle = onSelectStyle,
                            onSelectAspectRatio = onSelectAspectRatio,
                            onSelectDuration = onSelectDuration,
                            onSelectResolution = onSelectResolution,
                            onSelectQuality = onSelectQuality,
                            onSelectAudioMode = onSelectAudioMode,
                            onSelectSampleCount = onSelectSampleCount,
                            onPlanOnly = onPlanOnly,
                            onGenerateVideo = onGenerateVideo
                        )
                    }
                }

                // PANEL KANAN
                LazyColumn(
                    modifier = Modifier
                        .weight(0.54f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    contentPadding = PaddingValues(bottom = 24.dp)
                ) {
                    item {
                        RightPanelContent(
                            uiState = uiState,
                            focusPromptEdit = focusPromptEdit,
                            onRetryAnalysis = onRetryAnalysis,
                            onProfessionalPromptChanged = onProfessionalPromptChanged,
                            onSubmitClarification = onSubmitClarification,
                            onRevisionInputChanged = onRevisionInputChanged,
                            onSubmitRevision = onSubmitRevision,
                            onDownloadVideo = onDownloadVideo,
                            onRegenerate = onGenerateVideo,
                            onCreateVariation = {
                                onSelectSampleCount(2)
                                onGenerateVideo()
                            },
                            onEditPrompt = { focusPromptEdit = !focusPromptEdit },
                            onSaveProject = onSaveProject,
                            onOpenSettings = onOpenSettings
                        )
                    }
                }
            }
        } else {
            // Vertical layout for Android phones & compact screens
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    LeftPanelContent(
                        uiState = uiState,
                        onPickImage = openPicker,
                        onImageDropped = onImagePicked,
                        onRemoveImage = onRemoveImage,
                        onUserPromptChanged = onUserPromptChanged,
                        onSelectStyle = onSelectStyle,
                        onSelectAspectRatio = onSelectAspectRatio,
                        onSelectDuration = onSelectDuration,
                        onSelectResolution = onSelectResolution,
                        onSelectQuality = onSelectQuality,
                        onSelectAudioMode = onSelectAudioMode,
                        onSelectSampleCount = onSelectSampleCount,
                        onPlanOnly = onPlanOnly,
                        onGenerateVideo = onGenerateVideo
                    )
                }
                item {
                    RightPanelContent(
                        uiState = uiState,
                        focusPromptEdit = focusPromptEdit,
                        onRetryAnalysis = onRetryAnalysis,
                        onProfessionalPromptChanged = onProfessionalPromptChanged,
                        onSubmitClarification = onSubmitClarification,
                        onRevisionInputChanged = onRevisionInputChanged,
                        onSubmitRevision = onSubmitRevision,
                        onDownloadVideo = onDownloadVideo,
                        onRegenerate = onGenerateVideo,
                        onCreateVariation = {
                            onSelectSampleCount(2)
                            onGenerateVideo()
                        },
                        onEditPrompt = { focusPromptEdit = !focusPromptEdit },
                        onSaveProject = onSaveProject,
                        onOpenSettings = onOpenSettings
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
private fun LeftPanelContent(
    uiState: StudioUiState,
    onPickImage: () -> Unit,
    onImageDropped: (android.net.Uri) -> Unit,
    onRemoveImage: () -> Unit,
    onUserPromptChanged: (String) -> Unit,
    onSelectStyle: (VideoStyle) -> Unit,
    onSelectAspectRatio: (com.example.data.model.AspectRatioOption) -> Unit,
    onSelectDuration: (Int) -> Unit,
    onSelectResolution: (com.example.data.model.ResolutionOption) -> Unit,
    onSelectQuality: (QualityTier) -> Unit,
    onSelectAudioMode: (AudioMode) -> Unit,
    onSelectSampleCount: (Int) -> Unit,
    onPlanOnly: () -> Unit,
    onGenerateVideo: () -> Unit
) {
    val activeAdapter = remember(uiState.providerId) {
        VideoProviderRegistry.getAdapter(uiState.providerId)
    }
    val caps = activeAdapter.capabilities

    var isDragOver by remember { mutableStateOf(false) }
    val dragTarget = remember {
        object : DragAndDropTarget {
            override fun onEntered(event: DragAndDropEvent) {
                isDragOver = true
            }
            override fun onExited(event: DragAndDropEvent) {
                isDragOver = false
            }
            override fun onEnded(event: DragAndDropEvent) {
                isDragOver = false
            }
            override fun onDrop(event: DragAndDropEvent): Boolean {
                isDragOver = false
                val clipData = event.toAndroidDragEvent().clipData ?: return false
                if (clipData.itemCount > 0) {
                    val uri = clipData.getItemAt(0).uri
                    if (uri != null) {
                        onImageDropped(uri)
                        return true
                    }
                }
                return false
            }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // 1. IMAGE UPLOAD SYSTEM
        StudioCard(accentBorder = isDragOver) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "1. SOURCE FRAME",
                        style = MaterialTheme.typography.labelMedium,
                        color = ElectricBlue
                    )
                    Text(
                        text = "JPG • PNG • WEBP",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                val img = uiState.uploadedImage
                if (img == null) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(175.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (isDragOver) NeonPurple.copy(alpha = 0.14f) else CharcoalElevated)
                            .border(
                                1.5.dp,
                                if (isDragOver) ElectricBlue else BorderSubtle,
                                RoundedCornerShape(14.dp)
                            )
                            .dragAndDropTarget(
                                shouldStartDragAndDrop = { event ->
                                    event.mimeTypes().any { it.startsWith("image/") }
                                },
                                target = dragTarget
                            )
                            .clickable(onClick = onPickImage)
                            .testTag("upload_image_zone"),
                        contentAlignment = Alignment.Center
                    ) {
                        if (uiState.isProcessingImage) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                CircularProgressIndicator(color = ElectricBlue)
                                Spacer(Modifier.height(8.dp))
                                Text("Validating & optimizing frame...", style = MaterialTheme.typography.bodySmall)
                            }
                        } else {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.padding(16.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.AddPhotoAlternate,
                                    contentDescription = "Upload image",
                                    tint = NeonPurple,
                                    modifier = Modifier.size(38.dp)
                                )
                                Text(
                                    text = "Tap to Upload or Drag & Drop Image",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = Color.White
                                )
                                Text(
                                    text = "Auto-triggers Gemini Multimodal Scene Analysis",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(210.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(ObsidianBg)
                            .border(1.dp, BorderSubtle, RoundedCornerShape(14.dp))
                    ) {
                        Image(
                            bitmap = img.previewBitmap.asImageBitmap(),
                            contentDescription = "Uploaded reference image",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize()
                        )
                        Row(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(8.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = ObsidianBg.copy(alpha = 0.8f),
                                modifier = Modifier
                                    .clickable(onClick = onPickImage)
                                    .testTag("replace_image_button")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Filled.SwapHoriz, null, tint = ElectricBlue, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Replace", style = MaterialTheme.typography.labelSmall, color = Color.White)
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = ObsidianBg.copy(alpha = 0.8f),
                                modifier = Modifier
                                    .clickable(onClick = onRemoveImage)
                                    .testTag("remove_image_button")
                            ) {
                                Icon(
                                    Icons.Filled.Delete,
                                    contentDescription = "Remove image",
                                    tint = CrimsonError,
                                    modifier = Modifier.padding(6.dp).size(18.dp)
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "${img.originalWidth}×${img.originalHeight}px • ${img.mimeType.uppercase().removePrefix("IMAGE/")}",
                            style = MaterialTheme.typography.labelSmall,
                            color = ElectricBlue
                        )
                        Text(
                            text = if (img.wasCompressed && img.compressedSizeBytes > 0) {
                                "${MediaUtils.formatBytes(img.originalSizeBytes)} → ${MediaUtils.formatBytes(img.compressedSizeBytes)}"
                            } else if (img.originalSizeBytes > 0) {
                                MediaUtils.formatBytes(img.originalSizeBytes)
                            } else {
                                "Project frame"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (!uiState.imageError.isNullOrBlank()) {
                    Text(
                        text = uiState.imageError,
                        style = MaterialTheme.typography.bodySmall,
                        color = CrimsonError
                    )
                }
            }
        }

        // 2. NATURAL LANGUAGE PROMPT INPUT
        StudioCard {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "2. MOTION INSTRUCTION (ANY LANGUAGE)",
                    style = MaterialTheme.typography.labelMedium,
                    color = ElectricBlue
                )
                OutlinedTextField(
                    value = uiState.userPrompt,
                    onValueChange = onUserPromptChanged,
                    placeholder = {
                        Text(
                            "Contoh: Buat gambar ini menjadi video horor, hantu bergerak perlahan mendekati kamera, kabut bergerak...",
                            style = MaterialTheme.typography.bodySmall
                        )
                    },
                    minLines = 3,
                    maxLines = 6,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = NeonPurple,
                        unfocusedBorderColor = BorderSubtle,
                        focusedContainerColor = CharcoalElevated,
                        unfocusedContainerColor = CharcoalElevated
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("prompt_input_field")
                )
                Text(
                    text = "No camera jargon needed — Gemini AI Director automatically selects camera grammar, lighting, and character lock.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // 3. VIDEO STYLE INTELLIGENCE (14 GENRES)
        StudioCard {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "3. CINEMATIC STYLE (${VideoStyle.entries.size} GENRES)",
                    style = MaterialTheme.typography.labelMedium,
                    color = ElectricBlue
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(VideoStyle.entries) { style ->
                        val selected = uiState.selectedStyle == style
                        FilterChip(
                            selected = selected,
                            onClick = { onSelectStyle(style) },
                            label = { Text(style.displayName, style = MaterialTheme.typography.bodySmall) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = NeonPurple,
                                selectedLabelColor = Color.White,
                                containerColor = CharcoalElevated,
                                labelColor = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        )
                    }
                }
                Text(
                    text = uiState.selectedStyle.visualGuide,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // 4. VIDEO SETTINGS (Dynamic per active Video Provider Adapter)
        StudioCard {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "4. VIDEO OUTPUT SETTINGS",
                        style = MaterialTheme.typography.labelMedium,
                        color = ElectricBlue
                    )
                    Text(
                        text = uiState.modelName,
                        style = MaterialTheme.typography.labelSmall,
                        color = NeonPurple
                    )
                }

                // Aspect Ratio
                SettingRowLabel("Aspect Ratio")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    caps.supportedAspectRatios.forEach { ratio ->
                        FilterChip(
                            selected = uiState.aspectRatio == ratio,
                            onClick = { onSelectAspectRatio(ratio) },
                            label = { Text(ratio.label, style = MaterialTheme.typography.labelSmall) },
                            colors = studioChipColors()
                        )
                    }
                }

                // Duration (only model-supported durations)
                SettingRowLabel("Duration (Supported by ${uiState.modelName})")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    caps.supportedDurationsSeconds.forEach { sec ->
                        FilterChip(
                            selected = uiState.durationSeconds == sec,
                            onClick = { onSelectDuration(sec) },
                            label = { Text("${sec}s", style = MaterialTheme.typography.labelSmall) },
                            colors = studioChipColors()
                        )
                    }
                }

                // Resolution
                SettingRowLabel("Resolution")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    caps.supportedResolutions.forEach { res ->
                        FilterChip(
                            selected = uiState.resolution == res,
                            onClick = { onSelectResolution(res) },
                            label = { Text(res.label, style = MaterialTheme.typography.labelSmall) },
                            colors = studioChipColors()
                        )
                    }
                }

                // Quality
                SettingRowLabel("Render Quality")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    QualityTier.entries.forEach { q ->
                        FilterChip(
                            selected = uiState.quality == q,
                            onClick = { onSelectQuality(q) },
                            label = { Text(q.label, style = MaterialTheme.typography.labelSmall) },
                            colors = studioChipColors()
                        )
                    }
                }

                // Audio
                SettingRowLabel("Audio Track")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AudioMode.entries.forEach { mode ->
                        if (mode != AudioMode.NATIVE_AI || caps.supportsNativeAudio) {
                            FilterChip(
                                selected = uiState.audioMode == mode,
                                onClick = { onSelectAudioMode(mode) },
                                label = { Text(mode.label, style = MaterialTheme.typography.labelSmall) },
                                colors = studioChipColors()
                            )
                        }
                    }
                }

                // Variations
                if (caps.maxVariations > 1) {
                    SettingRowLabel("Output Count")
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(1, 2).forEach { count ->
                            FilterChip(
                                selected = uiState.sampleCount == count,
                                onClick = { onSelectSampleCount(count) },
                                label = { Text(if (count == 1) "1 Video" else "2 Variations", style = MaterialTheme.typography.labelSmall) },
                                colors = studioChipColors()
                            )
                        }
                    }
                }
            }
        }

        // PRIMARY ACTIONS
        val isBusy = uiState.generationStep != GenerationStep.IDLE &&
            uiState.generationStep != GenerationStep.COMPLETED &&
            uiState.generationStep != GenerationStep.FAILED

        OutlinedButton(
            onClick = onPlanOnly,
            enabled = !isBusy && uiState.uploadedImage != null,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(Icons.Filled.AutoAwesome, null, tint = ElectricBlue, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Preview AI Director Plan & Quality Control")
        }

        Button(
            onClick = onGenerateVideo,
            enabled = !isBusy && uiState.uploadedImage != null,
            colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent),
            contentPadding = PaddingValues(0.dp),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(58.dp)
                .testTag("generate_video_button")
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.horizontalGradient(
                            if (uiState.uploadedImage != null && !isBusy) {
                                listOf(NeonPurple, ElectricBlue)
                            } else {
                                listOf(CharcoalHigh, CharcoalHigh)
                            }
                        ),
                        RoundedCornerShape(16.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (isBusy) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = Color.White,
                            strokeWidth = 2.dp
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = "${uiState.generationStep.label.uppercase()}...",
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                    }
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.PlayArrow, null, tint = Color.White, modifier = Modifier.size(22.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "GENERATE VIDEO",
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RightPanelContent(
    uiState: StudioUiState,
    focusPromptEdit: Boolean,
    onRetryAnalysis: () -> Unit,
    onProfessionalPromptChanged: (String) -> Unit,
    onSubmitClarification: (String) -> Unit,
    onRevisionInputChanged: (String) -> Unit,
    onSubmitRevision: (String) -> Unit,
    onDownloadVideo: () -> Unit,
    onRegenerate: () -> Unit,
    onCreateVariation: () -> Unit,
    onEditPrompt: () -> Unit,
    onSaveProject: () -> Unit,
    onOpenSettings: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // 1. GENERATION STATUS PIPELINE
        GenerationPipelineStepper(
            currentStep = uiState.generationStep,
            detail = uiState.generationDetail
        )

        // Error or API Config Notice
        if (!uiState.videoGenerationError.isNullOrBlank()) {
            StudioCard {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.Warning,
                            contentDescription = null,
                            tint = if (uiState.needsApiConfigurationNotice) AmberWarn else CrimsonError
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (uiState.needsApiConfigurationNotice) "Video API Setup Required" else "Generation Error",
                            style = MaterialTheme.typography.titleSmall,
                            color = if (uiState.needsApiConfigurationNotice) AmberWarn else CrimsonError
                        )
                    }
                    Text(
                        text = uiState.videoGenerationError,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (uiState.needsApiConfigurationNotice) {
                        Button(
                            onClick = onOpenSettings,
                            colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue, contentColor = ObsidianBg)
                        ) {
                            Icon(Icons.Filled.Settings, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Open AI Settings", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // 2. VIDEO PREVIEW & EXPORT (when generated)
        val generated = uiState.generatedResult
        if (generated != null) {
            VideoPlayerCard(
                videoPathOrUri = generated.localVideoPath,
                modelUsed = generated.modelUsed,
                onDownload = onDownloadVideo,
                onRegenerate = onRegenerate,
                onCreateVariation = onCreateVariation,
                onEditPrompt = onEditPrompt,
                onSaveProject = onSaveProject
            )
        }

        // 3. AI CONVERSATIONAL VIDEO EDITOR (shown once a motion plan or video exists)
        if (uiState.motionPlanState is UiState.Success && uiState.uploadedImage != null) {
            val quickRevisions = listOf(
                "Gerakan kameranya lebih lambat",
                "Tambahkan kabut yang lebih tebal",
                "Jangan mengubah wajah karakter",
                "Buat pencahayaan lebih gelap"
            )
            StudioCard(accentBorder = generated != null) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.MovieFilter, null, tint = NeonPurple, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "AI CONVERSATIONAL VIDEO EDITOR",
                            style = MaterialTheme.typography.labelMedium,
                            color = ElectricBlue
                        )
                    }
                    if (!uiState.revisionNotice.isNullOrBlank()) {
                        Text(
                            text = uiState.revisionNotice,
                            style = MaterialTheme.typography.bodySmall,
                            color = EmeraldReady
                        )
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        quickRevisions.forEach { chip ->
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = CharcoalElevated,
                                modifier = Modifier
                                    .border(1.dp, BorderSubtle, RoundedCornerShape(50))
                                    .clickable { onSubmitRevision(chip) }
                            ) {
                                Text(
                                    text = chip,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = uiState.revisionInput,
                            onValueChange = onRevisionInputChanged,
                            placeholder = {
                                Text("Minta revisi lanjutan (mis. kamera lebih lambat)...", style = MaterialTheme.typography.bodySmall)
                            },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = ElectricBlue,
                                unfocusedBorderColor = BorderSubtle,
                                focusedContainerColor = CharcoalElevated,
                                unfocusedContainerColor = CharcoalElevated
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = { onSubmitRevision(uiState.revisionInput) },
                            enabled = !uiState.isRevising && uiState.revisionInput.isNotBlank(),
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(NeonPurple)
                        ) {
                            if (uiState.isRevising) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
                            } else {
                                Icon(Icons.AutoMirrored.Filled.Send, "Apply revision", tint = Color.White)
                            }
                        }
                    }
                }
            }
        }

        // Clarification Card if ambiguous
        val planForClarify = (uiState.motionPlanState as? UiState.Success)?.data
        if (planForClarify != null && planForClarify.needsClarification && planForClarify.clarificationQuestion.isNotBlank()) {
            StudioCard(accentBorder = true) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "AI DIRECTOR CLARIFICATION",
                        style = MaterialTheme.typography.labelMedium,
                        color = AmberWarn
                    )
                    Text(
                        text = planForClarify.clarificationQuestion,
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        planForClarify.clarificationSuggestions.forEach { option ->
                            OutlinedButton(onClick = { onSubmitClarification(option) }) {
                                Text(option)
                            }
                        }
                    }
                }
            }
        }

        // 4. AI IMAGE ANALYSIS CARD
        StudioCard {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "AI IMAGE UNDERSTANDING",
                        style = MaterialTheme.typography.labelMedium,
                        color = ElectricBlue
                    )
                    if (uiState.uploadedImage != null) {
                        IconButton(onClick = onRetryAnalysis, modifier = Modifier.size(32.dp)) {
                            Icon(Icons.Filled.Refresh, "Re-analyze image", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                        }
                    }
                }

                when (val state = uiState.analysisState) {
                    UiState.Idle -> {
                        Text(
                            text = "Upload an image to inspect Visual Objects, Composition, Character Lock, Environment, and Natural Motion Possibilities.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    UiState.Loading -> {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), color = ElectricBlue, strokeWidth = 2.dp)
                            Spacer(Modifier.width(10.dp))
                            Text("Gemini Multimodal analyzing frame...", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    is UiState.Error -> {
                        Text(state.message, style = MaterialTheme.typography.bodySmall, color = CrimsonError)
                    }
                    is UiState.Success -> {
                        AnalysisDetailsView(state.data)
                    }
                }
            }
        }

        // 5. AI DIRECTOR, MOTION PLAN & DUAL PROMPT INSPECTOR
        StudioCard {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.CameraAlt, null, tint = NeonPurple, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "AI DIRECTOR & MOTION PLAN",
                        style = MaterialTheme.typography.labelMedium,
                        color = ElectricBlue
                    )
                }

                when (val state = uiState.motionPlanState) {
                    UiState.Idle -> {
                        Text(
                            text = "Tap 'Preview AI Director Plan' or 'GENERATE VIDEO' to build the camera movement, character consistency rules, and optimized prompt.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    UiState.Loading -> {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), color = NeonPurple, strokeWidth = 2.dp)
                            Spacer(Modifier.width(10.dp))
                            Text("Engineering cinematic prompt & running 9-point Quality Control...", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    is UiState.Error -> {
                        Text(state.message, style = MaterialTheme.typography.bodySmall, color = CrimsonError)
                    }
                    is UiState.Success -> {
                        MotionPlanDetailsView(
                            plan = state.data,
                            editableProfessionalPrompt = uiState.editableProfessionalPrompt,
                            expandPromptEditor = focusPromptEdit,
                            onProfessionalPromptChanged = onProfessionalPromptChanged
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AnalysisDetailsView(analysis: ImageAnalysisResult) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = analysis.sceneTitle,
            style = MaterialTheme.typography.titleMedium,
            color = Color.White
        )
        DetailBlock("A. Visual Objects", analysis.visualObjects)
        DetailBlock("B. Composition", analysis.visualComposition)
        DetailBlock("C. Character Analysis", analysis.characterAnalysis)
        DetailBlock("D. Environment", analysis.environmentAnalysis)
        if (analysis.movableElements.isNotEmpty()) {
            Text("E. Natural Motion Candidates", style = MaterialTheme.typography.labelSmall, color = EmeraldReady)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                analysis.movableElements.forEach { el ->
                    TagBadge(el, EmeraldReady)
                }
            }
        }
        if (analysis.stableElements.isNotEmpty()) {
            Text("Locked Stable Elements", style = MaterialTheme.typography.labelSmall, color = AmberWarn)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                analysis.stableElements.forEach { el ->
                    TagBadge(el, AmberWarn)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MotionPlanDetailsView(
    plan: MotionPlan,
    editableProfessionalPrompt: String,
    expandPromptEditor: Boolean,
    onProfessionalPromptChanged: (String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            TagBadge("Camera: ${plan.cameraMovement}", ElectricBlue)
            TagBadge("Angle: ${plan.cameraAngle}", NeonPurple)
            plan.motionEffects.forEach { eff ->
                TagBadge(eff, EmeraldReady)
            }
        }

        DetailBlock("Character Consistency Lock", plan.characterConsistencyDirectives, Icons.Filled.Shield)
        DetailBlock("Lighting & Atmosphere", plan.lightingAndAtmosphere)

        // Dual Prompt Storage
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = CharcoalElevated,
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, BorderSubtle, RoundedCornerShape(12.dp))
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("USER PROMPT (ORIGINAL)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(plan.userPrompt, style = MaterialTheme.typography.bodySmall, color = Color.White)

                Spacer(Modifier.height(4.dp))
                Text("PROFESSIONAL VIDEO PROMPT (AI ENGINEERED)", style = MaterialTheme.typography.labelSmall, color = ElectricBlue)
                OutlinedTextField(
                    value = editableProfessionalPrompt,
                    onValueChange = onProfessionalPromptChanged,
                    minLines = if (expandPromptEditor) 4 else 2,
                    maxLines = 6,
                    textStyle = MaterialTheme.typography.labelMedium.copy(color = Color.White),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = ElectricBlue,
                        unfocusedBorderColor = BorderSubtle,
                        focusedContainerColor = ObsidianBg,
                        unfocusedContainerColor = ObsidianBg
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        AnimatedVisibility(visible = plan.qualityControlChecks.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.CheckCircle, null, tint = EmeraldReady, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("QUALITY CONTROL VERIFIED", style = MaterialTheme.typography.labelSmall, color = EmeraldReady)
                }
                plan.qualityControlChecks.take(4).forEach { qc ->
                    Text("• $qc", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (plan.autoFixesApplied.isNotBlank() && !plan.autoFixesApplied.equals("None needed", ignoreCase = true)) {
                    Text("Auto-fix: ${plan.autoFixesApplied}", style = MaterialTheme.typography.labelSmall, color = AmberWarn)
                }
            }
        }
    }
}

@Composable
private fun DetailBlock(
    title: String,
    value: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null
) {
    if (value.isBlank()) return
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (icon != null) {
                Icon(icon, null, tint = ElectricBlue, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(4.dp))
            }
            Text(title, style = MaterialTheme.typography.labelSmall, color = ElectricBlue)
        }
        Text(value, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
private fun TagBadge(text: String, color: Color) {
    Surface(
        shape = RoundedCornerShape(50),
        color = color.copy(alpha = 0.14f),
        modifier = Modifier.border(1.dp, color.copy(alpha = 0.4f), RoundedCornerShape(50))
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = color,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun SettingRowLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

@Composable
private fun studioChipColors() = FilterChipDefaults.filterChipColors(
    selectedContainerColor = ElectricBlue.copy(alpha = 0.22f),
    selectedLabelColor = ElectricBlue,
    containerColor = CharcoalElevated,
    labelColor = MaterialTheme.colorScheme.onSurfaceVariant
)
