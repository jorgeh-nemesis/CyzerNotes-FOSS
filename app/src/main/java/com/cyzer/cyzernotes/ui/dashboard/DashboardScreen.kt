package com.cyzer.cyzernotes.ui.dashboard

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.lazy.staggeredgrid.rememberLazyStaggeredGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PushPin as FilledPushPin
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CheckBox
import androidx.compose.material.icons.outlined.CheckBoxOutlineBlank
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.PushPin as OutlinedPushPin
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.Reorder
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SearchOff
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Sort
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.cyzer.cyzernotes.data.model.CyzerNote
import com.cyzer.cyzernotes.data.model.NoteType
import com.cyzer.cyzernotes.data.model.SortMode
import com.cyzer.cyzernotes.ui.components.CyzerNotesWordmark
import com.cyzer.cyzernotes.ui.theme.JetBrainsMonoFontFamily
import com.cyzer.cyzernotes.ui.components.FilterTag
import com.cyzer.cyzernotes.ui.components.GlobeIcon
import com.cyzer.cyzernotes.ui.components.PinIcon
import com.cyzer.cyzernotes.ui.theme.CyzerColors
import com.cyzer.cyzernotes.ui.theme.GlassAlertDialog
import com.cyzer.cyzernotes.ui.theme.GlassDropdownMenu
import com.cyzer.cyzernotes.ui.theme.NoirTypography
import com.cyzer.cyzernotes.ui.theme.rememberGlassEnabled
import com.cyzer.cyzernotes.util.LocalStrings
import com.cyzer.cyzernotes.util.stripMarkdown
import com.cyzer.cyzernotes.viewmodel.DashboardViewModel
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import kotlinx.coroutines.launch
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyStaggeredGridState
import kotlin.math.PI
import kotlin.math.sin

