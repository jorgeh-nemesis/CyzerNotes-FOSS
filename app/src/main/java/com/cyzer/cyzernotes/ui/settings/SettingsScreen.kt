package com.cyzer.cyzernotes.ui.settings

import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.viewmodel.compose.viewModel
import com.cyzer.cyzernotes.data.security.BiometricAuth
import com.cyzer.cyzernotes.ui.theme.*
import com.cyzer.cyzernotes.util.LocalStrings
import com.cyzer.cyzernotes.viewmodel.SettingsViewModel
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(onBack: () -> Unit, viewModel: SettingsViewModel = viewModel()) {
    val s = LocalStrings.current
    val context = LocalContext.current
    val activity = LocalActivity.current as? FragmentActivity
    val biometricAvailable = remember { BiometricAuth.canAuthenticate(context) }
    val lockEnabled by viewModel.lockEnabled.collectAsState()
    val pinSet by viewModel.pinSet.collectAsState()
    val biometricEnabled by viewModel.biometricEnabled.collectAsState()

    var showPinDialog by remember { mutableStateOf(false) }
    var showDisablePinDialog by remember { mutableStateOf(false) }
    var showBackupPassphraseDialog by remember { mutableStateOf<BackupMode?>(null) }

    var tempUri by remember { mutableStateOf<android.net.Uri?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
        if (uri != null) {
            tempUri = uri
            showBackupPassphraseDialog = BackupMode.EXPORT
        }
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            tempUri = uri
            showBackupPassphraseDialog = BackupMode.IMPORT
        }
    }

    val glassEnabled = rememberGlassEnabled()
    val hazeState = rememberHazeState()
    // Separate state for the cards: they frost the soft ambient blooms painted behind
    // the screen so they read as frosted glass rather than flat plastic sheen.
    val cardHazeState = rememberHazeState()

    Scaffold(
        containerColor = Color.Transparent,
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
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = s.settingsBack, tint = AccentGreen)
                }
                Spacer(modifier = Modifier.weight(1f))
                Text(s.settingsTitle, style = NoirTypography.headlineSmall, color = CyzerColors.TextPrimary)
            }
        }
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize()) {
            // Backdrop captured by the cards' Haze: obsidian canvas + soft signal blooms.
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .then(if (glassEnabled) Modifier.hazeSource(cardHazeState) else Modifier)
                    .cyzerLockAmbientBackground()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .then(if (glassEnabled) Modifier.hazeSource(hazeState) else Modifier)
            ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                // Cards scroll under the frosted top bar; the inset keeps the first
                // group clear of it at rest.
                .padding(top = padding.calculateTopPadding() + 24.dp)
                .navigationBarsPadding()
                .padding(start = 16.dp, end = 16.dp, bottom = 16.dp)
        ) {

            SettingsGroup(hazeState = cardHazeState) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Text(s.settingsSetPin, style = NoirTypography.bodyLarge, color = TextPrimary)
                    Spacer(modifier = Modifier.weight(1f))
                    Switch(
                        checked = lockEnabled,
                        onCheckedChange = { checked ->
                            if (checked) {
                                showPinDialog = true
                            } else {
                                showDisablePinDialog = true
                            }
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = AccentGreen,
                            checkedTrackColor = AccentGreen.copy(alpha = 0.3f),
                            uncheckedThumbColor = TextPrimary,
                            uncheckedTrackColor = CyzerColors.SurfaceHighlight
                        )
                    )
                }
                if (lockEnabled && pinSet) {
                    Spacer(modifier = Modifier.height(4.dp))
                    TextButton(
                        onClick = { showPinDialog = true },
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Text(s.settingsUpdatePin, color = CyzerColors.Accent, style = NoirTypography.labelMedium)
                    }
                }
                if (lockEnabled) {
                    Spacer(modifier = Modifier.height(8.dp))
                    HorizontalDivider(color = DialogBorder, thickness = 0.5.dp)
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(s.settingsBiometricUnlock, style = NoirTypography.bodyLarge, color = TextPrimary)
                            if (!biometricAvailable) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    s.settingsBiometricUnavailable,
                                    style = NoirTypography.bodyLarge.copy(fontSize = 12.sp),
                                    color = TextDescription
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Switch(
                            checked = biometricEnabled,
                            enabled = biometricAvailable && activity != null,
                            onCheckedChange = { checked ->
                                if (checked) {
                                    activity?.let { host ->
                                        // Only persist the flag after a real authentication.
                                        BiometricAuth.prompt(
                                            activity = host,
                                            title = s.lockBiometricPromptTitle,
                                            subtitle = s.lockBiometricPromptSubtitle,
                                            negativeLabel = s.lockUsePin,
                                            onSuccess = { viewModel.setBiometricEnabled(true) },
                                            onError = { _, _ -> }
                                        )
                                    }
                                } else {
                                    viewModel.setBiometricEnabled(false)
                                }
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = AccentGreen,
                                checkedTrackColor = AccentGreen.copy(alpha = 0.3f),
                                uncheckedThumbColor = TextPrimary,
                                uncheckedTrackColor = CyzerColors.SurfaceHighlight
                            )
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            Text(s.settingsBackupTitle, style = NoirTypography.labelMedium, color = CyzerColors.TextSecondary, fontWeight = FontWeight.SemiBold)
            Spacer(modifier = Modifier.height(8.dp))
            SettingsGroup(hazeState = cardHazeState, contentPadding = 0.dp) {
                SettingsActionRow(
                    icon = Icons.Outlined.CloudUpload,
                    title = s.settingsExportBackup,
                    subtitle = s.settingsBackupPassphraseHint,
                    onClick = { exportLauncher.launch("cyzernotes_backup.enc") }
                )
                HorizontalDivider(color = DialogBorder, thickness = 0.5.dp)
                SettingsActionRow(
                    icon = Icons.Outlined.CloudDownload,
                    title = s.settingsImportBackup,
                    subtitle = s.settingsBackupRestored,
                    onClick = { importLauncher.launch(arrayOf("application/octet-stream")) }
                )
            }
        }
        }
        }
    }

    if (showPinDialog) {
        PinDialog(
            title = s.pinInsertTitle,
            onConfirm = { pin ->
                viewModel.setLock(true, pin, onDone = {
                    scope.launch { snackbarHostState.showSnackbar(s.settingsPinSet) }
                })
                showPinDialog = false
            },
            onDismiss = { showPinDialog = false },
            warning = s.settingsPinWarning,
            confirmLabel = s.iUnderstand
        )
    }

    if (showDisablePinDialog) {
        PinDialog(
            title = s.settingsDisablePinTitle,
            onConfirm = { pin ->
                viewModel.disableLock(pin, onDone = { ok ->
                    scope.launch {
                        snackbarHostState.showSnackbar(
                            if (ok) s.settingsPinRemoved else s.lockHashMismatch
                        )
                    }
                })
                showDisablePinDialog = false
            },
            onDismiss = { showDisablePinDialog = false }
        )
    }

    if (showBackupPassphraseDialog != null) {
        val mode = showBackupPassphraseDialog!!
        PassphraseDialog(
            mode = mode,
            onConfirm = { passphrase ->
                val uri = tempUri ?: return@PassphraseDialog
                if (mode == BackupMode.EXPORT) {
                    viewModel.exportBackup(uri, passphrase) { ok ->
                        scope.launch {
                            snackbarHostState.showSnackbar(
                                if (ok) s.settingsBackupExported else s.settingsExportFailed
                            )
                        }
                    }
                } else {
                    viewModel.importBackup(uri, passphrase,
                        onSuccess = {
                            scope.launch { snackbarHostState.showSnackbar(s.settingsBackupRestored) }
                        },
                        onError = { err ->
                            val msg = if (err == "wrong") s.wrongPassphrase else err
                            scope.launch { snackbarHostState.showSnackbar(msg) }
                        }
                    )
                }
                showBackupPassphraseDialog = null
            },
            onDismiss = { showBackupPassphraseDialog = null }
        )
    }
}

