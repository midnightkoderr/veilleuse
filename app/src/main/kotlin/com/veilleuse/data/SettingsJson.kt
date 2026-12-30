package com.veilleuse.data

import com.veilleuse.core.AppRule
import com.veilleuse.core.Appearance
import com.veilleuse.core.Blink
import com.veilleuse.core.KeywordRule
import com.veilleuse.core.LedSettings
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

internal fun LedSettings.toJson(): String = JSONObject()
    .put("enabled", enabled)
    .put("defaultColor", defaultColor)
    .put("blink", blink.toJsonObject())
    .put("appearance", appearance.toJsonObject())
    .put("queueMode", queueMode.name)
    .put("brightness", brightness.toDouble())
    .put("timeoutSeconds", timeoutSeconds)
    .put("ignoreSilent", ignoreSilent)
    .put("respectDnd", respectDnd)
    .put("pocketDetection", pocketDetection)
    .put("bedtimeEnabled", bedtimeEnabled)
    .put("bedtimeStart", bedtimeStart)
    .put("bedtimeEnd", bedtimeEnd)
    .put("minBatteryPercent", minBatteryPercent)
    .put("lowBatteryLight", lowBatteryLight)
    .put("lowBatteryPercent", lowBatteryPercent)
    .put("chargingLight", chargingLight)
    .put("theme", theme.name)
    .put("icon", icon.name)
    .put("chargingRing", chargingRing)
    .put("transferRing", transferRing)
    .put("gaugePercent", gaugePercent)
    .put("showWhileUsing", showWhileUsing)
    .put("lightOnMove", lightOnMove)
    .put("darkIcons", darkIcons)
    .put("readMessages", readMessages)
    .put("droplet", droplet)
    .put("singleTapWakes", singleTapWakes)
    .put("forgetOnUnlock", forgetOnUnlock)
    .put(
        "appRules",
        JSONObject().also { all ->
            appRules.forEach { (packageName, rule) ->
                all.put(
                    packageName,
                    JSONObject()
                        .put("enabled", rule.enabled)
                        .putOpt("color", rule.color)
                        .putOpt("blink", rule.blink?.toJsonObject()),
                )
            }
        },
    )
    .put(
        "keywordRules",
        JSONArray().also { all ->
            keywordRules.forEach { rule ->
                all.put(
                    JSONObject()
                        .put("text", rule.text)
                        .put("target", rule.target.name)
                        .putOpt("color", rule.color)
                        .putOpt("blink", rule.blink?.toJsonObject()),
                )
            }
        },
    )
    .toString()

/** Missing or unknown values fall back to their defaults, so older files keep working. */
internal fun ledSettingsFromJson(json: String): LedSettings {
    val o = try {
        JSONObject(json)
    } catch (_: JSONException) {
        return LedSettings()
    }
    val d = LedSettings()
    return LedSettings(
        enabled = o.optBoolean("enabled", d.enabled),
        defaultColor = o.optColor("defaultColor") ?: d.defaultColor,
        blink = o.optJSONObject("blink")?.toBlink() ?: d.blink,
        appearance = o.optJSONObject("appearance")?.toAppearance() ?: d.appearance,
        queueMode = o.optEnum("queueMode", d.queueMode),
        brightness = o.optFloat("brightness", d.brightness, LedSettings.BRIGHTNESS),
        timeoutSeconds = o.optTimeoutSeconds(d.timeoutSeconds),
        ignoreSilent = o.optBoolean("ignoreSilent", d.ignoreSilent),
        respectDnd = o.optBoolean("respectDnd", d.respectDnd),
        pocketDetection = o.optBoolean("pocketDetection", d.pocketDetection),
        bedtimeEnabled = o.optBoolean("bedtimeEnabled", d.bedtimeEnabled),
        bedtimeStart = o.optInt("bedtimeStart", d.bedtimeStart).coerceIn(LedSettings.MINUTE_OF_DAY),
        bedtimeEnd = o.optInt("bedtimeEnd", d.bedtimeEnd).coerceIn(LedSettings.MINUTE_OF_DAY),
        minBatteryPercent = o.optInt("minBatteryPercent", d.minBatteryPercent).coerceIn(LedSettings.PERCENT),
        lowBatteryLight = o.optBoolean("lowBatteryLight", d.lowBatteryLight),
        lowBatteryPercent = o.optInt("lowBatteryPercent", d.lowBatteryPercent).coerceIn(LedSettings.PERCENT),
        chargingLight = o.optBoolean("chargingLight", d.chargingLight),
        theme = o.optEnum("theme", d.theme),
        icon = o.optEnum("icon", d.icon),
        chargingRing = o.optBoolean("chargingRing", d.chargingRing),
        transferRing = o.optBoolean("transferRing", d.transferRing),
        gaugePercent = o.optBoolean("gaugePercent", d.gaugePercent),
        showWhileUsing = o.optBoolean("showWhileUsing", d.showWhileUsing),
        lightOnMove = o.optBoolean("lightOnMove", d.lightOnMove),
        darkIcons = o.optBoolean("darkIcons", d.darkIcons),
        readMessages = o.optBoolean("readMessages", d.readMessages),
        droplet = o.optBoolean("droplet", d.droplet),
        singleTapWakes = o.optBoolean("singleTapWakes", d.singleTapWakes),
        forgetOnUnlock = o.optBoolean("forgetOnUnlock", d.forgetOnUnlock),
        appRules = o.optJSONObject("appRules")?.let { all ->
            all.keys().asSequence().mapNotNull { packageName ->
                all.optJSONObject(packageName)?.let { rule ->
                    packageName to AppRule(
                        enabled = rule.optBoolean("enabled", true),
                        color = rule.optColor("color"),
                        blink = rule.optJSONObject("blink")?.toBlink(),
                    )
                }
            }.toMap()
        }.orEmpty(),
        keywordRules = o.optJSONArray("keywordRules")?.let { all ->
            (0 until all.length()).mapNotNull { all.optJSONObject(it) }.map { rule ->
                KeywordRule(
                    text = rule.optString("text", ""),
                    target = rule.optEnum("target", KeywordRule("").target),
                    color = rule.optColor("color"),
                    blink = rule.optJSONObject("blink")?.toBlink(),
                )
            }
        }.orEmpty(),
    )
}

