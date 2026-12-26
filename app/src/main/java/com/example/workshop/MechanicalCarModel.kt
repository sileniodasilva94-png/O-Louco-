package com.example.workshop

import androidx.annotation.DrawableRes
import androidx.compose.ui.graphics.Color
import com.example.R

enum class CarSystemPart(
    val id: String,
    val displayName: String,
    val functionSummary: String,
    val technicalSpecs: String,
    val accentColorHex: Long,
    @DrawableRes val referenceDrawableRes: Int,
    // Assembled position in car local space (X=front/back, Y=up/down, Z=left/right)
    val baseX: Float,
    val baseY: Float,
    val baseZ: Float,
    // Half-dimensions of the 3D bounding box
    val halfW: Float,
    val halfH: Float,
    val halfD: Float,
    // Direction vector when exploded / disassembled (floating in air!)
    val explodeX: Float,
    val explodeY: Float,
    val explodeZ: Float
) {
    MOTOR(
        id = "motor",
        displayName = "Motor",
        functionSummary = "Transforma combustível ou eletricidade em força para mover o carro inteiro.",
        technicalSpecs = "Posição dianteira/central • Sistema de refrigeração líquida • Gestão eletrónica.",
        accentColorHex = 0xFFFF595E,
        referenceDrawableRes = R.drawable.car_engine_v8_1798247578657,
        baseX = 1.05f, baseY = 0.08f, baseZ = 0f,
        halfW = 0.48f, halfH = 0.30f, halfD = 0.42f,
        explodeX = 1.15f, explodeY = 1.05f, explodeZ = 0f
    ),
    RODAS(
        id = "rodas",
        displayName = "Rodas e Pneus",
        functionSummary = "Conectam o carro ao asfalto, absorvem pequenos impactos e garantem tração e curvas seguras.",
        technicalSpecs = "4 conjuntos independentes • Liga leve forjada • Pneus de alta aderência.",
        accentColorHex = 0xFF38BDF8,
        referenceDrawableRes = R.drawable.car_brakes_wheel_1798247579914,
        baseX = 0f, baseY = -0.35f, baseZ = 0.92f,
        halfW = 0.34f, halfH = 0.34f, halfD = 0.16f,
        explodeX = 0f, explodeY = -0.42f, explodeZ = 1.25f
    ),
    FREIOS(
        id = "freios",
        displayName = "Freios",
        functionSummary = "Reduzem a velocidade e param o carro com precisão usando discos e pinças de alta pressão.",
        technicalSpecs = "Discos ventilados/cerâmicos nas 4 rodas • Pinças de 6 pistões • ABS.",
        accentColorHex = 0xFFFF006E,
        referenceDrawableRes = R.drawable.car_brakes_wheel_1798247579914,
        baseX = 1.25f, baseY = -0.32f, baseZ = 0.72f,
        halfW = 0.20f, halfH = 0.20f, halfD = 0.09f,
        explodeX = 0.75f, explodeY = -0.58f, explodeZ = 1.15f
    ),
    SUSPENSAO(
        id = "suspensao",
        displayName = "Suspensão",
        functionSummary = "Mantém as rodas firmes no chão, suaviza buracos e dá estabilidade ao fazer curvas.",
        technicalSpecs = "Molas helicoidais coilover • Amortecedores hidráulicos reguláveis.",
        accentColorHex = 0xFF00F5A0,
        referenceDrawableRes = R.drawable.car_brakes_wheel_1798247579914,
        baseX = -1.18f, baseY = -0.05f, baseZ = 0.65f,
        halfW = 0.14f, halfH = 0.32f, halfD = 0.14f,
        explodeX = -0.60f, explodeY = 0.65f, explodeZ = 1.05f
    ),
    CAMBIO(
        id = "cambio",
        displayName = "Câmbio",
        functionSummary = "Ajusta a força e a velocidade enviadas do motor para as rodas conforme o ritmo da condução.",
        technicalSpecs = "Transmissão automática sequencial de 8 marchas • Diferencial autoblocante.",
        accentColorHex = 0xFFFFB703,
        referenceDrawableRes = R.drawable.car_hero_holo_1798247578448,
        baseX = 0.35f, baseY = -0.18f, baseZ = 0f,
        halfW = 0.44f, halfH = 0.20f, halfD = 0.22f,
        explodeX = 0.15f, explodeY = -0.88f, explodeZ = 0f
    ),
    DIRECAO(
        id = "direcao",
        displayName = "Direção",
        functionSummary = "Permite ao motorista virar o volante e controlar exatamente o caminho das rodas dianteiras.",
        technicalSpecs = "Assistência elétrica progressiva • Coluna articulada de precisão.",
        accentColorHex = 0xFFA855F7,
        referenceDrawableRes = R.drawable.car_hero_holo_1798247578448,
        baseX = 0.56f, baseY = 0.32f, baseZ = -0.34f,
        halfW = 0.28f, halfH = 0.18f, halfD = 0.18f,
        explodeX = 0.85f, explodeY = 0.92f, explodeZ = -0.85f
    ),
    BATERIA(
        id = "bateria",
        displayName = "Bateria",
        functionSummary = "Fornece energia para ligar o motor, faróis, painel e sistemas elétricos/híbridos do carro.",
        technicalSpecs = "Bloco de íons de lítio refrigerado • Gestão térmica BMS de alta segurança.",
        accentColorHex = 0xFF00E5FF,
        referenceDrawableRes = R.drawable.car_hero_holo_1798247578448,
        baseX = -0.35f, baseY = -0.26f, baseZ = 0f,
        halfW = 0.72f, halfH = 0.12f, halfD = 0.56f,
        explodeX = -0.35f, explodeY = -1.12f, explodeZ = 0f
    ),
    PORTAS(
        id = "portas",
        displayName = "Portas",
        functionSummary = "Dão acesso seguro ao interior, protegem contra vento e chuva e reforçam a proteção lateral.",
        technicalSpecs = "Alumínio e fibra leve • Barras internas anti-impacto • Vidros acústicos.",
        accentColorHex = 0xFFFB7185,
        referenceDrawableRes = R.drawable.car_hero_holo_1798247578448,
        baseX = -0.05f, baseY = 0.25f, baseZ = 0.82f,
        halfW = 0.68f, halfH = 0.32f, halfD = 0.08f,
        explodeX = 0f, explodeY = 0.45f, explodeZ = 1.48f
    ),
    INTERIOR(
        id = "interior",
        displayName = "Interior",
        functionSummary = "Bancos, painel e controles onde o condutor e passageiros viajam com conforto e informação.",
        technicalSpecs = "Bancos ergonómicos desportivos • Ecrã central digital • Iluminação ambiente.",
        accentColorHex = 0xFF2DD4BF,
        referenceDrawableRes = R.drawable.car_hero_holo_1798247578448,
        baseX = -0.18f, baseY = 0.28f, baseZ = 0f,
        halfW = 0.68f, halfH = 0.30f, halfD = 0.58f,
        explodeX = -0.25f, explodeY = 1.25f, explodeZ = 0f
    )
}

