package com.sisso.corridacerta

data class RideOffer(
    val category: String,
    val isExclusivo: Boolean,
    val isVerificado: Boolean,
    val fareTotal: Double,
    val estimatedRatePerKm: Double?,
    val bonusIncluded: Double,
    val pickupMinutes: Double,
    val pickupKm: Double,
    val pickupAddress: String,
    val tripMinutes: Double,
    val tripKm: Double,
    val tripAddress: String,
    val passengerRating: Double?,
    val passengerRatingCount: Int?,
    val isPreview: Boolean // true = "Radar de Viagens" (Tenho interesse); false = oferta direta (Aceitar)
)

/**
 * Faz o parse a partir do texto puro que o AccessibilityService captura da
 * tela da Uber (uma lista de textos, um por linha). Baseado nos padrões
 * observados nas telas reais — não depende de resource-id, então tende a
 * sobreviver melhor a pequenas mudanças visuais da Uber. Se a Uber mudar o
 * texto dos rótulos, os regex abaixo precisam ser ajustados.
 */
object OfferParser {

    private val fareLineRegex = Regex("""^R\$\s*[\d.,]+$""")
    private val fareValueRegex = Regex("""R\$\s*([\d.,]+)""")
    private val estRateRegex = Regex("""Est\.?\s*de\s*R\$\s*([\d.,]+)\s*/\s*km""", RegexOption.IGNORE_CASE)
    private val bonusRegex = Regex("""\+R\$\s*([\d.,]+)\s*inclu[ií]d[ao]""", RegexOption.IGNORE_CASE)
    private val ratingRegex = Regex("""^(\d[\d,]*)\s*\((\d+)\)$""")
    private val segmentRegex = Regex("""^(\d+)\s*min(?:utos)?\s*\(([\d.,]+)\s*km\)$""", RegexOption.IGNORE_CASE)
    private val categoryRegex = Regex("""^(UberX|Priority|Comfort|Black|UberXL|Bag|Van)$""", RegexOption.IGNORE_CASE)

    fun parse(rawText: String): RideOffer? {
        val lines = rawText.lines().map { it.trim() }.filter { it.isNotBlank() }
        if (lines.isEmpty()) return null

        val isPreview = lines.any { it.equals("Tenho interesse", ignoreCase = true) }
        val isAccept = lines.any { it.equals("Aceitar", ignoreCase = true) }
        if (!isPreview && !isAccept) return null // não é uma tela de oferta de corrida

        val category = lines.firstOrNull { categoryRegex.matches(it) } ?: return null
        val isExclusivo = lines.any { it.equals("Exclusivo", ignoreCase = true) }
        val isVerificado = lines.any { it.equals("Verificado", ignoreCase = true) }

        val fareLine = lines.firstOrNull { fareLineRegex.matches(it) } ?: return null
        val fareTotal = fareValueRegex.find(fareLine)?.groupValues?.get(1)?.let(::parseBRL) ?: return null

        val estRateLine = lines.firstOrNull { it.contains("Est.", ignoreCase = true) && it.contains("/km") }
        val estimatedRatePerKm = estRateLine?.let { estRateRegex.find(it)?.groupValues?.get(1) }?.let(::parseBRL)

        val bonusTotal = lines.mapNotNull { bonusRegex.find(it)?.groupValues?.get(1) }
            .mapNotNull(::parseBRL)
            .sum()

        val ratingMatch = lines.firstNotNullOfOrNull { ratingRegex.find(it) }
        val passengerRating = ratingMatch?.groupValues?.get(1)?.let(::parseBRL)
        val passengerRatingCount = ratingMatch?.groupValues?.get(2)?.toIntOrNull()

        val segmentIdxs = lines.indices.filter { segmentRegex.matches(lines[it]) }
        if (segmentIdxs.size < 2) return null

        val (pickupMin, pickupKm) = parseSegment(lines[segmentIdxs[0]]) ?: return null
        val pickupAddress = lines.getOrNull(segmentIdxs[0] + 1) ?: ""

        val (tripMin, tripKm) = parseSegment(lines[segmentIdxs[1]]) ?: return null
        val tripAddress = lines.getOrNull(segmentIdxs[1] + 1) ?: ""

        return RideOffer(
            category = category,
            isExclusivo = isExclusivo,
            isVerificado = isVerificado,
            fareTotal = fareTotal,
            estimatedRatePerKm = estimatedRatePerKm,
            bonusIncluded = bonusTotal,
            pickupMinutes = pickupMin,
            pickupKm = pickupKm,
            pickupAddress = pickupAddress,
            tripMinutes = tripMin,
            tripKm = tripKm,
            tripAddress = tripAddress,
            passengerRating = passengerRating,
            passengerRatingCount = passengerRatingCount,
            isPreview = isPreview
        )
    }

    private fun parseSegment(line: String): Pair<Double, Double>? {
        val m = segmentRegex.find(line) ?: return null
        val minutes = m.groupValues[1].toDoubleOrNull() ?: return null
        val km = parseKm(m.groupValues[2]) ?: return null
        return minutes to km
    }

    // Dinheiro no app vem em formato BR: milhar com ponto, decimal com vírgula (R$ 1.234,56)
    private fun parseBRL(raw: String): Double? =
        raw.trim().replace(".", "").replace(",", ".").toDoubleOrNull()

    // Distâncias no app vêm com ponto decimal, sem separador de milhar (3.0 km)
    private fun parseKm(raw: String): Double? =
        raw.trim().replace(",", ".").toDoubleOrNull()
}
