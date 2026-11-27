package com.example.engine

import com.example.model.CodeLanguage
import java.util.Locale

data class DebugTraceStep(
    val lineNumber: Int,
    val variables: Map<String, String>,
    val outputSnapshot: List<String>,
)

data class ExecutionResult(
    val outputLines: List<String>,
    val traceSteps: List<DebugTraceStep>,
    val errorMessage: String? = null,
    val elapsedMs: Long = 0L,
)

object CodeRunnerEngine {
    fun execute(code: String, language: CodeLanguage): ExecutionResult {
        val startMs = System.currentTimeMillis()
        val lines = code.lines()
        val vars = linkedMapOf<String, Any?>()
        val output = mutableListOf<String>()
        val trace = mutableListOf<DebugTraceStep>()

        return try {
            executeBlock(lines, 0, lines.size, language, vars, output, trace, depth = 0)
            ExecutionResult(
                outputLines = output.ifEmpty { listOf("(Program completed with no stdout output)") },
                traceSteps = trace,
                errorMessage = null,
                elapsedMs = (System.currentTimeMillis() - startMs).coerceAtLeast(1L),
            )
        } catch (e: Exception) {
            ExecutionResult(
                outputLines = output,
                traceSteps = trace,
                errorMessage = e.message ?: "Runtime error",
                elapsedMs = (System.currentTimeMillis() - startMs).coerceAtLeast(1L),
            )
        }
    }

    private fun executeBlock(
        lines: List<String>,
        startIdx: Int,
        endIdx: Int,
        language: CodeLanguage,
        vars: MutableMap<String, Any?>,
        output: MutableList<String>,
        trace: MutableList<DebugTraceStep>,
        depth: Int,
    ) {
        if (depth > 20 || trace.size > 400) return
        var i = startIdx
        while (i < endIdx) {
            val raw = lines[i]
            val trimmed = raw.trim().removeSuffix(";")
            if (trimmed.isEmpty() ||
                trimmed.startsWith("//") ||
                trimmed.startsWith("#") ||
                trimmed.startsWith("/*") ||
                trimmed.startsWith("*") ||
                trimmed.startsWith("package ") ||
                trimmed.startsWith("import ") ||
                trimmed.startsWith("using namespace") ||
                trimmed.startsWith("@") ||
                trimmed.startsWith("public class ") ||
                trimmed.startsWith("class ") ||
                trimmed == "{" ||
                trimmed == "}"
            ) {
                i++
                continue
            }

            // Skip function wrapper headers so main() executes directly
            if (trimmed.startsWith("fun main(") ||
                trimmed.startsWith("public static void main(") ||
                trimmed.startsWith("int main(")
            ) {
                i++
                continue
            }

            // Stop at @Composable UI declarations (rendered by App Preview)
            if (trimmed.startsWith("fun AppScreen") || trimmed.startsWith("fun Preview")) {
                val blockEnd = findClosingBrace(lines, i, endIdx)
                i = blockEnd + 1
                continue
            }

            // Handle Kotlin/Java/JS/C++ for loop with braces
            if (trimmed.startsWith("for ") || trimmed.startsWith("for(")) {
                val blockEnd = if (language == CodeLanguage.PYTHON) {
                    findPythonBlockEnd(lines, i, endIdx)
                } else {
                    findClosingBrace(lines, i, endIdx)
                }
                executeForLoop(trimmed, lines, i + 1, blockEnd, language, vars, output, trace, depth + 1)
                i = if (language == CodeLanguage.PYTHON) blockEnd else blockEnd + 1
                continue
            }

            // Handle if block
            if (trimmed.startsWith("if ") || trimmed.startsWith("if(")) {
                val blockEnd = if (language == CodeLanguage.PYTHON) {
                    findPythonBlockEnd(lines, i, endIdx)
                } else {
                    findClosingBrace(lines, i, endIdx)
                }
                val condExpr = trimmed.removePrefix("if").trim().removeSuffix("{").removeSuffix(":").trim()
                if (evalCondition(condExpr, vars)) {
                    executeBlock(lines, i + 1, blockEnd, language, vars, output, trace, depth + 1)
                }
                i = if (language == CodeLanguage.PYTHON) blockEnd else blockEnd + 1
                continue
            }

            // Execute single statement
            executeStatement(trimmed, language, vars, output)
            trace.add(
                DebugTraceStep(
                    lineNumber = i + 1,
                    variables = vars.mapValues { it.value?.toString() ?: "null" },
                    outputSnapshot = output.toList(),
                )
            )
            i++
        }
    }

