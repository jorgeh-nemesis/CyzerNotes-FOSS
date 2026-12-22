package com.cyzer.cyzernotes.ui.components

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.text.TextStyle
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CyzerTextFieldTest {
    @get:Rule val composeRule = createComposeRule()

    @Test fun appendsAfterPastedText() {
        var value by mutableStateOf("")
        composeRule.setContent {
            CyzerTextField(
                value = value,
                onValueChange = { value = it },
                modifier = Modifier.testTag("field"),
                textStyle = TextStyle(),
            )
        }
        composeRule.onNodeWithTag("field").performTextReplacement("Frase.")
        composeRule.onNodeWithTag("field").performTextInput(" Depois")
        assertEquals("Frase. Depois", value)
    }
}
