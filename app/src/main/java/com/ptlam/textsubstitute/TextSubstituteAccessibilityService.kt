package com.ptlam.textsubstitute

import android.accessibilityservice.AccessibilityService
import android.os.Bundle
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

class TextSubstituteAccessibilityService : AccessibilityService() {

    private var repository: SnippetRepository? = null
    private var triggerMap: Map<String, String> = emptyMap()
    private var lastTriggerLoad: Long = 0L

    private var isApplyingExpansion = false
    private var lastUndo: UndoState? = null

    data class UndoState(
        val nodeId: Int,
        val trigger: String,
        val expansion: String,
        val cursorAfterExpansion: Int
    )

    override fun onServiceConnected() {
        super.onServiceConnected()
        repository = SnippetRepository(this)
        refreshTriggers()
    }

    fun refreshTriggers() {
        triggerMap = repository?.getEnabledTriggerMap() ?: emptyMap()
        lastTriggerLoad = System.currentTimeMillis()
    }

    private fun maybeRefreshTriggers() {
        val updatedAt = getSharedPreferences("textsubstitute", MODE_PRIVATE)
            .getLong("triggers_updated", 0L)
        if (updatedAt > lastTriggerLoad) {
            refreshTriggers()
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null || isApplyingExpansion) return
        maybeRefreshTriggers()
        if (event.eventType != AccessibilityEvent.TYPE_VIEW_TEXT_CHANGED) return

        val source = event.source ?: return
        if (!source.isEditable) {
            source.recycle()
            return
        }

        try {
            if (event.addedCount == 1 && event.removedCount == 0) {
                handlePossibleExpansion(event, source)
            } else if (event.removedCount == 1 && event.addedCount == 0) {
                handlePossibleUndo(event, source)
            }
        } finally {
            source.recycle()
        }
    }

    private fun handlePossibleExpansion(event: AccessibilityEvent, node: AccessibilityNodeInfo) {
        val text = event.text.firstOrNull()?.toString() ?: return
        val fromIndex = event.fromIndex
        if (fromIndex < 0 || fromIndex >= text.length) return

        val addedChar = text[fromIndex]
        if (addedChar != ' ') return

        val textBeforeSpace = text.substring(0, fromIndex)
        val textAfterCursor = text.substring(fromIndex + 1)

        val trigger = findTriggerAtEnd(textBeforeSpace)
        if (trigger == null) return

        val expansion = triggerMap[trigger] ?: return
        val prefix = textBeforeSpace.substring(0, textBeforeSpace.length - trigger.length)
        val newText = prefix + expansion + textAfterCursor
        val cursorPos = prefix.length + expansion.length

        if (!setNodeText(node, newText, cursorPos)) return

        lastUndo = UndoState(
            nodeId = node.hashCode(),
            trigger = trigger,
            expansion = expansion,
            cursorAfterExpansion = cursorPos
        )
    }

    private fun handlePossibleUndo(event: AccessibilityEvent, node: AccessibilityNodeInfo) {
        val undo = lastUndo ?: return
        if (node.hashCode() != undo.nodeId) return

        val text = event.text.firstOrNull()?.toString() ?: return
        val fromIndex = event.fromIndex
        if (fromIndex < 0) return

        val removedIndex = fromIndex
        if (removedIndex != undo.cursorAfterExpansion - 1) return

        val expectedStart = undo.cursorAfterExpansion - undo.expansion.length
        if (expectedStart < 0 || expectedStart + undo.expansion.length > text.length) return

        val segment = text.substring(expectedStart, expectedStart + undo.expansion.length)
        if (segment != undo.expansion) return

        val restored = text.substring(0, expectedStart) +
            undo.trigger +
            text.substring(expectedStart + undo.expansion.length)

        if (setNodeText(node, restored, expectedStart + undo.trigger.length)) {
            lastUndo = null
        }
    }

    private fun findTriggerAtEnd(textBeforeSpace: String): String? {
        if (textBeforeSpace.isEmpty()) return null

        var match: String? = null
        for (trigger in triggerMap.keys) {
            if (textBeforeSpace.endsWith(trigger)) {
                val start = textBeforeSpace.length - trigger.length
                if (isWordBoundary(textBeforeSpace, start)) {
                    if (match == null || trigger.length > match.length) {
                        match = trigger
                    }
                }
            }
        }
        return match
    }

    private fun isWordBoundary(text: String, startIndex: Int): Boolean {
        if (startIndex == 0) return true
        val prev = text[startIndex - 1]
        return prev.isWhitespace() || !prev.isLetterOrDigit()
    }

    private fun setNodeText(
        node: AccessibilityNodeInfo,
        text: String,
        cursorPos: Int
    ): Boolean {
        isApplyingExpansion = true
        try {
            val args = Bundle()
            args.putCharSequence(
                AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE,
                text
            )
            val setOk = node.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
            if (!setOk) return false

            val selectionArgs = Bundle()
            selectionArgs.putInt(
                AccessibilityNodeInfo.ACTION_ARGUMENT_SELECTION_START_INT,
                cursorPos
            )
            selectionArgs.putInt(
                AccessibilityNodeInfo.ACTION_ARGUMENT_SELECTION_END_INT,
                cursorPos
            )
            node.performAction(AccessibilityNodeInfo.ACTION_SET_SELECTION, selectionArgs)
            return true
        } finally {
            isApplyingExpansion = false
        }
    }

    override fun onInterrupt() {
        // No-op
    }
}
