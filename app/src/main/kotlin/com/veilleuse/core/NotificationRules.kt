package com.veilleuse.core

/** What the filter needs to know about a notification. It contains no text. */
data class NotificationFacts(
    val packageName: String,
    val ongoing: Boolean = false,
    val media: Boolean = false,
    val progress: Boolean = false,
    /** A group summary next to its own children would count the same message twice. */
    val redundantSummary: Boolean = false,
    /** NotificationManager.IMPORTANCE_*, or null if the system did not rank it. */
    val importance: Int? = null,
    val hiddenByDnd: Boolean = false,
    val suspended: Boolean = false,
)

private const val IMPORTANCE_NONE = 0
private const val IMPORTANCE_MIN = 1
private const val IMPORTANCE_LOW = 2

fun shouldLight(facts: NotificationFacts, settings: LedSettings): Boolean {
    if (facts.ongoing || facts.media || facts.progress || facts.redundantSummary || facts.suspended) return false
    if (settings.appRules[facts.packageName]?.enabled == false) return false
    if (settings.respectDnd && facts.hiddenByDnd) return false
    val lowest = if (settings.ignoreSilent) IMPORTANCE_LOW else IMPORTANCE_MIN
    return facts.importance == null || facts.importance !in IMPORTANCE_NONE..lowest
}

data class Look(val color: Int, val blink: Blink, val source: SignalSource)

/**
 * Order: first matching keyword rule, then the app's own rule, then [autoColor] and the default
 * blink. [title] and [text] are only compared here and never stored.
 */
fun resolveLook(
    packageName: String,
    title: String,
    text: String,
    settings: LedSettings,
    autoColor: () -> Int,
): Look {
    val app = settings.appRules[packageName]
    val keyword = settings.keywordRules.firstOrNull { it.matches(title, text) }
    return Look(
        color = keyword?.color ?: app?.color ?: autoColor(),
        blink = keyword?.blink ?: app?.blink ?: settings.blink,
        source = if (keyword != null) SignalSource.KEYWORD_RULE else SignalSource.NOTIFICATION,
    )
}

private fun KeywordRule.matches(title: String, body: String): Boolean {
    val needle = text.trim()
    if (needle.isEmpty()) return false
    return title.contains(needle, ignoreCase = true) ||
        (target == KeywordTarget.TITLE_OR_TEXT && body.contains(needle, ignoreCase = true))
}
