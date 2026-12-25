package com.example.system

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.os.Bundle
import android.view.accessibility.AccessibilityNodeInfo
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import java.lang.ref.WeakReference
import java.text.Normalizer
import java.util.ArrayDeque
import java.util.Locale

sealed interface UiActionStep {
    data class ClickLabel(val label: String) : UiActionStep
    data class InputText(val content: String, val targetHint: String = "") : UiActionStep
    data class Scroll(val forward: Boolean = true) : UiActionStep
    data object GoBack : UiActionStep
    data class WaitMs(val millis: Long) : UiActionStep
}

data class UiAutomationReport(
    val success: Boolean,
    val title: String,
    val message: String,
    val packageName: String = "",
    val timestampMs: Long = System.currentTimeMillis()
)

data class ScreenUiSnapshot(
    val available: Boolean,
    val packageName: String,
    val clickableLabels: List<String>,
    val editableHints: List<String>,
    val readableSummary: String
)

/**
 * Opt-in, user-initiated, time-bounded Accessibility UI automation queue.
 * Operates strictly within standard Android Accessibility APIs (no root, no API hooks,
 * no sandbox bypass). Always skips password fields and blocks sensitive system packages
 * (permission controllers, package installers, system UI, settings, Play Store billing).
 */
object RaphaelUiAutomationEngine {
    private const val DEFAULT_TTL_MS = 22_000L

    private val BLOCKED_PACKAGES = setOf(
        "com.android.packageinstaller",
        "com.google.android.packageinstaller",
        "com.google.android.permissioncontroller",
        "com.android.permissioncontroller",
        "com.android.systemui",
        "com.android.keyguard",
        "com.android.settings",
        "com.android.vending"
    )

    private val _reports = MutableSharedFlow<UiAutomationReport>(extraBufferCapacity = 16)
    val reports: SharedFlow<UiAutomationReport> = _reports.asSharedFlow()

    private val queueLock = Any()
    private val pendingSteps = ArrayDeque<UiActionStep>()
    @Volatile
    private var armedUntilMs: Long = 0L
    @Volatile
    private var targetPackageHint: String = ""
    @Volatile
    private var serviceRef: WeakReference<RaphaelAutomationService>? = null

    fun attachService(service: RaphaelAutomationService) {
        serviceRef = WeakReference(service)
    }

    fun detachService(service: RaphaelAutomationService) {
        if (serviceRef?.get() === service) {
            serviceRef = null
        }
    }

    fun isServiceEnabled(context: Context): Boolean = WhatsAppAutoSendState.isServiceEnabled(context)

    fun isConnected(): Boolean = serviceRef?.get() != null

    fun isPackageBlocked(pkg: String): Boolean {
        val lower = pkg.lowercase(Locale.ROOT)
        if (lower in BLOCKED_PACKAGES) return true
        return lower.contains("bank") ||
            lower.contains("banco") ||
            lower.contains("payment") ||
            lower.contains("wallet") ||
            lower.contains("authenticator")
    }

    fun isArmed(): Boolean = synchronized(queueLock) {
        pendingSteps.isNotEmpty() && System.currentTimeMillis() < armedUntilMs
    }

    fun armSteps(
        steps: List<UiActionStep>,
        targetPackage: String = "",
        ttlMs: Long = DEFAULT_TTL_MS
    ): Boolean {
        if (steps.isEmpty()) return false
        synchronized(queueLock) {
            pendingSteps.clear()
            steps.take(6).forEach { pendingSteps.addLast(it) }
            targetPackageHint = targetPackage.lowercase(Locale.ROOT)
            armedUntilMs = System.currentTimeMillis() + ttlMs
        }
        serviceRef?.get()?.triggerPendingQueueNow()
        return true
    }

    fun peekNext(): UiActionStep? = synchronized(queueLock) {
        if (System.currentTimeMillis() >= armedUntilMs) {
            pendingSteps.clear()
            return null
        }
        pendingSteps.peekFirst()
    }

    fun popNext(): UiActionStep? = synchronized(queueLock) {
        pendingSteps.pollFirst()
    }

    fun disarm(reason: String? = null) {
        synchronized(queueLock) {
            pendingSteps.clear()
            armedUntilMs = 0L
            targetPackageHint = ""
        }
        if (!reason.isNullOrBlank()) {
            emitReport(UiAutomationReport(false, "Automação interrompida", reason))
        }
    }