private fun Blink.toJsonObject() = JSONObject()
    .put("pattern", pattern.name)
    .put("onMs", onMs)
    .put("offMs", offMs)
    .put("moreColors", JSONArray(moreColors))

private fun JSONObject.toBlink(): Blink {
    val d = Blink()
    return Blink(
        pattern = optEnum("pattern", d.pattern),
        onMs = optInt("onMs", d.onMs).coerceIn(Blink.ON_MS),
        offMs = optInt("offMs", d.offMs).coerceIn(Blink.OFF_MS),
        moreColors = optJSONArray("moreColors")?.let { all ->
            (0 until all.length()).mapNotNull { all.opt(it).toColor() }.take(Blink.MAX_MORE_COLORS)
        }.orEmpty(),
    )
}

private fun Appearance.toJsonObject() = JSONObject()
    .put("style", style.name)
    .put("sizeDp", sizeDp.toDouble())
    .put("x", x.toDouble())
    .put("y", y.toDouble())
    .put("ringOffsetXDp", ringOffsetXDp.toDouble())
    .put("ringOffsetYDp", ringOffsetYDp.toDouble())
    .put("ringGapDp", ringGapDp.toDouble())
    .put("ringStrokeDp", ringStrokeDp.toDouble())
    .put("edgeShape", edgeShape.name)
    .put("wander", wander)
    .put("ringShape", ringShape.name)
    .put("ringWidthDp", ringWidthDp.toDouble())
    .put("ringHeightDp", ringHeightDp.toDouble())

private fun JSONObject.toAppearance(): Appearance {
    val d = Appearance()
    fun float(name: String, default: Float, range: ClosedFloatingPointRange<Float>) =
        optFloat(name, default, range)
    return Appearance(
        style = optEnum("style", d.style),
        sizeDp = float("sizeDp", d.sizeDp, Appearance.SIZE_DP),
        x = float("x", d.x, 0f..1f),
        y = float("y", d.y, 0f..1f),
        ringOffsetXDp = float("ringOffsetXDp", d.ringOffsetXDp, Appearance.RING_OFFSET_DP),
        ringOffsetYDp = float("ringOffsetYDp", d.ringOffsetYDp, Appearance.RING_OFFSET_DP),
        ringGapDp = float("ringGapDp", d.ringGapDp, Appearance.RING_GAP_DP),
        ringStrokeDp = float("ringStrokeDp", d.ringStrokeDp, Appearance.RING_STROKE_DP),
        edgeShape = optEnum("edgeShape", d.edgeShape),
        wander = optBoolean("wander", d.wander),
        ringShape = optEnum("ringShape", d.ringShape),
        ringWidthDp = float("ringWidthDp", d.ringWidthDp, Appearance.RING_SIZE_DP),
        ringHeightDp = float("ringHeightDp", d.ringHeightDp, Appearance.RING_SIZE_DP),
    )
}

/** Older files contain whole minutes. */
private fun JSONObject.optTimeoutSeconds(default: Int): Int {
    val range = LedSettings.TIMEOUT_SECONDS
    val fallback = if (has("timeoutMinutes")) {
        optInt("timeoutMinutes", default / 60).coerceIn(0, range.last / 60) * 60
    } else {
        default
    }
    return optInt("timeoutSeconds", fallback).coerceIn(range)
}

/** The light is never see-through, so any alpha value in the file is ignored. */
private fun Any?.toColor(): Int? = (this as? Number)?.let { it.toInt() or OPAQUE }

private fun JSONObject.optColor(name: String): Int? = opt(name).toColor()

private const val OPAQUE = 0xFF shl 24

/** A NaN would pass [coerceIn] and could not be saved again. */
private fun JSONObject.optFloat(name: String, default: Float, range: ClosedFloatingPointRange<Float>): Float {
    val value = optDouble(name, default.toDouble()).toFloat()
    return if (value.isNaN()) default else value.coerceIn(range)
}

private inline fun <reified T : Enum<T>> JSONObject.optEnum(name: String, default: T): T {
    val value = optString(name, "")
    return enumValues<T>().firstOrNull { it.name == value } ?: default
}
