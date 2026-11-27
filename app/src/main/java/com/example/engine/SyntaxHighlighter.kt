package com.example.engine

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import com.example.model.CodeLanguage
import com.example.model.SyntaxTheme
import com.example.ui.theme.DraculaSyntax
import com.example.ui.theme.MidnightNeonSyntax
import com.example.ui.theme.MonokaiSyntax
import com.example.ui.theme.SolarizedLightSyntax
import com.example.ui.theme.SyntaxPalette

object SyntaxHighlighter {
    fun paletteFor(theme: SyntaxTheme): SyntaxPalette = when (theme) {
        SyntaxTheme.MIDNIGHT_NEON -> MidnightNeonSyntax
        SyntaxTheme.DRACULA -> DraculaSyntax
        SyntaxTheme.MONOKAI -> MonokaiSyntax
        SyntaxTheme.SOLARIZED_LIGHT -> SolarizedLightSyntax
    }

    private val kotlinKeywords = setOf(
        "package", "import", "class", "interface", "object", "data", "sealed", "enum",
        "fun", "val", "var", "override", "private", "public", "internal", "protected",
        "if", "else", "when", "for", "while", "do", "in", "is", "as", "return", "break",
        "continue", "try", "catch", "finally", "throw", "true", "false", "null", "this",
        "super", "suspend", "companion", "init", "by", "out",
    )

    private val javaKeywords = setOf(
        "package", "import", "public", "private", "protected", "class", "interface", "enum",
        "extends", "implements", "static", "final", "void", "return", "new", "if", "else",
        "switch", "case", "default", "for", "while", "do", "break", "continue", "try",
        "catch", "finally", "throw", "throws", "true", "false", "null", "this", "super",
    )

    private val jsKeywords = setOf(
        "const", "let", "var", "function", "return", "if", "else", "for", "while", "do",
        "switch", "case", "break", "continue", "class", "extends", "import", "export",
        "from", "async", "await", "try", "catch", "throw", "new", "true", "false", "null",
        "undefined", "this", "typeof", "document", "window", "console",
    )

    private val pythonKeywords = setOf(
        "def", "class", "return", "if", "elif", "else", "for", "while", "in", "not", "and",
        "or", "is", "import", "from", "as", "try", "except", "finally", "raise", "with",
        "pass", "break", "continue", "True", "False", "None", "lambda", "yield", "print",
        "range", "len",
    )

    private val cppKeywords = setOf(
        "include", "define", "using", "namespace", "std", "int", "long", "float", "double",
        "char", "bool", "void", "const", "return", "if", "else", "for", "while", "do",
        "switch", "case", "break", "continue", "class", "struct", "public", "private",
        "true", "false", "nullptr", "cout", "cin", "endl", "printf", "ifndef", "endif",
    )

    private val commonTypes = setOf(
        "String", "Int", "Long", "Float", "Double", "Boolean", "Unit", "Any", "List",
        "Map", "Set", "Bundle", "Modifier", "Column", "Row", "Box", "Text", "Button",
        "Scaffold", "Composable", "ComponentActivity", "System", "Math", "Scanner",
        "Integer", "ArrayList",
    )

    fun highlight(
        code: String,
        language: CodeLanguage,
        palette: SyntaxPalette,
        findQuery: String = "",
    ): AnnotatedString = buildAnnotatedString {
        append(code)
        addStyle(SpanStyle(color = palette.defaultText), 0, code.length)

        if (language == CodeLanguage.XML || language == CodeLanguage.HTML) {
            highlightMarkup(code, palette)
        } else {
            highlightCode(code, language, palette)
        }

        if (findQuery.isNotEmpty()) {
            var idx = code.indexOf(findQuery, ignoreCase = true)
            while (idx >= 0) {
                addStyle(
                    SpanStyle(
                        background = Color(0x66FBBF24),
                        fontWeight = FontWeight.Bold,
                    ),
                    idx,
                    (idx + findQuery.length).coerceAtMost(code.length),
                )
                idx = code.indexOf(findQuery, startIndex = idx + findQuery.length, ignoreCase = true)
            }
        }
    }

