package com.jodmdia.numberfillin.common

import android.content.Context
import android.view.accessibility.AccessibilityManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode

/** True while an accessibility service runs: TalkBack, Switch Access, Voice Access. */
@Composable
fun rememberAccessibilityOn(): State<Boolean> {
    val context = LocalContext.current
    val inspection = LocalInspectionMode.current
    val state = remember { mutableStateOf(false) }
    if (inspection) return state
    DisposableEffect(context) {
        val manager = context.getSystemService(Context.ACCESSIBILITY_SERVICE) as AccessibilityManager
        state.value = manager.isEnabled
        val listener = AccessibilityManager.AccessibilityStateChangeListener { state.value = it }
        manager.addAccessibilityStateChangeListener(listener)
        onDispose { manager.removeAccessibilityStateChangeListener(listener) }
    }
    return state
}
