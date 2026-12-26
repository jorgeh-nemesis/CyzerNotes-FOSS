package com.cyzer.cyzernotes.ui.editor

import android.Manifest
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Redo
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.cyzer.cyzernotes.data.model.*
import com.cyzer.cyzernotes.reminder.ReminderScheduler
import com.cyzer.cyzernotes.ui.components.PinIcon
import com.cyzer.cyzernotes.ui.components.CyzerTextField
import com.cyzer.cyzernotes.ui.theme.*
import com.cyzer.cyzernotes.ui.theme.GlassAlertDialog
import com.cyzer.cyzernotes.ui.theme.GlassDropdownMenu
import com.cyzer.cyzernotes.ui.theme.GlassWindowBackdrop
import com.cyzer.cyzernotes.ui.theme.rememberGlassEnabled
import com.cyzer.cyzernotes.ui.theme.rememberGlassSheetFill
import com.cyzer.cyzernotes.util.*
import com.cyzer.cyzernotes.viewmodel.EditorViewModel
import com.cyzer.cyzernotes.viewmodel.SaveState
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.Calendar
import java.util.Locale
import java.util.UUID
import androidx.compose.runtime.key

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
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
    val glassEnabled = rememberGlassEnabled()
    val hazeState = rememberHazeState()

    val currentNoteId by viewModel.noteId.collectAsState()
    val title by viewModel.title.collectAsState()
    val noteType by viewModel.noteType.collectAsState()
    val pinned by viewModel.pinned.collectAsState()
    val saveState by viewModel.saveState.collectAsState()

    val plainText by viewModel.plainText.collectAsState()
    val checkItems by viewModel.checkItems.collectAsState()
    val taskItems by viewModel.taskItems.collectAsState()

    val isCreatingNew = currentNoteId == null
    var showDeleteConfirm by remember { mutableStateOf(false) }

    var showReminderSheet by remember { mutableStateOf(false) }
    var reminderTaskIndex by remember { mutableStateOf<Int?>(null) }
    var showExactPrompt by remember { mutableStateOf(false) }
    var notificationsEnabled by remember { mutableStateOf(NotificationManagerCompat.from(context).areNotificationsEnabled()) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        notificationsEnabled = granted && NotificationManagerCompat.from(context).areNotificationsEnabled()
        if (!granted) {
            scope.launch { snackbarHostState.showSnackbar(s.reminderNotificationsOff) }
        }
    }

    val plainState = remember { PlainEditorState("") }

    LaunchedEffect(noteId) {
        plainState.resetHistory()
        if (noteId != null) viewModel.loadNote(noteId) else viewModel.startNew(folderId)
    }

    val plainExportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/markdown")
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { it.write(plainState.value.text) }
            }.onFailure { scope.launch { snackbarHostState.showSnackbar(s.toolExportFailed) } }
        }
    }

    LaunchedEffect(plainText, noteType) {
        if (noteType == NoteType.PLAIN && plainState.value.text != plainText) {
            plainState.setExternalText(plainText)
        }
    }

    LaunchedEffect(noteType) {
        plainState.resetHistory()
    }

    LaunchedEffect(showReminderSheet) {
        if (!showReminderSheet) return@LaunchedEffect
        ReminderScheduler.ensureChannel(context)
        notificationsEnabled = NotificationManagerCompat.from(context).areNotificationsEnabled()
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !ReminderScheduler.canScheduleExact(context)) {
            showExactPrompt = true
        }
    }

    val exitAndFlush: () -> Unit = { viewModel.flushSave(onSave) }
    BackHandler(onBack = exitAndFlush)

    fun exportPlainNote() {
        val name = (plainState.value.text.lineSequence().firstOrNull().orEmpty().ifBlank { "cyzer-note" })
            .replace(Regex("[^a-zA-Z0-9-_ ]"), "")
            .trim()
            .ifBlank { "cyzer-note" }
        plainExportLauncher.launch("$name.md")
    }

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
        bottomBar = {
            if (noteType == NoteType.PLAIN) {
                PlainEditorDock(
                    state = plainState,
                    s = s,
                    hazeState = hazeState,
                    onTextChange = { viewModel.plainText.value = it },
                    onExport = { exportPlainNote() },
                )
            }
        },
        topBar = {
            Column(
                modifier = Modifier
                    .statusBarsPadding()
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
            ) {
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
                        Icon(Icons.Outlined.Share, contentDescription = s.editorShare, tint = AccentGreen)
                    }
                    if (currentNoteId != null) {
                        IconButton(
                            onClick = { showDeleteConfirm = true },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(Icons.Outlined.Delete, contentDescription = s.deleteNote, tint = SecureRed)
                        }
                    }
                    IconButton(onClick = exitAndFlush, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Outlined.Check, contentDescription = s.editorSave, tint = AccentGreen)
                    }
                }
                HorizontalDivider(color = StructuralDivider, thickness = 0.5.dp)
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .then(if (glassEnabled) Modifier.hazeSource(hazeState) else Modifier)
                // The plain-note dock sits in the Scaffold bottomBar and already
                // includes the IME inset, so adding imePadding here would double it.
                .then(if (noteType == NoteType.PLAIN) Modifier else Modifier.imePadding())
                // Scroll first, then inset: the editor content glides under the frosted
                // top bar while the first line still starts clear of it at rest.
                .verticalScroll(rememberScrollState())
                .padding(
                    start = 16.dp,
                    top = padding.calculateTopPadding() + 16.dp,
                    end = 16.dp,
                    bottom = padding.calculateBottomPadding() + 16.dp
                )
        ) {
            CyzerTextField(
                value = title,
                onValueChange = { viewModel.title.value = it },
                modifier = Modifier.fillMaxWidth(),
                textStyle = NoirTypography.headlineMedium.copy(color = TextPrimary),
                placeholder = s.editorTitlePlaceholder,
                singleLine = true,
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
                NoteType.PLAIN -> PlainNoteEditor(
                    state = plainState,
                    onTextChange = { viewModel.plainText.value = it },
                    s = s,
                )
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
                            CyzerTextField(
                                value = item.text,
                                onValueChange = { viewModel.updateCheckItem(index, item.copy(text = it)) },
                                modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
                                textStyle = NoirTypography.bodyLarge.copy(
                                    color = if (item.checked) TextDescription else TextPrimary,
                                    textDecoration = if (item.checked) TextDecoration.LineThrough else null
                                ),
                                placeholder = s.editorItemPlaceholder,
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
                        key(task.id) {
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
                                    CyzerTextField(
                                        value = task.text,
                                        onValueChange = { viewModel.updateTaskItem(index, task.copy(text = it)) },
                                        modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
                                        textStyle = NoirTypography.bodyLarge.copy(fontWeight = FontWeight.Bold, color = TextPrimary),
                                        placeholder = s.editorTaskPlaceholder,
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
                                CyzerTextField(
                                    value = task.description,
                                    onValueChange = { viewModel.updateTaskItem(index, task.copy(description = it)) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 56.dp, end = 8.dp, top = 2.dp, bottom = 6.dp),
                                    textStyle = NoirTypography.labelSmall.copy(color = TextPrimary),
                                    placeholder = s.editorDescriptionPlaceholder,
                                )
                                FlowRow(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    DueDateChip(task.dueDate) {
                                        val cal = Calendar.getInstance()
                                        DatePickerDialog(context, { _, y, m, d ->
                                            viewModel.updateTaskItem(index, task.copy(dueDate = "$y-%02d-%02d".format(m + 1, d)))
                                        }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)).show()
                                    }
                                    ReminderChip(task.reminders) {
                                        reminderTaskIndex = index
                                        showReminderSheet = true
                                    }
                                    PriorityPill(task.priority) { viewModel.updateTaskItem(index, task.copy(priority = it)) }
                                }
                                if (task.reminders.isNotEmpty()) {
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = task.reminders.joinToString(" · ") { ReminderTimes.format(it.triggerAt) },
                                        style = NoirTypography.labelSmall.copy(fontSize = 10.sp),
                                        color = AccentGreen
                                    )
                                }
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
        GlassAlertDialog(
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

    if (showExactPrompt) {
        GlassAlertDialog(
            onDismissRequest = { showExactPrompt = false },
            title = { Text(s.reminderExactTitle, color = CyzerColors.TextPrimary, style = NoirTypography.headlineSmall) },
            text = { Text(s.reminderExactMessage, color = CyzerColors.TextSecondary, style = NoirTypography.bodyMedium) },
            confirmButton = {
                TextButton(onClick = {
                    showExactPrompt = false
                    val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                        data = Uri.parse("package:${context.packageName}")
                    }
                    runCatching { context.startActivity(intent) }
                }) { Text(s.reminderAllow, color = AccentGreen) }
            },
            dismissButton = {
                TextButton(onClick = { showExactPrompt = false }) {
                    Text(s.reminderNotNow, color = TextDescription)
                }
            },
            containerColor = CyzerColors.SurfaceElevated,
            shape = RoundedCornerShape(24.dp)
        )
    }

    val taskIndex = reminderTaskIndex
    if (showReminderSheet && taskIndex != null) {
        val task = taskItems.getOrNull(taskIndex)
        if (task != null) {
            val reminderSheetFill = rememberGlassSheetFill()
            ModalBottomSheet(
                onDismissRequest = { showReminderSheet = false },
                shape = CyzerSheetShape,
                containerColor = reminderSheetFill,
                contentColor = TextPrimary,
            ) {
                GlassWindowBackdrop()
                ReminderSheetContent(
                    task = task,
                    s = s,
                    notificationsEnabled = notificationsEnabled,
                    onOpenNotificationSettings = {
                        val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                            putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                        }
                        runCatching { context.startActivity(intent) }
                    },
                    onAdd = { reminder -> viewModel.addReminder(taskIndex, reminder) },
                    onRemove = { id -> viewModel.removeReminder(taskIndex, id) },
                    onDismiss = { showReminderSheet = false },
                )
            }
        }
    }
}

@Stable
private class PlainEditorState(initialText: String) {
    val focusRequester = FocusRequester()
    var value by mutableStateOf(TextFieldValue(initialText))
    var findOpen by mutableStateOf(false)
    var findQuery by mutableStateOf("")
    var replaceQuery by mutableStateOf("")
    var matchCase by mutableStateOf(false)
    var matchIndex by mutableIntStateOf(0)
    var previewOpen by mutableStateOf(false)
    var showMore by mutableStateOf(false)

    var canUndo by mutableStateOf(false)
        private set
    var canRedo by mutableStateOf(false)
        private set

    private val history = PlainTextHistory()
    private var composingBase: TextSnapshot? = null

    val matches: List<IntRange> by derivedStateOf {
        PlainTextTools.findMatches(value.text, findQuery, matchCase)
    }

    val activeMatchIndex: Int
        get() = if (matches.isEmpty()) -1 else matchIndex.coerceIn(0, matches.lastIndex)

    private fun nowMs(): Long = SystemClock.uptimeMillis()

    private fun syncHistoryFlags() {
        canUndo = history.canUndo
        canRedo = history.canRedo
    }

    private fun TextFieldValue.snapshot() = TextSnapshot(text, selection.start, selection.end)

    fun onValueChange(raw: TextFieldValue, onTextChange: (String) -> Unit) {
        val normalized = raw.copy(text = raw.text.replace("\r\n", "\n").replace('\r', '\n'))
        val before = value
        val auto = PlainTextTools.autoContinueList(before.text, normalized.text)
        val resolved = if (auto != null) {
            TextFieldValue(auto.text, TextRange(auto.selectionStart, auto.selectionEnd))
        } else normalized

        val composing = resolved.composition?.let { !it.collapsed } == true
        if (composing) {
            // Wait for the IME commit: the snapshot is the last committed text.
            if (composingBase == null) composingBase = before.snapshot()
            value = resolved
            onTextChange(resolved.text)
            return
        }

        val base = composingBase
        composingBase = null
        value = resolved
        onTextChange(resolved.text)

        val from = base ?: before.snapshot()
        if (resolved.text != from.text) {
            when {
                base != null -> history.record(from, resolved.snapshot(), PlainEditKind.DISCRETE, nowMs())
                else -> when (
                    classifyPlainInput(
                        oldText = before.text,
                        oldSelectionStart = before.selection.start,
                        oldSelectionEnd = before.selection.end,
                        newText = normalized.text,
                        autoContinuedList = auto != null,
                    )
                ) {
                    PlainInputKind.TYPING ->
                        history.record(from, resolved.snapshot(), PlainEditKind.TYPING, nowMs())
                    PlainInputKind.LINE_BREAK ->
                        history.record(from, resolved.snapshot(), PlainEditKind.TYPING, nowMs(), endsBurst = true)
                    PlainInputKind.DISCRETE ->
                        history.record(from, resolved.snapshot(), PlainEditKind.DISCRETE, nowMs())
                }
            }
        }
        syncHistoryFlags()
    }

    fun apply(edit: TextEdit, onTextChange: (String) -> Unit) {
        val base = composingBase
        composingBase = null
        val before = base ?: value.snapshot()
        val next = TextFieldValue(edit.text, TextRange(edit.selectionStart, edit.selectionEnd))
        history.record(before, next.snapshot(), PlainEditKind.DISCRETE, nowMs())
        value = next
        onTextChange(edit.text)
        syncHistoryFlags()
        focusRequester.requestFocus()
    }

    fun goToMatch(delta: Int) {
        val all = matches
        if (all.isEmpty()) return
        matchIndex = ((matchIndex + delta) % all.size + all.size) % all.size
        val range = all[matchIndex]
        value = value.copy(selection = TextRange(range.first, range.last + 1))
    }

    fun replaceAll(onTextChange: (String) -> Unit) {
        if (findQuery.isEmpty()) return
        val next = PlainTextTools.replaceAll(value.text, findQuery, replaceQuery, matchCase)
        val base = composingBase
        composingBase = null
        val before = base ?: value.snapshot()
        val nextValue = TextFieldValue(next, TextRange(next.length))
        history.record(before, nextValue.snapshot(), PlainEditKind.DISCRETE, nowMs())
        value = nextValue
        onTextChange(next)
        matchIndex = 0
        syncHistoryFlags()
    }

    fun undo(onTextChange: (String) -> Unit) {
        val target = history.undo(value.snapshot()) ?: return
        composingBase = null
        value = TextFieldValue(target.text, TextRange(target.selectionStart, target.selectionEnd))
        onTextChange(target.text)
        syncHistoryFlags()
    }

    fun redo(onTextChange: (String) -> Unit) {
        val target = history.redo(value.snapshot()) ?: return
        composingBase = null
        value = TextFieldValue(target.text, TextRange(target.selectionStart, target.selectionEnd))
        onTextChange(target.text)
        syncHistoryFlags()
    }

    fun setExternalText(text: String) {
        value = TextFieldValue(text, TextRange(text.length))
        resetHistory()
    }

    fun resetHistory() {
        history.clear()
        composingBase = null
        syncHistoryFlags()
    }
}

@Composable
private fun PlainNoteEditor(
    state: PlainEditorState,
    onTextChange: (String) -> Unit,
    s: AppStrings,
) {
    val value = state.value

    Column(modifier = Modifier.fillMaxWidth()) {
        BasicTextField(
            value = value,
            onValueChange = { next -> state.onValueChange(next, onTextChange) },
            modifier = Modifier
                .fillMaxWidth()
                .focusRequester(state.focusRequester),
            textStyle = NoirTypography.bodyLarge.copy(color = TextPrimary, lineHeight = 24.sp),
            cursorBrush = SolidColor(AccentGreen),
            visualTransformation = if (!state.findOpen || state.findQuery.isBlank()) VisualTransformation.None
            else MatchHighlightTransformation(state.findQuery, state.matchCase, state.activeMatchIndex),
            decorationBox = { inner ->
                if (value.text.isEmpty()) {
                    Text(s.editorPlainPlaceholder, style = NoirTypography.bodyLarge, color = TextDescription)
                }
                inner()
            }
        )

        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = "${PlainTextTools.wordCount(value.text)} ${s.toolWords} · ${PlainTextTools.charCount(value.text)} ${s.toolChars} · ${PlainTextTools.readingMinutes(value.text)} ${s.toolReading}",
            style = NoirTypography.labelSmall.copy(fontSize = 10.sp),
            color = TextDescription
        )
    }

    if (state.previewOpen) {
        GlassAlertDialog(
            onDismissRequest = { state.previewOpen = false },
            title = { Text(s.toolPreview, color = TextPrimary, style = NoirTypography.headlineSmall) },
            text = {
                Box(
                    modifier = Modifier
                        .heightIn(max = 460.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    SelectionContainer {
                        Text(
                            text = MarkdownRenderer.render(value.text),
                            style = NoirTypography.bodyMedium.copy(color = TextPrimary, lineHeight = 22.sp)
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { state.previewOpen = false }) { Text(s.toolClose, color = AccentGreen) }
            },
            containerColor = CyzerColors.SurfaceElevated,
            shape = RoundedCornerShape(24.dp)
        )
    }
}

/**
 * Bottom dock for plain notes. It sits above the keyboard (or the navigation
 * bar when the keyboard is hidden) so the selection action bar never covers
 * the formatting tools. While find & replace is open it takes the dock's place
 * instead of stacking above the formatting row.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PlainEditorDock(
    state: PlainEditorState,
    s: AppStrings,
    hazeState: HazeState,
    onTextChange: (String) -> Unit,
    onExport: () -> Unit,
) {
    val imeVisible = WindowInsets.isImeVisible
    val glassEnabled = rememberGlassEnabled()
    // The find & replace panel keeps its rounded glass sheet shape; the normal
    // formatting row is a full-width bar. Both frost the editor text scrolling
    // underneath on Android 12+; older devices get the original flat surfaces.
    val glassFindPanel = state.findOpen && glassEnabled
    val barStyle = HazeStyle(
        backgroundColor = CyzerColors.GlassBarFill,
        blurRadius = 24.dp,
        tint = HazeTint(CyzerColors.Background.copy(alpha = 0.45f))
    )
    Surface(
        modifier = when {
            glassFindPanel -> Modifier
                .fillMaxWidth()
                .clip(CyzerSheetShape)
                .hazeEffect(state = hazeState, style = barStyle)
                .cyzerGlass(CyzerSheetShape, Color.Transparent)
            glassEnabled -> Modifier
                .fillMaxWidth()
                .hazeEffect(state = hazeState, style = barStyle)
            else -> Modifier.fillMaxWidth()
        },
        color = if (glassEnabled) Color.Transparent else CyzerColors.Surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))
        ) {
            HorizontalDivider(color = StructuralDivider, thickness = 0.5.dp)
            if (state.findOpen) {
                FindReplacePanel(
                    s = s,
                    state = state,
                    canUndo = state.canUndo,
                    canRedo = state.canRedo,
                    onUndo = { state.undo(onTextChange) },
                    onRedo = { state.redo(onTextChange) },
                    onTextChange = onTextChange,
                    onClose = {
                        state.findOpen = false
                        if (imeVisible) state.focusRequester.requestFocus()
                    },
                )
            } else {
                TextToolsBar(
                    s = s,
                    apply = { edit -> state.apply(edit, onTextChange) },
                    value = state.value,
                    canUndo = state.canUndo,
                    canRedo = state.canRedo,
                    onUndo = { state.undo(onTextChange) },
                    onRedo = { state.redo(onTextChange) },
                    onFindOpen = { state.findOpen = true },
                    onPreview = { state.previewOpen = true },
                    onExport = onExport,
                    showMore = state.showMore,
                    onMoreChange = { state.showMore = it },
                )
            }
        }
    }
}

@Composable
private fun TextToolsBar(
    s: AppStrings,
    apply: (TextEdit) -> Unit,
    value: TextFieldValue,
    canUndo: Boolean,
    canRedo: Boolean,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onFindOpen: () -> Unit,
    onPreview: () -> Unit,
    onExport: () -> Unit,
    showMore: Boolean,
    onMoreChange: (Boolean) -> Unit,
) {
    val start = value.selection.min
    val end = value.selection.max
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(50.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .horizontalScroll(rememberScrollState())
                .padding(start = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ToolButton(Icons.Outlined.FormatBold, s.toolBold) { apply(PlainTextTools.wrap(value.text, start, end, "**")) }
            ToolButton(Icons.Outlined.FormatItalic, s.toolItalic) { apply(PlainTextTools.wrap(value.text, start, end, "*")) }
            ToolButton(Icons.Outlined.StrikethroughS, s.toolStrike) { apply(PlainTextTools.wrap(value.text, start, end, "~~")) }
            ToolButton(Icons.Outlined.Title, s.toolHeading) { apply(PlainTextTools.heading(value.text, start, end)) }
            ToolButton(Icons.Outlined.FormatListBulleted, s.toolBullet) { apply(PlainTextTools.bullet(value.text, start, end)) }
            ToolButton(Icons.Outlined.FormatListNumbered, s.toolNumbered) { apply(PlainTextTools.numbered(value.text, start, end)) }
            ToolButton(Icons.Outlined.Checklist, s.toolChecklist) { apply(PlainTextTools.checklist(value.text, start, end)) }
            ToolButton(Icons.Outlined.FormatQuote, s.toolQuote) { apply(PlainTextTools.quote(value.text, start, end)) }
            ToolButton(Icons.Outlined.Code, s.toolCode) { apply(PlainTextTools.wrap(value.text, start, end, "\u0060")) }
            ToolButton(Icons.Outlined.Link, s.toolLink) { apply(PlainTextTools.link(value.text, start, end)) }
        }
        // Search and More stay pinned so find & replace is always one tap away
        // even though the formatting icons scroll horizontally.
        Box(
            modifier = Modifier
                .width(1.dp)
                .height(20.dp)
                .background(CyzerColors.Outline)
        )
        HistoryToggleButton(
            canUndo = canUndo,
            canRedo = canRedo,
            undoLabel = s.toolUndo,
            redoLabel = s.toolRedo,
            onUndo = onUndo,
            onRedo = onRedo,
        )
        ToolButton(Icons.Outlined.Search, s.toolFindReplace) { onFindOpen() }
        Box {
            ToolButton(Icons.Outlined.MoreVert, s.toolMore) { onMoreChange(true) }
            GlassDropdownMenu(
                expanded = showMore,
                onDismissRequest = { onMoreChange(false) },
            ) {
                DropdownMenuItem(
                    text = { Text(s.toolInsertDate, color = TextPrimary) },
                    onClick = { onMoreChange(false); apply(PlainTextTools.insertDateTime(value.text, start, end)) }
                )
                DropdownMenuItem(
                    text = { Text(s.toolUppercase, color = TextPrimary) },
                    onClick = { onMoreChange(false); apply(PlainTextTools.changeCase(value.text, start, end, PlainTextTools.CaseMode.UPPER)) }
                )
                DropdownMenuItem(
                    text = { Text(s.toolLowercase, color = TextPrimary) },
                    onClick = { onMoreChange(false); apply(PlainTextTools.changeCase(value.text, start, end, PlainTextTools.CaseMode.LOWER)) }
                )
                DropdownMenuItem(
                    text = { Text(s.toolSentenceCase, color = TextPrimary) },
                    onClick = { onMoreChange(false); apply(PlainTextTools.changeCase(value.text, start, end, PlainTextTools.CaseMode.SENTENCE)) }
                )
                DropdownMenuItem(
                    text = { Text(s.toolTrim, color = TextPrimary) },
                    onClick = { onMoreChange(false); apply(PlainTextTools.trimSpaces(value.text, start, end)) }
                )
                DropdownMenuItem(
                    text = { Text(s.toolSortLines, color = TextPrimary) },
                    onClick = { onMoreChange(false); apply(PlainTextTools.sortLines(value.text, start, end)) }
                )
                DropdownMenuItem(
                    text = { Text(s.toolRemoveDuplicates, color = TextPrimary) },
                    onClick = { onMoreChange(false); apply(PlainTextTools.removeDuplicateLines(value.text, start, end)) }
                )
                DropdownMenuItem(
                    text = { Text(s.toolRemoveBlankLines, color = TextPrimary) },
                    onClick = { onMoreChange(false); apply(PlainTextTools.removeBlankLines(value.text, start, end)) }
                )
                DropdownMenuItem(
                    text = { Text(s.toolPreview, color = TextPrimary) },
                    onClick = { onMoreChange(false); onPreview() }
                )
                DropdownMenuItem(
                    text = { Text(s.toolExportMd, color = TextPrimary) },
                    onClick = { onMoreChange(false); onExport() }
                )
            }
        }
    }
}

@Composable
private fun ToolButton(icon: ImageVector, label: String, onClick: () -> Unit) {
    IconButton(onClick = onClick, modifier = Modifier.size(42.dp)) {
        Icon(icon, contentDescription = label, tint = TextPrimary, modifier = Modifier.size(20.dp))
    }
}

/**
 * One toggle button for the single-step history: shows Undo when there is a
 * change to revert (or nothing at all) and Redo once an undo is available.
 */
@Composable
private fun HistoryToggleButton(
    canUndo: Boolean,
    canRedo: Boolean,
    undoLabel: String,
    redoLabel: String,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    buttonSize: Dp = 42.dp,
    iconSize: Dp = 20.dp,
) {
    val showingRedo = canRedo
    val enabled = if (showingRedo) true else canUndo
    IconButton(
        onClick = { if (showingRedo) onRedo() else onUndo() },
        enabled = enabled,
        modifier = Modifier.size(buttonSize)
    ) {
        Icon(
            imageVector = if (showingRedo) Icons.AutoMirrored.Outlined.Redo else Icons.AutoMirrored.Outlined.Undo,
            contentDescription = if (showingRedo) redoLabel else undoLabel,
            tint = if (enabled) AccentGreen else TextDescription.copy(alpha = 0.4f),
            modifier = Modifier.size(iconSize)
        )
    }
}

@Composable
private fun FindReplacePanel(
    s: AppStrings,
    state: PlainEditorState,
    canUndo: Boolean,
    canRedo: Boolean,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onTextChange: (String) -> Unit,
    onClose: () -> Unit,
) {
    val matches = state.matches
    val activeIndex = state.activeMatchIndex
    val findFocusRequester = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        findFocusRequester.requestFocus()
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            DockTextField(
                value = state.findQuery,
                onValueChange = {
                    state.findQuery = it
                    state.matchIndex = 0
                },
                placeholder = s.toolFind,
                leadingIcon = Icons.Outlined.Search,
                focusRequester = findFocusRequester,
                modifier = Modifier.weight(1f),
                trailing = {
                    if (state.findQuery.isNotBlank()) {
                        MatchCounterBadge(
                            position = activeIndex + 1,
                            total = matches.size,
                            noMatchesLabel = s.toolNoMatches,
                        )
                    }
                },
            )
            Spacer(modifier = Modifier.width(2.dp))
            HistoryToggleButton(
                canUndo = canUndo,
                canRedo = canRedo,
                undoLabel = s.toolUndo,
                redoLabel = s.toolRedo,
                onUndo = onUndo,
                onRedo = onRedo,
                buttonSize = 38.dp,
                iconSize = 19.dp,
            )
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(role = Role.Button, onClick = onClose),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.Close,
                    contentDescription = s.toolClose,
                    tint = TextDescription,
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        DockTextField(
            value = state.replaceQuery,
            onValueChange = { state.replaceQuery = it },
            placeholder = s.toolReplace,
            leadingIcon = Icons.Outlined.FindReplace,
            modifier = Modifier.fillMaxWidth(),
        )

        Spacer(modifier = Modifier.height(8.dp))

        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                MatchCaseToggle(
                    checked = state.matchCase,
                    label = s.toolMatchCase,
                    onCheckedChange = {
                        state.matchCase = it
                        state.matchIndex = 0
                    },
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            MatchNavigator(
                canNavigate = matches.isNotEmpty(),
                previousLabel = s.toolPrevious,
                nextLabel = s.toolNext,
                onPrevious = { state.goToMatch(-1) },
                onNext = { state.goToMatch(1) },
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        ReplaceAllButton(
            label = s.toolReplaceAll,
            enabled = matches.isNotEmpty(),
            onClick = { state.replaceAll(onTextChange) },
        )
    }
}

@Composable
private fun DockTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    leadingIcon: ImageVector,
    modifier: Modifier = Modifier,
    focusRequester: FocusRequester? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    var focused by remember { mutableStateOf(false) }
    val borderColor by animateColorAsState(
        targetValue = if (focused) AccentGreen else CyzerColors.GlassLayerBorder,
        animationSpec = tween(140),
        label = "dockFieldBorder"
    )
    val iconTint by animateColorAsState(
        targetValue = if (focused) AccentGreen else TextDescription,
        animationSpec = tween(140),
        label = "dockFieldIcon"
    )
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier
            .heightIn(min = 42.dp)
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .onFocusChanged { focused = it.isFocused },
        singleLine = true,
        textStyle = NoirTypography.bodyMedium.copy(color = TextPrimary, fontWeight = FontWeight.Medium),
        cursorBrush = SolidColor(AccentGreen),
        decorationBox = { innerTextField ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 42.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(CyzerColors.GlassLayerFill)
                    .border(1.dp, borderColor, RoundedCornerShape(10.dp))
                    .padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(17.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (value.isEmpty()) {
                        Text(
                            text = placeholder,
                            style = NoirTypography.bodyMedium,
                            color = TextDescription,
                            maxLines = 1
                        )
                    }
                    innerTextField()
                }
                if (trailing != null) {
                    Spacer(modifier = Modifier.width(6.dp))
                    trailing()
                }
            }
        }
    )
}

@Composable
private fun MatchCounterBadge(position: Int, total: Int, noMatchesLabel: String) {
    val hasMatches = total > 0
    val label = if (hasMatches) "$position/$total" else "0/0"
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(if (hasMatches) CyzerColors.AccentSoft else CyzerColors.Danger.copy(alpha = 0.12f))
            .clearAndSetSemantics { contentDescription = if (hasMatches) label else noMatchesLabel }
            .padding(horizontal = 6.dp, vertical = 2.dp)
    ) {
        Text(
            text = label,
            style = NoirTypography.labelSmall.copy(
                fontSize = 10.sp,
                letterSpacing = 0.2.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (hasMatches) AccentGreen else CyzerColors.Danger
            ),
            maxLines = 1
        )
    }
}

