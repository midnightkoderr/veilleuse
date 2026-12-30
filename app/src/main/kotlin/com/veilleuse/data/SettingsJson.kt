package com.veilleuse.data

import com.veilleuse.core.AppRule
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
    .put("queueMode", queueMode.name)
    .put("brightness", brightness.toDouble())
    .put("timeoutMinutes", timeoutMinutes)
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
        defaultColor = o.optInt("defaultColor", d.defaultColor),
        blink = o.optJSONObject("blink")?.toBlink() ?: d.blink,
        queueMode = o.optEnum("queueMode", d.queueMode),
        brightness = o.optDouble("brightness", d.brightness.toDouble()).toFloat().coerceIn(0.01f, 1f),
        timeoutMinutes = o.optInt("timeoutMinutes", d.timeoutMinutes),
        ignoreSilent = o.optBoolean("ignoreSilent", d.ignoreSilent),
        respectDnd = o.optBoolean("respectDnd", d.respectDnd),
        pocketDetection = o.optBoolean("pocketDetection", d.pocketDetection),
        bedtimeEnabled = o.optBoolean("bedtimeEnabled", d.bedtimeEnabled),
        bedtimeStart = o.optInt("bedtimeStart", d.bedtimeStart),
        bedtimeEnd = o.optInt("bedtimeEnd", d.bedtimeEnd),
        minBatteryPercent = o.optInt("minBatteryPercent", d.minBatteryPercent),
        lowBatteryLight = o.optBoolean("lowBatteryLight", d.lowBatteryLight),
        lowBatteryPercent = o.optInt("lowBatteryPercent", d.lowBatteryPercent),
        chargingLight = o.optBoolean("chargingLight", d.chargingLight),
        appRules = o.optJSONObject("appRules")?.let { all ->
            all.keys().asSequence().mapNotNull { packageName ->
                all.optJSONObject(packageName)?.let { rule ->
                    packageName to AppRule(
                        enabled = rule.optBoolean("enabled", true),
                        color = rule.optColor(),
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
                    color = rule.optColor(),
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

private fun JSONObject.toBlink(): Blink {
    val d = Blink()
    return Blink(
        pattern = optEnum("pattern", d.pattern),
        onMs = optInt("onMs", d.onMs).coerceAtLeast(50),
        offMs = optInt("offMs", d.offMs).coerceAtLeast(0),
    )
}

private fun JSONObject.optColor(): Int? = if (has("color")) optInt("color") else null

private inline fun <reified T : Enum<T>> JSONObject.optEnum(name: String, default: T): T {
    val value = optString(name, "")
    return enumValues<T>().firstOrNull { it.name == value } ?: default
}
