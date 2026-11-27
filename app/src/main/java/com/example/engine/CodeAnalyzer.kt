package com.example.engine

import com.example.model.CodeDiagnostic
import com.example.model.CodeLanguage
import com.example.model.DiagnosticSeverity

object CodeAnalyzer {
    fun analyze(code: String, language: CodeLanguage, filePath: String = ""): List<CodeDiagnostic> {
        val diagnostics = mutableListOf<CodeDiagnostic>()
        val lines = code.lines()

        if (code.isBlank()) {
            diagnostics.add(
                CodeDiagnostic(1, 1, "File is empty.", DiagnosticSeverity.INFO, filePath)
            )
            return diagnostics
        }

        if (language == CodeLanguage.XML || language == CodeLanguage.HTML) {
            analyzeMarkup(lines, language, filePath, diagnostics)
            return diagnostics
        }

        // Balance check for (), {}, [] and string quotes
        val stack = ArrayDeque<Triple<Char, Int, Int>>()
        lines.forEachIndexed { lineIdx, rawLine ->
            val lineNum = lineIdx + 1
            var inDoubleQuote = false
            var inSingleQuote = false
            var escaped = false

            for (colIdx in rawLine.indices) {
                val ch = rawLine[colIdx]
                if (escaped) {
                    escaped = false
                    continue
                }
                if (ch == '\\') {
                    escaped = true
                    continue
                }
                if (!inSingleQuote && !inDoubleQuote) {
                    if (language != CodeLanguage.PYTHON && colIdx + 1 < rawLine.length && rawLine[colIdx] == '/' && rawLine[colIdx + 1] == '/') {
                        break
                    }
                    if (language == CodeLanguage.PYTHON && ch == '#') {
                        break
                    }
                }
                if (ch == '"' && !inSingleQuote) {
                    inDoubleQuote = !inDoubleQuote
                    continue
                }
                if (ch == '\'' && !inDoubleQuote && language != CodeLanguage.KOTLIN) {
                    inSingleQuote = !inSingleQuote
                    continue
                }
                if (inDoubleQuote || inSingleQuote) continue

                when (ch) {
                    '(', '{', '[' -> stack.addLast(Triple(ch, lineNum, colIdx + 1))
                    ')', '}', ']' -> {
                        val expected = when (ch) {
                            ')' -> '('
                            '}' -> '{'
                            else -> '['
                        }
                        if (stack.isEmpty() || stack.last().first != expected) {
                            diagnostics.add(
                                CodeDiagnostic(lineNum, colIdx + 1, "Unexpected closing '$ch'", DiagnosticSeverity.ERROR, filePath)
                            )
                        } else {
                            stack.removeLast()
                        }
                    }
                }
            }

            if (inDoubleQuote) {
                diagnostics.add(
                    CodeDiagnostic(lineNum, rawLine.length, "Unclosed string literal (\").", DiagnosticSeverity.ERROR, filePath)
                )
            }

            val trimmed = rawLine.trim()
            if (language == CodeLanguage.JAVA &&
                trimmed.isNotEmpty() &&
                !trimmed.startsWith("//") &&
                !trimmed.startsWith("/*") &&
                !trimmed.startsWith("*") &&
                !trimmed.startsWith("@") &&
                !trimmed.endsWith("{") &&
                !trimmed.endsWith("}") &&
                !trimmed.endsWith(";") &&
                !trimmed.startsWith("if") &&
                !trimmed.startsWith("for") &&
                !trimmed.startsWith("while") &&
                !trimmed.startsWith("else")
            ) {
                diagnostics.add(
                    CodeDiagnostic(lineNum, rawLine.length.coerceAtLeast(1), "Possible missing ';' in Java statement.", DiagnosticSeverity.WARNING, filePath)
                )
            }

            if (language == CodeLanguage.PYTHON && trimmed.startsWith("def ") && !trimmed.endsWith(":")) {
                diagnostics.add(
                    CodeDiagnostic(lineNum, rawLine.length, "Python function definition must end with ':'.", DiagnosticSeverity.ERROR, filePath)
                )
            }
        }

        while (stack.isNotEmpty()) {
            val (openChar, ln, col) = stack.removeLast()
            diagnostics.add(
                CodeDiagnostic(ln, col, "Unclosed '$openChar' delimiter.", DiagnosticSeverity.ERROR, filePath)
            )
        }

        return diagnostics
    }

