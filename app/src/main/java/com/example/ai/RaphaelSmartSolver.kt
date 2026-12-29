package com.example.ai

import com.example.system.RaphaelToolbox
import java.text.Normalizer
import java.util.Locale
import kotlin.math.sqrt

data class LearnedRoutine(
    val trigger: String,
    val steps: List<String>
)

/**
 * Instant offline problem solver (natural Portuguese math, percentages, square roots,
 * common unit conversions) and persistent task/routine learning helper.
 */
object RaphaelSmartSolver {

    private fun normalize(text: String): String =
        Normalizer.normalize(text.trim(), Normalizer.Form.NFD)
            .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
            .lowercase(Locale.ROOT)
            .replace(Regex("\\s+"), " ")

    /**
     * Tries to solve math expressions, percentages, square roots, and unit conversions
     * written in either symbols or natural Portuguese.
     */
    fun trySolve(rawInput: String): String? {
        val norm = normalize(rawInput)
            .replace(Regex("^(rapha|raphael|rafael)[,:\\s]+"), "")
            .trim()

        // 1. Percentage of a value: "quanto é 20% de 500" / "15 por cento de 200"
        val pctMatch = Regex("(?:quanto e|quanto da|calcula|calcular|resolve|resolver)?\\s*([0-9]+(?:[.,][0-9]+)?)\\s*(?:%|por\\s*cento)\\s+de\\s+([0-9]+(?:[.,][0-9]+)?)").find(norm)
        if (pctMatch != null) {
            val pct = pctMatch.groupValues[1].replace(",", ".").toDoubleOrNull()
            val base = pctMatch.groupValues[2].replace(",", ".").toDoubleOrNull()
            if (pct != null && base != null) {
                val res = (pct / 100.0) * base
                return "${formatNum(pct)}% de ${formatNum(base)} = ${formatNum(res)}."
            }
        }

        // 1b. Discount / Increase: "desconto de 20% em 150" / "aumento de 10% em 200"
        val discMatch = Regex("(desconto|aumento|acrescer|acrescimo)\\s+(?:de\\s+)?([0-9]+(?:[.,][0-9]+)?)\\s*(?:%|por\\s*cento)\\s+(?:em|de|sobre)\\s+([0-9]+(?:[.,][0-9]+)?)").find(norm)
        if (discMatch != null) {
            val isDiscount = discMatch.groupValues[1] == "desconto"
            val pct = discMatch.groupValues[2].replace(",", ".").toDoubleOrNull()
            val base = discMatch.groupValues[3].replace(",", ".").toDoubleOrNull()
            if (pct != null && base != null) {
                val delta = (pct / 100.0) * base
                val total = if (isDiscount) base - delta else base + delta
                val label = if (isDiscount) "Desconto" else "Aumento"
                return "$label de ${formatNum(pct)}% em ${formatNum(base)}:\n• Parcela: ${formatNum(delta)}\n• Resultado final: ${formatNum(total)}."
            }
        }

        // 1c. Average: "media de 10, 20 e 30" / "media de 12 15 18"
        val avgMatch = Regex("(?:calcula\\s+a\\s+|qual\\s+e\\s+a\\s+)?media\\s+(?:de\\s+|entre\\s+)?([0-9.,\\se]+)").find(norm)
        if (avgMatch != null) {
            val nums = Regex("[0-9]+(?:[.,][0-9]+)?").findAll(avgMatch.groupValues[1])
                .mapNotNull { it.value.replace(",", ".").toDoubleOrNull() }
                .toList()
            if (nums.size >= 2) {
                val sum = nums.sum()
                val avg = sum / nums.size
                return "Média de ${nums.joinToString(", ") { formatNum(it) }}:\n• Soma: ${formatNum(sum)} ÷ ${nums.size}\n• Resultado: ${formatNum(avg)}."
            }
        }

        // 1d. Simple Rule of Three: "se 2 custa 10 quanto custa 5"
        val rule3Match = Regex("se\\s+([0-9]+(?:[.,][0-9]+)?)\\s+\\w+\\s+([0-9]+(?:[.,][0-9]+)?)\\s+quanto\\s+\\w+\\s+([0-9]+(?:[.,][0-9]+)?)").find(norm)
        if (rule3Match != null) {
            val a = rule3Match.groupValues[1].replace(",", ".").toDoubleOrNull()
            val b = rule3Match.groupValues[2].replace(",", ".").toDoubleOrNull()
            val c = rule3Match.groupValues[3].replace(",", ".").toDoubleOrNull()
            if (a != null && b != null && c != null && a != 0.0) {
                val res = (b * c) / a
                return "Regra de três:\n• (${formatNum(b)} × ${formatNum(c)}) ÷ ${formatNum(a)} = ${formatNum(res)}."
            }
        }

        // 2. Square root: "raiz de 81" / "raiz quadrada de 144"
        val sqrtMatch = Regex("raiz(?:\\s+quadrada)?\\s+de\\s+([0-9]+(?:[.,][0-9]+)?)").find(norm)
        if (sqrtMatch != null) {
            val v = sqrtMatch.groupValues[1].replace(",", ".").toDoubleOrNull()
            if (v != null && v >= 0.0) {
                return "√${formatNum(v)} = ${formatNum(sqrt(v))}."
            }
        }

        // 3. Common unit & digital storage conversions (canonicalized so mixed short/long forms always work)
        val unitMatch = Regex("([0-9]+(?:[.,][0-9]+)?)\\s*(gb|mb|kb|km|quilometros?|cm|centimetros?|metros?|m|kg|quilos?|gramas?|g|celsius|graus?|c|fahrenheit|f|horas?|h|minutos?|min|segundos?|seg|s)\\s+(?:em|para|pra)\\s+(gb|mb|kb|km|quilometros?|cm|centimetros?|metros?|m|kg|quilos?|gramas?|g|celsius|graus?|c|fahrenheit|f|horas?|h|minutos?|min|segundos?|seg|s)\\b").find(norm)
        if (unitMatch != null) {
            val v = unitMatch.groupValues[1].replace(",", ".").toDoubleOrNull()
            val from = canonicalUnit(unitMatch.groupValues[2])
            val to = canonicalUnit(unitMatch.groupValues[3])
            if (v != null && from != null && to != null) {
                val converted = convertUnit(v, from, to)
                if (converted != null) {
                    return "${formatNum(v)} ${unitMatch.groupValues[2]} = ${formatNum(converted.first)} ${converted.second}."
                }
            }
        }

        // 4. Natural Portuguese arithmetic words -> symbols
        val exprCandidate = norm
            .replace(Regex("^(?:quanto e|quanto da|calcula|calcular|resolve|resolver|faz a conta|conta de)\\s+"), "")
            .replace("mais", "+")
            .replace("menos", "-")
            .replace("vezes", "*")
            .replace("multiplicado por", "*")
            .replace("dividido por", "/")
            .replace("elevado a", "^")
            .replace("?", "")
            .trim()

        val hasBinaryOp = exprCandidate.any { it in "+-*/×÷^" } ||
            Regex("[0-9)]\\s*x\\s*[0-9(]", RegexOption.IGNORE_CASE).containsMatchIn(exprCandidate)
        if (exprCandidate.matches(Regex("[0-9+\\-*/×÷^().,\\sx]+")) &&
            hasBinaryOp &&
            exprCandidate.any { it.isDigit() }
        ) {
            val res = RaphaelToolbox.evaluateMath(exprCandidate)
            if (res.isSuccess) {
                val value = res.getOrThrow()
                if (!value.isNaN() && !value.isInfinite()) {
                    return "Cálculo: $exprCandidate = ${formatNum(value)}."
                }
            }
        }

        return null
    }