    private fun executeForLoop(
        header: String,
        lines: List<String>,
        bodyStart: Int,
        bodyEnd: Int,
        language: CodeLanguage,
        vars: MutableMap<String, Any?>,
        output: MutableList<String>,
        trace: MutableList<DebugTraceStep>,
        depth: Int,
    ) {
        // Kotlin: for (i in 1..4)
        Regex("""for\s*\(\s*(\w+)\s+in\s+(\d+)\.\.(\d+)\s*\)""").find(header)?.let { m ->
            val v = m.groupValues[1]
            val start = m.groupValues[2].toInt()
            val end = m.groupValues[3].toInt().coerceAtMost(start + 100)
            for (n in start..end) {
                vars[v] = n
                trace.add(DebugTraceStep(bodyStart, vars.mapValues { it.value.toString() }, output.toList()))
                executeBlock(lines, bodyStart, bodyEnd, language, vars, output, trace, depth)
            }
            return
        }

        // Python: for i in range(1, 6):
        Regex("""for\s+(\w+)\s+in\s+range\(\s*(\d+)\s*(?:,\s*(\d+)\s*)?\):?""").find(header)?.let { m ->
            val v = m.groupValues[1]
            val first = m.groupValues[2].toInt()
            val second = m.groupValues[3].toIntOrNull()
            val range = if (second != null) first until second else 0 until first
            for (n in range.take(100)) {
                vars[v] = n
                trace.add(DebugTraceStep(bodyStart, vars.mapValues { it.value.toString() }, output.toList()))
                executeBlock(lines, bodyStart, bodyEnd, language, vars, output, trace, depth)
            }
            return
        }

        // C / Java / JS: for (int i = 1; i <= 5; i++)
        Regex("""for\s*\(\s*(?:int|let|var)?\s*(\w+)\s*=\s*(\d+)\s*;\s*\w+\s*(<=|<)\s*(\d+)\s*;""").find(header)?.let { m ->
            val v = m.groupValues[1]
            val start = m.groupValues[2].toInt()
            val op = m.groupValues[3]
            val limit = m.groupValues[4].toInt()
            val end = if (op == "<=") limit else limit - 1
            for (n in start..end.coerceAtMost(start + 100)) {
                vars[v] = n
                trace.add(DebugTraceStep(bodyStart, vars.mapValues { it.value.toString() }, output.toList()))
                executeBlock(lines, bodyStart, bodyEnd, language, vars, output, trace, depth)
            }
        }
    }

    private fun executeStatement(
        stmt: String,
        language: CodeLanguage,
        vars: MutableMap<String, Any?>,
        output: MutableList<String>,
    ) {
        // Print statements across languages
        when {
            stmt.startsWith("println(") -> {
                val inner = stmt.removePrefix("println(").removeSuffix(")")
                output += evalExpr(inner, vars)?.toString() ?: "null"
                return
            }
            stmt.startsWith("System.out.println(") -> {
                val inner = stmt.removePrefix("System.out.println(").removeSuffix(")")
                output += evalExpr(inner, vars)?.toString() ?: "null"
                return
            }
            stmt.startsWith("console.log(") -> {
                val inner = stmt.removePrefix("console.log(").removeSuffix(")")
                val parts = splitTopLevelArgs(inner).map { evalExpr(it, vars)?.toString() ?: "null" }
                output += parts.joinToString(" ")
                return
            }
            stmt.startsWith("print(") -> {
                val inner = stmt.removePrefix("print(").removeSuffix(")")
                val parts = splitTopLevelArgs(inner).map { evalExpr(it, vars)?.toString() ?: "null" }
                output += parts.joinToString(" ")
                return
            }
            stmt.startsWith("cout") -> {
                val chunks = stmt.removePrefix("cout").split("<<").map { it.trim() }.filter { it.isNotEmpty() && it != "endl" }
                val text = chunks.joinToString("") { evalExpr(it, vars)?.toString() ?: "" }
                output += text
                return
            }
        }

        // Variable declaration or assignment
        val assignRegex = Regex("""^(?:val|var|let|const|int|long|double|float|String|boolean|bool)?\s*([A-Za-z_]\w*)\s*=\s*(.+)$""")
        assignRegex.find(stmt)?.let { m ->
            val varName = m.groupValues[1]
            val expr = m.groupValues[2]
            vars[varName] = evalExpr(expr, vars)
        }
    }