    private fun AnnotatedString.Builder.highlightMarkup(code: String, palette: SyntaxPalette) {
        val commentRegex = Regex("<!--([\\s\\S]*?)-->")
        val tagRegex = Regex("</?([a-zA-Z0-9_.:\\-]+)")
        val attrRegex = Regex("\\s([a-zA-Z0-9_.:\\-]+)=")
        val stringRegex = Regex("\"[^\"]*\"|'[^']*'")

        tagRegex.findAll(code).forEach { m ->
            addStyle(SpanStyle(color = palette.annotationOrTag, fontWeight = FontWeight.SemiBold), m.range.first, m.range.last + 1)
        }
        attrRegex.findAll(code).forEach { m ->
            val g = m.groups[1] ?: return@forEach
            addStyle(SpanStyle(color = palette.type), g.range.first, g.range.last + 1)
        }
        stringRegex.findAll(code).forEach { m ->
            addStyle(SpanStyle(color = palette.stringLiteral), m.range.first, m.range.last + 1)
        }
        commentRegex.findAll(code).forEach { m ->
            addStyle(SpanStyle(color = palette.comment), m.range.first, m.range.last + 1)
        }
    }

    private fun AnnotatedString.Builder.highlightCode(
        code: String,
        language: CodeLanguage,
        palette: SyntaxPalette,
    ) {
        val keywords = when (language) {
            CodeLanguage.KOTLIN -> kotlinKeywords
            CodeLanguage.JAVA -> javaKeywords
            CodeLanguage.JAVASCRIPT -> jsKeywords
            CodeLanguage.PYTHON -> pythonKeywords
            CodeLanguage.CPP -> cppKeywords
            CodeLanguage.CSS -> setOf("body", "main", "button", "div", "span", "display", "background", "color", "margin", "padding", "border", "border-radius", "font-family")
            else -> kotlinKeywords
        }

        val tokenRegex = Regex("\\b[A-Za-z_][A-Za-z0-9_\\-]*\\b")
        tokenRegex.findAll(code).forEach { m ->
            val word = m.value
            when {
                word in keywords -> addStyle(
                    SpanStyle(color = palette.keyword, fontWeight = FontWeight.SemiBold),
                    m.range.first,
                    m.range.last + 1,
                )
                word in commonTypes || (word.firstOrNull()?.isUpperCase() == true && word.any { it.isLowerCase() }) -> addStyle(
                    SpanStyle(color = palette.type),
                    m.range.first,
                    m.range.last + 1,
                )
            }
        }

        Regex("\\b\\d+(\\.\\d+)?[fFLuU]?\\b").findAll(code).forEach { m ->
            addStyle(SpanStyle(color = palette.number), m.range.first, m.range.last + 1)
        }

        Regex("@[A-Za-z_][A-Za-z0-9_]*|#[a-zA-Z]+").findAll(code).forEach { m ->
            addStyle(SpanStyle(color = palette.annotationOrTag), m.range.first, m.range.last + 1)
        }

        Regex("\"([^\"\\\\]|\\\\.)*\"|'([^'\\\\]|\\\\.)*'").findAll(code).forEach { m ->
            addStyle(SpanStyle(color = palette.stringLiteral), m.range.first, m.range.last + 1)
        }

        val lineCommentRegex = if (language == CodeLanguage.PYTHON) Regex("#[^\\n]*") else Regex("//[^\\n]*")
        lineCommentRegex.findAll(code).forEach { m ->
            addStyle(SpanStyle(color = palette.comment), m.range.first, m.range.last + 1)
        }
        Regex("/\\*[\\s\\S]*?\\*/").findAll(code).forEach { m ->
            addStyle(SpanStyle(color = palette.comment), m.range.first, m.range.last + 1)
        }
    }
}
