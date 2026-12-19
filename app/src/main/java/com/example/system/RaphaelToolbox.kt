package com.example.system

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import com.example.core.ActionExecutionResult
import java.io.File
import java.io.FileOutputStream
import java.security.SecureRandom
import kotlin.math.pow

/**
 * Pure local utility toolbox providing fast, 32-bit-friendly real features:
 * calculator, unit/currency converter, secure password generator, jokes,
 * daily quotes, auto-memory fact extraction, and real PDF/TXT file export.
 */
object RaphaelToolbox {

    private val random = SecureRandom()

    private val offlineJokes = listOf(
        "Porque é que o programador levou um casaco para a aula? Porque o código estava cheio de bugs a congelar.",
        "Qual é o café preferido do computador? Java.",
        "O que diz um bit para o outro bit? Encontramo-nos no byte.",
        "Porque é que o livro de matemática estava triste? Porque tinha muitos problemas.",
        "Um átomo perdeu um eletrão e o outro perguntou: Tens a certeza? Ele respondeu: Tenho, sou positivo.",
        "O que é um ponto vermelho no meio do mar? Uma lagosta com vergonha.",
        "Porque é que o computador foi ao médico? Porque apanhou um vírus.",
        "Qual é a diferença entre uma pizza e uma opinião? A pizza toda a gente quer pedir.",
        "O que o zero disse ao oito? Belo cinto!",
        "Porque é que o telemóvel usa óculos? Porque perdeu os contactos.",
        "Como se chama um peixe sem olhos? Pxe.",
        "Porque é que o Wi-Fi se casou com o Bluetooth? Porque tiveram uma ótima ligação.",
        "O que faz uma vaca no espaço? Produz leite condensado nas estrelas.",
        "Porque é que a bateria nunca discute? Porque sabe quando recarregar.",
        "Qual é o animal mais antigo? A zebra, porque está a preto e branco."
    )

    private val motivationQuotes = listOf(
        "Disciplina supera a motivação nos dias difíceis.",
        "Cada grande sistema começa por um único passo bem executado.",
        "O silêncio da preparação vence o barulho da pressa.",
        "Consistência pequena todos os dias constrói resultados gigantes.",
        "Se falhou uma vez, o erro é apenas dados para a próxima versão.",
        "Mantenha o foco no essencial e deixe o resto para depois.",
        "Aprender todos os dias é a forma mais rápida de evoluir.",
        "Clareza de objetivo transforma esforço em progresso real."
    )

    fun randomJoke(): String = offlineJokes[random.nextInt(offlineJokes.size)]

    fun randomMotivation(): String = motivationQuotes[random.nextInt(motivationQuotes.size)]

    fun generateSecurePassword(length: Int = 16, includeSymbols: Boolean = true): String {
        val safeLen = length.coerceIn(8, 32)
        val base = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnpqrstuvwxyz23456789"
        val pool = if (includeSymbols) "$base!@#$%&*_-+=" else base
        return buildString(safeLen) {
            repeat(safeLen) {
                append(pool[random.nextInt(pool.length)])
            }
        }
    }

    /**
     * Safe recursive-descent math evaluator supporting +, -, *, /, ^, %, parentheses, decimals.
     */
    fun evaluateMath(expression: String): Result<Double> = runCatching {
        val expr = expression
            .replace(",", ".")
            .replace("x", "*", ignoreCase = true)
            .replace("×", "*")
            .replace("÷", "/")
            .replace(" ", "")
        require(expr.isNotBlank()) { "Expressão vazia" }
        MathParser(expr).parse()
    }

    private class MathParser(private val s: String) {
        private var pos = -1
        private var ch = 0

        private fun nextChar() {
            ch = if (++pos < s.length) s[pos].code else -1
        }

        private fun eat(charToEat: Int): Boolean {
            while (ch == ' '.code) nextChar()
            if (ch == charToEat) {
                nextChar()
                return true
            }
            return false
        }

        fun parse(): Double {
            nextChar()
            val x = parseExpression()
            if (pos < s.length) throw IllegalArgumentException("Símbolo inválido: '${ch.toChar()}'")
            return x
        }

        private fun parseExpression(): Double {
            var x = parseTerm()
            while (true) {
                when {
                    eat('+'.code) -> x += parseTerm()
                    eat('-'.code) -> x -= parseTerm()
                    else -> return x
                }
            }
        }