    fun matchesTargetPackage(pkg: String): Boolean {
        val hint = targetPackageHint
        if (hint.isBlank()) return true
        val lower = pkg.lowercase(Locale.ROOT)
        return lower.contains(hint)
    }

    fun emitReport(report: UiAutomationReport) {
        _reports.tryEmit(report)
    }

    fun inspectActiveScreen(): ScreenUiSnapshot {
        val service = serviceRef?.get() ?: return ScreenUiSnapshot(
            available = false,
            packageName = "",
            clickableLabels = emptyList(),
            editableHints = emptyList(),
            readableSummary = "Serviço de Acessibilidade desligado. Ative em Sistema > Permissões para ler e interagir com elementos do ecrã."
        )
        return inspectCurrentScreen(service.applicationContext)
    }

    fun inspectCurrentScreen(context: Context): ScreenUiSnapshot {
        val service = serviceRef?.get()
        if (service == null || !isServiceEnabled(context)) {
            return ScreenUiSnapshot(
                available = false,
                packageName = "",
                clickableLabels = emptyList(),
                editableHints = emptyList(),
                readableSummary = "Serviço de Acessibilidade desligado. Ative em Sistema > Permissões para ler e interagir com elementos do ecrã."
            )
        }
        val root = service.rootInActiveWindow ?: return ScreenUiSnapshot(
            available = false,
            packageName = "",
            clickableLabels = emptyList(),
            editableHints = emptyList(),
            readableSummary = "Nenhuma janela ativa acessível neste momento."
        )
        val pkg = root.packageName?.toString().orEmpty()
        if (isPackageBlocked(pkg)) {
            return ScreenUiSnapshot(
                available = false,
                packageName = pkg,
                clickableLabels = emptyList(),
                editableHints = emptyList(),
                readableSummary = "Por segurança, o Raphael não lê nem manipula ecrãs do sistema, permissões, pagamentos ou bancos ($pkg)."
            )
        }
        return collectSnapshot(root, pkg)
    }

    fun collectSnapshot(root: AccessibilityNodeInfo, pkg: String): ScreenUiSnapshot {
        val buttons = LinkedHashSet<String>()
        val inputs = LinkedHashSet<String>()
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.addLast(root)
        var visited = 0
        while (queue.isNotEmpty() && visited < 220) {
            val node = queue.removeFirst()
            visited++
            if (!node.isVisibleToUser || node.isPassword) continue
            val text = node.text?.toString()?.trim().orEmpty()
            val desc = node.contentDescription?.toString()?.trim().orEmpty()
            val hint = node.hintText?.toString()?.trim().orEmpty()
            val bestLabel = text.ifBlank { desc }.ifBlank { hint }.take(40)
            if (node.isEditable) {
                inputs.add(bestLabel.ifBlank { "Campo de texto" })
            } else if ((node.isClickable || node.className?.toString()?.contains("Button") == true) && bestLabel.length >= 2) {
                buttons.add(bestLabel)
            }
            for (i in 0 until node.childCount) {
                node.getChild(i)?.let { queue.addLast(it) }
            }
        }
        val btnList = buttons.toList().take(15)
        val inpList = inputs.toList().take(8)
        val summary = buildString {
            appendLine("Ecrã ativo: ${pkg.ifBlank { "desconhecido" }}")
            if (btnList.isNotEmpty()) appendLine("Botões visíveis: ${btnList.joinToString(", ")}")
            if (inpList.isNotEmpty()) appendLine("Campos de texto: ${inpList.joinToString(", ")}")
            if (btnList.isEmpty() && inpList.isEmpty()) append("Nenhum botão ou campo de texto visível encontrado.")
        }.trim()
        return ScreenUiSnapshot(true, pkg, btnList, inpList, summary)
    }

