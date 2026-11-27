package com.example.engine

import com.example.model.CodeFile
import com.example.model.CodeLanguage
import com.example.model.CodeProject
import com.example.model.GitCommitRecord
import com.example.model.TerminalLine

object TerminalEngine {
    data class TerminalCommandOutcome(
        val output: List<TerminalLine>,
        val nextCwd: String,
        val clearTerminal: Boolean = false,
        val runTargetFilePath: String? = null,
        val triggerBuildType: String? = null,
        val touchFilePath: String? = null,
        val mkdirPath: String? = null,
        val deletePath: String? = null,
        val gitCommitMessage: String? = null,
    )

    fun executeCommand(
        rawCommand: String,
        cwd: String,
        project: CodeProject?,
        files: List<CodeFile>,
        commits: List<GitCommitRecord>,
    ): TerminalCommandOutcome {
        val cmd = rawCommand.trim()
        if (cmd.isEmpty()) return TerminalCommandOutcome(emptyList(), cwd)

        val parts = cmd.split(Regex("\\s+"))
        val head = parts.first()

        return when (head) {
            "clear" -> TerminalCommandOutcome(emptyList(), cwd, clearTerminal = true)
            "pwd" -> TerminalCommandOutcome(
                listOf(TerminalLine("/workspace/${project?.name ?: "codespace"}${if (cwd.isEmpty()) "" else "/$cwd"}")),
                cwd,
            )
            "help" -> TerminalCommandOutcome(
                listOf(
                    TerminalLine("Available commands:"),
                    TerminalLine("  ls                 List files in current directory"),
                    TerminalLine("  cd <dir> | ..      Change directory"),
                    TerminalLine("  pwd                Print working directory"),
                    TerminalLine("  cat <file>         Show file contents"),
                    TerminalLine("  touch <file>       Create new file"),
                    TerminalLine("  mkdir <dir>        Create new folder"),
                    TerminalLine("  rm <path>          Delete file or folder"),
                    TerminalLine("  grep <text>        Search across project files"),
                    TerminalLine("  run <file>         Execute supported source file"),
                    TerminalLine("  git status|log     Inspect project git state"),
                    TerminalLine("  git commit -m msg  Commit changes"),
                    TerminalLine("  ./gradlew assembleDebug | bundleRelease"),
                    TerminalLine("  clear              Clear terminal output"),
                ),
                cwd,
            )
            "ls" -> {
                val prefix = if (cwd.isEmpty()) "" else "$cwd/"
                val items = files
                    .filter { it.path.startsWith(prefix) }
                    .mapNotNull { file ->
                        val rel = file.path.removePrefix(prefix)
                        if (rel.isEmpty()) null else rel.substringBefore('/') to (rel.contains('/') || file.directory)
                    }
                    .distinctBy { it.first }
                    .sortedBy { it.first.lowercase() }
                val lines = if (items.isEmpty()) {
                    listOf(TerminalLine("(empty directory)"))
                } else {
                    items.map { (name, isDir) ->
                        TerminalLine(if (isDir) "$name/" else name)
                    }
                }
                TerminalCommandOutcome(lines, cwd)
            }
            "cd" -> {
                val target = parts.getOrNull(1) ?: ""
                val next = when {
                    target.isEmpty() || target == "~" || target == "/" -> ""
                    target == ".." -> cwd.substringBeforeLast('/', "")
                    else -> {
                        val candidate = if (cwd.isEmpty()) target.trim('/') else "$cwd/${target.trim('/')}"
                        val exists = files.any { it.path == candidate || it.path.startsWith("$candidate/") }
                        if (exists) candidate else return TerminalCommandOutcome(
                            listOf(TerminalLine("cd: no such directory: $target", isError = true)),
                            cwd,
                        )
                    }
                }
                TerminalCommandOutcome(emptyList(), next)
            }
            "cat" -> {
                val target = parts.getOrNull(1) ?: return TerminalCommandOutcome(
                    listOf(TerminalLine("usage: cat <filename>", isError = true)),
                    cwd,
                )
                val fullPath = if (cwd.isEmpty()) target else "$cwd/$target"
                val file = files.firstOrNull { !it.directory && (it.path == fullPath || it.path == target || it.name == target) }
                if (file == null) {
                    TerminalCommandOutcome(listOf(TerminalLine("cat: $target: No such file", isError = true)), cwd)
                } else {
                    TerminalCommandOutcome(file.content.lines().take(80).map { TerminalLine(it) }, cwd)
                }
            }
            "touch" -> {
                val target = parts.getOrNull(1) ?: return TerminalCommandOutcome(
                    listOf(TerminalLine("usage: touch <filename>", isError = true)),
                    cwd,
                )
                val fullPath = if (cwd.isEmpty()) target else "$cwd/$target"
                TerminalCommandOutcome(listOf(TerminalLine("Created $fullPath")), cwd, touchFilePath = fullPath)
            }
            "mkdir" -> {
                val target = parts.getOrNull(1) ?: return TerminalCommandOutcome(
                    listOf(TerminalLine("usage: mkdir <dirname>", isError = true)),
                    cwd,
                )
                val fullPath = if (cwd.isEmpty()) target else "$cwd/$target"
                TerminalCommandOutcome(listOf(TerminalLine("Created directory $fullPath/")), cwd, mkdirPath = fullPath)
            }
            "rm" -> {
                val target = parts.getOrNull(1) ?: return TerminalCommandOutcome(
                    listOf(TerminalLine("usage: rm <path>", isError = true)),
                    cwd,
                )
                val fullPath = if (cwd.isEmpty()) target else "$cwd/$target"
                TerminalCommandOutcome(listOf(TerminalLine("Removed $fullPath")), cwd, deletePath = fullPath)
            }
            "grep" -> {
                val query = parts.drop(1).joinToString(" ").trim('"')
                if (query.isEmpty()) {
                    return TerminalCommandOutcome(listOf(TerminalLine("usage: grep <pattern>", isError = true)), cwd)
                }
                val matches = files.filter { !it.directory }.flatMap { file ->
                    file.content.lines().mapIndexedNotNull { idx, line ->
                        if (line.contains(query, ignoreCase = true)) {
                            TerminalLine("${file.path}:${idx + 1}: ${line.trim()}")
                        } else null
                    }
                }.take(40)
                TerminalCommandOutcome(
                    matches.ifEmpty { listOf(TerminalLine("No matches for '$query'")) },
                    cwd,
                )
            }
            "run" -> {
                val target = parts.getOrNull(1)
                val file = if (target != null) {
                    val fullPath = if (cwd.isEmpty()) target else "$cwd/$target"
                    files.firstOrNull { !it.directory && (it.path == fullPath || it.path == target || it.name == target) }
                } else {
                    files.firstOrNull { !it.directory && it.languageEnum in listOf(CodeLanguage.KOTLIN, CodeLanguage.JAVA, CodeLanguage.PYTHON, CodeLanguage.JAVASCRIPT, CodeLanguage.CPP) }
                }
                if (file == null) {
                    TerminalCommandOutcome(listOf(TerminalLine("run: target file not found", isError = true)), cwd)
                } else {
                    val result = CodeRunnerEngine.execute(file.content, file.languageEnum)
                    val out = result.outputLines.map { TerminalLine(it) } +
                        (result.errorMessage?.let { listOf(TerminalLine("Error: $it", isError = true)) } ?: emptyList()) +
                        listOf(TerminalLine("Process finished in ${result.elapsedMs}ms"))
                    TerminalCommandOutcome(out, cwd, runTargetFilePath = file.path)
                }
            }
            "git" -> handleGitCommand(parts.drop(1), cwd, files, commits)
            "./gradlew", "gradle" -> {
                val task = parts.getOrNull(1) ?: "assembleDebug"
                when (task) {
                    "assembleDebug" -> TerminalCommandOutcome(
                        listOf(TerminalLine("Starting Gradle task :app:assembleDebug...")),
                        cwd,
                        triggerBuildType = "DEBUG_APK",
                    )
                    "assembleRelease" -> TerminalCommandOutcome(
                        listOf(TerminalLine("Starting Gradle task :app:assembleRelease...")),
                        cwd,
                        triggerBuildType = "RELEASE_APK",
                    )
                    "bundleRelease" -> TerminalCommandOutcome(
                        listOf(TerminalLine("Starting Gradle task :app:bundleRelease...")),
                        cwd,
                        triggerBuildType = "PLAY_AAB",
                    )
                    else -> TerminalCommandOutcome(
                        listOf(TerminalLine("Unknown Gradle task '$task'. Try assembleDebug, assembleRelease, or bundleRelease.", isError = true)),
                        cwd,
                    )
                }
            }
            else -> TerminalCommandOutcome(
                listOf(TerminalLine("$head: command not found. Type 'help' for commands.", isError = true)),
                cwd,
            )
        }
    }

