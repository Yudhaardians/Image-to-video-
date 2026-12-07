package com.example.ui.components

import android.content.Intent
import android.net.Uri
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.FileProvider
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.example.data.model.GenerationStep
import com.example.ui.theme.BorderSubtle
import com.example.ui.theme.CharcoalElevated
import com.example.ui.theme.CharcoalSurface
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.EmeraldReady
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.ObsidianBg
import java.io.File

@Composable
fun MotionStudioLogo(modifier: Modifier = Modifier) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(Brush.linearGradient(listOf(NeonPurple, ElectricBlue))),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Filled.Movie,
                contentDescription = "Motion AI Studio Logo",
                tint = Color.White,
                modifier = Modifier.size(20.dp)
            )
        }
        Spacer(Modifier.width(10.dp))
        Column {
            Text(
                text = "MOTION AI STUDIO",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = "Turn Every Image Into Cinematic Motion",
                style = MaterialTheme.typography.labelSmall,
                color = ElectricBlue
            )
        }
    }
}

@Composable
fun StudioCard(
    modifier: Modifier = Modifier,
    accentBorder: Boolean = false,
    content: @Composable () -> Unit
) {
    val borderBrush = if (accentBorder) {
        Brush.linearGradient(listOf(NeonPurple.copy(alpha = 0.65f), ElectricBlue.copy(alpha = 0.65f)))
    } else {
        Brush.linearGradient(listOf(BorderSubtle, BorderSubtle))
    }
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = CharcoalSurface,
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, borderBrush, RoundedCornerShape(18.dp))
    ) {
        Box(modifier = Modifier.padding(16.dp)) {
            content()
        }
    }
}