    private fun canonicalUnit(raw: String): String? = when (raw.lowercase(Locale.ROOT).trim()) {
        "km", "quilometro", "quilometros" -> "km"
        "m", "metro", "metros" -> "m"
        "cm", "centimetro", "centimetros" -> "cm"
        "kg", "quilo", "quilos" -> "kg"
        "g", "grama", "gramas" -> "g"
        "c", "celsius", "grau", "graus" -> "c"
        "f", "fahrenheit" -> "f"
        "h", "hora", "horas" -> "h"
        "min", "minuto", "minutos" -> "min"
        "s", "seg", "segundo", "segundos" -> "s"
        "gb" -> "gb"
        "mb" -> "mb"
        "kb" -> "kb"
        else -> null
    }

    private fun convertUnit(value: Double, from: String, to: String): Pair<Double, String>? {
        return when ("$from->$to") {
            "km->m" -> (value * 1000.0) to "metros"
            "m->km" -> (value / 1000.0) to "km"
            "km->cm" -> (value * 100_000.0) to "cm"
            "cm->km" -> (value / 100_000.0) to "km"
            "m->cm" -> (value * 100.0) to "cm"
            "cm->m" -> (value / 100.0) to "metros"
            "kg->g" -> (value * 1000.0) to "gramas"
            "g->kg" -> (value / 1000.0) to "kg"
            "c->f" -> (value * 9.0 / 5.0 + 32.0) to "°F"
            "f->c" -> ((value - 32.0) * 5.0 / 9.0) to "°C"
            "h->min" -> (value * 60.0) to "minutos"
            "min->h" -> (value / 60.0) to "horas"
            "h->s" -> (value * 3600.0) to "segundos"
            "s->h" -> (value / 3600.0) to "horas"
            "min->s" -> (value * 60.0) to "segundos"
            "s->min" -> (value / 60.0) to "minutos"
            "gb->mb" -> (value * 1024.0) to "MB"
            "mb->gb" -> (value / 1024.0) to "GB"
            "mb->kb" -> (value * 1024.0) to "KB"
            "kb->mb" -> (value / 1024.0) to "MB"
            "gb->kb" -> (value * 1024.0 * 1024.0) to "KB"
            "kb->gb" -> (value / (1024.0 * 1024.0)) to "GB"
            else -> null
        }
    }

