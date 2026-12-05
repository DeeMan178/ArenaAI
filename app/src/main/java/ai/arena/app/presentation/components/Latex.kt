package ai.arena.app.presentation.components

/**
 * Компактный конвертер формул LaTeX → Unicode-текст.
 * Поддерживает греческие буквы, операторы, дроби, корни, степени и индексы.
 * Неизвестные команды остаются без обратного слэша, поэтому формула всегда читаема.
 */
object LatexFormatter {

    private val symbols = mapOf(
        "alpha" to "α", "beta" to "β", "gamma" to "γ", "delta" to "δ", "epsilon" to "ε",
        "varepsilon" to "ε", "zeta" to "ζ", "eta" to "η", "theta" to "θ", "vartheta" to "ϑ",
        "iota" to "ι", "kappa" to "κ", "lambda" to "λ", "mu" to "μ", "nu" to "ν", "xi" to "ξ",
        "pi" to "π", "rho" to "ρ", "sigma" to "σ", "tau" to "τ", "upsilon" to "υ", "phi" to "φ",
        "varphi" to "φ", "chi" to "χ", "psi" to "ψ", "omega" to "ω",
        "Gamma" to "Γ", "Delta" to "Δ", "Theta" to "Θ", "Lambda" to "Λ", "Xi" to "Ξ",
        "Pi" to "Π", "Sigma" to "Σ", "Phi" to "Φ", "Psi" to "Ψ", "Omega" to "Ω",
        "infty" to "∞", "sum" to "∑", "prod" to "∏", "int" to "∫", "oint" to "∮",
        "partial" to "∂", "nabla" to "∇", "pm" to "±", "mp" to "∓", "times" to "×",
        "div" to "÷", "cdot" to "·", "cdots" to "⋯", "ldots" to "…", "dots" to "…",
        "leq" to "≤", "le" to "≤", "geq" to "≥", "ge" to "≥", "neq" to "≠", "ne" to "≠",
        "approx" to "≈", "equiv" to "≡", "sim" to "∼", "propto" to "∝", "in" to "∈",
        "notin" to "∉", "subset" to "⊂", "subseteq" to "⊆", "supset" to "⊃", "supseteq" to "⊇",
        "cup" to "∪", "cap" to "∩", "forall" to "∀", "exists" to "∃", "neg" to "¬",
        "land" to "∧", "lor" to "∨", "rightarrow" to "→", "to" to "→", "leftarrow" to "←",
        "leftrightarrow" to "↔", "Rightarrow" to "⇒", "Leftarrow" to "⇐", "Leftrightarrow" to "⇔",
        "mapsto" to "↦", "angle" to "∠", "degree" to "°", "circ" to "∘", "bullet" to "•",
        "star" to "⋆", "emptyset" to "∅", "perp" to "⊥", "parallel" to "∥", "therefore" to "∴",
        "quad" to "  ", "qquad" to "    ", "hspace" to " ", "vspace" to " ",
    )

    private val superscripts = mapOf(
        '0' to '⁰', '1' to '¹', '2' to '²', '3' to '³', '4' to '⁴', '5' to '⁵', '6' to '⁶',
        '7' to '⁷', '8' to '⁸', '9' to '⁹', '+' to '⁺', '-' to '⁻', '=' to '⁼', '(' to '⁽',
        ')' to '⁾', 'n' to 'ⁿ', 'i' to 'ⁱ', 'x' to 'ˣ', 'y' to 'ʸ', 'a' to 'ᵃ', 'b' to 'ᵇ',
        'c' to 'ᶜ', 'd' to 'ᵈ', 'e' to 'ᵉ', 'k' to 'ᵏ', 'm' to 'ᵐ', 'p' to 'ᵖ', 't' to 'ᵗ',
    )

    private val subscripts = mapOf(
        '0' to '₀', '1' to '₁', '2' to '₂', '3' to '₃', '4' to '₄', '5' to '₅', '6' to '₆',
        '7' to '₇', '8' to '₈', '9' to '₉', '+' to '₊', '-' to '₋', '=' to '₌', '(' to '₍',
        ')' to '₎', 'a' to 'ₐ', 'e' to 'ₑ', 'i' to 'ᵢ', 'j' to 'ⱼ', 'k' to 'ₖ', 'l' to 'ₗ',
        'm' to 'ₘ', 'n' to 'ₙ', 'o' to 'ₒ', 'p' to 'ₚ', 'r' to 'ᵣ', 's' to 'ₛ', 't' to 'ₜ',
        'u' to 'ᵤ', 'v' to 'ᵥ', 'x' to 'ₓ',
    )

    private val blackboard = mapOf(
        'R' to "ℝ", 'N' to "ℕ", 'Z' to "ℤ", 'Q' to "ℚ", 'C' to "ℂ", 'E' to "𝔼", 'P' to "ℙ",
    )

    private val fracRegex = Regex("""\\frac\{([^{}]*)}\{([^{}]*)}""")
    private val sqrtRegex = Regex("""\\sqrt\{([^{}]*)}""")
    private val textRegex = Regex("""\\(?:text|mathrm|mathbf|mathit|mathsf|mathtt|operatorname)\{([^{}]*)}""")
    private val bbRegex = Regex("""\\mathbb\{([A-Z])}""")
    private val supRegex = Regex("""\^(\{[^{}]*}|[0-9a-zA-Z+\-=()])""")
    private val subRegex = Regex("""_(\{[^{}]*}|[0-9a-zA-Z+\-=()])""")
    private val commandRegex = Regex("""\\([a-zA-Z]+)""")

    fun toUnicode(input: String): String {
        var s = input

        s = fracRegex.replace(s) { m ->
            "${wrap(m.groupValues[1])}⁄${wrap(m.groupValues[2])}"
        }
        s = sqrtRegex.replace(s) { m -> "√(${m.groupValues[1]})" }
        s = textRegex.replace(s) { m -> m.groupValues[1] }
        s = bbRegex.replace(s) { m -> blackboard[m.groupValues[1][0]] ?: m.groupValues[1] }
        s = supRegex.replace(s) { m -> mapChars(m.groupValues[1].removeSurrounding("{", "}"), superscripts, "^") }
        s = subRegex.replace(s) { m -> mapChars(m.groupValues[1].removeSurrounding("{", "}"), subscripts, "_") }
        s = commandRegex.replace(s) { m -> symbols[m.groupValues[1]] ?: m.groupValues[1] }

        s = s.replace("\\left", "")
            .replace("\\right", "")
            .replace("\\{", "{")
            .replace("\\}", "}")
            .replace("\\%", "%")
            .replace("\\&", "&")
            .replace("\\$", "$")
            .replace("\\_", "_")
            .replace("\\#", "#")
            .replace("\\\\", " ")

        return Regex("""\s+""").replace(s, " ").trim()
    }

    private fun wrap(arg: String): String =
        if (arg.length <= 2 && arg.none { it in " +-*/=^_" }) arg else "($arg)"

    private fun mapChars(value: String, map: Map<Char, Char>, marker: String): String {
        if (value.isEmpty()) return ""
        val mapped = value.map { map[it] }
        return if (mapped.all { it != null }) {
            mapped.joinToString("")
        } else {
            "$marker($value)"
        }
    }
}
