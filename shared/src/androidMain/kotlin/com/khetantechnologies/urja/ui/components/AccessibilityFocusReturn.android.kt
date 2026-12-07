package com.khetantechnologies.urja.ui.components

import android.content.Context
import android.view.View
import android.view.accessibility.AccessibilityManager
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityNodeProvider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.SemanticsNode

@Composable
actual fun rememberAccessibilityFocusReturn(): AccessibilityFocusReturn {
    val view = LocalView.current
    return remember(view) { TalkBackFocusReturn(view) }
}

/**
 * Compose gives each semantics node a virtual view id on the Compose host view. On open we ask
 * the host's node provider which node holds accessibility focus; on close we ask it to put
 * accessibility focus back on that id. Both return at once unless a touch-exploration screen
 * reader (TalkBack) is running, so other users never pay for the tree walk.
 */
private class TalkBackFocusReturn(private val view: View) : AccessibilityFocusReturn {
    private var openerId: Int? = null

    private val provider: AccessibilityNodeProvider?
        get() = view.accessibilityNodeProvider

    private val screenReaderOn: Boolean
        get() = (view.context.getSystemService(Context.ACCESSIBILITY_SERVICE) as? AccessibilityManager)
            ?.isTouchExplorationEnabled == true

    override fun capture() {
        openerId = null
        if (!screenReaderOn) return
        val provider = provider ?: return
        val root = (view as? RootForTest)?.semanticsOwner?.unmergedRootSemanticsNode ?: return
        openerId = findFocused(root, provider)
    }

    override fun restore() {
        val id = openerId ?: return
        openerId = null
        provider?.performAction(id, AccessibilityNodeInfo.ACTION_ACCESSIBILITY_FOCUS, null)
    }

    private fun findFocused(node: SemanticsNode, provider: AccessibilityNodeProvider): Int? {
        for (child in node.children) {
            val info = provider.createAccessibilityNodeInfo(child.id)
            if (info?.isAccessibilityFocused == true) return child.id
            findFocused(child, provider)?.let { return it }
        }
        return null
    }
}
