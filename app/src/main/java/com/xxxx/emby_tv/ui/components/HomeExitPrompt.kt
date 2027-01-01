package com.xxxx.emby_tv.ui.components

import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Text
import com.xxxx.emby_tv.R

/**
 * One center press on the focused exit choice runs it. Key-up and repeats do not.
 * Stacking focusable() under clickable() ate that first press on some boxes.
 */
object ExitKey {
    fun activates(type: KeyEventType, key: Key, repeat: Boolean = false): Boolean {
        if (repeat || type != KeyEventType.KeyDown) return false
        return key == Key.DirectionCenter || key == Key.Enter || key == Key.NumPadEnter
    }
}

/**
 * Compose 1.10 `FocusRequester.requestFocus()` returns Unit. A call that does
 * not throw is not proof that focus moved. Retry until [held] says the button
 * actually has focus.
 */
suspend fun requestFocusUntilHeld(
    requester: FocusRequester,
    held: () -> Boolean,
    attempts: Int = 12,
): Boolean {
    repeat(attempts) {
        if (held()) return true
        try {
            requester.requestFocus()
        } catch (_: Exception) {
        }
        withFrameNanos { }
        if (held()) return true
    }
    return held()
}

/**
 * Home-only confirmation before leaving the app. Continue watching dismisses
 * the prompt. Exit finishes the activity. Detail and library do not use this.
 * The prompt is its own window, so Left and Right cannot move the poster row.
 */
@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun HomeExitPrompt(onContinue: () -> Unit) {
    val context = LocalContext.current
    val continueFocus = remember { FocusRequester() }
    val exitFocus = remember { FocusRequester() }
    var slot by remember { mutableIntStateOf(0) }
    var continueHeld by remember { mutableStateOf(false) }
    val slide by animateDpAsState(
        targetValue = if (slot == 0) 0.dp else SLOT_WIDTH + SLOT_GAP,
        animationSpec = tween(durationMillis = 180),
        label = "exit-selection",
    )
    Dialog(
        onDismissRequest = onContinue,
        properties = DialogProperties(
            dismissOnBackPress = false,
            dismissOnClickOutside = false,
            usePlatformDefaultWidth = false,
        ),
    ) {
        BackHandler(onBack = onContinue)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.38f))
                .onPreviewKeyEvent { event ->
                    val direction = event.key == Key.DirectionUp || event.key == Key.DirectionDown
                    direction
                },
            contentAlignment = Alignment.Center,
        ) {
            Column(
                modifier = Modifier
                    .background(Color(0xFF1C1C1C).copy(alpha = 0.88f), RoundedCornerShape(24.dp))
                    .padding(horizontal = 28.dp, vertical = 22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(22.dp),
            ) {
                Text(
                    text = stringResource(R.string.exit_app_title),
                    color = Color.White,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Medium,
                )
                Box {
                    Box(
                        modifier = Modifier
                            .offset(x = slide)
                            .width(SLOT_WIDTH)
                            .height(SLOT_HEIGHT)
                            .background(Color.White, RoundedCornerShape(50)),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(SLOT_GAP)) {
                        ExitChoice(
                            label = stringResource(R.string.continue_watching),
                            selected = slot == 0,
                            requester = continueFocus,
                            other = exitFocus,
                            otherIsRight = true,
                            onFocus = {
                                slot = 0
                                continueHeld = true
                            },
                            onClick = onContinue,
                        )
                        ExitChoice(
                            label = stringResource(R.string.exit_app),
                            selected = slot == 1,
                            requester = exitFocus,
                            other = continueFocus,
                            otherIsRight = false,
                            onFocus = { slot = 1 },
                            onClick = { (context as? Activity)?.finish() },
                        )
                    }
                }
            }
        }
        LaunchedEffect(Unit) {
            try {
                continueFocus.requestFocus()
            } catch (_: Exception) {
            }
            requestFocusUntilHeld(continueFocus, held = { continueHeld })
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun ExitChoice(
    label: String,
    selected: Boolean,
    requester: FocusRequester,
    other: FocusRequester,
    otherIsRight: Boolean,
    onFocus: () -> Unit,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .width(SLOT_WIDTH)
            .height(SLOT_HEIGHT)
            .focusRequester(requester)
            .focusProperties {
                up = FocusRequester.Cancel
                down = FocusRequester.Cancel
                if (otherIsRight) {
                    left = FocusRequester.Cancel
                    right = other
                } else {
                    left = other
                    right = FocusRequester.Cancel
                }
            }
            .onFocusChanged { if (it.isFocused) onFocus() }
            .onPreviewKeyEvent { event ->
                val confirm = event.key == Key.DirectionCenter ||
                    event.key == Key.Enter ||
                    event.key == Key.NumPadEnter
                if (!confirm) return@onPreviewKeyEvent false
                if (ExitKey.activates(event.type, event.key, event.nativeKeyEvent.repeatCount > 0)) {
                    onClick()
                }
                true
            }
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = if (selected) Color(0xFF161616) else Color.White,
            fontSize = 16.sp,
            fontWeight = FontWeight.Medium,
        )
    }
}

private val SLOT_WIDTH = 148.dp
private val SLOT_HEIGHT = 44.dp
private val SLOT_GAP = 12.dp
