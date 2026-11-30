package com.heykiki.screen

/**
 * One tappable/typable/readable element of the current screen, in the compact
 * numbered-element style Mika proved out: the model sees a table of `@eN` refs,
 * not a screenshot.
 */
data class UiElement(
    val ref: String,
    val role: String,
    val name: String,
    val centerX: Int,
    val centerY: Int,
    val clickable: Boolean,
    val editable: Boolean,
    val scrollable: Boolean,
)

/** A named screen region we can scroll on. */
data class ScrollRegion(val centerX: Int, val centerY: Int)

/** Everything the screen driver observed in one shot. */
data class ScreenSnapshot(
    val packageName: String?,
    val elements: List<UiElement>,
    val width: Int,
    val height: Int,
    val rawText: String,
)

/** Rendered compact table for the model, e.g. `@e3 EditText "Search" clickable editable`. */
fun ScreenSnapshot.toTable(): String = buildString {
    appendLine("App: ${packageName ?: "unknown"}  Screen: ${width}x${height}")
    elements.forEach {
        val flags = listOfNotNull(
            if (it.clickable) "clickable" else null,
            if (it.editable) "editable" else null,
            if (it.scrollable) "scrollable" else null,
        ).joinToString(" ")
        appendLine("${it.ref} ${it.role} \"${it.name}\" ${flags} center=(${it.centerX},${it.centerY})")
    }
}