@Composable
fun DashboardScreen(
    onNoteClick: (String) -> Unit,
    onCreateNew: (Long?) -> Unit,
    onManageGroups: () -> Unit,
    onSettings: () -> Unit,
    onToggleLanguage: () -> Unit,
    onTrash: () -> Unit,
    viewModel: DashboardViewModel = viewModel()
) {
    val s = LocalStrings.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val notes by viewModel.notes.collectAsState()
    val allGroups by viewModel.groups.collectAsState()
    val sortMode by viewModel.sortMode.collectAsState()
    val selectedIds by viewModel.selectedIds.collectAsState()
    var searchQuery by remember { mutableStateOf("") }
    val selectedGroupId by viewModel.selectedGroupId.collectAsState()
    val typeFilter by viewModel.typeFilter.collectAsState()

    var showSelectionDeleteConfirm by remember { mutableStateOf(false) }
    var showSelectionFolderPicker by remember { mutableStateOf(false) }

    var reorderMode by rememberSaveable { mutableStateOf(false) }
    var reorderIds by remember { mutableStateOf(notes.map { it.id }) }
    val latestReorderIds by rememberUpdatedState(reorderIds)
    val gridState = rememberLazyStaggeredGridState()
    val reorderableGridState = rememberReorderableLazyStaggeredGridState(gridState) { from, to ->
        val fromId = latestReorderIds.getOrNull(from.index)
        val toId = latestReorderIds.getOrNull(to.index)
        if (fromId != null && toId != null && fromId != toId) {
            reorderIds = ReorderState.swap(latestReorderIds, fromId, toId)
        }
    }

    val displayedNotes = if (reorderMode) {
        val order = reorderIds.withIndex().associate { it.value to it.index }
        notes.sortedBy { order[it.id] ?: Int.MAX_VALUE }
    } else notes
    val wiggleClock = rememberReorderWiggleClock(reorderMode && displayedNotes.isNotEmpty())
    val haptic = LocalHapticFeedback.current

    val selectionMode = selectedIds.isNotEmpty()
    val allSelectedPinned = SelectionState.allPinned(
        selectedIds,
        notes.filter { it.pinned }.map { it.id }.toSet()
    )

    LaunchedEffect(searchQuery) { viewModel.setSearchQuery(searchQuery) }

    // Drop selections that are no longer visible (filter/search change or deletion).
    LaunchedEffect(notes) { viewModel.pruneSelection(notes.map { it.id }.toSet()) }

    // Keep the local drag order in sync with the database unless a drag is in progress.
    LaunchedEffect(notes, reorderMode) {
        if (!reorderableGridState.isAnyItemDragging) {
            reorderIds = notes.map { it.id }
        }
    }

    BackHandler(enabled = selectionMode || reorderMode) {
        if (reorderMode) reorderMode = false else viewModel.clearSelection()
    }

    val glassEnabled = rememberGlassEnabled()
    val hazeState = rememberHazeState()

    Scaffold(
        snackbarHost = {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier.navigationBarsPadding()
            ) { data ->
                Snackbar(
                    snackbarData = data,
                    modifier = if (glassEnabled) {
                        Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .hazeEffect(
                                state = hazeState,
                                style = HazeStyle(
                                    backgroundColor = CyzerColors.GlassCardFill,
                                    blurRadius = 22.dp,
                                    tint = HazeTint(CyzerColors.Background.copy(alpha = 0.4f))
                                )
                            )
                            .border(1.dp, CyzerColors.GlassLayerBorder, RoundedCornerShape(14.dp))
                    } else {
                        Modifier
                    },
                    shape = RoundedCornerShape(14.dp),
                    containerColor = if (glassEnabled) Color.Transparent else CyzerColors.SurfaceHighlight,
                    contentColor = CyzerColors.TextPrimary,
                    actionColor = CyzerColors.Accent
                )
            }
        },
        containerColor = Color.Transparent,
        floatingActionButton = {
            if (!selectionMode && !reorderMode) {
                FloatingActionButton(
                    onClick = { onCreateNew(if (selectedGroupId == -1L) null else selectedGroupId) },
                    shape = RoundedCornerShape(18.dp),
                    containerColor = CyzerColors.Accent,
                    contentColor = Color.Black,
                    modifier = Modifier
                        .size(56.dp)
                        .semantics { contentDescription = s.createNewNote },
                    elevation = FloatingActionButtonDefaults.elevation(
                        defaultElevation = 6.dp,
                        pressedElevation = 10.dp
                    )
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = null)
                }
            }
        },
        topBar = {
            // Header, search and filter pills stay pinned and frost the cards scrolling
            // underneath; the Scaffold inset keeps them clear of the bar at rest.
            Column(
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
                    .padding(start = 16.dp, end = 16.dp, top = 16.dp)
            ) {
            if (selectionMode) {
                SelectionTopBar(
                    selectedCount = selectedIds.size,
                    allPinned = allSelectedPinned,
                    onClear = viewModel::clearSelection,
                    onTogglePin = { viewModel.setPinnedForSelection(!allSelectedPinned) },
                    onMove = { showSelectionFolderPicker = true },
                    onDelete = { showSelectionDeleteConfirm = true }
                )
                Spacer(modifier = Modifier.height(16.dp))
            } else {
                // Header: two-tone wordmark + actions
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CyzerNotesWordmark(fontSize = 26.sp)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconToggleButton(
                            checked = reorderMode,
                            onCheckedChange = { enabled ->
                                if (enabled) {
                                    if (sortMode != SortMode.MANUAL) {
                                        viewModel.setSortMode(SortMode.MANUAL)
                                    }
                                    reorderMode = true
                                } else {
                                    reorderMode = false
                                }
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(
                                    if (reorderMode) CyzerColors.AccentSoft else Color.Transparent
                                )
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Reorder,
                                contentDescription = if (reorderMode) s.dashReorderExit else s.dashReorderEnter,
                                tint = if (reorderMode) CyzerColors.Accent else CyzerColors.TextSecondary
                            )
                        }
                        IconButton(
                            onClick = onSettings,
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Settings,
                                contentDescription = s.dashSettingsButton,
                                tint = CyzerColors.TextSecondary
                            )
                        }
                        Spacer(modifier = Modifier.width(2.dp))
                        Box(
                            modifier = Modifier.size(48.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            GlobeIcon(
                                onClick = onToggleLanguage,
                                size = 24.dp,
                                color = CyzerColors.TextSecondary
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(14.dp))

                // Search
                TextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, CyzerColors.Outline, RoundedCornerShape(16.dp)),
                    placeholder = {
                        Text(s.dashSearchPlaceholder, style = NoirTypography.bodyLarge, color = CyzerColors.TextMuted)
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Outlined.Search,
                            contentDescription = null,
                            tint = CyzerColors.TextMuted,
                            modifier = Modifier.size(20.dp)
                        )
                    },
                    trailingIcon = {
                        AnimatedVisibility(
                            visible = searchQuery.isNotEmpty(),
                            enter = fadeIn(tween(140)) + scaleIn(tween(140), initialScale = 0.8f),
                            exit = fadeOut(tween(100)) + scaleOut(tween(100), targetScale = 0.8f)
                        ) {
                            IconButton(
                                onClick = { searchQuery = "" },
                                modifier = Modifier.size(44.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Close,
                                    contentDescription = s.dashClearSearch,
                                    tint = CyzerColors.TextSecondary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    },
                    textStyle = NoirTypography.bodyLarge.copy(color = CyzerColors.TextPrimary),
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = CyzerColors.SurfaceElevated,
                        unfocusedContainerColor = CyzerColors.SurfaceElevated,
                        disabledContainerColor = CyzerColors.SurfaceElevated,
                        focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent,
                        focusedTextColor = CyzerColors.TextPrimary,
                        unfocusedTextColor = CyzerColors.TextPrimary,
                        cursorColor = CyzerColors.Accent
                    ),
                    shape = RoundedCornerShape(16.dp),
                    singleLine = true
                )

                Spacer(modifier = Modifier.height(12.dp))

                // Single chrome row: folders, sort, and type filters
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Folder selection dropdown
                    var folderExpanded by remember { mutableStateOf(false) }
                    Box {
                        val folderName = if (selectedGroupId == null) s.dashAllFolders
                        else if (selectedGroupId == -1L) s.dashUncategorised
                        else allGroups.find { it.id == selectedGroupId }?.name ?: s.dashAllFolders

                        ToolbarPill(
                            text = folderName,
                            icon = Icons.Outlined.Folder,
                            onClick = { folderExpanded = true }
                        )
                        GlassDropdownMenu(
                            expanded = folderExpanded,
                            onDismissRequest = { folderExpanded = false },
                        ) {
                            DropdownMenuItem(
                                text = { Text(s.dashAllFolders, style = NoirTypography.bodyMedium, color = CyzerColors.TextPrimary) },
                                onClick = { viewModel.setGroupFilter(null); folderExpanded = false }
                            )
                            DropdownMenuItem(
                                text = { Text(s.dashUncategorised, style = NoirTypography.bodyMedium, color = CyzerColors.TextPrimary) },
                                onClick = { searchQuery = ""; viewModel.setGroupFilter(-1L); folderExpanded = false }
                            )
                            allGroups.forEach { group ->
                                DropdownMenuItem(
                                    text = { Text(group.name, style = NoirTypography.bodyMedium, color = CyzerColors.TextPrimary) },
                                    onClick = { viewModel.setGroupFilter(group.id); folderExpanded = false }
                                )
                            }
                            HorizontalDivider(color = CyzerColors.Outline, thickness = 0.5.dp)
                            DropdownMenuItem(
                                text = { Text(s.dashFoldersButton, style = NoirTypography.bodyMedium, color = CyzerColors.Accent) },
                                onClick = { folderExpanded = false; onManageGroups() }
                            )
                            DropdownMenuItem(
                                text = { Text(s.trashTitle, style = NoirTypography.bodyMedium, color = CyzerColors.Danger) },
                                onClick = { folderExpanded = false; onTrash() }
                            )
                        }
                    }

                    // Sort dropdown
                    var sortExpanded by remember { mutableStateOf(false) }
                    Box {
                        val sortLabel = when (sortMode) {
                            SortMode.UPDATED_DESC -> s.dashSortUpdated
                            SortMode.CREATED_DESC -> s.dashSortCreated
                            SortMode.TITLE_ASC -> s.dashSortTitle
                            SortMode.MANUAL -> s.dashSortManual
                        }
                        ToolbarPill(
                            text = sortLabel,
                            icon = Icons.Outlined.Sort,
                            onClick = { sortExpanded = true }
                        )
                        GlassDropdownMenu(
                            expanded = sortExpanded,
                            onDismissRequest = { sortExpanded = false },
                        ) {
                            listOf(
                                s.dashSortUpdated to SortMode.UPDATED_DESC,
                                s.dashSortCreated to SortMode.CREATED_DESC,
                                s.dashSortTitle to SortMode.TITLE_ASC,
                                s.dashSortManual to SortMode.MANUAL
                            ).forEach { (label, mode) ->
                                DropdownMenuItem(
                                    text = { Text(label, style = NoirTypography.bodyMedium, color = CyzerColors.TextPrimary) },
                                    onClick = {
                                        viewModel.setSortMode(mode)
                                        if (mode != SortMode.MANUAL) reorderMode = false
                                        sortExpanded = false
                                    },
                                    trailingIcon = if (mode == sortMode) {
                                        {
                                            Icon(
                                                imageVector = Icons.Outlined.CheckCircle,
                                                contentDescription = null,
                                                tint = CyzerColors.Accent,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    } else null
                                )
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .height(24.dp)
                            .background(CyzerColors.Outline)
                    )

                    FilterTag(s.dashFilterAll, typeFilter == null) { viewModel.setTypeFilter(null) }
                    FilterTag(s.dashFilterNotes, typeFilter == NoteType.PLAIN) { viewModel.setTypeFilter(NoteType.PLAIN) }
                    FilterTag(s.dashFilterChecklists, typeFilter == NoteType.CHECKLIST) { viewModel.setTypeFilter(NoteType.CHECKLIST) }
                    FilterTag(s.dashFilterTasks, typeFilter == NoteType.TASK) { viewModel.setTypeFilter(NoteType.TASK) }
                }

                Spacer(modifier = Modifier.height(14.dp))
            }
            }
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(if (glassEnabled) Modifier.hazeSource(hazeState) else Modifier)
        ) {
            if (displayedNotes.isEmpty()) {
                val filtered = searchQuery.isNotEmpty() || selectedGroupId != null || typeFilter != null
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(top = padding.calculateTopPadding())
                        .padding(horizontal = 16.dp)
                ) {
                    EmptyState(
                        filtered = filtered,
                        title = if (filtered) s.emptyNoMatches else s.emptyNoNotes,
                        hint = if (filtered) s.emptyNoMatchesHint else s.emptyNoNotesHint
                    )
                }
            } else {
                LazyVerticalStaggeredGrid(
                    state = gridState,
                    columns = StaggeredGridCells.Fixed(2),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalItemSpacing = 12.dp,
                    // Cards scroll under the frosted header; the top inset keeps the
                    // first row clear of it at rest.
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        top = padding.calculateTopPadding() + 2.dp,
                        end = 16.dp,
                        bottom = padding.calculateBottomPadding() + 96.dp
                    ),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(displayedNotes, key = { it.id }) { note ->
                        ReorderableItem(
                            state = reorderableGridState,
                            key = note.id,
                            enabled = reorderMode
                        ) { isDragging ->
                            val dragHandleModifier = if (reorderMode) {
                                Modifier.draggableHandle(
                                    enabled = true,
                                    onDragStarted = {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    },
                                    onDragStopped = {
                                        viewModel.commitManualOrder(latestReorderIds)
                                    }
                                )
                            } else {
                                Modifier
                            }
                            NoteCard(
                                note = note,
                                selected = selectedIds.contains(note.id),
                                selectionMode = selectionMode,
                                modifier = dragHandleModifier,
                                reorderMode = reorderMode,
                                isDragging = isDragging,
                                wiggleClock = wiggleClock,
                                onClick = {
                                    if (selectionMode) viewModel.toggleSelection(note.id)
                                    else onNoteClick(note.id)
                                },
                                onLongPress = { viewModel.toggleSelection(note.id) }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showSelectionDeleteConfirm) {
        GlassAlertDialog(
            onDismissRequest = { showSelectionDeleteConfirm = false },
            title = { Text(s.selectionDeleteTitle, color = CyzerColors.TextPrimary, style = NoirTypography.headlineSmall) },
            text = { Text(s.selectionDeleteText, color = CyzerColors.TextSecondary, style = NoirTypography.bodyMedium) },
            confirmButton = {
                TextButton(onClick = {
                    showSelectionDeleteConfirm = false
                    viewModel.deleteSelection { ids ->
                        scope.launch {
                            val result = snackbarHostState.showSnackbar(
                                s.selectionNotesDeleted.format(ids.size),
                                actionLabel = s.undo
                            )
                            if (result == SnackbarResult.ActionPerformed) {
                                viewModel.restoreNotes(ids)
                            }
                        }
                    }
                }) {
                    Text(s.deleteConfirm, color = CyzerColors.Danger, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showSelectionDeleteConfirm = false }) {
                    Text(s.deleteCancel, color = CyzerColors.TextSecondary)
                }
            },
            containerColor = CyzerColors.SurfaceElevated,
            shape = RoundedCornerShape(24.dp)
        )
    }

    if (showSelectionFolderPicker) {
        GlassAlertDialog(
            onDismissRequest = { showSelectionFolderPicker = false },
            title = { Text(s.selectionMoveTitle, color = CyzerColors.TextPrimary, style = NoirTypography.headlineSmall) },
            text = {
                Column {
                    DropdownFolderRow(s.dashUncategorised) {
                        viewModel.moveSelectionToFolder(null)
                        showSelectionFolderPicker = false
                    }
                    allGroups.forEach { group ->
                        DropdownFolderRow(group.name) {
                            viewModel.moveSelectionToFolder(group.id)
                            showSelectionFolderPicker = false
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showSelectionFolderPicker = false }) {
                    Text(s.groupCancel, color = CyzerColors.TextSecondary)
                }
            },
            containerColor = CyzerColors.SurfaceElevated,
            shape = RoundedCornerShape(24.dp)
        )
    }
}

/** Compact rounded pill used by the folder and sort menus. */
@Composable
private fun ToolbarPill(
    text: String,
    icon: ImageVector,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .height(40.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(CyzerColors.SurfaceElevated)
            .border(1.dp, CyzerColors.Outline, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = CyzerColors.TextSecondary,
            modifier = Modifier.size(16.dp)
        )
        Text(
            text = text,
            style = NoirTypography.labelMedium.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
            color = CyzerColors.TextPrimary,
            maxLines = 1
        )
        Icon(
            imageVector = Icons.Outlined.KeyboardArrowDown,
            contentDescription = null,
            tint = CyzerColors.TextMuted,
            modifier = Modifier.size(14.dp)
        )
    }
}

@Composable
private fun EmptyState(filtered: Boolean, title: String, hint: String) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(horizontal = 24.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(CyzerColors.SurfaceElevated)
                    .border(1.dp, CyzerColors.Outline, RoundedCornerShape(24.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (filtered) Icons.Outlined.SearchOff else Icons.Outlined.Description,
                    contentDescription = null,
                    tint = CyzerColors.TextMuted,
                    modifier = Modifier.size(30.dp)
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
            Text(title, style = NoirTypography.headlineSmall, color = CyzerColors.TextPrimary, textAlign = TextAlign.Center)
            Spacer(modifier = Modifier.height(6.dp))
            Text(hint, style = NoirTypography.bodyMedium, color = CyzerColors.TextMuted, textAlign = TextAlign.Center)
        }
    }
}

@Composable
private fun SelectionTopBar(
    selectedCount: Int,
    allPinned: Boolean,
    onClear: () -> Unit,
    onTogglePin: () -> Unit,
    onMove: () -> Unit,
    onDelete: () -> Unit
) {
    val s = LocalStrings.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(CyzerColors.SurfaceElevated)
            .border(1.dp, CyzerColors.Outline, RoundedCornerShape(16.dp))
            .padding(horizontal = 4.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onClear, modifier = Modifier.size(48.dp)) {
            Icon(
                imageVector = Icons.Outlined.Close,
                contentDescription = s.selectionClear,
                tint = CyzerColors.Accent
            )
        }
        Text(
            text = s.selectionCount.format(selectedCount),
            style = NoirTypography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            color = CyzerColors.TextPrimary,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        IconButton(onClick = onTogglePin, modifier = Modifier.size(48.dp)) {
            Icon(
                imageVector = if (allPinned) Icons.Filled.FilledPushPin else Icons.Outlined.OutlinedPushPin,
                contentDescription = if (allPinned) s.unpinNote else s.pinNote,
                tint = CyzerColors.Accent
            )
        }
        IconButton(onClick = onMove, modifier = Modifier.size(48.dp)) {
            Icon(
                imageVector = Icons.Outlined.Folder,
                contentDescription = s.selectionMoveTitle,
                tint = CyzerColors.Accent
            )
        }
        IconButton(onClick = onDelete, modifier = Modifier.size(48.dp)) {
            Icon(
                imageVector = Icons.Outlined.Delete,
                contentDescription = s.selectionDeleteTitle,
                tint = CyzerColors.Danger
            )
        }
    }
}

@Composable
private fun DropdownFolderRow(label: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        Text(
            text = label,
            style = NoirTypography.bodyMedium,
            color = CyzerColors.TextPrimary
        )
    }
}

@Composable
private fun rememberReorderWiggleClock(active: Boolean): State<Float>? {
    if (!active) return null
    val transition = rememberInfiniteTransition(label = "reorderWiggle")
    return transition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 420, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "reorderWiggleAngle"
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun NoteCard(
    note: CyzerNote,
    selected: Boolean,
    selectionMode: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    onLongPress: () -> Unit,
    reorderMode: Boolean = false,
    isDragging: Boolean = false,
    wiggleClock: State<Float>? = null
) {
    val s = LocalStrings.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = when {
            isDragging -> 1.04f
            pressed -> 0.975f
            else -> 1f
        },
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow),
        label = "noteCardScale"
    )
    val elevation by animateDpAsState(
        targetValue = if (isDragging) 10.dp else 0.dp,
        label = "noteCardElevation"
    )
    val wigglePhase = remember(note.id) {
        ((note.id.hashCode() and 0x7fffffff) % 1000) / 1000f * (2.0 * PI).toFloat()
    }
    val clickModifier = if (reorderMode) {
        Modifier
    } else {
        Modifier.combinedClickable(
            interactionSource = interaction,
            indication = null,
            onClick = onClick,
            onLongClick = onLongPress
        )
    }

    val cardShape = RoundedCornerShape(16.dp)
    Card(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                if (reorderMode && !isDragging && wiggleClock != null) {
                    val angle = wiggleClock.value + wigglePhase
                    rotationZ = sin(angle) * 1.4f
                    translationY = sin(angle * 2f) * 0.5.dp.toPx()
                } else {
                    rotationZ = 0f
                    translationY = 0f
                }
            }
            .then(clickModifier)
            .semantics { this.selected = selected },
        shape = cardShape,
        colors = CardDefaults.cardColors(
            containerColor = if (selected) CyzerColors.AccentSoft else CyzerColors.SurfaceElevated
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = elevation),
        border = BorderStroke(
            width = if (selected || isDragging) 2.dp else 1.dp,
            color = when {
                isDragging -> CyzerColors.Accent
                selected -> CyzerColors.Accent
                else -> CyzerColors.Outline
            }
        )
    ) {
        Row(modifier = Modifier.height(IntrinsicSize.Min)) {
            if (note.pinned) {
                Box(
                    modifier = Modifier
                        .width(3.dp)
                        .fillMaxHeight()
                        .background(CyzerColors.Accent)
                )
            }
            Column(modifier = Modifier.padding(14.dp).fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = note.title,
                        style = NoirTypography.headlineSmall,
                        color = CyzerColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (note.pinned) {
                        Spacer(modifier = Modifier.width(6.dp))
                        PinIcon(
                            pinned = true,
                            size = 15.dp,
                            modifier = Modifier.semantics { contentDescription = s.notePinned }
                        )
                    }
                    if (selectionMode) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Icon(
                            imageVector = if (selected) Icons.Outlined.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                            contentDescription = null,
                            tint = if (selected) CyzerColors.Accent else CyzerColors.TextMuted,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                when (note.type) {
                    NoteType.PLAIN -> {
                        note.plainText?.let {
                            Text(
                                text = stripMarkdown(it),
                                style = NoirTypography.bodyMedium,
                                color = CyzerColors.TextSecondary,
                                maxLines = 5,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    NoteType.CHECKLIST -> {
                        val items = note.checkItems ?: emptyList()
                        items.take(4).forEach { item ->
                            PreviewItemRow(text = item.text, checked = item.checked)
                        }
                        ProgressRow(done = items.count { it.checked }, total = items.size)
                    }
                    NoteType.TASK -> {
                        val tasks = note.taskItems ?: emptyList()
                        tasks.take(4).forEach { task ->
                            PreviewItemRow(text = task.text, checked = task.checked)
                        }
                        ProgressRow(done = tasks.count { it.checked }, total = tasks.size)
                    }
                }
            }
        }
    }
}

@Composable
private fun PreviewItemRow(text: String, checked: Boolean) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.padding(vertical = 2.dp)
    ) {
        Icon(
            imageVector = if (checked) Icons.Outlined.CheckBox else Icons.Outlined.CheckBoxOutlineBlank,
            contentDescription = null,
            tint = if (checked) CyzerColors.Accent else CyzerColors.TextMuted,
            modifier = Modifier.size(15.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = text,
            style = NoirTypography.bodySmall.copy(fontSize = 12.5.sp),
            color = if (checked) CyzerColors.TextMuted else CyzerColors.TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun ProgressRow(done: Int, total: Int) {
    if (total == 0) return
    val fraction = done.toFloat() / total.toFloat()
    val animatedFraction by animateFloatAsState(
        targetValue = fraction,
        animationSpec = tween(240),
        label = "progressFraction"
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .weight(1f)
                .height(4.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(CyzerColors.Outline)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(animatedFraction)
                    .fillMaxHeight()
                    .background(if (done == total) CyzerColors.Accent else CyzerColors.Warning)
            )
        }
        Text(
            text = "$done/$total",
            fontFamily = JetBrainsMonoFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 10.sp,
            color = if (done == total) CyzerColors.Accent else CyzerColors.TextMuted
        )
    }
}
