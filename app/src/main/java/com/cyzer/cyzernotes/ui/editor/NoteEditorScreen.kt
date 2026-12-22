package com.cyzer.cyzernotes.ui.editor

import android.Manifest
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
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
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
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
import com.cyzer.cyzernotes.util.*
import com.cyzer.cyzernotes.viewmodel.EditorViewModel
import com.cyzer.cyzernotes.viewmodel.SaveState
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

    LaunchedEffect(noteId) {
        if (noteId != null) viewModel.loadNote(noteId) else viewModel.startNew(folderId)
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
                .padding(padding)
                .imePadding()
                .padding(16.dp)
                .verticalScroll(rememberScrollState())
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
                    text = plainText,
                    onTextChange = { viewModel.plainText.value = it },
                    s = s,
                    onExportError = { scope.launch { snackbarHostState.showSnackbar(s.toolExportFailed) } },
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

    if (showExactPrompt) {
        AlertDialog(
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
            ModalBottomSheet(
                onDismissRequest = { showReminderSheet = false },
                containerColor = CyzerColors.SurfaceElevated,
                contentColor = TextPrimary,
            ) {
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

@Composable
private fun PlainNoteEditor(
    text: String,
    onTextChange: (String) -> Unit,
    s: AppStrings,
    onExportError: () -> Unit,
) {
    val context = LocalContext.current
    val focusRequester = remember { FocusRequester() }
    var value by remember { mutableStateOf(TextFieldValue(text)) }
    var findOpen by remember { mutableStateOf(false) }
    var findQuery by remember { mutableStateOf("") }
    var replaceQuery by remember { mutableStateOf("") }
    var matchCase by remember { mutableStateOf(false) }
    var matchIndex by remember { mutableIntStateOf(0) }
    var previewOpen by remember { mutableStateOf(false) }
    var showMore by remember { mutableStateOf(false) }

    LaunchedEffect(text) {
        if (value.text != text) value = value.copy(text = text, selection = TextRange(text.length))
    }

    val matches = remember(value.text, findQuery, matchCase) {
        PlainTextTools.findMatches(value.text, findQuery, matchCase)
    }

    fun apply(edit: TextEdit) {
        value = TextFieldValue(edit.text, TextRange(edit.selectionStart, edit.selectionEnd))
        onTextChange(edit.text)
        focusRequester.requestFocus()
    }

    fun selStart() = value.selection.min
    fun selEnd() = value.selection.max

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/markdown")
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { it.write(value.text) }
            }.onFailure { onExportError() }
        }
    }

    fun goToMatch(delta: Int) {
        if (matches.isEmpty()) return
        matchIndex = ((matchIndex + delta) % matches.size + matches.size) % matches.size
        val range = matches[matchIndex]
        value = value.copy(selection = TextRange(range.first, range.last + 1))
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        TextToolsBar(
            s = s,
            apply = ::apply,
            value = value,
            findOpen = findOpen,
            onFindOpen = { findOpen = true },
            onPreview = { previewOpen = true },
            onExport = {
                val name = (value.text.lineSequence().firstOrNull().orEmpty().ifBlank { "cyzer-note" })
                    .replace(Regex("[^a-zA-Z0-9-_ ]"), "")
                    .trim()
                    .ifBlank { "cyzer-note" }
                exportLauncher.launch("$name.md")
            },
            showMore = showMore,
            onMoreChange = { showMore = it },
        )

        if (findOpen) {
            FindReplacePanel(
                s = s,
                query = findQuery,
                replace = replaceQuery,
                matchCase = matchCase,
                matchCount = matches.size,
                onQueryChange = { findQuery = it; matchIndex = 0 },
                onReplaceChange = { replaceQuery = it },
                onMatchCaseChange = { matchCase = it; matchIndex = 0 },
                onPrevious = { goToMatch(-1) },
                onNext = { goToMatch(1) },
                onReplaceAll = {
                    if (findQuery.isNotEmpty()) {
                        val next = PlainTextTools.replaceAll(value.text, findQuery, replaceQuery, matchCase)
                        value = TextFieldValue(next, TextRange(next.length))
                        onTextChange(next)
                    }
                },
                onClose = { findOpen = false },
            )
            Spacer(modifier = Modifier.height(8.dp))
        }

        BasicTextField(
            value = value,
            onValueChange = { next ->
                val normalized = next.copy(text = next.text.replace("\r\n", "\n").replace('\r', '\n'))
                val auto = PlainTextTools.autoContinueList(value.text, normalized.text)
                val resolved = if (auto != null) TextFieldValue(auto.text, TextRange(auto.selectionStart, auto.selectionEnd)) else normalized
                value = resolved
                onTextChange(resolved.text)
            },
            modifier = Modifier
                .fillMaxWidth()
                .focusRequester(focusRequester),
            textStyle = NoirTypography.bodyLarge.copy(color = TextPrimary, lineHeight = 24.sp),
            cursorBrush = SolidColor(AccentGreen),
            visualTransformation = if (findQuery.isBlank()) VisualTransformation.None else MatchHighlightTransformation(findQuery, matchCase),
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

    if (previewOpen) {
        AlertDialog(
            onDismissRequest = { previewOpen = false },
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
                TextButton(onClick = { previewOpen = false }) { Text(s.toolClose, color = AccentGreen) }
            },
            containerColor = CyzerColors.SurfaceElevated,
            shape = RoundedCornerShape(24.dp)
        )
    }
}

@Composable
private fun TextToolsBar(
    s: AppStrings,
    apply: (TextEdit) -> Unit,
    value: TextFieldValue,
    findOpen: Boolean,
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
            .horizontalScroll(rememberScrollState())
            .padding(bottom = 4.dp),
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
        ToolButton(Icons.Outlined.Search, s.toolFindReplace) { onFindOpen() }
        Box {
            ToolButton(Icons.Outlined.MoreVert, s.toolMore) { onMoreChange(true) }
            DropdownMenu(
                expanded = showMore,
                onDismissRequest = { onMoreChange(false) },
                modifier = Modifier.background(CyzerColors.SurfaceElevated)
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
private fun ToolButton(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit) {
    IconButton(onClick = onClick, modifier = Modifier.size(42.dp)) {
        Icon(icon, contentDescription = label, tint = TextPrimary, modifier = Modifier.size(20.dp))
    }
}

@Composable
private fun FindReplacePanel(
    s: AppStrings,
    query: String,
    replace: String,
    matchCase: Boolean,
    matchCount: Int,
    onQueryChange: (String) -> Unit,
    onReplaceChange: (String) -> Unit,
    onMatchCaseChange: (Boolean) -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onReplaceAll: () -> Unit,
    onClose: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(CyzerColors.SurfaceElevated)
            .border(1.dp, CyzerColors.Outline, RoundedCornerShape(14.dp))
            .padding(10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = query,
                onValueChange = onQueryChange,
                modifier = Modifier.weight(1f),
                singleLine = true,
                label = { Text(s.toolFind) },
                textStyle = NoirTypography.bodyMedium,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = AccentGreen,
                    unfocusedBorderColor = CyzerColors.Outline,
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary,
                    focusedLabelColor = AccentGreen,
                    unfocusedLabelColor = TextDescription,
                )
            )
            IconButton(onClick = onClose) {
                Icon(Icons.Outlined.Close, contentDescription = s.toolClose, tint = TextDescription)
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        OutlinedTextField(
            value = replace,
            onValueChange = onReplaceChange,
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            label = { Text(s.toolReplace) },
            textStyle = NoirTypography.bodyMedium,
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = AccentGreen,
                unfocusedBorderColor = CyzerColors.Outline,
                focusedTextColor = TextPrimary,
                unfocusedTextColor = TextPrimary,
                focusedLabelColor = AccentGreen,
                unfocusedLabelColor = TextDescription,
            )
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = if (query.isBlank()) "" else "$matchCount",
                style = NoirTypography.labelSmall,
                color = TextDescription,
                modifier = Modifier.weight(1f)
            )
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .toggleable(value = matchCase, onValueChange = onMatchCaseChange)
                    .padding(horizontal = 6.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Checkbox(
                    checked = matchCase,
                    onCheckedChange = null,
                    colors = CheckboxDefaults.colors(checkedColor = AccentGreen, uncheckedColor = TextDescription)
                )
                Text(s.toolMatchCase, style = NoirTypography.labelSmall, color = TextDescription)
            }
            IconButton(onClick = onPrevious, enabled = matchCount > 0) {
                Icon(Icons.Outlined.KeyboardArrowUp, contentDescription = s.toolPrevious, tint = if (matchCount > 0) AccentGreen else TextDescription)
            }
            IconButton(onClick = onNext, enabled = matchCount > 0) {
                Icon(Icons.Outlined.KeyboardArrowDown, contentDescription = s.toolNext, tint = if (matchCount > 0) AccentGreen else TextDescription)
            }
            TextButton(onClick = onReplaceAll, enabled = query.isNotEmpty()) {
                Text(s.toolReplaceAll, color = AccentGreen, style = NoirTypography.labelSmall)
            }
        }
    }
}

private class MatchHighlightTransformation(
    private val query: String,
    private val matchCase: Boolean,
) : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val ranges = PlainTextTools.findMatches(text.text, query, matchCase)
        if (ranges.isEmpty()) return TransformedText(text, OffsetMapping.Identity)
        val highlighted = buildAnnotatedString {
            append(text)
            ranges.forEach { range ->
                addStyle(SpanStyle(background = AccentGreen.copy(alpha = 0.20f)), range.first, range.last + 1)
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
            .background(if (has) AccentGreen.copy(alpha = 0.12f) else CyzerColors.SurfaceElevated)
            .border(1.dp, if (has) AccentGreen.copy(alpha = 0.55f) else CyzerColors.Outline, RoundedCornerShape(12.dp))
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
                    .background(CyzerColors.SurfaceElevated)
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
