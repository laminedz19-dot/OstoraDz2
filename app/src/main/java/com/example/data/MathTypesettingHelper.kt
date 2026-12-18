package com.example.data

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.BaselineShift
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp

/**
 * Formats mathematical expressions into crisp Arabic/international typography
 * for Compose previews, PDF exports, and Word documents.
 */
object MathTypesettingHelper {

    private val SUPERSCRIPT_MAP = mapOf(
        '0' to '⁰', '1' to '¹', '2' to '²', '3' to '³', '4' to '⁴',
        '5' to '⁵', '6' to '⁶', '7' to '⁷', '8' to '⁸', '9' to '⁹',
        '+' to '⁺', '-' to '⁻', '=' to '⁼', '(' to '⁽', ')' to '⁾',
        'n' to 'ⁿ', 'i' to 'ⁱ'
    )

    private val SUBSCRIPT_MAP = mapOf(
        '0' to '₀', '1' to '₁', '2' to '₂', '3' to '₃', '4' to '₄',
        '5' to '₅', '6' to '₆', '7' to '₇', '8' to '₈', '9' to '₉',
        '+' to '₊', '-' to '₋', '=' to '₌', '(' to '₍', ')' to '₎'
    )

    private val SIMPLE_FRACTIONS = mapOf(
        "1/2" to "½", "1/3" to "⅓", "2/3" to "⅔",
        "1/4" to "¼", "3/4" to "¾", "1/5" to "⅕",
        "2/5" to "⅖", "3/5" to "⅗", "4/5" to "⅘",
        "1/6" to "⅙", "5/6" to "⅚", "1/8" to "⅛",
        "3/8" to "⅜", "5/8" to "⅝", "7/8" to "⅞"
    )

    private val POWER_REGEX = Regex("([a-zA-Z0-9\\u0621-\\u064A)]+)\\^\\{?([0-9n+\\-]+)}?")
    private val SUBSCRIPT_REGEX = Regex("([a-zA-Z\\u0621-\\u064A]+)_\\{?([0-9+\\-]+)}?")
    private val SQRT_FUNC_REGEX = Regex("sqrt\\(([^()]+)\\)", RegexOption.IGNORE_CASE)
    private val FRAC_CMD_REGEX = Regex("\\\\frac\\{([^{}]+)}\\{([^{}]+)}")
    private val SIMPLE_FRAC_REGEX = Regex("(?<![\\d/])(1/2|1/3|2/3|1/4|3/4|1/5|2/5|3/5|4/5|1/6|5/6|1/8|3/8|5/8|7/8)(?![\\d/])")

    /**
     * Converts raw LaTeX-like or ASCII math notations into crisp Unicode math symbols
     * suitable for Android PdfDocument StaticLayout, Word DOCX, and plain text sharing.
     */
    fun formatForDocument(raw: String): String {
        if (raw.isBlank()) return raw
        var s = raw
            .replace("\\times", "×")
            .replace("\\cdot", "·")
            .replace("\\div", "÷")
            .replace("\\neq", "≠")
            .replace("\\leq", "≤")
            .replace("\\geq", "≥")
            .replace("\\approx", "≈")
            .replace("\\equiv", "≡")
            .replace("\\pm", "±")
            .replace("\\perp", "⊥")
            .replace("\\parallel", "∥")
            .replace("\\angle", "∠")
            .replace("\\triangle", "△")
            .replace("\\infty", "∞")
            .replace("\\pi", "π")
            .replace("\\alpha", "α")
            .replace("\\beta", "β")
            .replace("\\gamma", "γ")
            .replace("\\theta", "θ")
            .replace("\\Delta", "Δ")
            .replace("\\in", "∈")
            .replace("\\notin", "∉")
            .replace("\\subset", "⊂")
            .replace("\\cup", "∪")
            .replace("\\cap", "∩")
            .replace("\\Rightarrow", "⇒")
            .replace("\\Leftrightarrow", "⇔")
            .replace("\\to", "→")
            .replace("<=", "≤")
            .replace(">=", "≥")
            .replace("!=", "≠")
            .replace("=>", "⇒")
            .replace("->", "→")
            .replace("+-", "±")
            .replace(" // ", " ∥ ")

        s = FRAC_CMD_REGEX.replace(s) { m ->
            val num = m.groupValues[1].trim()
            val den = m.groupValues[2].trim()
            SIMPLE_FRACTIONS["$num/$den"] ?: "($num ÷ $den)"
        }

        s = SQRT_FUNC_REGEX.replace(s) { m ->
            val inside = m.groupValues[1].trim()
            if (inside.length == 1 || inside.all { it.isDigit() }) "√$inside" else "√($inside)"
        }

        s = s.replace("\\sqrt", "√")

        s = POWER_REGEX.replace(s) { m ->
            val base = m.groupValues[1]
            val exp = m.groupValues[2]
            val converted = exp.map { SUPERSCRIPT_MAP[it] }
            if (converted.all { it != null }) {
                base + converted.joinToString("")
            } else {
                m.value
            }
        }

        s = SUBSCRIPT_REGEX.replace(s) { m ->
            val base = m.groupValues[1]
            val sub = m.groupValues[2]
            val converted = sub.map { SUBSCRIPT_MAP[it] }
            if (converted.all { it != null }) {
                base + converted.joinToString("")
            } else {
                m.value
            }
        }

        s = SIMPLE_FRAC_REGEX.replace(s) { m ->
            SIMPLE_FRACTIONS[m.value] ?: m.value
        }

        // Remove leftover inline dollar delimiters ($...$)
        s = s.replace(Regex("\\$([^$]+)\\$")) { it.groupValues[1].trim() }
        return s
    }

    /**
     * Builds a styled Compose [AnnotatedString] with real superscript/subscript baseline shifts
     * for exponents and indices in math expressions.
     */
    fun toStyledAnnotatedString(
        raw: String,
        scriptFontSize: TextUnit = 11.sp
    ): AnnotatedString {
        val cleaned = formatForDocument(raw)
        return buildAnnotatedString {
            var idx = 0
            while (idx < cleaned.length) {
                val ch = cleaned[idx]
                when (ch) {
                    '²', '³', '⁰', '¹', '⁴', '⁵', '⁶', '⁷', '⁸', '⁹', 'ⁿ', '⁺', '⁻' -> {
                        val normal = when (ch) {
                            '⁰' -> '0'; '¹' -> '1'; '²' -> '2'; '³' -> '3'; '⁴' -> '4'
                            '⁵' -> '5'; '⁶' -> '6'; '⁷' -> '7'; '⁸' -> '8'; '⁹' -> '9'
                            'ⁿ' -> 'n'; '⁺' -> '+'; '⁻' -> '-'; else -> ch
                        }
                        pushStyle(
                            SpanStyle(
                                baselineShift = BaselineShift.Superscript,
                                fontSize = scriptFontSize
                            )
                        )
                        append(normal)
                        pop()
                    }
                    '₀', '₁', '₂', '₃', '₄', '₅', '₆', '₇', '₈', '₉' -> {
                        val normal = ('0'.code + (ch - '₀')).toChar()
                        pushStyle(
                            SpanStyle(
                                baselineShift = BaselineShift.Subscript,
                                fontSize = scriptFontSize
                            )
                        )
                        append(normal)
                        pop()
                    }
                    else -> append(ch)
                }
                idx++
            }
        }
    }
}