@Composable
private fun SettingsGroup(
    hazeState: HazeState,
    contentPadding: androidx.compose.ui.unit.Dp = 16.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    val glassEnabled = rememberGlassEnabled()
    val shape = RoundedCornerShape(18.dp)
    val cardModifier = if (glassEnabled) {
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .hazeEffect(
                state = hazeState,
                style = HazeStyle(
                    backgroundColor = CyzerColors.GlassCardFill,
                    blurRadius = 20.dp,
                    tint = HazeTint(CyzerColors.Background.copy(alpha = 0.35f))
                )
            )
            .cyzerGlass(shape, Color.Transparent)
    } else {
        Modifier
            .fillMaxWidth()
            .cyzerGlass(shape, CyzerColors.GlassCardFill)
    }
    Column(
        modifier = cardModifier.padding(contentPadding)
    ) {
        content()
    }
}

@Composable
private fun SettingsActionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = AccentGreen, modifier = Modifier.size(22.dp))
        Spacer(modifier = Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = NoirTypography.bodyMedium, color = CyzerColors.TextPrimary, fontWeight = FontWeight.SemiBold)
            Spacer(modifier = Modifier.height(2.dp))
            Text(subtitle, style = NoirTypography.bodySmall, color = CyzerColors.TextMuted, maxLines = 2)
        }
        Spacer(modifier = Modifier.width(8.dp))
        Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = null, tint = CyzerColors.TextMuted)
    }
}

