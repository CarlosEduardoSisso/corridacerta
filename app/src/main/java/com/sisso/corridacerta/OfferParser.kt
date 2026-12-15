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
    val isPreview: Boolean
)

object OfferParser {

    private val fareValueRegex = Regex("""(?<!\+)R\$\s*([\d.,]+)""")
    private val estRateRegex = Regex("""Est\.?\s*de\s*R\$\s*([\d.,]+)\s*/\s*km""", RegexOption.IGNORE_CASE)
    private val bonusRegex = Regex("""\+R\$\s*([\d.,]+)\s*inclu[ií]d[ao]""", RegexOption.IGNORE_CASE)
    private val ratingRegex = Regex("""^(\d[.,]\d+)\s*\((\d+)\)$""")
    // Aceita "15 min (3.2 km)", "15 minutos (3,2 km)" e também "1 h 10 min (45.0 km)"
    private val segmentRegex = Regex("""(?:(\d+)\s*h\s*)?(\d+)\s*min(?:utos)?\s*\(([\d.,]+)\s*km\)""", RegexOption.IGNORE_CASE)
    private val categoryRegex = Regex("""^(UberX|Priority|Comfort|Conforto|Black|UberXL|Bag|Van|Moto|Uber Moto|Flash|Uber Flash|Teen|Uber Teen|Envios).*$""", RegexOption.IGNORE_CASE)

    fun parse(rawText: String): RideOffer? {
        val lines = rawText.lines().map { it.trim() }.filter { it.isNotBlank() }
        if (lines.isEmpty()) return null

        val isPreview = lines.any { it.contains("Tenho interesse", ignoreCase = true) }
        val isAccept = lines.any { it.equals("Aceitar", ignoreCase = true) || it.contains("Aceitar corrida", ignoreCase = true) }
        if (!isPreview && !isAccept) return null

        // Não aborta mais se a Uber inventar uma categoria nova: assume "Uber" como padrão
        val category = lines.firstOrNull { categoryRegex.matches(it) } ?: "Uber"
        val isExclusivo = lines.any { it.contains("Exclusivo", ignoreCase = true) }
        val isVerificado = lines.any { it.contains("Verificado", ignoreCase = true) }

        // Pega o valor principal da corrida (ignorando "+R$" de bônus e "Est. de R$ .../km")
        val fareTotal = lines
            .filter { !it.contains("/km", ignoreCase = true) && !it.contains("inclu", ignoreCase = true) }
            .firstNotNullOfOrNull { fareValueRegex.find(it)?.groupValues?.get(1)?.let(::parseBRL) }
            ?: return null

        val estRateLine = lines.firstOrNull { it.contains("Est.", ignoreCase = true) && it.contains("/km", ignoreCase = true) }
        val estimatedRatePerKm = estRateLine?.let { estRateRegex.find(it)?.groupValues?.get(1) }?.let(::parseBRL)

        val bonusTotal = lines.mapNotNull { bonusRegex.find(it)?.groupValues?.get(1) }
            .mapNotNull(::parseBRL)
            .sum()

        val ratingMatch = lines.firstNotNullOfOrNull { ratingRegex.find(it) }
        val passengerRating = ratingMatch?.groupValues?.get(1)?.let(::parseBRL)
        val passengerRatingCount = ratingMatch?.groupValues?.get(2)?.toIntOrNull()

        val segmentIdxs = lines.indices.filter { segmentRegex.find(lines[it]) != null }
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
        val hours = m.groupValues[1].toDoubleOrNull() ?: 0.0
        val minutes = m.groupValues[2].toDoubleOrNull() ?: return null
        val km = parseKm(m.groupValues[3]) ?: return null
        return ((hours * 60.0) + minutes) to km
    }

    private fun parseBRL(raw: String): Double? =
        raw.trim().replace(".", "").replace(",", ".").toDoubleOrNull()

    private fun parseKm(raw: String): Double? =
        raw.trim().replace(",", ".").toDoubleOrNull()
}
