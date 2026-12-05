package ai.arena.app

import ai.arena.app.presentation.components.LatexFormatter
import org.junit.Assert.assertEquals
import org.junit.Test

class LatexFormatterTest {

    @Test
    fun greekAndOperators() {
        assertEquals("α + β = γ", LatexFormatter.toUnicode("\\alpha + \\beta = \\gamma"))
        assertEquals("x ≤ y ≠ z", LatexFormatter.toUnicode("x \\leq y \\neq z"))
    }

    @Test
    fun fractionAndSqrt() {
        assertEquals("a⁄b", LatexFormatter.toUnicode("\\frac{a}{b}"))
        assertEquals("(x+1)⁄2", LatexFormatter.toUnicode("\\frac{x+1}{2}"))
        assertEquals("√(x+1)", LatexFormatter.toUnicode("\\sqrt{x+1}"))
    }

    @Test
    fun superscriptAndSubscript() {
        assertEquals("x²", LatexFormatter.toUnicode("x^2"))
        assertEquals("aₙ", LatexFormatter.toUnicode("a_n"))
        assertEquals("xⁿ⁺¹", LatexFormatter.toUnicode("x^{n+1}"))
    }

    @Test
    fun textCommandsAndUnknownCommands() {
        assertEquals("E = mc²", LatexFormatter.toUnicode("\\text{E} = mc^2"))
        assertEquals("foo", LatexFormatter.toUnicode("\\foo"))
        assertEquals("ℝ", LatexFormatter.toUnicode("\\mathbb{R}"))
    }
}