enum class WheelStyleOption(val id: String, val label: String, val spokeCount: Int) {
    ESPORTIVA("ESPORTIVA", "Esportiva 5R", 5),
    TURBO("TURBO", "Turbo Aero", 10),
    OFFROAD("OFFROAD", "Off-Road", 6),
    CLASSICA("CLASSICA", "Clássica", 8)
}

enum class EngineTypeOption(val id: String, val label: String, val powerHp: String, val accentHex: Long) {
    V6_TURBO("V6_TURBO", "V6 Turbo", "480 CV", 0xFF38BDF8),
    V8_BITURBO("V8_BITURBO", "V8 Bi-Turbo", "720 CV", 0xFFFF595E),
    ELETRICO("ELETRICO", "Elétrico Dual", "900 CV", 0xFF00F5A0),
    HIBRIDO("HIBRIDO", "Híbrido Sport", "640 CV", 0xFFFFB703)
}

val CarPaintOptions = listOf(
    "#00D9FF" to "Ciano Stark",
    "#EF4444" to "Vermelho Mark",
    "#F59E0B" to "Ouro Iron",
    "#10B981" to "Verde Esmeralda",
    "#8B5CF6" to "Violeta Neon",
    "#F8FAFC" to "Branco Pérola"
)

data class Vec3(val x: Float, val y: Float, val z: Float)

object Car3DMath {
    /**
     * Rotates [p] around Y (yaw) and X (pitch) and projects to 2D canvas coordinates.
     * Returns Triple(screenX, screenY, depthZ).
     */
    fun project(
        p: Vec3,
        yawRad: Float,
        pitchRad: Float,
        scale: Float,
        centerX: Float,
        centerY: Float
    ): Triple<Float, Float, Float> {
        val cosY = kotlin.math.cos(yawRad)
        val sinY = kotlin.math.sin(yawRad)
        val cosX = kotlin.math.cos(pitchRad)
        val sinX = kotlin.math.sin(pitchRad)

        val x1 = p.x * cosY + p.z * sinY
        val z1 = -p.x * sinY + p.z * cosY
        val y2 = p.y * cosX - z1 * sinX
        val z2 = p.y * sinX + z1 * cosX

        val cameraDist = 5.6f
        val perspective = cameraDist / (cameraDist + z2).coerceAtLeast(1.6f)
        val sx = centerX + x1 * scale * perspective
        val sy = centerY - y2 * scale * perspective
        return Triple(sx, sy, z2)
    }

    /** Computes the animated exploded center position for a car part (0 = assembled, 1 = floating apart). */
    fun explodedCenter(part: CarSystemPart, explodedFactor: Float, phaseOffset: Float = 0f): Vec3 {
        val t = explodedFactor.coerceIn(0f, 1f)
        return Vec3(
            x = part.baseX + part.explodeX * t,
            y = part.baseY + part.explodeY * t + (if (t > 0.05f) phaseOffset * t else 0f),
            z = part.baseZ + part.explodeZ * t
        )
    }

    fun parseCarColor(hex: String): Color =
        runCatching { Color(android.graphics.Color.parseColor(hex)) }.getOrDefault(Color(0xFF00D9FF))
}
