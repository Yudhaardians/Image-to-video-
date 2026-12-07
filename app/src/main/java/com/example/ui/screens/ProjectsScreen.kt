package com.example.ui.screens

import android.net.Uri
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.VideocamOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.example.data.model.ProjectStatus
import com.example.data.model.VideoProject
import com.example.ui.components.StudioCard
import com.example.ui.theme.AmberWarn
import com.example.ui.theme.BorderSubtle
import com.example.ui.theme.CharcoalElevated
import com.example.ui.theme.CharcoalSurface
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.EmeraldReady
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.ObsidianBg
import com.example.ui.viewmodel.UiState
import com.example.util.MediaUtils
import java.io.File
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
fun ProjectsScreen(
    projectsState: UiState<List<VideoProject>>,
    onOpenInStudio: (VideoProject) -> Unit,
    onDeleteProject: (String) -> Unit,
    onDeleteVideoOnly: (String) -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = My Projects, 1 = Video History
    var previewProject by remember { mutableStateOf<VideoProject?>(null) }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            FilterChip(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                leadingIcon = { Icon(Icons.Filled.Movie, null, modifier = Modifier.size(16.dp)) },
                label = { Text("My Projects") },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = NeonPurple,
                    selectedLabelColor = Color.White,
                    containerColor = CharcoalElevated
                )
            )
            FilterChip(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                leadingIcon = { Icon(Icons.Filled.History, null, modifier = Modifier.size(16.dp)) },
                label = { Text("Video History") },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = NeonPurple,
                    selectedLabelColor = Color.White,
                    containerColor = CharcoalElevated
                )
            )
        }

        when (projectsState) {
            UiState.Loading, UiState.Idle -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = NeonPurple)
                }
            }
            is UiState.Error -> {
                Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                    Text(projectsState.message, color = CrimsonError)
                }
            }
            is UiState.Success -> {
                val filtered = if (selectedTab == 1) {
                    projectsState.data.filter {
                        it.status == ProjectStatus.COMPLETED.name || !it.videoUri.isNullOrBlank()
                    }
                } else {
                    projectsState.data
                }

                if (filtered.isEmpty()) {
                    Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                        StudioCard {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(
                                    if (selectedTab == 1) Icons.Filled.History else Icons.Filled.Movie,
                                    null,
                                    tint = ElectricBlue,
                                    modifier = Modifier.size(36.dp)
                                )
                                Text(
                                    text = if (selectedTab == 1) "No completed video renders yet" else "No saved projects yet",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = "Projects and generated videos appear here automatically with full prompt history.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(filtered, key = { it.id }) { project ->
                            ProjectHistoryCard(
                                project = project,
                                onOpenInStudio = { onOpenInStudio(project) },
                                onPreviewVideo = { previewProject = project },
                                onDeleteVideoOnly = { onDeleteVideoOnly(project.id) },
                                onDeleteProject = { onDeleteProject(project.id) }
                            )
                        }
                    }
                }
            }
        }
    }

    val preview = previewProject
    if (preview != null && !preview.videoUri.isNullOrBlank()) {
        VideoPreviewDialog(
            title = preview.title,
            videoPathOrUri = preview.videoUri,
            onDismiss = { previewProject = null }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProjectHistoryCard(
    project: VideoProject,
    onOpenInStudio: () -> Unit,
    onPreviewVideo: () -> Unit,
    onDeleteVideoOnly: () -> Unit,
    onDeleteProject: () -> Unit
) {
    val thumb = remember(project.imageThumbBase64) {
        MediaUtils.decodeBase64Bitmap(project.imageThumbBase64)
    }
    val dateFormat = remember { SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.getDefault()) }
    val dateLabel = remember(project.updatedAt, project.createdAt) {
        val ts = project.updatedAt ?: project.createdAt
        ts?.toDate()?.let { dateFormat.format(it) } ?: "Saving..."
    }
    val statusColor = when (ProjectStatus.safeParse(project.status)) {
        ProjectStatus.COMPLETED -> EmeraldReady
        ProjectStatus.FAILED -> CrimsonError
        ProjectStatus.GENERATING -> ElectricBlue
        ProjectStatus.DRAFT -> AmberWarn
    }

    StudioCard {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.Top
            ) {
                Box(
                    modifier = Modifier
                        .size(84.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(CharcoalElevated)
                ) {
                    if (thumb != null) {
                        Image(
                            bitmap = thumb.asImageBitmap(),
                            contentDescription = project.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }

                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = project.title,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = statusColor.copy(alpha = 0.16f)
                        ) {
                            Text(
                                text = project.status,
                                style = MaterialTheme.typography.labelSmall,
                                color = statusColor,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }

                    Text(
                        text = "${project.style} • ${project.aspectRatio} • ${project.durationSeconds}s • ${project.resolution}",
                        style = MaterialTheme.typography.labelSmall,
                        color = ElectricBlue
                    )
                    Text(
                        text = "Model: ${project.modelName} • Revisions: ${project.revisionCount}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = dateLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (project.userPrompt.isNotBlank()) {
                Text(
                    text = "User: ${project.userPrompt}",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (project.professionalPrompt.isNotBlank()) {
                Text(
                    text = "Engineered: ${project.professionalPrompt}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onOpenInStudio,
                    colors = ButtonDefaults.buttonColors(containerColor = NeonPurple, contentColor = Color.White)
                ) {
                    Icon(Icons.Filled.Edit, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Open & Revise")
                }

                if (!project.videoUri.isNullOrBlank()) {
                    OutlinedButton(onClick = onPreviewVideo) {
                        Icon(Icons.Filled.PlayCircle, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Play Video")
                    }
                    OutlinedButton(onClick = onDeleteVideoOnly) {
                        Icon(Icons.Filled.VideocamOff, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Delete Video")
                    }
                }

                OutlinedButton(
                    onClick = onDeleteProject,
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = CrimsonError)
                ) {
                    Icon(Icons.Filled.Delete, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Delete Project")
                }
            }
        }
    }
}

@Composable
private fun VideoPreviewDialog(
    title: String,
    videoPathOrUri: String,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val uri = remember(videoPathOrUri) {
        if (videoPathOrUri.startsWith("http", ignoreCase = true)) {
            Uri.parse(videoPathOrUri)
        } else {
            Uri.fromFile(File(videoPathOrUri.removePrefix("file://")))
        }
    }
    val exoPlayer = remember(uri) {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(uri))
            repeatMode = Player.REPEAT_MODE_ALL
            prepare()
            playWhenReady = true
        }
    }
    DisposableEffect(exoPlayer) {
        onDispose { exoPlayer.release() }
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = CharcoalSurface,
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, BorderSubtle, RoundedCornerShape(20.dp))
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = Color.White)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(ObsidianBg)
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
                        modifier = Modifier.fillMaxSize()
                    )
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text("Close") }
                }
            }
        }
    }
}
