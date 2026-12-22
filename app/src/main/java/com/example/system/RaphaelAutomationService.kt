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
    private const val DEFAULT_TTL_MS = 18_000L

    @Volatile
    private var armedUntilMs: Long = 0L

    @Volatile
    private var armedAttempts: Int = 0

    @Volatile
    private var returnToAppAfterSend: Boolean = true

    @Volatile
    private var targetLabel: String = ""

    @Volatile
    private var messagePreview: String = ""

    fun arm(
        ttlMs: Long = DEFAULT_TTL_MS,
        returnToRaphael: Boolean = true,
        target: String = "",
        message: String = ""
    ) {
        armedUntilMs = System.currentTimeMillis() + ttlMs
        armedAttempts = 0
        returnToAppAfterSend = returnToRaphael
        targetLabel = target.trim()
        messagePreview = message.trim()
    }

    fun disarm() {
        armedUntilMs = 0L
        armedAttempts = 0
    }

    fun isArmed(): Boolean = System.currentTimeMillis() < armedUntilMs

    fun shouldReturnToRaphael(): Boolean = returnToAppAfterSend

    fun currentTarget(): String = targetLabel

    fun currentPreview(): String = messagePreview

    fun registerClickAttempt(): Boolean {
        if (!isArmed()) return false
        armedAttempts++
        if (armedAttempts > 7) {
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
 * Retries reliably for slower 32-bit devices, disarms immediately after clicking, notifies the
 * user via [RaphaelMessageNotifier], and returns smoothly to RAPHAEL.
 */
class RaphaelAutomationService : AccessibilityService() {

    private val handler = Handler(Looper.getMainLooper())
    private var pendingClickRunnable: Runnable? = null
    private var activeRetryCount = 0
    private var queueRetryCount = 0
    private var pendingQueueRunnable: Runnable? = null

    override fun onServiceConnected() {
        super.onServiceConnected()
        RaphaelUiAutomationEngine.attachService(this)
    }

    fun triggerPendingQueueNow() {
        queueRetryCount = 0
        pendingQueueRunnable?.let { handler.removeCallbacks(it) }
        val r = Runnable { processNextQueuedUiStep() }
        pendingQueueRunnable = r
        handler.postDelayed(r, 320L)
    }

    private fun processNextQueuedUiStep() {
        val step = RaphaelUiAutomationEngine.peekNext() ?: return
        val root = rootInActiveWindow
        if (root == null) {
            if (queueRetryCount < 5 && RaphaelUiAutomationEngine.isArmed()) {
                queueRetryCount++
                val r = Runnable { processNextQueuedUiStep() }
                pendingQueueRunnable = r
                handler.postDelayed(r, 450L)
            } else {
                RaphaelUiAutomationEngine.disarm("Nenhuma janela acessível para executar a ação.")
            }
            return
        }
        val pkg = root.packageName?.toString().orEmpty()
        if (pkg == packageName) {
            // Wait until the target external app moves to foreground
            if (queueRetryCount < 8 && RaphaelUiAutomationEngine.isArmed()) {
                queueRetryCount++
                val r = Runnable { processNextQueuedUiStep() }
                pendingQueueRunnable = r
                handler.postDelayed(r, 480L)
            }
            return
        }
        if (RaphaelUiAutomationEngine.isPackageBlocked(pkg)) {
            RaphaelUiAutomationEngine.disarm("Por segurança, o Raphael não manipula ecrãs protegidos ($pkg).")
            return
        }
        if (!RaphaelUiAutomationEngine.matchesTargetPackage(pkg) && queueRetryCount < 6) {
            queueRetryCount++
            val r = Runnable { processNextQueuedUiStep() }
            pendingQueueRunnable = r
            handler.postDelayed(r, 480L)
            return
        }
        if (step is UiActionStep.WaitMs) {
            RaphaelUiAutomationEngine.popNext()
            queueRetryCount = 0
            val r = Runnable { processNextQueuedUiStep() }
            pendingQueueRunnable = r
            handler.postDelayed(r, step.millis.coerceIn(200L, 4000L))
            return
        }

        val (ok, detail) = RaphaelUiAutomationEngine.executeSingleStepOnRoot(this, root, pkg, step)
        if (ok) {
            RaphaelUiAutomationEngine.popNext()
            queueRetryCount = 0
            val hasMore = RaphaelUiAutomationEngine.peekNext() != null
            if (hasMore) {
                val r = Runnable { processNextQueuedUiStep() }
                pendingQueueRunnable = r
                handler.postDelayed(r, 420L)
            } else {
                RaphaelUiAutomationEngine.emitReport(
                    UiAutomationReport(true, "Automação concluída", detail, packageName = pkg)
                )
            }
        } else if (queueRetryCount < 4 && RaphaelUiAutomationEngine.isArmed()) {
            queueRetryCount++
            val r = Runnable { processNextQueuedUiStep() }
            pendingQueueRunnable = r
            handler.postDelayed(r, 500L)
        } else {
            RaphaelUiAutomationEngine.disarm(detail)
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        val pkg = event.packageName?.toString().orEmpty()

        // 1. Run explicit user-armed generic UI steps first if armed
        if (RaphaelUiAutomationEngine.isArmed() && pkg != packageName) {
            pendingQueueRunnable?.let { handler.removeCallbacks(it) }
            val r = Runnable { processNextQueuedUiStep() }
            pendingQueueRunnable = r
            handler.postDelayed(r, 340L)
        }

        // 2. Existing fast WhatsApp auto-send path
        if (!WhatsAppAutoSendState.isArmed()) return
        if (pkg != "com.whatsapp" && pkg != "com.whatsapp.w4b") return

        // Reset burst retry schedule cleanly so WhatsApp finishes rendering the chat & Send icon.
        pendingClickRunnable?.let { handler.removeCallbacks(it) }
        activeRetryCount = 0
        scheduleTryClick(pkg, 380L)
    }

    private fun scheduleTryClick(pkg: String, delayMs: Long) {
        val runnable = Runnable { tryClickWhatsAppSend(pkg) }
        pendingClickRunnable = runnable
        handler.postDelayed(runnable, delayMs)
    }

    private fun tryClickWhatsAppSend(pkg: String) {
        if (!WhatsAppAutoSendState.isArmed()) return
        val root = rootInActiveWindow ?: run {
            if (activeRetryCount < 6) {
                activeRetryCount++
                scheduleTryClick(pkg, 420L)
            }
            return
        }

        val sendNode = findSendButton(root, pkg)
        val hasText = hasPrefilledText(root, pkg)
        if (sendNode == null || !hasText) {
            if (activeRetryCount < 6 && WhatsAppAutoSendState.isArmed()) {
                activeRetryCount++
                scheduleTryClick(pkg, 450L)
            }
            return
        }
        if (!WhatsAppAutoSendState.registerClickAttempt()) return

        val target = WhatsAppAutoSendState.currentTarget().ifBlank { "WhatsApp" }
        val preview = WhatsAppAutoSendState.currentPreview()
        val clicked = clickNodeOrParent(sendNode)
        if (clicked) {
            WhatsAppAutoSendState.disarm()
            pendingClickRunnable?.let { handler.removeCallbacks(it) }
            RaphaelMessageNotifier.notifyMessageStatus(
                context = applicationContext,
                channel = if (pkg == "com.whatsapp.w4b") "WhatsApp Business" else "WhatsApp",
                recipient = target,
                preview = preview,
                success = true,
                speakConfirmation = true
            )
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
                }, 520L)
            }
        } else if (activeRetryCount < 6 && WhatsAppAutoSendState.isArmed()) {
            activeRetryCount++
            scheduleTryClick(pkg, 420L)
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
        val isSendDesc = desc == "enviar" ||
            desc == "send" ||
            desc == "enviar mensagem" ||
            desc == "send message"
        if (node.isVisibleToUser && node.isEnabled && isSendDesc) {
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
        var sawEntryField = false
        for (viewId in entryIds) {
            val matches = runCatching { root.findAccessibilityNodeInfosByViewId(viewId) }.getOrNull().orEmpty()
            for (node in matches) {
                sawEntryField = true
                val text = node.text?.toString()?.trim().orEmpty()
                if (text.isNotEmpty()) return true
            }
        }
        // Only treat missing IDs as ready; if we DO see an empty entry box, keep waiting/retrying!
        return !sawEntryField
    }

    private fun clickNodeOrParent(node: AccessibilityNodeInfo): Boolean {
        var current: AccessibilityNodeInfo? = node
        var depth = 0
        while (current != null && depth < 5) {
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
        pendingQueueRunnable?.let { handler.removeCallbacks(it) }
    }

    override fun onDestroy() {
        RaphaelUiAutomationEngine.detachService(this)
        pendingClickRunnable?.let { handler.removeCallbacks(it) }
        pendingQueueRunnable?.let { handler.removeCallbacks(it) }
        super.onDestroy()
    }
}
