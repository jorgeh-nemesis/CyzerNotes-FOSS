package com.cyzer.cyzernotes.ui.lock

import androidx.activity.compose.LocalActivity
import androidx.biometric.BiometricPrompt
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.fragment.app.FragmentActivity
import com.cyzer.cyzernotes.data.security.BiometricAuth
import com.cyzer.cyzernotes.ui.components.CyzerNotesWordmark
import com.cyzer.cyzernotes.ui.components.GlobeIcon
import com.cyzer.cyzernotes.ui.theme.CyzerColors
import com.cyzer.cyzernotes.ui.theme.GlassAlertDialog
import com.cyzer.cyzernotes.ui.theme.cyzerGlass
import com.cyzer.cyzernotes.ui.theme.cyzerLockAmbientBackground
import com.cyzer.cyzernotes.ui.theme.rememberGlassEnabled
import com.cyzer.cyzernotes.ui.theme.NoirTypography
import com.cyzer.cyzernotes.util.LocalStrings
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState

@Composable
fun LockScreen(
    viewModel: LockViewModel,
    onUnlocked: () -> Unit,
    onToggleLanguage: () -> Unit
) {
    val s = LocalStrings.current
    val activity = LocalActivity.current as? FragmentActivity
    val biometricEnabled = viewModel.isBiometricEnabled
    var pin by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var showForgotPinDialog by remember { mutableStateOf(false) }

    fun launchBiometric() {
        val host = activity ?: return
        BiometricAuth.prompt(
            activity = host,
            title = s.lockBiometricPromptTitle,
            subtitle = s.lockBiometricPromptSubtitle,
            negativeLabel = s.lockUsePin,
            onSuccess = onUnlocked,
            onError = { errorCode, message ->
                // Cancelling the prompt is not an error: the PIN field is the fallback.
                val dismissed = errorCode == BiometricPrompt.ERROR_NEGATIVE_BUTTON ||
                    errorCode == BiometricPrompt.ERROR_USER_CANCELED ||
                    errorCode == BiometricPrompt.ERROR_CANCELED
                if (!dismissed) {
                    errorMessage = message
                }
            }
        )
    }

    // Offer fingerprint automatically when the user has opted in.
    LaunchedEffect(Unit) {
        if (biometricEnabled && activity != null) {
            launchBiometric()
        }
    }

    val glassEnabled = rememberGlassEnabled()
    val lockHazeState = rememberHazeState()
    val cardShape = RoundedCornerShape(26.dp)
    val cardModifier = if (glassEnabled) {
        Modifier
            .clip(cardShape)
            .hazeEffect(
                state = lockHazeState,
                style = HazeStyle(
                    backgroundColor = CyzerColors.GlassSheetFillBlurred,
                    blurRadius = 32.dp,
                    tint = HazeTint(CyzerColors.Background.copy(alpha = 0.35f))
                )
            )
            .cyzerGlass(cardShape, Color.Transparent)
    } else {
        Modifier.cyzerGlass(cardShape, CyzerColors.GlassCardFill)
    }

    Box(modifier = Modifier.fillMaxSize()) {
            // Backdrop captured by Haze: obsidian canvas + soft signal blooms behind the card.
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .then(if (glassEnabled) Modifier.hazeSource(lockHazeState) else Modifier)
                    .cyzerLockAmbientBackground()
            )

            GlobeIcon(
                onClick = onToggleLanguage,
                color = CyzerColors.TextSecondary,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(8.dp)
                    .size(48.dp)
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .imePadding()
                    .padding(horizontal = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
              Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(cardModifier)
                    .padding(horizontal = 22.dp, vertical = 26.dp),
                horizontalAlignment = Alignment.CenterHorizontally
              ) {
                CyzerNotesWordmark(fontSize = 28.sp)
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = s.lockVaultTitle,
                    style = NoirTypography.bodyMedium,
                    color = CyzerColors.TextSecondary,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(32.dp))

                OutlinedTextField(
                    value = pin,
                    onValueChange = { value ->
                        if (value.length <= 6 && value.all { it.isDigit() }) {
                            pin = value
                            errorMessage = null
                        }
                    },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    modifier = Modifier.fillMaxWidth(),
                    textStyle = NoirTypography.bodyLarge.copy(
                        color = CyzerColors.TextPrimary,
                        textAlign = TextAlign.Center,
                        letterSpacing = 6.sp
                    ),
                    placeholder = {
                        Text(
                            s.lockPinPlaceholder,
                            style = NoirTypography.bodyMedium,
                            color = CyzerColors.TextMuted
                        )
                    },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = CyzerColors.Accent,
                        unfocusedBorderColor = CyzerColors.Outline,
                        focusedContainerColor = CyzerColors.SurfaceElevated,
                        unfocusedContainerColor = CyzerColors.SurfaceElevated,
                        cursorColor = CyzerColors.Accent,
                        focusedTextColor = CyzerColors.TextPrimary,
                        unfocusedTextColor = CyzerColors.TextPrimary
                    ),
                    shape = RoundedCornerShape(16.dp),
                    singleLine = true
                )

                AnimatedVisibility(
                    visible = errorMessage != null,
                    enter = fadeIn(),
                    exit = fadeOut()
                ) {
                    Column {
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = errorMessage.orEmpty(),
                            color = CyzerColors.Danger,
                            style = NoirTypography.bodySmall,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                Button(
                    onClick = {
                        val pinChars = pin.toCharArray()
                        if (viewModel.verifyPin(pinChars)) {
                            onUnlocked()
                        } else {
                            errorMessage = s.lockHashMismatch
                            pin = ""
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CyzerColors.Accent,
                        contentColor = Color.Black
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                ) {
                    Text(
                        s.lockAccessButton,
                        style = NoirTypography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                }

                TextButton(
                    onClick = { showForgotPinDialog = true },
                    modifier = Modifier.padding(top = 4.dp)
                ) {
                    Text(
                        text = s.lockForgotPin,
                        style = NoirTypography.labelMedium,
                        color = CyzerColors.TextSecondary
                    )
                }

                if (biometricEnabled) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(CircleShape)
                            .background(CyzerColors.SurfaceElevated)
                            .border(1.5.dp, CyzerColors.AccentBorder, CircleShape)
                            .clickable(
                                enabled = activity != null,
                                role = Role.Button,
                                onClick = { launchBiometric() }
                            )
                            .semantics { contentDescription = s.lockUseBiometric },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Fingerprint,
                            contentDescription = null,
                            tint = CyzerColors.Accent,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = s.lockUseBiometric,
                        style = NoirTypography.labelMedium,
                        color = CyzerColors.TextSecondary,
                        textAlign = TextAlign.Center
                    )
                }
              }
            }
    }

    if (showForgotPinDialog) {
        GlassAlertDialog(
            onDismissRequest = { showForgotPinDialog = false },
            title = {
                Text(
                    text = s.lockForgotPinTitle,
                    style = NoirTypography.headlineSmall,
                    color = CyzerColors.TextPrimary
                )
            },
            text = {
                Text(
                    text = s.lockForgotPinMessage,
                    style = NoirTypography.bodyMedium,
                    color = CyzerColors.TextSecondary
                )
            },
            confirmButton = {
                TextButton(onClick = { showForgotPinDialog = false }) {
                    Text(
                        text = s.lockForgotPinClose,
                        style = NoirTypography.labelMedium,
                        color = CyzerColors.Accent
                    )
                }
            },
            containerColor = CyzerColors.SurfaceElevated,
            shape = RoundedCornerShape(24.dp)
        )
    }
}