    fun executeSingleStepOnRoot(
        service: AccessibilityService,
        root: AccessibilityNodeInfo,
        pkg: String,
        step: UiActionStep
    ): Pair<Boolean, String> {
        if (isPackageBlocked(pkg)) {
            return false to "Ação bloqueada por segurança no ecrã protegido ($pkg)."
        }
        return when (step) {
            is UiActionStep.GoBack -> {
                val ok = service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK)
                ok to if (ok) "Voltei ao ecrã anterior." else "Não foi possível voltar atrás."
            }
            is UiActionStep.Scroll -> {
                val scrollable = findFirstScrollable(root)
                    ?: return false to "Nenhuma área rolável encontrada neste ecrã."
                val action = if (step.forward) {
                    AccessibilityNodeInfo.ACTION_SCROLL_FORWARD
                } else {
                    AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD
                }
                val ok = scrollable.performAction(action)
                ok to if (ok) {
                    if (step.forward) "Rolei o ecrã para baixo." else "Rolei o ecrã para cima."
                } else {
                    "Não foi possível rolar este elemento."
                }
            }
            is UiActionStep.InputText -> {
                val field = findEditableField(root, step.targetHint)
                    ?: return false to "Campo de texto '${step.targetHint.ifBlank { "principal" }}' não encontrado no ecrã $pkg."
                if (field.isPassword) {
                    return false to "Por segurança, o Raphael nunca preenche campos de palavra-passe."
                }
                val args = Bundle().apply {
                    putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, step.content)
                }
                field.performAction(AccessibilityNodeInfo.ACTION_FOCUS)
                val ok = field.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
                ok to if (ok) {
                    "Texto inserido no campo '${step.targetHint.ifBlank { "ativo" }}'."
                } else {
                    "O campo '${step.targetHint.ifBlank { "ativo" }}' recusou injeção de texto."
                }
            }
            is UiActionStep.ClickLabel -> {
                val targetNode = findNodeByLabel(root, step.label)
                if (targetNode == null) {
                    val snap = collectSnapshot(root, pkg)
                    val avail = if (snap.clickableLabels.isNotEmpty()) {
                        " Botões encontrados: ${snap.clickableLabels.take(8).joinToString(", ")}."
                    } else ""
                    return false to "Botão '${step.label}' não encontrado no ecrã $pkg.$avail"
                }
                val ok = clickNodeOrParent(targetNode)
                ok to if (ok) "Cliquei em '${step.label}'." else "O elemento '${step.label}' não aceitou clique."
            }
            is UiActionStep.WaitMs -> true to "Aguardei ${step.millis}ms."
        }
    }

    private fun findEditableField(root: AccessibilityNodeInfo, targetHint: String): AccessibilityNodeInfo? {
        val normHint = normalize(targetHint)
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.addLast(root)
        var fallback: AccessibilityNodeInfo? = null
        var visited = 0
        while (queue.isNotEmpty() && visited < 220) {
            val node = queue.removeFirst()
            visited++
            if (!node.isVisibleToUser) continue
            if (node.isEditable && !node.isPassword) {
                if (normHint.isBlank()) return node
                val combined = normalize(
                    "${node.hintText?.toString().orEmpty()} ${node.contentDescription?.toString().orEmpty()} ${node.text?.toString().orEmpty()} ${node.viewIdResourceName.orEmpty()}"
                )
                if (combined.contains(normHint)) return node
                if (fallback == null) fallback = node
            }
            for (i in 0 until node.childCount) {
                node.getChild(i)?.let { queue.addLast(it) }
            }
        }
        return fallback
    }

    private fun findNodeByLabel(root: AccessibilityNodeInfo, label: String): AccessibilityNodeInfo? {
        val normTarget = normalize(label)
        if (normTarget.isBlank()) return null
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.addLast(root)
        var partialMatch: AccessibilityNodeInfo? = null
        var visited = 0
        while (queue.isNotEmpty() && visited < 240) {
            val node = queue.removeFirst()
            visited++
            if (!node.isVisibleToUser || node.isPassword) continue
            val text = normalize(node.text?.toString().orEmpty())
            val desc = normalize(node.contentDescription?.toString().orEmpty())
            val idName = normalize(node.viewIdResourceName?.substringAfter(":id/").orEmpty())

            if (text == normTarget || desc == normTarget || idName == normTarget) {
                return node
            }
            if (partialMatch == null && (text.contains(normTarget) || desc.contains(normTarget) || idName.contains(normTarget))) {
                partialMatch = node
            }
            for (i in 0 until node.childCount) {
                node.getChild(i)?.let { queue.addLast(it) }
            }
        }
        return partialMatch
    }

    private fun findFirstScrollable(root: AccessibilityNodeInfo): AccessibilityNodeInfo? {
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.addLast(root)
        var visited = 0
        while (queue.isNotEmpty() && visited < 200) {
            val node = queue.removeFirst()
            visited++
            if (node.isVisibleToUser && node.isScrollable) return node
            for (i in 0 until node.childCount) {
                node.getChild(i)?.let { queue.addLast(it) }
            }
        }
        return null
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

    private fun normalize(raw: String): String =
        Normalizer.normalize(raw.trim(), Normalizer.Form.NFD)
            .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
            .lowercase(Locale.ROOT)
            .replace(Regex("\\s+"), " ")
}
