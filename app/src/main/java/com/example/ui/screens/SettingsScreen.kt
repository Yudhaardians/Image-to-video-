package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Api
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.data.model.AspectRatioOption
import com.example.data.model.AudioMode
import com.example.data.model.QualityTier
import com.example.data.model.ResolutionOption
import com.example.data.model.StudioLogEntry
import com.example.data.model.VideoProject
import com.example.data.video.VideoProviderRegistry
import com.example.ui.components.StudioCard
import com.example.ui.theme.AmberWarn
import com.example.ui.theme.BorderSubtle
import com.example.ui.theme.CharcoalElevated
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.EmeraldReady
import com.example.ui.theme.NeonPurple
import com.example.ui.viewmodel.StudioUiState
import com.example.ui.viewmodel.UiState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    userEmail: String?,
    uiState: StudioUiState,
    projectsState: UiState<List<VideoProject>>,
    logsState: UiState<List<StudioLogEntry>>,
    onSelectProvider: (String) -> Unit,
    onSelectVideoModel: (String) -> Unit,
    onCustomBaseUrlChanged: (String) -> Unit,
    onSaveApiKey: (String) -> Unit,
    onClearApiKey: () -> Unit,
    onTestApi: () -> Unit,
    onSelectDefaultAspectRatio: (AspectRatioOption) -> Unit,
    onSelectDefaultResolution: (ResolutionOption) -> Unit,
    onSelectDefaultQuality: (QualityTier) -> Unit,
    onSelectDefaultAudioMode: (AudioMode) -> Unit,
    onSaveDefaults: () -> Unit,
    onSignOut: () -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = AI Settings, 1 = Model Settings
    var apiKeyInput by remember { mutableStateOf("") }

    val activeAdapter = remember(uiState.providerId) {
        VideoProviderRegistry.getAdapter(uiState.providerId)
    }
    val logs = (logsState as? UiState.Success)?.data.orEmpty()
    val projects = (projectsState as? UiState.Success)?.data.orEmpty()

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
                leadingIcon = { Icon(Icons.Filled.Api, null, modifier = Modifier.size(16.dp)) },
                label = { Text("AI Settings") },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = NeonPurple,
                    selectedLabelColor = Color.White,
                    containerColor = CharcoalElevated
                )
            )
            FilterChip(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                leadingIcon = { Icon(Icons.Filled.Tune, null, modifier = Modifier.size(16.dp)) },
                label = { Text("Model Settings") },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = NeonPurple,
                    selectedLabelColor = Color.White,
                    containerColor = CharcoalElevated
                )
            )
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (selectedTab == 0) {
                // Account Card
                item {
                    StudioCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("STUDIO ACCOUNT", style = MaterialTheme.typography.labelMedium, color = ElectricBlue)
                                Text(userEmail ?: "Signed in with Google", style = MaterialTheme.typography.titleMedium)
                                Text("Gemini AI Director: Firebase AI Logic Active", style = MaterialTheme.typography.bodySmall, color = EmeraldReady)
                            }
                            OutlinedButton(
                                onClick = onSignOut,
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = CrimsonError)
                            ) {
                                Icon(Icons.AutoMirrored.Filled.Logout, null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Sign Out")
                            }
                        }
                    }
                }

                // Video API Key & Connection Configuration
                item {
                    StudioCard(accentBorder = true) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Filled.Key, null, tint = NeonPurple, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("VIDEO ENGINE API CONFIGURATION", style = MaterialTheme.typography.labelMedium, color = ElectricBlue)
                                }
                                Text(
                                    text = if (uiState.hasApiKey) "KEY STORED" else "UNCONFIGURED",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (uiState.hasApiKey) EmeraldReady else AmberWarn
                                )
                            }

                            Text(
                                text = "Stored key (masked): ${uiState.maskedApiKey}. Keys are stored strictly in private device storage and never synced or exposed in full.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            OutlinedTextField(
                                value = apiKeyInput,
                                onValueChange = { apiKeyInput = it },
                                label = { Text("Enter Video Provider API Key") },
                                visualTransformation = PasswordVisualTransformation(),
                                singleLine = true,
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = NeonPurple,
                                    unfocusedBorderColor = BorderSubtle,
                                    focusedContainerColor = CharcoalElevated,
                                    unfocusedContainerColor = CharcoalElevated
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("api_key_input")
                            )

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = {
                                        onSaveApiKey(apiKeyInput)
                                        apiKeyInput = ""
                                    },
                                    enabled = apiKeyInput.isNotBlank(),
                                    colors = ButtonDefaults.buttonColors(containerColor = NeonPurple, contentColor = Color.White),
                                    modifier = Modifier.testTag("save_api_key_button")
                                ) {
                                    Icon(Icons.Filled.Save, null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Save Key")
                                }

                                OutlinedButton(
                                    onClick = onTestApi,
                                    modifier = Modifier.testTag("test_api_button")
                                ) {
                                    Text("Test API")
                                }

                                if (uiState.hasApiKey) {
                                    OutlinedButton(
                                        onClick = onClearApiKey,
                                        colors = ButtonDefaults.outlinedButtonColors(contentColor = CrimsonError)
                                    ) {
                                        Icon(Icons.Filled.Delete, null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Clear")
                                    }
                                }
                            }

                            when (val test = uiState.connectionTestState) {
                                UiState.Idle -> Unit
                                UiState.Loading -> {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = ElectricBlue)
                                        Spacer(Modifier.width(8.dp))
                                        Text("Testing connection to ${activeAdapter.displayName}...", style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                                is UiState.Success -> {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Filled.CheckCircle, null, tint = EmeraldReady, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(test.data.statusMessage, style = MaterialTheme.typography.bodySmall, color = EmeraldReady)
                                    }
                                }
                                is UiState.Error -> {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Filled.Error, null, tint = CrimsonError, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(test.message, style = MaterialTheme.typography.bodySmall, color = CrimsonError)
                                    }
                                }
                            }
                        }
                    }
                }

                // Usage Monitoring
                item {
                    StudioCard {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("USAGE MONITORING", style = MaterialTheme.typography.labelMedium, color = ElectricBlue)
                            val errorCount = logs.count { it.level == "ERROR" }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Total Projects: ${projects.size}", style = MaterialTheme.typography.bodyMedium)
                                Text("Log Events: ${logs.size}", style = MaterialTheme.typography.bodyMedium)
                                Text("Errors: $errorCount", style = MaterialTheme.typography.bodyMedium, color = if (errorCount > 0) AmberWarn else EmeraldReady)
                            }
                        }
                    }
                }

                // Error & Activity Logs
                item {
                    Text("API & Error Logs", style = MaterialTheme.typography.titleMedium, color = Color.White)
                }

                if (logs.isEmpty()) {
                    item {
                        StudioCard {
                            Text("No API events or errors logged yet.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                } else {
                    items(logs.take(20), key = { it.id }) { entry ->
                        val color = when (entry.level) {
                            "ERROR" -> CrimsonError
                            "WARN" -> AmberWarn
                            else -> EmeraldReady
                        }
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = CharcoalElevated,
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, BorderSubtle, RoundedCornerShape(12.dp))
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("${entry.level} • ${entry.source}", style = MaterialTheme.typography.labelSmall, color = color)
                                    Text(entry.modelName, style = MaterialTheme.typography.labelSmall, color = ElectricBlue)
                                }
                                Text(entry.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
                            }
                        }
                    }
                }
            } else {
                // MODEL SETTINGS TAB
                item {
                    StudioCard(accentBorder = true) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text("VIDEO PROVIDER ADAPTER", style = MaterialTheme.typography.labelMedium, color = ElectricBlue)
                            VideoProviderRegistry.adapters.forEach { adapter ->
                                val selected = uiState.providerId == adapter.providerId
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (selected) NeonPurple.copy(alpha = 0.16f) else CharcoalElevated,
                                    onClick = { onSelectProvider(adapter.providerId) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .border(
                                            1.dp,
                                            if (selected) NeonPurple else BorderSubtle,
                                            RoundedCornerShape(14.dp)
                                        )
                                ) {
                                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text(adapter.displayName, style = MaterialTheme.typography.titleSmall, color = Color.White, fontWeight = FontWeight.Bold)
                                        Text(adapter.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    }
                }

                item {
                    StudioCard {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text("DEFAULT VIDEO MODEL & ENDPOINT", style = MaterialTheme.typography.labelMedium, color = ElectricBlue)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                activeAdapter.capabilities.supportedModels.forEach { model ->
                                    FilterChip(
                                        selected = uiState.modelName == model,
                                        onClick = { onSelectVideoModel(model) },
                                        label = { Text(model, style = MaterialTheme.typography.labelSmall) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = ElectricBlue.copy(alpha = 0.22f),
                                            selectedLabelColor = ElectricBlue,
                                            containerColor = CharcoalElevated
                                        )
                                    )
                                }
                            }
                            OutlinedTextField(
                                value = uiState.customBaseUrl,
                                onValueChange = onCustomBaseUrlChanged,
                                label = { Text("Provider Base URL") },
                                singleLine = true,
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = ElectricBlue,
                                    unfocusedBorderColor = BorderSubtle,
                                    focusedContainerColor = CharcoalElevated,
                                    unfocusedContainerColor = CharcoalElevated
                                ),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }

                item {
                    StudioCard {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text("DEFAULT GENERATION PARAMETERS", style = MaterialTheme.typography.labelMedium, color = ElectricBlue)

                            Text("Default Aspect Ratio", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                activeAdapter.capabilities.supportedAspectRatios.forEach { ratio ->
                                    FilterChip(
                                        selected = uiState.aspectRatio == ratio,
                                        onClick = { onSelectDefaultAspectRatio(ratio) },
                                        label = { Text(ratio.label, style = MaterialTheme.typography.labelSmall) }
                                    )
                                }
                            }

                            Text("Default Resolution", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                activeAdapter.capabilities.supportedResolutions.forEach { res ->
                                    FilterChip(
                                        selected = uiState.resolution == res,
                                        onClick = { onSelectDefaultResolution(res) },
                                        label = { Text(res.label, style = MaterialTheme.typography.labelSmall) }
                                    )
                                }
                            }

                            Text("Default Quality", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                QualityTier.entries.forEach { q ->
                                    FilterChip(
                                        selected = uiState.quality == q,
                                        onClick = { onSelectDefaultQuality(q) },
                                        label = { Text(q.label, style = MaterialTheme.typography.labelSmall) }
                                    )
                                }
                            }

                            Text("Default Audio", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                AudioMode.entries.forEach { mode ->
                                    FilterChip(
                                        selected = uiState.audioMode == mode,
                                        onClick = { onSelectDefaultAudioMode(mode) },
                                        label = { Text(mode.label, style = MaterialTheme.typography.labelSmall) }
                                    )
                                }
                            }

                            Button(
                                onClick = onSaveDefaults,
                                enabled = !uiState.isSavingSettings,
                                colors = ButtonDefaults.buttonColors(containerColor = NeonPurple, contentColor = Color.White),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(if (uiState.isSavingSettings) "Syncing..." else "Save Model Defaults to Cloud")
                            }
                        }
                    }
                }
            }
        }
    }
}
