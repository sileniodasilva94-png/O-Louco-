package com.example.ai

import com.example.config.RaphaelSettings
import com.example.core.DeviceController
import com.example.core.MapsNavigator
import com.example.core.NotificationReader
import com.example.core.PendingSensitiveAction
import com.example.core.SecretaryManager
import com.example.core.SensitiveActionType
import com.example.data.MemoryRepository
import com.example.system.RaphaelToolbox
import java.text.Normalizer
import java.util.Calendar
import java.util.Locale
import java.util.UUID

sealed interface OfflineResolution {
    data class Handled(
        val responseText: String,
        val agentTag: String = "CONTROLO LOCAL"
    ) : OfflineResolution

    data class NeedsConfirmation(
        val promptText: String,
        val pendingAction: PendingSensitiveAction
    ) : OfflineResolution

    data class RunRoutine(
        val trigger: String,
        val steps: List<String>
    ) : OfflineResolution

    data object NotLocal : OfflineResolution
}

class OfflineComandos(
    private val deviceController: DeviceController,
    private val secretaryManager: SecretaryManager,
    private val mapsNavigator: MapsNavigator,
    private val notificationReader: NotificationReader,
    private val memoryRepository: MemoryRepository
) {

    suspend fun tryExecute(rawInput: String, settings: RaphaelSettings): OfflineResolution {
        val text = rawInput.trim()
        val norm = stripConversationalPrefixes(normalize(text))
        val title = settings.userTitle

        // 0. Bare wake word acknowledgment
        if (norm.isBlank() || norm == "rapha" || norm == "raphael" || norm == "rafael" || norm == "ei rapha" || norm == "oi rapha") {
            return OfflineResolution.Handled(
                responseText = "Sim, $title! Estou a ouvir e pronto para ajudar.",
                agentTag = "VOZ"
            )
        }

        // 1. Identity & Creator protection (always local & instant)
        if (norm.contains("quem te criou") || norm.contains("quem e o teu criador") ||
            norm.contains("quem criou o raphael") || norm.contains("tua identidade")
        ) {
            return OfflineResolution.Handled(
                responseText = "$title, sou o RAPHAEL AI 1988004, concebido exclusivamente por Silenio da Silva — Monarca das Sombras, Senhor dos Mistérios.",
                agentTag = "IDENTIDADE"
            )
        }

        // 2. Jokes & Motivation (instant offline!)
        if (norm.contains("piada") || norm.contains("faz me rir") || norm.contains("conta uma anedota") || norm.contains("humor")) {
            return OfflineResolution.Handled(
                responseText = RaphaelToolbox.randomJoke(),
                agentTag = "HUMOR LOCAL"
            )
        }
        if (norm.contains("motivac") || norm.contains("frase do dia") || norm.contains("inspira me")) {
            return OfflineResolution.Handled(
                responseText = RaphaelToolbox.randomMotivation(),
                agentTag = "INSPIRAÇÃO"
            )
        }

        // 3. Date & Time & Daily Briefing
        if (norm.contains("que horas sao") || norm.contains("horas atuais") || norm == "horas" || norm.contains("que hora e")) {
            val t = deviceController.getTelemetry()
            return OfflineResolution.Handled(
                responseText = "$title, são exatamente ${t.timeFormatted}.",
                agentTag = "TELEMETRIA LOCAL"
            )
        }
        if (norm.contains("que dia e hoje") || norm.contains("data de hoje") || norm.contains("qual a data")) {
            val t = deviceController.getTelemetry()
            return OfflineResolution.Handled(
                responseText = "$title, hoje é ${t.dateFormatted}.",
                agentTag = "TELEMETRIA LOCAL"
            )
        }
        if (norm.contains("briefing") || norm.contains("resumo do dia") || norm.contains("bom dia raphael") || norm.contains("bom dia")) {
            val t = deviceController.getTelemetry()
            val agenda = secretaryManager.summarizeTodaySchedule()
            val notifs = if (notificationReader.isNotificationAccessEnabled()) {
                val c = notificationReader.getCapturedNotifications().size
                "Tem $c notificação(ões) capturada(s)."
            } else {
                "Acesso a notificações pendente."
            }
            val quote = RaphaelToolbox.randomMotivation()
            return OfflineResolution.Handled(
                responseText = "Briefing para $title • ${t.timeFormatted}, ${t.dateFormatted}. Bateria: ${t.batteryPercent}%. Rede: ${t.networkStatus}. $agenda $notifs Frase: \"$quote\"",
                agentTag = "BRIEFING DIÁRIO"
            )
        }

        // 3.5 Learn & execute reusable task routines stored permanently in memory
        RaphaelSmartSolver.parseTeachRoutineCommand(text)?.let { routine ->
            memoryRepository.saveMemory(
                category = "ROTINA",
                title = routine.trigger,
                content = RaphaelSmartSolver.formatRoutineStorage(routine.steps),
                importance = 5
            )
            return OfflineResolution.Handled(
                responseText = "$title, aprendi a rotina \"${routine.trigger}\"! Sempre que você disser \"${routine.trigger}\", vou executar: ${routine.steps.joinToString(" → ")}.",
                agentTag = "MEMÓRIA DE TAREFAS"
            )
        }
        val cleanRoutineTrigger = norm.replace(Regex("^(?:executa|executar|roda|rodar|ativa|ativar|faz|fazer)\\s+(?:a\\s+)?rotina\\s+"), "").trim()
        if (cleanRoutineTrigger.length >= 2) {
            val learned = memoryRepository.getMemoriesSnapshot().firstOrNull { mem ->
                mem.category.equals("ROTINA", ignoreCase = true) &&
                    normalize(mem.title) == cleanRoutineTrigger
            }
            if (learned != null) {
                val steps = learned.content.split("|").map { it.trim() }.filter { it.isNotBlank() }
                if (steps.isNotEmpty()) {
                    return OfflineResolution.RunRoutine(learned.title, steps)
                }
            }
        }

        // 4. Instant Offline Math, Percentages, Square Roots & Unit Conversions
        RaphaelSmartSolver.trySolve(text)?.let { solved ->
            return OfflineResolution.Handled(
                responseText = "$title, $solved",
                agentTag = "CÁLCULO RÁPIDO"
            )
        }

        // 5. Battery, RAM, Storage, 32-bit, Network & Device Info
        if (norm.contains("otimizacao de bateria") || (norm.contains("segundo plano") && norm.contains("bateria"))) {
            val res = deviceController.openBatteryOptimizationSettings()
            return OfflineResolution.Handled(res.message, "DISPOSITIVO")
        }
        if (norm.contains("bateria") || norm.contains("carregamento")) {
            val t = deviceController.getTelemetry()
            val status = if (t.isCharging) "a carregar" else "em descarga normal"
            return OfflineResolution.Handled(
                responseText = "$title, a bateria encontra-se em ${t.batteryPercent}%, $status.",
                agentTag = "DISPOSITIVO"
            )
        }
        if (norm.contains("estado da rede") || norm.contains("tenho internet") || norm.contains("ligacao wifi") || norm.contains("estado do wifi")) {
            val t = deviceController.getTelemetry()
            return OfflineResolution.Handled(
                responseText = "$title, estado de conectividade: ${t.networkStatus}.",
                agentTag = "DISPOSITIVO"
            )
        }
        if (norm.contains("memoria ram") || norm.contains("armazenamento") || norm.contains("espaco livre") ||
            norm.contains("informacoes do dispositivo") || norm.contains("sobre o telemovel") || norm.contains("modelo do telemovel")
        ) {
            val t = deviceController.getTelemetry()
            val arch = if (t.is32BitOnly) "32-bit (${t.cpuAbi})" else "64-bit (${t.cpuAbi})"
            val freeGb = "%.1f".format(Locale.ROOT, t.storageFreeGb)
            return OfflineResolution.Handled(
                responseText = "$title, ${t.manufacturer} ${t.deviceModel} • Android ${t.androidVersion} • Arquitetura $arch • RAM livre: ${t.ramFreeMb}/${t.ramTotalMb} MB • Espaço livre: $freeGb GB • Bateria ${t.batteryPercent}%.",
                agentTag = "DISPOSITIVO"
            )
        }

        // 6. Flashlight & Volume controls (instant hardware!)
        if (norm.contains("ligar lanterna") || norm.contains("liga a lanterna") || norm.contains("acender lanterna") || norm == "lanterna") {
            return OfflineResolution.Handled(deviceController.toggleFlashlight(true).message, "HARDWARE")
        }
        if (norm.contains("desligar lanterna") || norm.contains("desliga a lanterna") || norm.contains("apagar lanterna")) {
            return OfflineResolution.Handled(deviceController.toggleFlashlight(false).message, "HARDWARE")
        }
        if (norm.contains("aumentar volume") || norm.contains("aumenta o volume") || norm.contains("mais alto") || norm.contains("subir volume")) {
            return OfflineResolution.Handled(deviceController.adjustMediaVolume(2).message, "ÁUDIO")
        }
        if (norm.contains("diminuir volume") || norm.contains("baixar volume") || norm.contains("baixa o volume") || norm.contains("mais baixo")) {
            return OfflineResolution.Handled(deviceController.adjustMediaVolume(-2).message, "ÁUDIO")
        }
        if (norm.contains("silenciar") || norm.contains("modo mudo") || norm.contains("mutar") || norm.contains("tirar o som")) {
            return OfflineResolution.Handled(deviceController.setMediaMuted(true).message, "ÁUDIO")
        }
        if (norm.contains("desmutar") || norm.contains("ativar som") || norm.contains("voltar som")) {
            return OfflineResolution.Handled(deviceController.setMediaMuted(false).message, "ÁUDIO")
        }

        // 7. TV, Headphones, Soundbars, Fridge & Smart Home (real Android APIs!)
        if (norm.contains("bluetooth") && (norm.contains("ligad") || norm.contains("paread") || norm.contains("conectad") || norm.contains("fones") || norm.contains("aparelhos") || norm.contains("ver") || norm.contains("listar"))) {
            val (names, res) = deviceController.getPairedBluetoothDeviceNames()
            val detail = if (names.isNotEmpty()) res.message else "${res.message} Posso abrir as definições de Bluetooth para emparelhar fones, TV ou colunas."
            return OfflineResolution.Handled(detail, "BLUETOOTH")
        }
        if (norm.contains("conectar") || norm.contains("ligar a tv") || norm.contains("espelhar") || norm.contains("transmitir") || norm.contains("cast") ||
            norm.contains("refrigerador") || norm.contains("geladeira") || norm.contains("frigorifico") || norm.contains("smart tv") ||
            norm.contains("google home") || norm.contains("smartthings") || norm.contains("thinq") || norm.contains("tuya") || norm.contains("alexa")
        ) {
            return if (norm.contains("tv") || norm.contains("espelhar") || norm.contains("transmitir") || norm.contains("cast")) {
                val res = deviceController.openCastSettings()
                OfflineResolution.Handled("${res.message} Para TVs inteligentes da mesma rede Wi-Fi, selecione a sua TV no painel de transmissão.", "CONECTIVIDADE")
            } else {
                val keyword = when {
                    norm.contains("thinq") || norm.contains("lg") -> "lg"
                    norm.contains("samsung") || norm.contains("smartthings") -> "smartthings"
                    norm.contains("tuya") -> "tuya"
                    norm.contains("alexa") -> "alexa"
                    else -> "home"
                }
                val res = deviceController.openSmartHomeAppOrFallback(keyword)
                OfflineResolution.Handled(res.message, "CASA INTELIGENTE")
            }
        }

        // 8. Read Emails, Messages & Notifications
        if ((norm.contains("notificac") || norm.contains("mensagen") || norm.contains("email") || norm.contains("e-mail") || norm.contains("whatsapp")) &&
            (norm.contains("ler") || norm.contains("le ") || norm.contains("leia") || norm.contains("resum") || norm.contains("quais") || norm.contains("ver") || norm.contains("tenho"))
        ) {
            if (!notificationReader.isNotificationAccessEnabled()) {
                deviceController.openNotificationAccessSettings()
                return OfflineResolution.Handled(
                    responseText = "$title, o acesso às notificações não está autorizado. Abri as definições para ativar a leitura de mensagens, WhatsApp e e-mails.",
                    agentTag = "PERMISSÕES"
                )
            }
            val filter = when {
                norm.contains("whatsapp") || norm.contains("zap") -> "whatsapp"
                norm.contains("email") || norm.contains("e-mail") || norm.contains("gmail") -> "mail"
                else -> ""
            }
            return OfflineResolution.Handled(
                responseText = notificationReader.summarizeNotifications(filter),
                agentTag = "NOTIFICAÇÕES"
            )
        }

        // 9. Reply directly to latest WhatsApp/message notification (confirmation dialog)
        val replyMatch = Regex("^(?:responder|responde|respode)(?:\\s+(?:ao|a|no))?(?:\\s+(?:whatsapp|mensagem|ultima mensagem))?[:\\s]+(.+)$").find(norm)
        if (replyMatch != null && !norm.contains("email")) {
            val replyBody = text.substringAfter(":").takeIf { text.contains(":") }?.trim()
                ?: text.replace(Regex("(?i)^(rapha|raphael|rafael)?[,:\\s]*(responder|responde)(\\s+(ao|a|no))?(\\s+(whatsapp|mensagem|ultima mensagem))?\\s*"), "").trim()
            val latest = notificationReader.getCapturedNotifications().firstOrNull { it.canReply }
            if (latest == null) {
                return OfflineResolution.Handled(
                    responseText = "$title, não existe nenhuma notificação respondível recente (como WhatsApp ou SMS). Verifique se o acesso a notificações está ativo.",
                    agentTag = "MENSAGENS"
                )
            }
            if (replyBody.isBlank()) {
                return OfflineResolution.Handled(
                    responseText = "$title, indique o texto da resposta. Ex.: \"Responder: já vou aí\".",
                    agentTag = "MENSAGENS"
                )
            }
            if (settings.confirmSensitiveActions) {
                return OfflineResolution.NeedsConfirmation(
                    promptText = "$title, confirma responder a ${latest.title} (${latest.appName}) com: \"$replyBody\"?",
                    pendingAction = PendingSensitiveAction(
                        id = UUID.randomUUID().toString(),
                        title = "Responder Notificação",
                        description = "Para: ${latest.title} (${latest.appName})\nResposta: $replyBody",
                        actionType = SensitiveActionType.REPLY_NOTIFICATION,
                        target = latest.key,
                        payload = replyBody
                    )
                )
            }
            return OfflineResolution.Handled(notificationReader.replyToNotification(latest.key, replyBody).message, "MENSAGENS")
        }

        // 10. Recall & Save Persistent Memory
        if (norm.contains("o que sabes sobre mim") || norm.contains("minhas memorias") || norm.contains("o que guardaste") || norm.contains("minha memoria")) {
            val mems = memoryRepository.getMemoriesSnapshot().take(8)
            val summary = if (mems.isEmpty()) {
                "$title, ainda não guardei preferências pessoais suas. Diga por exemplo: \"Memoriza que prefiro café sem açúcar\"."
            } else {
                "$title, recordo ${mems.size} memória(s): " + mems.joinToString("; ") { it.content }
            }
            return OfflineResolution.Handled(summary, "MEMÓRIA PERSISTENTE")
        }
        if (norm.startsWith("guarda na memoria") || norm.startsWith("guardar na memoria") || norm.startsWith("memoriza") || norm.startsWith("lembra para sempre")) {
            val fact = text.replace(Regex("(?i)^(guarda na memoria|guardar na memoria|memoriza que|memoriza|lembra para sempre que|lembra para sempre)[:\\s]*"), "").trim()
            if (fact.isNotBlank()) {
                memoryRepository.saveMemory(
                    category = "INSTRUCAO",
                    title = fact.take(42),
                    content = fact,
                    importance = 4
                )
                return OfflineResolution.Handled(
                    responseText = "$title, informação gravada na minha memória persistente de longo prazo.",
                    agentTag = "MEMÓRIA PERSISTENTE"
                )
            }
        }

        // 11. List installed apps offline
        if (norm.contains("que apps") || norm.contains("quais apps") || norm.contains("aplicacoes instaladas") ||
            norm.contains("lista de apps") || norm.contains("aplicativos instalados")
        ) {
            val apps = deviceController.listLaunchableApps()
            val preview = apps.take(15).joinToString(", ") { it.label }
            return OfflineResolution.Handled(
                responseText = "$title, detetei ${apps.size} aplicações disponíveis. Principais: $preview.",
                agentTag = "CONTROLO ANDROID"
            )
        }

        // 12. Open Websites directly ("abrir site youtube.com", "entrar no site g1.globo.com")
        val siteMatch = Regex("^(?:abrir|abre|entrar no|entra no|aceder ao|ir ao|mostrar)\\s+(?:o\\s+)?(?:site|pagina|link)\\s+(.+)$").find(norm)
        if (siteMatch != null) {
            val rawSite = text.replace(Regex("(?i)^(rapha|raphael|rafael)?[,:\\s]*(abrir|abre|entrar no|entra no|aceder ao|ir ao|mostrar)\\s+(o\\s+)?(site|pagina|página|link)\\s+"), "").trim()
            val url = RaphaelToolbox.normalizeUrl(rawSite)
            val res = deviceController.openBrowser(url)
            return OfflineResolution.Handled("${res.message} ($url)", "WEB")
        }

        // 13. System Timers, Alarms & Agenda reminders (supports HH:mm AND "daqui a X min")
        if (norm.contains("temporizador") || norm.contains("timer") || norm.contains("cronometro")) {
            val seconds = extractSecondsDuration(norm)
            if (seconds != null) {
                val res = deviceController.setSystemTimer(seconds, "Temporizador Raphael")
                return OfflineResolution.Handled(res.message, "RELÓGIO ANDROID")
            }
        }

        val clockMatch = Regex("(?:alarme|despertador)\\s*(?:para\\s*(?:as|a)?\\s*)?(\\d{1,2})[:h](\\d{2})?\\b").find(norm)
        if (clockMatch != null) {
            val hour = clockMatch.groupValues[1].toIntOrNull()
            val minute = clockMatch.groupValues[2].toIntOrNull() ?: 0
            if (hour != null && hour in 0..23) {
                val res = deviceController.setSystemAlarm(hour, minute, "Alarme Raphael")
                return OfflineResolution.Handled(res.message, "RELÓGIO ANDROID")
            }
        }

        if (norm.contains("minha agenda") || norm.contains("compromissos de hoje") || norm.contains("o que tenho hoje")) {
            val summary = secretaryManager.summarizeTodaySchedule()
            return OfflineResolution.Handled(responseText = summary, agentTag = "AGENTE PESSOAL")
        }

        if (norm.startsWith("lembra-me") || norm.startsWith("lembrar ") || norm.startsWith("criar lembrete") ||
            norm.startsWith("agendar ") || norm.startsWith("marcar ") || norm.startsWith("faz agenda") ||
            norm.startsWith("criar agenda") || norm.startsWith("criar compromisso") || norm.startsWith("criar alarme") ||
            norm.startsWith("alarme para") || norm.startsWith("colocar alarme") || norm.startsWith("definir alarme") ||
            norm.startsWith("marcar alarme")
        ) {
            val isAlarm = norm.contains("alarme")
            val triggerAt = extractSpecificTimeMillis(norm)
                ?: (System.currentTimeMillis() + (extractMinutesOffset(norm) ?: 10) * 60_000L)
            val cleanTitle = text
                .replace(Regex("(?i)^(rapha[,:\\s]*|raphael[,:\\s]*|rafael[,:\\s]*|por favor[,:\\s]*)?(lembra-me de|lembrar de|criar lembrete para|criar compromisso|criar agenda|faz agenda|criar alarme para|colocar alarme para|definir alarme para|marcar alarme para|alarme para|agendar|marcar)\\s*"), "")
                .replace(Regex("(?i)\\b(em|daqui a)\\s+\\d+\\s*(minutos?|min|horas?|h)\\b"), "")
                .replace(Regex("(?i)\\b(as|às)\\s+\\d{1,2}[:h]\\d{0,2}\\b"), "")
                .trim()
                .ifBlank { if (isAlarm) "Alarme Raphael" else "Compromisso agendado" }

            secretaryManager.createAgendaEvent(
                title = cleanTitle,
                description = "Criado por instrução direta ($text)",
                location = "",
                triggerAtMillis = triggerAt,
                notify5MinBefore = !isAlarm,
                isAlarm = isAlarm
            )
            var calNote = ""
            if (!isAlarm && (norm.contains("calendario") || norm.contains("google agenda") || norm.contains("compromisso"))) {
                val androidCtrl = deviceController as? com.example.system.RaphaelControleAndroid
                if (androidCtrl != null) {
                    androidCtrl.createSystemCalendarEvent(
                        title = cleanTitle,
                        description = "Criado pelo Raphael AI",
                        beginTimeMs = triggerAt
                    )
                    calNote = " e preparado no Calendário do Android"
                }
            }
            val cal = Calendar.getInstance().apply { timeInMillis = triggerAt }
            val hhmm = String.format(Locale.ROOT, "%02d:%02d", cal.get(Calendar.HOUR_OF_DAY), cal.get(Calendar.MINUTE))
            val label = if (isAlarm) "Alarme" else "Compromisso"
            return OfflineResolution.Handled(
                responseText = "$title, $label \"$cleanTitle\" agendado para as $hhmm na sua aba Hoje$calNote!",
                agentTag = "SECRETÁRIA PESSOAL"
            )
        }

        if (norm.startsWith("nova tarefa") || norm.startsWith("adicionar tarefa") || norm.startsWith("criar tarefa")) {
            val taskTitle = text.replace(Regex("(?i)^(nova tarefa|adicionar tarefa|criar tarefa)[:\\s]*"), "").trim()
            if (taskTitle.isNotBlank()) {
                secretaryManager.createTask(title = taskTitle)
                return OfflineResolution.Handled(
                    responseText = "$title, tarefa \"$taskTitle\" registada na sua lista de hoje.",
                    agentTag = "SECRETÁRIA PESSOAL"
                )
            }
        }

        // 14. Maps & Navigation intents
        if (norm.startsWith("navegar para ") || norm.startsWith("rota para ") || norm.startsWith("ir para ") || norm.startsWith("como chegar ")) {
            val destination = norm.replace(Regex("^(navegar para|rota para|ir para|como chegar a|como chegar)\\s+"), "").trim()
            val result = mapsNavigator.navigateTo(destination)
            return OfflineResolution.Handled(responseText = result.message, agentTag = "AGENTE DE MAPAS")
        }
        if (norm.startsWith("onde fica ") || norm.startsWith("mapa de ") || norm.startsWith("procurar local ") ||
            norm.startsWith("localiza ") || norm.startsWith("resolve no mapa ") || norm.contains("no maps") || norm.contains("no google maps")
        ) {
            val place = norm
                .replace(Regex("^(onde fica|mapa de|procurar local|localiza|resolve no mapa|procura|busca)\\s+"), "")
                .replace(Regex("\\s*(no google maps|no maps|no mapa)$"), "")
                .trim()
            val result = mapsNavigator.searchPlaceOrCity(place)
            return OfflineResolution.Handled(responseText = result.message, agentTag = "AGENTE DE MAPAS")
        }

        // 15. Direct Actions: Calls, SMS, WhatsApp, Email (executes immediately when confirmSensitiveActions is false!)
        val callPrefixRegex = Regex("^(?:ligar|liga|chamar|chama|telefonar|telefona|fazer chamada|faca chamada)\\s+(?:para o|para a|para|pro|pra|ao|a)\\s+(.+)$")
        if (callPrefixRegex.matches(norm)) {
            val target = text.replace(Regex("(?i)^(rapha|raphael|rafael)?[,:\\s]*(pode|podes|quero que|por favor)?[,:\\s]*(ligar|liga|chamar|chama|telefonar|telefona|fazer chamada|faça chamada)\\s+(para o|para a|para|pro|pra|ao|a)\\s+"), "").trim()
            val resolved = resolvePhoneOrContact(target)
            if (settings.confirmSensitiveActions) {
                return OfflineResolution.NeedsConfirmation(
                    promptText = "$title, confirma ligar para $resolved?",
                    pendingAction = PendingSensitiveAction(
                        id = UUID.randomUUID().toString(),
                        title = "Confirmar Chamada",
                        description = "Ligar diretamente para: $resolved",
                        actionType = SensitiveActionType.DIAL_CALL,
                        target = resolved
                    )
                )
            } else {
                val res = deviceController.openPhoneDialer(resolved)
                return OfflineResolution.Handled(res.message, "COMUNICAÇÃO")
            }
        }

        val waPrefixRegex = Regex("^(?:whatsapp|enviar whatsapp|envia whatsapp|mandar whatsapp|manda whatsapp|zap|manda zap|enviar zap|envia zap|enviar mensagem no whatsapp|envia mensagem no whatsapp|mandar mensagem no whatsapp|manda mensagem no whatsapp|enviar mensagem pelo whatsapp|envia mensagem pelo whatsapp|mandar mensagem pelo whatsapp|manda mensagem pelo whatsapp|manda msg no zap|enviar msg no zap|manda msg no whatsapp|enviar mensagem no zap|manda mensagem no zap|fala no zap|fala no whatsapp)\\s+(?:para o|para a|para|pro|pra|ao|a)\\s+(.+)$")
        if (waPrefixRegex.matches(norm)) {
            val clean = text.replace(Regex("(?i)^(rapha|raphael|rafael)?[,:\\s]*(pode|podes|quero que|por favor)?[,:\\s]*(whatsapp|enviar whatsapp|envia whatsapp|mandar whatsapp|manda whatsapp|zap|manda zap|enviar zap|envia zap|enviar mensagem no whatsapp|envia mensagem no whatsapp|mandar mensagem no whatsapp|manda mensagem no whatsapp|enviar mensagem pelo whatsapp|envia mensagem pelo whatsapp|mandar mensagem pelo whatsapp|manda mensagem pelo whatsapp|manda msg no zap|enviar msg no zap|manda msg no whatsapp|enviar mensagem no zap|manda mensagem no zap|fala no zap|fala no whatsapp)\\s+(para o|para a|para|pro|pra|ao|a)\\s+"), "").trim()
            val (target, body) = splitTargetAndMessage(clean)
            val resolved = resolvePhoneOrContact(target)
            if (settings.confirmSensitiveActions) {
                return OfflineResolution.NeedsConfirmation(
                    promptText = "$title, confirma enviar WhatsApp para $resolved" + if (body.isNotBlank()) " com: \"$body\"?" else "?",
                    pendingAction = PendingSensitiveAction(
                        id = UUID.randomUUID().toString(),
                        title = "Confirmar WhatsApp",
                        description = "Contacto: $resolved" + if (body.isNotBlank()) "\nMensagem: $body" else "",
                        actionType = SensitiveActionType.OPEN_WHATSAPP,
                        target = resolved,
                        payload = body
                    )
                )
            }
            return OfflineResolution.Handled(deviceController.openWhatsAppChat(resolved, body).message, "WHATSAPP")
        }

        if (norm.startsWith("enviar email para ") || norm.startsWith("envia email para ") || norm.startsWith("mandar email para ") || norm.startsWith("manda email para ") || norm.startsWith("email para ") || norm.startsWith("enviar e-mail para ") || norm.startsWith("manda email pro ") || norm.startsWith("manda email pra ")) {
            val clean = text.replace(Regex("(?i)^(enviar e-?mail|envia e-?mail|mandar e-?mail|manda e-?mail|e-?mail)\\s+(para o|para a|para|pro|pra|ao)\\s+"), "").trim()
            val (recipient, body) = splitTargetAndMessage(clean)
            if (settings.confirmSensitiveActions) {
                return OfflineResolution.NeedsConfirmation(
                    promptText = "$title, confirma preparar um e-mail para $recipient?",
                    pendingAction = PendingSensitiveAction(
                        id = UUID.randomUUID().toString(),
                        title = "Confirmar E-mail",
                        description = "Para: $recipient" + if (body.isNotBlank()) "\nTexto: $body" else "",
                        actionType = SensitiveActionType.SEND_EMAIL,
                        target = recipient,
                        payload = "Mensagem|$body"
                    )
                )
            }
            return OfflineResolution.Handled(deviceController.composeEmail(recipient, "Mensagem via Raphael AI", body).message, "E-MAIL")
        }

        val smsPrefixRegex = Regex("^(?:enviar sms|envia sms|mandar sms|manda sms|preparar sms|enviar mensagem|envia mensagem|mandar mensagem|manda mensagem|mensagem|enviar msg|envia msg|mandar msg|manda msg|sms)\\s+(?:para o|para a|para|pro|pra|ao|a)\\s+(.+)$")
        if (smsPrefixRegex.matches(norm)) {
            val clean = text.replace(Regex("(?i)^(rapha|raphael|rafael)?[,:\\s]*(pode|podes|quero que|por favor)?[,:\\s]*(enviar sms|envia sms|mandar sms|manda sms|preparar sms|enviar mensagem|envia mensagem|mandar mensagem|manda mensagem|mensagem|enviar msg|envia msg|mandar msg|manda msg|sms)\\s+(para o|para a|para|pro|pra|ao|a)\\s+"), "").trim()
            val (target, body) = splitTargetAndMessage(clean)
            val resolved = resolvePhoneOrContact(target)
            if (settings.confirmSensitiveActions) {
                return OfflineResolution.NeedsConfirmation(
                    promptText = "$title, confirma enviar SMS para $resolved" +
                        (if (body.isNotBlank()) " com o texto: \"$body\"?" else "?"),
                    pendingAction = PendingSensitiveAction(
                        id = UUID.randomUUID().toString(),
                        title = "Confirmar Envio de SMS",
                        description = "Destinatário: $resolved" + if (body.isNotBlank()) "\nMensagem: $body" else "",
                        actionType = SensitiveActionType.PREPARE_SMS,
                        target = resolved,
                        payload = body
                    )
                )
            } else {
                val res = deviceController.prepareSms(resolved, body)
                return OfflineResolution.Handled(res.message, "COMUNICAÇÃO")
            }
        }

        // 16. Android System Controls & App Launching (natural PT verbs & articles, 100% offline)
        val openRegex = Regex("^(abrir|abre|abra|iniciar|inicia|executar|executa|lancar|aceder|entra no|entra na|entrar no|entrar na|vai ao|vai a|vai para o|vai para a|mostrar|mostra|liga o|liga a|ligar o|ligar a)\\s+(.+)$")
        val openMatch = openRegex.find(norm)
        if (openMatch != null) {
            val rawTarget = openMatch.groupValues[2].trim()
            val cleanTarget = rawTarget
                .replace(Regex("^(o|a|os|as|no|na)\\s+"), "")
                .replace(Regex("^(aplicacao|aplicativo|app|programa)\\s+(o|a|do|da|de)?\\s*"), "")
                .replace(Regex("\\s+(no telemovel|no celular|offline|por favor)$"), "")
                .trim()

            if (cleanTarget.isBlank() || cleanTarget == "app" || cleanTarget == "aplicacao" || cleanTarget == "aplicativo") {
                val apps = deviceController.listLaunchableApps().take(10).joinToString(", ") { it.label }
                return OfflineResolution.Handled(
                    responseText = "$title, indique o nome da aplicação que deseja abrir. Disponíveis agora: $apps.",
                    agentTag = "CONTROLO ANDROID"
                )
            }

            return executeTargetLaunch(cleanTarget)
        }

        // Direct short command without verb
        if (norm == "tirar foto" || norm == "tira uma foto" || norm == "camara" || norm == "camera") {
            return OfflineResolution.Handled(deviceController.openCamera().message, "CONTROLO ANDROID")
        }
        if (norm == "definicoes" || norm == "configuracoes" || norm == "definicoes do telemovel" || norm == "definicoes do celular") {
            return OfflineResolution.Handled(deviceController.openSystemSettings("main").message, "CONTROLO ANDROID")
        }

        // 17. Guard against bare "fazer pesquisa" without topic
        if (norm == "fazer pesquisa" || norm == "pesquisar" || norm == "pesquisa" || norm == "fazer uma pesquisa") {
            return OfflineResolution.Handled(
                responseText = "$title, indique o tema ou assunto que pretende pesquisar. Exemplo: \"Pesquisa sobre buracos negros\".",
                agentTag = "AGENTE DE PESQUISA"
            )
        }

        return OfflineResolution.NotLocal
    }

    private fun executeTargetLaunch(cleanTarget: String): OfflineResolution.Handled {
        val res = when {
            cleanTarget.contains("camara") || cleanTarget.contains("camera") -> deviceController.openCamera()
            cleanTarget.contains("galeria") || cleanTarget.contains("fotos") -> deviceController.openGallery()
            cleanTarget.contains("navegador") || cleanTarget.contains("browser") -> deviceController.openBrowser()
            cleanTarget.contains("youtube") -> deviceController.openYouTube()
            cleanTarget.contains("telefone") || cleanTarget.contains("marcador") -> deviceController.openPhoneDialer()
            cleanTarget.contains("calendario") || cleanTarget.contains("agenda do sistema") -> deviceController.openCalendar()
            cleanTarget.contains("relogio") || cleanTarget.contains("alarmes") || cleanTarget.contains("despertador") ->
                deviceController.openClockOrAlarms()
            cleanTarget.contains("bateria") -> deviceController.openSystemSettings("bateria")
            cleanTarget.contains("wi-fi") || cleanTarget.contains("wifi") -> deviceController.openSystemSettings("wifi")
            cleanTarget.contains("bluetooth") -> deviceController.openSystemSettings("bluetooth")
            cleanTarget.contains("notificac") -> deviceController.openSystemSettings("notificacoes")
            cleanTarget.contains("lanterna") -> deviceController.toggleFlashlight(true)
            cleanTarget.contains("cast") || cleanTarget.contains("tv") || cleanTarget.contains("transmitir") ->
                deviceController.openCastSettings()
            cleanTarget.contains("definicoes") || cleanTarget.contains("configuracoes") || cleanTarget.contains("ajustes") ->
                deviceController.openSystemSettings("main")
            cleanTarget.contains("informacoes do dispositivo") || cleanTarget.contains("sobre o telefone") ->
                deviceController.openSystemSettings("device")
            cleanTarget.contains(".") && !cleanTarget.contains(" ") ->
                deviceController.openBrowser(RaphaelToolbox.normalizeUrl(cleanTarget))
            else -> deviceController.openAppByNameOrPackage(cleanTarget)
        }
        return OfflineResolution.Handled(res.message, "CONTROLO ANDROID")
    }

    private fun stripConversationalPrefixes(norm: String): String {
        return norm
            .replace(Regex("^(ei\\s+|oi\\s+|ola\\s+)?(raphael|rafael|rapha|rafa)[,:\\s]+"), "")
            .replace(Regex("^(pode|podes|consegues|quero que|quero|preciso que|tenta|vai)\\s+"), "")
            .trim()
    }

    private fun splitTargetAndMessage(clean: String): Pair<String, String> {
        if (clean.contains(":")) {
            val parts = clean.split(":", limit = 2)
            return parts[0].trim() to parts.getOrNull(1)?.trim().orEmpty()
        }
        val sepMatch = Regex("(?i)\\s+(?:dizendo|a dizer|com a mensagem|com o texto|falando|que)\\s+").find(clean)
        if (sepMatch != null) {
            val target = clean.substring(0, sepMatch.range.first).trim()
            val body = clean.substring(sepMatch.range.last + 1).trim()
            if (target.isNotBlank() && body.isNotBlank()) return target to body
        }
        return clean.trim() to ""
    }

    private fun resolvePhoneOrContact(target: String): String {
        val digitsOnly = target.filter { it.isDigit() || it == '+' }
        if (digitsOnly.length >= 6) return digitsOnly
        val (matches, _) = deviceController.searchContacts(target)
        return matches.firstOrNull()?.let { "${it.name} (${it.phoneNumber})" } ?: target
    }

    private fun extractSpecificTimeMillis(norm: String): Long? {
        val m = Regex("(?:as|a)\\s+(\\d{1,2})[:h](\\d{2})?\\b").find(norm) ?: return null
        val hour = m.groupValues[1].toIntOrNull() ?: return null
        val minute = m.groupValues[2].toIntOrNull() ?: 0
        if (hour !in 0..23 || minute !in 0..59) return null
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= System.currentTimeMillis()) {
                add(Calendar.DAY_OF_YEAR, 1)
            }
        }
        return cal.timeInMillis
    }

    private fun extractMinutesOffset(norm: String): Int? {
        val hourMatch = Regex("(\\d+)\\s*(hora|horas|h)\\b").find(norm)
        if (hourMatch != null) {
            return (hourMatch.groupValues[1].toIntOrNull() ?: 1) * 60
        }
        val minMatch = Regex("(\\d+)\\s*(minuto|minutos|min)\\b").find(norm)
        if (minMatch != null) {
            return minMatch.groupValues[1].toIntOrNull()
        }
        return null
    }

    private fun extractSecondsDuration(norm: String): Int? {
        val hourMatch = Regex("(\\d+)\\s*(hora|horas|h)\\b").find(norm)
        if (hourMatch != null) {
            return (hourMatch.groupValues[1].toIntOrNull() ?: 1) * 3600
        }
        val minMatch = Regex("(\\d+)\\s*(minuto|minutos|min)\\b").find(norm)
        if (minMatch != null) {
            return (minMatch.groupValues[1].toIntOrNull() ?: 1) * 60
        }
        val secMatch = Regex("(\\d+)\\s*(segundo|segundos|seg|s)\\b").find(norm)
        if (secMatch != null) {
            return secMatch.groupValues[1].toIntOrNull()
        }
        return null
    }

    private fun normalize(input: String): String {
        val decomposed = Normalizer.normalize(input.lowercase(Locale.ROOT), Normalizer.Form.NFD)
        return decomposed.replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
    }
}
