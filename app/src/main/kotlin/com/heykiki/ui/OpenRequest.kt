package com.heykiki.ui

private val OPEN_PATTERN = Regex(
    "^(?:please\\s+)?(?:open|launch|start)(?:\\s+up)?(?:\\s+the)?(?:\\s+app)?\\s+(.+?)(?:\\s+app)?(?:\\s+please)?$",
)

private val MULTI_STEP_WORDS = Regex(
    "(?:^|\\s)(?:and|then|also|after|before|while|search|find|send|type|read|write|tap|click|scroll|summarize)(?:\\s|$)",
)

/**
 * Returns the app-name phrase when [text] is a pure single-app open request
 * ("open Telegram", "Please launch the Chrome app."), otherwise null so that
 * anything longer or multi-step goes to the agent loop. No android deps.
 */
internal fun parseOpenRequest(text: String): String? {
    val cleaned = text.trim().lowercase()
        .trim { it.isWhitespace() || it in ".!?,;:\"'" }
        .replace(Regex("\\s+"), " ")
    if (cleaned.isEmpty()) return null
    if (cleaned.any { it == ',' || it == ';' || it == '&' || it == '+' }) return null
    val name = OPEN_PATTERN.matchEntire(cleaned)?.groupValues?.get(1)?.trim() ?: return null
    if (name.isEmpty() || name == "app") return null
    if (MULTI_STEP_WORDS.containsMatchIn(" $name ")) return null
    if (name.split(' ').size > 4) return null
    return name
}

/** True when the request begins like an action that needs the agent ("open X and ..."). */
internal fun looksLikeAction(text: String): Boolean {
    val t = text.trim().lowercase()
    return Regex("^(?:please\\s+)?(?:open|launch|start|go to|send|search|tap|click|type|message|text|call|play)\\b").containsMatchIn(t)
}