@Composable
private fun MatchCaseToggle(
    checked: Boolean,
    label: String,
    onCheckedChange: (Boolean) -> Unit,
) {
    val contentColor by animateColorAsState(
        targetValue = if (checked) AccentGreen else TextDescription,
        animationSpec = tween(140),
        label = "matchCaseContent"
    )
    val borderColor by animateColorAsState(
        targetValue = if (checked) AccentGreen.copy(alpha = 0.55f) else CyzerColors.GlassLayerBorder,
        animationSpec = tween(140),
        label = "matchCaseBorder"
    )
    Row(
        modifier = Modifier
            .heightIn(min = 36.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (checked) CyzerColors.AccentSoft else CyzerColors.GlassLayerFill)
            .border(1.dp, borderColor, RoundedCornerShape(10.dp))
            .toggleable(value = checked, role = Role.Checkbox, onValueChange = onCheckedChange)
            .padding(horizontal = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "Aa",
            style = NoirTypography.labelMedium.copy(
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.2.sp,
                color = contentColor
            ),
            maxLines = 1
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = label,
            style = NoirTypography.labelMedium.copy(color = contentColor),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false)
        )
    }
}

@Composable
private fun MatchNavigator(
    canNavigate: Boolean,
    previousLabel: String,
    nextLabel: String,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
) {
    Row(
        modifier = Modifier
            .height(36.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(CyzerColors.GlassLayerFill)
            .border(1.dp, CyzerColors.GlassLayerBorder, RoundedCornerShape(10.dp)),
        verticalAlignment = Alignment.CenterVertically
    ) {
        NavigateButton(Icons.Outlined.KeyboardArrowUp, previousLabel, canNavigate, onPrevious)
        Box(modifier = Modifier.width(1.dp).height(18.dp).background(CyzerColors.GlassLayerBorder))
        NavigateButton(Icons.Outlined.KeyboardArrowDown, nextLabel, canNavigate, onNext)
    }
}

@Composable
private fun NavigateButton(
    icon: ImageVector,
    label: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(width = 38.dp, height = 36.dp)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (enabled) AccentGreen else CyzerColors.TextMuted.copy(alpha = 0.35f),
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun ReplaceAllButton(
    label: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val borderColor by animateColorAsState(
        targetValue = if (enabled) AccentGreen.copy(alpha = 0.5f) else CyzerColors.GlassLayerBorder,
        animationSpec = tween(140),
        label = "replaceAllBorder"
    )
    val contentColor = if (enabled) AccentGreen else CyzerColors.TextMuted.copy(alpha = 0.55f)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 38.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (enabled) CyzerColors.AccentSoft else CyzerColors.GlassLayerFill)
            .border(1.dp, borderColor, RoundedCornerShape(10.dp))
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Outlined.FindReplace,
            contentDescription = null,
            tint = contentColor,
            modifier = Modifier.size(16.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = label,
            style = NoirTypography.labelLarge.copy(
                fontWeight = FontWeight.SemiBold,
                color = contentColor
            ),
            maxLines = 1,
            softWrap = false
        )
    }
}