    private fun evalExpr(rawExpr: String, vars: Map<String, Any?>): Any? {
        val expr = rawExpr.trim()
        if (expr.isEmpty()) return ""

        // Function call greet("...") shortcut
        Regex("""greet\((.+)\)""").find(expr)?.let { m ->
            val arg = evalExpr(m.groupValues[1], vars)?.toString() ?: ""
            return "Hello, $arg from CODE SPACE!"
        }

        // Handle top-level '+' concatenation or addition
        val plusParts = splitTopLevelOp(expr, '+')
        if (plusParts.size > 1) {
            val evaluated = plusParts.map { evalExpr(it, vars) }
            return if (evaluated.any { it is String }) {
                evaluated.joinToString("") { it?.toString() ?: "null" }
            } else {
                evaluated.sumOf { (it as? Number)?.toDouble() ?: 0.0 }.let {
                    if (it % 1.0 == 0.0) it.toLong() else it
                }
            }
        }

        // Handle '-', '*', '/'
        for (op in listOf('-', '*', '/')) {
            val parts = splitTopLevelOp(expr, op)
            if (parts.size > 1) {
                var acc = (evalExpr(parts[0], vars) as? Number)?.toDouble() ?: 0.0
                for (idx in 1 until parts.size) {
                    val rhs = (evalExpr(parts[idx], vars) as? Number)?.toDouble() ?: 0.0
                    acc = when (op) {
                        '-' -> acc - rhs
                        '*' -> acc * rhs
                        '/' -> if (rhs == 0.0) 0.0 else acc / rhs
                        else -> acc
                    }
                }
                return if (acc % 1.0 == 0.0) acc.toLong() else String.format(Locale.US, "%.2f", acc).toDouble()
            }
        }

        if ((expr.startsWith("\"") && expr.endsWith("\"")) || (expr.startsWith("'") && expr.endsWith("'"))) {
            val inner = expr.substring(1, expr.length - 1)
            return Regex("""\$(\w+)""").replace(inner) { m ->
                vars[m.groupValues[1]]?.toString() ?: m.value
            }
        }
        expr.toLongOrNull()?.let { return it }
        expr.toDoubleOrNull()?.let { return it }
        if (expr == "true" || expr == "True") return true
        if (expr == "false" || expr == "False") return false
        if (vars.containsKey(expr)) return vars[expr]
        return expr
    }

    private fun evalCondition(raw: String, vars: Map<String, Any?>): Boolean {
        val clean = raw.removeSurrounding("(", ")").trim()
        for (op in listOf("==", "!=", ">=", "<=", ">", "<")) {
            val idx = clean.indexOf(op)
            if (idx > 0) {
                val left = evalExpr(clean.substring(0, idx), vars)
                val right = evalExpr(clean.substring(idx + op.length), vars)
                val lNum = (left as? Number)?.toDouble()
                val rNum = (right as? Number)?.toDouble()
                return when (op) {
                    "==" -> left?.toString() == right?.toString()
                    "!=" -> left?.toString() != right?.toString()
                    ">" -> (lNum ?: 0.0) > (rNum ?: 0.0)
                    "<" -> (lNum ?: 0.0) < (rNum ?: 0.0)
                    ">=" -> (lNum ?: 0.0) >= (rNum ?: 0.0)
                    "<=" -> (lNum ?: 0.0) <= (rNum ?: 0.0)
                    else -> false
                }
            }
        }
        return evalExpr(clean, vars) == true
    }

    private fun splitTopLevelArgs(input: String): List<String> = splitTopLevelOp(input, ',')

    private fun splitTopLevelOp(input: String, separator: Char): List<String> {
        val result = mutableListOf<String>()
        var inQuote = false
        var quoteChar = '"'
        var parenDepth = 0
        var last = 0
        for (i in input.indices) {
            val ch = input[i]
            if (inQuote) {
                if (ch == quoteChar && (i == 0 || input[i - 1] != '\\')) inQuote = false
            } else {
                when (ch) {
                    '"', '\'' -> {
                        inQuote = true
                        quoteChar = ch
                    }
                    '(' -> parenDepth++
                    ')' -> parenDepth = (parenDepth - 1).coerceAtLeast(0)
                    separator -> if (parenDepth == 0) {
                        result += input.substring(last, i).trim()
                        last = i + 1
                    }
                }
            }
        }
        result += input.substring(last).trim()
        return result.filter { it.isNotEmpty() }
    }

    private fun findClosingBrace(lines: List<String>, startIdx: Int, limit: Int): Int {
        var depth = 0
        for (i in startIdx until limit) {
            depth += lines[i].count { it == '{' }
            depth -= lines[i].count { it == '}' }
            if (depth <= 0 && i > startIdx) return i
        }
        return (limit - 1).coerceAtLeast(startIdx)
    }

    private fun findPythonBlockEnd(lines: List<String>, headerIdx: Int, limit: Int): Int {
        val baseIndent = lines[headerIdx].takeWhile { it == ' ' }.length
        var idx = headerIdx + 1
        while (idx < limit) {
            val line = lines[idx]
            if (line.isNotBlank() && line.takeWhile { it == ' ' }.length <= baseIndent) {
                return idx
            }
            idx++
        }
        return limit
    }
}
