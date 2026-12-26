package com.cyzer.cyzernotes.ui.groups

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.cyzer.cyzernotes.data.db.GroupEntity
import com.cyzer.cyzernotes.ui.theme.*
import com.cyzer.cyzernotes.util.LocalStrings
import com.cyzer.cyzernotes.viewmodel.GroupViewModel
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState

@Composable
fun GroupManagementScreen(onBack: () -> Unit, viewModel: GroupViewModel = viewModel()) {
    val s = LocalStrings.current
    val groups by viewModel.groups.collectAsState()

    var showAddDialog by remember { mutableStateOf(false) }
    var groupName by remember { mutableStateOf("") }
    var editingGroup by remember { mutableStateOf<GroupEntity?>(null) }
    var groupToDelete by remember { mutableStateOf<GroupEntity?>(null) }

    val glassEnabled = rememberGlassEnabled()
    val hazeState = rememberHazeState()

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(
                        if (glassEnabled) {
                            Modifier.hazeEffect(
                                state = hazeState,
                                style = HazeStyle(
                                    backgroundColor = CyzerColors.GlassBarFill,
                                    blurRadius = 24.dp,
                                    tint = HazeTint(CyzerColors.Background.copy(alpha = 0.45f))
                                )
                            )
                        } else {
                            Modifier
                        }
                    )
                    .statusBarsPadding()
                    .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = s.groupBack, tint = AccentGreen)
                }
                Spacer(modifier = Modifier.weight(1f))
                Text(s.groupScreenTitle, style = NoirTypography.headlineSmall, color = CyzerColors.TextPrimary)
            }
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(if (glassEnabled) Modifier.hazeSource(hazeState) else Modifier)
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    top = padding.calculateTopPadding() + 8.dp,
                    end = 16.dp,
                    bottom = padding.calculateBottomPadding() + 16.dp
                )
            ) {
                item {
                    OutlinedButton(
                        onClick = { showAddDialog = true },
                        border = androidx.compose.foundation.BorderStroke(1.dp, CyzerColors.Outline),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Text(s.groupAddButton, style = NoirTypography.labelMedium, color = CyzerColors.Accent)
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                }
                
                items(groups, key = { it.id }) { group ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(CyzerColors.SurfaceElevated)
                            .border(1.dp, CyzerColors.Outline, RoundedCornerShape(14.dp))
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(group.name, modifier = Modifier.weight(1f), style = NoirTypography.bodyMedium, color = CyzerColors.TextPrimary)
                        TextButton(
                            onClick = { editingGroup = group; groupName = group.name },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) { 
                            Text(s.groupEdit, color = CyzerColors.Accent, style = NoirTypography.labelMedium) 
                        }
                        TextButton(
                            onClick = { groupToDelete = group },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) { 
                            Text(s.groupWipe, color = CyzerColors.Danger, style = NoirTypography.labelMedium) 
                        }
                    }
                }
            }
        }
    }

    if (groupToDelete != null) {
        GlassAlertDialog(
            onDismissRequest = { groupToDelete = null },
            title = { Text(s.deleteDialogTitle, color = CyzerColors.TextPrimary, style = NoirTypography.headlineSmall) },
            text = { Text(s.groupDeleteNotesHint, color = CyzerColors.TextSecondary, style = NoirTypography.bodyMedium) },
            confirmButton = {
                TextButton(onClick = {
                    groupToDelete?.let { viewModel.deleteGroup(it) }
                    groupToDelete = null
                }) {
                    Text(s.deleteConfirm, color = CyzerColors.Danger, style = NoirTypography.labelMedium)
                }
            },
            dismissButton = {
                TextButton(onClick = { groupToDelete = null }) {
                    Text(s.deleteCancel, color = CyzerColors.TextSecondary, style = NoirTypography.labelMedium)
                }
            },
            containerColor = CyzerColors.SurfaceElevated,
            shape = RoundedCornerShape(24.dp)
        )
    }

    if (showAddDialog) {
        GlassAlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text(s.groupNewDialogTitle, style = NoirTypography.headlineSmall, color = CyzerColors.TextPrimary) },
            text = { 
                OutlinedTextField(
                    value = groupName, 
                    onValueChange = { groupName = it }, 
                    label = { Text(s.groupNameLabel, style = NoirTypography.bodySmall, color = CyzerColors.TextSecondary) },
                    textStyle = NoirTypography.bodyLarge.copy(color = TextPrimary),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = AccentGreen,
                        unfocusedBorderColor = StructuralDivider,
                        cursorColor = AccentGreen
                    ),
                    shape = RoundedCornerShape(12.dp),
                    singleLine = true
                ) 
            },
            confirmButton = { 
                TextButton(onClick = { 
                    if (groupName.isNotBlank()) { 
                        viewModel.addGroup(groupName)
                        groupName = ""
                        showAddDialog = false 
                    } 
                }) { 
                    Text(s.groupConfirm, color = CyzerColors.Accent, style = NoirTypography.labelMedium) 
                } 
            },
            dismissButton = { 
                TextButton(onClick = { showAddDialog = false }) { 
                    Text(s.groupCancel, color = CyzerColors.TextSecondary, style = NoirTypography.labelMedium) 
                } 
            },
            containerColor = CyzerColors.SurfaceElevated, shape = RoundedCornerShape(24.dp)
        )
    }
    editingGroup?.let { group ->
        GlassAlertDialog(
            onDismissRequest = { editingGroup = null },
            title = { Text(s.groupEditDialogTitle, style = NoirTypography.headlineSmall, color = CyzerColors.TextPrimary) },
            text = { 
                OutlinedTextField(
                    value = groupName, 
                    onValueChange = { groupName = it }, 
                    label = { Text(s.groupNameLabel, style = NoirTypography.bodySmall, color = CyzerColors.TextSecondary) },
                    textStyle = NoirTypography.bodyLarge.copy(color = TextPrimary),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = AccentGreen,
                        unfocusedBorderColor = StructuralDivider,
                        cursorColor = AccentGreen
                    ),
                    shape = RoundedCornerShape(12.dp),
                    singleLine = true
                ) 
            },
            confirmButton = { 
                TextButton(onClick = { 
                    if (groupName.isNotBlank()) { 
                        viewModel.updateGroup(group.copy(name = groupName))
                        editingGroup = null 
                    } 
                }) { 
                    Text(s.groupConfirm, color = CyzerColors.Accent, style = NoirTypography.labelMedium) 
                } 
            },
            dismissButton = { 
                TextButton(onClick = { editingGroup = null }) { 
                    Text(s.groupCancel, color = CyzerColors.TextSecondary, style = NoirTypography.labelMedium) 
                } 
            },
            containerColor = CyzerColors.SurfaceElevated, shape = RoundedCornerShape(24.dp)
        )
    }
}