enum class BackupMode { EXPORT, IMPORT }

@Composable
fun PinDialog(
    title: String,
    warning: String? = null,
    confirmLabel: String? = null,
    onConfirm: (CharArray) -> Unit,
    onDismiss: () -> Unit
) {
    val s = LocalStrings.current
    var pin by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf("") }
    var step by remember { mutableIntStateOf(0) }
    var understood by remember { mutableStateOf(false) }

    // Defense-in-depth: clear the in-memory PIN state as soon as the dialog goes away.
    DisposableEffect(Unit) {
        onDispose { pin = ""; confirmPin = "" }
    }

    GlassAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (step == 0) title else s.pinConfirmTitle, style = NoirTypography.headlineSmall, color = CyzerColors.TextPrimary) },
        text = {
            Column {
                if (warning != null && step == 0) {
                    Text(warning, style = NoirTypography.bodySmall, color = CyzerColors.TextSecondary)
                    Spacer(modifier = Modifier.height(16.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(
                            checked = understood,
                            onCheckedChange = { understood = it },
                            colors = CheckboxDefaults.colors(checkedColor = AccentGreen, uncheckedColor = TextPrimary)
                        )
                        Text(
                            text = confirmLabel ?: "I UNDERSTAND",
                            style = NoirTypography.bodySmall,
                            color = TextPrimary,
                            modifier = Modifier.clickable { understood = !understood }
                        )
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                }

                TextField(
                    value = if (step == 0) pin else confirmPin,
                    onValueChange = { if (it.length <= 6 && it.all { ch -> ch.isDigit() }) { if (step == 0) pin = it else confirmPin = it } },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    textStyle = NoirTypography.bodyLarge.copy(color = TextPrimary),
                    placeholder = { Text(s.lockPinPlaceholder, style = NoirTypography.bodyLarge, color = TextDescription) },
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = CyzerColors.Surface,
                        unfocusedContainerColor = CyzerColors.Surface,
                        disabledContainerColor = CyzerColors.Surface,
                        focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent,
                        cursorColor = CyzerColors.Accent
                    ),
                    shape = RoundedCornerShape(12.dp),
                    singleLine = true,
                    enabled = warning == null || understood || step == 1
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (step == 0) {
                        if (pin.length >= 4) step = 1
                    } else {
                        if (pin == confirmPin) {
                            val chars = pin.toCharArray()
                            pin = ""
                            confirmPin = ""
                            onConfirm(chars)
                        } else {
                            step = 0
                            pin = ""
                            confirmPin = ""
                        }
                    }
                },
                enabled = (step == 0 && pin.length >= 4 && (warning == null || understood)) || (step == 1 && confirmPin.length >= 4)
            ) {
                Text(if (step == 0) s.next else s.save, color = CyzerColors.Accent, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(s.groupCancel, color = CyzerColors.TextSecondary) }
        },
        containerColor = CyzerColors.SurfaceElevated,
        shape = RoundedCornerShape(24.dp)
    )
}