private class MatchHighlightTransformation(
    private val query: String,
    private val matchCase: Boolean,
    private val activeIndex: Int,
) : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val ranges = PlainTextTools.findMatches(text.text, query, matchCase)
        if (ranges.isEmpty()) return TransformedText(text, OffsetMapping.Identity)
        val highlighted = buildAnnotatedString {
            append(text)
            ranges.forEachIndexed { index, range ->
                val alpha = if (index == activeIndex) 0.42f else 0.18f
                addStyle(SpanStyle(background = AccentGreen.copy(alpha = alpha)), range.first, range.last + 1)
            }
        }
        return TransformedText(highlighted, OffsetMapping.Identity)
    }
}

@Composable
private fun ReminderChip(reminders: List<TaskReminder>, onClick: () -> Unit) {
    val s = LocalStrings.current
    val has = reminders.isNotEmpty()
    Row(
        modifier = Modifier
            .heightIn(min = 40.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(if (has) AccentGreen.copy(alpha = 0.12f) else CyzerColors.GlassLayerFill)
            .border(1.dp, if (has) AccentGreen.copy(alpha = 0.55f) else CyzerColors.GlassLayerBorder, RoundedCornerShape(12.dp))
            .clickable(onClickLabel = s.reminderLabel) { onClick() }
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Outlined.NotificationsNone,
            contentDescription = null,
            tint = if (has) AccentGreen else TextDescription,
            modifier = Modifier.size(15.dp)
        )
        Spacer(modifier = Modifier.width(5.dp))
        Text(
            text = if (has) "${reminders.size}" else s.reminderLabel,
            style = NoirTypography.labelMedium,
            color = if (has) AccentGreen else CyzerColors.TextSecondary,
            maxLines = 1
        )
    }
}