@Composable
fun GenerationPipelineStepper(
    currentStep: GenerationStep,
    detail: String,
    modifier: Modifier = Modifier
) {
    val orderedSteps = listOf(
        GenerationStep.PREPARING,
        GenerationStep.ANALYZING,
        GenerationStep.PLANNING_MOTION,
        GenerationStep.OPTIMIZING_PROMPT,
        GenerationStep.GENERATING_VIDEO,
        GenerationStep.FINALIZING,
        GenerationStep.COMPLETED
    )

    StudioCard(
        modifier = modifier,
        accentBorder = currentStep != GenerationStep.IDLE && currentStep != GenerationStep.FAILED
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "GENERATION PIPELINE",
                    style = MaterialTheme.typography.labelMedium,
                    color = ElectricBlue
                )
                StatusBadge(currentStep)
            }

            if (currentStep != GenerationStep.IDLE && currentStep != GenerationStep.FAILED) {
                LinearProgressIndicator(
                    progress = { currentStep.progress },
                    color = if (currentStep == GenerationStep.COMPLETED) EmeraldReady else NeonPurple,
                    trackColor = CharcoalElevated,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(50))
                )
            }

            if (detail.isNotBlank()) {
                Text(
                    text = detail,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                orderedSteps.forEach { step ->
                    val currentIdx = orderedSteps.indexOf(currentStep)
                    val stepIdx = orderedSteps.indexOf(step)
                    val isDone = currentStep == GenerationStep.COMPLETED || (currentIdx > stepIdx && currentIdx >= 0)
                    val isActive = currentStep == step
                    val dotColor by animateColorAsState(
                        targetValue = when {
                            currentStep == GenerationStep.FAILED && isActive -> CrimsonError
                            isDone -> EmeraldReady
                            isActive -> ElectricBlue
                            else -> BorderSubtle
                        },
                        label = "step_dot"
                    )
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(dotColor)
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = step.label.split(" ").first(),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isActive || isDone) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StatusBadge(step: GenerationStep) {
    val (bg, fg) = when (step) {
        GenerationStep.COMPLETED -> EmeraldReady.copy(alpha = 0.16f) to EmeraldReady
        GenerationStep.FAILED -> CrimsonError.copy(alpha = 0.16f) to CrimsonError
        GenerationStep.IDLE -> CharcoalElevated to MaterialTheme.colorScheme.onSurfaceVariant
        else -> NeonPurple.copy(alpha = 0.2f) to ElectricBlue
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(bg)
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
        when (step) {
            GenerationStep.COMPLETED -> Icon(Icons.Filled.CheckCircle, null, tint = fg, modifier = Modifier.size(13.dp))
            GenerationStep.FAILED -> Icon(Icons.Filled.Error, null, tint = fg, modifier = Modifier.size(13.dp))
            GenerationStep.IDLE -> Unit
            else -> CircularProgressIndicator(modifier = Modifier.size(12.dp), strokeWidth = 1.8.dp, color = fg)
        }
        if (step != GenerationStep.IDLE) Spacer(Modifier.width(5.dp))
        Text(
            text = step.label,
            style = MaterialTheme.typography.labelSmall,
            color = fg
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VideoPlayerCard(
    videoPathOrUri: String,
    modelUsed: String,
    onDownload: () -> Unit,
    onRegenerate: () -> Unit,
    onCreateVariation: () -> Unit,
    onEditPrompt: () -> Unit,
    onSaveProject: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val mediaUri = remember(videoPathOrUri) {
        if (videoPathOrUri.startsWith("http", ignoreCase = true)) {
            Uri.parse(videoPathOrUri)
        } else {
            Uri.fromFile(File(videoPathOrUri.removePrefix("file://")))
        }
    }

    val exoPlayer = remember(mediaUri) {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(mediaUri))
            repeatMode = Player.REPEAT_MODE_ALL
            prepare()
            playWhenReady = true
        }
    }

    DisposableEffect(exoPlayer) {
        onDispose {
            exoPlayer.release()
        }
    }

    StudioCard(modifier = modifier, accentBorder = true) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "VIDEO PREVIEW",
                    style = MaterialTheme.typography.labelMedium,
                    color = EmeraldReady
                )
                Text(
                    text = modelUsed,
                    style = MaterialTheme.typography.labelSmall,
                    color = ElectricBlue
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(14.dp))
                    .background(ObsidianBg)
                    .border(1.dp, BorderSubtle, RoundedCornerShape(14.dp))
            ) {
                AndroidView(
                    factory = { ctx ->
                        PlayerView(ctx).apply {
                            player = exoPlayer
                            useController = true
                            layoutParams = FrameLayout.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )
                        }
                    },
                    update = { view ->
                        view.player = exoPlayer
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Button(
                    onClick = onDownload,
                    colors = ButtonDefaults.buttonColors(containerColor = NeonPurple, contentColor = Color.White),
                    modifier = Modifier.testTag("download_video_button")
                ) {
                    Icon(Icons.Filled.Download, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Download MP4")
                }

                OutlinedButton(
                    onClick = {
                        val file = File(videoPathOrUri.removePrefix("file://"))
                        if (file.exists()) {
                            val shareUri = FileProvider.getUriForFile(
                                context,
                                "${context.packageName}.fileprovider",
                                file
                            )
                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "video/mp4"
                                putExtra(Intent.EXTRA_STREAM, shareUri)
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            context.startActivity(Intent.createChooser(shareIntent, "Share Motion AI Video"))
                        }
                    }
                ) {
                    Icon(Icons.Filled.Share, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Share")
                }

                OutlinedButton(onClick = onRegenerate) {
                    Icon(Icons.Filled.Refresh, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Regenerate")
                }

                OutlinedButton(onClick = onCreateVariation) {
                    Icon(Icons.Filled.AutoAwesome, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Variation")
                }

                OutlinedButton(onClick = onEditPrompt) {
                    Icon(Icons.Filled.Edit, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Edit Prompt")
                }

                OutlinedButton(onClick = onSaveProject) {
                    Icon(Icons.Filled.BookmarkAdd, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Save Project")
                }
            }
        }
    }
}
