package com.alphaxk.bot

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.os.Bundle
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

class MyAccessibilityService : AccessibilityService() {
    companion object {
        var instance: MyAccessibilityService? = null
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}
    override fun onInterrupt() {}

    // 1. حقن لمسة حقيقية على الشاشة بالإحداثيات (X, Y)
    fun injectTap(x: Float, y: Float, durationMs: Long = 80L): Boolean {
        val path = Path().apply { moveTo(x, y) }
        val stroke = GestureDescription.StrokeDescription(path, 0, durationMs)
        val gesture = GestureDescription.Builder().addStroke(stroke).build()
        return dispatchGesture(gesture, null, null)
    }

    // 2. حقن سحب/تمرير (Swipe) على الشاشة
    fun injectSwipe(startX: Float, startY: Float, endX: Float, endY: Float, durationMs: Long = 300L): Boolean {
        val path = Path().apply {
            moveTo(startX, startY)
            lineTo(endX, endY)
        }
        val stroke = GestureDescription.StrokeDescription(path, 0, durationMs)
        val gesture = GestureDescription.Builder().addStroke(stroke).build()
        return dispatchGesture(gesture, null, null)
    }

    // 3. الكتابة داخل أي حقل نصي نشط
    fun typeText(text: String): Boolean {
        val rootNode = rootInActiveWindow ?: return false
        val focusedNode = rootNode.findFocus(AccessibilityNodeInfo.FOCUS_INPUT) ?: return false
        val arguments = Bundle().apply {
            putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text)
        }
        return focusedNode.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, arguments)
    }

    // 4. قراءة كل النصوص الظاهرة على الشاشة بذكاء
    fun readScreen(): String {
        val rootNode = rootInActiveWindow ?: return "الشاشة غير متاحة حالياً."
        val stringBuilder = StringBuilder()
        extractText(rootNode, stringBuilder)
        val result = stringBuilder.toString().trim()
        return if (result.isEmpty()) "لا يوجد نص مقروء على الشاشة." else result.take(600)
    }

    private fun extractText(node: AccessibilityNodeInfo?, builder: StringBuilder) {
        if (node == null) return
        if (!node.text.isNullOrBlank()) {
            builder.append(node.text).append("، ")
        } else if (!node.contentDescription.isNullOrBlank()) {
            builder.append(node.contentDescription).append("، ")
        }
        for (i in 0 until node.childCount) {
            extractText(node.getChild(i), builder)
        }
    }

    // 5. البحث عن نص والضغط عليه
    fun findAndClickText(targetText: String): Boolean {
        val rootNode = rootInActiveWindow ?: return false
        val nodes = rootNode.findAccessibilityNodeInfosByText(targetText)
        for (node in nodes) {
            var clickableNode: AccessibilityNodeInfo? = node
            while (clickableNode != null) {
                if (clickableNode.isClickable) {
                    return clickableNode.performAction(AccessibilityNodeInfo.ACTION_CLICK)
                }
                clickableNode = clickableNode.parent
            }
        }
        return false
    }

    // 6. إرسال رسالة في تطبيقات المحادثة
    fun sendMessageInChat(contactName: String, message: String): Boolean {
        val rootNode = rootInActiveWindow ?: return false
        val searchNodes = rootNode.findAccessibilityNodeInfosByViewId("com.whatsapp:id/search_src_text")
        val genericSearch = rootNode.findAccessibilityNodeInfosByText("Search")
        val arabicSearch = rootNode.findAccessibilityNodeInfosByText("بحث")

        val inputNode = searchNodes.firstOrNull() ?: genericSearch.firstOrNull() ?: arabicSearch.firstOrNull()
        if (inputNode != null) {
            val args = Bundle().apply {
                putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, contactName)
            }
            inputNode.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
        }

        Thread.sleep(1000)
        findAndClickText(contactName)

        Thread.sleep(1000)
        val rootNode2 = rootInActiveWindow ?: return false
        val msgInput = rootNode2.findAccessibilityNodeInfosByViewId("com.whatsapp:id/entry").firstOrNull()
            ?: rootNode2.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)

        if (msgInput != null) {
            val args = Bundle().apply {
                putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, message)
            }
            msgInput.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)

            Thread.sleep(500)
            val sendBtn = rootNode2.findAccessibilityNodeInfosByViewId("com.whatsapp:id/send").firstOrNull()
            if (sendBtn != null) {
                sendBtn.performAction(AccessibilityNodeInfo.ACTION_CLICK)
            } else {
                findAndClickText("Send") || findAndClickText("إرسال")
            }
            return true
        }
        return false
    }

    fun pressBack() { performGlobalAction(GLOBAL_ACTION_BACK) }
    fun pressHome() { performGlobalAction(GLOBAL_ACTION_HOME) }
}