    private fun formatNum(value: Double): String =
        if (value % 1.0 == 0.0) value.toLong().toString()
        else "%.4f".format(Locale.ROOT, value).trimEnd('0').trimEnd('.')

    /**
     * Parses commands like:
     * - "aprende que quando eu disser modo noite faz baixar volume e desligar lanterna"
     * - "memoriza rotina trabalho: briefing e abre whatsapp"
     */
    fun parseTeachRoutineCommand(rawInput: String): LearnedRoutine? {
        val trimmed = rawInput.trim()
        val norm = normalize(trimmed)

        val pattern1 = Regex("^(?:aprende|aprender|memoriza|memorizar|ensina|gravar)\\s+(?:que\\s+)?quando\\s+(?:eu\\s+)?(?:disser|falar|pedir)\\s+(.+?)\\s+(?:faz|faca|executa|execute|ativa|ative)\\s+(.+)$")
        val m1 = pattern1.find(norm)
        if (m1 != null) {
            val trigger = m1.groupValues[1].trim().trim('"', '\'')
            val steps = splitRoutineSteps(m1.groupValues[2])
            if (trigger.length >= 2 && steps.isNotEmpty()) {
                return LearnedRoutine(trigger = trigger, steps = steps)
            }
        }

        val pattern2 = Regex("^(?:aprende|memoriza|salva|cria|criar)\\s+(?:a\\s+)?(?:rotina|tarefa|atalho)\\s+([^:]+):\\s*(.+)$")
        val m2 = pattern2.find(norm)
        if (m2 != null) {
            val trigger = m2.groupValues[1].trim().trim('"', '\'')
            val steps = splitRoutineSteps(m2.groupValues[2])
            if (trigger.length >= 2 && steps.isNotEmpty()) {
                return LearnedRoutine(trigger = trigger, steps = steps)
            }
        }

        return null
    }

    fun splitRoutineSteps(rawSteps: String): List<String> =
        rawSteps.split(Regex("\\s+(?:e\\s+depois|depois|entao|e)\\s+|;|\\|"))
            .map { it.trim().trim('.') }
            .filter { it.length >= 2 }
            .take(5)

    fun formatRoutineStorage(steps: List<String>): String =
        steps.joinToString(" | ")
}