@Composable
fun PassphraseDialog(
    mode: BackupMode,
    onConfirm: (CharArray) -> Unit,
    onDismiss: () -> Unit
) {
    val s = LocalStrings.current
    var pass by remember { mutableStateOf("") }
    var confirmPass by remember { mutableStateOf("") }

    // Defense-in-depth: clear the in-memory passphrase state as soon as the dialog goes away.
    DisposableEffect(Unit) {
        onDispose { pass = ""; confirmPass = "" }
    }

    GlassAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(s.settingsBackupPassphraseTitle, style = NoirTypography.headlineSmall, color = CyzerColors.TextPrimary) },
        text = {
            Column {
                if (mode == BackupMode.EXPORT) {
                    Text(s.settingsBackupPassphraseHint, style = NoirTypography.bodySmall, color = CyzerColors.TextSecondary)
                    Spacer(modifier = Modifier.height(16.dp))
                }

                TextField(
                    value = pass,
                    onValueChange = { pass = it },
                    visualTransformation = PasswordVisualTransformation(),
                    textStyle = NoirTypography.bodyLarge.copy(color = TextPrimary),
                    placeholder = { Text(s.passphrase, style = NoirTypography.bodyMedium, color = CyzerColors.TextMuted) },
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = CyzerColors.Surface,
                        unfocusedContainerColor = CyzerColors.Surface,
                        disabledContainerColor = CyzerColors.Surface,
                        focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent,
                        cursorColor = CyzerColors.Accent
                    ),
                    shape = RoundedCornerShape(12.dp),
                    singleLine = true
                )

                if (mode == BackupMode.EXPORT) {
                    Spacer(modifier = Modifier.height(8.dp))
                    TextField(
                        value = confirmPass,
                        onValueChange = { confirmPass = it },
                        visualTransformation = PasswordVisualTransformation(),
                        textStyle = NoirTypography.bodyLarge.copy(color = TextPrimary),
                        placeholder = { Text(s.settingsBackupPassphraseConfirm, style = NoirTypography.bodyLarge, color = TextDescription) },
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = CyzerColors.Surface,
                            unfocusedContainerColor = CyzerColors.Surface,
                            disabledContainerColor = CyzerColors.Surface,
                            focusedIndicatorColor = Color.Transparent,
                            unfocusedIndicatorColor = Color.Transparent,
                            cursorColor = AccentGreen
                        ),
                        shape = RoundedCornerShape(12.dp),
                        singleLine = true
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val chars = pass.toCharArray()
                    pass = ""
                    confirmPass = ""
                    onConfirm(chars)
                },
                enabled = pass.isNotEmpty() && (mode == BackupMode.IMPORT || pass == confirmPass)
            ) {
                Text(if (mode == BackupMode.EXPORT) s.export else s.import_, color = CyzerColors.Accent, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(s.groupCancel, color = CyzerColors.TextSecondary) }
        },
        containerColor = CyzerColors.SurfaceElevated,
        shape = RoundedCornerShape(24.dp)
    )
}
