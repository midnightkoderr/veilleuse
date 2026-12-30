package com.veilleuse.core

/** The small sign at the bottom of a gauge. */
enum class GaugeSign { NONE, BOLT, DOWN, UP }

/** A ring that fills up. A null [fraction] means that something is going on, but not how far it is. */
data class Gauge(val fraction: Float?, val color: Int, val sign: GaugeSign, val label: String? = null)

/** A download or an upload, as its notification describes it. It has no name or text. */
data class Transfer(
    val key: String,
    val packageName: String,
    val fraction: Float?,
    val color: Int,
    val sign: GaugeSign,
    val updatedAt: Long,
)

/** Only words of the system language's most common apps can be known, so the app decides if there are none. */
fun transferSign(packageName: String, text: String): GaugeSign {
    val up = UPLOAD_WORDS.containsMatchIn(text)
    val down = DOWNLOAD_WORDS.containsMatchIn(text)
    return when {
        up && !down -> GaugeSign.UP
        down && !up -> GaugeSign.DOWN
        packageName in UPLOADERS -> GaugeSign.UP
        packageName in DOWNLOADERS -> GaugeSign.DOWN
        else -> GaugeSign.NONE
    }
}

/** The gauge to show if no notification is waiting. A transfer comes before the battery. */
fun gauge(transfers: List<Transfer>, battery: BatteryStatus, settings: LedSettings, now: Long): Gauge? {
    fun label(fraction: Float?) = fraction?.takeIf { settings.gaugePercent }?.let { "${(it * 100).toInt()}%" }
    // Paused downloads keep their notification, but they are no news.
    val transfer = transfers.filter { now - it.updatedAt < STALE_MS }.maxByOrNull { it.updatedAt }
    return when {
        settings.transferRing && transfer != null ->
            Gauge(transfer.fraction, transfer.color, transfer.sign, label(transfer.fraction))
        settings.chargingRing && battery.plugged -> {
            val fraction = battery.percent.coerceIn(0, 100) / 100f
            Gauge(fraction, chargeColor(battery.percent), GaugeSign.BOLT, label(fraction))
        }
        else -> null
    }
}

private fun chargeColor(percent: Int) = when {
    percent < 20 -> RED
    percent < 80 -> AMBER
    else -> GREEN
}

/**
 * The parts of a line from its start to [fraction], without the space for the sign in its middle.
 * [halfGap] is half of that space, compared to the length of the line.
 */
fun gaugeParts(fraction: Float, halfGap: Float): List<Pair<Float, Float>> {
    val end = fraction.coerceIn(0f, 1f)
    if (halfGap <= 0) return if (end > 0) listOf(0f to end) else emptyList()
    return listOf(0f to minOf(end, 0.5f - halfGap), 0.5f + halfGap to end).filter { (from, to) -> to > from }
}

private const val STALE_MS = 3 * 60_000L

private val UPLOAD_WORDS = Regex("upload|sending|hochladen|subiendo|envoi|enviando|अपलोड", RegexOption.IGNORE_CASE)
private val DOWNLOAD_WORDS =
    Regex("download|receiving|herunterladen|descargando|téléchargement|baixando|डाउनलोड", RegexOption.IGNORE_CASE)
private val UPLOADERS = setOf("com.google.android.apps.photos", "com.samsung.android.scloud")
private val DOWNLOADERS = setOf(
    "com.android.vending",
    "com.android.providers.downloads",
    "com.android.chrome",
    "org.mozilla.firefox",
    "com.brave.browser",
    "com.sec.android.app.sbrowser",
    "org.fdroid.fdroid",
)
