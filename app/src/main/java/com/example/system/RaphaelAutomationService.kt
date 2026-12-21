package com.example.system

import android.accessibilityservice.AccessibilityService
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.text.TextUtils
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.example.MainActivity
import java.util.Locale

/**
 * Coordinates opt-in, time-bounded WhatsApp auto-send actions requested explicitly by the user.
 * Never clicks anything unless [arm] was called by RAPHAEL within the last [TTL_MS] milliseconds.
 */
object WhatsAppAutoSendState {
    private const val DEFAULT_TTL_MS = 14_000L

    @Volatile
    private var armedUntilMs: Long = 0L

    @Volatile
    private var armedAttempts: Int = 0

    @Volatile
    private var returnToAppAfterSend: Boolean = true

    fun arm(ttlMs: Long = DEFAULT_TTL_MS, returnToRaphael: Boolean = true) {
        armedUntilMs = System.currentTimeMillis() + ttlMs
        armedAttempts = 0
        returnToAppAfterSend = returnToRaphael
    }

    fun disarm() {
        armedUntilMs = 0L
        armedAttempts = 0
    }

    fun isArmed(): Boolean = System.currentTimeMillis() < armedUntilMs

    fun shouldReturnToRaphael(): Boolean = returnToAppAfterSend

    fun registerClickAttempt(): Boolean {
        if (!isArmed()) return false
        armedAttempts++
        if (armedAttempts > 2) {
            disarm()
            return false
        }
        return true
    }

    fun isServiceEnabled(context: Context): Boolean {
        val enabled = Settings.Secure.getString(
            context.contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: return false
        val expected = ComponentName(context, RaphaelAutomationService::class.java)
        val splitter = TextUtils.SimpleStringSplitter(':')
        splitter.setString(enabled)
        while (splitter.hasNext()) {
            val componentName = ComponentName.unflattenFromString(splitter.next())
            if (componentName != null && componentName == expected) {
                return true
            }
        }
        return false
    }

    fun openAccessibilitySettings(context: Context) {
        val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }
}

/**
 * Opt-in AccessibilityService that clicks WhatsApp's Send button ONLY when explicitly armed
 * by a RAPHAEL command (e.g. "manda mensagem no WhatsApp para João dizendo...").
 * Immediately disarms after clicking and returns smoothly to RAPHAEL.
 */
class RaphaelAutomationService : AccessibilityService() {

    private val handler = Handler(Looper.getMainLooper())
    private var pendingClickRunnable: Runnable? = null

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null || !WhatsAppAutoSendState.isArmed()) return
        val pkg = event.packageName?.toString().orEmpty()
        if (pkg != "com.whatsapp" && pkg != "com.whatsapp.w4b") return

        // Debounce slightly so WhatsApp finishes populating the prefilled message text.
        pendingClickRunnable?.let { handler.removeCallbacks(it) }
        val runnable = Runnable { tryClickWhatsAppSend(pkg) }
        pendingClickRunnable = runnable
        handler.postDelayed(runnable, 320L)
    }

    private fun tryClickWhatsAppSend(pkg: String) {
        if (!WhatsAppAutoSendState.isArmed()) return
        val root = rootInActiveWindow ?: return

        val sendNode = findSendButton(root, pkg) ?: return
        if (!hasPrefilledText(root, pkg)) return
        if (!WhatsAppAutoSendState.registerClickAttempt()) return

        val clicked = clickNodeOrParent(sendNode)
        if (clicked) {
            WhatsAppAutoSendState.disarm()
            if (WhatsAppAutoSendState.shouldReturnToRaphael()) {
                handler.postDelayed({
                    runCatching {
                        val backIntent = Intent(this, MainActivity::class.java).apply {
                            addFlags(
                                Intent.FLAG_ACTIVITY_NEW_TASK or
                                    Intent.FLAG_ACTIVITY_SINGLE_TOP or
                                    Intent.FLAG_ACTIVITY_REORDER_TO_FRONT
                            )
                        }
                        startActivity(backIntent)
                    }.onFailure {
                        performGlobalAction(GLOBAL_ACTION_BACK)
                    }
                }, 480L)
            }
        }
    }

    private fun findSendButton(root: AccessibilityNodeInfo, pkg: String): AccessibilityNodeInfo? {
        val candidateIds = listOf(
            "$pkg:id/send",
            "com.whatsapp:id/send",
            "com.whatsapp.w4b:id/send"
        )
        for (viewId in candidateIds) {
            val matches = runCatching { root.findAccessibilityNodeInfosByViewId(viewId) }.getOrNull().orEmpty()
            val clickable = matches.firstOrNull { it.isVisibleToUser && it.isEnabled }
            if (clickable != null) return clickable
        }
        return findBySendContentDescription(root)
    }

    private fun findBySendContentDescription(node: AccessibilityNodeInfo?): AccessibilityNodeInfo? {
        if (node == null) return null
        val desc = node.contentDescription?.toString()?.trim()?.lowercase(Locale.ROOT).orEmpty()
        if (node.isVisibleToUser && node.isEnabled && (desc == "enviar" || desc == "send")) {
            return node
        }
        for (i in 0 until node.childCount) {
            val found = findBySendContentDescription(node.getChild(i))
            if (found != null) return found
        }
        return null
    }

    private fun hasPrefilledText(root: AccessibilityNodeInfo, pkg: String): Boolean {
        val entryIds = listOf(
            "$pkg:id/entry",
            "com.whatsapp:id/entry",
            "com.whatsapp.w4b:id/entry"
        )
        for (viewId in entryIds) {
            val matches = runCatching { root.findAccessibilityNodeInfosByViewId(viewId) }.getOrNull().orEmpty()
            for (node in matches) {
                val text = node.text?.toString()?.trim().orEmpty()
                if (text.isNotEmpty()) return true
            }
        }
        // Fallback: if WhatsApp changed view IDs, still allow send button click when armed.
        return true
    }

    private fun clickNodeOrParent(node: AccessibilityNodeInfo): Boolean {
        var current: AccessibilityNodeInfo? = node
        var depth = 0
        while (current != null && depth < 4) {
            if (current.isClickable && current.performAction(AccessibilityNodeInfo.ACTION_CLICK)) {
                return true
            }
            current = current.parent
            depth++
        }
        return node.performAction(AccessibilityNodeInfo.ACTION_CLICK)
    }

    override fun onInterrupt() {
        pendingClickRunnable?.let { handler.removeCallbacks(it) }
    }

    override fun onDestroy() {
        pendingClickRunnable?.let { handler.removeCallbacks(it) }
        super.onDestroy()
    }
}