    private fun handleGitCommand(
        args: List<String>,
        cwd: String,
        files: List<CodeFile>,
        commits: List<GitCommitRecord>,
    ): TerminalCommandOutcome {
        return when (args.firstOrNull()) {
            "status" -> {
                val count = files.count { !it.directory }
                TerminalCommandOutcome(
                    listOf(
                        TerminalLine("On branch main"),
                        TerminalLine("Tracked workspace files: $count"),
                        TerminalLine("Commits recorded: ${commits.size}"),
                    ),
                    cwd,
                )
            }
            "log" -> {
                val lines = if (commits.isEmpty()) {
                    listOf(TerminalLine("No commits yet."))
                } else {
                    commits.take(10).map { c ->
                        TerminalLine("* [${c.branch}] ${c.message} (${c.filesChanged} files)")
                    }
                }
                TerminalCommandOutcome(lines, cwd)
            }
            "branch" -> TerminalCommandOutcome(listOf(TerminalLine("* main")), cwd)
            "commit" -> {
                val mIdx = args.indexOf("-m")
                val msg = if (mIdx >= 0 && mIdx + 1 < args.size) {
                    args.drop(mIdx + 1).joinToString(" ").trim('"')
                } else ""
                if (msg.isBlank()) {
                    TerminalCommandOutcome(listOf(TerminalLine("usage: git commit -m \"message\"", isError = true)), cwd)
                } else {
                    TerminalCommandOutcome(listOf(TerminalLine("Recording commit: $msg")), cwd, gitCommitMessage = msg)
                }
            }
            else -> TerminalCommandOutcome(listOf(TerminalLine("usage: git <status|log|branch|commit -m \"msg\">")), cwd)
        }
    }
}