        private fun parseTerm(): Double {
            var x = parseFactor()
            while (true) {
                when {
                    eat('*'.code) -> x *= parseFactor()
                    eat('/'.code) -> {
                        val d = parseFactor()
                        if (d == 0.0) throw ArithmeticException("Divisão por zero")
                        x /= d
                    }
                    eat('%'.code) -> x %= parseFactor()
                    else -> return x
                }
            }
        }

        private fun parseFactor(): Double {
            if (eat('+'.code)) return parseFactor()
            if (eat('-'.code)) return -parseFactor()
            var x: Double
            val startPos = pos
            if (eat('('.code)) {
                x = parseExpression()
                if (!eat(')'.code)) throw IllegalArgumentException("Parêntese não fechado")
            } else if ((ch in '0'.code..'9'.code) || ch == '.'.code) {
                while ((ch in '0'.code..'9'.code) || ch == '.'.code) nextChar()
                x = s.substring(startPos, pos).toDouble()
            } else {
                throw IllegalArgumentException("Número esperado")
            }
            if (eat('^'.code)) x = x.pow(parseFactor())
            return x
        }
    }

    fun convertUnit(value: Double, type: String): String {
        return when (type) {
            "KM_MI" -> "%.2f km = %.2f milhas".format(value, value * 0.621371)
            "M_CM" -> "%.2f m = %.1f cm".format(value, value * 100.0)
            "KG_LB" -> "%.2f kg = %.2f lb".format(value, value * 2.20462)
            "C_F" -> "%.1f °C = %.1f °F".format(value, value * 9.0 / 5.0 + 32.0)
            "MB_GB" -> "%.2f MB = %.3f GB".format(value, value / 1024.0)
            "USD_EUR_REF" -> "%.2f USD ≈ %.2f EUR (ref.)".format(value, value * 0.92)
            "EUR_BRL_REF" -> "%.2f EUR ≈ %.2f BRL (ref.)".format(value, value * 6.0)
            else -> "%.2f".format(value)
        }
    }

    /**
     * Extracts personal facts/preferences from natural Portuguese sentences
     * so Raphael continuously learns from conversations.
     */
    fun extractLearnableFact(userMessage: String): Pair<String, String>? {
        val clean = userMessage.trim()
        if (clean.length < 10 || clean.length > 260) return null
        val patterns = listOf(
            Regex("(?i)^(?:eu\\s+)?(gosto de|adoro|prefiro|amo)\\s+(.+)$") to "PREFERENCIA",
            Regex("(?i)^(?:o\\s+)?(meu nome e|meu nome é|chamo-me|sou o|sou a)\\s+(.+)$") to "FATO",
            Regex("(?i)^(?:eu\\s+)?(moro em|vivo em|trabalho com|trabalho na|trabalho no|estudo)\\s+(.+)$") to "FATO",
            Regex("(?i)^(?:meu aniversario|meu aniversário|minha cor favorita|meu prato favorito|meu filme favorito)\\s+(?:e|é)\\s+(.+)$") to "PREFERENCIA"
        )
        for ((regex, category) in patterns) {
            val match = regex.find(clean)
            if (match != null && !clean.endsWith("?")) {
                val title = clean.take(44)
                return category to "$title|$clean"
            }
        }
        return null
    }

