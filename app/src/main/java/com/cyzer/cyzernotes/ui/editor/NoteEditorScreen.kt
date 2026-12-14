package com.cyzer.cyzernotes.ui.editor

import android.app.DatePickerDialog
import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.ArrowDropDown
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.cyzer.cyzernotes.data.model.*
import com.cyzer.cyzernotes.ui.components.PinIcon
import com.cyzer.cyzernotes.ui.theme.*
import com.cyzer.cyzernotes.util.AppStrings
import com.cyzer.cyzernotes.util.LocalStrings
import com.cyzer.cyzernotes.viewmodel.EditorViewModel
import com.cyzer.cyzernotes.viewmodel.SaveState
import kotlinx.coroutines.launch
import java.util.*

@Composable
fun NoteEditorScreen(
    noteId: String? = null,
    folderId: Long? = null,
    onSave: () -> Unit,
    onBack: () -> Unit,
    viewModel: EditorViewModel = viewModel()
) {
    val s = LocalStrings.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val currentNoteId by viewModel.noteId.collectAsState()
    val title by viewModel.title.collectAsState()
    val noteType by viewModel.noteType.collectAsState()
    val pinned by viewModel.pinned.collectAsState()
    val saveState by viewModel.saveState.collectAsState()

    val plainText by viewModel.plainText.collectAsState()
    val checkItems by viewModel.checkItems.collectAsState()
    val taskItems by viewModel.taskItems.collectAsState()

    // A note is considered new if it hasn't been assigned an ID from the DB yet.
    val isCreatingNew = currentNoteId == null

    var showDeleteConfirm by remember { mutableStateOf(false) }

    LaunchedEffect(noteId) {
        if (noteId != null) viewModel.loadNote(noteId) else viewModel.startNew(folderId)
    }

    // Content is auto-saved continuously; flush any pending debounce before leaving the screen.
    val exitAndFlush: () -> Unit = { viewModel.flushSave(onSave) }
    BackHandler(onBack = exitAndFlush)

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = BlackCanvas,
        topBar = {
            Column(modifier = Modifier.statusBarsPadding()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = exitAndFlush, modifier = Modifier.size(48.dp)) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = s.editorBack,
                            tint = AccentGreen
                        )
                    }
                    IconButton(
                        onClick = { viewModel.togglePinned() },
                        modifier = Modifier.size(48.dp)
                    ) {
                        PinIcon(
                            size = 22.dp,
                            pinned = pinned,
                            modifier = Modifier.semantics {
                                contentDescription = if (pinned) s.unpinNote else s.pinNote
                            }
                        )
                    }
                    Spacer(modifier = Modifier.weight(1f))
                    SaveStateLabel(saveState)
                    IconButton(
                        onClick = { viewModel.shareNote(context, s.editorShareChooser) },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Share,
                            contentDescription = s.editorShare,
                            tint = AccentGreen
                        )
                    }
                    if (currentNoteId != null) {
                        IconButton(
                            onClick = { showDeleteConfirm = true },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Delete,
                                contentDescription = s.deleteNote,
                                tint = SecureRed
                            )
                        }
                    }
                    IconButton(onClick = exitAndFlush, modifier = Modifier.size(48.dp)) {
                        Icon(
                            imageVector = Icons.Outlined.Check,
                            contentDescription = s.editorSave,
                            tint = AccentGreen
                        )
                    }
                }
                HorizontalDivider(color = StructuralDivider, thickness = 0.5.dp)
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding()
                .padding(16.dp)
                .verticalScroll(rememberScrollState())
        ) {
            BasicTextField(
                value = title,
                onValueChange = { viewModel.title.value = it },
                modifier = Modifier.fillMaxWidth(),
                textStyle = NoirTypography.headlineMedium.copy(color = TextPrimary),
                cursorBrush = SolidColor(AccentGreen),
                decorationBox = { innerTextField ->
                    if (title.isEmpty()) Text(s.editorTitlePlaceholder, style = NoirTypography.headlineMedium, color = TextDescription)
                    innerTextField()
                }
            )

            Spacer(modifier = Modifier.height(16.dp))

            NoteTypeSelector(
                selected = noteType,
                enabled = isCreatingNew,
                onSelect = { viewModel.noteType.value = it }
            )
            if (!isCreatingNew) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = s.editorTypeLockedHint,
                    style = NoirTypography.labelSmall.copy(fontSize = 10.sp),
                    color = TextDescription
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

            when (noteType) {
                NoteType.PLAIN -> {
                    BasicTextField(
                        value = plainText,
                        onValueChange = { viewModel.plainText.value = it },
                        modifier = Modifier.fillMaxWidth(),
                        textStyle = NoirTypography.bodyLarge.copy(color = TextPrimary, lineHeight = 24.sp),
                        cursorBrush = SolidColor(AccentGreen),
                        decorationBox = { inner ->
                            if (plainText.isEmpty()) Text(s.editorPlainPlaceholder, style = NoirTypography.bodyLarge, color = TextDescription)
                            inner()
                        }
                    )
                }
                NoteType.CHECKLIST -> {
                    checkItems.forEachIndexed { index, item ->
                        if (index > 0) Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(CyzerColors.SurfaceElevated)
                                .border(1.dp, CyzerColors.Outline, RoundedCornerShape(12.dp))
                                .padding(horizontal = 2.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            SquareCheckTarget(
                                checked = item.checked,
                                onClickLabel = if (item.checked) s.uncheckItem else s.checkItem
                            ) {
                                viewModel.updateCheckItem(index, item.copy(checked = !item.checked))
                            }
                            BasicTextField(
                                value = item.text,
                                onValueChange = { viewModel.updateCheckItem(index, item.copy(text = it)) },
                                modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
                                textStyle = NoirTypography.bodyLarge.copy(
                                    color = if (item.checked) TextDescription else TextPrimary,
                                    textDecoration = if (item.checked) TextDecoration.LineThrough else null
                                ),
                                cursorBrush = SolidColor(AccentGreen),
                                decorationBox = { inner ->
                                    if (item.text.isEmpty()) Text(s.editorItemPlaceholder, style = NoirTypography.bodyLarge, color = TextDescription)
                                    inner()
                                }
                            )
                            IconButton(
                                onClick = {
                                    viewModel.removeCheckItem(index)
                                    scope.launch {
                                        val result = snackbarHostState.showSnackbar(s.editorItemDeleted, actionLabel = s.undo)
                                        if (result == SnackbarResult.ActionPerformed) viewModel.undoDeleteCheckItem()
                                    }
                                },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(Icons.Outlined.Close, contentDescription = s.removeItem, tint = TextDescription)
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    TextButton(
                        onClick = { viewModel.addCheckItem() },
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Text(s.editorAddItem, color = AccentGreen, style = NoirTypography.labelMedium)
                    }
                }
                NoteType.TASK -> {
                    taskItems.forEachIndexed { index, task ->
                        if (index > 0) Spacer(modifier = Modifier.height(6.dp))
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(CyzerColors.SurfaceElevated)
                                .border(1.dp, CyzerColors.Outline, RoundedCornerShape(14.dp))
                                .padding(12.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                SquareCheckTarget(
                                    checked = task.checked,
                                    onClickLabel = if (task.checked) s.markTaskIncomplete else s.markTaskComplete
                                ) {
                                    viewModel.updateTaskItem(index, task.copy(checked = !task.checked))
                                }
                                BasicTextField(
                                    value = task.text,
                                    onValueChange = { viewModel.updateTaskItem(index, task.copy(text = it)) },
                                    modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
                                    textStyle = NoirTypography.bodyLarge.copy(fontWeight = FontWeight.Bold, color = TextPrimary),
                                    cursorBrush = SolidColor(AccentGreen),
                                    decorationBox = { inner ->
                                        if (task.text.isEmpty()) Text(s.editorTaskPlaceholder, style = NoirTypography.bodyLarge, color = TextDescription)
                                        inner()
                                    }
                                )
                                IconButton(
                                    onClick = {
                                        viewModel.removeTaskItem(index)
                                        scope.launch {
                                            val result = snackbarHostState.showSnackbar(s.editorTaskDeleted, actionLabel = s.undo)
                                            if (result == SnackbarResult.ActionPerformed) viewModel.undoDeleteTaskItem()
                                        }
                                    },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(Icons.Outlined.Close, contentDescription = s.removeTask, tint = TextDescription)
                                }
                            }
                            BasicTextField(
                                value = task.description,
                                onValueChange = { viewModel.updateTaskItem(index, task.copy(description = it)) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 56.dp, end = 8.dp, top = 2.dp, bottom = 6.dp),
                                textStyle = NoirTypography.labelSmall.copy(color = TextPrimary),
                                cursorBrush = SolidColor(AccentGreen),
                                decorationBox = { inner ->
                                    if (task.description.isEmpty()) Text(s.editorDescriptionPlaceholder, style = NoirTypography.labelSmall, color = TextDescription)
                                    inner()
                                }
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                DueDateChip(task.dueDate) {
                                    val cal = Calendar.getInstance()
                                    DatePickerDialog(context, { _, y, m, d ->
                                        viewModel.updateTaskItem(index, task.copy(dueDate = "$y-%02d-%02d".format(m + 1, d)))
                                    }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)).show()
                                }
                                PriorityPill(task.priority) { viewModel.updateTaskItem(index, task.copy(priority = it)) }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    TextButton(
                        onClick = { viewModel.addTaskItem() },
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Text(s.editorAddTask, color = AccentGreen, style = NoirTypography.labelMedium)
                    }
                }
            }
        }
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text(s.deleteDialogTitle, color = CyzerColors.TextPrimary, style = NoirTypography.headlineSmall) },
            text = { Text(s.editorDeleteConfirmText, color = CyzerColors.TextSecondary, style = NoirTypography.bodyMedium) },
            confirmButton = {
                TextButton(onClick = { viewModel.delete(onSave); showDeleteConfirm = false }) {
                    Text(s.deleteConfirm, color = CyzerColors.Danger, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text(s.deleteCancel, color = CyzerColors.TextSecondary)
                }
            },
            containerColor = CyzerColors.SurfaceElevated,
            shape = RoundedCornerShape(24.dp)
        )
    }
}

@Composable
private fun SaveStateLabel(state: SaveState) {
    val s = LocalStrings.current
    if (state != SaveState.IDLE) {
        val label = when (state) {
            SaveState.SAVING -> s.editorSaving to TextDescription
            SaveState.SAVED -> s.editorSaved to AccentGreen
            else -> s.editorSaveFailed to SecureRed
        }
        Text(
            text = label.first.uppercase(),
            style = NoirTypography.labelSmall.copy(fontSize = 9.sp, letterSpacing = 0.5.sp),
            color = label.second,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.End,
            modifier = Modifier
                .widthIn(min = 88.dp)
                .padding(horizontal = 4.dp)
        )
    }
}

@Composable
private fun NoteTypeSelector(
    selected: NoteType,
    enabled: Boolean,
    onSelect: (NoteType) -> Unit
) {
    val s = LocalStrings.current
    val options = listOf(
        NoteType.PLAIN to s.noteTypePlain,
        NoteType.CHECKLIST to s.noteTypeChecklist,
        NoteType.TASK to s.noteTypeTask
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(46.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(CyzerColors.SurfaceElevated)
            .border(1.dp, CyzerColors.Outline, RoundedCornerShape(14.dp))
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        options.forEach { (type, label) ->
            val active = selected == type
            val background by animateColorAsState(
                targetValue = if (active) CyzerColors.AccentSoft else Color.Transparent,
                animationSpec = tween(180),
                label = "noteTypeBackground"
            )
            val contentColor by animateColorAsState(
                targetValue = when {
                    active -> CyzerColors.Accent
                    enabled -> CyzerColors.TextPrimary
                    else -> CyzerColors.TextMuted
                },
                animationSpec = tween(180),
                label = "noteTypeContent"
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(10.dp))
                    .background(background)
                    .then(
                        if (enabled) Modifier.clickable(onClickLabel = "${s.selectType} $label") { onSelect(type) }
                        else Modifier
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label,
                    style = NoirTypography.labelMedium.copy(
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
                    ),
                    color = contentColor,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun SquareCheckTarget(
    checked: Boolean,
    onClickLabel: String,
    onClick: () -> Unit
) {
    val container by animateColorAsState(
        targetValue = if (checked) CyzerColors.Accent else Color.Transparent,
        animationSpec = tween(160),
        label = "checkContainer"
    )
    val borderColor by animateColorAsState(
        targetValue = if (checked) CyzerColors.Accent else CyzerColors.OutlineStrong,
        animationSpec = tween(160),
        label = "checkBorder"
    )

    Box(
        modifier = Modifier
            .size(48.dp)
            .clickable(onClickLabel = onClickLabel, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(22.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(container)
                .border(1.5.dp, borderColor, RoundedCornerShape(6.dp)),
            contentAlignment = Alignment.Center
        ) {
            if (checked) {
                Icon(
                    imageVector = Icons.Outlined.Check,
                    contentDescription = null,
                    tint = Color.Black,
                    modifier = Modifier.size(15.dp)
                )
            }
        }
    }
}

@Composable
private fun DueDateChip(dueDate: String, onPick: () -> Unit) {
    val s = LocalStrings.current
    Row(
        modifier = Modifier
            .heightIn(min = 40.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(CyzerColors.SurfaceElevated)
            .border(1.dp, CyzerColors.Outline, RoundedCornerShape(12.dp))
            .clickable(onClickLabel = s.editorPickDate) { onPick() }
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Outlined.CalendarToday,
            contentDescription = null,
            tint = CyzerColors.Accent,
            modifier = Modifier.size(15.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = if (dueDate.isEmpty()) s.editorPickDate else dueDate,
            style = NoirTypography.labelMedium,
            color = if (dueDate.isEmpty()) CyzerColors.TextSecondary else CyzerColors.Accent,
            maxLines = 1
        )
    }
}

@Composable
fun PriorityPill(current: Priority, onSelect: (Priority) -> Unit) {
    val s = LocalStrings.current
    var expanded by remember { mutableStateOf(false) }
    val order = listOf(Priority.LOW, Priority.MEDIUM, Priority.HIGH)
    val fill = priorityFill(current)
    Box {
        Row(
            modifier = Modifier
                .heightIn(min = 40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(fill.copy(alpha = 0.14f))
                .border(1.dp, fill.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
                .clickable(onClickLabel = s.selectPriority) { expanded = true }
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(RoundedCornerShape(50))
                    .background(fill)
            )
            Spacer(modifier = Modifier.width(7.dp))
            Text(
                text = priorityLabel(current, s),
                style = NoirTypography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = fill,
                maxLines = 1
            )
            Spacer(modifier = Modifier.width(2.dp))
            Icon(
                imageVector = Icons.Outlined.ArrowDropDown,
                contentDescription = null,
                tint = fill,
                modifier = Modifier.size(16.dp)
            )
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier.background(CyzerColors.SurfaceElevated)
        ) {
            order.forEach { priority ->
                val itemFill = priorityFill(priority)
                DropdownMenuItem(
                    text = {
                        Text(
                            text = priorityLabel(priority, s),
                            style = NoirTypography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                            color = itemFill
                        )
                    },
                    onClick = {
                        onSelect(priority)
                        expanded = false
                    },
                    trailingIcon = if (priority == current) {
                        {
                            Icon(
                                imageVector = Icons.Outlined.Check,
                                contentDescription = null,
                                tint = CyzerColors.Accent
                            )
                        }
                    } else null
                )
            }
        }
    }
}

private fun priorityLabel(priority: Priority, s: AppStrings): String = when (priority) {
    Priority.LOW -> s.priorityLow
    Priority.MEDIUM -> s.priorityMedium
    Priority.HIGH -> s.priorityHigh
}

private fun priorityFill(priority: Priority): Color = when (priority) {
    Priority.LOW -> PriorityLowFill
    Priority.MEDIUM -> PriorityMediumFill
    Priority.HIGH -> PriorityHighFill
}
