package com.ks.ludo

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The self-test's measure of a cut-off text: it sees one, and it leaves a short text with room to spare alone. */
@RunWith(AndroidJUnit4::class)
class TextCutOffTest {
    @get:Rule
    val compose = createComposeRule()

    private fun cutOff(text: String): String? {
        val layouts = mutableListOf<TextLayoutResult>()
        val node = compose.onNodeWithText(text)
        node.performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
        return layouts.single().cutOff(node.fetchSemanticsNode().boundsInRoot.width)
    }

    // issue: LD-001
    @Test
    fun aShortTextWithRoomToSpareIsNotCutOff() {
        compose.setContent { Text("गेम चल रहा है") }
        assertNull(cutOff("गेम चल रहा है"))
    }

    @Test
    fun aTextThatIsTooNarrowForAWordTooLowEllipsizedOrCutByItsParentIsCutOff() {
        compose.setContent {
            Text("अत्यंतलंबाशब्दयहां", Modifier.width(40.dp))
            Text("साफ़ करें दो", Modifier.width(40.dp), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("साफ़ करें तीन", Modifier.height(10.dp))
            Box(Modifier.size(40.dp).clipToBounds()) { Text("साफ़ करें चार", Modifier.requiredWidth(200.dp)) }
        }
        assertNotNull("a long word", cutOff("अत्यंतलंबाशब्दयहां"))
        for (n in listOf("दो", "तीन", "चार")) assertNotNull(n, cutOff("साफ़ करें $n"))
    }

    @Test
    fun aTextThatShrinksToItsRoomIsCutOffOnlyWhenItCannotShrinkEnough() {
        val names = listOf("WWWWWWWW", "😀".repeat(8), "Priyanka")
        val long = "W".repeat(40)
        compose.setContent {
            for (name in names + long) Text(
                name, Modifier.width(96.dp), maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
                autoSize = TextAutoSize.StepBased(minFontSize = 7.sp, maxFontSize = 21.sp, stepSize = 0.5.sp),
            )
        }
        for (name in names) assertNull(name, cutOff(name))
        assertNotNull(long, cutOff(long))
    }
}
