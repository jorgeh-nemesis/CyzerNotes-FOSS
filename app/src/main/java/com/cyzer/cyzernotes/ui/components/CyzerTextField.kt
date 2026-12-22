package com.cyzer.cyzernotes.ui.components

import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.TextFieldValue
import com.cyzer.cyzernotes.ui.theme.AccentGreen
import com.cyzer.cyzernotes.ui.theme.TextDescription

/**
 * Shared editor text field. Uses TextFieldValue so selection and IME
 * composition survive external StateFlow updates and paste operations.
 */
@Composable
fun CyzerTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    textStyle: TextStyle,
    placeholder: String? = null,
    singleLine: Boolean = false,
) {
    var field by remember { mutableStateOf(TextFieldValue(value)) }
    LaunchedEffect(value) {
        if (field.text != value) field = field.copy(text = value, selection = TextRange(value.length))
    }
    BasicTextField(
        value = field,
        onValueChange = { next ->
            val normalized = next.copy(text = next.text.replace("\r\n", "\n").replace('\r', '\n'))
            field = normalized
            onValueChange(normalized.text)
        },
        modifier = modifier,
        textStyle = textStyle,
        cursorBrush = SolidColor(AccentGreen),
        singleLine = singleLine,
        decorationBox = { inner ->
            if (field.text.isEmpty() && placeholder != null) {
                Text(placeholder, style = textStyle, color = TextDescription)
            }
            inner()
        }
    )
}
