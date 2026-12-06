package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.PurpleAccentPresets
import com.example.data.RatingCriterionEntity
import com.example.data.RatingScaleMode
import com.example.data.WatchStatus
import com.example.ui.MainUiState
import com.example.ui.theme.FrostWhite
import com.example.ui.theme.MutedLavender
import com.example.ui.theme.PlumBorder
import com.example.ui.theme.PlumSurface
import com.example.ui.theme.PlumSurfaceElevated
import com.example.ui.theme.PlumSurfaceHigh
import com.example.ui.theme.SoftLavender
import com.example.ui.theme.VoidBlack
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CustomizeScreen(
  uiState: MainUiState,
  onUpdateHeader: (String, String) -> Unit,
  onSelectRatingScale: (RatingScaleMode) -> Unit,
  onUpdateTierLabels: (String) -> Unit,
  onAddCriterion: (String, Float) -> Unit,
  onUpdateCriterion: (RatingCriterionEntity) -> Unit,
  onDeleteCriterion: (RatingCriterionEntity) -> Unit,
  onUpdateStatusLabel: (WatchStatus, String) -> Unit,
  onSelectAccentColor: (Long) -> Unit,
  onSetCompactCards: (Boolean) -> Unit,
  onSetAutoComplete: (Boolean) -> Unit,
  onOpenPhoneClone: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val accent = MaterialTheme.colorScheme.primary
  var showAddCriterionDialog by remember { mutableStateOf(false) }

  var titleInput by remember(uiState.config.collectionTitle) {
    mutableStateOf(uiState.config.collectionTitle)
  }
  var subtitleInput by remember(uiState.config.collectionSubtitle) {
    mutableStateOf(uiState.config.collectionSubtitle)
  }
  var tierInput by remember(uiState.config.tierLabels) {
    mutableStateOf(uiState.config.tierLabels)
  }

  Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    LazyColumn(
      modifier = Modifier.fillMaxSize().widthIn(max = 720.dp),
      contentPadding = PaddingValues(16.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      item(key = "custom_header") {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
          Text(
            text = "Customize & Rating Studio",
            style = MaterialTheme.typography.headlineMedium,
            color = FrostWhite,
          )
          Text(
            text = "Tailor your personal rating system, categories, layout & phone clone",
            style = MaterialTheme.typography.bodyMedium,
            color = MutedLavender,
          )
        }
      }

      // 0. Phone Clone & Backup Card
      item(key = "phone_clone_card") {
        Surface(
          shape = RoundedCornerShape(20.dp),
          color = PlumSurfaceElevated,
          border = BorderStroke(1.dp, accent.copy(alpha = 0.65f)),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Icon(
              imageVector = Icons.Filled.QrCode2,
              contentDescription = null,
              tint = accent,
              modifier = Modifier.size(34.dp),
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
              Text(
                text = "Phone Clone (QR & JSON)",
                style = MaterialTheme.typography.titleMedium,
                color = FrostWhite,
              )
              Text(
                text = "Transfer your anime, linked movies, ratings & notes to another phone.",
                style = MaterialTheme.typography.bodySmall,
                color = MutedLavender,
              )
            }
            Button(
              onClick = onOpenPhoneClone,
              modifier = Modifier.testTag("customize_phone_clone_button"),
              colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = VoidBlack),
            ) {
              Text("Transfer", fontWeight = FontWeight.Bold)
            }
          }
        }
      }

      // 1. Personal Rating Scale Mode
      item(key = "rating_scale_card") {
        Surface(
          shape = RoundedCornerShape(20.dp),
          color = PlumSurface,
          border = BorderStroke(1.dp, PlumBorder),
        ) {
          Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Text(
              text = "Personal Rating Scale",
              style = MaterialTheme.typography.titleMedium,
              color = FrostWhite,
            )
            Text(
              text = "All your ratings convert seamlessly when you switch scale modes.",
              style = MaterialTheme.typography.bodySmall,
              color = MutedLavender,
            )
            FlowRow(
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              RatingScaleMode.entries.forEach { mode ->
                val selected = uiState.ratingScaleMode == mode
                FilterChip(
                  selected = selected,
                  onClick = { onSelectRatingScale(mode) },
                  label = { Text(mode.title) },
                  modifier = Modifier.testTag("scale_chip_${mode.name.lowercase()}"),
                  colors =
                    FilterChipDefaults.filterChipColors(
                      selectedContainerColor = accent.copy(alpha = 0.24f),
                      selectedLabelColor = accent,
                      containerColor = PlumSurfaceElevated,
                      labelColor = MutedLavender,
                    ),
                  border =
                    FilterChipDefaults.filterChipBorder(
                      enabled = true,
                      selected = selected,
                      borderColor = PlumBorder,
                      selectedBorderColor = accent,
                    ),
                )
              }
            }

            if (uiState.ratingScaleMode == RatingScaleMode.TIER_RANK) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                OutlinedTextField(
                  value = tierInput,
                  onValueChange = { tierInput = it },
                  label = { Text("Tier Ranks (Top → Bottom)") },
                  placeholder = { Text("S+,S,A,B,C,D") },
                  singleLine = true,
                  modifier = Modifier.weight(1f),
                  colors = darkTextFieldColors(),
                )
                Button(
                  onClick = { onUpdateTierLabels(tierInput) },
                  colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = VoidBlack),
                ) {
                  Text("Apply", fontWeight = FontWeight.Bold)
                }
              }
            }
          }
        }
      }

      // 2. Custom Rating Criteria Builder
      item(key = "criteria_card") {
        Surface(
          shape = RoundedCornerShape(20.dp),
          color = PlumSurface,
          border = BorderStroke(1.dp, PlumBorder),
        ) {
          Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = "My Rating Criteria",
                  style = MaterialTheme.typography.titleMedium,
                  color = FrostWhite,
                )
                Text(
                  text = "Add or weight personal criteria for weighted scoring",
                  style = MaterialTheme.typography.bodySmall,
                  color = MutedLavender,
                )
              }
              OutlinedButton(
                onClick = { showAddCriterionDialog = true },
                modifier = Modifier.testTag("add_criterion_button"),
                border = BorderStroke(1.dp, accent),
              ) {
                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Add")
              }
            }

            uiState.ratingCriteria.forEach { criterion ->
              Surface(
                shape = RoundedCornerShape(14.dp),
                color = PlumSurfaceElevated,
                border = BorderStroke(1.dp, PlumBorder.copy(alpha = 0.6f)),
              ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                  ) {
                    Text(
                      text = criterion.name,
                      style = MaterialTheme.typography.titleSmall,
                      color = if (criterion.isEnabled) FrostWhite else MutedLavender,
                      modifier = Modifier.weight(1f),
                    )
                    Switch(
                      checked = criterion.isEnabled,
                      onCheckedChange = {
                        onUpdateCriterion(criterion.copy(isEnabled = it))
                      },
                    )
                    IconButton(
                      onClick = { onDeleteCriterion(criterion) },
                      enabled = uiState.ratingCriteria.size > 1,
                    ) {
                      Icon(
                        Icons.Filled.DeleteOutline,
                        contentDescription = "Delete criterion",
                        tint =
                          if (uiState.ratingCriteria.size > 1) MaterialTheme.colorScheme.error
                          else MutedLavender.copy(alpha = 0.3f),
                      )
                    }
                  }
                  if (criterion.isEnabled) {
                    Row(
                      modifier = Modifier.fillMaxWidth(),
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                      Text(
                        text = "Weight ${criterion.weight}x",
                        style = MaterialTheme.typography.labelSmall,
                        color = accent,
                      )
                      Slider(
                        value = criterion.weight,
                        onValueChange = { newW ->
                          val stepped = (newW * 2f).roundToInt() / 2f
                          onUpdateCriterion(criterion.copy(weight = stepped.coerceIn(0.5f, 3f)))
                        },
                        valueRange = 0.5f..3f,
                        steps = 4,
                        modifier = Modifier.weight(1f),
                        colors =
                          SliderDefaults.colors(
                            thumbColor = accent,
                            activeTrackColor = accent,
                            inactiveTrackColor = PlumSurfaceHigh,
                          ),
                      )
                    }
                  }
                }
              }
            }
          }
        }
      }

      // 3. Purple Theme & Layout Preferences
      item(key = "theme_accent_card") {
        Surface(
          shape = RoundedCornerShape(20.dp),
          color = PlumSurface,
          border = BorderStroke(1.dp, PlumBorder),
        ) {
          Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
          ) {
            Text("Purple Glow & Layout", style = MaterialTheme.typography.titleMedium, color = FrostWhite)
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              PurpleAccentPresets.forEach { preset ->
                val selected = uiState.config.accentColorHex == preset.hex
                Column(
                  horizontalAlignment = Alignment.CenterHorizontally,
                  verticalArrangement = Arrangement.spacedBy(4.dp),
                  modifier = Modifier.weight(1f).clickable { onSelectAccentColor(preset.hex) },
                ) {
                  Box(
                    modifier =
                      Modifier.size(38.dp)
                        .clip(CircleShape)
                        .background(Color(preset.hex))
                        .border(
                          width = if (selected) 2.5.dp else 1.dp,
                          color = if (selected) FrostWhite else PlumBorder,
                          shape = CircleShape,
                        ),
                    contentAlignment = Alignment.Center,
                  ) {
                    if (selected) {
                      Icon(
                        Icons.Filled.Check,
                        contentDescription = preset.name,
                        tint = VoidBlack,
                        modifier = Modifier.size(18.dp),
                      )
                    }
                  }
                  Text(
                    text = preset.name.split(" ").last(),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (selected) SoftLavender else MutedLavender,
                    maxLines = 1,
                  )
                }
              }
            }

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text("Compact List Cards", style = MaterialTheme.typography.bodyLarge, color = FrostWhite)
                Text("Fit more titles on screen", style = MaterialTheme.typography.bodySmall, color = MutedLavender)
              }
              Switch(
                checked = uiState.config.compactCards,
                onCheckedChange = onSetCompactCards,
              )
            }

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text("Auto-Complete at 100%", style = MaterialTheme.typography.bodyLarge, color = FrostWhite)
                Text(
                  "Mark status Completed when all episodes are watched",
                  style = MaterialTheme.typography.bodySmall,
                  color = MutedLavender,
                )
              }
              Switch(
                checked = uiState.config.autoCompleteWhenAllWatched,
                onCheckedChange = onSetAutoComplete,
              )
            }
          }
        }
      }

      // 4. Collection Header & Custom Status Labels
      item(key = "labels_card") {
        Surface(
          shape = RoundedCornerShape(20.dp),
          color = PlumSurface,
          border = BorderStroke(1.dp, PlumBorder),
        ) {
          Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Text("Personalize Titles & Categories", style = MaterialTheme.typography.titleMedium, color = FrostWhite)
            OutlinedTextField(
              value = titleInput,
              onValueChange = { titleInput = it },
              label = { Text("Collection Title") },
              singleLine = true,
              modifier = Modifier.fillMaxWidth(),
              colors = darkTextFieldColors(),
            )
            OutlinedTextField(
              value = subtitleInput,
              onValueChange = { subtitleInput = it },
              label = { Text("Subtitle / Motto") },
              singleLine = true,
              modifier = Modifier.fillMaxWidth(),
              colors = darkTextFieldColors(),
            )
            Button(
              onClick = { onUpdateHeader(titleInput, subtitleInput) },
              modifier = Modifier.align(Alignment.End),
              colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = VoidBlack),
            ) {
              Text("Save Header", fontWeight = FontWeight.Bold)
            }

            Text(
              text = "Custom Status Names",
              style = MaterialTheme.typography.labelLarge,
              color = SoftLavender,
            )
            WatchStatus.entries.forEach { status ->
              var labelText by remember(uiState.config.customStatusLabels, status) {
                mutableStateOf(uiState.labelForStatus(status))
              }
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                OutlinedTextField(
                  value = labelText,
                  onValueChange = { labelText = it },
                  label = { Text("Default: ${status.defaultLabel}") },
                  singleLine = true,
                  modifier = Modifier.weight(1f),
                  colors = darkTextFieldColors(),
                )
                TextButton(onClick = { onUpdateStatusLabel(status, labelText) }) {
                  Text("Set", color = accent)
                }
              }
            }
          }
        }
      }
    }
  }

  if (showAddCriterionDialog) {
    var name by remember { mutableStateOf("") }
    var weight by remember { mutableFloatStateOf(1.0f) }
    AlertDialog(
      onDismissRequest = { showAddCriterionDialog = false },
      containerColor = PlumSurfaceElevated,
      titleContentColor = FrostWhite,
      textContentColor = SoftLavender,
      title = { Text("Add Rating Criterion") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
          OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text("Criterion Name") },
            placeholder = { Text("e.g. Worldbuilding, Villain Arc") },
            singleLine = true,
            colors = darkTextFieldColors(),
          )
          Text("Importance Weight: ${weight}x", style = MaterialTheme.typography.labelMedium, color = accent)
          Slider(
            value = weight,
            onValueChange = { weight = (it * 2f).roundToInt() / 2f },
            valueRange = 0.5f..3f,
            steps = 4,
            colors =
              SliderDefaults.colors(
                thumbColor = accent,
                activeTrackColor = accent,
                inactiveTrackColor = PlumSurfaceHigh,
              ),
          )
        }
      },
      confirmButton = {
        Button(
          onClick = {
            if (name.isNotBlank()) {
              onAddCriterion(name, weight)
              showAddCriterionDialog = false
            }
          },
          enabled = name.isNotBlank(),
          colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = VoidBlack),
        ) {
          Text("Add", fontWeight = FontWeight.Bold)
        }
      },
      dismissButton = {
        TextButton(onClick = { showAddCriterionDialog = false }) {
          Text("Cancel", color = MutedLavender)
        }
      },
    )
  }
}
