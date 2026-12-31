package com.xxxx.emby_tv.ui.components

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
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Text
import com.xxxx.emby_tv.R

/**
 * Confirms clearing one continue-watching record. Cancel takes the first
 * focus. The white pill shows which side OK will run. Back cancels.
 */
@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun ResumeDeletePrompt(
    name: String,
    busy: Boolean,
    onCancel: () -> Unit,
    onConfirm: () -> Unit,
) {
    val cancelFocus = remember { FocusRequester() }
    val confirmFocus = remember { FocusRequester() }
    var slot by remember { mutableIntStateOf(0) }
    var cancelHeld by remember { mutableStateOf(false) }
    val slide by animateDpAsState(
        targetValue = if (slot == 0) 0.dp else SLOT_WIDTH + SLOT_GAP,
        animationSpec = tween(durationMillis = 180),
        label = "resume-delete-selection",
    )
    Dialog(
        onDismissRequest = { if (!busy) onCancel() },
        properties = DialogProperties(
            dismissOnBackPress = false,
            dismissOnClickOutside = false,
            usePlatformDefaultWidth = false,
        ),
    ) {
    BackHandler {
        if (!busy) onCancel()
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.38f))
            .onPreviewKeyEvent { event ->
                event.key == Key.DirectionUp || event.key == Key.DirectionDown
            },
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .background(Color(0xFF1C1C1C).copy(alpha = 0.88f), RoundedCornerShape(24.dp))
                .padding(horizontal = 28.dp, vertical = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                text = stringResource(R.string.resume_delete_title),
                color = Color.White,
                fontSize = 22.sp,
                fontWeight = FontWeight.Medium,
            )
            if (name.isNotBlank()) {
                Text(
                    text = name,
                    color = Color.White.copy(alpha = 0.62f),
                    fontSize = 15.sp,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.width(360.dp),
                )
            }
            Box(Modifier.padding(top = 6.dp)) {
                Box(
                    modifier = Modifier
                        .offset(x = slide)
                        .width(SLOT_WIDTH)
                        .height(SLOT_HEIGHT)
                        .background(Color.White, RoundedCornerShape(50)),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(SLOT_GAP)) {
                    ResumeChoice(
                        label = stringResource(R.string.resume_delete_cancel),
                        selected = slot == 0,
                        requester = cancelFocus,
                        other = confirmFocus,
                        otherIsRight = true,
                        enabled = !busy,
                        onFocus = {
                            slot = 0
                            cancelHeld = true
                        },
                        onClick = onCancel,
                    )
                    ResumeChoice(
                        label = stringResource(R.string.resume_delete_confirm),
                        selected = slot == 1,
                        requester = confirmFocus,
                        other = cancelFocus,
                        otherIsRight = false,
                        enabled = !busy,
                        onFocus = { slot = 1 },
                        onClick = onConfirm,
                    )
                }
            }
        }
    }
    LaunchedEffect(Unit) {
        requestFocusUntilHeld(cancelFocus, held = { cancelHeld })
    }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun ResumeChoice(
    label: String,
    selected: Boolean,
    requester: FocusRequester,
    other: FocusRequester,
    otherIsRight: Boolean,
    enabled: Boolean,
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
                if (enabled && ExitKey.activates(event.type, event.key, event.nativeKeyEvent.repeatCount > 0)) {
                    onClick()
                }
                true
            }
            .clickable(enabled = enabled, onClick = onClick),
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