    private fun analyzeMarkup(
        lines: List<String>,
        language: CodeLanguage,
        filePath: String,
        diagnostics: MutableList<CodeDiagnostic>,
    ) {
        val voidTags = setOf("meta", "link", "br", "hr", "img", "input", "!doctype")
        val openTags = ArrayDeque<Pair<String, Int>>()
        val tagRegex = Regex("<(/?)([a-zA-Z0-9_.:\\-]+)([^>]*)>")

        lines.forEachIndexed { idx, line ->
            val lineNum = idx + 1
            if (line.count { it == '"' } % 2 != 0) {
                diagnostics.add(
                    CodeDiagnostic(lineNum, line.length.coerceAtLeast(1), "Unclosed XML/HTML attribute quote.", DiagnosticSeverity.ERROR, filePath)
                )
            }
            tagRegex.findAll(line).forEach { match ->
                val isClosing = match.groupValues[1] == "/"
                val tagName = match.groupValues[2]
                val attrs = match.groupValues[3]
                val selfClosing = attrs.trimEnd().endsWith("/") ||
                    tagName.startsWith("?") ||
                    (language == CodeLanguage.HTML && tagName.lowercase() in voidTags)
                if (!selfClosing) {
                    if (!isClosing) {
                        openTags.addLast(tagName to lineNum)
                    } else {
                        if (openTags.isEmpty() || openTags.last().first != tagName) {
                            diagnostics.add(
                                CodeDiagnostic(lineNum, 1, "Mismatched closing tag </$tagName>.", DiagnosticSeverity.ERROR, filePath)
                            )
                        } else {
                            openTags.removeLast()
                        }
                    }
                }
            }
        }

        while (openTags.isNotEmpty()) {
            val (tag, ln) = openTags.removeLast()
            diagnostics.add(
                CodeDiagnostic(ln, 1, "Unclosed <$tag> tag.", DiagnosticSeverity.ERROR, filePath)
            )
        }
    }

    fun formatCode(code: String, language: CodeLanguage, tabWidth: Int = 4): String {
        val indentUnit = " ".repeat(tabWidth)
        val lines = code.lines()
        val formatted = mutableListOf<String>()
        var indentLevel = 0

        if (language == CodeLanguage.PYTHON) {
            return lines.joinToString("\n") { it.trimEnd() }
        }

        if (language == CodeLanguage.XML || language == CodeLanguage.HTML) {
            for (raw in lines) {
                val trimmed = raw.trim()
                if (trimmed.isEmpty()) {
                    formatted += ""
                    continue
                }
                if (trimmed.startsWith("</")) {
                    indentLevel = (indentLevel - 1).coerceAtLeast(0)
                }
                formatted += indentUnit.repeat(indentLevel) + trimmed
                val opensTag = trimmed.startsWith("<") &&
                    !trimmed.startsWith("</") &&
                    !trimmed.startsWith("<?") &&
                    !trimmed.startsWith("<!") &&
                    !trimmed.endsWith("/>") &&
                    !trimmed.contains("</")
                if (opensTag) {
                    indentLevel++
                }
            }
            return formatted.joinToString("\n")
        }

        for (raw in lines) {
            val trimmed = raw.trim()
            if (trimmed.isEmpty()) {
                if (formatted.lastOrNull()?.isNotEmpty() == true) {
                    formatted += ""
                }
                continue
            }
            if (trimmed.startsWith("}") || trimmed.startsWith(")")) {
                indentLevel = (indentLevel - 1).coerceAtLeast(0)
            }
            formatted += indentUnit.repeat(indentLevel) + trimmed
            val openBraces = trimmed.count { it == '{' }
            val closeBraces = trimmed.count { it == '}' }
            val net = openBraces - closeBraces
            if (net > 0) {
                indentLevel += net
            } else if (net < 0 && !trimmed.startsWith("}")) {
                indentLevel = (indentLevel + net).coerceAtLeast(0)
            }
        }
        return formatted.joinToString("\n").trimEnd() + "\n"
    }

    fun applyAutoIndentOnNewline(previousText: String, updatedText: String, tabWidth: Int): String? {
        if (updatedText.length != previousText.length + 1) return null
        val diffIndex = updatedText.indices.firstOrNull { i ->
            i >= previousText.length || updatedText[i] != previousText[i]
        } ?: return null
        if (updatedText[diffIndex] != '\n') return null

        val beforeNewline = updatedText.substring(0, diffIndex)
        val currentLine = beforeNewline.substringAfterLast('\n')
        val leadingSpaces = currentLine.takeWhile { it == ' ' }.length
        val trimmed = currentLine.trimEnd()
        val extra = if (trimmed.endsWith("{") || trimmed.endsWith(":") || trimmed.endsWith(">")) tabWidth else 0
        val indent = " ".repeat(leadingSpaces + extra)
        if (indent.isEmpty()) return null
        return updatedText.substring(0, diffIndex + 1) + indent + updatedText.substring(diffIndex + 1)
    }
}
