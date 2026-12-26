package com.cyzer.cyzernotes.ui.trash

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.cyzer.cyzernotes.data.model.formatTimestamp
import com.cyzer.cyzernotes.ui.theme.*
import com.cyzer.cyzernotes.util.LocalStrings
import com.cyzer.cyzernotes.viewmodel.TrashViewModel

@Composable
fun TrashScreen(onBack: () -> Unit, viewModel: TrashViewModel = viewModel()) {
    val s = LocalStrings.current
    val trashedNotes by viewModel.trashedNotes.collectAsState()
    var showEmptyConfirm by remember { mutableStateOf(false) }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = Color.Transparent
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = s.groupBack, tint = AccentGreen)
                }
                Spacer(modifier = Modifier.weight(1f))
                Text(s.trashTitle, style = NoirTypography.headlineSmall, color = CyzerColors.TextPrimary)
            }
            
            Spacer(modifier = Modifier.height(16.dp))
            
            if (trashedNotes.isNotEmpty()) {
                Button(
                    onClick = { showEmptyConfirm = true },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CyzerColors.Danger.copy(alpha = 0.14f),
                        contentColor = CyzerColors.Danger
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Text(s.trashEmptyButton, style = NoirTypography.labelMedium, fontWeight = FontWeight.Bold)
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
            
            if (trashedNotes.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(s.trashEmpty, style = NoirTypography.headlineSmall, color = CyzerColors.TextPrimary, fontWeight = FontWeight.Bold)
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(s.trashEmptyHint, style = NoirTypography.bodyMedium, color = CyzerColors.TextMuted, textAlign = TextAlign.Center)
                    }
                }
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(trashedNotes, key = { it.id }) { note ->
                        val trashShape = RoundedCornerShape(16.dp)
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .cyzerGlass(trashShape, CyzerColors.GlassCardFill),
                            shape = trashShape,
                            colors = CardDefaults.cardColors(containerColor = Color.Transparent),
                            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(note.title, style = NoirTypography.bodyMedium, color = CyzerColors.TextPrimary, fontWeight = FontWeight.SemiBold)
                                    Text(
                                        "${s.trashTitle}: ${note.deletedAt?.let { formatTimestamp(it) } ?: ""}",
                                        style = NoirTypography.labelSmall.copy(fontSize = 10.sp),
                                        color = CyzerColors.TextMuted
                                    )
                                }
                                IconButton(
                                    onClick = { viewModel.restoreNote(note.id) },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(
                                        Icons.Outlined.Restore,
                                        contentDescription = s.restoreNote,
                                        tint = AccentGreen
                                    )
                                }
                                IconButton(
                                    onClick = { viewModel.deleteForever(note.id) },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(
                                        Icons.Outlined.Delete,
                                        contentDescription = s.deleteForever,
                                        tint = SecureRed
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showEmptyConfirm) {
        GlassAlertDialog(
            onDismissRequest = { showEmptyConfirm = false },
            title = { Text(s.trashEmptyConfirmTitle, style = NoirTypography.headlineSmall, color = CyzerColors.TextPrimary) },
            text = { Text(s.trashEmptyConfirmText, style = NoirTypography.bodyMedium, color = CyzerColors.TextSecondary) },
            confirmButton = {
                TextButton(onClick = { viewModel.emptyTrash(); showEmptyConfirm = false }) {
                    Text(s.trashEmptyConfirmButton, color = CyzerColors.Danger, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showEmptyConfirm = false }) {
                    Text(s.groupCancel, color = CyzerColors.TextSecondary)
                }
            },
            containerColor = CyzerColors.SurfaceElevated,
            shape = RoundedCornerShape(24.dp)
        )
    }
}
