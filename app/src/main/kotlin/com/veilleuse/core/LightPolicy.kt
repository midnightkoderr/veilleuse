package com.veilleuse.core

data class BatteryStatus(val percent: Int = 100, val plugged: Boolean = false)

data class Conditions(
    val hasSignals: Boolean,
    val battery: BatteryStatus,
    val minuteOfDay: Int,
    val inCall: Boolean,
)

enum class BlockReason { DISABLED, NOTHING_TO_SHOW, IN_CALL, BEDTIME, LOW_BATTERY }

/** Why the light has to stay off right now, or null if it may show. */
fun blockReason(settings: LedSettings, conditions: Conditions): BlockReason? = when {
    !settings.enabled -> BlockReason.DISABLED
    !conditions.hasSignals -> BlockReason.NOTHING_TO_SHOW
    conditions.inCall -> BlockReason.IN_CALL
    settings.bedtimeEnabled &&
        isBedtime(conditions.minuteOfDay, settings.bedtimeStart, settings.bedtimeEnd) -> BlockReason.BEDTIME
    !conditions.battery.plugged && conditions.battery.percent < settings.minBatteryPercent -> BlockReason.LOW_BATTERY
    else -> null
}

private const val DAY_MINUTES = 24 * 60

/** Compares the time since bedtime began with its length, so midnight needs no special case. */
fun isBedtime(minuteOfDay: Int, start: Int, end: Int): Boolean =
    (minuteOfDay - start).mod(DAY_MINUTES) < (end - start).mod(DAY_MINUTES)

internal const val RED = 0xFFFF1744.toInt()
internal const val AMBER = 0xFFFF9100.toInt()
internal const val GREEN = 0xFF00E676.toInt()

/** The battery's own light, or null if there is nothing to report. */
fun batterySignal(battery: BatteryStatus, settings: LedSettings): LedSignal? {
    fun signal(key: String, color: Int) = LedSignal(
        key = key,
        packageName = "",
        color = color,
        blink = Blink(BlinkPattern.BREATHING, onMs = 2000, offMs = 3000),
        source = SignalSource.BATTERY,
        postTime = 0,
    )
    return when {
        battery.plugged && (!settings.chargingLight || settings.chargingRing) -> null
        battery.plugged && battery.percent >= 100 -> signal("battery:full", GREEN)
        battery.plugged -> signal("battery:charging", AMBER)
        settings.lowBatteryLight && battery.percent < settings.lowBatteryPercent -> signal("battery:low", RED)
        else -> null
    }
}
