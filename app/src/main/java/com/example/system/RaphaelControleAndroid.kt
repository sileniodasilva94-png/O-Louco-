package com.example.system

import android.Manifest
import android.app.ActivityManager
import android.app.AlarmManager
import android.app.KeyguardManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.bluetooth.BluetoothManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.PowerManager
import android.os.StatFs
import android.provider.AlarmClock
import android.provider.CalendarContract
import android.provider.ContactsContract
import android.provider.MediaStore
import android.provider.Settings
import android.telephony.SmsManager
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.R
import com.example.core.ActionExecutionResult
import com.example.core.ContactMatch
import com.example.core.DeviceController
import com.example.core.DeviceTelemetry
import com.example.core.InstalledAppInfo
import com.example.notifications.RaphaelNotificationStore
import java.text.Normalizer
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class RaphaelControleAndroid(private val context: Context) : DeviceController {

    companion object {
        private const val CHANNEL_ACTIONS_ID = "raphael_action_shortcuts"
    }

    @Volatile
    private var flashlightOn = false

    override fun getTelemetry(): DeviceTelemetry {
        val batteryIntent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val pct = if (level >= 0 && scale > 0) (level * 100) / scale else 0
        val status = batteryIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL

        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val activeNetwork = cm.activeNetwork
        val caps = if (activeNetwork != null) cm.getNetworkCapabilities(activeNetwork) else null
        val wifi = caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
        val cellular = caps?.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) == true
        val online = caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
        val netLabel = when {
            wifi -> "Wi-Fi ligado"
            cellular -> "Dados móveis ativos"
            online -> "Ligado à rede"
            else -> "Sem ligação à internet (modo offline)"
        }

        val now = Date()
        val ptLocale = Locale("pt", "PT")
        val dateStr = SimpleDateFormat("EEEE, dd 'de' MMMM 'de' yyyy", ptLocale).format(now)
        val timeStr = SimpleDateFormat("HH:mm", ptLocale).format(now)

        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        runCatching { am.getMemoryInfo(memInfo) }
        val ramFreeMb = memInfo.availMem / (1024L * 1024L)
        val ramTotalMb = memInfo.totalMem / (1024L * 1024L)

        val storageFreeGb = runCatching {
            val stat = StatFs(Environment.getDataDirectory().path)
            stat.availableBytes.toDouble() / (1024.0 * 1024.0 * 1024.0)
        }.getOrDefault(0.0)

        val abis = Build.SUPPORTED_ABIS ?: emptyArray()
        val cpuAbi = abis.firstOrNull() ?: "unknown"
        val is32BitOnly = abis.none { it.contains("64") }

        return DeviceTelemetry(
            batteryPercent = pct,
            isCharging = isCharging,
            networkStatus = netLabel,
            wifiConnected = wifi,
            deviceModel = Build.MODEL ?: "Desconhecido",
            manufacturer = Build.MANUFACTURER ?: "Android",
            androidVersion = Build.VERSION.RELEASE ?: "?",
            sdkInt = Build.VERSION.SDK_INT,
            dateFormatted = dateStr,
            timeFormatted = timeStr,
            ramFreeMb = ramFreeMb,
            ramTotalMb = ramTotalMb,
            storageFreeGb = storageFreeGb,
            cpuAbi = cpuAbi,
            is32BitOnly = is32BitOnly
        )
    }

    override fun listLaunchableApps(): List<InstalledAppInfo> {
        val pm = context.packageManager
        val mainIntent = Intent(Intent.ACTION_MAIN, null).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val resolved: List<ResolveInfo> = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.queryIntentActivities(
                    mainIntent,
                    PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_ALL.toLong())
                )
            } else {
                @Suppress("DEPRECATION")
                pm.queryIntentActivities(mainIntent, PackageManager.MATCH_ALL)
            }
        }.getOrDefault(emptyList())

        return resolved
            .mapNotNull { info ->
                val act = info.activityInfo ?: return@mapNotNull null
                val label = runCatching { info.loadLabel(pm).toString() }
                    .getOrDefault(act.packageName)
                    .ifBlank { act.packageName }
                InstalledAppInfo(
                    label = label,
                    packageName = act.packageName,
                    activityName = act.name
                )
            }
            .distinctBy { it.packageName }
            .sortedBy { it.label.lowercase(Locale.ROOT) }
    }

    override fun openAppByNameOrPackage(query: String): ActionExecutionResult {
        val clean = normalizeText(query)
        if (clean.isBlank()) {
            return ActionExecutionResult(false, "Indique o nome da aplicação que pretende abrir.")
        }

        // First check direct Portuguese system/popular aliases
        val aliasResult = tryKnownAliases(clean)
        if (aliasResult != null) return aliasResult

        val apps = listLaunchableApps()
        val match = findBestAppMatch(clean, apps)
            ?: return ActionExecutionResult(
                false,
                "Não encontrei a aplicação \"$query\" instalada neste dispositivo. Pode consultar a lista completa em Sistema > Controlos."
            )

        return launchMatchedApp(match)
    }

    private fun tryKnownAliases(clean: String): ActionExecutionResult? {
        return when {
            clean == "calculadora" || clean == "calculator" ->
                openAppCategoryOrAlias(Intent.CATEGORY_APP_CALCULATOR, "calculadora", "calculator", "calc")
            clean == "relogio" || clean == "alarmes" || clean == "despertador" || clean == "clock" ->
                openClockOrAlarms()
            clean == "mensagens" || clean == "sms" || clean == "messages" ->
                openAppCategoryOrAlias(Intent.CATEGORY_APP_MESSAGING, "mensagens", "messages", "sms")
            clean == "musica" || clean == "music" ->
                openAppCategoryOrAlias(Intent.CATEGORY_APP_MUSIC, "musica", "music", "yt music", "spotify")
            clean == "email" || clean == "correio" || clean == "mail" ->
                openAppCategoryOrAlias(Intent.CATEGORY_APP_EMAIL, "gmail", "email", "mail", "outlook")
            clean == "calendario" || clean == "calendar" ->
                openCalendar()
            clean == "ficheiros" || clean == "arquivos" || clean == "files" || clean == "gestor de ficheiros" ->
                launchFirstMatchingApp("files", "ficheiros", "arquivos", "documentsui")
            clean == "whatsapp" || clean == "whats app" || clean == "zap" ->
                launchByPackageOrAlias("com.whatsapp", "WhatsApp", "whatsapp")
            clean == "instagram" || clean == "insta" ->
                launchByPackageOrAlias("com.instagram.android", "Instagram", "instagram")
            clean == "tiktok" || clean == "tik tok" ->
                launchByPackageOrAlias("com.zhiliaoapp.musically", "TikTok", "tiktok")
            clean == "facebook" || clean == "face" ->
                launchByPackageOrAlias("com.facebook.katana", "Facebook", "facebook")
            clean == "spotify" ->
                launchByPackageOrAlias("com.spotify.music", "Spotify", "spotify")
            clean == "play store" || clean == "playstore" || clean == "loja" ->
                launchByPackageOrAlias("com.android.vending", "Play Store", "play store", "vending")
            clean == "vidmate" || clean == "vid mate" ->
                openVidMate("")
            clean == "smart play" || clean == "smartplay" ->
                openSmartPlay()
            clean == "mapas" || clean == "google maps" || clean == "maps" ->
                launchByPackageOrAlias("com.google.android.apps.maps", "Google Maps", "maps", "mapas")
            clean == "chrome" ->
                launchByPackageOrAlias("com.android.chrome", "Chrome", "chrome")
            else -> null
        }
    }

    private fun launchByPackageOrAlias(packageName: String, displayName: String, vararg aliases: String): ActionExecutionResult {
        val pm = context.packageManager
        val directIntent = pm.getLaunchIntentForPackage(packageName)
        if (directIntent != null) {
            directIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
            return startSafely(directIntent, "Aplicação $displayName iniciada.", displayName)
        }
        return launchFirstMatchingApp(*aliases)
            ?: ActionExecutionResult(false, "A aplicação $displayName não está instalada neste dispositivo.")
    }

    private fun launchFirstMatchingApp(vararg aliases: String): ActionExecutionResult? {
        val apps = listLaunchableApps()
        for (alias in aliases) {
            val normAlias = normalizeText(alias)
            val match = findBestAppMatch(normAlias, apps)
            if (match != null) {
                return launchMatchedApp(match)
            }
        }
        return null
    }

    private fun findBestAppMatch(cleanQuery: String, apps: List<InstalledAppInfo>): InstalledAppInfo? {
        val compactQuery = cleanQuery.replace(" ", "")
        // 1. Exact label match
        apps.firstOrNull { normalizeText(it.label) == cleanQuery }?.let { return it }
        // 2. Compact label match (e.g. "playstore" == "play store")
        apps.firstOrNull { normalizeText(it.label).replace(" ", "") == compactQuery }?.let { return it }
        // 3. Label starts with query
        apps.firstOrNull { normalizeText(it.label).startsWith(cleanQuery) }?.let { return it }
        // 4. Label contains query or package contains compact query
        apps.firstOrNull { app ->
            val labelNorm = normalizeText(app.label)
            val pkgNorm = normalizeText(app.packageName)
            labelNorm.contains(cleanQuery) ||
                labelNorm.replace(" ", "").contains(compactQuery) ||
                pkgNorm.contains(compactQuery)
        }?.let { return it }
        // 5. Query contains full app label (only if label >= 3 chars to avoid stray short matches)
        return apps.firstOrNull { app ->
            val labelNorm = normalizeText(app.label)
            labelNorm.length >= 3 && cleanQuery.contains(labelNorm)
        }
    }

    private fun launchMatchedApp(match: InstalledAppInfo): ActionExecutionResult {
        val pm = context.packageManager
        val explicitIntent = if (match.activityName.isNotBlank()) {
            Intent(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_LAUNCHER)
                component = ComponentName(match.packageName, match.activityName)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
            }
        } else {
            null
        }

        if (explicitIntent != null) {
            val res = startSafely(explicitIntent, "Aplicação ${match.label} iniciada.", match.label)
            if (res.success) return res
        }

        val pkgIntent = pm.getLaunchIntentForPackage(match.packageName)
            ?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
            ?: return ActionExecutionResult(false, "O sistema não disponibiliza arranque direto para ${match.label}.")

        return startSafely(pkgIntent, "Aplicação ${match.label} iniciada.", match.label)
    }

    private fun normalizeText(value: String): String {
        val nfd = Normalizer.normalize(value.trim().lowercase(Locale.ROOT), Normalizer.Form.NFD)
        return nfd.replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
            .replace(Regex("[^a-z0-9\\s._-]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    override fun openSystemSettings(section: String): ActionExecutionResult {
        val clean = normalizeText(section)
        if (clean.contains("bateria")) {
            return openBatteryOptimizationSettings()
        }
        if (clean.contains("notific")) {
            return openNotificationAccessSettings()
        }
        val action = when {
            clean.contains("wifi") || clean.contains("wi fi") -> Settings.ACTION_WIFI_SETTINGS
            clean.contains("bluetooth") -> Settings.ACTION_BLUETOOTH_SETTINGS
            clean.contains("device") || clean.contains("dispositivo") -> Settings.ACTION_DEVICE_INFO_SETTINGS
            clean.contains("som") || clean.contains("audio") -> Settings.ACTION_SOUND_SETTINGS
            clean.contains("ecra") || clean.contains("tela") || clean.contains("display") -> Settings.ACTION_DISPLAY_SETTINGS
            else -> Settings.ACTION_SETTINGS
        }
        return startSafely(
            Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            "Ecrã de definições ($section) aberto.",
            "Definições"
        )
    }

    override fun openCamera(): ActionExecutionResult {
        val stillIntent = Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val first = startSafely(stillIntent, "Câmara do sistema iniciada.", "Câmara")
        if (first.success) return first
        return launchFirstMatchingApp("camera", "camara")
            ?: ActionExecutionResult(false, "Não foi possível abrir a câmara neste dispositivo.")
    }

    override fun openGallery(): ActionExecutionResult {
        val categoryRes = openAppCategoryOrAlias(Intent.CATEGORY_APP_GALLERY, "galeria", "fotos", "photos", "gallery")
        if (categoryRes.success) return categoryRes
        return startSafely(
            Intent(Intent.ACTION_VIEW, MediaStore.Images.Media.EXTERNAL_CONTENT_URI)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            "Galeria aberta.",
            "Galeria"
        )
    }

    override fun openBrowser(url: String?): ActionExecutionResult {
        val target = url?.takeIf { it.startsWith("http") } ?: "https://www.google.com"
        return startSafely(
            Intent(Intent.ACTION_VIEW, Uri.parse(target)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            "Navegador aberto.",
            "Navegador"
        )
    }

    override fun openYouTube(query: String?): ActionExecutionResult {
        val uri = if (!query.isNullOrBlank()) {
            Uri.parse("https://www.youtube.com/results?search_query=${Uri.encode(query)}")
        } else {
            Uri.parse("https://www.youtube.com")
        }
        val ytIntent = Intent(Intent.ACTION_VIEW, uri).apply {
            setPackage("com.google.android.youtube")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val res = startSafely(ytIntent, "YouTube iniciado.", "YouTube")
        return if (res.success) res else startSafely(
            Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            "YouTube aberto no navegador.",
            "YouTube"
        )
    }

    override fun openPhoneDialer(number: String?): ActionExecutionResult {
        val cleanNum = number?.filter { it.isDigit() || it == '+' }.orEmpty()
        if (cleanNum.length >= 3 && hasPermission(Manifest.permission.CALL_PHONE)) {
            val callIntent = Intent(Intent.ACTION_CALL, Uri.parse("tel:$cleanNum")).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val direct = startSafely(
                callIntent,
                "A ligar diretamente para $cleanNum.",
                "Chamada"
            )
            if (direct.success) return direct
        }
        val uri = if (cleanNum.isNotBlank()) Uri.parse("tel:$cleanNum") else Uri.parse("tel:")
        val extraHint = if (cleanNum.length >= 3 && !hasPermission(Manifest.permission.CALL_PHONE)) {
            " (Conceda permissão de Telefone uma vez para ligar sem tocar.)"
        } else {
            ""
        }
        return startSafely(
            Intent(Intent.ACTION_DIAL, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            if (cleanNum.isNotBlank()) "Marcador preparado para $cleanNum.$extraHint" else "Aplicação de telefone aberta.",
            "Telefone"
        )
    }

    override fun prepareSms(number: String, body: String): ActionExecutionResult {
        val cleanNum = number.filter { it.isDigit() || it == '+' }
        val targetForDisplay = cleanNum.ifBlank { number }

        // 1. Send SMS silently in the background WITH real carrier sent/failure notification callback!
        if (cleanNum.length >= 6 && body.isNotBlank() && hasPermission(Manifest.permission.SEND_SMS)) {
            val msgText = body.trim()
            val sent = runCatching {
                val smsManager = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    context.getSystemService(SmsManager::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    SmsManager.getDefault()
                }
                val parts = smsManager.divideMessage(msgText)
                val baseCode = (System.currentTimeMillis() and 0xFFFF).toInt()
                if (parts.size > 1) {
                    val sentIntents = ArrayList<PendingIntent>(parts.size)
                    for (idx in parts.indices) {
                        val sentIntent = Intent(context, RaphaelSmsSentReceiver::class.java).apply {
                            action = RaphaelMessageNotifier.ACTION_SMS_SENT
                            putExtra(RaphaelMessageNotifier.EXTRA_RECIPIENT, number)
                            putExtra(RaphaelMessageNotifier.EXTRA_PREVIEW, msgText)
                            putExtra(RaphaelMessageNotifier.EXTRA_PART_INDEX, idx)
                            putExtra(RaphaelMessageNotifier.EXTRA_PART_COUNT, parts.size)
                        }
                        sentIntents.add(
                            PendingIntent.getBroadcast(
                                context,
                                baseCode + idx,
                                sentIntent,
                                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                            )
                        )
                    }
                    smsManager.sendMultipartTextMessage(cleanNum, null, parts, sentIntents, null)
                } else {
                    val sentIntent = Intent(context, RaphaelSmsSentReceiver::class.java).apply {
                        action = RaphaelMessageNotifier.ACTION_SMS_SENT
                        putExtra(RaphaelMessageNotifier.EXTRA_RECIPIENT, number)
                        putExtra(RaphaelMessageNotifier.EXTRA_PREVIEW, msgText)
                        putExtra(RaphaelMessageNotifier.EXTRA_PART_INDEX, 0)
                        putExtra(RaphaelMessageNotifier.EXTRA_PART_COUNT, 1)
                    }
                    val pi = PendingIntent.getBroadcast(
                        context,
                        baseCode,
                        sentIntent,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )
                    smsManager.sendTextMessage(cleanNum, null, msgText, pi, null)
                }
                true
            }.getOrDefault(false)
            if (sent) {
                return ActionExecutionResult(true, "SMS a enviar em segundo plano para $number — vou notificar quando a operadora confirmar o envio.")
            }
        }

        // 2. If user has a replyable SMS notification matching the target, reply without opening app
        if (body.isNotBlank() && RaphaelNotificationStore.isEnabled(context)) {
            val notif = RaphaelNotificationStore.findLatestReplyable(number.substringBefore("(").trim())
            if (notif != null) {
                val replyRes = RaphaelNotificationStore.sendReply(context, notif.key, body)
                if (replyRes.success) {
                    return ActionExecutionResult(true, "Mensagem enviada diretamente para ${notif.title} sem abrir a app!")
                }
            }
        }

        val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:${Uri.encode(targetForDisplay)}")).apply {
            if (body.isNotBlank()) putExtra("sms_body", body)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val hint = if (!hasPermission(Manifest.permission.SEND_SMS) && body.isNotBlank()) {
            " (Conceda permissão de SMS em Sistema > Permissões para enviar sem abrir a app.)"
        } else {
            ""
        }
        return startSafely(intent, "Mensagem SMS preparada para $targetForDisplay.$hint", "Mensagens")
    }

    override fun openWhatsAppChat(target: String, message: String): ActionExecutionResult {
        val cleanName = target.substringBefore("(").trim()
        val digits = target.filter { it.isDigit() }

        // 1. Send directly in the background via RemoteInput if there is an active notification!
        if (message.isNotBlank() && RaphaelNotificationStore.isEnabled(context)) {
            val notifByName = if (cleanName.isNotBlank()) RaphaelNotificationStore.findLatestReplyable(cleanName) else null
            val notifByDigits = if (notifByName == null && digits.length >= 6) {
                RaphaelNotificationStore.findLatestReplyable(digits.takeLast(6))
            } else null
            val matchedNotif = notifByName ?: notifByDigits
            if (matchedNotif != null) {
                val replyRes = RaphaelNotificationStore.sendReply(context, matchedNotif.key, message)
                if (replyRes.success) {
                    return ActionExecutionResult(
                        true,
                        "Mensagem enviada diretamente para ${matchedNotif.title} (${matchedNotif.appName}) sem abrir a app! Notificação enviada."
                    )
                }
            }
        }

        val encodedMsg = Uri.encode(message)
        val autoSendEnabled = message.isNotBlank() && WhatsAppAutoSendState.isServiceEnabled(context)
        if (autoSendEnabled) {
            WhatsAppAutoSendState.arm(
                ttlMs = 18_000L,
                returnToRaphael = true,
                target = cleanName.ifBlank { target },
                message = message
            )
        }
        val autoSuffix = if (autoSendEnabled) {
            " Envio automático armado — vou tocar em Enviar, notificar e voltar ao Raphael."
        } else if (message.isNotBlank()) {
            " (Ative 'Envio Rápido WhatsApp' em Sistema > Permissões para enviar e notificar sem tocar.)"
        } else {
            ""
        }
        if (digits.length >= 7) {
            val uri = Uri.parse("https://api.whatsapp.com/send?phone=$digits&text=$encodedMsg")
            val waIntent = Intent(Intent.ACTION_VIEW, uri).apply {
                setPackage("com.whatsapp")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val direct = startSafely(waIntent, "WhatsApp aberto para $target com mensagem pronta.$autoSuffix", "WhatsApp")
            if (direct.success) return direct
            val waBizIntent = Intent(Intent.ACTION_VIEW, uri).apply {
                setPackage("com.whatsapp.w4b")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val biz = startSafely(waBizIntent, "WhatsApp Business aberto para $target.$autoSuffix", "WhatsApp Business")
            if (biz.success) return biz
            WhatsAppAutoSendState.disarm()
            return startSafely(
                Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                "Ligação WhatsApp aberta no navegador para $target.",
                "WhatsApp Web"
            )
        }
        if (message.isNotBlank()) {
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, message)
                setPackage("com.whatsapp")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val res = startSafely(sendIntent, "Mensagem pronta no WhatsApp. Escolha o contacto ($target).$autoSuffix", "WhatsApp")
            if (res.success) return res
            val sendBiz = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, message)
                setPackage("com.whatsapp.w4b")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val bizRes = startSafely(sendBiz, "Mensagem pronta no WhatsApp Business. Escolha o contacto ($target).$autoSuffix", "WhatsApp Business")
            if (bizRes.success) return bizRes
        }
        WhatsAppAutoSendState.disarm()
        return launchByPackageOrAlias("com.whatsapp", "WhatsApp", "whatsapp")
    }

    override fun composeEmail(recipient: String, subject: String, body: String): ActionExecutionResult {
        val mailUri = if (recipient.contains("@")) {
            Uri.parse("mailto:${Uri.encode(recipient.trim())}")
        } else {
            Uri.parse("mailto:")
        }
        val intent = Intent(Intent.ACTION_SENDTO, mailUri).apply {
            if (recipient.contains("@")) putExtra(Intent.EXTRA_EMAIL, arrayOf(recipient.trim()))
            if (subject.isNotBlank()) putExtra(Intent.EXTRA_SUBJECT, subject)
            if (body.isNotBlank()) putExtra(Intent.EXTRA_TEXT, body)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val res = startSafely(intent, "E-mail preparado na sua aplicação de correio.", "E-mail")
        if (res.success) return res
        return openAppCategoryOrAlias(Intent.CATEGORY_APP_EMAIL, "gmail", "email", "mail", "outlook")
    }

    override fun toggleFlashlight(turnOn: Boolean?): ActionExecutionResult {
        return runCatching {
            val cm = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
            val cameraId = cm.cameraIdList.firstOrNull { id ->
                cm.getCameraCharacteristics(id).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            } ?: return ActionExecutionResult(false, "Este dispositivo não dispõe de lanterna/flash traseiro.")
            val targetState = turnOn ?: !flashlightOn
            cm.setTorchMode(cameraId, targetState)
            flashlightOn = targetState
            ActionExecutionResult(true, if (targetState) "Lanterna ligada." else "Lanterna desligada.")
        }.getOrElse { e ->
            ActionExecutionResult(false, "Não foi possível controlar a lanterna (${e.localizedMessage ?: "ocupada pelo sistema"}).")
        }
    }

    override fun adjustMediaVolume(delta: Int): ActionExecutionResult {
        return runCatching {
            val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            val direction = when {
                delta > 0 -> AudioManager.ADJUST_RAISE
                delta < 0 -> AudioManager.ADJUST_LOWER
                else -> AudioManager.ADJUST_SAME
            }
            val steps = kotlin.math.abs(delta).coerceIn(1, 5)
            repeat(steps) {
                am.adjustStreamVolume(AudioManager.STREAM_MUSIC, direction, AudioManager.FLAG_SHOW_UI)
            }
            val cur = am.getStreamVolume(AudioManager.STREAM_MUSIC)
            val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
            val pct = (cur * 100) / max
            ActionExecutionResult(true, "Volume multimédia ajustado para $pct%.")
        }.getOrElse {
            ActionExecutionResult(false, "Não foi possível ajustar o volume.")
        }
    }

    override fun setMediaMuted(muted: Boolean): ActionExecutionResult {
        return runCatching {
            val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            val flag = if (muted) AudioManager.ADJUST_MUTE else AudioManager.ADJUST_UNMUTE
            am.adjustStreamVolume(AudioManager.STREAM_MUSIC, flag, AudioManager.FLAG_SHOW_UI)
            ActionExecutionResult(true, if (muted) "Áudio multimédia silenciado." else "Som multimédia restaurado.")
        }.getOrElse {
            ActionExecutionResult(false, "Não foi possível alterar o modo silencioso.")
        }
    }

    override fun openCastSettings(): ActionExecutionResult {
        val castIntent = Intent(Settings.ACTION_CAST_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val res = startSafely(castIntent, "Painel de transmissão para TV/Ecrã aberto.", "Transmitir Ecrã")
        if (res.success) return res
        return openSystemSettings("bluetooth")
    }

    override fun getPairedBluetoothDeviceNames(): Pair<List<String>, ActionExecutionResult> {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            !hasPermission(Manifest.permission.BLUETOOTH_CONNECT)
        ) {
            return emptyList<String>() to ActionExecutionResult(
                success = false,
                message = "Permissão Bluetooth necessária para listar fones, colunas e TVs pareados.",
                requiresPermission = Manifest.permission.BLUETOOTH_CONNECT
            )
        }
        return runCatching {
            val btManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
            val adapter = btManager?.adapter
                ?: return emptyList<String>() to ActionExecutionResult(false, "Bluetooth não disponível neste dispositivo.")
            if (!adapter.isEnabled) {
                return emptyList<String>() to ActionExecutionResult(false, "O Bluetooth está desligado. Ative-o para ver os aparelhos pareados.")
            }
            @Suppress("MissingPermission")
            val names = adapter.bondedDevices
                ?.mapNotNull { it.name?.takeIf(String::isNotBlank) }
                ?.distinct()
                ?.sorted()
                .orEmpty()
            val msg = if (names.isEmpty()) {
                "Nenhum aparelho Bluetooth pareado encontrado."
            } else {
                "Encontrados ${names.size} aparelho(s) Bluetooth pareado(s): ${names.joinToString(", ")}."
            }
            names to ActionExecutionResult(true, msg)
        }.getOrElse {
            emptyList<String>() to ActionExecutionResult(false, "Não foi possível ler os dispositivos Bluetooth pareados.")
        }
    }

    override fun openSmartHomeAppOrFallback(preferredKeyword: String): ActionExecutionResult {
        val kw = normalizeText(preferredKeyword)
        val candidates = listOf(
            "com.google.android.apps.chromecast.app" to "Google Home",
            "com.samsung.android.oneconnect" to "SmartThings",
            "com.lgeha.nuts" to "LG ThinQ",
            "com.tuya.smart" to "Tuya Smart",
            "com.amazon.dee.app" to "Amazon Alexa"
        )
        val ordered = if (kw.isNotBlank()) {
            candidates.sortedByDescending { (pkg, name) ->
                if (normalizeText(name).contains(kw) || pkg.contains(kw)) 1 else 0
            }
        } else {
            candidates
        }
        val pm = context.packageManager
        for ((pkg, label) in ordered) {
            val intent = pm.getLaunchIntentForPackage(pkg)
            if (intent != null) {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
                return startSafely(intent, "Aplicação de casa inteligente $label aberta.", label)
            }
        }
        return openCastSettings().let {
            ActionExecutionResult(
                it.success,
                "Nenhuma app de casa inteligente (Google Home, SmartThings, LG ThinQ, Tuya ou Alexa) instalada. Abri as definições de transmissão/Bluetooth para ligar TVs, colunas ou fones."
            )
        }
    }

    override fun openCalendar(): ActionExecutionResult {
        val catRes = openAppCategoryOrAlias(Intent.CATEGORY_APP_CALENDAR, "calendario", "calendar")
        if (catRes.success) return catRes
        val intent = Intent(Intent.ACTION_VIEW).apply {
            data = CalendarContract.CONTENT_URI.buildUpon().appendPath("time").build()
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return startSafely(intent, "Calendário aberto.", "Calendário")
    }

    override fun openClockOrAlarms(): ActionExecutionResult {
        val showAlarms = Intent(AlarmClock.ACTION_SHOW_ALARMS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val res = startSafely(showAlarms, "Aplicação de Relógio e Alarmes aberta.", "Relógio")
        if (res.success) return res
        return launchFirstMatchingApp("relogio", "clock", "alarme", "deskclock")
            ?: ActionExecutionResult(false, "Não encontrei a aplicação de Relógio instalada.")
    }

    override fun setSystemAlarm(hour: Int, minute: Int, label: String): ActionExecutionResult {
        val safeHour = hour.coerceIn(0, 23)
        val safeMin = minute.coerceIn(0, 59)
        val intent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
            putExtra(AlarmClock.EXTRA_HOUR, safeHour)
            putExtra(AlarmClock.EXTRA_MINUTES, safeMin)
            putExtra(AlarmClock.EXTRA_MESSAGE, label.ifBlank { "Alarme Raphael" })
            putExtra(AlarmClock.EXTRA_SKIP_UI, true)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val formatted = String.format(Locale.ROOT, "%02d:%02d", safeHour, safeMin)
        return startSafely(intent, "Alarme do sistema programado para as $formatted ($label).", "Alarme $formatted")
    }

    override fun setSystemTimer(seconds: Int, label: String): ActionExecutionResult {
        val safeSec = seconds.coerceIn(1, 86_400)
        val intent = Intent(AlarmClock.ACTION_SET_TIMER).apply {
            putExtra(AlarmClock.EXTRA_LENGTH, safeSec)
            putExtra(AlarmClock.EXTRA_MESSAGE, label.ifBlank { "Temporizador Raphael" })
            putExtra(AlarmClock.EXTRA_SKIP_UI, true)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val min = safeSec / 60
        val rem = safeSec % 60
        val desc = if (min > 0 && rem == 0) "$min minuto(s)" else "$safeSec segundo(s)"
        return startSafely(intent, "Temporizador do sistema iniciado para $desc.", "Temporizador")
    }

    override fun openAppCategoryOrAlias(category: String, vararg aliases: String): ActionExecutionResult {
        val selectorIntent = runCatching {
            Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, category).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
            }
        }.getOrNull()

        if (selectorIntent != null) {
            val res = startSafely(selectorIntent, "Aplicação iniciada.", aliases.firstOrNull() ?: "Aplicação")
            if (res.success) return res
        }

        return launchFirstMatchingApp(*aliases)
            ?: ActionExecutionResult(
                false,
                "Não encontrei nenhuma aplicação compatível instalada (${aliases.firstOrNull() ?: category})."
            )
    }

    override fun isIgnoringBatteryOptimizations(): Boolean {
        val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
        return pm.isIgnoringBatteryOptimizations(context.packageName)
    }

    override fun openBatteryOptimizationSettings(): ActionExecutionResult {
        val intent = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return startSafely(
            intent,
            "Definições de otimização de bateria abertas. Selecione \"Todas as aplicações\" > Raphael AI > Não otimizar.",
            "Otimização de Bateria"
        )
    }

    override fun searchContacts(query: String): Pair<List<ContactMatch>, ActionExecutionResult> {
        if (!hasPermission(Manifest.permission.READ_CONTACTS)) {
            return emptyList<ContactMatch>() to ActionExecutionResult(
                success = false,
                message = "Permissão READ_CONTACTS necessária para consultar contactos.",
                requiresPermission = Manifest.permission.READ_CONTACTS
            )
        }
        val matches = mutableListOf<ContactMatch>()
        runCatching {
            val cursor = context.contentResolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                arrayOf(
                    ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                    ContactsContract.CommonDataKinds.Phone.NUMBER
                ),
                "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} LIKE ?",
                arrayOf("%$query%"),
                null
            )
            cursor?.use { c ->
                val nameIdx = c.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
                val numIdx = c.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
                while (c.moveToNext() && matches.size < 10) {
                    val name = if (nameIdx >= 0) c.getString(nameIdx).orEmpty() else ""
                    val num = if (numIdx >= 0) c.getString(numIdx).orEmpty() else ""
                    if (name.isNotBlank() && num.isNotBlank()) {
                        matches.add(ContactMatch(name, num))
                    }
                }
            }
        }
        val msg = if (matches.isNotEmpty()) {
            "Encontrados ${matches.size} contacto(s) para \"$query\"."
        } else {
            "Nenhum contacto encontrado para \"$query\"."
        }
        return matches to ActionExecutionResult(true, msg)
    }

    override fun hasPermission(permission: String): Boolean {
        return ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
    }

    override fun openAppPermissionSettings(): ActionExecutionResult {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", context.packageName, null)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return startSafely(intent, "Definições de permissões da aplicação abertas.", "Permissões")
    }

    override fun openNotificationAccessSettings(): ActionExecutionResult {
        val intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return startSafely(intent, "Definições de acesso a notificações abertas.", "Notificações")
    }

    override fun openExactAlarmSettings(): ActionExecutionResult {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                data = Uri.parse("package:${context.packageName}")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            startSafely(intent, "Definições de alarmes exatos abertas.", "Alarmes Exatos")
        } else {
            ActionExecutionResult(true, "Alarmes exatos já permitidos nesta versão do Android.")
        }
    }

    fun canScheduleExactAlarms(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        return am.canScheduleExactAlarms()
    }

    fun openPlayStoreSearch(query: String): ActionExecutionResult {
        val clean = query.trim()
        val uri = if (clean.isBlank()) {
            Uri.parse("market://home")
        } else {
            Uri.parse("market://search?q=${Uri.encode(clean)}&c=apps")
        }
        val marketIntent = Intent(Intent.ACTION_VIEW, uri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (marketIntent.resolveActivity(context.packageManager) != null) {
            return startSafely(
                marketIntent,
                "Play Store aberta${if (clean.isNotBlank()) " para \"$clean\"" else ""}. Por segurança do Android, confirme o toque em Instalar na loja.",
                "Play Store"
            )
        }
        val webIntent = Intent(
            Intent.ACTION_VIEW,
            Uri.parse("https://play.google.com/store/search?q=${Uri.encode(clean)}&c=apps")
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return startSafely(webIntent, "Página da Play Store aberta para \"$clean\".", "Play Store")
    }

    fun openVidMate(query: String = ""): ActionExecutionResult {
        val candidates = listOf("com.nemo.vidmate", "com.vidmate.video", "com.video.fun.app")
        for (pkg in candidates) {
            val launch = context.packageManager.getLaunchIntentForPackage(pkg)
            if (launch != null) {
                launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                return startSafely(launch, "VidMate aberto${if (query.isNotBlank()) " (pesquise: $query)" else ""}.", "VidMate")
            }
        }
        val byAlias = launchFirstMatchingApp("vidmate", "vid mate")
        if (byAlias != null) return byAlias
        return ActionExecutionResult(
            false,
            "VidMate não está instalado neste telemóvel. Por segurança do Android não posso instalar APKs silenciosamente; use a Play Store ou baixe do site oficial."
        )
    }

    fun openSmartPlay(): ActionExecutionResult {
        val byAlias = launchFirstMatchingApp("smart play", "smartplay")
        if (byAlias != null) return byAlias
        return openPlayStoreSearch("Smart Play")
    }

    fun isNotificationListenerEnabled(): Boolean =
        RaphaelNotificationStore.isEnabled(context)

    fun isWhatsAppAutoSendEnabled(): Boolean =
        WhatsAppAutoSendState.isServiceEnabled(context)

    fun openWhatsAppAutoSendSettings(): ActionExecutionResult {
        WhatsAppAutoSendState.openAccessibilitySettings(context)
        return ActionExecutionResult(true, "Definições de Acessibilidade abertas. Ative 'Raphael AI — Envio Rápido WhatsApp'.")
    }

    fun createSystemCalendarEvent(
        title: String,
        description: String = "",
        location: String = "",
        beginTimeMs: Long = System.currentTimeMillis() + 3_600_000L,
        durationMinutes: Int = 60
    ): ActionExecutionResult {
        val intent = Intent(Intent.ACTION_INSERT).apply {
            data = android.provider.CalendarContract.Events.CONTENT_URI
            putExtra(android.provider.CalendarContract.Events.TITLE, title.ifBlank { "Compromisso Raphael AI" })
            if (description.isNotBlank()) {
                putExtra(android.provider.CalendarContract.Events.DESCRIPTION, description)
            }
            if (location.isNotBlank()) {
                putExtra(android.provider.CalendarContract.Events.EVENT_LOCATION, location)
            }
            putExtra(android.provider.CalendarContract.EXTRA_EVENT_BEGIN_TIME, beginTimeMs)
            putExtra(android.provider.CalendarContract.EXTRA_EVENT_END_TIME, beginTimeMs + durationMinutes * 60_000L)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return startSafely(intent, "Evento '$title' preparado no Calendário.", "Calendário")
    }

    fun searchInstalledApps(query: String): List<InstalledAppInfo> {
        val q = query.trim().lowercase()
        val apps = listLaunchableApps()
        if (q.isBlank()) return apps.take(12)
        return apps.filter {
            it.label.lowercase().contains(q) || it.packageName.lowercase().contains(q)
        }
    }

    private fun isDeviceLocked(): Boolean {
        val km = context.getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager
        val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
        return km.isKeyguardLocked || !pm.isInteractive
    }

    private fun postActionShortcutNotification(intent: Intent, actionLabel: String) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && nm.getNotificationChannel(CHANNEL_ACTIONS_ID) == null) {
            nm.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_ACTIONS_ID,
                    context.getString(R.string.action_channel_name),
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = context.getString(R.string.action_channel_desc)
                }
            )
        }
        val pi = PendingIntent.getActivity(
            context,
            (System.currentTimeMillis() and 0x7FFF).toInt(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notif = NotificationCompat.Builder(context, CHANNEL_ACTIONS_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("RAPHAEL AI • Abrir $actionLabel")
            .setContentText("Toque para abrir $actionLabel imediatamente.")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pi)
            .build()
        runCatching { nm.notify(2044, notif) }
    }

    private fun startSafely(
        intent: Intent,
        successMessage: String,
        actionLabel: String = "Aplicação"
    ): ActionExecutionResult {
        val locked = isDeviceLocked()
        return try {
            val resolved = intent.resolveActivity(context.packageManager)
            if (resolved == null && intent.component == null) {
                return ActionExecutionResult(
                    false,
                    "Não encontrei nenhuma aplicação compatível para abrir \"$actionLabel\"."
                )
            }
            if (locked) {
                postActionShortcutNotification(intent, actionLabel)
                runCatching { context.startActivity(intent) }
                ActionExecutionResult(
                    true,
                    "O ecrã está bloqueado; preparei um atalho na notificação para abrir $actionLabel assim que desbloquear."
                )
            } else {
                context.startActivity(intent)
                ActionExecutionResult(true, successMessage)
            }
        } catch (e: SecurityException) {
            postActionShortcutNotification(intent, actionLabel)
            ActionExecutionResult(
                true,
                "O Android restringiu a abertura automática em segundo plano; deixei um atalho na notificação para abrir $actionLabel."
            )
        } catch (e: Exception) {
            ActionExecutionResult(
                false,
                "Não foi possível abrir \"$actionLabel\" (${e.localizedMessage ?: "atividade indisponível"})."
            )
        }
    }
}