@Composable
private fun ReminderSheetContent(
    task: TaskItem,
    s: AppStrings,
    notificationsEnabled: Boolean,
    onOpenNotificationSettings: () -> Unit,
    onAdd: (TaskReminder) -> Unit,
    onRemove: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    var hour by remember { mutableIntStateOf(9) }
    var minute by remember { mutableIntStateOf(0) }
    var customDate by remember { mutableStateOf(LocalDate.now()) }
    var error by remember { mutableStateOf<String?>(null) }
    val due = ReminderTimes.parseDueDate(task.dueDate)

    fun addRelative(days: Int, preset: ReminderPreset) {
        if (due == null) {
            error = s.reminderNoDue
            return
        }
        val epoch = ReminderTimes.triggerAt(task.dueDate, days, hour, minute)
        if (epoch == null || epoch <= System.currentTimeMillis()) {
            error = s.reminderPast
            return
        }
        onAdd(TaskReminder(triggerAt = epoch, preset = preset, daysBefore = days, hour = hour, minute = minute))
        error = null
    }

    fun addCustom() {
        val epoch = customDate.atTime(hour, minute).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        if (epoch <= System.currentTimeMillis()) {
            error = s.reminderPast
            return
        }
        onAdd(TaskReminder(triggerAt = epoch, preset = ReminderPreset.CUSTOM, daysBefore = null, hour = hour, minute = minute))
        error = null
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 8.dp)
            .navigationBarsPadding()
    ) {
        Text(s.reminderLabel, style = NoirTypography.headlineSmall, color = TextPrimary)
        Spacer(modifier = Modifier.height(4.dp))
        Text(task.text.ifBlank { s.editorTaskPlaceholder }, style = NoirTypography.bodyMedium, color = CyzerColors.TextSecondary)
        Spacer(modifier = Modifier.height(16.dp))

        if (!notificationsEnabled) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(CyzerColors.GlassLayerFill)
                    .padding(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = s.reminderNotificationsOff,
                    style = NoirTypography.labelSmall,
                    color = CyzerColors.TextSecondary,
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = onOpenNotificationSettings) {
                    Text(s.reminderOpenSettings, color = AccentGreen, style = NoirTypography.labelSmall)
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
        }

        Text(s.reminderTime, style = NoirTypography.labelSmall, color = TextDescription)
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedButton(
                onClick = {
                    TimePickerDialog(context, { _, h, m -> hour = h; minute = m }, hour, minute, true).show()
                },
                modifier = Modifier.height(42.dp)
            ) {
                Icon(Icons.Outlined.Schedule, contentDescription = null, tint = AccentGreen, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("%02d:%02d".format(hour, minute), color = TextPrimary)
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
        Text(s.reminderAdd, style = NoirTypography.labelSmall, color = TextDescription)
        Spacer(modifier = Modifier.height(4.dp))
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            listOf(
                s.reminderOnDue to 0,
                s.reminder1Day to 1,
                s.reminder3Days to 3,
                s.reminder1Week to 7,
            ).forEach { (label, days) ->
                AssistChip(
                    onClick = { addRelative(days, if (days == 0) ReminderPreset.ON_DUE else ReminderPreset.DAYS_BEFORE) },
                    enabled = due != null,
                    label = { Text(label, style = NoirTypography.labelSmall) },
                )
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedButton(
                onClick = {
                    DatePickerDialog(
                        context,
                        { _, y, m, d -> customDate = LocalDate.of(y, m + 1, d) },
                        customDate.year,
                        customDate.monthValue - 1,
                        customDate.dayOfMonth
                    ).show()
                },
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Outlined.CalendarToday, contentDescription = null, tint = AccentGreen, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(customDate.format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy")), color = TextPrimary)
            }
            Spacer(modifier = Modifier.width(8.dp))
            Button(
                onClick = { addCustom() },
                colors = ButtonDefaults.buttonColors(containerColor = AccentGreen, contentColor = Color.Black)
            ) {
                Text(s.reminderCustom, fontWeight = FontWeight.Bold, color = Color.Black)
            }
        }
        if (error != null) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(error!!, style = NoirTypography.labelSmall, color = SecureRed)
        }
        if (task.reminders.isNotEmpty()) {
            Spacer(modifier = Modifier.height(18.dp))
            Text(s.reminderLabel, style = NoirTypography.labelSmall, color = TextDescription)
            task.reminders.forEach { reminder ->
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Outlined.NotificationsActive, contentDescription = null, tint = AccentGreen, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(ReminderTimes.format(reminder.triggerAt), style = NoirTypography.bodyMedium, color = TextPrimary, modifier = Modifier.weight(1f))
                    IconButton(onClick = { onRemove(reminder.id) }, modifier = Modifier.size(40.dp)) {
                        Icon(Icons.Outlined.Close, contentDescription = s.reminderLabel, tint = TextDescription)
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        TextButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) {
            Text(s.toolClose, color = AccentGreen)
        }
        Spacer(modifier = Modifier.height(8.dp))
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
            .background(CyzerColors.GlassLayerFill)
            .border(1.dp, CyzerColors.GlassLayerBorder, RoundedCornerShape(12.dp))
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
        GlassDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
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
