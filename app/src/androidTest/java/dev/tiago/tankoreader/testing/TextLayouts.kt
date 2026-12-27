package dev.tiago.tankoreader.testing

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.text.TextLayoutResult

/** Nodes that draw text (use the unmerged tree). */
val hasTextLayout = SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult)

/** How the text of [node] was laid out on screen. */
fun ComposeTestRule.textLayout(node: SemanticsNode): TextLayoutResult {
    val results = mutableListOf<TextLayoutResult>()
    runOnUiThread { node.config[SemanticsActions.GetTextLayoutResult].action!!(results) }
    return results.single()
}

/** The text of each line as shown, without what the ellipsis hides. */
fun TextLayoutResult.shownLines(): List<String> = List(lineCount) {
    layoutInput.text.text.substring(getLineStart(it), getLineEnd(it, visibleEnd = true)).trim()
}

val TextLayoutResult.isEllipsized: Boolean get() = isLineEllipsized(lineCount - 1)
