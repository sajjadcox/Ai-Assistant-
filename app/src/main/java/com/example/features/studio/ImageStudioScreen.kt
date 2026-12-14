package com.example.features.studio

import android.graphics.Color as AndroidColor
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.StudioUiState
import com.example.database.GeneratedImageEntity
import com.example.integrations.PhotoFilterMode
import com.example.integrations.StudioTemplate
import java.io.File

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ImageStudioScreen(
    state: StudioUiState,
    gallery: List<GeneratedImageEntity>,
    isOnline: Boolean,
    onPromptChange: (String) -> Unit,
    onSelectTemplate: (StudioTemplate) -> Unit,
    onToggleOnlineMode: (Boolean) -> Unit,
    onGenerate: () -> Unit,
    onPickPhoto: () -> Unit,
    onApplyEdit: (PhotoFilterMode, Float, Float, Float?, Int?, Int?) -> Unit,
    onSelectGalleryImage: (GeneratedImageEntity) -> Unit,
    onSaveToDevice: () -> Unit,
    onShareImage: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scroll = rememberScrollState()
    var filterMode by remember { mutableStateOf(state.filterMode) }
    var brightness by remember { mutableFloatStateOf(state.brightness) }
    var contrast by remember { mutableFloatStateOf(state.contrast) }
    var selectedCrop by remember { mutableStateOf<Float?>(null) }
    var selectedResize by remember { mutableStateOf<Int?>(null) }
    var selectedBgColor by remember { mutableStateOf<Int?>(null) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 760.dp)
                .fillMaxSize()
                .verticalScroll(scroll)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "ZARA Image Studio",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold
            )

            // Engine Mode Card
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (state.useOnlineFree) "Free Online AI Generator" else "Offline Graphic Studio",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = if (state.useOnlineFree) {
                                if (isOnline) "Uses free public Pollinations.ai service (no API key)" else "Offline — switch to Offline Graphic Studio"
                            } else {
                                "Generates crisp offline logos, posters & thumbnails on-device"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = state.useOnlineFree,
                        onCheckedChange = onToggleOnlineMode,
                        modifier = Modifier.testTag("studio_mode_switch")
                    )
                }
            }

            // Prompt & Templates
            OutlinedTextField(
                value = state.prompt,
                onValueChange = onPromptChange,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("studio_prompt_input"),
                label = { Text("Prompt or Graphic Title") },
                placeholder = { Text("e.g., Futuristic Dhaka skyline at sunset, cyberpunk neon") },
                minLines = 2,
                maxLines = 4,
                shape = RoundedCornerShape(16.dp)
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                StudioTemplate.entries.forEach { tpl ->
                    FilterChip(
                        selected = state.selectedTemplate == tpl,
                        onClick = { onSelectTemplate(tpl) },
                        label = { Text("${tpl.label} (${tpl.aspectLabel})") }
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onGenerate,
                    enabled = !state.isGenerating,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("studio_generate_button")
                ) {
                    if (state.isGenerating) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Creating...")
                    } else {
                        Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Generate")
                    }
                }
                OutlinedButton(
                    onClick = onPickPhoto,
                    modifier = Modifier.testTag("studio_import_photo_button")
                ) {
                    Icon(Icons.Filled.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Edit Photo")
                }
            }

            if (state.statusMessage.isNotBlank()) {
                Text(
                    text = state.statusMessage,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            // Active Image Preview & Real Editor
            val activeFile = state.activeImageFile
            if (activeFile != null && activeFile.exists()) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        AsyncImage(
                            model = activeFile,
                            contentDescription = "Studio preview",
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(1.2f)
                                .clip(RoundedCornerShape(14.dp)),
                            contentScale = ContentScale.Fit
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = onSaveToDevice,
                                modifier = Modifier.weight(1f).testTag("studio_save_button")
                            ) {
                                Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Save to Gallery")
                            }
                            OutlinedButton(
                                onClick = onShareImage,
                                modifier = Modifier.weight(1f).testTag("studio_share_button")
                            ) {
                                Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Share")
                            }
                        }

                        // Editor Controls
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Tune, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Photo Editor, Crop, Resize & Backdrop", style = MaterialTheme.typography.titleSmall)
                        }

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            PhotoFilterMode.entries.forEach { mode ->
                                FilterChip(
                                    selected = filterMode == mode,
                                    onClick = { filterMode = mode },
                                    label = { Text(mode.label) }
                                )
                            }
                        }

                        // Crop & Resize chips
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf(null to "No Crop", 1f to "Crop 1:1", (16f / 9f) to "Crop 16:9", (3f / 4f) to "Crop 3:4").forEach { (ratio, label) ->
                                FilterChip(
                                    selected = selectedCrop == ratio,
                                    onClick = { selectedCrop = ratio },
                                    label = { Text(label) }
                                )
                            }
                            listOf(null to "Orig Size", 512 to "512px", 1024 to "1024px").forEach { (w, label) ->
                                FilterChip(
                                    selected = selectedResize == w,
                                    onClick = { selectedResize = w },
                                    label = { Text(label) }
                                )
                            }
                        }

                        // Backdrop replacement swatches
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text("Backdrop:", style = MaterialTheme.typography.labelMedium)
                            val swatches = listOf(
                                null to Color.Transparent,
                                AndroidColor.parseColor("#0B1020") to Color(0xFF0B1020),
                                AndroidColor.parseColor("#064E3B") to Color(0xFF064E3B),
                                AndroidColor.parseColor("#4C1D95") to Color(0xFF4C1D95),
                                AndroidColor.WHITE to Color.White
                            )
                            swatches.forEach { (hex, composeCol) ->
                                val isSelected = selectedBgColor == hex
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .background(if (hex == null) MaterialTheme.colorScheme.surfaceContainerHigh else composeCol)
                                        .border(
                                            width = if (isSelected) 2.5.dp else 1.dp,
                                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                            shape = CircleShape
                                        )
                                        .clickable { selectedBgColor = hex }
                                )
                            }
                        }

                        Column {
                            Text("Brightness: ${String.format("%.2f", brightness)}", style = MaterialTheme.typography.labelSmall)
                            Slider(value = brightness, onValueChange = { brightness = it }, valueRange = 0.5f..1.6f)
                            Text("Contrast: ${String.format("%.2f", contrast)}", style = MaterialTheme.typography.labelSmall)
                            Slider(value = contrast, onValueChange = { contrast = it }, valueRange = 0.5f..1.8f)
                        }

                        Button(
                            onClick = {
                                onApplyEdit(filterMode, brightness, contrast, selectedCrop, selectedResize, selectedBgColor)
                            },
                            enabled = !state.isGenerating,
                            modifier = Modifier.fillMaxWidth().testTag("studio_apply_edit_button")
                        ) {
                            Text("Apply Edits")
                        }
                    }
                }
            }

            // Studio Gallery
            Text(
                text = "Studio Gallery (${gallery.size})",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )

            if (gallery.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer
                ) {
                    Text(
                        text = "Generated artwork and edited photos will appear here.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            } else {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(vertical = 4.dp)
                ) {
                    items(gallery, key = { it.id }) { item ->
                        Card(
                            modifier = Modifier
                                .width(132.dp)
                                .clickable { onSelectGalleryImage(item) },
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
                        ) {
                            Column {
                                AsyncImage(
                                    model = File(item.filePath),
                                    contentDescription = item.prompt,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(104.dp),
                                    contentScale = ContentScale.Crop
                                )
                                Text(
                                    text = item.prompt,
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(8.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
