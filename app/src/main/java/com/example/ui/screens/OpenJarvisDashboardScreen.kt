package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.openjarvis.OpenJarvisConfigState
import com.example.openjarvis.TelemetrySample
import com.example.ui.theme.AbyssalVoid
import com.example.ui.theme.DeepSpaceSurface
import com.example.ui.theme.ElevatedHoloSurface
import com.example.ui.theme.HoloAmber
import com.example.ui.theme.HoloCrimson
import com.example.ui.theme.HoloCyan
import com.example.ui.theme.HoloEmerald
import com.example.ui.theme.HoloPanelBorder
import com.example.ui.theme.HoloViolet
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.util.Locale

@Composable
fun OpenJarvisDashboardScreen(
    config: OpenJarvisConfigState,
    telemetry: List<TelemetrySample>,
    batteryPercent: Int,
    thermalStatus: String,
    onOpenDrawer: () -> Unit,
    onRefresh: () -> Unit
) {
    val totalReqs = telemetry.size
    val totalTokens = telemetry.sumOf { it.promptTokens + it.completionTokens }
    val avgLatency = if (telemetry.isEmpty()) 0L else telemetry.map { it.latencyMs }.average().toLong()
    val totalEnergy = telemetry.sumOf { it.estimatedEnergyMwh }
    val energyPerResp = if (totalReqs == 0) 0.0 else totalEnergy / totalReqs
    val avgPowerW = if (totalReqs == 0) 0.4 else (energyPerResp * 3.6 / (avgLatency.coerceAtLeast(100) / 1000.0)).coerceIn(0.2, 8.5)

    val actualCost = telemetry.sumOf { it.estimatedCostBrl }
    val gptEst = (totalTokens / 1000.0) * 0.055
    val claudeEst = (totalTokens / 1000.0) * 0.068
    val geminiEst = (totalTokens / 1000.0) * 0.014
    val savedVsGpt = (gptEst - actualCost).coerceAtLeast(0.0)

    val modelStats = telemetry.groupBy { it.modelName }.map { (model, list) ->
        Triple(model, list.map { it.latencyMs }.average().toLong(), list.sumOf { it.estimatedCostBrl })
    }.sortedBy { it.second }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AbyssalVoid)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            IconButton(onClick = onOpenDrawer) { Icon(Icons.Default.Menu, contentDescription = "Menu", tint = TextPrimary) }
            Column(modifier = Modifier.weight(1f)) {
                Text("DASHBOARD SYSTEM", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, color = TextPrimary)
                Text("Energia, custo, velocidade e modelos em tempo real", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            }
            IconButton(onClick = onRefresh) { Icon(Icons.Default.Refresh, contentDescription = "Atualizar", tint = HoloCyan) }
        }

        Spacer(Modifier.height(12.dp))

        // SYSTEM KPI grid
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            DashKpiCard("Pedidos", "$totalReqs", "Feitos", HoloCyan, Modifier.weight(1f))
            DashKpiCard("Tokens", "$totalTokens", "Estimados", HoloViolet, Modifier.weight(1f))
            DashKpiCard("Resposta", "${avgLatency}ms", "Média", HoloEmerald, Modifier.weight(1f))
        }

        Spacer(Modifier.height(12.dp))

        // ENERGY panel
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = DeepSpaceSurface,
            modifier = Modifier.fillMaxWidth().border(1.dp, HoloPanelBorder, RoundedCornerShape(20.dp))
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Bolt, contentDescription = null, tint = HoloAmber, modifier = Modifier.size(22.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Energia & Estado Térmico", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = TextPrimary)
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    StatMini("Total gasto", "%.2f mWh".format(Locale.ROOT, totalEnergy), HoloAmber)
                    StatMini("Por resposta", "%.2f mWh".format(Locale.ROOT, energyPerResp), HoloCyan)
                    StatMini("Potência", "%.1f W".format(Locale.ROOT, avgPowerW), HoloViolet)
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    "Bateria: $batteryPercent% • Estado: $thermalStatus",
                    color = if (thermalStatus.startsWith("Quente")) HoloCrimson else HoloEmerald,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        // COST comparison panel
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = DeepSpaceSurface,
            modifier = Modifier.fillMaxWidth().border(1.dp, HoloPanelBorder, RoundedCornerShape(20.dp))
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Savings, contentDescription = null, tint = HoloEmerald, modifier = Modifier.size(22.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Comparação de Custo", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = TextPrimary)
                }
                Spacer(Modifier.height(10.dp))
                CostBarRow("Local (Raphael)", 0.0, claudeEst.coerceAtLeast(0.01), HoloEmerald)
                CostBarRow("Gemini", geminiEst, claudeEst.coerceAtLeast(0.01), HoloCyan)
                CostBarRow("GPT", gptEst, claudeEst.coerceAtLeast(0.01), HoloAmber)
                CostBarRow("Claude", claudeEst, claudeEst.coerceAtLeast(0.01), HoloViolet)
                Spacer(Modifier.height(8.dp))
                Text(
                    "Você economizou aprox. R$ %.3f usando roteamento inteligente.".format(Locale.ROOT, savedVsGpt),
                    color = HoloEmerald,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        // Real-time Speed & Energy charts
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = DeepSpaceSurface,
            modifier = Modifier.fillMaxWidth().border(1.dp, HoloPanelBorder, RoundedCornerShape(20.dp))
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Speed, contentDescription = null, tint = HoloCyan, modifier = Modifier.size(22.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Gráficos de Velocidade e Energia", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = TextPrimary)
                }
                Spacer(Modifier.height(10.dp))
                if (telemetry.isEmpty()) {
                    Text(
                        "Envie algumas perguntas ao Raphael para preencher os gráficos em tempo real.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                } else {
                    Text("Tempo de resposta (ms)", style = MaterialTheme.typography.labelSmall, color = HoloCyan)
                    MetricLineChart(telemetry.takeLast(14).map { it.latencyMs.toFloat() }, HoloCyan, Modifier.fillMaxWidth().height(92.dp))
                    Spacer(Modifier.height(10.dp))
                    Text("Energia estimada (mWh)", style = MaterialTheme.typography.labelSmall, color = HoloAmber)
                    MetricLineChart(telemetry.takeLast(14).map { it.estimatedEnergyMwh.toFloat() }, HoloAmber, Modifier.fillMaxWidth().height(92.dp))
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        // Model Comparison Table
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = DeepSpaceSurface,
            modifier = Modifier.fillMaxWidth().border(1.dp, HoloPanelBorder, RoundedCornerShape(20.dp))
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("Comparação de Modelos", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = TextPrimary)
                Spacer(Modifier.height(8.dp))
                Text("Modelo ativo: ${config.activeModelId} • Engine: ${config.activeEngine.label}", style = MaterialTheme.typography.bodySmall, color = HoloCyan)
                Spacer(Modifier.height(8.dp))
                if (modelStats.isEmpty()) {
                    Text("Sem histórico ainda — cada resposta entra aqui automaticamente.", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                } else {
                    modelStats.forEach { (name, lat, cost) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 6.dp)
                                .background(ElevatedHoloSurface, RoundedCornerShape(12.dp))
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(name, color = TextPrimary, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                            Text("${lat}ms", color = HoloCyan, style = MaterialTheme.typography.bodySmall)
                            Spacer(Modifier.width(12.dp))
                            Text("R$ %.3f".format(Locale.ROOT, cost), color = HoloEmerald, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun DashKpiCard(title: String, value: String, subtitle: String, color: Color, modifier: Modifier) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = DeepSpaceSurface,
        modifier = modifier.border(1.dp, color.copy(alpha = 0.45f), RoundedCornerShape(18.dp))
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(title, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
            Spacer(Modifier.height(4.dp))
            Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, color = color)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
        }
    }
}

@Composable
private fun StatMini(label: String, value: String, color: Color) {
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
        Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = color)
    }
}

@Composable
private fun CostBarRow(label: String, cost: Double, maxCost: Double, color: Color) {
    val ratio = (cost / maxCost).toFloat().coerceIn(0.03f, 1f)
    Column(modifier = Modifier.padding(vertical = 4.dp)) {
        Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
            Text(label, style = MaterialTheme.typography.bodySmall, color = TextPrimary)
            Text("R$ %.3f".format(Locale.ROOT, cost), style = MaterialTheme.typography.bodySmall, color = color, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(3.dp))
        Canvas(modifier = Modifier.fillMaxWidth().height(8.dp)) {
            drawRoundRect(color = ElevatedHoloSurface, cornerRadius = androidx.compose.ui.geometry.CornerRadius(12f, 12f))
            drawRoundRect(
                color = color,
                size = androidx.compose.ui.geometry.Size(size.width * ratio, size.height),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(12f, 12f)
            )
        }
    }
}

@Composable
private fun MetricLineChart(values: List<Float>, color: Color, modifier: Modifier) {
    Canvas(modifier = modifier.background(ElevatedHoloSurface, RoundedCornerShape(12.dp)).padding(8.dp)) {
        if (values.isEmpty()) return@Canvas
        val maxV = (values.maxOrNull() ?: 1f).coerceAtLeast(1f)
        val stepX = if (values.size <= 1) size.width else size.width / (values.size - 1)
        val path = Path()
        values.forEachIndexed { i, v ->
            val x = i * stepX
            val y = size.height - (v / maxV) * size.height * 0.88f - 4f
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            drawCircle(color, radius = 4f, center = Offset(x, y))
        }
        drawPath(path, color = color, style = Stroke(width = 3.5f, cap = StrokeCap.Round))
    }
}
