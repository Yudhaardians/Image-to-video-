package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.MovieCreation
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.ProjectStatus
import com.example.data.model.VideoProject
import com.example.data.model.VideoStyle
import com.example.ui.components.StudioCard
import com.example.ui.theme.AmberWarn
import com.example.ui.theme.BorderSubtle
import com.example.ui.theme.CharcoalElevated
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.EmeraldReady
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.ObsidianBg
import com.example.ui.viewmodel.StudioUiState
import com.example.ui.viewmodel.UiState
import com.example.util.MediaUtils

private data class StudioPreset(
    val title: String,
    val style: VideoStyle,
    val prompt: String
)

private val QUICK_PRESETS = listOf(
    StudioPreset(
        title = "Horror Fog Approach",
        style = VideoStyle.HORROR,
        prompt = "Buat gambar ini menjadi video horor. Hantu bergerak perlahan mendekati kamera, kabut bergerak, kamera melakukan zoom perlahan, suasana sangat menyeramkan."
    ),
    StudioPreset(
        title = "Portrait Smile Push-In",
        style = VideoStyle.ULTRA_REALISTIC,
        prompt = "Karakter tersenyum natural, rambut bergerak lembut tertiup angin, kamera melakukan slow push-in, pertahankan wajah dan pakaian tetap konsisten."
    ),
    StudioPreset(
        title = "Architectural Orbit",
        style = VideoStyle.CINEMATIC_MOVIE,
        prompt = "Kamera melakukan cinematic orbit mengelilingi bangunan dengan pencahayaan golden hour dan awan bergerak perlahan."
    ),
    StudioPreset(
        title = "Nature Living Scene",
        style = VideoStyle.NATURE_CINEMATIC,
        prompt = "Awan berjalan perlahan, pepohonan dan dedaunan bergoyang tertiup angin alami, air mengalir tenang, parallax sinematik."
    )
)

@Composable
fun DashboardScreen(
    uiState: StudioUiState,
    projectsState: UiState<List<VideoProject>>,
    onNavigateCreate: () -> Unit,
    onNavigateProjects: () -> Unit,
    onNavigateSettings: () -> Unit,
    onApplyPresetAndCreate: (VideoStyle, String) -> Unit,
    onOpenProject: (VideoProject) -> Unit
) {
    val projects = (projectsState as? UiState.Success)?.data.orEmpty()
    val completedCount = projects.count { it.status == ProjectStatus.COMPLETED.name }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Hero Studio Banner
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(220.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .border(
                        1.dp,
                        Brush.linearGradient(listOf(NeonPurple.copy(alpha = 0.7f), ElectricBlue.copy(alpha = 0.7f))),
                        RoundedCornerShape(22.dp)
                    )
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_studio_hero_1796638041551),
                    contentDescription = "Motion AI Studio production stage",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.horizontalGradient(
                                listOf(ObsidianBg.copy(alpha = 0.94f), ObsidianBg.copy(alpha = 0.45f))
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(20.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "DIRECTOR SUITE",
                            style = MaterialTheme.typography.labelMedium,
                            color = ElectricBlue
                        )
                        Text(
                            text = "Turn Every Image Into\nCinematic Motion",
                            style = MaterialTheme.typography.headlineMedium,
                            color = Color.White
                        )
                        Text(
                            text = "Upload one frame, write your vision in plain Indonesian or English, and let Gemini AI Directing handle camera, lighting, and character lock.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Button(
                        onClick = onNavigateCreate,
                        colors = ButtonDefaults.buttonColors(containerColor = NeonPurple, contentColor = Color.White),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.testTag("dashboard_create_button")
                    ) {
                        Icon(Icons.Filled.AddCircle, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Create New Video", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Video Engine Configuration Notice if key missing
        if (!uiState.hasApiKey && uiState.providerId != "custom_rest") {
            item {
                StudioCard(accentBorder = true) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Filled.Warning, null, tint = AmberWarn, modifier = Modifier.size(22.dp))
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "Video Engine Key Not Set",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = AmberWarn
                                )
                                Text(
                                    text = "Gemini Multimodal Director is active. Connect your Video API key in AI Settings to render MP4s.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Spacer(Modifier.width(8.dp))
                        OutlinedButton(onClick = onNavigateSettings) {
                            Text("Configure")
                        }
                    }
                }
            }
        }

        // Studio Telemetry Cards
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                MetricCard(
                    title = "AI Director",
                    value = "Gemini 4",
                    subtitle = "App Check Active",
                    accent = ElectricBlue,
                    modifier = Modifier.weight(1f)
                )
                MetricCard(
                    title = "Video Model",
                    value = uiState.modelName.take(18),
                    subtitle = if (uiState.hasApiKey) "API Key Configured" else "Key Required",
                    accent = if (uiState.hasApiKey) EmeraldReady else AmberWarn,
                    modifier = Modifier.weight(1f)
                )
                MetricCard(
                    title = "Renders",
                    value = "$completedCount / ${projects.size}",
                    subtitle = "Cloud Synced",
                    accent = NeonPurple,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Director Presets
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Quick Director Presets",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(QUICK_PRESETS) { preset ->
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = CharcoalElevated,
                            modifier = Modifier
                                .width(240.dp)
                                .border(1.dp, BorderSubtle, RoundedCornerShape(16.dp))
                                .clickable { onApplyPresetAndCreate(preset.style, preset.prompt) }
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Filled.AutoAwesome,
                                        contentDescription = null,
                                        tint = NeonPurple,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = preset.style.displayName,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ElectricBlue
                                    )
                                }
                                Text(
                                    text = preset.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = preset.prompt,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        // Recent Projects
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Recent Studio Projects",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
                OutlinedButton(onClick = onNavigateProjects) {
                    Text("View All")
                    Spacer(Modifier.width(4.dp))
                    Icon(Icons.AutoMirrored.Filled.ArrowForward, null, modifier = Modifier.size(16.dp))
                }
            }
        }

        if (projects.isEmpty()) {
            item {
                StudioCard {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(Icons.Filled.MovieCreation, null, tint = NeonPurple, modifier = Modifier.size(32.dp))
                        Column {
                            Text(
                                text = "No projects yet",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = "Upload an image in Create Video to start your first cinematic motion render.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        } else {
            items(projects.take(4), key = { it.id }) { project ->
                val thumb = remember(project.imageThumbBase64) {
                    MediaUtils.decodeBase64Bitmap(project.imageThumbBase64)
                }
                StudioCard(
                    modifier = Modifier.clickable { onOpenProject(project) }
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(64.dp)
                                .clip(RoundedCornerShape(10.dp))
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
                            Text(
                                text = project.title,
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${project.style} • ${project.aspectRatio} • ${project.durationSeconds}s",
                                style = MaterialTheme.typography.labelSmall,
                                color = ElectricBlue
                            )
                            Text(
                                text = project.userPrompt,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (project.status == ProjectStatus.COMPLETED.name) {
                            Icon(Icons.Filled.CheckCircle, null, tint = EmeraldReady)
                        } else {
                            Icon(Icons.Filled.Settings, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MetricCard(
    title: String,
    value: String,
    subtitle: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = CharcoalElevated,
        modifier = modifier.border(1.dp, BorderSubtle, RoundedCornerShape(16.dp))
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = title.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
