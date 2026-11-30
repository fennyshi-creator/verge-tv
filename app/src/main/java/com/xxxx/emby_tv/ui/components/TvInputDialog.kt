package com.xxxx.emby_tv.ui.components

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.tv.material3.*

import androidx.compose.ui.res.stringResource
import com.xxxx.emby_tv.R

/**
 * TV输入对话框组件 - 对应Flutter中的tv_input_dialog.dart
 * Dart转换Kotlin说明：
 * 1. 使用Jetpack Compose的@Composable函数替代Flutter的Widget
 * 2. 使用androidx.tv.material3组件替代Flutter的Material组件，避免与标准Material组件冲突
 * 3. 使用State和MutableState替代Dart中的State类
 */
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import com.xxxx.emby_tv.ui.SearchKeyboard
import com.xxxx.emby_tv.ui.connect.SearchConfirm

@Composable
private fun darkConfirmColors() = ButtonDefaults.colors(
    focusedContainerColor = Color(SearchConfirm.background),
    focusedContentColor = Color(SearchConfirm.text),
    containerColor = Color(SearchConfirm.background),
    contentColor = Color(SearchConfirm.text),
)

@Composable
fun TvInputDialog(
    title: String,
    initialValue: String = "",
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    isNumber: Boolean = false,
    darkConfirm: Boolean = false,
    showImeOnLaunch: Boolean = true,
) {
    var inputText by remember { mutableStateOf(initialValue) }
    var fieldFocusable by remember { mutableStateOf(showImeOnLaunch) }
    val fieldFocus = remember { FocusRequester() }
    val dismissFocus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current

    LaunchedEffect(showImeOnLaunch) {
        if (showImeOnLaunch) return@LaunchedEffect
        keyboard?.hide()
        runCatching { dismissFocus.requestFocus() }
        fieldFocusable = true
        runCatching { dismissFocus.requestFocus() }
        keyboard?.hide()
    }

    val fieldModifier = if (showImeOnLaunch) {
        Modifier
    } else {
        Modifier
            .focusRequester(fieldFocus)
            .focusProperties { canFocus = fieldFocusable }
            .onFocusChanged { state ->
                if (SearchKeyboard.visible(state.isFocused)) keyboard?.show() else keyboard?.hide()
            }
    }
    val buttonToField = if (showImeOnLaunch) {
        Modifier
    } else {
        Modifier.focusProperties { up = fieldFocus }
    }
    val dismissModifier = buttonToField.then(
        if (showImeOnLaunch) Modifier else Modifier.focusRequester(dismissFocus),
    )

    AlertDialog(
        modifier = modifier,
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.onSurface,

        title = {
            Text(text = title, )
        },
        text = {
            OutlinedTextField(
                value = inputText,
                onValueChange = { inputText = if (isNumber) it.filter { c -> c.isDigit() } else it },
                modifier = fieldModifier,
                label = { Text(stringResource(R.string.input_label)) },
                keyboardOptions = KeyboardOptions(
                    imeAction = ImeAction.Done,
                    keyboardType = if (isNumber) KeyboardType.Number else KeyboardType.Text
                ),
                keyboardActions = KeyboardActions(
                    onDone = {
                        onConfirm(inputText)
                        onDismiss()
                    }
                ),
                singleLine = true
            )
        },
        confirmButton = {
            Button(
                onClick = {
                    onConfirm(inputText)
                    onDismiss()
                },
                modifier = buttonToField,
                colors = if (darkConfirm) darkConfirmColors() else ButtonDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.secondary,
                    focusedContentColor = MaterialTheme.colorScheme.onSecondary,
                    containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.5f),
                    contentColor = MaterialTheme.colorScheme.onSurface
                ),
            ) {
                Text(stringResource(R.string.confirm))
            }
        },
        dismissButton = {
            Button(
                onClick = onDismiss,
                modifier = dismissModifier,
                colors = if (darkConfirm) darkConfirmColors() else ButtonDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.secondary,
                    focusedContentColor = MaterialTheme.colorScheme.onSecondary,
                    containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.5f),
                    contentColor = MaterialTheme.colorScheme.onSurface
                ),
            ) {
                Text(stringResource(R.string.cancel))
            }
        }
    )
}