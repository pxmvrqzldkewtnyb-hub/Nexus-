package com.nexus.desktop.terminal

import android.os.Build
import com.nexus.desktop.common.BuiltinAppId
import com.nexus.desktop.common.DesktopSettings
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class TerminalCommandResult(
    val output: String,
    val clearScreen: Boolean = false,
    val newWorkingDir: File? = null
)

class NexusShellInterpreter(
    private val homeDir: File,
    private val getSettings: () -> DesktopSettings,
    private val onUpdateTerminalSetting: (key: String, value: String) -> String,
    private val onLaunchBuiltinApp: (BuiltinAppId) -> Unit,
    private val getInstalledAppLabels: () -> List<String>
) {
    val builtinCommands = listOf(
        "help", "clear", "pwd", "ls", "cd", "mkdir", "echo", "date", "whoami",
        "history", "cat", "touch", "rm", "mv", "cp", "uname", "version",
        "apps", "settings", "neofetch"
    )

    fun resolveSafePath(currentDir: File, rawPath: String): File? {
        val homeCanon = homeDir.canonicalFile
        val candidate = when {
            rawPath == "~" -> homeCanon
            rawPath.startsWith("~/") -> File(homeCanon, rawPath.removePrefix("~/"))
            rawPath.startsWith("/") -> File(homeCanon, rawPath.removePrefix("/"))
            else -> File(currentDir, rawPath)
        }
        val canon = runCatching { candidate.canonicalFile }.getOrNull() ?: return null
        return if (canon.path == homeCanon.path || canon.path.startsWith(homeCanon.path + File.separator)) {
            canon
        } else {
            null
        }
    }

    fun formatVirtualPath(dir: File): String {
        val homePath = homeDir.canonicalPath
        val curPath = dir.canonicalPath
        return when {
            curPath == homePath -> "~"
            curPath.startsWith(homePath + File.separator) -> "~/" + curPath.removePrefix(homePath + File.separator)
            else -> "~"
        }
    }

    fun autocomplete(currentDir: File, input: String): List<String> {
        val trimmed = input.trimStart()
        val parts = trimmed.split(Regex("\\s+"))
        if (parts.size <= 1 && !input.endsWith(" ")) {
            val prefix = parts.firstOrNull().orEmpty()
            return builtinCommands.filter { it.startsWith(prefix) }
        }
        val lastToken = if (input.endsWith(" ")) "" else parts.lastOrNull().orEmpty()
        val parentDir = if (lastToken.contains("/")) {
            val sub = lastToken.substringBeforeLast("/")
            resolveSafePath(currentDir, sub) ?: currentDir
        } else currentDir
        val namePrefix = lastToken.substringAfterLast("/")
        val basePrefix = if (lastToken.contains("/")) lastToken.substringBeforeLast("/") + "/" else ""
        return parentDir.listFiles()
            ?.filter { it.name.startsWith(namePrefix) }
            ?.sortedBy { it.name }
            ?.map { basePrefix + it.name + if (it.isDirectory) "/" else "" }
            .orEmpty()
    }

    fun execute(
        rawCommand: String,
        currentDir: File,
        history: List<String>
    ): TerminalCommandResult {
        val cmdLine = rawCommand.trim()
        if (cmdLine.isEmpty()) return TerminalCommandResult("")

        // Handle simple output redirection (> or >>)
        val appendMatch = cmdLine.contains(" >> ")
        val writeMatch = !appendMatch && cmdLine.contains(" > ")
        if (appendMatch || writeMatch) {
            val sep = if (appendMatch) " >> " else " > "
            val parts = cmdLine.split(sep, limit = 2)
            val left = parts[0].trim()
            val targetName = parts[1].trim().removeSurrounding("\"").removeSurrounding("'")
            val targetFile = resolveSafePath(currentDir, targetName)
                ?: return TerminalCommandResult("sh: access denied outside NEXUS home sandbox: $targetName")
            val innerResult = execute(left, currentDir, history)
            if (innerResult.clearScreen) return innerResult
            return runCatching {
                targetFile.parentFile?.mkdirs()
                if (appendMatch) targetFile.appendText(innerResult.output + "\n")
                else targetFile.writeText(innerResult.output + "\n")
                TerminalCommandResult("")
            }.getOrElse {
                TerminalCommandResult("sh: failed writing $targetName: ${it.message}")
            }
        }

        val tokens = tokenize(cmdLine)
        if (tokens.isEmpty()) return TerminalCommandResult("")
        val cmd = tokens[0]
        val args = tokens.drop(1)

        return when (cmd) {
            "help" -> TerminalCommandResult(
                """
                NEXUS Internal Shell (Sandboxed User-Space Interpreter — No Root)
                Commands:
                  help                 Show this command reference
                  clear                Clear terminal buffer
                  pwd                  Print current virtual directory
                  ls [-l] [-a] [path]  List files in NEXUS home workspace
                  cd [dir]             Change directory (~ supported)
                  mkdir <dir>          Create directory
                  touch <file>         Create empty file or update timestamp
                  cat <file>           Display file contents
                  echo <text> [> file] Print text or redirect to file
                  rm [-r] <target>     Remove file or empty/recursive dir
                  mv <src> <dst>       Move or rename file
                  cp <src> <dst>       Copy file
                  date                 Show current system date & time
                  whoami               Print active NEXUS user
                  history              Show command history
                  uname [-a]           Show kernel/platform summary
                  version              Show NEXUS Desktop version
                  apps [list|open X]   List or open built-in/Android apps
                  settings [show|...]  Inspect or update terminal settings
                  neofetch             Display NEXUS system overview
                """.trimIndent()
            )

            "clear" -> TerminalCommandResult("", clearScreen = true)

            "pwd" -> TerminalCommandResult(formatVirtualPath(currentDir))

            "whoami" -> TerminalCommandResult("nexus")

            "date" -> {
                val fmt = SimpleDateFormat("EEE MMM dd HH:mm:ss z yyyy", Locale.getDefault())
                TerminalCommandResult(fmt.format(Date()))
            }

            "version" -> TerminalCommandResult("NEXUS Linux Desktop v1.0 (Android ${Build.VERSION.RELEASE} / SDK ${Build.VERSION.SDK_INT})")

            "uname" -> {
                val arch = System.getProperty("os.arch") ?: Build.SUPPORTED_ABIS.firstOrNull() ?: "arm"
                val kernel = System.getProperty("os.version") ?: "linux-android"
                if (args.contains("-a")) {
                    TerminalCommandResult("Linux nexus-host $kernel #1 SMP $arch Android/${Build.VERSION.RELEASE} (User-Space Sandbox)")
                } else {
                    TerminalCommandResult("Linux (NEXUS Sandbox)")
                }
            }

            "history" -> {
                if (history.isEmpty()) TerminalCommandResult("(history empty)")
                else TerminalCommandResult(
                    history.mapIndexed { idx, item -> "${(idx + 1).toString().padStart(4)}  $item" }
                        .joinToString("\n")
                )
            }

            "echo" -> TerminalCommandResult(args.joinToString(" "))

            "ls" -> {
                val showHidden = args.any { it.startsWith("-") && it.contains("a") }
                val longFmt = args.any { it.startsWith("-") && it.contains("l") }
                val pathArg = args.firstOrNull { !it.startsWith("-") }
                val target = if (pathArg != null) resolveSafePath(currentDir, pathArg) else currentDir
                if (target == null || !target.exists()) {
                    return TerminalCommandResult("ls: cannot access '${pathArg ?: "."}': No such file or directory")
                }
                if (target.isFile) {
                    return TerminalCommandResult(if (longFmt) formatLongEntry(target) else target.name)
                }
                val children = target.listFiles()
                    ?.filter { showHidden || !it.name.startsWith(".") }
                    ?.sortedWith(compareBy<File>({ !it.isDirectory }, { it.name.lowercase() }))
                    .orEmpty()
                if (children.isEmpty()) return TerminalCommandResult("")
                val out = if (longFmt) {
                    children.joinToString("\n") { formatLongEntry(it) }
                } else {
                    children.joinToString("  ") { if (it.isDirectory) "${it.name}/" else it.name }
                }
                TerminalCommandResult(out)
            }

            "cd" -> {
                val destArg = args.firstOrNull() ?: "~"
                val dest = resolveSafePath(currentDir, destArg)
                    ?: return TerminalCommandResult("cd: permission denied outside NEXUS home: $destArg")
                if (!dest.exists() || !dest.isDirectory) {
                    return TerminalCommandResult("cd: $destArg: No such directory")
                }
                TerminalCommandResult("", newWorkingDir = dest)
            }

            "mkdir" -> {
                val targetName = args.firstOrNull { !it.startsWith("-") }
                    ?: return TerminalCommandResult("mkdir: missing operand")
                val dir = resolveSafePath(currentDir, targetName)
                    ?: return TerminalCommandResult("mkdir: permission denied outside NEXUS home")
                if (dir.exists()) return TerminalCommandResult("mkdir: cannot create '$targetName': File exists")
                if (dir.mkdirs()) TerminalCommandResult("")
                else TerminalCommandResult("mkdir: failed to create '$targetName'")
            }

            "touch" -> {
                val targetName = args.firstOrNull() ?: return TerminalCommandResult("touch: missing file operand")
                val file = resolveSafePath(currentDir, targetName)
                    ?: return TerminalCommandResult("touch: permission denied outside NEXUS home")
                runCatching {
                    file.parentFile?.mkdirs()
                    if (!file.exists()) file.createNewFile() else file.setLastModified(System.currentTimeMillis())
                    TerminalCommandResult("")
                }.getOrElse { TerminalCommandResult("touch: ${it.message}") }
            }

            "cat" -> {
                val targetName = args.firstOrNull() ?: return TerminalCommandResult("cat: missing file operand")
                val file = resolveSafePath(currentDir, targetName)
                    ?: return TerminalCommandResult("cat: permission denied outside NEXUS home")
                if (!file.exists() || file.isDirectory) {
                    return TerminalCommandResult("cat: $targetName: No such file")
                }
                if (file.length() > 256_000) {
                    return TerminalCommandResult("cat: file too large for terminal preview (${file.length()} bytes)")
                }
                TerminalCommandResult(runCatching { file.readText() }.getOrElse { "cat: error reading file" })
            }

            "rm" -> {
                val recursive = args.any { it == "-r" || it == "-rf" || it == "-fr" }
                val targetName = args.firstOrNull { !it.startsWith("-") }
                    ?: return TerminalCommandResult("rm: missing operand")
                val target = resolveSafePath(currentDir, targetName)
                    ?: return TerminalCommandResult("rm: permission denied outside NEXUS home")
                if (target.canonicalPath == homeDir.canonicalPath) {
                    return TerminalCommandResult("rm: refusing to remove NEXUS home root")
                }
                if (!target.exists()) return TerminalCommandResult("rm: cannot remove '$targetName': No such file or directory")
                val deleted = if (target.isDirectory && recursive) target.deleteRecursively()
                else if (target.isDirectory && !target.list().isNullOrEmpty()) false
                else target.delete()
                if (deleted) TerminalCommandResult("")
                else TerminalCommandResult("rm: failed to remove '$targetName' (use -r for non-empty directories)")
            }

            "mv" -> {
                if (args.size < 2) return TerminalCommandResult("mv: usage: mv <source> <destination>")
                val src = resolveSafePath(currentDir, args[0])
                val dst = resolveSafePath(currentDir, args[1])
                if (src == null || dst == null) return TerminalCommandResult("mv: path outside NEXUS home")
                if (!src.exists()) return TerminalCommandResult("mv: cannot stat '${args[0]}': No such file")
                val actualDst = if (dst.isDirectory) File(dst, src.name) else dst
                if (src.renameTo(actualDst)) TerminalCommandResult("") else TerminalCommandResult("mv: failed")
            }

            "cp" -> {
                if (args.size < 2) return TerminalCommandResult("cp: usage: cp <source> <destination>")
                val src = resolveSafePath(currentDir, args[0])
                val dst = resolveSafePath(currentDir, args[1])
                if (src == null || dst == null) return TerminalCommandResult("cp: path outside NEXUS home")
                if (!src.exists() || src.isDirectory) return TerminalCommandResult("cp: cannot copy '${args[0]}'")
                val actualDst = if (dst.isDirectory) File(dst, src.name) else dst
                runCatching {
                    src.copyTo(actualDst, overwrite = true)
                    TerminalCommandResult("")
                }.getOrElse { TerminalCommandResult("cp: ${it.message}") }
            }

            "apps" -> {
                val sub = args.firstOrNull()?.lowercase() ?: "list"
                when (sub) {
                    "list" -> {
                        val builtins = BuiltinAppId.entries.joinToString(", ") { it.id }
                        val androidCount = getInstalledAppLabels().size
                        TerminalCommandResult("Built-in apps: $builtins\nInstalled Android apps visible: $androidCount\nTip: run 'apps open terminal' or 'apps open codestudio'")
                    }
                    "open" -> {
                        val target = args.getOrNull(1)?.lowercase()
                            ?: return TerminalCommandResult("apps: specify app id (e.g. 'apps open notes')")
                        val match = BuiltinAppId.entries.find {
                            it.id.equals(target, true) || it.defaultTitle.equals(target, true)
                        }
                        if (match != null) {
                            onLaunchBuiltinApp(match)
                            TerminalCommandResult("Opening ${match.defaultTitle}...")
                        } else {
                            TerminalCommandResult("apps: unknown built-in app '$target'")
                        }
                    }
                    else -> TerminalCommandResult("apps: usage: apps [list | open <app_id>]")
                }
            }

            "settings" -> {
                val s = getSettings()
                if (args.isEmpty() || args[0] == "show") {
                    TerminalCommandResult(
                        """
                        NEXUS Settings Summary:
                          Animations: ${s.animationPreset.label}
                          Workspaces: ${s.workspaceCount} (active: ${s.activeWorkspace + 1})
                          Terminal Font: ${s.terminalSettings.fontSizeSp}sp
                          Terminal Theme: ${s.terminalSettings.themeName}
                          Code Studio Font: ${s.codeStudioSettings.fontSizeSp}sp
                          Low-RAM Mode: ${s.lowRamPerformanceMode}
                        Usage: settings font <11..20> | settings theme <name>
                        """.trimIndent()
                    )
                } else if (args.size >= 2) {
                    TerminalCommandResult(onUpdateTerminalSetting(args[0], args.drop(1).joinToString(" ")))
                } else {
                    TerminalCommandResult("settings: usage: settings [show | font <size> | theme <name>]")
                }
            }

            "neofetch" -> {
                val s = getSettings()
                val runtime = Runtime.getRuntime()
                val usedMb = (runtime.totalMemory() - runtime.freeMemory()) / (1024 * 1024)
                val maxMb = runtime.maxMemory() / (1024 * 1024)
                TerminalCommandResult(
                    """
                        _   _ _______  ___   _ ____
                       | \ | | ____\ \/ / | | / ___|
                       |  \| |  _|  \  /| | | \___ \
                       | |\  | |___ /  \| |_| |___) |
                       |_| \_|_____/_/\_\\___/|____/

                    OS: NEXUS Linux Desktop on Android ${Build.VERSION.RELEASE}
                    Device: ${Build.MANUFACTURER} ${Build.MODEL}
                    Arch: ${Build.SUPPORTED_ABIS.firstOrNull() ?: "arm"}
                    Shell: nexus-sh (safe internal sandbox)
                    WM: NEXUS Floating Window Manager
                    Animations: ${s.animationPreset.label}
                    App Heap: $usedMb MB / $maxMb MB
                    """.trimIndent()
                )
            }

            else -> TerminalCommandResult("nexus-sh: command not found: $cmd (type 'help' for built-in commands)")
        }
    }

    private fun formatLongEntry(f: File): String {
        val type = if (f.isDirectory) "d" else "-"
        val perms = if (f.isDirectory) "rwxr-xr-x" else "rw-r--r--"
        val size = f.length().toString().padStart(8)
        val dt = SimpleDateFormat("MMM dd HH:mm", Locale.getDefault()).format(Date(f.lastModified()))
        val name = if (f.isDirectory) "${f.name}/" else f.name
        return "$type$perms $size $dt $name"
    }

    private fun tokenize(line: String): List<String> {
        val tokens = mutableListOf<String>()
        val sb = StringBuilder()
        var inSingle = false
        var inDouble = false
        for (ch in line) {
            when {
                ch == '\'' && !inDouble -> inSingle = !inSingle
                ch == '"' && !inSingle -> inDouble = !inDouble
                ch.isWhitespace() && !inSingle && !inDouble -> {
                    if (sb.isNotEmpty()) {
                        tokens.add(sb.toString())
                        sb.clear()
                    }
                }
                else -> sb.append(ch)
            }
        }
        if (sb.isNotEmpty()) tokens.add(sb.toString())
        return tokens
    }
}