    fun normalizeUrl(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isBlank()) return "https://www.google.com"
        if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) return trimmed
        if (trimmed.contains(".") && !trimmed.contains(" ")) return "https://$trimmed"
        return "https://www.google.com/search?q=${Uri.encode(trimmed)}"
    }

    fun shareText(context: Context, title: String, text: String): ActionExecutionResult {
        return runCatching {
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, title)
                putExtra(Intent.EXTRA_TEXT, text)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val chooser = Intent.createChooser(intent, "Partilhar com...").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            ActionExecutionResult(true, "Painel de partilha aberto.")
        }.getOrElse {
            ActionExecutionResult(false, "Não foi possível abrir a partilha.")
        }
    }

    /**
     * Generates a real, multi-page PDF document using Android's native PdfDocument API
     * (zero external library bloat — ultra-light on 32-bit Android!) and opens share sheet.
     */
    fun exportTextToPdfAndShare(
        context: Context,
        title: String,
        content: String
    ): ActionExecutionResult {
        return runCatching {
            val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
            val safeName = title.lowercase()
                .replace(Regex("[^a-z0-9]+"), "_")
                .trim('_')
                .take(28)
                .ifBlank { "raphael_doc" }
            val outFile = File(exportDir, "${safeName}_${System.currentTimeMillis() % 10000}.pdf")

            val pageWidth = 595 // A4 points
            val pageHeight = 842
            val margin = 42f
            val contentWidth = (pageWidth - margin * 2).toInt()

            val pdf = PdfDocument()
            val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(0, 118, 168)
                textSize = 18f
                isFakeBoldText = true
            }
            val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(24, 30, 40)
                textSize = 11.5f
            }
            val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.GRAY
                textSize = 9f
            }

            val fullText = content.trim().ifBlank { "Documento vazio." }
            val layout = StaticLayout.Builder.obtain(fullText, 0, fullText.length, bodyPaint, contentWidth)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setLineSpacing(4f, 1.15f)
                .build()

            var lineIdx = 0
            var pageNum = 1
            while (lineIdx < layout.lineCount || pageNum == 1) {
                val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create()
                val page = pdf.startPage(pageInfo)
                val canvas = page.canvas
                canvas.drawColor(Color.WHITE)

                var y = margin
                if (pageNum == 1) {
                    canvas.drawText("RAPHAEL AI 1988004 — $title".take(54), margin, y + 18f, titlePaint)
                    y += 38f
                }

                val maxY = pageHeight - 48f
                canvas.save()
                canvas.translate(margin, y)
                var drawnBottom = 0f
                val startLineTop = if (lineIdx < layout.lineCount) layout.getLineTop(lineIdx) else 0
                while (lineIdx < layout.lineCount) {
                    val lineBottom = layout.getLineBottom(lineIdx) - startLineTop
                    if (y + lineBottom > maxY && lineIdx > 0) break
                    val start = layout.getLineStart(lineIdx)
                    val end = layout.getLineEnd(lineIdx)
                    val lineText = fullText.substring(start, end).trimEnd('\n')
                    canvas.drawText(lineText, 0f, (layout.getLineBaseline(lineIdx) - startLineTop).toFloat(), bodyPaint)
                    drawnBottom = lineBottom.toFloat()
                    lineIdx++
                }
                canvas.restore()

                canvas.drawText("Gerado por RAPHAEL AI (Silenio da Silva) • Página $pageNum", margin, pageHeight - 22f, footerPaint)
                pdf.finishPage(page)
                pageNum++
                if (drawnBottom == 0f && lineIdx >= layout.lineCount) break
                if (pageNum > 20) break
            }

            FileOutputStream(outFile).use { fos ->
                pdf.writeTo(fos)
            }
            pdf.close()

            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, title)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(Intent.createChooser(shareIntent, "Guardar ou partilhar PDF").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            })
            ActionExecutionResult(true, "PDF real criado (${outFile.name}) e pronto para guardar/partilhar.")
        }.getOrElse { e ->
            ActionExecutionResult(false, "Falha ao gerar PDF: ${e.localizedMessage ?: "erro desconhecido"}")
        }
    }

    fun exportTextFileAndShare(
        context: Context,
        fileName: String,
        content: String,
        mimeType: String = "text/plain"
    ): ActionExecutionResult {
        return runCatching {
            val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
            val outFile = File(exportDir, fileName)
            outFile.writeText(content, Charsets.UTF_8)
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = mimeType
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(Intent.createChooser(intent, "Exportar ficheiro").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            })
            ActionExecutionResult(true, "Ficheiro $fileName exportado e pronto para partilhar.")
        }.getOrElse { e ->
            ActionExecutionResult(false, "Falha ao exportar ficheiro: ${e.localizedMessage ?: "erro"}")
        }
    }

    fun clearAppTempCache(context: Context): Long {
        var freed = 0L
        fun deleteRecursive(f: File?) {
            if (f == null || !f.exists()) return
            if (f.isDirectory) {
                f.listFiles()?.forEach { deleteRecursive(it) }
            }
            val size = f.length()
            if (f.delete()) freed += size
        }
        context.cacheDir?.listFiles()?.forEach { deleteRecursive(it) }
        return freed
    }
}
